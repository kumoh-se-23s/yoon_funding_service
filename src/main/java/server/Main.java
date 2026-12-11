package server;

import java.util.List;
import java.util.Scanner;

import javax.sql.DataSource;

import server.exception.DataAccessException;

import server.persistence.PooledDataSource;
import server.persistence.dao.*;
import server.persistence.dto.*;
import server.service.*;

import server.view.*;

import java.time.Duration;
import java.time.LocalDateTime;

public class Main {
    // ---------------- 객체 준비 ----------------
    // 싱글톤 커넥션 풀 : 프로그램 전체에서 이 하나만 사용
    private static final Scanner sc = new Scanner(System.in);

    private static final DataSource dataSource = PooledDataSource.getDataSource();

    // DAO는 커넥션을 직접 얻지 않으므로 DataSource가 필요 없음 (Service가 conn을 넘겨줌)
    private static final UserDAO userDAO = new UserDAO();
    private static final ProjectDAO projectDAO = new ProjectDAO();
    private static final ProjectImageDAO projectImageDAO = new ProjectImageDAO();
    private static final RewardDAO rewardDAO = new RewardDAO();
    private static final ProjectApprovalDAO projectApprovalDAO = new ProjectApprovalDAO();
    private static final FundingSupportDAO fundingSupportDAO = new FundingSupportDAO();
    private static final ReviewDAO reviewDAO = new ReviewDAO();
    private static final InterestDAO interestDAO = new InterestDAO();

    // Service는 DataSource를 받아 커넥션을 얻고 트랜잭션을 관리
    private static final InitDBService initDBService = new InitDBService(
            dataSource, new InitDAO(), userDAO, projectDAO, projectImageDAO,
            rewardDAO, projectApprovalDAO, fundingSupportDAO, reviewDAO, interestDAO);

    // 공통: 로그인 / 5번: 개인정보 수정
    private static final UserService userService = new UserService(dataSource, userDAO);
    private static final UserView userView = new UserView(sc);

    // 현재 로그인한 회원. 로그아웃 상태면 null
    private static UserDTO loginUser = null;

    // 1번: 메이커 펀딩 현황 / 6번: 프로젝트 목록 / 7번: 필터링
    private static final ProjectService projectService = new ProjectService(dataSource, projectDAO);
    private static final ProjectView projectView = new ProjectView();

    private static final FundingResultService fundingResultService =
            new FundingResultService(dataSource, new FundingResultDAO());

    // 8번: 리워드 신청 / 10번: 동시성 제어
    private static final FundingSupportService fss =
            new FundingSupportService(
                    dataSource,
                    fundingSupportDAO,
                    userDAO,
                    projectDAO,
                    rewardDAO
            );

    private static final RewardService rewardService = new RewardService(dataSource, rewardDAO);
    private static final RewardView rewardView = new RewardView(rewardService, fss);

    // 9번: 리뷰 및 별점 등록
    private static final ReviewService reviewService = new ReviewService(dataSource, reviewDAO);
    private static final ReviewView reviewView = new ReviewView(reviewDAO, reviewService, fss);

    public static void main(String[] args) {
        //initDB();                       //  검사에 필요한 사전 데이터를 insert하는 메소드 (실행 후 주석 처리)
        // 검사할 항목 하나만 주석 해제하여 실행

        // MAKER - 프로젝트별 펀딩 현황 및 배송 상태 조회 (5초 간격으로 성공, 실패 판정)
//        try (ScheduledExecutorService scheduler =
//                     fundingResultService.startAutomaticFinalization(5)) {
//            test01ViewFundingStatus();
//        }
        // test05UpdateProfile();          // SUPPORTER - 개인정보 수정
        // test06ViewProjects();           // SUPPORTER - 프로젝트 보기
        // test07FilterProjects();         // SUPPORTER - 프로젝트 필터링
        // test08ApplyReward();            // SUPPORTER - 리워드 신청
        // test09RegisterReview();         // SUPPORTER - 리뷰 및 별점 등록
        // test10ConcurrencyControl();     // SUPPORTER - 제공 가능 수량 동시성 제어
    }

    private static void initDB() {
        initDBService.initDB();
    }

    private static boolean login(String loginId, String password) {
        loginUser = userService.login(loginId, password);
        userView.printLogin(loginUser);
        return loginUser != null;
    }

    private static void logout() {
        loginUser = null;
    }

    private static boolean loginFromConsole(int maxTry) {
        for (int i = 1; i <= maxTry; i++) {
            System.out.println("=== 로그인 (" + i + "/" + maxTry + ") ===");
            String[] input = userView.inputLogin();
            if (login(input[0], input[1])) {
                return true;
            }
        }
        System.out.println("로그인에 " + maxTry + "번 실패하여 종료합니다.");
        return false;
    }

    private static void test01ViewFundingStatus() {
        if (!loginFromConsole(3)) {
            return;
        }
        try {
            List<ProjectDTO> projects = projectService.findByMaker(loginUser);
            projectView.printMakerProjects(projects);
            if (projects.isEmpty()) {
                return;
            }

            Long projectId = Long.parseLong(
                    userView.input("현황을 조회할 프로젝트 번호: "));

            ProjectFundingStatusDTO fundingStatus =
                    projectService.findFundingStatus(loginUser, projectId);

            projectView.printFundingStatus(
                    fundingStatus.getProject(),
                    fundingStatus.getRewards(),
                    fundingStatus.getSupporters());

            FundingResultService.DeliveryStatus deliveryStatus =
                    fundingResultService.getDeliveryStatus(
                            fundingStatus.getProject(),
                            LocalDateTime.now(),
                            Duration.ofSeconds(30));

            System.out.println("배송 상태: " + deliveryStatus.getDisplayName());

        } catch (NumberFormatException e) {
            System.out.println("프로젝트 번호는 정수로 입력해 주세요.");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        } catch (DataAccessException e) {
            System.out.println(
                    "펀딩 현황을 조회하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            logout();
        }
    }

    private static void test05UpdateProfile() {
        // 1) 로그인
        if (!loginFromConsole(3)) {
            return;
        }

        // 2) 현재 정보 보여주기
        UserDTO current = userService.findById(loginUser.getUserId());
        userView.printUser("현재 정보", current);

        // 3) 바꿀 정보 입력 (Enter = 기존 값 유지)
        UserDTO form = userView.inputProfileForm(current);
        String newPassword = userView.inputNewPassword();

        boolean nothingChanged = form.getNickname() == null && form.getEmail() == null
                && form.getAddress() == null && form.getDetailAddress() == null && newPassword == null;
        if (nothingChanged) {
            System.out.println("변경할 내용이 없어 수정하지 않았습니다.");
            logout();
            return;
        }

        // 4) 수정 실행 → 수정 대상은 loginUser로만 결정됨 (다른 사람 정보는 못 바꿈)
        boolean success = userService.updateProfile(loginUser, form, newPassword);
        if (success) {
            System.out.println("개인정보 수정 성공");
            userView.printUser("수정 후", userService.findById(loginUser.getUserId()));
            if (newPassword != null) {
                System.out.println("비밀번호가 변경되었습니다. 다음 로그인부터 새 비밀번호를 사용하세요.");
            }
        } else {
            // 실패 사유(중복 닉네임 등)는 Service에서 rollback 후 출력됨
            userView.printUser("현재 정보 (변경 없음)", userService.findById(loginUser.getUserId()));
        }

        //logout();
    }

    private static void test06ViewProjects() {
        Integer sort = projectView.inputSort(sc);

        if (sort == null) {
            return;
        }

        try {
            projectView.printProjects(
                    projectService.findAll(sort),
                    projectService.findSoldOutProjectIds()
            );
        } catch (DataAccessException e) {
            System.out.println("프로젝트 목록을 조회하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    private static void test07FilterProjects() {
        int[] filters = projectView.inputFilters(sc);

        if (filters == null) {
            return;
        }

        Integer sort = projectView.inputSort(sc);

        if (sort == null) {
            return;
        }

        try {
            projectView.printProjects(
                    projectService.findByFilter(filters[0], filters[1], sort),
                    projectService.findSoldOutProjectIds()
            );
        } catch (DataAccessException e) {
            System.out.println("필터에 맞는 프로젝트를 조회하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    private static void test08ApplyReward() {
        if (!loginFromConsole(3)) {
            return;
        }
        try {
            SupportView supportView = new SupportView(
                    dataSource, loginUser, sc, projectView, projectService, rewardView, rewardService, fss
            );
            supportView.supportView();
            System.out.println();
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            logout();
        }
    }

    private static void test09RegisterReview() {
        if (!loginFromConsole(3)) {
            return;
        }
        try {
            reviewView.input(sc, loginUser);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            logout();
        }
    }

    private static void test10ConcurrencyControl() {
        if (!loginFromConsole(3)) {
            return;
        }
        try {
            rewardDAO.update(dataSource.getConnection(), 0, 6, 4);
            try {
                SupportView supportView = new SupportView(
                        dataSource, loginUser, sc, projectView, projectService, rewardView, rewardService, fss
                );
                SupportRequestDTO srDTO = supportView.input();
                fss.support(srDTO);
                //fss.checkCountSupporterByReward(srDTO.getRewardId());
                System.out.println();
            } catch (Exception e) {
                e.printStackTrace();
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            logout();
        }
    }

}
