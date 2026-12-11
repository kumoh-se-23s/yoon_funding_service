package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 리뷰 한 건. GetReviewResponse 안에서만 사용한다.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReviewItem {
    private long reviewId;
    private String writerName = "";
    private String rewardName = "";

    /** 별점 1~5 */
    private int rating;
    private String content = "";

    /** 작성 일시 "yyyy-MM-dd HH:mm:ss" */
    private String createdAt = "";
}
