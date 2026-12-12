package server.service;

import global.protocol.ErrorCode;
import global.protocol.type.DetailAction;
import global.protocol.dto.ProjectDetailRequest;
import global.protocol.dto.ProjectDetailResponse;
import global.protocol.dto.item.RewardItem;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import server.domain.UserRole;
import server.error.FundingException;
import server.persistence.dao.LikeDAO;
import server.persistence.dao.ProjectDetailDAO;
import server.persistence.dto.ProjectDetailDTO;
import server.persistence.dto.RewardStockDTO;
import server.persistence.dto.UserDTO;
import server.util.ServerLog;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

//프로젝트 상세보기 서비스 - 로그인 유저 유형에 따라 볼 수 있는 프로젝트, 보여 주는 항목, 다음 메뉴가 달라진다.
public class ProjectDetailService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final SqlSessionFactory sqlSessionFactory;
    private final ProjectDetailDAO detailDAO;
    private final LikeDAO likeDAO;

    public ProjectDetailService(SqlSessionFactory sqlSessionFactory, ProjectDetailDAO detailDAO, LikeDAO likeDAO) {
        this.sqlSessionFactory = sqlSessionFactory;
        this.detailDAO = detailDAO;
        this.likeDAO = likeDAO;
    }

    // 프로젝트 상세보기
    public ProjectDetailResponse findDetail(UserDTO loginUser, ProjectDetailRequest req) {
        // 1) 로그인
        UserRole role = RoleGuard.requireLogin(loginUser);
        if (req == null || req.getProjectId() <= 0) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "프로젝트 ID 누락");
        }

        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 2) 프로젝트
            ProjectDetailDTO p = detailDAO.findProjectDetail(session, req.getProjectId());
            if (p == null) {
                throw new FundingException(ErrorCode.PROJECT_NOT_FOUND, "projectId=" + req.getProjectId());
            }
            boolean owner = role == UserRole.MAKER && p.getMakerId().equals(loginUser.getUserId());
            ServerLog.step("프로젝트 조회: [" + p.getProjectId() + "] " + p.getTitle()
                    + " (심사=" + p.getApprovalStatus() + ", 진행=" + p.getProgressStatus()
                    + ", 보는 사람=" + role.name() + (owner ? ", 본인 프로젝트" : "") + ")");

            // 3) 볼 수 있는지
            boolean approved = "approved".equals(p.getApprovalStatus());
            if (!approved && !owner && role != UserRole.ADMIN) {
                throw new FundingException(ErrorCode.PROJECT_NOT_APPROVED, "심사 상태=" + p.getApprovalStatus());
            }

            // 4) 리워드
            List<RewardItem> rewards = detailDAO.findRewardsWithStock(session, p.getProjectId()).stream()
                    .map(ProjectDetailService::toRewardItem)
                    .collect(Collectors.toList());
            ServerLog.step("리워드 조회: " + rewards.size() + "개");

            // 5) 유형별 항목
            boolean showLike = role == UserRole.SUPPORTER;
            boolean liked = showLike && likeDAO.findLike(session, loginUser.getUserId(), p.getProjectId()) != null;
            boolean showApproval = owner && "ready".equals(p.getProgressStatus());
            ServerLog.step("표시 항목: 좋아요 상태=" + (showLike ? (liked ? "누름" : "안 누름") : "숨김")
                    + ", 심사 상태=" + (showApproval ? p.getApprovalStatus() : "숨김"));

            // 6) 다음 메뉴
            List<DetailAction> actions = new ArrayList<>();
            if (role == UserRole.SUPPORTER) {
                if ("ongoing".equals(p.getProgressStatus())) {
                    actions.add(DetailAction.SUPPORT_REWARD);
                }
                actions.add(DetailAction.TOGGLE_LIKE);
            }
            if (owner && ("success".equals(p.getProgressStatus()) || "fail".equals(p.getProgressStatus()))) {
                actions.add(DetailAction.GET_REVIEW);
            }
            ServerLog.step("다음 메뉴: " + actions);

            long goal = nz(p.getGoalAmount());
            long current = nz(p.getCurrentAmount());
            return ProjectDetailResponse.builder()
                    .projectId(p.getProjectId())
                    .title(str(p.getTitle()))
                    .subtitle(str(p.getSubtitle()))
                    .makerId(p.getMakerId())
                    .makerNickname(str(p.getMakerNickname()))
                    .category(str(p.getCategory()))
                    .introduction(str(p.getIntroduction()))
                    .itemInfo(str(p.getItemInfo()))
                    .goalAmount(goal)
                    .currentAmount(current)
                    .achievementRate(goal > 0 ? (int) (current * 100 / goal) : 0)
                    .supporterCount(p.getSupporterCount() == null ? 0 : p.getSupporterCount())
                    .likeCount(p.getLikeCount() == null ? 0 : p.getLikeCount())
                    .fundingStartAt(date(p.getFundingStartAt()))
                    .fundingEndAt(date(p.getFundingEndAt()))
                    .paymentDueAt(date(p.getPaymentDueAt()))
                    .deliveryStartAt(date(p.getDeliveryStartAt()))
                    .progressStatus(str(p.getProgressStatus()))
                    .showApprovalStatus(showApproval)
                    .approvalStatus(showApproval ? str(p.getApprovalStatus()) : "")
                    .showLike(showLike)
                    .liked(liked)
                    .rewards(rewards)
                    .availableActions(actions)
                    .build();
        }
    }

    private static RewardItem toRewardItem(RewardStockDTO r) {
        int total = r.getTotalCount() == null ? 0 : r.getTotalCount();
        int applied = r.getAppliedCount() == null ? 0 : r.getAppliedCount();
        return RewardItem.builder()
                .rewardId(r.getRewardId())
                .rewardName(str(r.getTitle()))
                .content(str(r.getContent()))
                .price(nz(r.getPrice()))
                .appliedCount(applied)
                .totalCount(total)
                .remainCount(Math.max(0, total - applied))
                .soldOut(Boolean.TRUE.equals(r.getSoldOutStatus()))
                .build();
    }

    private static String date(LocalDateTime t) {
        return t == null ? "" : t.format(DATE);
    }

    private static String str(String s) {
        return s == null ? "" : s;
    }

    private static long nz(Long v) {
        return v == null ? 0L : v;
    }
}
