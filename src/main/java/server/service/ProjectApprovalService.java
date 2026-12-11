package server.service;

import server.exception.BusinessException;
import server.exception.ErrorCode;
import server.persistence.dao.ProjectApprovalDAO;
import server.persistence.dao.ProjectDAO;
import server.persistence.dao.ProjectImageDAO;
import server.persistence.dao.RewardDAO;
import server.persistence.dto.PendingProjectDTO;
import server.persistence.dto.ProjectApprovalDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.UserDTO;

import javax.sql.DataSource;
import java.util.List;

/** 관리자가 심사 신청된 프로젝트를 승인하거나 거절한다. */
public class ProjectApprovalService {
    private final DbTransaction tx;
    private final ProjectDAO projects;
    private final ProjectImageDAO images;
    private final RewardDAO rewards;
    private final ProjectApprovalDAO approvals;

    public ProjectApprovalService(DataSource source, ProjectDAO projects,
                                  ProjectImageDAO images, RewardDAO rewards,
                                  ProjectApprovalDAO approvals) {
        this.tx = new DbTransaction(source);
        this.projects = projects;
        this.images = images;
        this.rewards = rewards;
        this.approvals = approvals;
    }

    public List<PendingProjectDTO> pendingProjects(UserDTO admin) {
        ProjectRules.requireRole(admin, "admin");
        return tx.read(approvals::findPendingProjects);
    }

    public void approveProject(UserDTO admin, Long projectId) {
        ProjectRules.requireRole(admin, "admin");
        ProjectRules.requireId(projectId);
        tx.write(conn -> {
            // 먼저 프로젝트를 잠근다. 메이커의 리워드 수정 및 관리자 중복 심사와 순서를 맞춘다.
            ProjectDTO project = projects.findByIdForUpdate(conn, projectId);
            ProjectApprovalDTO latest = approvals.findLatestByProject(conn, projectId, true);
            ensurePending(project, latest);
            if (rewards.countByProjectId(conn, projectId) < 1
                    || images.countThumbnails(conn, projectId) != 1) {
                throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE,
                        "리워드 또는 프로젝트 대표 이미지가 누락되었습니다.");
            }
            // 심사 이력과 프로젝트의 상태 중 하나라도 실패하면 두 UPDATE를 모두 롤백한다.
            if (approvals.approvePending(conn, latest.getApprovalId()) != 1
                    || projects.changeStatus(conn, projectId,
                        ProjectRules.AWAITING, ProjectRules.APPROVED) != 1) {
                throw new IllegalStateException("승인 상태를 갱신하지 못했습니다.");
            }
            return null;
        });
    }

    public void rejectProject(UserDTO admin, Long projectId, String reason) {
        ProjectRules.requireRole(admin, "admin");
        ProjectRules.requireId(projectId);
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "거절 사유는 1~500자로 입력해야 합니다.");
        }
        tx.write(conn -> {
            ProjectDTO project = projects.findByIdForUpdate(conn, projectId);
            ProjectApprovalDTO latest = approvals.findLatestByProject(conn, projectId, true);
            ensurePending(project, latest);
            if (approvals.rejectPending(conn, latest.getApprovalId(), reason) != 1
                    || projects.changeStatus(conn, projectId,
                        ProjectRules.AWAITING, ProjectRules.UNAPPROVED) != 1) {
                throw new IllegalStateException("거절 상태를 갱신하지 못했습니다.");
            }
            return null;
        });
    }

    private static void ensurePending(ProjectDTO project, ProjectApprovalDTO latest) {
        if (project == null) throw new BusinessException(ErrorCode.PROJECT_NOT_FOUND);
        if (latest == null) throw new BusinessException(ErrorCode.APPROVAL_NOT_FOUND);
        if (!ProjectRules.AWAITING.equals(project.getApprovalStatus())
                || !ProjectRules.AWAITING.equals(latest.getProjectStatus())) {
            throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE,
                    "현재 심사 대기 중인 프로젝트만 승인·거절할 수 있습니다.");
        }
    }
}
