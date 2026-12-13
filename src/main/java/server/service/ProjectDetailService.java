package server.service;

import global.protocol.ErrorCode;
import global.protocol.type.DetailAction;
import global.protocol.dto.GetProjectImageRequest;
import global.protocol.dto.GetRewardImageRequest;
import global.protocol.dto.ProjectImageResponse;
import global.protocol.dto.RewardImageResponse;
import global.protocol.dto.ProjectDetailRequest;
import global.protocol.dto.ProjectDetailResponse;
import global.protocol.dto.item.RewardItem;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import server.domain.UserRole;
import server.error.FundingException;
import server.exception.BusinessException;
import server.persistence.dao.LikeDAO;
import server.persistence.dao.ProjectDetailDAO;
import server.persistence.dto.ProjectDetailDTO;
import server.persistence.dto.ProjectImageDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.RewardStockDTO;
import server.persistence.dto.UserDTO;
import server.util.ServerLog;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import server.persistence.mapper.ProjectDetailMapper;
import global.protocol.dto.ProjectDetailResponse.ProjectImageItem;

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
            List<ProjectImageItem> projectImages = session.getMapper(ProjectDetailMapper.class)
                    .findProjectImages(p.getProjectId());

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
            if (!rewards.isEmpty()) {
                actions.add(DetailAction.GET_REWARD_IMAGE);
            }
            if (!projectImages.isEmpty()) {
                actions.add(DetailAction.GET_PROJECT_IMAGE);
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
                    .projectImages(projectImages)
                    .availableActions(actions)
                    .build();
        }
    }

    public RewardImageResponse getRewardImage(UserDTO loginUser, GetRewardImageRequest req) {
        UserRole role = requireViewer(loginUser);
        if (req == null || req.projectId() <= 0 || req.rewardId() <= 0) {
            throw new FundingException(ErrorCode.INVALID_INPUT);
        }
        try (SqlSession session = sqlSessionFactory.openSession()) {
            requireVisibleProject(detailDAO.findImageAccess(session, req.projectId()), role, loginUser);
            RewardDTO reward = detailDAO.findRewardImage(session, req.projectId(), req.rewardId());
            if (reward == null) {
                // 타 프로젝트 소속인지 여부는 공개하지 않는다.
                throw new FundingException(ErrorCode.REWARD_NOT_FOUND);
            }
            return new RewardImageResponse(requireImage(reward.getImgBlob()));
        }
    }

    public ProjectImageResponse getProjectImage(UserDTO loginUser, GetProjectImageRequest req) {
        return getProjectImage(loginUser, req == null ? 0L : req.projectId(),
                req == null ? null : req.imageId());
    }

    public ProjectImageResponse getProjectImage(UserDTO loginUser, long projectId, Long imageId) {
        UserRole role = requireViewer(loginUser);
        if (projectId <= 0 || (imageId != null && imageId <= 0)) {
            throw new FundingException(ErrorCode.INVALID_INPUT);
        }

        try (SqlSession session = sqlSessionFactory.openSession()) {
            requireVisibleProject(detailDAO.findImageAccess(session, projectId), role, loginUser);

            ProjectImageDTO image;
            if (imageId == null) {
                image = detailDAO.findProjectImage(session, projectId);
            } else {
                image = session.getMapper(ProjectDetailMapper.class)
                        .findProjectImageById(projectId, imageId);
            }

            return new ProjectImageResponse(requireImage(image == null ? null : image.getImgBlob()));
        }
    }

    private static UserRole requireViewer(UserDTO user) {
        UserRole role = RoleGuard.requireLogin(user);
        if (user.getUserId() <= 0) throw new FundingException(ErrorCode.USER_NOT_FOUND);
        return role;
    }

    /** 조회할 수 없으면 예외를 던지고, 가능하면 본인 프로젝트 여부를 반환한다. */
    private static boolean requireVisibleProject(ProjectDetailDTO p, UserRole role, UserDTO user) {
        if (p == null) {
            throw new FundingException(ErrorCode.PROJECT_NOT_FOUND);
        }
        boolean owner = role == UserRole.MAKER && user.getUserId().equals(p.getMakerId());
        if (!"approved".equals(p.getApprovalStatus()) && !owner && role != UserRole.ADMIN) {
            throw new FundingException(ErrorCode.PROJECT_NOT_APPROVED);
        }
        return owner;
    }

    private static byte[] requireImage(byte[] data) {
        if (data == null || data.length == 0) {
            throw new FundingException(ErrorCode.IMAGE_NOT_FOUND);
        }
        try {
            ProjectRules.validateImage(data);
        } catch (BusinessException e) {
            throw new FundingException(ErrorCode.INVALID_IMAGE);
        }
        return data;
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
