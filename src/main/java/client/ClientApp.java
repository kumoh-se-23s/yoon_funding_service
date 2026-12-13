package client;

import client.network.ServerConnection;
import client.view.*;
import global.network.Protocol;
import global.network.Response;
import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import global.protocol.dto.*;
import global.protocol.type.DetailAction;
import server.exception.BusinessException;
import server.service.ImageFileService;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.format.DateTimeParseException;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.function.Consumer;

/**
 * 크라우드펀딩 클라이언트 (TCP).
 *
 * 실행 : ClientApp [서버IP] [포트]      기본 localhost 5000
 *
 * - 로그인 전 : 회원가입 / 로그인 / 종료
 * - 로그인 후 : 로그인 응답의 유형(role)에 맞는 메뉴만 보여 준다. (기능 제한)
 *               서버도 세션의 사용자 유형으로 다시 검사하므로, 메뉴에 없는 요청을 보내도 거절된다.
 * - 각 기능의 입력/출력 화면은 담당 팀원의 client.view 클래스를 그대로 쓰고,
 *   예전에 Handler 를 직접 부르던 자리를 서버 요청(ServerConnection.request)으로 바꿨다.
 */
public class ClientApp {

    private static final int MAX_LOGIN_TRY = 3;

    private final ServerConnection conn;
    private final ConsoleInput in = new ConsoleInput(new Scanner(System.in));

    private final UserClientView userView = new UserClientView(in);
    private final ProjectDetailClientView detailView = new ProjectDetailClientView(in);
    private final SupportClientView supportView = new SupportClientView(in);
    private final MySupportClientView mySupportView = new MySupportClientView(in);
    private final ReviewClientView reviewView = new ReviewClientView(in);
    private final LikeClientView likeView = new LikeClientView();
    // 이미지 파일 읽기는 내 컴퓨터 파일을 읽는 도구라 (DB 접근 없음) 팀원 콘솔과 같은 것을 쓴다
    private final ProjectManagementClientView projectView =
            new ProjectManagementClientView(in, ImageFileService::readImage);

    /** 로그인 응답 (화면 표시와 메뉴 선택용. 실제 로그인 상태는 서버 세션에 있음) */
    private LoginResponse loginUser;

    public ClientApp(ServerConnection conn) {
        this.conn = conn;
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : Protocol.DEFAULT_PORT;

        System.out.println("서버 " + host + ":" + port + " 에 연결합니다...");
        try (ServerConnection conn = new ServerConnection(host, port)) {
            System.out.println("서버에 연결되었습니다.");
            new ClientApp(conn).run();
        } catch (ConnectException | SocketTimeoutException e) {
            System.out.println("서버에 연결할 수 없습니다. 서버가 켜져 있는지, IP/포트가 맞는지 확인해 주세요.");
        } catch (UnknownHostException e) {
            System.out.println("서버 주소를 찾을 수 없습니다: " + host);
        } catch (IOException e) {
            System.out.println("서버 연결 중 오류: " + e.getMessage());
        }
        System.out.println("프로그램을 종료합니다.");
    }

    /** 메인 루프. false 를 돌려받으면 종료 */
    public void run() {
        while (true) {
            try {
                boolean keepGoing = (loginUser == null) ? startMenu() : roleMenu();
                if (!keepGoing) return;
            } catch (UncheckedIOException e) {
                System.out.println("\n서버와의 연결이 끊어졌습니다. (" + e.getCause().getMessage() + ")");
                return;
            } catch (NoSuchElementException e) {
                return;   // 입력 끝 (Ctrl+D 등)
            } catch (BusinessException e) {
                System.out.println(e.getMessage());
            } catch (NumberFormatException | ArithmeticException e) {
                System.out.println("입력한 정수의 형식과 범위를 확인해 주세요.");
            } catch (DateTimeParseException e) {
                System.out.println("유효한 날짜와 시각을 yyyy-MM-dd HH:mm 형식으로 입력해 주세요.");
            } catch (IOException | InvalidPathException e) {
                System.out.println("이미지 파일과 경로를 확인해 주세요.");
            }
        }
    }

    // =====================================================================
    // 로그인 전
    // =====================================================================

    private boolean startMenu() {
        switch (userView.startMenu(conn.getAddress())) {
            case 1 -> signUp();
            case 2 -> login();
            case 0 -> { return false; }
        }
        return true;
    }

    private void signUp() {
        SignUpRequest req = userView.inputSignUp();
        if (req == null) return;
        SignUpResponse res = call(HandlingCode.SIGN_UP, req, SignUpResponse.class);
        if (res != null) userView.printSignUp(res);
    }

    /** 3번까지 시도. 서버 응답의 실패 사유를 그대로 보여 주고, 입력 실수가 아닌 거절은 바로 멈춘다 */
    private void login() {
        for (int i = 1; i <= MAX_LOGIN_TRY; i++) {
            Response<LoginResponse> r = send(HandlingCode.LOGIN, userView.inputLogin(i, MAX_LOGIN_TRY), LoginResponse.class);
            if (r.isSuccess()) {
                loginUser = r.getBody();
                ResultView.success(r.getSuccessCode());
                userView.printLogin(loginUser);
                return;
            }
            ResultView.error(r.getErrorCode());
            // 아이디/비밀번호 불일치, 입력 누락만 다시 시도. (중복 로그인, 서버 DB 오류는 횟수와 상관없이 종료)
            if (r.getErrorCode() != ErrorCode.LOGIN_FAILED && r.getErrorCode() != ErrorCode.INVALID_INPUT) return;
        }
        System.out.println("로그인에 " + MAX_LOGIN_TRY + "번 실패했습니다.");
    }

    private void logout() {
        Response<ResultDTO> r = send(HandlingCode.LOGOUT, new LogoutRequest(), ResultDTO.class);
        if (r.isSuccess()) ResultView.success(r.getSuccessCode());
        else ResultView.error(r.getErrorCode());
        loginUser = null;
    }

    // =====================================================================
    // 로그인 후 : 유형별 메뉴 (기능 제한)
    // =====================================================================

    private boolean roleMenu() throws IOException {
        switch (loginUser.getRole()) {
            case "supporter" -> supporterMenu();
            case "maker" -> makerMenu();
            case "admin" -> adminMenu();
            default -> {
                System.out.println("알 수 없는 사용자 유형입니다: " + loginUser.getRole());
                logout();
            }
        }
        return true;
    }

    private void supporterMenu() {
        switch (userView.supporterMenu(loginUser)) {
            case 1 -> projectDetail(in.number("상세보기할 프로젝트 ID (0: 돌아가기): "));
            case 2 -> supportReward();
            case 3 -> cancelSupport();
            case 4 -> mySupportList();
            case 5 -> writeReview();
            case 6 -> {
                long projectId = in.number("좋아요할 프로젝트 ID (0: 돌아가기): ");
                if (projectId > 0) toggleLike(projectId);
            }
            case 7 -> myInfo();
            case 8 -> updateProfile();
            case 0 -> logout();
        }
    }

    private void makerMenu() throws IOException {
        userView.makerExtraMenu(loginUser);
        switch (projectView.makerMenu()) {
            case "1" -> display(HandlingCode.REGISTER_PROJECT, projectView.registerProject(), ProjectRegistrationResultDTO.class,
                    dto -> System.out.println("등록 완료 / projectId = " + dto.projectId()));
            case "2" -> display(HandlingCode.REGISTER_REWARD,
                    new RegisterRewardRequest(projectView.projectId(), projectView.rewardForm(null)), RewardRegistrationResultDTO.class,
                    dto -> System.out.println("등록 완료 / rewardId = " + dto.rewardId()));
            case "3" -> display(HandlingCode.SUBMIT_FOR_REVIEW, new SubmitForReviewRequest(projectView.projectId()),
                    ReviewSubmissionResultDTO.class, dto -> System.out.println("심사 신청 완료 / approvalId = " + dto.approvalId()));
            case "4" -> display(HandlingCode.FIND_BY_MAKER, new FindByMakerRequest(), FindByMakerResponse.class,
                    projectView::showProjects);
            case "5" -> display(HandlingCode.LIST_REWARDS, new ListRewardsRequest(projectView.projectId()),
                    ListRewardsResponse.class, projectView::showRewards);
            case "6" -> display(HandlingCode.FIND_LATEST_REVIEW, new FindLatestReviewRequest(projectView.projectId()),
                    FindLatestReviewResponse.class, projectView::showReview);
            case "7" -> editProject();
            case "8" -> editReward();
            case "9" -> result(HandlingCode.DELETE_REWARD,
                    new DeleteRewardRequest(projectView.projectId(), projectView.id("리워드 ID")));
            case "10" -> result(HandlingCode.REPLACE_THUMBNAIL, projectView.replaceThumbnail());
            case "11" -> result(HandlingCode.REGISTER_SCHEDULE, projectView.registerSchedule());
            case "12" -> verifyThumbnail();
            case "13" -> projectDetail(in.number("상세보기할 프로젝트 ID (0: 돌아가기): "));
            case "14" -> {
                GetReviewRequest req = reviewView.inputGetReview();
                if (req != null) getReview(req.getProjectId());
            }
            case "15" -> myInfo();
            case "16" -> updateProfile();
            case "0" -> logout();
            default -> System.out.println("번호를 다시 선택해 주세요.");
        }
    }

    private void adminMenu() {
        userView.adminExtraMenu(loginUser);
        switch (projectView.adminMenu()) {
            case "1" -> display(HandlingCode.PENDING_PROJECTS, new PendingProjectsRequest(), PendingProjectsResponse.class,
                    projectView::showPending);
            case "2" -> result(HandlingCode.APPROVE_PROJECT, new ApproveProjectRequest(projectView.id("승인할 프로젝트 ID")));
            case "3" -> result(HandlingCode.REJECT_PROJECT,
                    new RejectProjectRequest(projectView.id("거절할 프로젝트 ID"), projectView.line("거절 사유")));
            case "4" -> projectDetail(in.number("상세보기할 프로젝트 ID (0: 돌아가기): "));
            case "5" -> myInfo();
            case "6" -> updateProfile();
            case "0" -> logout();
            default -> System.out.println("번호를 다시 선택해 주세요.");
        }
    }

    // =====================================================================
    // 내 정보
    // =====================================================================

    private void myInfo() {
        MyInfoResponse me = call(HandlingCode.MY_INFO, new MyInfoRequest(), MyInfoResponse.class);
        if (me != null) userView.printMyInfo(me);
    }

    private void updateProfile() {
        // 현재 값을 먼저 받아서 [ ] 안에 보여 준다
        Response<MyInfoResponse> current = send(HandlingCode.MY_INFO, new MyInfoRequest(), MyInfoResponse.class);
        if (!current.isSuccess()) {
            ResultView.error(current.getErrorCode());
            return;
        }
        UpdateProfileRequest req = userView.inputUpdateProfile(current.getBody());
        if (req == null) {
            System.out.println("변경할 내용이 없어 수정하지 않았습니다.");
            return;
        }
        MyInfoResponse updated = call(HandlingCode.UPDATE_PROFILE, req, MyInfoResponse.class);
        if (updated != null) {
            userView.printMyInfo(updated);
            loginUser.setNickname(updated.getNickname());
            if (req.getNewPassword() != null) {
                System.out.println("비밀번호가 변경되었습니다. 다음 로그인부터 새 비밀번호를 사용하세요.");
            }
        }
    }

    // =====================================================================
    // 프로젝트 상세보기 → 서버가 정해 준 메뉴 (리워드 신청, 좋아요, 리뷰 보기, 사진 보기)
    // =====================================================================

    private void projectDetail(long projectId) {
        if (projectId <= 0) return;
        while (true) {
            ProjectDetailResponse detail = call(HandlingCode.PROJECT_DETAIL,
                    detailView.makeProjectDetail(projectId), ProjectDetailResponse.class);
            if (detail == null) return;
            detailView.printProjectDetail(detail);

            DetailAction action = detailView.selectAction(detail);
            if (action == null) return;
            switch (action) {
                case SUPPORT_REWARD -> doSupportReward(projectId);
                case TOGGLE_LIKE -> toggleLike(projectId);
                case GET_REVIEW -> getReview(projectId);
                case GET_REWARD_IMAGE -> detailView.browseRewardImages(detail,
                        req -> call(HandlingCode.GET_REWARD_IMAGE, req, RewardImageResponse.class));
                case GET_PROJECT_IMAGE -> detailView.showProjectImage(detail,
                        req -> call(HandlingCode.GET_PROJECT_IMAGE, req, ProjectImageResponse.class));
            }
        }
    }

    // =====================================================================
    // 후원 / 리뷰 / 좋아요 (서포터)
    // =====================================================================

    /** 프로젝트를 먼저 확인해서, 신청할 수 없는 프로젝트면 리워드를 입력받지 않는다 */
    private void supportReward() {
        long projectId = in.number("신청할 프로젝트 ID (0: 돌아가기): ");
        if (projectId <= 0) return;

        Response<ProjectDetailResponse> r = send(HandlingCode.PROJECT_DETAIL,
                detailView.makeProjectDetail(projectId), ProjectDetailResponse.class);
        if (!r.isSuccess()) {
            ResultView.error(r.getErrorCode());
            return;
        }
        ProjectDetailResponse detail = r.getBody();
        if (!supportView.checkSupportable(detail)) return;

        System.out.println("\n[" + detail.getProjectId() + "] " + detail.getTitle());
        detailView.printRewards(detail);
        doSupportReward(projectId);
    }

    private void doSupportReward(long projectId) {
        SupportRewardRequest req = supportView.inputSupportReward(projectId);
        if (req == null) return;
        SupportRewardResponse res = call(HandlingCode.SUPPORT_REWARD, req, SupportRewardResponse.class);
        if (res != null) supportView.printSupportReward(res);
    }

    private void cancelSupport() {
        CancelSupportRequest req = supportView.inputCancelSupport();
        if (req == null) return;
        CancelSupportResponse res = call(HandlingCode.CANCEL_SUPPORT, req, CancelSupportResponse.class);
        if (res != null) supportView.printCancelSupport(res);
    }

    private void mySupportList() {
        MySupportListResponse res = call(HandlingCode.MY_SUPPORT_LIST, mySupportView.inputMySupportList(),
                MySupportListResponse.class);
        if (res != null) mySupportView.printMySupportList(res);
    }

    private void writeReview() {
        WriteReviewRequest req = reviewView.inputWriteReview();
        if (req == null) return;
        WriteReviewResponse res = call(HandlingCode.WRITE_REVIEW, req, WriteReviewResponse.class);
        if (res != null) reviewView.printWriteReview(res);
    }

    private void getReview(long projectId) {
        GetReviewResponse res = call(HandlingCode.GET_REVIEW, new GetReviewRequest(projectId), GetReviewResponse.class);
        if (res != null) reviewView.printGetReview(res);
    }

    private void toggleLike(long projectId) {
        ToggleLikeResponse res = call(HandlingCode.TOGGLE_LIKE, likeView.makeToggleLike(projectId), ToggleLikeResponse.class);
        if (res != null) likeView.printToggleLike(res);
    }

    // =====================================================================
    // 프로젝트 관리 (메이커) : 수정 화면은 기존 값을 먼저 받아 채운다
    // =====================================================================

    private void editProject() {
        long projectId = projectView.projectId();
        if (projectId <= 0) {
            ResultView.error(ErrorCode.INVALID_INPUT);
            return;
        }
        display(HandlingCode.FIND_BY_MAKER, new FindByMakerRequest(), FindByMakerResponse.class, list -> {
            var old = list.items().stream().filter(p -> p.projectId() == projectId).findFirst();
            if (old.isEmpty()) {
                ResultView.error(ErrorCode.PROJECT_NOT_FOUND);
                return;
            }
            result(HandlingCode.UPDATE_PROJECT, new UpdateProjectRequest(projectId, projectView.projectForm(old.get())));
        });
    }

    private void editReward() throws IOException {
        long projectId = projectView.projectId();
        long rewardId = projectView.id("리워드 ID");
        Response<ListRewardsResponse> r = send(HandlingCode.LIST_REWARDS, new ListRewardsRequest(projectId),
                ListRewardsResponse.class);
        if (!r.isSuccess()) {
            ResultView.error(r.getErrorCode());
            return;
        }
        var old = r.getBody().items().stream().filter(x -> x.rewardId() == rewardId).findFirst();
        if (old.isEmpty()) {
            ResultView.error(ErrorCode.REWARD_NOT_FOUND);
            return;
        }
        result(HandlingCode.UPDATE_REWARD, new UpdateRewardRequest(projectId, rewardId, projectView.rewardForm(old.get())));
    }

    /** 서버에 저장된 대표 이미지를 받아 다른 폴더에 저장하고, 업로드한 원본과 같은지 확인 */
    private void verifyThumbnail() throws IOException {
        Response<ThumbnailResultDTO> r = send(HandlingCode.GET_THUMBNAIL, new GetThumbnailRequest(projectView.projectId()),
                ThumbnailResultDTO.class);
        if (!r.isSuccess()) {
            ResultView.error(r.getErrorCode());
            return;
        }
        byte[] saved = r.getBody() == null ? null : r.getBody().imgBlob();
        if (saved == null) {
            System.out.println("등록된 대표 이미지가 없습니다.");
            return;
        }
        Path original = Path.of(projectView.line("업로드했던 원본 이미지 경로"));
        Path destination = Path.of(projectView.line("다른 폴더의 저장 경로(파일명 포함)"));
        System.out.println("원본 일치 여부 " + ImageFileService.downloadAndVerify(saved, original, destination));
    }

    // =====================================================================
    // 요청 공통
    // =====================================================================

    /** 요청만 보내고 응답을 그대로 돌려준다 (연결이 끊기면 UncheckedIOException) */
    private <T> Response<T> send(HandlingCode event, Object req, Class<T> responseType) {
        try {
            return conn.request(event, req, responseType);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 요청 → 성공/실패 안내 출력 → 성공이면 응답 본문, 실패면 null */
    private <T> T call(HandlingCode event, Object req, Class<T> responseType) {
        Response<T> r = send(event, req, responseType);
        if (r.isSuccess()) {
            ResultView.success(r.getSuccessCode());
            return r.getBody();
        }
        ResultView.error(r.getErrorCode());
        return null;
    }

    private <T> void display(HandlingCode event, Object req, Class<T> responseType, Consumer<T> showBody) {
        Response<T> r = send(event, req, responseType);
        if (r.isSuccess()) showBody.accept(r.getBody());
        else ResultView.error(r.getErrorCode());
    }

    private void result(HandlingCode event, Object req) {
        call(event, req, ResultDTO.class);
    }
}
