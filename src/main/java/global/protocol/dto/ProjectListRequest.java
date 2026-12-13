package global.protocol.dto;

// 프로젝트 기본조회 요청
// category : -1 전체, 1~8 (테크·가전 ~ 문화·레저)
// fundingStatus : 0 전체, 1 진행 중, 2 마감
// sort : 1 최신순, 2 모집금액순, 3 마감임박순, 4 좋아요순
// keyword : 제목 검색어 (없으면 빈 문자열)
public record ProjectListRequest(int category, int fundingStatus, int sort, String keyword) { }
