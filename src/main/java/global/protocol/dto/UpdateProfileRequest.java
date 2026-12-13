package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 개인정보 수정 (MyPage)
 * HandlingCode: UPDATE_PROFILE   방향: 클라이언트 -> 서버   (Group my info 0x2 / Code 0x41)
 *
 * - 수정 대상은 보내지 않는다. 서버가 연결에 저장된 로그인 사용자 "본인"만 수정한다.
 * - null 인 항목은 바꾸지 않는다. (기존 값 유지)
 * - 비밀번호를 바꿀 때는 currentPassword(현재 비밀번호)와 newPassword 를 함께 보낸다.
 * - 아이디, 이름, 유형(role), 가입일은 수정할 수 없다.
 *
 * 응답: MyInfoResponse (수정된 정보)
 * 실패 유형(ErrorCode): LOGIN_REQUIRED, INVALID_INPUT, WRONG_PASSWORD, DUPLICATE_NICKNAME, DUPLICATE_EMAIL
 */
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
