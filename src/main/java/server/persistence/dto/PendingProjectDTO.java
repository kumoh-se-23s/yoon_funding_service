package server.persistence.dto;

import java.time.LocalDateTime;

/** 관리자 심사 목록에서 필요한 항목만 담는다. */
public record PendingProjectDTO(long approvalId, long projectId, String title,
                                long makerId, LocalDateTime submittedAt) { }
