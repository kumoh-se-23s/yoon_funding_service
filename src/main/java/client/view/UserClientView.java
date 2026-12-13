package client.view;

import global.protocol.dto.*;

/**
 * 회원 화면 : 시작 메뉴, 회원가입, 로그인, 내 정보, 개인정보 수정, 유형별 메뉴.
 *
 * 입력값 형식은 여기서 한 번 걸러서(빠른 안내) 보내고, 최종 검사는 서버가 다시 한다.
 */
public class UserClientView {

    private static final String EMAIL = "^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$";
    private static final String CONTACT = "^\\d{2,3}-\\d{3,4}-\\d{4}$";
    private static final String LOGIN_ID = "^[A-Za-z0-9_]{4,20}$";

    private final ConsoleInput in;

    public UserClientView(ConsoleInput in) {
        this.in = in;
    }

    // =====================================================================
    // 메뉴
    // =====================================================================

    public int startMenu(String serverAddress) {
        System.out.println();
        System.out.println("==============================================");
        System.out.println(" 크라우드펀딩  (서버 " + serverAddress + ")");
        System.out.println("----------------------------------------------");
        System.out.println(" 1. 회원가입");
        System.out.println(" 2. 로그인");
        System.out.println(" 0. 종료");
        System.out.println("==============================================");
        return in.number("선택: ", 0, 2);
    }

    /** 서포터 메뉴 */
    public int supporterMenu(LoginResponse user) {
        header(user);
        System.out.println(" 1. 프로젝트 상세보기 (사진 보기·리워드 신청·좋아요)");
        System.out.println(" 2. 리워드 신청");
        System.out.println(" 3. 리워드 신청 취소");
        System.out.println(" 4. 후원 내역 조회");
        System.out.println(" 5. 리뷰 / 별점 등록");
        System.out.println(" 6. 좋아요 / 좋아요 취소");
        System.out.println(" 7. 내 정보 보기");
        System.out.println(" 8. 개인정보 수정");
        System.out.println(" 0. 로그아웃");
        System.out.println("==============================================");
        return in.number("선택: ", 0, 8);
    }

    /** 메이커 공통 메뉴 (프로젝트 관리 메뉴 위에 함께 보여 줌) */
    public void makerExtraMenu(LoginResponse user) {
        header(user);
        System.out.println("[공통] 13. 프로젝트 상세보기   14. 리뷰 조회   15. 내 정보 보기   16. 개인정보 수정");
    }

    /** 관리자 공통 메뉴 (심사 메뉴 위에 함께 보여 줌) */
    public void adminExtraMenu(LoginResponse user) {
        header(user);
        System.out.println("[공통] 4. 프로젝트 상세보기   5. 내 정보 보기   6. 개인정보 수정");
    }

    private void header(LoginResponse user) {
        System.out.println();
        System.out.println("==============================================");
        System.out.println(" 로그인: " + user.getNickname() + " (" + user.getLoginId() + ", " + roleName(user.getRole()) + ")");
        System.out.println("----------------------------------------------");
    }

    // =====================================================================
    // 회원가입 / 로그인
    // =====================================================================

    public SignUpRequest inputSignUp() {
        System.out.println("\n=== 회원가입 ===");
        int roleNo = in.number("가입 유형 (1: 서포터, 2: 메이커, 0: 취소): ", 0, 2);
        if (roleNo == 0) return null;

        String loginId = repeat("아이디 (영문/숫자/_ 4~20자): ", LOGIN_ID, "아이디 형식이 올바르지 않습니다.");
        String password = inputNewPasswordTwice("비밀번호 (영문+숫자 8자 이상): ");
        String name = required("이름: ");
        String contact = repeat("연락처 (예: 010-1234-5678): ", CONTACT, "연락처 형식이 올바르지 않습니다.");
        String nickname = required("닉네임 (2자 이상): ");
        String email = repeat("이메일: ", EMAIL, "이메일 형식이 올바르지 않습니다. (예: abc@example.com)");
        String address = in.line("주소 (생략하려면 Enter): ");
        String detail = address.isEmpty() ? "" : in.line("상세주소: ");

        return SignUpRequest.builder()
                .loginId(loginId)
                .password(password)
                .role(roleNo == 1 ? "supporter" : "maker")
                .name(name)
                .contact(contact)
                .nickname(nickname)
                .email(email)
                .address(address.isEmpty() ? null : address)
                .detailAddress(detail.isEmpty() ? null : detail)
                .build();
    }

    public void printSignUp(SignUpResponse res) {
        System.out.println("가입한 계정 : " + res.getLoginId() + " / " + res.getNickname()
                + " (" + roleName(res.getRole()) + ", 회원번호 " + res.getUserId() + ")");
        System.out.println("로그인 메뉴에서 로그인해 주세요.");
    }

    public LoginRequest inputLogin(int tryNo, int maxTry) {
        System.out.println("\n=== 로그인 (" + tryNo + "/" + maxTry + ") ===");
        String loginId = in.line("아이디   : ");
        String password = in.line("비밀번호 : ");
        return new LoginRequest(loginId, password);
    }

    public void printLogin(LoginResponse res) {
        System.out.println("로그인 성공 : " + res.getNickname() + " (" + res.getLoginId() + ", " + roleName(res.getRole()) + ")");
    }

    // =====================================================================
    // 내 정보 / 개인정보 수정
    // =====================================================================

    public void printMyInfo(MyInfoResponse me) {
        System.out.println("\n[내 정보]");
        new TablePrinter("항목", "내용")
                .addRow("회원번호", me.getUserId())
                .addRow("아이디", me.getLoginId())
                .addRow("유형", roleName(me.getRole()))
                .addRow("이름", me.getName())
                .addRow("닉네임", me.getNickname())
                .addRow("이메일", me.getEmail())
                .addRow("연락처", me.getContact())
                .addRow("주소", nvl(me.getAddress()))
                .addRow("상세주소", nvl(me.getDetailAddress()))
                .addRow("가입일", me.getCreatedAt())
                .print();
    }

    /** 바꾸지 않을 항목은 Enter (= null 로 보내서 기존 값 유지). 바꿀 게 없으면 null */
    public UpdateProfileRequest inputUpdateProfile(MyInfoResponse current) {
        System.out.println("\n=== 개인정보 수정 (바꾸지 않을 항목은 그냥 Enter) ===");
        String nickname = emptyToNull(in.line("닉네임   [" + current.getNickname() + "] : "));
        String email = optional("이메일   [" + current.getEmail() + "] : ", EMAIL, "이메일 형식이 올바르지 않습니다.");
        String contact = optional("연락처   [" + current.getContact() + "] : ", CONTACT, "연락처 형식이 올바르지 않습니다.");
        String address = emptyToNull(in.line("주소     [" + nvl(current.getAddress()) + "] : "));
        String detail = emptyToNull(in.line("상세주소 [" + nvl(current.getDetailAddress()) + "] : "));

        String currentPassword = null;
        String newPassword = null;
        if (in.yes("비밀번호도 바꿀까요?")) {
            currentPassword = in.line("현재 비밀번호 : ");
            newPassword = inputNewPasswordTwice("새 비밀번호 (영문+숫자 8자 이상) : ");
        }

        if (nickname == null && email == null && contact == null && address == null && detail == null && newPassword == null) {
            return null;
        }
        return UpdateProfileRequest.builder()
                .nickname(nickname)
                .email(email)
                .contact(contact)
                .address(address)
                .detailAddress(detail)
                .currentPassword(currentPassword)
                .newPassword(newPassword)
                .build();
    }

    // =====================================================================
    // 입력 도우미
    // =====================================================================

    private String inputNewPasswordTwice(String prompt) {
        while (true) {
            String pw = in.line(prompt);
            if (pw.length() < 8 || !pw.matches(".*[A-Za-z].*") || !pw.matches(".*\\d.*")) {
                System.out.println("  비밀번호는 영문과 숫자를 포함해 8자 이상이어야 합니다.");
                continue;
            }
            if (pw.equals(in.line("비밀번호 확인 : "))) return pw;
            System.out.println("  비밀번호가 서로 다릅니다. 다시 입력해 주세요.");
        }
    }

    private String repeat(String prompt, String regex, String error) {
        while (true) {
            String s = in.line(prompt);
            if (s.matches(regex)) return s;
            System.out.println("  " + error);
        }
    }

    private String optional(String prompt, String regex, String error) {
        while (true) {
            String s = in.line(prompt);
            if (s.isEmpty()) return null;
            if (s.matches(regex)) return s;
            System.out.println("  " + error);
        }
    }

    private String required(String prompt) {
        while (true) {
            String s = in.line(prompt);
            if (!s.isEmpty()) return s;
            System.out.println("  필수 입력입니다.");
        }
    }

    public static String roleName(String role) {
        if (role == null) return "";
        return switch (role) {
            case "supporter" -> "서포터";
            case "maker" -> "메이커";
            case "admin" -> "관리자";
            default -> role;
        };
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isEmpty()) ? null : s;
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }
}
