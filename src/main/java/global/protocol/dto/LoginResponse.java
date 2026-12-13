package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// 로그인 결과 -> 클라이언트는 role 보고 메뉴 고름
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
