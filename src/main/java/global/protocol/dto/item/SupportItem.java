package global.protocol.dto.item;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 후원 내역 한 줄. MySupportListResponse 안에서만 사용한다.
 *
 * 설계 문서 / 검사표 항목:
 *   프로젝트명&ID, 리워드 제목&ID, 후원 금액, 후원 개수, 신청일,
 *   진행상태(진행중/마감), 펀딩상태(진행중/성공/실패), 리뷰 작성 여부
 *
 * 진행상태와 펀딩상태는 fundingState 하나로 표현한다.
 *   ONGOING → 진행상태 "진행중", 펀딩상태 "진행중"
 *   SUCCESS → 진행상태 "마감",   펀딩상태 "성공"
 *   FAILED  → 진행상태 "마감",   펀딩상태 "실패"
 *
 * 취소와 리뷰 등록에 필요한 supportId 를 함께 보낸다.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportItem {
    /** 후원 ID (취소, 리뷰 등록 요청에 사용) */
    private long supportId;

    private long projectId;
    @Builder.Default
    private String projectName = "";

    private long rewardId;
    @Builder.Default
    private String rewardName = "";

    /** 후원 개수 */
    private int rewardCount;

    /** 후원 금액 = 리워드 가격 x 개수 */
    private long amount;

    /** 신청 일시 "yyyy-MM-dd HH:mm:ss" */
    @Builder.Default
    private String supportedAt = "";

    /** 펀딩 상태 FundingState.name() ("ONGOING" / "SUCCESS" / "FAILED") */
    @Builder.Default
    private String fundingState = "";

    /** 리뷰 작성 여부 */
    private boolean reviewed;

    /**
     * 지금 리뷰를 쓸 수 있는가 (서버 계산: 펀딩 성공 && 아직 리뷰 없음).
     * 클라이언트는 "리뷰 등록" 메뉴 노출 여부에만 쓰고, 최종 검사는 서버가 한다.
     */
    private boolean reviewable;

    /** 지금 취소할 수 있는가 (서버 계산: 프로젝트 진행 중). 최종 검사는 서버가 한다. */
    private boolean cancelable;
}
