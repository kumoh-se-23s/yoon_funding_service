package global.protocol.dto.item;

import java.time.LocalDateTime;

// 펀딩 현황의 후원 한 건 (배송 정보 포함 -> 메이커 본인만 볼 수 있음)
public record FundingSupporterItem(
        long supportId,
        long userId,
        String supporterName,
        String supporterNickname,
        String rewardTitle,
        int rewardCount,
        LocalDateTime processedAt,
        String recipientName,
        String recipientContact,
        String deliveryAddress,
        String deliveryDetailAddress
) { }
