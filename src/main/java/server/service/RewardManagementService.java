package server.service;

import server.exception.BusinessException;
import server.exception.ErrorCode;
import server.persistence.dao.ProjectApprovalDAO;
import server.persistence.dao.ProjectDAO;
import server.persistence.dao.RewardDAO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.UserDTO;

import javax.sql.DataSource;
import java.util.List;

/** 리워드를 개별 등록·수정·삭제한다. 심사 신청은 여기서 실행하지 않는다. */
public class RewardManagementService {
    private final DbTransaction tx;
    private final ProjectDAO projects;
    private final RewardDAO rewards;
    private final ProjectApprovalDAO approvals;

    public RewardManagementService(DataSource source, ProjectDAO projects,
                                   RewardDAO rewards, ProjectApprovalDAO approvals) {
        this.tx = new DbTransaction(source);
        this.projects = projects;
        this.rewards = rewards;
        this.approvals = approvals;
    }

    public Long registerReward(UserDTO actor, Long projectId, RewardDTO form) {
        ProjectRules.validateReward(form);
        ProjectRules.validateImage(form.getImgBlob());
        return tx.write(conn -> {
            ProjectDTO project = ProjectRules.ownedProject(conn, projects, actor, projectId);
            ProjectRules.ensureEditable(project, approvals.findLatestByProject(conn, projectId, true));
            form.setProjectId(projectId);
            form.setSoldOutStatus(false);
            return rewards.insert(conn, form);
        });
    }

    public void updateReward(UserDTO actor, Long projectId, Long rewardId, RewardDTO form) {
        ProjectRules.requireId(rewardId);
        ProjectRules.validateReward(form);
        ProjectRules.validateImage(form.getImgBlob());
        tx.write(conn -> {
            ProjectDTO project = ProjectRules.ownedProject(conn, projects, actor, projectId);
            ProjectRules.ensureEditable(project, approvals.findLatestByProject(conn, projectId, true));
            RewardDTO current = rewards.findById(conn, rewardId);
            if (current == null || !projectId.equals(current.getProjectId())) {
                throw new BusinessException(ErrorCode.REWARD_NOT_FOUND);
            }
            form.setProjectId(projectId);
            form.setRewardId(rewardId);
            if (rewards.updateDetails(conn, form) != 1) {
                throw new IllegalStateException("리워드 수정 결과가 1건이 아닙니다.");
            }
            return null;
        });
    }

    public void deleteReward(UserDTO actor, Long projectId, Long rewardId) {
        ProjectRules.requireId(rewardId);
        tx.write(conn -> {
            ProjectDTO project = ProjectRules.ownedProject(conn, projects, actor, projectId);
            ProjectRules.ensureEditable(project, approvals.findLatestByProject(conn, projectId, true));
            RewardDTO current = rewards.findById(conn, rewardId);
            if (current == null || !projectId.equals(current.getProjectId())) {
                throw new BusinessException(ErrorCode.REWARD_NOT_FOUND);
            }
            if (rewards.deleteUnused(conn, projectId, rewardId) != 1) {
                throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE,
                        "후원 이력이 있는 리워드는 삭제할 수 없습니다.");
            }
            return null;
        });
    }

    public List<RewardDTO> listRewards(UserDTO actor, Long projectId) {
        ProjectRules.requireRole(actor, "maker");
        ProjectRules.requireId(projectId);
        return tx.read(conn -> {
            ProjectDTO p = projects.findById(conn, projectId);
            if (p == null) throw new BusinessException(ErrorCode.PROJECT_NOT_FOUND);
            if (!actor.getUserId().equals(p.getUserId())) throw new BusinessException(ErrorCode.FORBIDDEN);
            return rewards.findAll(conn, projectId);
        });
    }
}
