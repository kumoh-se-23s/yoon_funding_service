package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// 개인정보 수정 요청 -> null인 항목은 안 바꿈, 비번 바꿀 땐 currentPassword 같이
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequest {
    private String nickname;
    private String email;
    private String contact;
    private String address;
    private String detailAddress;
    private String currentPassword;
    private String newPassword;
}
