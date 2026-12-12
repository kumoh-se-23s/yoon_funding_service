package server.service;

import global.protocol.ErrorCode;
import global.protocol.dto.GetReviewRequest;
import global.protocol.dto.GetReviewResponse;
import global.protocol.dto.item.ReviewItem;
import global.protocol.dto.WriteReviewRequest;
import global.protocol.dto.WriteReviewResponse;
import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import server.error.FundingException;
import server.persistence.dao.FundingSupportDAO;
import server.persistence.dao.ReviewDAO;
import server.persistence.dto.MySupportDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.ProjectReviewDTO;
import server.persistence.dto.ReviewDTO;
import server.persistence.dto.UserDTO;
import server.util.ServerLog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;


public class ReviewService {

    // 리뷰 내용 최대 길이 (화면 표시와 DB 부담을 고려한 제한)
    private static final int MAX_CONTENT_LENGTH = 1000;

    private final SqlSessionFactory sqlSessionFactory;
    private final ReviewDAO reviewDAO;
    private final FundingSupportDAO supportDAO;

    public ReviewService(SqlSessionFactory sqlSessionFactory, ReviewDAO reviewDAO, FundingSupportDAO supportDAO) {
        this.sqlSessionFactory = sqlSessionFactory;
        this.reviewDAO = reviewDAO;
        this.supportDAO = supportDAO;
    }

    // 리뷰/별점 등록


    public WriteReviewResponse write(UserDTO loginUser, WriteReviewRequest req) {
        // 1) 권한
        RoleGuard.requireSupporter(loginUser);

        // 2) 입력값
        if (req == null || req.getSupportId() <= 0) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "후원 ID 누락");
        }
        String content = req.getContent() == null ? "" : req.getContent().trim();
        if (content.isEmpty()) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "리뷰 내용이 없음");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "리뷰 내용 " + content.length() + "자 (최대 " + MAX_CONTENT_LENGTH + "자)");
        }
        if (req.getRating() < 1 || req.getRating() > 5) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "별점이 없음/범위 밖: " + req.getRating() + " (1~5)");
        }

        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            try {
                ServerLog.step("트랜잭션 시작 (autoCommit=false)");

                // 3) 후원 행 잠금 (가장 먼저 잠가서, 이후 조회가 최신 값을 보도록 한다)
                if (supportDAO.lockSupport(session, req.getSupportId()) == null) {
                    throw new FundingException(ErrorCode.SUPPORT_NOT_FOUND, "supportId=" + req.getSupportId() + " 없음");
                }
                ServerLog.step("후원 행 잠금 획득: SELECT ... FOR UPDATE (supportId=" + req.getSupportId() + ")");

                // 4) 후원 확인
                MySupportDTO support = supportDAO.findMySupportById(session, req.getSupportId());
                if (!support.getUserId().equals(loginUser.getUserId())) {
                    throw new FundingException(ErrorCode.SUPPORT_NOT_FOUND, "supportId=" + req.getSupportId() + " 본인 후원 아님");
                }
                if (support.isCancelStatus()) {
                    throw new FundingException(ErrorCode.SUPPORT_NOT_FOUND, "supportId=" + req.getSupportId() + " 취소된 후원");
                }
                ServerLog.step("후원 확인: [" + support.getProjectId() + "] " + support.getProjectTitle()
                        + " / " + support.getRewardTitle() + " (" + support.getProgressStatus() + ")");

                // 5) 펀딩 성공한 프로젝트만
                if (!"success".equals(support.getProgressStatus())) {
                    throw new FundingException(ErrorCode.PROJECT_NOT_SUCCESS, "진행 상태=" + support.getProgressStatus());
                }

                // 6) 중복
                if (reviewDAO.existsBySupportId(session, req.getSupportId())) {
                    throw new FundingException(ErrorCode.ALREADY_REVIEWED, "supportId=" + req.getSupportId());
                }

                // 7) INSERT
                ReviewDTO review = ReviewDTO.builder()
                        .supportId(req.getSupportId())
                        .content(content)
                        .score(BigDecimal.valueOf(req.getRating()).setScale(1, RoundingMode.UNNECESSARY))
                        .createdAt(LocalDateTime.now().withNano(0))
                        .build();
                Long reviewId = reviewDAO.insertReview(session, review);
                if (reviewId == null) {
                    throw new IllegalStateException("리뷰 INSERT 실패");
                }
                ServerLog.step("리뷰 INSERT 완료: @SelectKey reviewId=" + reviewId + ", 별점=" + req.getRating());

                // 8) commit
                session.commit();
                ServerLog.step("commit → 잠금 해제");

                return WriteReviewResponse.builder()
                        .reviewId(reviewId)
                        .supportId(support.getSupportId())
                        .projectId(support.getProjectId())
                        .projectName(support.getProjectTitle())
                        .rewardName(support.getRewardTitle())
                        .rating(req.getRating())
                        .content(content)
                        .createdAt(review.getCreatedAt().format(SupportService.DATE_TIME))
                        .build();

            } catch (RuntimeException e) {
                session.rollback(true);
                ServerLog.step("rollback → 잠금 해제");
                throw e;
            }
        }
    }

    // 리뷰 조회 (메이커)

    public GetReviewResponse findProjectReviews(UserDTO loginUser, GetReviewRequest req) {
        // 1) 권한
        RoleGuard.requireMaker(loginUser);
        if (req == null || req.getProjectId() <= 0) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "프로젝트 ID 누락");
        }

        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 2) 프로젝트
            ProjectDTO project = supportDAO.findProjectStatus(session, req.getProjectId());
            if (project == null) {
                throw new FundingException(ErrorCode.PROJECT_NOT_FOUND, "projectId=" + req.getProjectId());
            }
            if (!project.getUserId().equals(loginUser.getUserId())) {
                throw new FundingException(ErrorCode.ONLY_MAKER,
                        "projectId=" + req.getProjectId() + " 의 메이커=" + project.getUserId() + ", 요청자=" + loginUser.getUserId());
            }
            String progress = project.getProgressStatus();
            if (!"success".equals(progress) && !"fail".equals(progress)) {
                throw new FundingException(ErrorCode.PROJECT_NOT_CLOSED, "진행 상태=" + progress);
            }
            ServerLog.step("프로젝트 확인: [" + project.getProjectId() + "] " + project.getTitle() + " (" + progress + ", 본인 프로젝트)");

            // 3) 리뷰 목록
            List<ProjectReviewDTO> rows = reviewDAO.findReviewsByProject(session, req.getProjectId());
            ServerLog.step("리뷰 조회: " + rows.size() + "건 (최신순)");

            // 4) 평균 별점
            double average = rows.stream()
                    .map(ProjectReviewDTO::getScore)
                    .filter(Objects::nonNull)
                    .mapToDouble(BigDecimal::doubleValue)
                    .average().orElse(0.0);
            average = BigDecimal.valueOf(average).setScale(1, RoundingMode.HALF_UP).doubleValue();
            ServerLog.step("평균 별점 계산: " + average);

            List<ReviewItem> items = rows.stream().map(ReviewService::toReviewItem).collect(Collectors.toList());
            return GetReviewResponse.builder()
                    .projectId(project.getProjectId())
                    .projectName(project.getTitle())
                    .averageRating(average)
                    .totalCount(items.size())
                    .reviews(items)
                    .build();
        }
    }

    private static ReviewItem toReviewItem(ProjectReviewDTO r) {
        return ReviewItem.builder()
                .reviewId(r.getReviewId())
                .supporterId(r.getSupporterId())
                .supporterNickname(r.getSupporterNickname() == null ? "" : r.getSupporterNickname())
                .rewardName(r.getRewardTitle() == null ? "" : r.getRewardTitle())
                .rating(r.getScore() == null ? 0.0 : r.getScore().doubleValue())
                .content(r.getContent() == null ? "" : r.getContent())
                .createdAt(r.getCreatedAt() == null ? "" : r.getCreatedAt().format(SupportService.DATE_TIME))
                .build();
    }

    private static boolean hasCause(Throwable t, Class<? extends Throwable> type) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (type.isInstance(c)) return true;
        }
        return false;
    }
}
