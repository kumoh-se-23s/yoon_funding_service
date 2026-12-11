package funding.global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 리워드 신청 취소 성공
 * command: CANCEL_SUPPORT   방향: 서버 -> 클라이언트 (성공 시에만)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CancelSupportResponse {
    /** 취소된 후원 ID */
    private long supportId;
    /** 프로젝트명 */
    private String projectName = "";
    /** 취소된 리워드명 */
    private String rewardName = "";
    /** 취소(환불) 금액 */
    private long refundAmount;
    /** 취소 반영 후 리워드 잔여 수량 (수량 제한이 없으면 -1) */
    private int remainQty;
}
