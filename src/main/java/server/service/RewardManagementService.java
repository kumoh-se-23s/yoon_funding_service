package server.service;

import server.exception.BusinessException;
import server.exception.ErrorCode;
import server.persistence.dao.ProjectApprovalDAO;
import server.persistence.dao.ProjectDAO;
import server.persistence.dao.RewardDAO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.RewardDTO;
import global.protocol.dto.ResultDTO;
import global.protocol.dto.RewardRegistrationResultDTO;
import server.persistence.dto.UserDTO;

import javax.sql.DataSource;
import java.sql.SQLException;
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

    public RewardRegistrationResultDTO registerReward(
            UserDTO actor, Long projectId, RewardDTO form) {
        ProjectRules.validateReward(form);
        ProjectRules.validateImage(form.getImgBlob());
        return tx.write(conn -> {
            ProjectDTO project = ProjectRules.ownedProject(conn, projects, actor, projectId);
            ProjectRules.ensureEditable(project, approvals.findLatestByProject(conn, projectId, true));
            form.setProjectId(projectId);
            form.setSoldOutStatus(false);
            Long rewardId = DbTransaction.requireGeneratedId(rewards.insert(conn, form));
            return new RewardRegistrationResultDTO(rewardId);
        });
    }

    public ResultDTO updateReward(UserDTO actor, Long projectId, Long rewardId, RewardDTO form) {
        ProjectRules.requireId(rewardId);
        ProjectRules.validateReward(form);
        ProjectRules.validateImage(form.getImgBlob());
        return tx.write(conn -> {
            ProjectDTO project = ProjectRules.ownedProject(conn, projects, actor, projectId);
            ProjectRules.ensureEditable(project, approvals.findLatestByProject(conn, projectId, true));
            RewardDTO current = rewards.findById(conn, rewardId);
            if (current == null || !projectId.equals(current.getProjectId())) {
                throw new BusinessException(ErrorCode.REWARD_NOT_FOUND);
            }
            form.setProjectId(projectId);
            form.setRewardId(rewardId);
            if (rewards.updateDetails(conn, form) != 1) {
                throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE);
            }
            return new ResultDTO(true);
        });
    }

    public ResultDTO deleteReward(UserDTO actor, Long projectId, Long rewardId) {
        ProjectRules.requireId(rewardId);
        return tx.write(conn -> {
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
            return new ResultDTO(true);
        });
    }

    public List<RewardDTO> listRewards(UserDTO actor, Long projectId) {
        ProjectRules.requireRole(actor, "maker");
        ProjectRules.requireId(projectId);
        return tx.read(conn -> {
            ProjectRules.requireOwner(actor, projects.findById(conn, projectId));
            try {
                return rewards.findAll(conn, projectId);
            } catch (RuntimeException e) {
                // 기존 findAll이 감싼 SQL 오류만 DbTransaction.read의 공통 처리로 넘긴다.
                if (e.getCause() instanceof SQLException sqlError) {
                    throw sqlError;
                }
                throw e;
            }
        });
    }
}
