package server.service;

import global.protocol.ErrorCode;
import global.protocol.dto.ToggleLikeRequest;
import global.protocol.dto.ToggleLikeResponse;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import server.error.FundingException;
import server.persistence.dao.FundingSupportDAO;
import server.persistence.dao.LikeDAO;
import server.persistence.dto.InterestDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.UserDTO;
import server.util.ServerLog;

import java.time.LocalDateTime;

/**
 * 좋아요 서비스 - 좋아요 / 좋아요 취소 (토글, 서포터 전용)
 */
public class LikeService {

    private final SqlSessionFactory sqlSessionFactory;
    private final LikeDAO likeDAO;
    private final FundingSupportDAO supportDAO;   // 프로젝트 상태 조회(findProjectStatus) 재사용

    public LikeService(SqlSessionFactory sqlSessionFactory, LikeDAO likeDAO, FundingSupportDAO supportDAO) {
        this.sqlSessionFactory = sqlSessionFactory;
        this.likeDAO = likeDAO;
        this.supportDAO = supportDAO;
    }

    //좋아요 토글. 현재 좋아요가 없으면 등록하고, 있으면 취소한다.
    public ToggleLikeResponse toggle(UserDTO loginUser, ToggleLikeRequest req) {
        // 1) 권한
        RoleGuard.requireSupporter(loginUser);

        // 2) 입력값
        if (req == null || req.getProjectId() <= 0) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "프로젝트 ID 누락");
        }
        Long userId = loginUser.getUserId();
        Long projectId = req.getProjectId();

        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            try {
                ServerLog.step("트랜잭션 시작 (autoCommit=false)");

                // 3) 서포터 행 잠금 - 가장 먼저 잠가서 이후 조회가 최신 값을 보도록 한다
                if (!likeDAO.lockUser(session, userId)) {
                    throw new FundingException(ErrorCode.USER_NOT_FOUND, "userId=" + userId);
                }
                ServerLog.step("서포터 행 잠금 획득: SELECT ... FOR UPDATE (userId=" + userId + ")");

                // 4) 프로젝트
                ProjectDTO project = supportDAO.findProjectStatus(session, projectId);
                if (project == null) {
                    throw new FundingException(ErrorCode.PROJECT_NOT_FOUND, "projectId=" + projectId);
                }
                if (!"approved".equals(project.getApprovalStatus())) {
                    throw new FundingException(ErrorCode.PROJECT_NOT_APPROVED, "심사 상태=" + project.getApprovalStatus());
                }
                ServerLog.step("프로젝트 확인: [" + projectId + "] " + project.getTitle() + " (approved)");

                // 5) 현재 상태
                InterestDTO current = likeDAO.findLikeForUpdate(session, userId, projectId);
                ServerLog.step("현재 상태: " + (current == null ? "좋아요 안 함 → 등록" : "좋아요 중(likeId=" + current.getLikeId() + ") → 취소"));

                // 6) 토글
                LocalDateTime now = LocalDateTime.now().withNano(0);
                InterestDTO like = InterestDTO.builder()
                        .userId(userId)
                        .projectId(projectId)
                        .createdAt(now)
                        .build();
                boolean liked;
                Long likeId;
                if (current == null) {
                    likeId = likeDAO.insertLike(session, like);
                    liked = true;
                    ServerLog.step("좋아요 INSERT 완료: @SelectKey likeId=" + likeId);
                } else {
                    likeId = likeDAO.deleteLike(session, current.getLikeId(), userId);
                    liked = false;
                    ServerLog.step("좋아요 DELETE 완료: likeId=" + likeId);
                }
                if (likeId == null) {
                    throw new IllegalStateException("좋아요 " + (liked ? "INSERT" : "DELETE") + " 실패");
                }

                // 7) 좋아요 수
                int likeCount = likeDAO.countByProject(session, projectId);
                ServerLog.step("프로젝트 좋아요 수: " + likeCount);

                // 8) commit
                session.commit();
                ServerLog.step("commit → 잠금 해제");

                return ToggleLikeResponse.builder()
                        .projectId(projectId)
                        .projectName(project.getTitle())
                        .liked(liked)
                        .likeCount(likeCount)
                        .likeId(likeId)
                        .processedAt(now.format(SupportService.DATE_TIME))
                        .build();

            } catch (RuntimeException e) {
                session.rollback(true);
                ServerLog.step("rollback → 잠금 해제");
                throw e;
            }
        }
    }


    // 프로젝트 상세보기에서 사용

    // 내가 이 프로젝트에 좋아요를 눌렀는지
    public boolean isLiked(SqlSession session, Long userId, Long projectId) {
        return likeDAO.findLike(session, userId, projectId) != null;
    }

    // 프로젝트의 전체 좋아요 수
    public int countLikes(SqlSession session, Long projectId) {
        return likeDAO.countByProject(session, projectId);
    }
}
