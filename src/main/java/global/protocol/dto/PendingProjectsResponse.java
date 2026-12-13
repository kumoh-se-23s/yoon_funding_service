package global.protocol.dto;

import global.protocol.dto.item.PendingProjectItem;

import java.util.List;

public record PendingProjectsResponse(List<PendingProjectItem> items) { }
