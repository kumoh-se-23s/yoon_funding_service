package server.persistence.mapper;

import org.apache.ibatis.annotations.*;
import server.persistence.dto.FundingSupportDTO;
import server.persistence.dto.MySupportDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.UserDTO;
import server.persistence.provider.SupportSqlProvider;

import java.util.List;

public interface SupportMapper {

    // --리워드--

    @SelectProvider(type = SupportSqlProvider.class, method = "lockRewardForUpdate")
    @Results(id = "rewardMap", value = {
            @Result(property = "rewardId", column = "reward_id", id = true),
            @Result(property = "projectId", column = "project_id"),
            @Result(property = "title", column = "title"),
            @Result(property = "content", column = "content"),
            @Result(property = "totalCount", column = "total_count"),
            @Result(property = "price", column = "price"),
            @Result(property = "soldOutStatus", column = "sold_out_status")
    })
    RewardDTO lockRewardForUpdate(@Param("rewardId") Long rewardId);

    // 리워드 신청 수량 합계 (취소 제외, FOR SHARE - 신청 트랜잭션 안에서 최신 commit 값 읽기)
    @SelectProvider(type = SupportSqlProvider.class, method = "sumActiveRewardCountForShare")
    int sumActiveRewardCountForShare(@Param("rewardId") Long rewardId);

    /**
     * 리워드 소진 상태 갱신.
     * @SelectKey(before=false): UPDATE 후 갱신된 행의 reward_id 를 다시 조회해 reward.rewardId 에 담는다.
     *                           → 반환값(영향받은 행 수)과 함께 "어느 리워드가 갱신됐는지"를 알 수 있다.
     */
    @UpdateProvider(type = SupportSqlProvider.class, method = "updateSoldOutStatus")
    @SelectKey(statement = "SELECT reward_id FROM reward WHERE reward_id = #{reward.rewardId}",
            keyProperty = "reward.rewardId", before = false, resultType = Long.class)
    int updateSoldOutStatus(@Param("reward") RewardDTO reward);

    // -- 프로젝트 / 사용자 (신청 검증용) --

    @SelectProvider(type = SupportSqlProvider.class, method = "findProjectStatus")
    @Results(id = "projectStatusMap", value = {
            @Result(property = "projectId", column = "project_id", id = true),
            @Result(property = "userId", column = "user_id"),
            @Result(property = "title", column = "title"),
            @Result(property = "approvalStatus", column = "approval_status"),
            @Result(property = "progressStatus", column = "progress_status")
    })
    ProjectDTO findProjectStatus(@Param("projectId") Long projectId);

    @SelectProvider(type = SupportSqlProvider.class, method = "findUserForDelivery")
    @Results(id = "deliveryUserMap", value = {
            @Result(property = "userId", column = "user_id", id = true),
            @Result(property = "role", column = "role"),
            @Result(property = "name", column = "name"),
            @Result(property = "contact", column = "contact"),
            @Result(property = "address", column = "address"),
            @Result(property = "detailAddress", column = "detail_address")
    })
    UserDTO findUserForDelivery(@Param("userId") Long userId);

    // -- 후원 --

    // 이 서포터가 이 프로젝트에 신청 중인 후원 수
    @SelectProvider(type = SupportSqlProvider.class, method = "countActiveSupportInProject")
    int countActiveSupportInProject(@Param("userId") Long userId, @Param("projectId") Long projectId);

    /**
     * 후원 등록.
     * @SelectKey(before=false): INSERT 직후 LAST_INSERT_ID() 로 새 support_id 를 받아 support.supportId 에 담는다.
     */
    @InsertProvider(type = SupportSqlProvider.class, method = "insertSupport")
    @SelectKey(statement = "SELECT LAST_INSERT_ID()",
            keyProperty = "support.supportId", before = false, resultType = Long.class)
    int insertSupport(@Param("support") FundingSupportDTO support);

    @SelectProvider(type = SupportSqlProvider.class, method = "findSupportById")
    @Results(id = "supportMap", value = {
            @Result(property = "supportId", column = "support_id", id = true),
            @Result(property = "rewardId", column = "reward_id"),
            @Result(property = "userId", column = "user_id"),
            @Result(property = "rewardCount", column = "reward_count"),
            @Result(property = "processedAt", column = "processed_at"),
            @Result(property = "recipientName", column = "recipient_name"),
            @Result(property = "recipientContact", column = "recipient_contact"),
            @Result(property = "deliveryAddress", column = "delivery_address"),
            @Result(property = "deliveryDetailAddress", column = "delivery_detail_address"),
            @Result(property = "cancelStatus", column = "cancel_status")
    })
    FundingSupportDTO findSupportById(@Param("supportId") Long supportId);

    // 후원 내역 조회 (4단위)

    // 서포터의 후원 내역 (동적 쿼리: closed 가 null/false/true 에 따라 조건이 달라짐).
    @SelectProvider(type = SupportSqlProvider.class, method = "findMySupports")
    @Results(id = "mySupportMap", value = {
            @Result(property = "supportId", column = "support_id", id = true),
            @Result(property = "userId", column = "user_id"),
            @Result(property = "rewardCount", column = "reward_count"),
            @Result(property = "processedAt", column = "processed_at"),
            @Result(property = "cancelStatus", column = "cancel_status"),
            @Result(property = "rewardId", column = "reward_id"),
            @Result(property = "rewardTitle", column = "reward_title"),
            @Result(property = "price", column = "price"),
            @Result(property = "projectId", column = "project_id"),
            @Result(property = "projectTitle", column = "project_title"),
            @Result(property = "progressStatus", column = "progress_status"),
            @Result(property = "reviewId", column = "review_id")
    })
    List<MySupportDTO> findMySupports(@Param("userId") Long userId, @Param("closed") Boolean closed);

    // 후원 한 건 (프로젝트·리워드·리뷰 여부 포함)
    @SelectProvider(type = SupportSqlProvider.class, method = "findMySupportById")
    @ResultMap("mySupportMap")
    MySupportDTO findMySupportById(@Param("supportId") Long supportId);

    // 후원 한 건 잠금 조회
    @SelectProvider(type = SupportSqlProvider.class, method = "findSupportForUpdate")
    @ResultMap("supportMap")
    FundingSupportDTO findSupportForUpdate(@Param("supportId") Long supportId);

    /**
     * 후원 취소 (cancel_status = TRUE).
     * @SelectKey(before=false): UPDATE 후 취소된 행의 support_id 를 조회해 support.supportId 에 담는다.
     *   - 취소 조건(본인 후원 + 미취소)에 맞지 않아 바뀐 행이 없으면 반환값(영향받은 행 수)이 0 이다.
     */
    @UpdateProvider(type = SupportSqlProvider.class, method = "cancelSupport")
    @SelectKey(statement = "SELECT support_id FROM support WHERE support_id = #{support.supportId} AND cancel_status = TRUE",
            keyProperty = "support.supportId", before = false, resultType = Long.class)
    int cancelSupport(@Param("support") FundingSupportDTO support);
}
