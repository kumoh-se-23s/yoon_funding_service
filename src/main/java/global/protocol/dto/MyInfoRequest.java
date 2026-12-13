package global.protocol.dto;

/**
 * [요청] 개인정보 보기   HandlingCode: MY_INFO   (Group my info 0x2 / Code 0x21)
 * 보낼 데이터가 없다. 서버는 연결에 저장된 로그인 사용자 본인의 정보만 돌려준다.
 * 응답: MyInfoResponse   실패 유형(ErrorCode): LOGIN_REQUIRED, USER_NOT_FOUND
 */
public record MyInfoRequest() { }
