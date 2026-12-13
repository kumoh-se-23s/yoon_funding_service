package global.protocol.dto.item;

import java.time.LocalDateTime;

public record PendingProjectItem(
        long approvalId, long projectId, String title, long makerId, LocalDateTime submittedAt) { }
