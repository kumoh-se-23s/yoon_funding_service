package server.persistence.dao;

import server.persistence.dto.FundingSupportDTO;
import server.persistence.dto.SupportDTO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class FundingSupportDAO {

    public int countSupporterByReward(Connection conn, Long rewardID) {
        String sql = """
            SELECT
                Count(user_id)
            FROM funding_support
            WHERE reward_id = ?
              AND cancel_status = FALSE
            GROUP BY user_id
            """;

        int userCount = -1;
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, rewardID);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    userCount =  rs.getInt(1);
                }
            }


            return userCount;
        } catch (SQLException e) {
            System.err.println("후원을 두개 이상 신청하였습니다.");
            throw new RuntimeException(e);
        }
    }

    public List<SupportDTO> findSupports(Connection conn, Long supporterId)
            throws SQLException {

        String sql = """
            SELECT
                fs.support_id,
                fs.user_id,
                r.project_id,
                fs.reward_id,
                r.title AS reward_title,
                p.title AS project_title
            FROM support fs
            JOIN reward r
                ON fs.reward_id = r.reward_id
            JOIN project p
                ON r.project_id = p.project_id
            WHERE fs.user_id = ?
              AND cancel_status = FALSE
            ORDER BY fs.support_id
            """;

        List<SupportDTO> supports = new ArrayList<>();

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, supporterId);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    SupportDTO support = SupportDTO.builder()
                            .supportId(rs.getLong("support_Id"))
                            .userId(rs.getLong("user_id"))
                            .projectId(rs.getLong("project_id"))
                            .rewardId(rs.getLong("reward_id"))
                            .rewardTitle(rs.getString("reward_title"))
                            .projectTitle(rs.getString("project_title"))
                            .build();

                    supports.add(support);
                }
            }
        }

        return supports;
    }

    // 후원 등록 후 생성된 support_id 반환 → 리뷰(review) insert에 사용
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

    public int getRemainStock(Connection conn, Long rewardId) throws RuntimeException{
        String sql = """
            SELECT r.total_count
                       - COALESCE(SUM(fs.reward_count), 0) AS remaining_quantity
            FROM reward r
            LEFT JOIN support fs
                ON fs.reward_id = r.reward_id
                AND fs.cancel_status = FALSE
            WHERE r.reward_id = ?
            GROUP BY r.reward_id, r.total_count
            """;

        int remainStock = -1;
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, rewardId);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    remainStock =  rs.getInt(1);
                }
            }


            return remainStock;
        } catch (SQLException e) {
            System.err.println("후원 신청자 수 조회 실패");
            throw new RuntimeException(e);
        }
    }
}
