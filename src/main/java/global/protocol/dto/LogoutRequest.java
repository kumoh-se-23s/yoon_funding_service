package global.protocol.dto;

/**
 * [요청] 로그아웃   HandlingCode: LOGOUT   (Group sign 0x1 / Code 0x13)
 * 보낼 데이터가 없다. 서버는 이 연결의 로그인 정보를 지운다. (연결은 유지 → 다시 로그인 가능)
 * 응답: ResultDTO
 */
public record LogoutRequest() { }
