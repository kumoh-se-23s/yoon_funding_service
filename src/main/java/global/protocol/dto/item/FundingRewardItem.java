package global.protocol.dto.item;

// 펀딩 현황의 리워드 한 줄
public record FundingRewardItem(
        long rewardId,
        String title,
        long price,
        int totalCount,
        long appliedQuantity,
        long remainingQuantity,
        long fundedAmount
) { }
