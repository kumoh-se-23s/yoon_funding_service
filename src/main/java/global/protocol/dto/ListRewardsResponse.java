package global.protocol.dto;

import global.protocol.dto.item.MakerRewardItem;

import java.util.List;

public record ListRewardsResponse(List<MakerRewardItem> items) { }
