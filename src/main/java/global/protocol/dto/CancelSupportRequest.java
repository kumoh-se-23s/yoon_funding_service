package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 리워드 신청 취소 (서포터)
 * HandlingCode: CANCEL_SUPPORT   방향: 클라이언트 -> 서버
 *
 * 이벤트 흐름: 후원 내역 조회(MY_SUPPORT_LIST) -> 취소할 후원 선택 -> 취소
 *
 * 후원 ID 하나로 신청 건(프로젝트, 리워드)을 특정할 수 있으므로 projectId/rewardId 는 보내지 않는다.
 * 서포터 ID(토큰)도 보내지 않는다. 서버가 세션의 로그인 사용자로 "본인 후원인지" 검사한다.
 *
 * 실패 유형(ErrorCode): ONLY_SUPPORTER, INVALID_INPUT,
 *                     SUPPORT_NOT_FOUND (없는 후원 ID / 본인 후원 아님 / 이미 취소됨),
 *                     PROJECT_NOT_ONGOING (마감된 프로젝트는 취소 불가)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CancelSupportRequest {
    private long supportId;
}
