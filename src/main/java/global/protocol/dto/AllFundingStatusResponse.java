package global.protocol.dto;

import global.protocol.dto.item.FundingSummaryItem;

import java.util.List;

public record AllFundingStatusResponse(List<FundingSummaryItem> items) { }
