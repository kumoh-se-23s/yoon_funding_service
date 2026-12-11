package funding.global.protocol.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 후원 내역 조회 (서포터 마이페이지)
 * command: MY_SUPPORT_LIST   방향: 클라이언트 -> 서버
 *
 * 필드가 없다. 서버가 로그인한 서포터의 내역을 조회한다.
 * 신청 상태인 후원만 반환한다 (취소된 후원은 제외).
 */
@Data
@NoArgsConstructor
public class MySupportListRequest {
}
