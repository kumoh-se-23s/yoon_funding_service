package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 리뷰 등록 성공
 * HandlingCode: WRITE_REVIEW   SuccessCode: WRITE_REVIEW_OK   방향: 서버 -> 클라이언트
 *
 * 실패 시에는 이 DTO를 보내지 않고 ErrorCode 만 보낸다.
 * 설계 문서 응답 항목: 등록 시간, 해당 프로젝트 이름&ID  (+ 검사표: 리워드명/별점/리뷰)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WriteReviewResponse {
    private long reviewId;

    private long supportId;

    private long projectId;
    @Builder.Default
    private String projectName = "";

    @Builder.Default
    private String rewardName = "";

    private int rating;
    @Builder.Default
    private String content = "";

    // 등록 일시 "yyyy-MM-dd HH:mm:ss"
    @Builder.Default
    private String createdAt = "";
}
