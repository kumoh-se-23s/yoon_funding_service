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

/**
 * 회원 기능 : 회원가입, 로그인, 개인정보 조회/수정.
 *
 * 예외 처리 공통 규칙 (11.27. 예외처리 통일)
 *  - DB 오류          → DataAccessException (원래 SQLException 을 cause 로 같이 전달)
 *  - 예상 가능한 거절  → FundingException(global ErrorCode)  예) 입력값 오류, 닉네임/이메일 중복, 비밀번호 불일치
 *  - 안내 문구 출력은 서비스에서 하지 않는다. (Main/View 또는 통신 응답에서 한 번만 안내)
 *  - 로그인 실패(아이디/비밀번호 불일치)는 예외가 아니라 null 로 알려 준다. (기존 호출부와 같음)
 */
public class UserService {
    private static final int DUPLICATE_KEY = 1062; // MySQL ER_DUP_ENTRY

    // 입력값 형식
    private static final Pattern LOGIN_ID = Pattern.compile("^[A-Za-z0-9_]{4,20}$");
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern CONTACT = Pattern.compile("^\\d{2,3}-\\d{3,4}-\\d{4}$");

    private final DataSource dataSource;
    private final UserDAO userDAO;
    private final DbTransaction tx;

    public UserService(DataSource dataSource, UserDAO userDAO) { // 의존성 주입
        this.dataSource = dataSource;
        this.userDAO = userDAO;
        this.tx = new DbTransaction(dataSource);
    }

    // =====================================================================
    // 회원가입 : 입력값 검사 → 비밀번호 해시 → INSERT (아이디/닉네임/이메일 중복은 UNIQUE 키로 판정)
    // =====================================================================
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
            user.setPassword(null);   // 돌려줄 때는 해시를 빼고
            ServerLog.step("users INSERT 완료 (userId=" + userId + ")");
            return user;
        } catch (SQLException e) {
            throw duplicateOr(e, "회원가입 중 DB 오류가 발생했습니다.");
        }
    }

    // =====================================================================
    // 로그인 : 아이디로 회원을 찾고, 입력한 비밀번호가 저장된 bcrypt 해시와 맞는지 확인
    //   성공 → 로그인한 회원 정보 (비밀번호 해시는 null 로 비움)
    //   아이디 없음 / 비밀번호 불일치 → null (어느 쪽이 틀렸는지는 알려주지 않는 게 보안상 원칙)
    //   DB 오류 → DataAccessException (비밀번호 오류로 취급하지 않음)
    // =====================================================================
    public UserDTO login(String loginId, String rawPassword) {
        if (loginId == null || rawPassword == null) return null;

        UserDTO user = tx.read(conn -> userDAO.findByLoginId(conn, loginId.trim()));
        if (user == null) {
            ServerLog.step("login_id 로 회원 조회 → 없음");
            return null;
        }
        if (!PasswordUtil.matches(rawPassword, user.getPassword())) {
            ServerLog.step("비밀번호 해시 비교 → 불일치");
            return null;
        }
        ServerLog.step("비밀번호 해시 비교 → 일치 (userId=" + user.getUserId() + ", " + user.getRole() + ")");
        user.setPassword(null); // 로그인 정보에는 비밀번호 해시를 들고 다니지 않음
        return user;
    }

    public UserDTO findById(Long userId) {
        UserDTO user = tx.read(conn -> userDAO.findById(conn, userId));
        if (user != null) user.setPassword(null);
        return user;
    }

    // =====================================================================
    // (MyPage) 개인정보 수정 : 로그인한 회원 "본인"의 정보만 수정
    //   loginUser       : 로그인한 회원 (어떤 회원을 수정할지는 오직 여기서 결정)
    //   form            : 입력한 값. null 인 항목은 기존 값 유지 (nickname, email, contact, address, detailAddress)
    //   currentPassword : 비밀번호를 바꿀 때 본인 확인용 현재 비밀번호
    //   newPassword     : 새 비밀번호(평문). 바꾸지 않으면 null
    //   반환             : 수정된 회원 정보 (비밀번호 해시 제외)
    // =====================================================================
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

        ServerLog.step("트랜잭션 시작: 현재 정보 조회 → 입력 항목만 덮어쓰기 → UPDATE");
        UserDTO updated = tx.write(conn -> {
            // 1) DB에 있는 현재 정보 조회
            UserDTO current = userDAO.findById(conn, loginUser.getUserId());
            if (current == null) {
                throw new FundingException(ErrorCode.USER_NOT_FOUND, "userId=" + loginUser.getUserId());
            }

            // 2) 비밀번호를 바꾸려면 현재 비밀번호부터 확인
            if (changePassword) {
                if (currentPassword == null || !PasswordUtil.matches(currentPassword, current.getPassword())) {
                    throw new FundingException(ErrorCode.WRONG_PASSWORD, "userId=" + loginUser.getUserId());
                }
                current.setPassword(PasswordUtil.hash(newPassword));
                ServerLog.step("현재 비밀번호 확인 → 새 비밀번호 bcrypt 해시");
            }

            // 3) 입력한 항목만 덮어쓰기 (입력 안 한 항목은 기존 값 그대로)
            if (nickname != null) current.setNickname(nickname.trim());
            if (email != null) current.setEmail(email.trim());
            if (contact != null) current.setContact(contact.trim());
            if (input.getAddress() != null) current.setAddress(blankToNull(input.getAddress()));
            if (input.getDetailAddress() != null) current.setDetailAddress(blankToNull(input.getDetailAddress()));

            // 4) 수정 (닉네임/이메일이 다른 회원과 겹치면 UNIQUE 키 위반 → 업무상 거절로 바꿔서 rollback)
            try {
                int rows = userDAO.updateProfile(conn, current);
                ServerLog.step("users UPDATE " + rows + "행 → commit");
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

    // =====================================================================
    // 도우미
    // =====================================================================

    /**
     * UNIQUE 키 위반(1062)이면 어떤 값이 겹쳤는지에 맞는 업무상 거절로 바꾼다.
     * 다른 DB 오류는 dbMessage 가 있으면 DataAccessException, 없으면 null.
     */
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
