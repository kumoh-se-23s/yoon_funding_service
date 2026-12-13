package server.service;

import global.protocol.ErrorCode;
import global.protocol.dto.SignUpRequest;
import server.error.FundingException;
import server.exception.DataAccessException;
import server.persistence.dao.UserDAO;
import server.persistence.dto.UserDTO;
import server.util.PasswordUtil;
import server.util.ServerLog;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.regex.Pattern;

// 회원가입, 로그인, 개인정보 조회/수정
// DB 오류는 DataAccessException, 중복/비번 틀림 같은 거절은 FundingException(ErrorCode)로 넘김
public class UserService {
    private static final int DUPLICATE_KEY = 1062; // MySQL 중복 키 에러

    private static final Pattern LOGIN_ID = Pattern.compile("^[A-Za-z0-9_]{4,20}$");
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern CONTACT = Pattern.compile("^\\d{2,3}-\\d{3,4}-\\d{4}$");

    private final DataSource dataSource;
    private final UserDAO userDAO;
    private final DbTransaction tx;

    public UserService(DataSource dataSource, UserDAO userDAO) {
        this.dataSource = dataSource;
        this.userDAO = userDAO;
        this.tx = new DbTransaction(dataSource);
    }

    // 입력값 검사 -> 비밀번호 bcrypt 해시 -> INSERT
    public UserDTO signUp(SignUpRequest req) {
        if (req == null) throw new FundingException(ErrorCode.INVALID_INPUT, "요청 없음");

        String loginId = trim(req.getLoginId());
        String role = trim(req.getRole());
        String name = trim(req.getName());
        String contact = trim(req.getContact());
        String nickname = trim(req.getNickname());
        String email = trim(req.getEmail());

        requireMatch(loginId, LOGIN_ID, "아이디(영문/숫자/_ 4~20자)");
        requirePassword(req.getPassword());
        if (!"supporter".equals(role) && !"maker".equals(role)) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "가입 유형은 supporter 또는 maker (입력=" + role + ")");
        }
        requireLength(name, 1, 50, "이름");
        requireMatch(contact, CONTACT, "연락처(예: 010-1234-5678)");
        requireLength(nickname, 2, 50, "닉네임");
        requireMatch(email, EMAIL, "이메일");
        requireMaxLength(email, 255, "이메일");
        requireMaxLength(req.getAddress(), 255, "주소");
        requireMaxLength(req.getDetailAddress(), 255, "상세주소");
        ServerLog.step("입력값 검사 통과 (loginId=" + loginId + ", role=" + role + ")");

        UserDTO user = UserDTO.builder()
                .loginId(loginId)
                .password(PasswordUtil.hash(req.getPassword()))
                .role(role)
                .name(name)
                .contact(contact)
                .nickname(nickname)
                .email(email)
                .address(blankToNull(req.getAddress()))
                .detailAddress(blankToNull(req.getDetailAddress()))
                .build();
        ServerLog.step("비밀번호 bcrypt 해시 완료");

        try (Connection conn = dataSource.getConnection()) {
            Long userId = userDAO.insert(conn, user);
            user.setUserId(userId);
            user.setPassword(null);
            ServerLog.step("users INSERT 완료 (userId=" + userId + ")");
            return user;
        } catch (SQLException e) {
            throw duplicateOr(e, "회원가입 중 DB 오류가 발생했습니다.");
        }
    }

    // 아이디 없거나 비번 틀리면 null (어느 쪽이 틀렸는지는 안 알려줌)
    public UserDTO login(String loginId, String rawPassword) {
        if (loginId == null || rawPassword == null) return null;

        UserDTO user = tx.read(conn -> userDAO.findByLoginId(conn, loginId.trim()));
        if (user == null) {
            ServerLog.step("login_id 로 회원 조회 -> 없음");
            return null;
        }
        if (!PasswordUtil.matches(rawPassword, user.getPassword())) {
            ServerLog.step("비밀번호 해시 비교 -> 불일치");
            return null;
        }
        ServerLog.step("비밀번호 해시 비교 -> 일치 (userId=" + user.getUserId() + ", " + user.getRole() + ")");
        user.setPassword(null);
        return user;
    }

    // 비밀번호 해시는 빼고 돌려줌
    public UserDTO findById(Long userId) {
        UserDTO user = tx.read(conn -> userDAO.findById(conn, userId));
        if (user != null) user.setPassword(null);
        return user;
    }

    // form에서 null인 항목은 기존 값 유지
    // 비번 바꿀 때만 현재 비번 확인, 조회 + 수정은 트랜잭션 하나로
    public UserDTO updateProfile(UserDTO loginUser, UserDTO form, String currentPassword, String newPassword) {
        if (loginUser == null || loginUser.getUserId() == null) {
            throw new FundingException(ErrorCode.LOGIN_REQUIRED, "로그인 정보 없음");
        }
        if (form == null) form = new UserDTO();

        String nickname = blankToNull(form.getNickname());
        String email = blankToNull(form.getEmail());
        String contact = blankToNull(form.getContact());
        if (nickname != null) requireLength(nickname.trim(), 2, 50, "닉네임");
        if (email != null) {
            requireMatch(email.trim(), EMAIL, "이메일");
            requireMaxLength(email, 255, "이메일");
        }
        if (contact != null) requireMatch(contact.trim(), CONTACT, "연락처(예: 010-1234-5678)");
        requireMaxLength(form.getAddress(), 255, "주소");
        requireMaxLength(form.getDetailAddress(), 255, "상세주소");
        boolean changePassword = newPassword != null && !newPassword.isBlank();
        if (changePassword) requirePassword(newPassword);
        final UserDTO input = form;

        ServerLog.step("트랜잭션 시작: 현재 정보 조회 -> 입력 항목만 덮어쓰기 -> UPDATE");
        UserDTO updated = tx.write(conn -> {
            UserDTO current = userDAO.findById(conn, loginUser.getUserId());
            if (current == null) {
                throw new FundingException(ErrorCode.USER_NOT_FOUND, "userId=" + loginUser.getUserId());
            }

            if (changePassword) {
                if (currentPassword == null || !PasswordUtil.matches(currentPassword, current.getPassword())) {
                    throw new FundingException(ErrorCode.WRONG_PASSWORD, "userId=" + loginUser.getUserId());
                }
                current.setPassword(PasswordUtil.hash(newPassword));
                ServerLog.step("현재 비밀번호 확인 -> 새 비밀번호 bcrypt 해시");
            }

            if (nickname != null) current.setNickname(nickname.trim());
            if (email != null) current.setEmail(email.trim());
            if (contact != null) current.setContact(contact.trim());
            if (input.getAddress() != null) current.setAddress(blankToNull(input.getAddress()));
            if (input.getDetailAddress() != null) current.setDetailAddress(blankToNull(input.getDetailAddress()));

            try {
                int rows = userDAO.updateProfile(conn, current);
                ServerLog.step("users UPDATE " + rows + "행 -> commit");
            } catch (SQLException e) {
                RuntimeException rejected = duplicateOr(e, null);
                if (rejected != null) throw rejected;
                throw e;
            }
            current.setPassword(null);
            return current;
        });
        return updated;
    }

    // 1062면 에러 메시지에 있는 UNIQUE 키 이름 보고 뭐가 겹쳤는지 구분
    private RuntimeException duplicateOr(SQLException e, String dbMessage) {
        if (e.getErrorCode() == DUPLICATE_KEY && e.getMessage() != null) {
            String msg = e.getMessage();
            if (msg.contains("uk_users_login_id")) return new FundingException(ErrorCode.DUPLICATE_LOGIN_ID);
            if (msg.contains("uk_users_nickname")) return new FundingException(ErrorCode.DUPLICATE_NICKNAME);
            if (msg.contains("uk_users_email")) return new FundingException(ErrorCode.DUPLICATE_EMAIL);
        }
        return dbMessage == null ? null : new DataAccessException(dbMessage, e);
    }

    private static void requirePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 64
                || !password.matches(".*[A-Za-z].*") || !password.matches(".*\\d.*")) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "비밀번호는 영문과 숫자를 포함해 8~64자");
        }
    }

    private static void requireMatch(String value, Pattern pattern, String label) {
        if (value == null || !pattern.matcher(value).matches()) {
            throw new FundingException(ErrorCode.INVALID_INPUT, label + " 형식 오류");
        }
    }

    private static void requireLength(String value, int min, int max, String label) {
        if (value == null || value.length() < min || value.length() > max) {
            throw new FundingException(ErrorCode.INVALID_INPUT, label + " 길이 " + min + "~" + max + "자");
        }
    }

    private static void requireMaxLength(String value, int max, String label) {
        if (value != null && value.length() > max) {
            throw new FundingException(ErrorCode.INVALID_INPUT, label + " 최대 " + max + "자");
        }
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }
}
