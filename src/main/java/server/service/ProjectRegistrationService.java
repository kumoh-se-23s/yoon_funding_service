package server.service;

import server.exception.BusinessException;
import server.exception.ErrorCode;
import server.persistence.dao.ProjectApprovalDAO;
import server.persistence.dao.ProjectDAO;
import server.persistence.dao.ProjectImageDAO;
import server.persistence.dao.RewardDAO;
import server.persistence.dto.ProjectApprovalDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.ProjectImageDTO;
import global.protocol.dto.ProjectRegistrationResultDTO;
import global.protocol.dto.ReviewSubmissionResultDTO;
import server.persistence.dto.UserDTO;

import javax.sql.DataSource;

/**
 * 프로젝트 등록과 심사 신청을 담당한다.
 * 리워드는 별도 Service에서 등록하며, 이 클래스에서는 리워드를 자동 생성하지 않는다.
 */
public class ProjectRegistrationService {
    private final DbTransaction tx;
    private final ProjectDAO projects;
    private final ProjectImageDAO images;
    private final RewardDAO rewards;
    private final ProjectApprovalDAO approvals;

    public ProjectRegistrationService(DataSource dataSource, ProjectDAO projects,
                                      ProjectImageDAO images, RewardDAO rewards,
                                      ProjectApprovalDAO approvals) {
        this.tx = new DbTransaction(dataSource);
        this.projects = projects;
        this.images = images;
        this.rewards = rewards;
        this.approvals = approvals;
    }

    /**
     * 프로젝트 기본 정보와 대표 이미지 한 장을 함께 저장한다.
     * 이미지 저장이 실패하면 프로젝트 INSERT도 롤백된다.
     *
     * @return 리워드 등록과 심사 신청에 사용할 프로젝트 ID를 담은 응답
     */
    public ProjectRegistrationResultDTO registerProject(
            UserDTO actor, ProjectDTO form, byte[] thumbnail) {
        ProjectRules.requireRole(actor, "maker");
        ProjectRules.validateProject(form);
        ProjectRules.validateImage(thumbnail);

        return tx.write(conn -> {
            // 클라이언트가 전달한 작성자나 상태는 신뢰하지 않고 로그인 사용자 기준으로 저장한다.
            form.setUserId(actor.getUserId());
            form.setApprovalStatus(ProjectRules.AWAITING);
            form.setProgressStatus("ready");
            form.setPaymentDueAt(null);
            form.setDeliveryStartAt(null);

            Long id = DbTransaction.requireGeneratedId(projects.insert(conn, form));
            Long imageId = images.insert(conn, ProjectImageDTO.builder()
                    .projectId(id)
                    .imgBlob(thumbnail)
                    .thumbnail(true)
                    .sortOrder(1)
                    .build());
            DbTransaction.requireGeneratedId(imageId);
            return new ProjectRegistrationResultDTO(id);
        });
    }

    /**
     * 리워드 등록이 끝난 뒤 메이커가 명시적으로 요청하는 별도 이벤트.
     * 거절된 프로젝트를 다시 신청할 때도 새 심사 행을 INSERT하여 이전 결과를 보존한다.
     */
    public ReviewSubmissionResultDTO submitForReview(UserDTO actor, Long projectId) {
        return tx.write(conn -> {
            ProjectDTO project = ProjectRules.ownedProject(conn, projects, actor, projectId);
            ProjectApprovalDTO latest = approvals.findLatestByProject(conn, projectId, true);
            ProjectRules.ensureEditable(project, latest);
            ProjectRules.requireFundingPeriod(project);

            if (rewards.countByProjectId(conn, projectId) < 1) {
                throw new BusinessException(ErrorCode.REWARD_REQUIRED);
            }
            if (images.countThumbnails(conn, projectId) != 1) {
                throw new BusinessException(ErrorCode.INVALID_IMAGE,
                        "심사 신청 전 대표 이미지가 정확히 1장 등록되어야 합니다.");
            }

            if (ProjectRules.UNAPPROVED.equals(project.getApprovalStatus())) {
                if (projects.changeStatus(conn, projectId,
                        ProjectRules.UNAPPROVED, ProjectRules.AWAITING) != 1) {
                    throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE);
                }
            }
            Long approvalId = approvals.insert(conn, ProjectApprovalDTO.builder()
                    .projectId(projectId)
                    .projectStatus(ProjectRules.AWAITING)
                    .build());
            return new ReviewSubmissionResultDTO(DbTransaction.requireGeneratedId(approvalId));
        });
    }

    public ProjectApprovalDTO findLatestReview(UserDTO actor, Long projectId) {
        ProjectRules.requireRole(actor, "maker");
        ProjectRules.requireId(projectId);
        return tx.read(conn -> {
            ProjectRules.requireOwner(actor, projects.findById(conn, projectId));
            return approvals.findLatestByProject(conn, projectId, false);
        });
    }
}
