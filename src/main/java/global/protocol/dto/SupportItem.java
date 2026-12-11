package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 후원 내역 한 줄. MySupportListResponse 안에서만 사용한다.
 *
 * 취소와 리뷰 등록에 필요한 supportId를 함께 보낸다.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SupportItem {
    /** 후원 ID (취소, 리뷰 등록 요청에 사용) */
    private long supportId;

    private long projectId;
    private String projectName = "";
    private String rewardName = "";
    private long amount;

    /** 신청 일시 "yyyy-MM-dd HH:mm:ss" */
    private String supportedAt = "";

    /** 펀딩 상태 FundingState.name() */
    private String fundingState = "";

    /** 리뷰 작성 여부 */
    private boolean reviewed;
    /**
     * 지금 리뷰를 쓸 수 있는가 (서버 계산: 펀딩 성공 && 아직 리뷰 없음).
     * 클라이언트는 "리뷰 등록" 메뉴 노출 여부에만 쓰고, 최종 검사는 서버가 한다.
     */
    private boolean reviewable;
}
