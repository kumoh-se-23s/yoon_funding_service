package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// 회원가입 결과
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
