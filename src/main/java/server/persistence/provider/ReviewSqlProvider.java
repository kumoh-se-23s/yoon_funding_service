package server.persistence.provider;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.jdbc.SQL;

public class ReviewSqlProvider {

    // 리뷰 등록

    /**
     * 이 후원에 이미 리뷰가 있는지 (후원 1건당 리뷰 1개).
     * FOR SHARE: 같은 후원으로 동시에 등록하는 요청이 있어도 최신 commit 값을 읽는다.
     */
    public String countBySupportId(@Param("supportId") Long supportId) {
        return new SQL()
                .SELECT("COUNT(*)")
                .FROM("review")
                .WHERE("support_id = #{supportId}")
                .toString()
                + " FOR SHARE";
    }

    public String insertReview() {
        return new SQL()
                .INSERT_INTO("review")
                .VALUES("support_id", "#{review.supportId}")
                .VALUES("content", "#{review.content}")
                .VALUES("score", "#{review.score}")
                .VALUES("created_at", "#{review.createdAt}")
                .toString();
    }

    // 리뷰 조회 - 메이커

    public String findReviewsByProject(@Param("projectId") Long projectId) {
        return new SQL()
                .SELECT("rv.review_id", "rv.support_id", "rv.score", "rv.content", "rv.created_at",
                        "u.user_id AS supporter_id", "u.nickname AS supporter_nickname",
                        "r.title AS reward_title")
                .FROM("review rv")
                .JOIN("support s ON s.support_id = rv.support_id")
                .JOIN("users u ON u.user_id = s.user_id")
                .JOIN("reward r ON r.reward_id = s.reward_id")
                .WHERE("r.project_id = #{projectId}", "s.cancel_status = FALSE")
                .ORDER_BY("rv.created_at DESC", "rv.review_id DESC")
                .toString();
    }

    public String findReviewById(@Param("reviewId") Long reviewId) {
        return new SQL()
                .SELECT("review_id", "support_id", "content", "score", "created_at")
                .FROM("review")
                .WHERE("review_id = #{reviewId}")
                .toString();
    }
}
