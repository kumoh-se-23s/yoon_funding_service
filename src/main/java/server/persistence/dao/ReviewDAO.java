package server.persistence.dao;

import org.apache.ibatis.session.SqlSession;
import server.persistence.dto.ReviewWithNickNameDTO;
import server.persistence.dto.ReviewDTO;
import server.persistence.mapper.ReviewMapper;

import java.sql.*;
import java.util.List;


public class ReviewDAO {

    private ReviewMapper mapper(SqlSession session) {
        return session.getMapper(ReviewMapper.class);
    }

    // 리뷰 등록

    public boolean existsBySupportId(SqlSession session, Long supportId) {
        return mapper(session).countBySupportId(supportId) > 0;
    }

    public Long insertReview(SqlSession session, ReviewDTO review) {
        int affected = mapper(session).insertReview(review);
        return affected == 1 ? review.getReviewId() : null;
    }

    public ReviewDTO findReviewById(SqlSession session, Long reviewId) {
        return mapper(session).findReviewById(reviewId);
    }

    // 리뷰 조회

    public List<ReviewWithNickNameDTO> findReviewsByProject(SqlSession session, Long projectId) {
        return mapper(session).findReviewsByProject(projectId);
    }

    // JDBC (유지) - 다른 코드와의 호환용
     public Long insert(Connection conn, ReviewDTO review) throws SQLException {
        String sql = "INSERT INTO review(support_id, content, score, created_at) "
                + "VALUES(?, ?, ?, COALESCE(?, NOW()))";

        try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setLong(1, review.getSupportId());
            pstmt.setString(2, review.getContent());
            pstmt.setBigDecimal(3, review.getScore());
            pstmt.setObject(4, review.getCreatedAt());

            pstmt.executeUpdate();
            return ProjectDAO.generatedKey(pstmt);
        }
    }
}
