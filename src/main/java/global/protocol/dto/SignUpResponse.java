package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 회원가입 성공
 * HandlingCode: SIGN_UP   SuccessCode: SIGN_UP_OK   방향: 서버 -> 클라이언트
 *
 * 가입만 하고 자동 로그인은 하지 않는다. (가입 후 로그인 요청을 따로 보냄)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignUpResponse {
    private long userId;
    private String loginId;
    private String nickname;
    private String role;
}
