package server.persistence.dao;

import server.persistence.dto.AdminFundingStatusDTO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class AdminFundingStatusDAO {
    public List<AdminFundingStatusDTO> findAll(Connection conn, int sort)
            throws SQLException {

        String orderBy = switch (sort) {
            case 1 -> "p.project_id DESC";
            case 2 -> "funded_amount DESC, p.project_id DESC";
            case 3 -> "funded_amount ASC, p.project_id DESC";
            case 4 -> "achievement_rate DESC, p.project_id DESC";
            case 5 -> "achievement_rate ASC, p.project_id DESC";
            case 6 -> "supporter_count DESC, p.project_id DESC";
            case 7 -> "supporter_count ASC, p.project_id DESC";
            default -> throw new IllegalArgumentException("잘못된 정렬 기준입니다.");
        };

        String sql = """
            SELECT p.project_id, p.title, p.goal_amount,
                   COALESCE(f.funded_amount, 0) AS funded_amount,
                   COALESCE(100.00000000 * f.funded_amount / NULLIF(p.goal_amount, 0), 0)
                       AS achievement_rate,
                   COALESCE(f.supporter_count, 0) AS supporter_count
            FROM project p
            LEFT JOIN (
                SELECT r.project_id,
                       SUM(r.price * s.reward_count) AS funded_amount,
                       COUNT(DISTINCT s.user_id) AS supporter_count
                FROM reward r
                JOIN support s ON s.reward_id = r.reward_id
                WHERE s.cancel_status = FALSE
                GROUP BY r.project_id
            ) f ON f.project_id = p.project_id
            ORDER BY
            """ + orderBy;

        List<AdminFundingStatusDTO> projects = new ArrayList<>();

        try (PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                projects.add(new AdminFundingStatusDTO(
                        rs.getLong("project_id"),
                        rs.getString("title"),
                        rs.getLong("goal_amount"),
                        rs.getLong("funded_amount"),
                        rs.getBigDecimal("achievement_rate"),
                        rs.getLong("supporter_count")
                ));
            }
        }

        return projects;
    }
}