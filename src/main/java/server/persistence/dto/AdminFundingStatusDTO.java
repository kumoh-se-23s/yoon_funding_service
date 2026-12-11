package server.persistence.dto;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AdminFundingStatusDTO {
    private final long projectId;
    private final String title;
    private final long goalAmount;
    private final long fundedAmount;
    private final BigDecimal achievementRate;
    private final long supporterCount;
}