package server.service;

import server.exception.BusinessException;
import server.exception.ErrorCode;
import server.persistence.dao.ProjectApprovalDAO;
import server.persistence.dao.ProjectDAO;
import server.persistence.dao.ProjectImageDAO;
import server.persistence.dto.ProjectDTO;
import global.protocol.dto.ResultDTO;
import global.protocol.dto.ThumbnailResultDTO;
import server.persistence.dto.UserDTO;

import javax.sql.DataSource;
import java.time.LocalDateTime;

/** 프로젝트 정보 수정과 승인 후 일정 등록을 분리해 관리한다. */
public class ProjectManagementService {
    private final DbTransaction tx;
    private final ProjectDAO projects;
    private final ProjectImageDAO images;
    private final ProjectApprovalDAO approvals;

    public ProjectManagementService(DataSource source, ProjectDAO projects,
                                    ProjectImageDAO images, ProjectApprovalDAO approvals) {
        this.tx = new DbTransaction(source);
        this.projects = projects;
        this.images = images;
        this.approvals = approvals;
    }

    /** 전체 기본 정보를 갱신한다. 수정 화면에서는 기존 값을 채운 DTO를 넘겨야 한다. */
    public ResultDTO updateProject(UserDTO actor, Long projectId, ProjectDTO form) {
        ProjectRules.validateProject(form);
        return tx.write(conn -> {
            ProjectDTO current = ProjectRules.ownedProject(conn, projects, actor, projectId);
            ProjectRules.ensureEditable(current, approvals.findLatestByProject(conn, projectId, true));
            form.setProjectId(projectId);
            if (projects.updateEditable(conn, form) != 1) {
                throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE);
            }
            return new ResultDTO(true);
        });
    }

    public ResultDTO replaceThumbnail(UserDTO actor, Long projectId, byte[] bytes) {
        ProjectRules.validateImage(bytes);
        return tx.write(conn -> {
            ProjectDTO project = ProjectRules.ownedProject(conn, projects, actor, projectId);
            ProjectRules.ensureEditable(project, approvals.findLatestByProject(conn, projectId, true));
            if (images.countThumbnails(conn, projectId) != 1
                    || images.replaceThumbnail(conn, projectId, bytes) != 1) {
                throw new BusinessException(ErrorCode.INVALID_IMAGE, "교체할 대표 이미지가 없습니다.");
            }
            return new ResultDTO(true);
        });
    }

    /** 최신 팀 규칙: 프로젝트 승인 후에만 결제 예정일과 배송 시작일을 최초 등록한다. */
    public ResultDTO registerSchedule(
            UserDTO actor, Long projectId, LocalDateTime paymentDueAt, LocalDateTime deliveryStartAt) {
        return tx.write(conn -> {
            ProjectDTO project = ProjectRules.ownedProject(conn, projects, actor, projectId);
            if (!ProjectRules.APPROVED.equals(project.getApprovalStatus())) {
                throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE,
                        "승인된 프로젝트에서만 결제·배송 일정을 등록할 수 있습니다.");
            }
            ProjectRules.validateSchedule(project, paymentDueAt, deliveryStartAt);
            if (projects.setScheduleAfterApproval(conn, projectId, paymentDueAt, deliveryStartAt) != 1) {
                throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE,
                        "이미 일정이 등록되었거나 등록할 수 없는 프로젝트입니다.");
            }
            return new ResultDTO(true);
        });
    }

    public ThumbnailResultDTO getThumbnail(UserDTO actor, Long projectId) {
        ProjectRules.requireRole(actor, "maker");
        ProjectRules.requireId(projectId);
        return tx.read(conn -> {
            ProjectRules.requireOwner(actor, projects.findById(conn, projectId));
            return new ThumbnailResultDTO(images.findThumbnailBytes(conn, projectId));
        });
    }
}
