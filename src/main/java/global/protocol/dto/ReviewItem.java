package funding.global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 리뷰 한 건. GetReviewResponse 안에서만 사용한다.
 * 리뷰 한 건에 여러 유형의 데이터(작성자, 리워드, 별점, 내용, 일시)를 함께 담는다.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReviewItem {
    /** 리뷰 ID */
    private long reviewId;
    /** 작성자 이름 (서버가 마스킹해서 보냄. 예: "홍*동") */
    private String writerName = "";
    /** 작성자가 신청한 리워드명 */
    private String rewardName = "";
    /** 별점 1~5 */
    private int rating;
    /** 리뷰 내용 */
    private String content = "";
    /** 작성 일시 "yyyy-MM-dd HH:mm:ss" */
    private String createdAt = "";
}
