package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 로그인 성공
 * HandlingCode: LOGIN   SuccessCode: LOGIN_OK   방향: 서버 -> 클라이언트
 *
 * role("supporter" / "maker" / "admin")은 클라이언트가 유형별 메뉴를 보여 줄 때 쓴다. (기능 제한)
 * 실제 권한 검사는 서버가 세션의 사용자로 다시 한다.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {
    private long userId;
    private String loginId;
    private String name;
    private String nickname;
    private String role;
}
