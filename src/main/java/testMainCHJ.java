import client.view.*;
import global.protocol.dto.*;
import global.protocol.dto.item.RewardItem;
import global.protocol.type.DetailAction;
import org.apache.ibatis.session.SqlSessionFactory;
import server.handler.*;
import server.persistence.MyBatisConnectionFactory;
import server.persistence.PooledDataSource;
import server.persistence.dao.FundingSupportDAO;
import server.persistence.dao.LikeDAO;
import server.persistence.dao.ProjectDetailDAO;
import server.persistence.dao.ReviewDAO;
import server.persistence.dao.UserDAO;
import server.persistence.dto.UserDTO;
import server.service.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * [CHJ 담당 기능 직접 입력 테스트]
 *
 * 리워드 신청/취소, 동시성 제어, 후원 내역 조회, 리뷰 등록/조회, 좋아요 토글, 프로젝트 상세보기를
 * 콘솔에서 직접 입력하며 시험한다.
 *
 * - 통신은 다른 팀원 담당이라, 서버 Handler 를 직접 호출하고 결과를 클라이언트 화면(client.view)으로 출력한다.
 * - 서버 처리 과정은 ServerLog 로 같은 콘솔에 함께 찍힌다.
 * - 메뉴는 유저 유형과 상관없이 모두 열려 있다. (예: 메이커로 로그인해 리워드 신청 → ONLY_SUPPORTER 확인)
 *   단, 2번 상세보기 안의 메뉴는 서버가 유저 유형별로 정해 준 것만 나온다.
 * - 이 테스트로 신청·등록한 데이터는 실제 DB 에 남는다. (리워드 신청은 4번 취소로 되돌릴 수 있음)
 */
public class testMainCHJ {

    private static final Scanner sc = new Scanner(System.in);
    private static final ConsoleInput in = new ConsoleInput(sc);

    // ---------------- 서버 쪽 (Handler → Service → DAO → MyBatis) ----------------
    private static final SqlSessionFactory sqlSessionFactory = MyBatisConnectionFactory.getSqlSessionFactory();
    private static final FundingSupportDAO supportDAO = new FundingSupportDAO();
    private static final LikeDAO likeDAO = new LikeDAO();

    private static final SupportHandler supportHandler =
            new SupportHandler(new SupportService(sqlSessionFactory, supportDAO));
    private static final ReviewHandler reviewHandler =
            new ReviewHandler(new ReviewService(sqlSessionFactory, new ReviewDAO(), supportDAO));
    private static final LikeHandler likeHandler =
            new LikeHandler(new LikeService(sqlSessionFactory, likeDAO, supportDAO));
    private static final ProjectDetailHandler detailHandler =
            new ProjectDetailHandler(new ProjectDetailService(sqlSessionFactory, new ProjectDetailDAO(), likeDAO));

    // 로그인 (다른 팀원의 UserService 를 수정 없이 사용)
    private static final UserService userService = new UserService(PooledDataSource.getDataSource(), new UserDAO());

    // ---------------- 클라이언트 화면 ----------------
    private static final ProjectDetailClientView detailView = new ProjectDetailClientView(in);
    private static final SupportClientView supportView = new SupportClientView(in);
    private static final MySupportClientView mySupportView = new MySupportClientView(in);
    private static final ReviewClientView reviewView = new ReviewClientView(in);
    private static final LikeClientView likeView = new LikeClientView();

    /** 현재 로그인한 사용자 (통신이 붙으면 서버가 연결별로 들고 있을 값) */
    private static UserDTO loginUser;

    public static void main(String[] args) {
        System.out.println("=== CHJ 담당 기능 테스트 ===");
        while (true) {
            printMenu();
            int menu = in.number("선택: ", 0, 9);
            try {
                switch (menu) {
                    case 1 -> login();
                    case 2 -> projectDetail();
                    case 3 -> supportReward();
                    case 4 -> cancelSupport();
                    case 5 -> mySupportList();
                    case 6 -> writeReview();
                    case 7 -> getReview();
                    case 8 -> toggleLike();
                    case 9 -> concurrency();
                    case 0 -> {
                        System.out.println("테스트를 종료합니다.");
                        return;
                    }
                }
            } catch (Exception e) {
                // 입력 처리 중 예상 못한 오류가 나도 메뉴로 돌아온다
                System.out.println("[오류] " + e);
            }
        }
    }

    private static void printMenu() {
        System.out.println();
        System.out.println("==============================================");
        System.out.println(" 로그인: " + (loginUser == null ? "(없음)"
                : loginUser.getNickname() + " / userId=" + loginUser.getUserId() + " / " + loginUser.getRole()));
        System.out.println("----------------------------------------------");
        System.out.println(" 1. 로그인 / 사용자 바꾸기");
        System.out.println(" 2. 프로젝트 상세보기 (사진 보기·신청·좋아요·리뷰 보기)");
        System.out.println(" 3. 리워드 신청          [서포터]");
        System.out.println(" 4. 리워드 취소          [서포터]");
        System.out.println(" 5. 후원 내역 조회       [서포터]");
        System.out.println(" 6. 리뷰/별점 등록       [서포터]");
        System.out.println(" 7. 리뷰 조회            [메이커]");
        System.out.println(" 8. 좋아요 / 좋아요 취소 [서포터]");
        System.out.println(" 9. 리워드 신청 동시성 제어 (여러 서포터 동시 신청)");
        System.out.println(" 0. 종료");
        System.out.println("==============================================");
    }

    // ==================================================================
    // 1. 로그인
    // ==================================================================

    private static void login() {
        String loginId = in.line("아이디   : ");
        String password = in.line("비밀번호 : ");
        UserDTO user = userService.login(loginId, password);
        if (user == null) {
            System.out.println("[실패] 아이디 또는 비밀번호가 올바르지 않습니다.");
            return;
        }
        loginUser = user;
        System.out.println("[성공] " + user.getNickname() + "(" + user.getRole() + ") 로 로그인했습니다.");
    }

    // ==================================================================
    // 2. 프로젝트 상세보기 → 유형별 메뉴
    // ==================================================================

    private static void projectDetail() {
        long projectId = in.number("상세보기할 프로젝트 ID (0: 돌아가기): ");
        if (projectId <= 0) return;

        while (true) {
            ProjectDetailResponse detail =
                    show(detailHandler.projectDetail(loginUser, detailView.makeProjectDetail(projectId)));
            if (detail == null) return;
            detailView.printProjectDetail(detail);

            DetailAction action = detailView.selectAction(detail);
            if (action == null) return;
            switch (action) {
                case SUPPORT_REWARD -> doSupportReward(projectId);
                case TOGGLE_LIKE -> doToggleLike(projectId);
                case GET_REVIEW -> doGetReview(projectId);
                case GET_REWARD_IMAGE -> detailView.browseRewardImages(detail,
                        req -> show(detailHandler.getRewardImage(loginUser, req)));
                case GET_PROJECT_IMAGE -> detailView.showProjectImage(detail,
                        req -> show(detailHandler.getProjectImage(loginUser, req)));
            }
        }
    }

    // ==================================================================
    // 3~8. 기능별 직접 호출
    // ==================================================================

    /**
     * 프로젝트 ID 를 먼저 받아 신청할 수 있는 프로젝트인지 확인한 뒤에 리워드를 입력받는다.
     * 없는 프로젝트, 승인되지 않은 프로젝트, 준비 중·마감된 프로젝트, 리워드가 모두 소진된 프로젝트는
     * 리워드를 입력받지 않고 바로 돌아간다.
     */
    private static void supportReward() {
        long projectId = in.number("신청할 프로젝트 ID (0: 돌아가기): ");
        if (projectId <= 0) return;

        // 1) 상세보기 요청으로 프로젝트 검증 (없음 / 미승인 → 서버가 오류 코드로 응답)
        HandlerResult<ProjectDetailResponse> r =
                detailHandler.projectDetail(loginUser, detailView.makeProjectDetail(projectId));
        if (!r.isSuccess()) {
            ResultView.error(r.getErrorCode());
            return;
        }
        // 2) 신청 가능한 상태인지 확인 (준비 중 / 마감 / 서포터 아님 / 전부 소진)
        ProjectDetailResponse detail = r.getBody();
        if (!supportView.checkSupportable(detail)) return;

        // 3) 리워드 표를 보여 주고 리워드 입력 → 신청
        System.out.println("\n[" + detail.getProjectId() + "] " + detail.getTitle());
        detailView.printRewards(detail);
        doSupportReward(projectId);
    }

    private static void doSupportReward(long projectId) {
        SupportRewardRequest req = supportView.inputSupportReward(projectId);
        if (req == null) return;
        SupportRewardResponse res = show(supportHandler.supportReward(loginUser, req));
        if (res != null) supportView.printSupportReward(res);
    }

    private static void cancelSupport() {
        CancelSupportRequest req = supportView.inputCancelSupport();
        if (req == null) return;
        CancelSupportResponse res = show(supportHandler.cancelSupport(loginUser, req));
        if (res != null) supportView.printCancelSupport(res);
    }

    private static void mySupportList() {
        MySupportListResponse res = show(supportHandler.mySupportList(loginUser, mySupportView.inputMySupportList()));
        if (res != null) mySupportView.printMySupportList(res);
    }

    private static void writeReview() {
        WriteReviewRequest req = reviewView.inputWriteReview();
        if (req == null) return;
        WriteReviewResponse res = show(reviewHandler.writeReview(loginUser, req));
        if (res != null) reviewView.printWriteReview(res);
    }

    private static void getReview() {
        GetReviewRequest req = reviewView.inputGetReview();
        if (req != null) doGetReview(req.getProjectId());
    }

    private static void doGetReview(long projectId) {
        GetReviewResponse res = show(reviewHandler.getReview(loginUser, new GetReviewRequest(projectId)));
        if (res != null) reviewView.printGetReview(res);
    }

    private static void toggleLike() {
        long projectId = in.number("좋아요할 프로젝트 ID (0: 돌아가기): ");
        if (projectId > 0) doToggleLike(projectId);
    }

    private static void doToggleLike(long projectId) {
        ToggleLikeResponse res = show(likeHandler.toggleLike(loginUser, likeView.makeToggleLike(projectId)));
        if (res != null) likeView.printToggleLike(res);
    }

    // ==================================================================
    // 9. 동시성 제어
    // ==================================================================

    /**
     * 입력한 서포터들이 같은 리워드를 "동시에" 신청한다. (로그인과 상관없이 서포터 ID 로 지정)
     * 남은 수량보다 많이 팔리지 않는지 확인하고, 끝나면 테스트 신청을 취소해 되돌릴 수 있다.
     */
    private static void concurrency() {
        System.out.println("\n===== 리워드 신청 동시성 제어 =====");
        System.out.println("* 예) 프로젝트 4, 리워드 7, 수량 1, 서포터 5,11,12,13,14,15 → 남은 4개를 6명이 동시에 신청");
        long projectId = in.number("프로젝트 ID: ");
        long rewardId = in.number("리워드 ID: ");
        int count = in.number("1명당 신청 수량: ", 1, 100);
        String line = in.line("동시에 신청할 서포터 ID (쉼표로 구분): ");

        List<UserDTO> supporters = new ArrayList<>();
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

        // 모든 스레드를 준비시킨 뒤 한꺼번에 출발
        ExecutorService pool = Executors.newFixedThreadPool(supporters.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<HandlerResult<SupportRewardResponse>>> futures = new ArrayList<>();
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
        List<long[]> succeeded = new ArrayList<>();   // {서포터 순번, 후원ID}
        for (int i = 0; i < supporters.size(); i++) {
            UserDTO user = supporters.get(i);
            try {
                HandlerResult<SupportRewardResponse> r = futures.get(i).get();
                if (r.isSuccess()) {
                    succeeded.add(new long[]{i, r.getBody().getSupportId()});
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

        if (!succeeded.isEmpty() && in.yes("테스트로 신청한 후원 " + succeeded.size() + "건을 취소해서 수량을 되돌릴까요?")) {
            for (long[] s : succeeded) {
                UserDTO user = supporters.get((int) s[0]);
                HandlerResult<CancelSupportResponse> r = supportHandler.cancelSupport(user, new CancelSupportRequest(s[1]));
                System.out.println("  후원 " + s[1] + " 취소: " + (r.isSuccess() ? "완료" : r.getErrorCode().getMessage()));
            }
            printRewardStock("되돌린 후", supporters.get(0), projectId, rewardId);
        }
    }

    /** 상세보기로 리워드의 신청/총수량을 읽어 한 줄로 보여 준다 */
    private static void printRewardStock(String label, UserDTO viewer, long projectId, long rewardId) {
        HandlerResult<ProjectDetailResponse> r = detailHandler.projectDetail(viewer, new ProjectDetailRequest(projectId));
        if (!r.isSuccess()) {
            System.out.println("[" + label + "] 리워드 수량 조회 실패: " + r.getErrorCode().getMessage());
            return;
        }
        RewardItem reward = r.getBody().getRewards().stream()
                .filter(x -> x.getRewardId() == rewardId)
                .findFirst().orElse(null);
        if (reward == null) {
            System.out.println("[" + label + "] 프로젝트 " + projectId + " 에 리워드 " + rewardId + " 이(가) 없습니다.");
            return;
        }
        System.out.println("[" + label + "] 리워드 " + rewardId + " '" + reward.getRewardName() + "': 신청 "
                + reward.getAppliedCount() + "/" + reward.getTotalCount() + ", 남은 수량 " + reward.getRemainCount()
                + (reward.isSoldOut() ? " (소진)" : ""));
    }

    // ==================================================================
    // 공통
    // ==================================================================

    /** Handler 결과를 출력하고, 성공이면 응답 본문을, 실패면 null 을 돌려준다 (통신 계층의 응답 처리 대신) */
    private static <T> T show(HandlerResult<T> result) {
        if (result.isSuccess()) {
            ResultView.success(result.getSuccessCode());
            return result.getBody();
        }
        ResultView.error(result.getErrorCode());
        return null;
    }
}
