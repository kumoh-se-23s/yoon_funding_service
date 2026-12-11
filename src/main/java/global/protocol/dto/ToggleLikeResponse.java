package funding.global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 좋아요 / 좋아요 취소 성공
 * command: TOGGLE_LIKE   방향: 서버 -> 클라이언트 (성공 시에만)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ToggleLikeResponse {
    /** 대상 프로젝트 ID */
    private long projectId;
    /** 처리 후 내가 좋아요를 누른 상태인가 (true=좋아요 등록됨, false=취소됨) */
    private boolean liked;
    /** 처리 후 프로젝트의 전체 좋아요 수 */
    private int likeCount;
}
