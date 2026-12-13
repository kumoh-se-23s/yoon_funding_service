package global.protocol.dto;

import global.protocol.dto.item.ProjectApprovalItem;

/** 신청 이력이 없으면 review가 null이다. */
public record FindLatestReviewResponse(ProjectApprovalItem review) { }
