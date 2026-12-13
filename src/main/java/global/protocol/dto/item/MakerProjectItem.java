package global.protocol.dto.item;

import java.time.LocalDateTime;

/** 메이커 본인 목록의 한 건. 집계하지 않은 fundedAmount와 likeCount는 null일 수 있다. */
public record MakerProjectItem(
        Long projectId, Long userId, String title, String subtitle, String introduction,
        String itemInfo, Long goalAmount, String category, String approvalStatus,
        String progressStatus, LocalDateTime fundingStartAt, LocalDateTime fundingEndAt,
        LocalDateTime paymentDueAt, LocalDateTime deliveryStartAt, Long fundedAmount, Long likeCount) { }
