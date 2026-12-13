package global.protocol.dto;

import global.protocol.dto.item.FundingRewardItem;
import global.protocol.dto.item.FundingSupporterItem;

import java.time.LocalDateTime;
import java.util.List;

// 프로젝트 하나의 펀딩 현황 -> 프로젝트 요약 + 리워드별 현황 + 후원자/배송 정보
public record FundingStatusResponse(
        long projectId,
        String title,
        long goalAmount,
        long totalFundedAmount,
        String approvalStatus,
        String progressStatus,
        LocalDateTime fundingStartAt,
        LocalDateTime fundingEndAt,
        String deliveryStatus,
        List<FundingRewardItem> rewards,
        List<FundingSupporterItem> supporters
) { }
