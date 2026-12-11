package global.protocol.dto;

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
    private long reviewId;
    private String projectName = "";
    private String rewardName = "";

    private int rating;
    private String content = "";

    /** 등록 일시 "yyyy-MM-dd HH:mm:ss" */
    private String createdAt = "";
}
