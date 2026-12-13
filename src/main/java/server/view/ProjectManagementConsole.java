package server.view;

import client.view.ConsoleInput;
import client.view.ProjectManagementClientView;
import client.view.ResultView;
import global.protocol.ErrorCode;
import global.protocol.dto.*;
import server.exception.BusinessException;
import server.handler.HandlerResult;
import server.handler.ProjectManagementHandler;
import server.persistence.PooledDataSource;
import server.persistence.dao.FundingResultDAO;
import server.persistence.dao.UserDAO;
import server.persistence.dto.UserDTO;
import server.service.FundingResultService;
import server.service.ImageFileService;
import server.service.UserService;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Consumer;

/** 통신 연결 전 클라이언트 요청과 서버 핸들러를 같은 프로세스에서 실행하는 시연용 콘솔. */
public class ProjectManagementConsole {
    private final ProjectManagementClientView view = new ProjectManagementClientView(
            new ConsoleInput(new Scanner(System.in)), ImageFileService::readImage);
    private final UserService login;
    private final ProjectManagementHandler handler;
    private UserDTO currentUser;

    public ProjectManagementConsole(DataSource source) {
        login = new UserService(source, new UserDAO());
        handler = new ProjectManagementHandler(source);
    }

    public static void main(String[] args) {
        DataSource source = PooledDataSource.getDataSource();
        ProjectManagementConsole console = new ProjectManagementConsole(source);
        // 팀 서버가 이미 주기 작업을 실행 중이면 옵션 없이 시작한다.
        if (Arrays.asList(args).contains("--schedule")) {
            FundingResultService funding = new FundingResultService(source, new FundingResultDAO());
            try (ScheduledExecutorService scheduler = funding.startAutomaticFinalization(5)) {
                System.out.println("예약 시작과 마감 여부를 5초 간격으로 확인합니다.");
                console.run();
            }
        } else {
            console.run();
        }
    }

    public void run() {
        System.out.println("프로젝트 등록·리워드·심사 기능 검사 (자동 데이터 생성 없음)");
        while (true) {
            try {
                if (currentUser == null) {
                    System.out.println("\n1. 로그인  0. 종료");
                    switch (view.line("선택")) {
                        case "1" -> signIn();
                        case "0" -> { return; }
                        default -> System.out.println("번호를 다시 선택해 주세요.");
                    }
                } else if ("maker".equals(currentUser.getRole())) {
                    makerMenu();
                } else if ("admin".equals(currentUser.getRole())) {
                    adminMenu();
                } else {
                    System.out.println("메이커와 관리자 기능만 검사할 수 있습니다.");
                    currentUser = null;
                }
            } catch (BusinessException e) {
                System.out.println(e.getMessage());
            } catch (NumberFormatException | ArithmeticException e) {
                System.out.println("입력한 정수의 형식과 범위를 확인해 주세요.");
            } catch (DateTimeParseException e) {
                System.out.println("유효한 날짜와 시각을 yyyy-MM-dd HH:mm 형식으로 입력해 주세요.");
            } catch (IOException | InvalidPathException e) {
                System.out.println("이미지 파일과 경로를 확인해 주세요.");
            } catch (NoSuchElementException e) {
                return;
            } catch (RuntimeException e) {
                System.out.println("처리 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.");
            }
        }
    }

    private void signIn() {
        currentUser = login.login(view.line("로그인 ID"), view.line("비밀번호"));
        System.out.println(currentUser == null ? "로그인에 실패했습니다." : "로그인 완료: " + currentUser.getRole());
    }

    private void makerMenu() throws IOException {
        switch (view.makerMenu()) {
            case "1" -> display(handler.registerProject(currentUser, view.registerProject()),
                    dto -> System.out.println("등록 완료 / projectId = " + dto.projectId()));
            case "2" -> display(handler.registerReward(currentUser,
                    new RegisterRewardRequest(view.projectId(), view.rewardForm(null))),
                    dto -> System.out.println("등록 완료 / rewardId = " + dto.rewardId()));
            case "3" -> display(handler.submitForReview(currentUser, new SubmitForReviewRequest(view.projectId())),
                    dto -> System.out.println("심사 신청 완료 / approvalId = " + dto.approvalId()));
            case "4" -> display(handler.findByMaker(currentUser, new FindByMakerRequest()), view::showProjects);
            case "5" -> display(handler.listRewards(currentUser, new ListRewardsRequest(view.projectId())),
                    view::showRewards);
            case "6" -> display(handler.findLatestReview(currentUser, new FindLatestReviewRequest(view.projectId())),
                    view::showReview);
            case "7" -> editProject();
            case "8" -> editReward();
            case "9" -> showResult(handler.deleteReward(currentUser,
                    new DeleteRewardRequest(view.projectId(), view.id("리워드 ID"))));
            case "10" -> showResult(handler.replaceThumbnail(currentUser, view.replaceThumbnail()));
            case "11" -> showResult(handler.registerSchedule(currentUser, view.registerSchedule()));
            case "12" -> verifyThumbnail();
            case "0" -> currentUser = null;
            default -> System.out.println("번호를 다시 선택해 주세요.");
        }
    }

    private void editProject() {
        long projectId = view.projectId();
        if (projectId <= 0) {
            ResultView.error(ErrorCode.INVALID_INPUT);
            return;
        }
        // 4번과 같은 본인 목록으로 수정 화면을 채운다. 저장 시 소유권과 심사 상태를 다시 검사한다.
        display(handler.findByMaker(currentUser, new FindByMakerRequest()), list -> {
            var old = list.items().stream().filter(p -> p.projectId() == projectId).findFirst();
            if (old.isEmpty()) {
                ResultView.error(ErrorCode.PROJECT_NOT_FOUND);
                return;
            }
            showResult(handler.updateProject(currentUser,
                    new UpdateProjectRequest(projectId, view.projectForm(old.get()))));
        });
    }

    private void editReward() throws IOException {
        long projectId = view.projectId();
        long rewardId = view.id("리워드 ID");
        var result = handler.listRewards(currentUser, new ListRewardsRequest(projectId));
        if (!result.isSuccess()) {
            ResultView.error(result.getErrorCode());
            return;
        }
        var old = result.getBody().items().stream().filter(r -> r.rewardId() == rewardId).findFirst();
        if (old.isEmpty()) {
            ResultView.error(ErrorCode.REWARD_NOT_FOUND);
            return;
        }
        showResult(handler.updateReward(currentUser,
                new UpdateRewardRequest(projectId, rewardId, view.rewardForm(old.get()))));
    }

    private void verifyThumbnail() throws IOException {
        var result = handler.getThumbnail(currentUser, new GetThumbnailRequest(view.projectId()));
        if (!result.isSuccess()) {
            ResultView.error(result.getErrorCode());
            return;
        }
        byte[] saved = result.getBody().imgBlob();
        if (saved == null) {
            System.out.println("등록된 대표 이미지가 없습니다.");
            return;
        }
        Path original = Path.of(view.line("업로드했던 원본 이미지 경로"));
        Path destination = Path.of(view.line("다른 폴더의 저장 경로(파일명 포함)"));
        System.out.println("원본 일치 여부 " + ImageFileService.downloadAndVerify(saved, original, destination));
    }

    private void adminMenu() {
        switch (view.adminMenu()) {
            case "1" -> display(handler.pendingProjects(currentUser, new PendingProjectsRequest()), view::showPending);
            case "2" -> showResult(handler.approveProject(currentUser,
                    new ApproveProjectRequest(view.id("승인할 프로젝트 ID"))));
            case "3" -> showResult(handler.rejectProject(currentUser,
                    new RejectProjectRequest(view.id("거절할 프로젝트 ID"), view.line("거절 사유"))));
            case "0" -> currentUser = null;
            default -> System.out.println("번호를 다시 선택해 주세요.");
        }
    }

    private static <T> void display(HandlerResult<T> result, Consumer<T> showBody) {
        if (result.isSuccess()) showBody.accept(result.getBody());
        else ResultView.error(result.getErrorCode());
    }

    private static void showResult(HandlerResult<ResultDTO> result) {
        display(result, body -> ResultView.success(result.getSuccessCode()));
    }
}
