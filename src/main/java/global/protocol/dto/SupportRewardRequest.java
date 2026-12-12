package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 리워드 신청 (서포터)
 * HandlingCode: SUPPORT_REWARD   방향: 클라이언트 -> 서버
 *
 * 이벤트 흐름: 프로젝트 조회 -> 프로젝트 상세보기 -> 리워드 신청
 *
 * - 서포터 ID(토큰)는 보내지 않는다. 서버가 연결(세션)에 저장해 둔 로그인 사용자를 사용한다.
 * - projectId 는 상세보기에서 보고 있던 프로젝트이며, 서버는 rewardId 가 이 프로젝트 소속인지 검사한다.
 * - 배송정보(수령인 이름/연락처/주소/상세주소)를 비워 보내면 서버가 회원 정보의 값으로 채운다.
 *   회원 정보에도 없으면 INVALID_INPUT 으로 실패한다.
 *
 * 실패 유형(ErrorCode): ONLY_SUPPORTER, PROJECT_NOT_FOUND, PROJECT_NOT_APPROVED, PROJECT_NOT_ONGOING,
 *                     REWARD_NOT_FOUND, REWARD_NOT_IN_PROJECT, OUT_OF_STOCK, ALREADY_SUPPORTED, INVALID_INPUT
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRewardRequest {
    private long projectId;

    private long rewardId;

    // 신청 개수 (1 이상) - 하나의 리워드를 여러 개 신청할 수 있다
    @Builder.Default
    private int rewardCount = 1;

    // 배송정보 (빈 문자열이면 회원 정보 사용)
    @Builder.Default
    private String recipientName = "";
    @Builder.Default
    private String recipientContact = "";
    @Builder.Default
    private String deliveryAddress = "";
    @Builder.Default
    private String deliveryDetailAddress = "";
}
