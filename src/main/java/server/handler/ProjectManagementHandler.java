package server.handler;

import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import global.protocol.dto.*;
import global.protocol.dto.item.MakerProjectItem;
import global.protocol.dto.item.MakerRewardItem;
import global.protocol.dto.item.PendingProjectItem;
import global.protocol.dto.item.ProjectApprovalItem;
import server.error.ErrorHandler;
import server.error.FundingException;
import server.exception.BusinessException;
import server.persistence.dao.ProjectApprovalDAO;
import server.persistence.dao.ProjectDAO;
import server.persistence.dao.ProjectImageDAO;
import server.persistence.dao.RewardDAO;
import server.persistence.dto.ProjectApprovalDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.UserDTO;
import server.service.ProjectApprovalService;
import server.service.ProjectManagementService;
import server.service.ProjectRegistrationService;
import server.service.ProjectRules;
import server.service.ProjectService;
import server.service.RewardManagementService;
import server.util.ServerLog;

import javax.sql.DataSource;
import java.util.function.Supplier;

/**
 * 프로젝트 관리 요청의 서버 진입점. 로그인 사용자는 세션에서 가져온다.
 * 통신 DTO와 DB 조회 객체의 변환은 서버에서만 수행한다.
 */
public final class ProjectManagementHandler {
    private final ProjectRegistrationService registration;
    private final ProjectManagementService management;
    private final RewardManagementService rewards;
    private final ProjectApprovalService approval;
    private final ProjectService projectService;

    public ProjectManagementHandler(DataSource source) {
        ProjectDAO projects = new ProjectDAO();
        ProjectImageDAO images = new ProjectImageDAO();
        RewardDAO rewardDAO = new RewardDAO();
        ProjectApprovalDAO approvals = new ProjectApprovalDAO();
        registration = new ProjectRegistrationService(source, projects, images, rewardDAO, approvals);
        management = new ProjectManagementService(source, projects, images, approvals);
        rewards = new RewardManagementService(source, projects, rewardDAO, approvals);
        approval = new ProjectApprovalService(source, projects, images, rewardDAO, approvals);
        projectService = new ProjectService(source, projects);
    }

    public HandlerResult<ProjectRegistrationResultDTO> registerProject(UserDTO loginUser, RegisterProjectRequest req) {
        return handle(HandlingCode.REGISTER_PROJECT, loginUser, req,
                () -> registration.registerProject(loginUser, projectForm(req.form()), req.thumbnail()));
    }

    public HandlerResult<ResultDTO> updateProject(UserDTO loginUser, UpdateProjectRequest req) {
        return handle(HandlingCode.UPDATE_PROJECT, loginUser, req,
                () -> management.updateProject(loginUser, req.projectId(), projectForm(req.form())));
    }

    public HandlerResult<ResultDTO> replaceThumbnail(UserDTO loginUser, ReplaceThumbnailRequest req) {
        return handle(HandlingCode.REPLACE_THUMBNAIL, loginUser, req,
                () -> management.replaceThumbnail(loginUser, req.projectId(), req.bytes()));
    }

    public HandlerResult<ResultDTO> registerSchedule(UserDTO loginUser, RegisterScheduleRequest req) {
        return handle(HandlingCode.REGISTER_SCHEDULE, loginUser, req,
                () -> management.registerSchedule(loginUser, req.projectId(), req.paymentDueAt(), req.deliveryStartAt()));
    }

    public HandlerResult<FindByMakerResponse> findByMaker(UserDTO loginUser, FindByMakerRequest req) {
        return handle(HandlingCode.FIND_BY_MAKER, loginUser, req, () -> {
            // 공용 목록 서비스는 로그인·권한 오류를 IllegalArgumentException으로 전달한다.
            try {
                return new FindByMakerResponse(projectService.findByMaker(loginUser).stream()
                        .map(ProjectManagementHandler::makerProject).toList());
            } catch (IllegalArgumentException e) {
                throw new FundingException(ErrorCode.ONLY_MAKER);
            }
        });
    }

    public HandlerResult<ThumbnailResultDTO> getThumbnail(UserDTO loginUser, GetThumbnailRequest req) {
        return handle(HandlingCode.GET_THUMBNAIL, loginUser, req,
                () -> management.getThumbnail(loginUser, req.projectId()));
    }

    public HandlerResult<RewardRegistrationResultDTO> registerReward(UserDTO loginUser, RegisterRewardRequest req) {
        return handle(HandlingCode.REGISTER_REWARD, loginUser, req,
                () -> rewards.registerReward(loginUser, req.projectId(), rewardForm(req.form())));
    }

    public HandlerResult<ResultDTO> updateReward(UserDTO loginUser, UpdateRewardRequest req) {
        return handle(HandlingCode.UPDATE_REWARD, loginUser, req,
                () -> rewards.updateReward(loginUser, req.projectId(), req.rewardId(), rewardForm(req.form())));
    }

    public HandlerResult<ResultDTO> deleteReward(UserDTO loginUser, DeleteRewardRequest req) {
        return handle(HandlingCode.DELETE_REWARD, loginUser, req,
                () -> rewards.deleteReward(loginUser, req.projectId(), req.rewardId()));
    }

    public HandlerResult<ListRewardsResponse> listRewards(UserDTO loginUser, ListRewardsRequest req) {
        return handle(HandlingCode.LIST_REWARDS, loginUser, req,
                () -> new ListRewardsResponse(rewards.listRewards(loginUser, req.projectId()).stream()
                        .map(r -> new MakerRewardItem(r.getRewardId(), r.getProjectId(), r.getTitle(), r.getContent(),
                                r.getImgBlob(), r.getTotalCount(), r.getPrice(), r.isSoldOutStatus()))
                        .toList()));
    }

    public HandlerResult<ReviewSubmissionResultDTO> submitForReview(UserDTO loginUser, SubmitForReviewRequest req) {
        return handle(HandlingCode.SUBMIT_FOR_REVIEW, loginUser, req,
                () -> registration.submitForReview(loginUser, req.projectId()));
    }

    public HandlerResult<FindLatestReviewResponse> findLatestReview(UserDTO loginUser, FindLatestReviewRequest req) {
        return handle(HandlingCode.FIND_LATEST_REVIEW, loginUser, req, () -> {
            ProjectApprovalDTO a = registration.findLatestReview(loginUser, req.projectId());
            return new FindLatestReviewResponse(a == null ? null : new ProjectApprovalItem(
                    a.getApprovalId(), a.getProjectId(), a.getProjectStatus(), a.getRejectReason(),
                    a.getEvalAt(), a.getSubmissionAt()));
        });
    }

    public HandlerResult<PendingProjectsResponse> pendingProjects(UserDTO loginUser, PendingProjectsRequest req) {
        return handle(HandlingCode.PENDING_PROJECTS, loginUser, req,
                () -> new PendingProjectsResponse(approval.pendingProjects(loginUser).stream()
                        .map(p -> new PendingProjectItem(p.approvalId(), p.projectId(), p.title(),
                                p.makerId(), p.submittedAt()))
                        .toList()));
    }

    public HandlerResult<ResultDTO> approveProject(UserDTO loginUser, ApproveProjectRequest req) {
        return handle(HandlingCode.APPROVE_PROJECT, loginUser, req,
                () -> approval.approveProject(loginUser, req.projectId()));
    }

    public HandlerResult<ResultDTO> rejectProject(UserDTO loginUser, RejectProjectRequest req) {
        return handle(HandlingCode.REJECT_PROJECT, loginUser, req,
                () -> approval.rejectProject(loginUser, req.projectId(), req.reason()));
    }

    private static ProjectDTO projectForm(ProjectForm form) {
        if (form == null) throw new FundingException(ErrorCode.INVALID_INPUT);
        return ProjectDTO.builder()
                .title(form.title()).subtitle(form.subtitle())
                .introduction(form.introduction()).itemInfo(form.itemInfo())
                .category(form.category()).goalAmount(form.goalAmount())
                .fundingStartAt(form.fundingStartAt()).fundingEndAt(form.fundingEndAt())
                .build();
    }

    private static RewardDTO rewardForm(RewardForm form) {
        if (form == null) throw new FundingException(ErrorCode.INVALID_INPUT);
        return RewardDTO.builder()
                .title(form.title()).content(form.content()).imgBlob(form.imgBlob())
                .totalCount(form.totalCount()).price(form.price())
                .build();
    }

    private static MakerProjectItem makerProject(ProjectDTO p) {
        return new MakerProjectItem(p.getProjectId(), p.getUserId(), p.getTitle(), p.getSubtitle(),
                p.getIntroduction(), p.getItemInfo(), p.getGoalAmount(), p.getCategory(),
                p.getApprovalStatus(), p.getProgressStatus(), p.getFundingStartAt(), p.getFundingEndAt(),
                p.getPaymentDueAt(), p.getDeliveryStartAt(), p.getFundedAmount(), p.getLikeCount());
    }

    private static <T> HandlerResult<T> handle(HandlingCode event, UserDTO loginUser,
                                                Object request, Supplier<T> action) {
        ServerLog.request(event, loginUser, "");
        boolean admin = switch (event) {
            case PENDING_PROJECTS, APPROVE_PROJECT, REJECT_PROJECT -> true;
            default -> false;
        };
        try {
            if (loginUser == null || loginUser.getUserId() == null || loginUser.getUserId() <= 0
                    || loginUser.getRole() == null) {
                throw new FundingException(ErrorCode.USER_NOT_FOUND);
            }
            ProjectRules.requireRole(loginUser, admin ? "admin" : "maker");
            if (request == null) throw new FundingException(ErrorCode.INVALID_INPUT);
            T body = action.get();
            ServerLog.success(event, "");
            return HandlerResult.ok(event, body);
        } catch (BusinessException e) {
            // 기존 서비스의 업무 예외를 DB 장애로 분류하지 않도록 통신용 코드로 변환한다.
            ErrorCode code = switch (e.getErrorCode()) {
                case FORBIDDEN -> admin ? ErrorCode.ONLY_ADMIN : ErrorCode.ONLY_MAKER;
                case INVALID_INPUT -> ErrorCode.INVALID_INPUT;
                case PROJECT_NOT_FOUND -> ErrorCode.PROJECT_NOT_FOUND;
                case REWARD_NOT_FOUND -> ErrorCode.REWARD_NOT_FOUND;
                case INVALID_PROJECT_STATE -> ErrorCode.INVALID_PROJECT_STATE;
                case REVIEW_IN_PROGRESS -> ErrorCode.REVIEW_IN_PROGRESS;
                case REWARD_REQUIRED -> ErrorCode.REWARD_REQUIRED;
                case INVALID_IMAGE -> ErrorCode.INVALID_IMAGE;
                case APPROVAL_NOT_FOUND -> ErrorCode.APPROVAL_NOT_FOUND;
            };
            ServerLog.fail(event, code, e.getMessage());
            return HandlerResult.fail(event, code);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }
}
