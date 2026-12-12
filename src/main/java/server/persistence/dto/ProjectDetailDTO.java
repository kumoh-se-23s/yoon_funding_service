package server.persistence.dto;

import lombok.*;

import java.time.LocalDateTime;

/**
 * 프로젝트 상세보기 조회 결과 (project + 메이커 닉네임 + 모인 금액/후원자 수/좋아요 수).
 * ProjectDetailMapper 의 결과 매핑 "projectDetailMap" 으로 채워진다.
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectDetailDTO {
    private Long projectId;
    private Long makerId;
    private String makerNickname;

    private String title;
    private String subtitle;
    private String introduction;
    private String itemInfo;
    private Long goalAmount;
    private String category;

    private LocalDateTime fundingStartAt;
    private LocalDateTime fundingEndAt;
    private LocalDateTime paymentDueAt;
    private LocalDateTime deliveryStartAt;

    private String approvalStatus;
    private String progressStatus;

    /** 모인 금액 (취소 제외) */
    private Long currentAmount;
    /** 후원자 수 (취소 제외, 중복 제외) */
    private Integer supporterCount;
    private Integer likeCount;
}
