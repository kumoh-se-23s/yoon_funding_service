package global.protocol.dto;

import global.protocol.dto.item.ProjectListItem;

import java.util.List;

public record ProjectListResponse(List<ProjectListItem> items) { }
