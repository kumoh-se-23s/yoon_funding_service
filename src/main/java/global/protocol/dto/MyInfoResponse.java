package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 개인정보 (개인정보 보기 / 개인정보 수정 성공 시 수정된 정보)
 * HandlingCode: MY_INFO, UPDATE_PROFILE   방향: 서버 -> 클라이언트
 *
 * 비밀번호(해시)는 보내지 않는다.
 */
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
    // 가입일 "yyyy-MM-dd HH:mm:ss"
    private String createdAt;
}
