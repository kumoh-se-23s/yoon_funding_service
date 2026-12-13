package server;

import global.network.Protocol;
import global.protocol.HandlingCode;
import global.protocol.dto.*;
import org.apache.ibatis.session.SqlSessionFactory;
import server.handler.*;
import server.network.FundingServer;
import server.network.RequestDispatcher;
import server.persistence.MyBatisConnectionFactory;
import server.persistence.PooledDataSource;
import server.persistence.dao.*;
import server.service.*;
import server.util.ServerLog;

import javax.sql.DataSource;
import java.io.IOException;
import java.util.Arrays;

/**
 * 크라우드펀딩 서버 실행 (TCP).
 *
 * 실행 :  ServerApp [포트]            기본 포트 5000
 *         ServerApp 5000 --no-schedule  펀딩 시작/마감 자동 처리(5초 주기)를 끄고 실행
 *
 * 요청 종류(HandlingCode)마다 담당 팀원의 핸들러를 등록한다.
 * 새 기능을 통신에 붙이려면 ① global.network.MessageCode 에 Group/Code 추가 ② 아래에 register 한 줄 추가.
 */
public class ServerApp {

    public static void main(String[] args) throws IOException {
        int port = Protocol.DEFAULT_PORT;
        for (String arg : args) {
            if (arg.matches("\\d+")) port = Integer.parseInt(arg);
        }

        DataSource dataSource = PooledDataSource.getDataSource();
        RequestDispatcher dispatcher = createDispatcher(dataSource);

        // 펀딩 시작일/마감일 자동 처리 (ready → ongoing, 마감 → success/fail)
        if (!Arrays.asList(args).contains("--no-schedule")) {
            new FundingResultService(dataSource, new FundingResultDAO()).startAutomaticFinalization(5);
            ServerLog.network("펀딩 시작/마감 자동 처리 시작 (5초 주기)");
        }

        new FundingServer(port, dispatcher).start();
    }

    /** 요청 종류 → 핸들러 연결표 */
    public static RequestDispatcher createDispatcher(DataSource dataSource) {
        SqlSessionFactory sqlSessionFactory = MyBatisConnectionFactory.getSqlSessionFactory();
        FundingSupportDAO supportDAO = new FundingSupportDAO();
        LikeDAO likeDAO = new LikeDAO();

        UserHandler user = new UserHandler(new UserService(dataSource, new UserDAO()));
        SupportHandler support = new SupportHandler(new SupportService(sqlSessionFactory, supportDAO));
        ReviewHandler review = new ReviewHandler(new ReviewService(sqlSessionFactory, new ReviewDAO(), supportDAO));
        LikeHandler like = new LikeHandler(new LikeService(sqlSessionFactory, likeDAO, supportDAO));
        ProjectDetailHandler detail = new ProjectDetailHandler(
                new ProjectDetailService(sqlSessionFactory, new ProjectDetailDAO(), likeDAO));
        ProjectManagementHandler project = new ProjectManagementHandler(dataSource);

        RequestDispatcher d = new RequestDispatcher();

        // ---------------- 회원 (로그인 없이 가능 : 회원가입, 로그인) ----------------
        d.register(HandlingCode.SIGN_UP, SignUpRequest.class, false, user::signUp);
        d.register(HandlingCode.LOGIN, LoginRequest.class, false, user::login);
        d.register(HandlingCode.LOGOUT, LogoutRequest.class, true, user::logout);
        d.register(HandlingCode.MY_INFO, MyInfoRequest.class, true, user::myInfo);
        d.register(HandlingCode.UPDATE_PROFILE, UpdateProfileRequest.class, true, user::updateProfile);

        // ---------------- 이하 로그인 필요 : 유형(서포터/메이커/관리자) 검사는 각 서비스가 한다 ----------------
        // 후원
        d.register(HandlingCode.SUPPORT_REWARD, SupportRewardRequest.class, true,
                (s, r) -> support.supportReward(s.getLoginUser(), r));
        d.register(HandlingCode.CANCEL_SUPPORT, CancelSupportRequest.class, true,
                (s, r) -> support.cancelSupport(s.getLoginUser(), r));
        d.register(HandlingCode.MY_SUPPORT_LIST, MySupportListRequest.class, true,
                (s, r) -> support.mySupportList(s.getLoginUser(), r));
        // 리뷰
        d.register(HandlingCode.WRITE_REVIEW, WriteReviewRequest.class, true,
                (s, r) -> review.writeReview(s.getLoginUser(), r));
        d.register(HandlingCode.GET_REVIEW, GetReviewRequest.class, true,
                (s, r) -> review.getReview(s.getLoginUser(), r));
        // 좋아요
        d.register(HandlingCode.TOGGLE_LIKE, ToggleLikeRequest.class, true,
                (s, r) -> like.toggleLike(s.getLoginUser(), r));
        // 프로젝트 상세보기 / 사진
        d.register(HandlingCode.PROJECT_DETAIL, ProjectDetailRequest.class, true,
                (s, r) -> detail.projectDetail(s.getLoginUser(), r));
        d.register(HandlingCode.GET_REWARD_IMAGE, GetRewardImageRequest.class, true,
                (s, r) -> detail.getRewardImage(s.getLoginUser(), r));
        d.register(HandlingCode.GET_PROJECT_IMAGE, GetProjectImageRequest.class, true,
                (s, r) -> detail.getProjectImage(s.getLoginUser(), r));
        // 프로젝트 등록·수정 / 리워드 관리 / 심사 (메이커, 관리자)
        d.register(HandlingCode.REGISTER_PROJECT, RegisterProjectRequest.class, true,
                (s, r) -> project.registerProject(s.getLoginUser(), r));
        d.register(HandlingCode.UPDATE_PROJECT, UpdateProjectRequest.class, true,
                (s, r) -> project.updateProject(s.getLoginUser(), r));
        d.register(HandlingCode.REPLACE_THUMBNAIL, ReplaceThumbnailRequest.class, true,
                (s, r) -> project.replaceThumbnail(s.getLoginUser(), r));
        d.register(HandlingCode.REGISTER_SCHEDULE, RegisterScheduleRequest.class, true,
                (s, r) -> project.registerSchedule(s.getLoginUser(), r));
        d.register(HandlingCode.FIND_BY_MAKER, FindByMakerRequest.class, true,
                (s, r) -> project.findByMaker(s.getLoginUser(), r));
        d.register(HandlingCode.GET_THUMBNAIL, GetThumbnailRequest.class, true,
                (s, r) -> project.getThumbnail(s.getLoginUser(), r));
        d.register(HandlingCode.REGISTER_REWARD, RegisterRewardRequest.class, true,
                (s, r) -> project.registerReward(s.getLoginUser(), r));
        d.register(HandlingCode.UPDATE_REWARD, UpdateRewardRequest.class, true,
                (s, r) -> project.updateReward(s.getLoginUser(), r));
        d.register(HandlingCode.DELETE_REWARD, DeleteRewardRequest.class, true,
                (s, r) -> project.deleteReward(s.getLoginUser(), r));
        d.register(HandlingCode.LIST_REWARDS, ListRewardsRequest.class, true,
                (s, r) -> project.listRewards(s.getLoginUser(), r));
        d.register(HandlingCode.SUBMIT_FOR_REVIEW, SubmitForReviewRequest.class, true,
                (s, r) -> project.submitForReview(s.getLoginUser(), r));
        d.register(HandlingCode.FIND_LATEST_REVIEW, FindLatestReviewRequest.class, true,
                (s, r) -> project.findLatestReview(s.getLoginUser(), r));
        d.register(HandlingCode.PENDING_PROJECTS, PendingProjectsRequest.class, true,
                (s, r) -> project.pendingProjects(s.getLoginUser(), r));
        d.register(HandlingCode.APPROVE_PROJECT, ApproveProjectRequest.class, true,
                (s, r) -> project.approveProject(s.getLoginUser(), r));
        d.register(HandlingCode.REJECT_PROJECT, RejectProjectRequest.class, true,
                (s, r) -> project.rejectProject(s.getLoginUser(), r));

        return d;
    }
}
