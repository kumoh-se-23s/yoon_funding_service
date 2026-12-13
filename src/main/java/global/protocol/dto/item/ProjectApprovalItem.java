package global.protocol.dto.item;

import java.time.LocalDateTime;

/** 프로젝트의 최신 심사 이력. */
public record ProjectApprovalItem(
        Long approvalId, Long projectId, String projectStatus, String rejectReason,
        LocalDateTime evalAt, LocalDateTime submissionAt) { }
