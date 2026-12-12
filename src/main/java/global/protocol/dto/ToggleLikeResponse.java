package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 좋아요 / 좋아요 취소 성공
 * HandlingCode: TOGGLE_LIKE   SuccessCode: TOGGLE_LIKE_OK   방향: 서버 -> 클라이언트 (성공 시에만)
 *
 * 실패 시에는 이 DTO를 보내지 않고 ErrorCode 만 보낸다.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToggleLikeResponse {
    private long projectId;
    @Builder.Default
    private String projectName = "";

    // 처리 후 내가 좋아요를 누른 상태인가 (true=좋아요 등록됨, false=취소됨)
    private boolean liked;

    // 처리 후 프로젝트의 전체 좋아요 수
    private int likeCount;

    // 등록되거나 취소된 좋아요 ID
    private long likeId;

    // 처리 시각 "yyyy-MM-dd HH:mm:ss"
    @Builder.Default
    private String processedAt = "";
}
