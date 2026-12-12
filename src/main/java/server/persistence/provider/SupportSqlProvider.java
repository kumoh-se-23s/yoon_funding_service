package server.persistence.provider;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.jdbc.SQL;

/**
 * 후원(support) 관련 SQL 문을 모아 둔 Provider 클래스.
 */
public class SupportSqlProvider {

    // 리워드 신청

    /**
     * 리워드 한 행을 조회하면서 행 잠금(FOR UPDATE)을 건다. → 동시성 제어
     *
     * 같은 리워드에 동시에 신청이 들어오면, 먼저 잠근 트랜잭션이 commit/rollback 할 때까지
     * 다른 트랜잭션은 이 SELECT 에서 기다린다. 그래서 "잔여 수량 확인 → INSERT" 사이에
     * 다른 신청이 끼어들어 수량을 초과하는 일이 생기지 않는다.
     */
    public String lockRewardForUpdate(@Param("rewardId") Long rewardId) {
        return new SQL()
                .SELECT("reward_id", "project_id", "title", "content", "total_count", "price", "sold_out_status")
                .FROM("reward")
                .WHERE("reward_id = #{rewardId}")
                .toString()
                + " FOR UPDATE";
    }

    // 신청 가능 여부 판단에 필요한 프로젝트 정보 (제목, 심사 상태, 진행 상태)
    public String findProjectStatus(@Param("projectId") Long projectId) {
        return new SQL()
                .SELECT("project_id", "user_id", "title", "approval_status", "progress_status")
                .FROM("project")
                .WHERE("project_id = #{projectId}")
                .toString();
    }

    // 배송정보를 비워 보냈을 때 기본값으로 쓸 회원 정보
    public String findUserForDelivery(@Param("userId") Long userId) {
        return new SQL()
                .SELECT("user_id", "role", "name", "contact", "address", "detail_address")
                .FROM("users")
                .WHERE("user_id = #{userId}")
                .toString();
    }

    // 리워드의 신청(취소되지 않은) 수량 합계 SELECT 부분.
    private String sumActiveRewardCount(@Param("rewardId") Long rewardId) {
        return new SQL()
                .SELECT("COALESCE(SUM(reward_count), 0)")
                .FROM("support")
                .WHERE("reward_id = #{rewardId}", "cancel_status = FALSE")
                .toString();
    }

    /**
     * 리워드 신청 수량 합계 - 신청 트랜잭션 안에서 사용 (FOR SHARE 잠금 읽기)
     *
     * MySQL 기본 격리수준(REPEATABLE READ)에서 일반 SELECT 는 트랜잭션의 첫 조회 시점 스냅샷을 읽는다.
     * 그래서 리워드 행 잠금을 기다리는 동안 다른 트랜잭션이 commit 한 신청이 보이지 않아 수량이 초과될 수 있다.
     * FOR SHARE(잠금 읽기)는 항상 "가장 최근에 commit 된 값"을 읽으므로 이 문제를 막는다.
     */
    public String sumActiveRewardCountForShare(@Param("rewardId") Long rewardId) {
        return sumActiveRewardCount(rewardId) + " FOR SHARE";
    }


    // 이 서포터가 이 프로젝트에 이미 신청(취소 안 됨)한 후원 수 - "프로젝트당 리워드 1개" 규칙 검사
    public String countActiveSupportInProject(@Param("userId") Long userId,
                                              @Param("projectId") Long projectId) {
        return new SQL()
                .SELECT("COUNT(*)")
                .FROM("support s")
                .JOIN("reward r ON r.reward_id = s.reward_id")
                .WHERE("s.user_id = #{userId}", "r.project_id = #{projectId}", "s.cancel_status = FALSE")
                .toString()
                + " FOR SHARE";
    }

    public String insertSupport() {
        return new SQL()
                .INSERT_INTO("support")
                .VALUES("reward_id", "#{support.rewardId}")
                .VALUES("user_id", "#{support.userId}")
                .VALUES("reward_count", "#{support.rewardCount}")
                .VALUES("processed_at", "#{support.processedAt}")
                .VALUES("recipient_name", "#{support.recipientName}")
                .VALUES("recipient_contact", "#{support.recipientContact}")
                .VALUES("delivery_address", "#{support.deliveryAddress}")
                .VALUES("delivery_detail_address", "#{support.deliveryDetailAddress}")
                .VALUES("cancel_status", "FALSE")
                .toString();
    }

    // 리워드 소진 상태 갱신 (잔여 0이면 TRUE, 아니면 FALSE)
    public String updateSoldOutStatus() {
        return new SQL()
                .UPDATE("reward")
                .SET("sold_out_status = #{reward.soldOutStatus}")
                .WHERE("reward_id = #{reward.rewardId}")
                .toString();
    }

    public String findSupportById(@Param("supportId") Long supportId) {
        return new SQL()
                .SELECT("support_id", "reward_id", "user_id", "reward_count", "processed_at",
                        "recipient_name", "recipient_contact", "delivery_address",
                        "delivery_detail_address", "cancel_status")
                .FROM("support")
                .WHERE("support_id = #{supportId}")
                .toString();
    }

    // 후원 내역 조회

    /**
     * 서포터의 후원 내역 (취소 제외, 신청일 최신순).
     *
     * [동적 쿼리] @Param("closed") 값에 따라 WHERE 조건이 달라진다.
     *   closed == null  → 전체
     *   closed == false → 진행 중(ready/ongoing) 프로젝트의 후원만
     *   closed == true  → 마감(success/fail) 프로젝트의 후원만
     */
    public String findMySupports(@Param("userId") Long userId, @Param("closed") Boolean closed) {
        SQL sql = mySupportSelect()
                .WHERE("s.user_id = #{userId}", "s.cancel_status = FALSE");

        if (closed != null) {
            if (closed) {
                sql.WHERE("p.progress_status IN ('success', 'fail')");
            } else {
                sql.WHERE("p.progress_status IN ('ready', 'ongoing')");
            }
        }

        return sql.ORDER_BY("s.processed_at DESC", "s.support_id DESC").toString();
    }


    public String findMySupportById(@Param("supportId") Long supportId) {
        return mySupportSelect()
                .WHERE("s.support_id = #{supportId}")
                .toString();
    }

    private SQL mySupportSelect() {
        return new SQL()
                .SELECT("s.support_id", "s.user_id", "s.reward_count", "s.processed_at", "s.cancel_status",
                        "r.reward_id", "r.title AS reward_title", "r.price",
                        "p.project_id", "p.title AS project_title", "p.progress_status",
                        "rv.review_id")
                .FROM("support s")
                .JOIN("reward r ON r.reward_id = s.reward_id")
                .JOIN("project p ON p.project_id = r.project_id")
                .LEFT_OUTER_JOIN("review rv ON rv.support_id = s.support_id");
    }

    // 리워드 취소

    /**
     * 후원 한 건을 잠그고 조회 (SELECT ... FOR UPDATE).
     * 같은 후원을 두 번 동시에 취소하는 요청이 들어와도 한 번만 취소되도록 한다.
     */
    public String findSupportForUpdate(@Param("supportId") Long supportId) {
        return findSupportById(supportId) + " FOR UPDATE";
    }

    /**
     * 후원 취소: cancel_status 를 TRUE 로 바꾼다.
     * 아직 취소되지 않은 본인 후원만 바뀌도록 조건을 건다.
     */
    public String cancelSupport() {
        return new SQL()
                .UPDATE("support")
                .SET("cancel_status = TRUE")
                .WHERE("support_id = #{support.supportId}",
                        "user_id = #{support.userId}",
                        "cancel_status = FALSE")
                .toString();
    }
}
