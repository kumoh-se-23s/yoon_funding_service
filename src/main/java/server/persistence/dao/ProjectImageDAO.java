package server.persistence.dao;

import server.persistence.dto.ProjectImageDTO;

import java.sql.*;

public class ProjectImageDAO {

    public Long insert(Connection conn, ProjectImageDTO image) throws SQLException {
        // created_at이 null이면 COALESCE로 현재 시각을 넣음 (DB 기본값과 같은 효과)
        String sql = "INSERT INTO project_image(project_id, img_blob, is_thumbnail, sort_order, created_at) "
                + "VALUES(?, ?, ?, ?, COALESCE(?, NOW()))";

        try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setLong(1, image.getProjectId());
            pstmt.setBytes(2, image.getImgBlob());
            pstmt.setBoolean(3, image.isThumbnail());
            pstmt.setInt(4, image.getSortOrder());
            pstmt.setObject(5, image.getCreatedAt());

            pstmt.executeUpdate();
            return ProjectDAO.generatedKey(pstmt);
        }
    }

public int countThumbnails(Connection conn, Long projectId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM project_image WHERE project_id = ? AND is_thumbnail = TRUE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public byte[] findThumbnailBytes(Connection conn, Long projectId) throws SQLException {
        String sql = """
                SELECT img_blob FROM project_image
                WHERE project_id = ? AND is_thumbnail = TRUE
                ORDER BY image_id LIMIT 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBytes("img_blob") : null;
            }
        }
    }

    public int replaceThumbnail(Connection conn, Long projectId, byte[] bytes) throws SQLException {
        String sql = """
                UPDATE project_image SET img_blob = ?
                WHERE project_id = ? AND is_thumbnail = TRUE
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBytes(1, bytes);
            ps.setLong(2, projectId);
            return ps.executeUpdate();
        }
    }
}
