package global.protocol.dto;

public record UpdateRewardRequest(Long projectId, Long rewardId, RewardForm form) { }
