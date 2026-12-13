package server.persistence.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class FundingResultDAO {
    /** 심사가 먼저 끝난 예약 프로젝트만 시작한다. 이미 종료된 건은 기존 마감 SQL에 맡긴다. */
    public int startReadyProjects(Connection conn) throws SQLException {
        String sql = """
            UPDATE project SET progress_status = 'ongoing'
            WHERE approval_status = 'approved' AND progress_status = 'ready'
              AND funding_start_at <= CURRENT_TIMESTAMP
              AND funding_end_at > CURRENT_TIMESTAMP
            """;
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            return pstmt.executeUpdate();
        }
    }

    public int finalizeEndedProjects(Connection conn) throws SQLException {
        String sql = """
            UPDATE project p
            SET progress_status = CASE
                WHEN COALESCE((
                    SELECT SUM(r.price * s.reward_count)
                    FROM reward r
                    JOIN support s ON s.reward_id = r.reward_id
                    WHERE r.project_id = p.project_id
                      AND s.cancel_status = FALSE
                      AND s.processed_at < p.funding_end_at
                ), 0) >= p.goal_amount THEN 'success'
                ELSE 'fail'
            END
            WHERE p.approval_status = 'approved'
              AND p.progress_status IN ('ready', 'ongoing')
              AND p.funding_start_at IS NOT NULL
              AND p.funding_end_at <= CURRENT_TIMESTAMP
            """;

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            return pstmt.executeUpdate();
        }
    }
}
