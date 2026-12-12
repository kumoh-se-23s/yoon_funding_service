package global.protocol.dto;

import global.protocol.type.SupportListFilter;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 후원 내역 조회 (서포터 마이페이지)
 * HandlingCode: MY_SUPPORT_LIST   방향: 클라이언트 -> 서버
 *
 * 서포터 ID(토큰)는 보내지 않는다. 서버가 세션의 로그인 사용자의 내역을 조회한다.
 * 신청 상태인 후원만 반환한다 (취소된 후원은 제외).
 *
 * 실패 유형(ErrorCode): ONLY_SUPPORTER
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MySupportListRequest {
    // 조회 필터 (null 이면 ALL)
    private SupportListFilter filter = SupportListFilter.ALL;
}
