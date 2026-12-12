package global.protocol.dto.item;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 리뷰 한 건. GetReviewResponse 안에서만 사용한다.
 * 설계 문서 항목: 서포터 ID & 서포터 닉네임, 별점, 생성 날짜, 후기 내용 (+ 검사표: 리워드명)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewItem {
    private long reviewId;

    /** 리뷰를 쓴 서포터 */
    private long supporterId;
    @Builder.Default
    private String supporterNickname = "";

    /** 서포터가 후원한 리워드 */
    @Builder.Default
    private String rewardName = "";

    /**
     * 별점. 새로 등록하는 리뷰는 1~5 정수지만, DB 컬럼이 DECIMAL(2,1) 이라
     * 기존 사전 데이터에는 4.5 같은 값이 있을 수 있어 double 로 보낸다.
     */
    private double rating;

    @Builder.Default
    private String content = "";

    /** 작성 일시 "yyyy-MM-dd HH:mm:ss" */
    @Builder.Default
    private String createdAt = "";
}
