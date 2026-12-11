package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 리워드 신청 성공
 * command: SUPPORT_REWARD   방향: 서버 -> 클라이언트 (성공 시에만)
 * 실패 시에는 이 DTO를 보내지 않고 ErrorCode 이름만 보낸다.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SupportRewardResponse {
    private long supportId;
    private String projectName = "";
    private String rewardName = "";

    /** 후원 금액 */
    private long amount;
    /** 신청 직후의 리워드 잔여 수량 (수량 제한이 없으면 UNLIMITED) */
    private int remainQty;
    /** 신청 일시 "yyyy-MM-dd HH:mm:ss" */
    private String supportedAt = "";
}
