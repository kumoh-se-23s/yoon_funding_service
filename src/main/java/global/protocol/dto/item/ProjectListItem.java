package global.protocol.dto.item;

import java.time.LocalDateTime;

// 프로젝트 목록 한 줄 (카테고리, 진행 상태는 서버에서 화면에 보일 이름으로 바꿔서 보냄)
public record ProjectListItem(
        long projectId,
        String title,
        String subtitle,
        String category,
        long goalAmount,
        long fundedAmount,
        long likeCount,
        String progressStatus,
        boolean soldOut,
        LocalDateTime fundingStartAt,
        LocalDateTime fundingEndAt
) { }
