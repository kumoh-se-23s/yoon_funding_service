package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 로그인 (비로그인)
 * HandlingCode: LOGIN   방향: 클라이언트 -> 서버   (Group sign 0x1 / Code 0x12)
 *
 * 성공하면 서버는 이 연결(세션)에 로그인 사용자를 저장한다.
 * 이후 요청에는 사용자 ID(토큰)를 보내지 않는다. 서버는 연결에 저장해 둔 사용자로 권한을 판단한다.
 *
 * 실패 유형(ErrorCode): INVALID_INPUT, LOGIN_FAILED, ALREADY_LOGGED_IN, LOGOUT_REQUIRED
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {
    private String loginId;
    private String password;
}
