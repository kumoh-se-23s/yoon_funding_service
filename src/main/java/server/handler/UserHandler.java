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

// 회원가입, 로그인, 로그아웃, 개인정보 보기/수정 핸들러
// 비밀번호는 로그에 안 찍음
public class UserHandler {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final UserService userService;

    public UserHandler(UserService userService) {
        this.userService = userService;
    }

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

    // 로그인 성공하면 이 연결에 사용자 저장 (이미 다른 데서 로그인 중이면 거절)
    public HandlerResult<LoginResponse> login(LoginSession session, LoginRequest req) {
        HandlingCode event = HandlingCode.LOGIN;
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

    // 수정 대상은 요청 내용이 아니라 이 연결에 로그인한 사용자로만 정해짐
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
