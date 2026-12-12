package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 리워드 신청 취소 성공
 * HandlingCode: CANCEL_SUPPORT   SuccessCode: CANCEL_SUPPORT_OK   방향: 서버 -> 클라이언트
 *
 * 실패 시에는 이 DTO를 보내지 않고 ErrorCode 만 보낸다.
 * 응답 항목: 취소 프로젝트 이름&ID, 취소 리워드 이름&ID, 취소 시간
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelSupportResponse {
    private long supportId;

    private long projectId;
    @Builder.Default
    private String projectName = "";

    private long rewardId;
    @Builder.Default
    private String rewardName = "";

    private int rewardCount;

    // 취소(환불) 금액 = 리워드 가격 x 개수
    private long refundAmount;

    // 취소 반영 후 리워드 잔여 수량
    private int remainQty;

    // 취소 처리 시간 "yyyy-MM-dd HH:mm:ss"
    @Builder.Default
    private String canceledAt = "";
}
