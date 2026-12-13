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
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.format.DateTimeParseException;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.function.Consumer;

// 클라이언트 실행하는 곳
// ClientApp [서버IP] [포트] -> 기본 localhost 5000, 다른 컴퓨터에서 접속할 땐 서버 컴퓨터 IP 넣으면 됨
// 로그인 전엔 회원가입/로그인만, 로그인하면 유형(서포터/메이커/관리자)별 메뉴만 보여줌 -> 기능 제한
// 화면은 팀원들 client.view 그대로 쓰고 Handler 직접 부르던 자리만 서버 요청(conn.request)으로 바꿈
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
    private final ProjectListClientView listView = new ProjectListClientView(in);
    private final ProjectManagementClientView projectView =
            new ProjectManagementClientView(in, ImageFileService::readImage);

    // 받은 사진 저장하는 폴더 (클라이언트 실행한 위치 기준)
    private static final Path DOWNLOAD_DIR = Path.of("downloads");

    private LoginResponse loginUser; // 화면 표시용, 진짜 로그인 상태는 서버 세션에 있음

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

    // 메인 루프 -> 로그인 전/후 메뉴 반복, 예외는 여기서 한 번에 안내
    public void run() {
        while (true) {
            try {
                boolean keepGoing = (loginUser == null) ? startMenu() : roleMenu();
                if (!keepGoing) return;
            } catch (UncheckedIOException e) {
                System.out.println("\n서버와의 연결이 끊어졌습니다. (" + e.getCause().getMessage() + ")");
                return;
            } catch (NoSuchElementException e) {
                return;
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

    // 3번까지 시도, 아이디/비번 틀린 거 말고 (중복 로그인, DB 오류 같은) 거절은 바로 멈춤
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

    // 로그인 응답의 유형 보고 메뉴 고름 (서버도 한 번 더 검사함)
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
            case 1 -> browseProjects();
            case 2 -> projectDetail(in.number("상세보기할 프로젝트 ID (0: 돌아가기): "));
            case 3 -> supportReward();
            case 4 -> cancelSupport();
            case 5 -> mySupportList();
            case 6 -> writeReview();
            case 7 -> {
                long projectId = in.number("좋아요할 프로젝트 ID (0: 돌아가기): ");
                if (projectId > 0) toggleLike(projectId);
            }
            case 8 -> myInfo();
            case 9 -> updateProfile();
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
            case "13" -> browseProjects();
            case "14" -> projectDetail(in.number("상세보기할 프로젝트 ID (0: 돌아가기): "));
            case "15" -> fundingStatus();
            case "16" -> {
                GetReviewRequest req = reviewView.inputGetReview();
                if (req != null) getReview(req.getProjectId());
            }
            case "17" -> myInfo();
            case "18" -> updateProfile();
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
            case "4" -> browseProjects();
            case "5" -> projectDetail(in.number("상세보기할 프로젝트 ID (0: 돌아가기): "));
            case "6" -> display(HandlingCode.ALL_FUNDING_STATUS, listView.inputAllFundingSort(),
                    AllFundingStatusResponse.class, listView::printAllFundingStatus);
            case "7" -> myInfo();
            case "8" -> updateProfile();
            case "0" -> logout();
            default -> System.out.println("번호를 다시 선택해 주세요.");
        }
    }

    private void myInfo() {
        MyInfoResponse me = call(HandlingCode.MY_INFO, new MyInfoRequest(), MyInfoResponse.class);
        if (me != null) userView.printMyInfo(me);
    }

    private void updateProfile() {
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

    // 프로젝트 기본조회 -> 목록 보고 번호 고르면 상세보기로 넘어감
    private void browseProjects() {
        ProjectListResponse list = call(HandlingCode.PROJECT_LIST, listView.inputListRequest(), ProjectListResponse.class);
        if (list == null) return;
        listView.printList(list);
        if (list.items().isEmpty()) return;
        projectDetail(in.number("상세보기할 프로젝트 ID (0: 돌아가기): "));
    }

    // 메이커 본인 프로젝트 펀딩 현황 -> 내 프로젝트 목록 먼저 보여주고 번호 받음
    private void fundingStatus() {
        FindByMakerResponse mine = call(HandlingCode.FIND_BY_MAKER, new FindByMakerRequest(), FindByMakerResponse.class);
        if (mine == null) return;
        projectView.showProjects(mine);
        if (mine.items().isEmpty()) return;
        long projectId = in.number("현황을 조회할 프로젝트 ID (0: 돌아가기): ");
        if (projectId <= 0) return;
        FundingStatusResponse res = call(HandlingCode.FUNDING_STATUS, new FundingStatusRequest(projectId), FundingStatusResponse.class);
        if (res != null) listView.printFundingStatus(res);
    }

    // 상세보기 -> 서버가 알려준 메뉴만 보여줌 (리워드 신청, 좋아요, 리뷰, 사진)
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
                // 사진은 받자마자 내 PC에 저장하고 나서 창으로 보여줌
                case GET_REWARD_IMAGE -> detailView.browseRewardImages(detail, req -> {
                    RewardImageResponse res = call(HandlingCode.GET_REWARD_IMAGE, req, RewardImageResponse.class);
                    if (res != null) saveDownload("project" + req.projectId() + "_reward" + req.rewardId(), res.imgBlob());
                    return res;
                });
                case GET_PROJECT_IMAGE -> detailView.showProjectImage(detail, req -> {
                    ProjectImageResponse res = call(HandlingCode.GET_PROJECT_IMAGE, req, ProjectImageResponse.class);
                    if (res != null) {
                        String suffix = req.imageId() == null ? "_main" : "_image" + req.imageId();
                        saveDownload("project" + req.projectId() + suffix, res.imgBlob());
                    }
                    return res;
                });
            }
        }
    }

    // 신청 못 하는 프로젝트면 리워드 입력 받기 전에 막음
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

    // 수정 화면은 기존 값 먼저 받아와서 채워둠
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

    // 서버에 저장된 대표 이미지 받아서 다른 폴더에 저장 -> 원본이랑 같은지 비교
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

    // 받은 사진 downloads 폴더에 저장 (확장자는 파일 앞부분 보고 png/jpg 판단)
    private void saveDownload(String name, byte[] data) {
        if (data == null || data.length == 0) return;
        try {
            Files.createDirectories(DOWNLOAD_DIR);
            Path file = DOWNLOAD_DIR.resolve(name + extension(data));
            Files.write(file, data);
            System.out.println("다운로드 완료 : " + file.toAbsolutePath() + " (" + String.format("%,d", data.length) + " bytes)");
        } catch (IOException e) {
            System.out.println("사진을 내 컴퓨터에 저장하지 못했습니다: " + e.getMessage());
        }
    }

    private static String extension(byte[] d) {
        if (d.length > 3 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return ".png";
        if (d.length > 2 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8) return ".jpg";
        return ".bin";
    }

    // 요청 보내고 응답 그대로 받기 (연결 끊기면 UncheckedIOException -> run()에서 한 번에 처리)
    private <T> Response<T> send(HandlingCode event, Object req, Class<T> responseType) {
        try {
            return conn.request(event, req, responseType);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // 요청 -> 성공/실패 안내 출력 -> 성공이면 body, 실패면 null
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
