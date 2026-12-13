package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 회원가입 (비로그인)
 * HandlingCode: SIGN_UP   방향: 클라이언트 -> 서버   (Group sign 0x1 / Code 0x11)
 *
 * - role 은 "supporter" 또는 "maker" 만 가능하다. (관리자는 가입으로 만들 수 없음)
 * - 비밀번호는 평문으로 보내고 서버가 bcrypt 해시로 저장한다.
 * - address / detailAddress 는 비워도 된다. (리워드 신청 때 배송지를 따로 입력할 수 있음)
 *
 * 실패 유형(ErrorCode): INVALID_INPUT, DUPLICATE_LOGIN_ID, DUPLICATE_NICKNAME, DUPLICATE_EMAIL, LOGOUT_REQUIRED
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignUpRequest {
    private String loginId;
    private String password;
    private String role;
    private String name;
    private String contact;
    private String nickname;
    private String email;
    private String address;
    private String detailAddress;
}
