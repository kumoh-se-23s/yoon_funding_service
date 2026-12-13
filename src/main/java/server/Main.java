package server;

import java.util.List;
import java.util.Scanner;

import javax.sql.DataSource;

import global.protocol.type.DetailAction;
import server.error.FundingException;
import server.exception.DataAccessException;

import server.persistence.PooledDataSource;
import server.persistence.dao.*;
import server.persistence.dto.*;
import server.service.*;

import server.view.*;

// 8~10번 (MyBatis 버전)에서 사용
import client.view.*;
import global.protocol.dto.*;
import org.apache.ibatis.session.SqlSessionFactory;
import server.handler.*;
import server.persistence.MyBatisConnectionFactory;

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

    // 8~10번: 리워드 신청/취소, 후원 내역, 리뷰 등록/조회, 좋아요, 프로젝트 상세보기 (MyBatis)
    // 통신은 다른 팀원 담당이라, 여기서는 서버 Handler 를 직접 호출하고
    // 결과를 클라이언트 화면(client.view)으로 출력해서 이벤트 흐름을 확인한다.
    private static final SqlSessionFactory sqlSessionFactory = MyBatisConnectionFactory.getSqlSessionFactory();
    private static final SupportService fss = new SupportService(sqlSessionFactory, fundingSupportDAO);
    private static final ReviewService reviewService = new ReviewService(sqlSessionFactory, reviewDAO, fundingSupportDAO);
    private static final LikeDAO likeDAO = new LikeDAO();

    private static final SupportHandler supportHandler = new SupportHandler(fss);
    private static final ReviewHandler reviewHandler = new ReviewHandler(reviewService);
    private static final LikeHandler likeHandler =
            new LikeHandler(new LikeService(sqlSessionFactory, likeDAO, fundingSupportDAO));
    private static final ProjectDetailHandler detailHandler =
            new ProjectDetailHandler(new ProjectDetailService(sqlSessionFactory, new ProjectDetailDAO(), likeDAO));

    private static final ConsoleInput consoleInput = new ConsoleInput(sc);
    private static final ProjectDetailClientView detailClientView = new ProjectDetailClientView(consoleInput);
    private static final SupportClientView supportClientView = new SupportClientView(consoleInput);
    private static final MySupportClientView mySupportClientView = new MySupportClientView(consoleInput);
    private static final ReviewClientView reviewClientView = new ReviewClientView(consoleInput);
    private static final LikeClientView likeClientView = new LikeClientView();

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
        // test08ApplyReward();            // 프로젝트 상세보기 → (SUPPORTER) 리워드 신청·좋아요 / (MAKER) 리뷰 조회
        // test09RegisterReview();         // SUPPORTER - 후원 내역 조회 → 리뷰 및 별점 등록 / 리워드 취소
        // test10ConcurrencyControl();     // SUPPORTER - 제공 가능 수량 동시성 제어 (여러 서포터 동시 신청)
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

    // 로그인 중 DB 장애는 비밀번호 오류로 세지 않고, 안내 후 로그인 절차를 끝낸다 (11.27. 공통 로그인 수정 요청)
    private static boolean loginFromConsole(int maxTry) {
        for (int i = 1; i <= maxTry; i++) {
            System.out.println("=== 로그인 (" + i + "/" + maxTry + ") ===");
            String[] input = userView.inputLogin();
            try {
                if (login(input[0], input[1])) {
                    return true;
                }
            } catch (DataAccessException e) {
                System.out.println("DB 오류로 로그인할 수 없습니다. 잠시 후 다시 시도해 주세요.");
                return false;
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

        try {
            // 2) 현재 정보 보여주기
            UserDTO current = userService.findById(loginUser.getUserId());
            userView.printUser("현재 정보", current);

            // 3) 바꿀 정보 입력 (Enter = 기존 값 유지)
            UserDTO form = userView.inputProfileForm(current);
            String newPassword = userView.inputNewPassword();
            String currentPassword = (newPassword == null) ? null : userView.input("현재 비밀번호 (본인 확인) : ");

            boolean nothingChanged = form.getNickname() == null && form.getEmail() == null
                    && form.getAddress() == null && form.getDetailAddress() == null && newPassword == null;
            if (nothingChanged) {
                System.out.println("변경할 내용이 없어 수정하지 않았습니다.");
                return;
            }

            // 4) 수정 실행 → 수정 대상은 loginUser로만 결정됨 (다른 사람 정보는 못 바꿈)
            UserDTO updated = userService.updateProfile(loginUser, form, currentPassword, newPassword);
            System.out.println("개인정보 수정 성공");
            userView.printUser("수정 후", updated);
            if (newPassword != null) {
                System.out.println("비밀번호가 변경되었습니다. 다음 로그인부터 새 비밀번호를 사용하세요.");
            }
        } catch (FundingException e) {
            // 업무상 거절 : 닉네임/이메일 중복, 현재 비밀번호 불일치, 입력값 오류 → 서비스가 rollback 한 뒤 사유만 안내
            System.out.println("[수정 실패] " + e.getErrorCode().getMessage());
        } catch (DataAccessException e) {
            System.out.println("DB 오류로 개인정보를 수정하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            logout();
        }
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
            while (true) {
                int projectId = consoleInput.number("\n상세보기할 프로젝트 ID (0: 종료): ");
                if (projectId <= 0) {
                    break;
                }
                projectDetailLoop(projectId);
            }
        } finally {
            logout();
        }
    }

    private static void projectDetailLoop(long projectId) {
        while (true) {
            ProjectDetailResponse detail =
                    showResult(detailHandler.projectDetail(loginUser, detailClientView.makeProjectDetail(projectId)));
            if (detail == null) {
                return;
            }
            detailClientView.printProjectDetail(detail);

            DetailAction action = detailClientView.selectAction(detail);
            if (action == null) {
                return;
            }
            switch (action) {
                case SUPPORT_REWARD: {
                    SupportRewardRequest req = supportClientView.inputSupportReward(projectId);
                    if (req != null) {
                        SupportRewardResponse res = showResult(supportHandler.supportReward(loginUser, req));
                        if (res != null) supportClientView.printSupportReward(res);
                    }
                    break;
                }
                case TOGGLE_LIKE: {
                    ToggleLikeResponse res =
                            showResult(likeHandler.toggleLike(loginUser, likeClientView.makeToggleLike(projectId)));
                    if (res != null) likeClientView.printToggleLike(res);
                    break;
                }
                case GET_REWARD_IMAGE: {
                    detailClientView.browseRewardImages(detail,
                            req -> showResult(detailHandler.getRewardImage(loginUser, req)));
                    break;
                }
                case GET_PROJECT_IMAGE: {
                    detailClientView.showProjectImage(detail,
                            req -> showResult(detailHandler.getProjectImage(loginUser, req)));
                    break;
                }
                case GET_REVIEW: {
                    GetReviewResponse res = showResult(reviewHandler.getReview(loginUser, new GetReviewRequest(projectId)));
                    if (res != null) reviewClientView.printGetReview(res);
                    break;
                }
            }
        }
    }

    private static void test09RegisterReview() {
        if (!loginFromConsole(3)) {
            return;
        }
        try {
            while (true) {
                System.out.println("\n===== 마이페이지 =====");
                System.out.println("1. 후원 내역 조회");
                System.out.println("2. 리뷰 및 별점 등록");
                System.out.println("3. 리워드 취소");
                System.out.println("0. 종료");
                int menu = consoleInput.number("선택: ", 0, 3);
                if (menu == 0) {
                    break;
                }
                if (menu == 1) {
                    MySupportListResponse res = showResult(
                            supportHandler.mySupportList(loginUser, mySupportClientView.inputMySupportList()));
                    if (res != null) mySupportClientView.printMySupportList(res);
                } else if (menu == 2) {
                    WriteReviewRequest req = reviewClientView.inputWriteReview();
                    if (req != null) {
                        WriteReviewResponse res = showResult(reviewHandler.writeReview(loginUser, req));
                        if (res != null) reviewClientView.printWriteReview(res);
                    }
                } else {
                    CancelSupportRequest req = supportClientView.inputCancelSupport();
                    if (req != null) {
                        CancelSupportResponse res = showResult(supportHandler.cancelSupport(loginUser, req));
                        if (res != null) supportClientView.printCancelSupport(res);
                    }
                }
            }
        } finally {
            logout();
        }
    }

    /**
     * 10번: 리워드 신청 동시성 제어.
     * 입력한 서포터들이 같은 리워드를 "동시에" 신청하게 하고, 남은 수량보다 많이 팔리지 않는지 확인한다.
     * 끝나면 테스트로 신청한 후원을 취소해서 원래 수량으로 되돌릴 수 있다.
     */
    private static void test10ConcurrencyControl() {
        System.out.println("\n===== 리워드 신청 동시성 제어 =====");
        long projectId = consoleInput.number("프로젝트 ID: ");
        long rewardId = consoleInput.number("리워드 ID: ");
        int count = consoleInput.number("1명당 신청 수량: ", 1, 100);
        String line = consoleInput.line("동시에 신청할 서포터 ID (쉼표로 구분, 예: 5,6,9,10,11): ");

        List<UserDTO> supporters = new java.util.ArrayList<>();
        for (String token : line.split(",")) {
            try {
                UserDTO user = userService.findById(Long.parseLong(token.trim()));
                if (user == null) {
                    System.out.println("  회원 " + token.trim() + " 없음 → 제외");
                } else {
                    supporters.add(user);
                }
            } catch (NumberFormatException e) {
                System.out.println("  '" + token.trim() + "' 은(는) 숫자가 아님 → 제외");
            }
        }
        if (supporters.isEmpty()) {
            System.out.println("신청할 서포터가 없습니다.");
            return;
        }

        printRewardStock("신청 전", supporters.get(0), projectId, rewardId);

        // 모든 스레드가 준비된 뒤 한꺼번에 출발시킨다
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(supporters.size());
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        List<java.util.concurrent.Future<HandlerResult<SupportRewardResponse>>> futures = new java.util.ArrayList<>();
        for (UserDTO user : supporters) {
            SupportRewardRequest req = SupportRewardRequest.builder()
                    .projectId(projectId).rewardId(rewardId).rewardCount(count).build();
            futures.add(pool.submit(() -> {
                start.await();
                return supportHandler.supportReward(user, req);
            }));
        }
        start.countDown();

        TablePrinter table = new TablePrinter("서포터", "결과", "후원ID", "신청 후 남은 수량 / 실패 사유").alignRight(0, 2);
        List<Long[]> succeeded = new java.util.ArrayList<>();   // {userIndex, supportId}
        for (int i = 0; i < supporters.size(); i++) {
            UserDTO user = supporters.get(i);
            try {
                HandlerResult<SupportRewardResponse> r = futures.get(i).get();
                if (r.isSuccess()) {
                    succeeded.add(new Long[]{(long) i, r.getBody().getSupportId()});
                    table.addRow(user.getUserId(), "성공", r.getBody().getSupportId(), r.getBody().getRemainQty() + "개");
                } else {
                    table.addRow(user.getUserId(), "실패", "-", r.getErrorCode().getMessage());
                }
            } catch (Exception e) {
                table.addRow(user.getUserId(), "오류", "-", e.toString());
            }
        }
        pool.shutdown();

        System.out.println("\n[동시 신청 결과] 성공 " + succeeded.size() + "명 / 실패 " + (supporters.size() - succeeded.size()) + "명");
        table.print();
        printRewardStock("신청 후", supporters.get(0), projectId, rewardId);

        if (!succeeded.isEmpty() && consoleInput.yes("테스트로 신청한 후원 " + succeeded.size() + "건을 취소해서 수량을 되돌릴까요?")) {
            for (Long[] s : succeeded) {
                UserDTO user = supporters.get(s[0].intValue());
                HandlerResult<CancelSupportResponse> r = supportHandler.cancelSupport(user, new CancelSupportRequest(s[1]));
                System.out.println("  후원 " + s[1] + " 취소: " + (r.isSuccess() ? "완료" : r.getErrorCode().getMessage()));
            }
            printRewardStock("되돌린 후", supporters.get(0), projectId, rewardId);
        }
    }

    // 상세보기로 리워드의 신청/총수량을 읽어 한 줄로 보여 준다
    private static void printRewardStock(String label, UserDTO viewer, long projectId, long rewardId) {
        HandlerResult<ProjectDetailResponse> r = detailHandler.projectDetail(viewer, new ProjectDetailRequest(projectId));
        if (!r.isSuccess()) {
            System.out.println("[" + label + "] 리워드 수량 조회 실패: " + r.getErrorCode().getMessage());
            return;
        }
        r.getBody().getRewards().stream()
                .filter(x -> x.getRewardId() == rewardId)
                .findFirst()
                .ifPresentOrElse(
                        x -> System.out.println("[" + label + "] 리워드 " + rewardId + " '" + x.getRewardName() + "': 신청 "
                                + x.getAppliedCount() + "/" + x.getTotalCount() + ", 남은 수량 " + x.getRemainCount()
                                + (x.isSoldOut() ? " (소진)" : "")),
                        () -> System.out.println("[" + label + "] 프로젝트 " + projectId + " 에 리워드 " + rewardId + " 이(가) 없습니다."));
    }

    // Handler 결과를 출력하고, 성공이면 응답 본문을, 실패면 null 을 돌려준다
    private static <T> T showResult(HandlerResult<T> result) {
        if (result.isSuccess()) {
            ResultView.success(result.getSuccessCode());
            return result.getBody();
        }
        ResultView.error(result.getErrorCode());
        return null;
    }

}
