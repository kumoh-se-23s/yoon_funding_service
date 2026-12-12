package server.persistence.mapper;

import org.apache.ibatis.annotations.*;
import server.persistence.dto.ReviewWithNickNameDTO;
import server.persistence.dto.ReviewDTO;
import server.persistence.provider.ReviewSqlProvider;

import java.util.List;

/**
 * 리뷰(review) MyBatis Mapper
 *
 *  - SQL 문         : ReviewSqlProvider
 *  - DML 결과 식별자 : @SelectKey
 */
public interface ReviewMapper {

    // 이 후원에 등록된 리뷰 수 (0 또는 1)
    @SelectProvider(type = ReviewSqlProvider.class, method = "countBySupportId")
    int countBySupportId(@Param("supportId") Long supportId);

    @InsertProvider(type = ReviewSqlProvider.class, method = "insertReview")
    @SelectKey(statement = "SELECT LAST_INSERT_ID()",
            keyProperty = "review.reviewId", before = false, resultType = Long.class)
    int insertReview(@Param("review") ReviewDTO review);

    @SelectProvider(type = ReviewSqlProvider.class, method = "findReviewById")
    @Results(id = "reviewMap", value = {
            @Result(property = "reviewId", column = "review_id", id = true),
            @Result(property = "supportId", column = "support_id"),
            @Result(property = "content", column = "content"),
            @Result(property = "score", column = "score"),
            @Result(property = "createdAt", column = "created_at")
    })
    ReviewDTO findReviewById(@Param("reviewId") Long reviewId);


    @SelectProvider(type = ReviewSqlProvider.class, method = "findReviewsByProject")
    @Results(id = "projectReviewMap", value = {
            @Result(property = "reviewId", column = "review_id", id = true),
            @Result(property = "supportId", column = "support_id"),
            @Result(property = "score", column = "score"),
            @Result(property = "content", column = "content"),
            @Result(property = "createdAt", column = "created_at"),
            @Result(property = "supporterId", column = "supporter_id"),
            @Result(property = "supporterNickname", column = "supporter_nickname"),
            @Result(property = "rewardTitle", column = "reward_title")
    })
    List<ReviewWithNickNameDTO> findReviewsByProject(@Param("projectId") Long projectId);
}
