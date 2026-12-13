package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// 내 정보 (비밀번호는 안 보냄)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MyInfoResponse {
    private long userId;
    private String loginId;
    private String role;
    private String name;
    private String contact;
    private String nickname;
    private String email;
    private String address;
    private String detailAddress;
    private String createdAt;
}
