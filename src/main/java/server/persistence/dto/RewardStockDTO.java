package server.persistence.dto;

import lombok.*;

/**
 * 리워드 + 신청된 개수 (프로젝트 상세보기의 리워드 표).
 * ProjectDetailMapper 의 결과 매핑 "rewardStockMap" 으로 채워진다.
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RewardStockDTO {
    private Long rewardId;
    private Long projectId;
    private String title;
    private String content;
    private Long price;
    private Integer totalCount;
    private Boolean soldOutStatus;

    /** 신청된 개수 (취소 제외) */
    private Integer appliedCount;
}
