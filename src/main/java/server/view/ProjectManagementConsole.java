package server.view;

import server.exception.BusinessException;
import server.persistence.PooledDataSource;
import server.persistence.dao.*;
import server.persistence.dto.*;
import server.service.*;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

/**
 * TCP 연결 전 메이커·관리자 기능을 직접 확인하기 위한 콘솔.
 * 실행 시 샘플 데이터를 자동으로 생성하거나 DB를 초기화하지 않는다.
 */
public class ProjectManagementConsole {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final Scanner scanner = new Scanner(System.in);
    private final UserService login;
    private final ProjectRegistrationService registrations;
    private final RewardManagementService rewards;
    private final ProjectManagementService projects;
    private final ProjectApprovalService approvals;
    private UserDTO currentUser;

    public ProjectManagementConsole(DataSource source) {
        ProjectDAO projectDAO = new ProjectDAO();
        RewardDAO rewardDAO = new RewardDAO();
        ProjectImageDAO imageDAO = new ProjectImageDAO();
        ProjectApprovalDAO approvalDAO = new ProjectApprovalDAO();
        login = new UserService(source, new UserDAO());
        registrations = new ProjectRegistrationService(source, projectDAO, imageDAO, rewardDAO, approvalDAO);
        rewards = new RewardManagementService(source, projectDAO, rewardDAO, approvalDAO);
        projects = new ProjectManagementService(source, projectDAO, imageDAO, approvalDAO);
        approvals = new ProjectApprovalService(source, projectDAO, imageDAO, rewardDAO, approvalDAO);
    }

    public static void main(String[] args) {
        new ProjectManagementConsole(PooledDataSource.getDataSource()).run();
    }

    public void run() {
        System.out.println("프로젝트 등록·리워드·심사 기능 검사 (자동 데이터 생성 없음)");
        while (true) {
            if (currentUser == null) {
                System.out.println("\n1. 로그인  0. 종료");
                switch (input("선택")) {
                    case "1" -> {
                        try { signIn(); }
                        catch (Exception e) {
                            System.out.println("로그인 처리에 실패했습니다. DB 연결을 확인해 주세요.");
                            e.printStackTrace(System.err);
                        }
                    }
                    case "0" -> { return; }
                    default -> System.out.println("번호를 다시 선택해 주세요.");
                }
                continue;
            }
            try {
                if ("maker".equals(currentUser.getRole())) makerMenu();
                else if ("admin".equals(currentUser.getRole())) adminMenu();
                else {
                    System.out.println("메이커와 관리자 기능만 검사할 수 있습니다.");
                    currentUser = null;
                }
            } catch (BusinessException e) {
                System.out.printf("실패 [%d] %s%n", e.getErrorCode().getCode(), e.getMessage());
            } catch (Exception e) {
                // 내부 SQL·파일 경로 등은 서비스 오류로 분리한다. 콘솔은 개발용이므로 원인도 남긴다.
                System.out.println("처리 중 오류가 발생했습니다. 개발 로그를 확인해 주세요.");
                e.printStackTrace(System.err);
            }
        }
    }

    private void signIn() {
        String id = input("로그인 ID");
        String password = input("비밀번호");
        currentUser = login.login(id, password);
        System.out.println(currentUser == null ? "로그인에 실패했습니다." : "로그인 완료: " + currentUser.getRole());
    }

    private void makerMenu() throws IOException {
        System.out.println("""
                \n[메이커]
                1. 프로젝트 등록(+대표 이미지)   2. 리워드 등록   3. 프로젝트 심사 신청
                4. 내 프로젝트 조회            5. 리워드 조회   6. 심사 결과 조회
                7. 프로젝트 수정              8. 리워드 수정   9. 리워드 삭제
                10. 이미지 교체              11. 승인 후 일정 등록  12. 이미지 다운로드 검증
                0. 로그아웃
                """);
        switch (input("선택")) {
            case "1" -> {
                ProjectDTO form = projectForm(null);
                byte[] image = ImageFileService.readImage(Path.of(input("대표 이미지 파일 경로")));
                System.out.println("등록 완료 / projectId = " + registrations.registerProject(currentUser, form, image));
            }
            case "2" -> {
                long projectId = number("프로젝트 ID");
                RewardDTO reward = rewardForm(null);
                System.out.println("등록 완료 / rewardId = " + rewards.registerReward(currentUser, projectId, reward));
            }
            case "3" -> System.out.println("심사 신청 완료 / approvalId = "
                    + registrations.submitForReview(currentUser, number("프로젝트 ID")));
            case "4" -> projects.listMyProjects(currentUser).forEach(p -> System.out.printf(
                    "#%d %s | 심사: %s | 진행: %s%n", p.getProjectId(), p.getTitle(),
                    p.getApprovalStatus(), p.getProgressStatus()));
            case "5" -> rewards.listRewards(currentUser, number("프로젝트 ID")).forEach(r -> System.out.printf(
                    "#%d %s | %,d원 | 수량 %d%n", r.getRewardId(), r.getTitle(), r.getPrice(), r.getTotalCount()));
            case "6" -> {
                ProjectApprovalDTO a = registrations.findLatestReview(currentUser, number("프로젝트 ID"));
                System.out.println(a == null ? "아직 심사를 신청하지 않았습니다."
                        : "심사 상태: " + a.getProjectStatus() + ", 거절 사유: " + a.getRejectReason());
            }
            case "7" -> {
                long projectId = number("프로젝트 ID");
                ProjectDTO old = myProject(projectId);
                projects.updateProject(currentUser, projectId, projectForm(old));
                System.out.println("프로젝트 수정 완료");
            }
            case "8" -> {
                long projectId = number("프로젝트 ID");
                long rewardId = number("리워드 ID");
                RewardDTO old = rewards.listRewards(currentUser, projectId).stream()
                        .filter(r -> rewardId == r.getRewardId()).findFirst().orElse(null);
                if (old == null) { System.out.println("리워드를 찾을 수 없습니다."); break; }
                rewards.updateReward(currentUser, projectId, rewardId, rewardForm(old));
                System.out.println("리워드 수정 완료");
            }
            case "9" -> {
                rewards.deleteReward(currentUser, number("프로젝트 ID"), number("리워드 ID"));
                System.out.println("리워드 삭제 완료");
            }
            case "10" -> {
                long id = number("프로젝트 ID");
                projects.replaceThumbnail(currentUser, id, ImageFileService.readImage(Path.of(input("새 이미지 경로"))));
                System.out.println("대표 이미지 교체 완료");
            }
            case "11" -> {
                long id = number("프로젝트 ID");
                projects.registerSchedule(currentUser, id, date("예정 결제일"), date("배송 시작일"));
                System.out.println("일정 등록 완료");
            }
            case "12" -> {
                long id = number("프로젝트 ID");
                Path original = Path.of(input("업로드했던 원본 이미지 경로"));
                Path destination = Path.of(input("다른 폴더의 저장 경로(파일명 포함)"));
                byte[] saved = projects.getThumbnail(currentUser, id);
                if (saved == null) { System.out.println("등록된 대표 이미지가 없습니다."); break; }
                System.out.println("원본과 같은가: " + ImageFileService.downloadAndVerify(saved, original, destination));
            }
            case "0" -> currentUser = null;
            default -> System.out.println("번호를 다시 선택해 주세요.");
        }
    }

    private void adminMenu() {
        System.out.println("\n[관리자] 1. 심사 대기 목록  2. 승인  3. 거절  0. 로그아웃");
        switch (input("선택")) {
            case "1" -> approvals.pendingProjects(currentUser).forEach(p -> System.out.printf(
                    "프로젝트 #%d | %s | 메이커 #%d | 신청일 %s%n",
                    p.projectId(), p.title(), p.makerId(), p.submittedAt()));
            case "2" -> {
                approvals.approveProject(currentUser, number("승인할 프로젝트 ID"));
                System.out.println("프로젝트 승인 완료");
            }
            case "3" -> {
                long id = number("거절할 프로젝트 ID");
                approvals.rejectProject(currentUser, id, input("거절 사유"));
                System.out.println("프로젝트 거절 완료");
            }
            case "0" -> currentUser = null;
            default -> System.out.println("번호를 다시 선택해 주세요.");
        }
    }

    private ProjectDTO myProject(long id) {
        return projects.listMyProjects(currentUser).stream()
                .filter(p -> p.getProjectId() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("내 프로젝트가 아닙니다: " + id));
    }

    private ProjectDTO projectForm(ProjectDTO old) {
        ProjectDTO p = new ProjectDTO();
        p.setTitle(text("프로젝트 제목", old == null ? null : old.getTitle()));
        p.setSubtitle(text("부제목", old == null ? null : old.getSubtitle()));
        p.setIntroduction(text("소개", old == null ? null : old.getIntroduction()));
        p.setItemInfo(text("선물/상품 정보", old == null ? null : old.getItemInfo()));
        p.setGoalAmount(longValue("목표 금액", old == null ? null : old.getGoalAmount()));
        p.setCategory(text("카테고리(팀 DB ENUM 값)", old == null ? null : old.getCategory()));
        p.setFundingStartAt(dateValue("펀딩 시작일", old == null ? null : old.getFundingStartAt()));
        p.setFundingEndAt(dateValue("펀딩 종료일", old == null ? null : old.getFundingEndAt()));
        return p;
    }

    private RewardDTO rewardForm(RewardDTO old) throws IOException {
        RewardDTO r = new RewardDTO();
        r.setTitle(text("리워드 이름", old == null ? null : old.getTitle()));
        r.setContent(text("리워드 설명", old == null ? null : old.getContent()));
        r.setTotalCount(Math.toIntExact(longValue("제공 수량", old == null ? null : old.getTotalCount().longValue())));
        r.setPrice(longValue("가격", old == null ? null : old.getPrice()));
        String path = input("리워드 이미지 파일 경로" + (old == null ? "" : " (빈칸이면 기존 이미지)"));
        r.setImgBlob(path.isEmpty() && old != null ? old.getImgBlob() : ImageFileService.readImage(Path.of(path)));
        return r;
    }

    private String input(String label) {
        System.out.print(label + ": ");
        return scanner.nextLine().trim();
    }

    private String text(String label, String previous) {
        String entered = input(label + (previous == null ? "" : " [현재: " + previous + "]"));
        return entered.isEmpty() && previous != null ? previous : entered;
    }

    private long number(String label) { return Long.parseLong(input(label)); }

    private Long longValue(String label, Long previous) {
        String entered = input(label + (previous == null ? "" : " [현재: " + previous + "]"));
        return entered.isEmpty() && previous != null ? previous : Long.parseLong(entered);
    }

    private LocalDateTime date(String label) { return LocalDateTime.parse(input(label + " (yyyy-MM-dd HH:mm)"), DATE); }

    private LocalDateTime dateValue(String label, LocalDateTime previous) {
        String entered = input(label + " (yyyy-MM-dd HH:mm)" + (previous == null ? "" : " [현재: " + previous.format(DATE) + "]"));
        return entered.isEmpty() && previous != null ? previous : LocalDateTime.parse(entered, DATE);
    }
}
