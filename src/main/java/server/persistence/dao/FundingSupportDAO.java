package server.persistence.dao;

import org.apache.ibatis.session.SqlSession;
import server.persistence.dto.FundingSupportDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.MySupportDTO;
import server.persistence.dto.UserDTO;
import server.persistence.mapper.SupportMapper;

import java.sql.*;
import java.util.List;

public class FundingSupportDAO {

    private SupportMapper mapper(SqlSession session) {
        return session.getMapper(SupportMapper.class);
    }

    // MyBatis - 리워드 신청 / 동시성 제어
    // 리워드 행을 잠그고 조회 (SELECT ... FOR UPDATE). 없으면 null
    public RewardDTO lockReward(SqlSession session, Long rewardId) {
        return mapper(session).lockRewardForUpdate(rewardId);
    }

    /**
     * 리워드 잔여 수량 - 신청/취소 트랜잭션 안에서 사용.
     * 리워드 행을 FOR UPDATE 로 잠근 뒤 호출해야 하며, FOR SHARE 로 최신 commit 값을 읽는다.
     */
    public int getRemainStockLocked(SqlSession session, RewardDTO reward) {
        int total = reward.getTotalCount() == null ? 0 : reward.getTotalCount();
        return total - mapper(session).sumActiveRewardCountForShare(reward.getRewardId());
    }

    public ProjectDTO findProjectStatus(SqlSession session, Long projectId) {
        return mapper(session).findProjectStatus(projectId);
    }

    public UserDTO findUserForDelivery(SqlSession session, Long userId) {
        return mapper(session).findUserForDelivery(userId);
    }

    // 이 서포터가 이 프로젝트에 이미 신청한 후원이 있는가
    public boolean hasActiveSupportInProject(SqlSession session, Long userId, Long projectId) {
        return mapper(session).countActiveSupportInProject(userId, projectId) > 0;
    }

    /**
     * 후원 등록 후 @SelectKey 로 받은 새 support_id 를 반환한다.
     * INSERT 된 행이 없으면 null.
     */
    public Long insertSupport(SqlSession session, FundingSupportDTO support) {
        int affected = mapper(session).insertSupport(support);
        return affected == 1 ? support.getSupportId() : null;
    }

    // 리워드 소진 상태 갱신 후, @SelectKey 로 확인한 reward_id 를 반환한다. 갱신된 행이 없으면 null
    public Long updateSoldOutStatus(SqlSession session, Long rewardId, boolean soldOut) {
        RewardDTO param = RewardDTO.builder().rewardId(rewardId).soldOutStatus(soldOut).build();
        int affected = mapper(session).updateSoldOutStatus(param);
        return affected == 1 ? param.getRewardId() : null;
    }

    public FundingSupportDTO findSupportById(SqlSession session, Long supportId) {
        return mapper(session).findSupportById(supportId);
    }

    // MyBatis - 후원 내역 조회

    /**
     * 서포터의 후원 내역 (취소 제외, 신청일 최신순)
     * @param closed null=전체, false=진행 중 프로젝트만, true=마감 프로젝트만 (동적 쿼리)
     */
    public List<MySupportDTO> findMySupports(SqlSession session, Long userId, Boolean closed) {
        return mapper(session).findMySupports(userId, closed);
    }

    // 후원 한 건 (프로젝트·리워드·리뷰 여부 포함). 없으면 null
    public MySupportDTO findMySupportById(SqlSession session, Long supportId) {
        return mapper(session).findMySupportById(supportId);
    }

    // -- MyBatis - 리워드 취소 --

    // 후원 행을 잠그고 조회. 없으면 null
    public FundingSupportDTO lockSupport(SqlSession session, Long supportId) {
        return mapper(session).findSupportForUpdate(supportId);
    }

    /**
     * 후원 취소 후, @SelectKey 로 확인한 취소된 support_id 를 반환한다.
     * 조건(본인 후원 + 미취소)에 맞는 행이 없어 취소되지 않았으면 null.
     */
    public Long cancelSupport(SqlSession session, Long supportId, Long userId) {
        FundingSupportDTO param = FundingSupportDTO.builder().supportId(supportId).userId(userId).build();
        int affected = mapper(session).cancelSupport(param);
        return affected == 1 ? param.getSupportId() : null;
    }

    // JDBC (유지) - 다른 코드와의 호환용

    public Long insert(Connection conn, FundingSupportDTO support)
            throws SQLException {

        if (support.getRewardCount() < 1) {
            throw new IllegalArgumentException("신청 수량은 1개 이상이어야 합니다.");
        }

        String sql = """
            INSERT INTO support(
                reward_id, user_id, reward_count, processed_at,
                recipient_name, recipient_contact,
                delivery_address, delivery_detail_address, cancel_status
            )
            VALUES (?, ?, ?, COALESCE(?, NOW()), ?, ?, ?, ?, ?)
            """;

        try (PreparedStatement pstmt = conn.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setLong(1, support.getRewardId());
            pstmt.setLong(2, support.getUserId());
            pstmt.setInt(3, support.getRewardCount());
            pstmt.setObject(4, support.getProcessedAt());
            pstmt.setString(5, support.getRecipientName());
            pstmt.setString(6, support.getRecipientContact());
            pstmt.setString(7, support.getDeliveryAddress());
            pstmt.setString(8, support.getDeliveryDetailAddress());
            pstmt.setBoolean(9, support.isCancelStatus());

            pstmt.executeUpdate();
            return ProjectDAO.generatedKey(pstmt);
        }
    }
}
