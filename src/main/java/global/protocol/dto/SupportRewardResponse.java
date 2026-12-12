package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 리워드 신청 성공
 * HandlingCode: SUPPORT_REWARD   SuccessCode: SUPPORT_REWARD_OK   방향: 서버 -> 클라이언트
 *
 * 실패 시에는 이 DTO를 보내지 않고 ErrorCode 만 보낸다.
 * 설계 문서 응답 항목: 신청 프로젝트 이름&ID, 신청 리워드 이름&ID, 신청 시간
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRewardResponse {
    // 새로 생성된 후원 ID (@SelectKey 로 받은 값)
    private long supportId;

    private long projectId;
    @Builder.Default
    private String projectName = "";

    private long rewardId;
    @Builder.Default
    private String rewardName = "";

    private int rewardCount;

    // 후원 금액 (리워드 가격 x 신청 개수)
    private long amount;

    // 신청 직후의 리워드 잔여 수량
    private int remainQty;

    // 신청 일시 "yyyy-MM-dd HH:mm:ss" */
    @Builder.Default
    private String supportedAt = "";
}
