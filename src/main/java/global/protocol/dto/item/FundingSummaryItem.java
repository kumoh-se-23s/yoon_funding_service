package global.protocol.dto.item;

import java.math.BigDecimal;

// 전체 펀딩 현황 한 줄
public record FundingSummaryItem(
        long projectId,
        String title,
        long goalAmount,
        long fundedAmount,
        BigDecimal achievementRate,
        long supporterCount
) { }
