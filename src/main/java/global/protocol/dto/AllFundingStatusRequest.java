package global.protocol.dto;

// 관리자 전체 펀딩 현황 요청
// sort : 1 최신순, 2/3 모금액 많은/적은순, 4/5 달성률 높은/낮은순, 6/7 후원자 많은/적은순
public record AllFundingStatusRequest(int sort) { }
