package server.persistence.dto;

import lombok.*;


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

    // 신청된 개수 (취소 제외)
    private Integer appliedCount;
}
