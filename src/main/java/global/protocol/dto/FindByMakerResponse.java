package global.protocol.dto;

import global.protocol.dto.item.MakerProjectItem;

import java.util.List;

public record FindByMakerResponse(List<MakerProjectItem> items) { }
