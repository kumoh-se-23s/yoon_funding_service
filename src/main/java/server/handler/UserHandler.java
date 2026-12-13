package server.handler;

import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import global.protocol.dto.*;
import server.error.ErrorHandler;
import server.error.FundingException;
import server.persistence.dto.UserDTO;
import server.service.UserService;
import server.util.ServerLog;

import java.time.format.DateTimeFormatter;

/**
 * 회원 요청 처리기 : 회원가입, 로그인, 로그아웃, 개인정보 보기/수정.
 *
 * 다른 핸들러와 같은 흐름 (요청 수신 로그 → Service 호출 → 성공 HandlerResult.ok / 예외 → ErrorHandler)
 * 로그인 상태는 클라이언트가 보낸 값이 아니라 LoginSession(연결별 세션)에 저장한다.
 */
public class UserHandler {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final UserService userService;

    public UserHandler(UserService userService) {
        this.userService = userService;
    }

    /** SIGN_UP - 회원가입 (로그인하지 않은 연결만) */
    public HandlerResult<SignUpResponse> signUp(LoginSession session, SignUpRequest req) {
        HandlingCode event = HandlingCode.SIGN_UP;
        ServerLog.request(event, session.getLoginUser(), req == null ? "" :
                "loginId=" + req.getLoginId() + ", role=" + req.getRole() + ", nickname=" + req.getNickname());
        try {
            if (session.getLoginUser() != null) {
                throw new FundingException(ErrorCode.LOGOUT_REQUIRED, "로그인 상태에서 회원가입 요청");
            }
            UserDTO user = userService.signUp(req);
            SignUpResponse res = SignUpResponse.builder()
                    .userId(user.getUserId())
                    .loginId(user.getLoginId())
                    .nickname(user.getNickname())
                    .role(user.getRole())
                    .build();
            ServerLog.success(event, "userId=" + res.getUserId() + ", role=" + res.getRole());
            return HandlerResult.ok(event, res);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }

    /** LOGIN - 로그인 : 성공하면 세션에 사용자 저장 (같은 계정 중복 로그인은 거절) */
    public HandlerResult<LoginResponse> login(LoginSession session, LoginRequest req) {
        HandlingCode event = HandlingCode.LOGIN;
        // 비밀번호는 로그에 남기지 않는다
        ServerLog.request(event, session.getLoginUser(), req == null ? "" : "loginId=" + req.getLoginId());
        try {
            if (session.getLoginUser() != null) {
                throw new FundingException(ErrorCode.LOGOUT_REQUIRED,
                        "이미 userId=" + session.getLoginUser().getUserId() + " 로 로그인한 연결");
            }
            if (req == null || isBlank(req.getLoginId()) || isBlank(req.getPassword())) {
                throw new FundingException(ErrorCode.INVALID_INPUT, "아이디 또는 비밀번호 누락");
            }
            UserDTO user = userService.login(req.getLoginId(), req.getPassword());
            if (user == null) {
                throw new FundingException(ErrorCode.LOGIN_FAILED, "loginId=" + req.getLoginId());
            }
            if (!session.bind(user)) {
                throw new FundingException(ErrorCode.ALREADY_LOGGED_IN, "userId=" + user.getUserId());
            }
            ServerLog.step("세션에 로그인 사용자 저장 (userId=" + user.getUserId() + ")");
            LoginResponse res = LoginResponse.builder()
                    .userId(user.getUserId())
                    .loginId(user.getLoginId())
                    .name(user.getName())
                    .nickname(user.getNickname())
                    .role(user.getRole())
                    .build();
            ServerLog.success(event, res.getNickname() + "(" + res.getRole() + ")");
            return HandlerResult.ok(event, res);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }

    /** LOGOUT - 로그아웃 : 세션의 로그인 정보만 지우고 연결은 유지 */
    public HandlerResult<ResultDTO> logout(LoginSession session, LogoutRequest req) {
        HandlingCode event = HandlingCode.LOGOUT;
        UserDTO user = session.getLoginUser();
        ServerLog.request(event, user, "");
        try {
            if (user == null) throw new FundingException(ErrorCode.LOGIN_REQUIRED, "로그인 정보 없음");
            session.unbind();
            ServerLog.success(event, "userId=" + user.getUserId());
            return HandlerResult.ok(event, new ResultDTO(true));
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }

    /** MY_INFO - 개인정보 보기 (로그인한 본인) */
    public HandlerResult<MyInfoResponse> myInfo(LoginSession session, MyInfoRequest req) {
        HandlingCode event = HandlingCode.MY_INFO;
        UserDTO loginUser = session.getLoginUser();
        ServerLog.request(event, loginUser, "");
        try {
            if (loginUser == null) throw new FundingException(ErrorCode.LOGIN_REQUIRED, "로그인 정보 없음");
            UserDTO me = userService.findById(loginUser.getUserId());
            if (me == null) throw new FundingException(ErrorCode.USER_NOT_FOUND, "userId=" + loginUser.getUserId());
            ServerLog.success(event, "userId=" + me.getUserId());
            return HandlerResult.ok(event, toMyInfo(me));
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }

    /** UPDATE_PROFILE - 개인정보 수정 (로그인한 본인만, null 항목은 유지) */
    public HandlerResult<MyInfoResponse> updateProfile(LoginSession session, UpdateProfileRequest req) {
        HandlingCode event = HandlingCode.UPDATE_PROFILE;
        UserDTO loginUser = session.getLoginUser();
        ServerLog.request(event, loginUser, req == null ? "" : changedFields(req));
        try {
            if (loginUser == null) throw new FundingException(ErrorCode.LOGIN_REQUIRED, "로그인 정보 없음");
            if (req == null) throw new FundingException(ErrorCode.INVALID_INPUT, "요청 없음");

            UserDTO form = UserDTO.builder()
                    .nickname(req.getNickname())
                    .email(req.getEmail())
                    .contact(req.getContact())
                    .address(req.getAddress())
                    .detailAddress(req.getDetailAddress())
                    .build();
            UserDTO updated = userService.updateProfile(loginUser, form, req.getCurrentPassword(), req.getNewPassword());

            // 세션에 들고 있는 사용자 정보도 최신으로 (닉네임 등이 다른 요청의 로그에 쓰임)
            loginUser.setNickname(updated.getNickname());
            loginUser.setEmail(updated.getEmail());
            loginUser.setContact(updated.getContact());
            loginUser.setAddress(updated.getAddress());
            loginUser.setDetailAddress(updated.getDetailAddress());

            ServerLog.success(event, "userId=" + updated.getUserId());
            return HandlerResult.ok(event, toMyInfo(updated));
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }

    private static MyInfoResponse toMyInfo(UserDTO u) {
        return MyInfoResponse.builder()
                .userId(u.getUserId())
                .loginId(u.getLoginId())
                .role(u.getRole())
                .name(u.getName())
                .contact(u.getContact())
                .nickname(u.getNickname())
                .email(u.getEmail())
                .address(u.getAddress())
                .detailAddress(u.getDetailAddress())
                .createdAt(u.getCreatedAt() == null ? "" : u.getCreatedAt().format(TIME))
                .build();
    }

    /** 로그용 : 바꾸려는 항목 이름만 (값과 비밀번호는 남기지 않음) */
    private static String changedFields(UpdateProfileRequest r) {
        StringBuilder sb = new StringBuilder("변경 항목=");
        if (r.getNickname() != null) sb.append("닉네임 ");
        if (r.getEmail() != null) sb.append("이메일 ");
        if (r.getContact() != null) sb.append("연락처 ");
        if (r.getAddress() != null) sb.append("주소 ");
        if (r.getDetailAddress() != null) sb.append("상세주소 ");
        if (r.getNewPassword() != null) sb.append("비밀번호 ");
        return sb.toString().trim();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
