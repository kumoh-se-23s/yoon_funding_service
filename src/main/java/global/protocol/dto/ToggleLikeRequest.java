package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 좋아요 / 좋아요 취소 (서포터)
 * HandlingCode: TOGGLE_LIKE   방향: 클라이언트 -> 서버
 *
 * "좋아요"와 "취소"를 구분해서 보내지 않는다 (검사 방식). 서버가 현재 상태를 보고 반대로 바꾼다.
 * 서포터당 프로젝트 하나에 좋아요는 최대 1개이며, 후원 여부와 무관하다.
 *
 * 이벤트 흐름: 프로젝트 기본 조회 -> 프로젝트 상세보기 -> 좋아요 옵션
 *
 * 서포터 ID(토큰)는 보내지 않는다. 서버가 세션의 로그인 사용자로 처리한다.
 *
 * 실패 유형(ErrorCode): ONLY_SUPPORTER, INVALID_INPUT (프로젝트 ID 누락),
 *                     PROJECT_NOT_FOUND, PROJECT_NOT_APPROVED (승인되지 않은 프로젝트)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ToggleLikeRequest {
    private long projectId;
}
