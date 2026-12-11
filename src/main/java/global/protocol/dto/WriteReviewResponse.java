package funding.global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 리뷰 등록 성공
 * command: WRITE_REVIEW   방향: 서버 -> 클라이언트 (성공 시에만)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WriteReviewResponse {
    /** 생성된 리뷰 ID */
    private long reviewId;
    /** 프로젝트명 */
    private String projectName = "";
    /** 리워드명 */
    private String rewardName = "";
    /** 등록된 별점 */
    private int rating;
    /** 등록된 리뷰 내용 */
    private String content = "";
    /** 등록 일시 "yyyy-MM-dd HH:mm:ss" */
    private String createdAt = "";
}
