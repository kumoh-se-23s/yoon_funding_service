package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// 회원가입 요청 (role은 supporter / maker 만, 관리자는 가입 불가)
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
