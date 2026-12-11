package server.persistence.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RewardFundingStatusDTO {
    private Long rewardId;
    private String title;
    private Long price;
    private int totalCount;
    private long appliedQuantity;
    private long remainingQuantity;
    private long fundedAmount;
}