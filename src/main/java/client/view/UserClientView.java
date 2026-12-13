package client.view;

import global.protocol.dto.*;

// 시작 메뉴, 유형별 메뉴, 회원가입/로그인/내 정보/개인정보 수정 화면
public class UserClientView {
    private static final String EMAIL = "^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$";
    private static final String CONTACT = "^\\d{2,3}-\\d{3,4}-\\d{4}$";
    private static final String LOGIN_ID = "^[A-Za-z0-9_]{4,20}$";

    private final ConsoleInput in;

    public UserClientView(ConsoleInput in) {
        this.in = in;
    }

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

    public int supporterMenu(LoginResponse user) {
        header(user);
        System.out.println(" 1. 프로젝트 둘러보기 (목록 -> 상세보기)");
        System.out.println(" 2. 프로젝트 상세보기 (사진 보기·리워드 신청·좋아요)");
        System.out.println(" 3. 리워드 신청");
        System.out.println(" 4. 리워드 신청 취소");
        System.out.println(" 5. 후원 내역 조회");
        System.out.println(" 6. 리뷰 / 별점 등록");
        System.out.println(" 7. 좋아요 / 좋아요 취소");
        System.out.println(" 8. 내 정보 보기");
        System.out.println(" 9. 개인정보 수정");
        System.out.println(" 0. 로그아웃");
        System.out.println("==============================================");
        return in.number("선택: ", 0, 9);
    }

    // 메이커 메뉴 1~12는 ProjectManagementClientView 거 그대로 쓰고 13번부터 붙임
    public void makerExtraMenu(LoginResponse user) {
        header(user);
        System.out.println("[조회] 13. 프로젝트 둘러보기   14. 프로젝트 상세보기   15. 펀딩 현황   16. 리뷰 조회");
        System.out.println("[회원] 17. 내 정보 보기   18. 개인정보 수정");
    }

    // 관리자 메뉴 1~3도 마찬가지로 4번부터 붙임
    public void adminExtraMenu(LoginResponse user) {
        header(user);
        System.out.println("[조회] 4. 프로젝트 둘러보기   5. 프로젝트 상세보기   6. 전체 펀딩 현황");
        System.out.println("[회원] 7. 내 정보 보기   8. 개인정보 수정");
    }

    private void header(LoginResponse user) {
        System.out.println();
        System.out.println("==============================================");
        System.out.println(" 로그인: " + user.getNickname() + " (" + user.getLoginId() + ", " + roleName(user.getRole()) + ")");
        System.out.println("----------------------------------------------");
    }

    // 형식 틀리면 그 항목만 다시 입력, 비번은 두 번 입력해서 확인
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

    // [ ] 안에 현재 값 보여주고 Enter 치면 그대로 둠, 바꾼 게 없으면 null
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

    // Enter면 null (안 바꿈)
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
