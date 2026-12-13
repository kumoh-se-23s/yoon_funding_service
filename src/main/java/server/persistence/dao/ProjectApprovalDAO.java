package server.persistence.dao;

import server.persistence.dto.PendingProjectDTO;
import server.persistence.dto.ProjectApprovalDTO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** 프로젝트의 심사 신청 이력. 재신청할 때 이전 이력을 삭제하지 않는다. */
public class ProjectApprovalDAO {
    public Long insert(Connection conn, ProjectApprovalDTO approval) throws SQLException {
        String sql = """
                INSERT INTO project_approval(project_id, project_status, reject_reason, eval_at, submission_at)
                VALUES (?, ?, ?, ?, COALESCE(?, NOW()))
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, approval.getProjectId());
            ps.setString(2, approval.getProjectStatus());
            ps.setString(3, approval.getRejectReason());
            ps.setObject(4, approval.getEvalAt());
            ps.setObject(5, approval.getSubmissionAt());
            ps.executeUpdate();
            return ProjectDAO.generatedKey(ps);
        }
    }

    public ProjectApprovalDTO findLatestByProject(Connection conn, Long projectId, boolean forUpdate)
            throws SQLException {
        String sql = "SELECT * FROM project_approval WHERE project_id = ? "
                + "ORDER BY approval_id DESC LIMIT 1" + (forUpdate ? " FOR UPDATE" : "");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                ProjectApprovalDTO dto = new ProjectApprovalDTO();
                dto.setApprovalId(rs.getLong("approval_id"));
                dto.setProjectId(rs.getLong("project_id"));
                dto.setProjectStatus(rs.getString("project_status"));
                dto.setRejectReason(rs.getString("reject_reason"));
                dto.setEvalAt(rs.getObject("eval_at", java.time.LocalDateTime.class));
                dto.setSubmissionAt(rs.getObject("submission_at", java.time.LocalDateTime.class));
                return dto;
            }
        }
    }

    public int approvePending(Connection conn, Long approvalId) throws SQLException {
        String sql = """
                UPDATE project_approval
                SET project_status = 'approved', reject_reason = NULL, eval_at = NOW()
                WHERE approval_id = ? AND project_status = 'awaiting'
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, approvalId);
            return ps.executeUpdate();
        }
    }

    /** 승인 순간의 DB 시각으로 초기 진행 상태를 정한다. 마감 결과는 공용 마감 처리가 담당한다. */
    public int approveProject(Connection conn, Long projectId) throws SQLException {
        String sql = """
                UPDATE project
                SET approval_status = 'approved',
                    progress_status = CASE
                        WHEN funding_start_at <= CURRENT_TIMESTAMP THEN 'ongoing'
                        ELSE 'ready'
                    END
                WHERE project_id = ? AND approval_status = 'awaiting'
                  AND funding_start_at IS NOT NULL AND funding_end_at > CURRENT_TIMESTAMP
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, projectId);
            return ps.executeUpdate();
        }
    }

    public int rejectPending(Connection conn, Long approvalId, String reason) throws SQLException {
        String sql = """
                UPDATE project_approval
                SET project_status = 'unapproved', reject_reason = ?, eval_at = NOW()
                WHERE approval_id = ? AND project_status = 'awaiting'
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, reason);
            ps.setLong(2, approvalId);
            return ps.executeUpdate();
        }
    }

    /** 대기 중인 최신 심사 이력만 조회한다. 예전 재신청 이력은 목록에 표시하지 않는다. */
    public List<PendingProjectDTO> findPendingProjects(Connection conn) throws SQLException {
        String sql = """
                SELECT a.approval_id, p.project_id, p.title, p.user_id, a.submission_at
                FROM project p
                JOIN project_approval a ON a.approval_id = (
                    SELECT MAX(a2.approval_id) FROM project_approval a2
                    WHERE a2.project_id = p.project_id
                )
                WHERE p.approval_status = 'awaiting' AND a.project_status = 'awaiting'
                ORDER BY a.submission_at, a.approval_id
                """;
        List<PendingProjectDTO> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new PendingProjectDTO(
                        rs.getLong("approval_id"), rs.getLong("project_id"),
                        rs.getString("title"), rs.getLong("user_id"),
                        rs.getObject("submission_at", java.time.LocalDateTime.class)));
            }
        }
        return result;
    }
}
