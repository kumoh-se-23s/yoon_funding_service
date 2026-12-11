package funding.global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 리워드 신청 (서포터)
 * command: SUPPORT_REWARD   방향: 클라이언트 -> 서버
 *
 * 서포터 ID는 보내지 않는다. 서버가 연결(세션)에 저장해 둔 로그인 사용자를 사용한다.
 * 프로젝트 ID도 보내지 않는다. 서버가 rewardId로 프로젝트를 찾는다.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SupportRewardRequest {
    /** 신청할 리워드 ID */
    private long rewardId;
    /** 배송지 (빈 문자열이면 INVALID_INPUT) */
    private String deliveryAddress = "";
}
