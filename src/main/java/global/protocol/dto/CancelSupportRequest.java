package funding.global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 리워드 신청 취소 (서포터)
 * command: CANCEL_SUPPORT   방향: 클라이언트 -> 서버
 *
 * 이벤트 흐름: 후원 내역 조회(MY_SUPPORT_LIST) -> 항목 선택 -> 취소
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CancelSupportRequest {
    /** 취소할 후원 ID (SupportItem.supportId) */
    private long supportId;
}
