package server.handler;

import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import global.protocol.dto.*;
import global.protocol.dto.item.FundingRewardItem;
import global.protocol.dto.item.FundingSummaryItem;
import global.protocol.dto.item.FundingSupporterItem;
import global.protocol.dto.item.ProjectListItem;
import server.domain.ApprovalStatus;
import server.domain.ProgressStatus;
import server.domain.UserRole;
import server.error.ErrorHandler;
import server.error.FundingException;
import server.persistence.dto.*;
import server.service.AdminFundingStatusService;
import server.service.FundingResultService;
import server.service.ProjectService;
import server.service.RoleGuard;
import server.util.ServerLog;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 프로젝트 기본조회(0x21), 펀딩 현황(0x24) 핸들러
// 조회는 팀원이 만든 ProjectService, AdminFundingStatusService 그대로 쓰고 여기선 권한 확인 + 응답 DTO로 바꾸기만 함
public class ProjectQueryHandler {

    // 배송 상태 계산할 때 쓰는 배송 기간 (Main test01이랑 같은 값)
    private static final Duration DELIVERY_DURATION = Duration.ofSeconds(30);

    private static final Map<String, String> CATEGORY_NAMES = Map.of(
            "tech", "테크·가전", "fashion", "패션·잡화", "beauty", "뷰티", "food", "푸드",
            "living", "홈·리빙", "hobby", "취미·문구", "pet", "반려동물", "culture", "문화·레저");

    private final ProjectService projectService;
    private final AdminFundingStatusService adminFundingStatusService;
    private final FundingResultService fundingResultService;

    public ProjectQueryHandler(ProjectService projectService,
                               AdminFundingStatusService adminFundingStatusService,
                               FundingResultService fundingResultService) {
        this.projectService = projectService;
        this.adminFundingStatusService = adminFundingStatusService;
        this.fundingResultService = fundingResultService;
    }

    // 프로젝트 기본조회 - 승인된 프로젝트 목록 (모든 유형)
    public HandlerResult<ProjectListResponse> projectList(UserDTO loginUser, ProjectListRequest req) {
        HandlingCode event = HandlingCode.PROJECT_LIST;
        ServerLog.request(event, loginUser, req == null ? "" : "category=" + req.category()
                + ", 진행상태=" + req.fundingStatus() + ", 정렬=" + req.sort() + ", 검색어=" + req.keyword());
        try {
            RoleGuard.requireLogin(loginUser);
            if (req == null) throw new FundingException(ErrorCode.INVALID_INPUT, "요청 없음");
            String keyword = req.keyword() == null ? "" : req.keyword().strip();
            if (keyword.length() > 100) throw new FundingException(ErrorCode.INVALID_INPUT, "검색어가 너무 김");

            List<ProjectDTO> projects = projectService.findByFilter(
                    new ProjectListRequestDTO(req.category(), req.fundingStatus(), req.sort(), keyword));
            Set<Long> soldOut = new HashSet<>(projectService.findSoldOutProjectIds());
            ServerLog.step("프로젝트 " + projects.size() + "개 조회, 품절 프로젝트 " + soldOut.size() + "개");

            List<ProjectListItem> items = projects.stream().map(p -> new ProjectListItem(
                    p.getProjectId(), p.getTitle(), p.getSubtitle(),
                    CATEGORY_NAMES.getOrDefault(p.getCategory(), p.getCategory()),
                    nvl(p.getGoalAmount()), nvl(p.getFundedAmount()), nvl(p.getLikeCount()),
                    ProgressStatus.fromDbValue(p.getProgressStatus()).getDisplayName(),
                    soldOut.contains(p.getProjectId()),
                    p.getFundingStartAt(), p.getFundingEndAt())).toList();

            ServerLog.success(event, items.size() + "개");
            return HandlerResult.ok(event, new ProjectListResponse(items));
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, toFundingException(e)));
        }
    }

    // 프로젝트별 펀딩 현황 - 메이커 본인 프로젝트만
    public HandlerResult<FundingStatusResponse> fundingStatus(UserDTO loginUser, FundingStatusRequest req) {
        HandlingCode event = HandlingCode.FUNDING_STATUS;
        ServerLog.request(event, loginUser, req == null ? "" : "projectId=" + req.projectId());
        try {
            RoleGuard.requireMaker(loginUser);
            if (req == null || req.projectId() <= 0) throw new FundingException(ErrorCode.INVALID_INPUT, "프로젝트 번호 오류");

            // 프로젝트, 리워드, 후원자를 같은 시점 기준으로 읽음 (ProjectService 안에서 REPEATABLE READ 트랜잭션)
            ProjectFundingStatusDTO status = projectService.findFundingStatus(loginUser, req.projectId());
            ProjectDTO p = status.getProject();
            ServerLog.step("리워드 " + status.getRewards().size() + "개, 후원 " + status.getSupporters().size() + "건 조회");

            List<FundingRewardItem> rewards = status.getRewards().stream().map(r -> new FundingRewardItem(
                    r.getRewardId(), r.getTitle(), nvl(r.getPrice()), r.getTotalCount(),
                    r.getAppliedQuantity(), r.getRemainingQuantity(), r.getFundedAmount())).toList();
            List<FundingSupporterItem> supporters = status.getSupporters().stream().map(s -> new FundingSupporterItem(
                    s.getSupportId(), nvl(s.getUserId()), s.getSupporterName(), s.getSupporterNickname(),
                    s.getRewardTitle(), s.getRewardCount(), s.getProcessedAt(), s.getRecipientName(),
                    s.getRecipientContact(), s.getDeliveryAddress(), s.getDeliveryDetailAddress())).toList();

            long total = rewards.stream().mapToLong(FundingRewardItem::fundedAmount).sum();
            boolean soldOut = !rewards.isEmpty() && rewards.stream().allMatch(r -> r.remainingQuantity() <= 0);
            String progress = ProgressStatus.fromDbValue(p.getProgressStatus()).getDisplayName();
            if (soldOut && ProgressStatus.ONGOING.getDisplayName().equals(progress)) progress += " (리워드 품절)";
            String delivery = fundingResultService.getDeliveryStatus(p, LocalDateTime.now(), DELIVERY_DURATION).getDisplayName();

            FundingStatusResponse res = new FundingStatusResponse(
                    p.getProjectId(), p.getTitle(), nvl(p.getGoalAmount()), total,
                    ApprovalStatus.fromDbValue(p.getApprovalStatus()).getDisplayName(), progress,
                    p.getFundingStartAt(), p.getFundingEndAt(), delivery, rewards, supporters);
            ServerLog.success(event, "[" + p.getProjectId() + "] 모금 " + total + "원, 배송=" + delivery);
            return HandlerResult.ok(event, res);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, toFundingException(e)));
        }
    }

    // 전체 펀딩 현황 - 관리자만
    public HandlerResult<AllFundingStatusResponse> allFundingStatus(UserDTO loginUser, AllFundingStatusRequest req) {
        HandlingCode event = HandlingCode.ALL_FUNDING_STATUS;
        ServerLog.request(event, loginUser, req == null ? "" : "정렬=" + req.sort());
        try {
            if (RoleGuard.requireLogin(loginUser) != UserRole.ADMIN) {
                throw new FundingException(ErrorCode.ONLY_ADMIN, "현재 유형=" + loginUser.getRole());
            }
            if (req == null || req.sort() < 1 || req.sort() > 7) throw new FundingException(ErrorCode.INVALID_INPUT, "정렬 번호 오류");

            List<FundingSummaryItem> items = adminFundingStatusService.findAll(loginUser, req.sort()).stream()
                    .map(a -> new FundingSummaryItem(a.getProjectId(), a.getTitle(), a.getGoalAmount(),
                            a.getFundedAmount(), a.getAchievementRate(), a.getSupporterCount())).toList();

            ServerLog.success(event, items.size() + "개");
            return HandlerResult.ok(event, new AllFundingStatusResponse(items));
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, toFundingException(e)));
        }
    }

    // ProjectService는 입력/권한 오류를 IllegalArgumentException, SecurityException으로 던짐
    // -> 그냥 넘기면 DB 오류로 처리되니까 여기서 ErrorCode 붙여서 바꿔줌
    private static Exception toFundingException(Exception e) {
        if (e instanceof SecurityException) return new FundingException(ErrorCode.ONLY_ADMIN, e.getMessage());
        if (e instanceof IllegalArgumentException && !(e instanceof NumberFormatException)) {
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.contains("본인의 프로젝트")) return new FundingException(ErrorCode.ONLY_MAKER, msg);
            return new FundingException(ErrorCode.INVALID_INPUT, msg);
        }
        return e;
    }

    private static long nvl(Long v) {
        return v == null ? 0 : v;
    }
}
