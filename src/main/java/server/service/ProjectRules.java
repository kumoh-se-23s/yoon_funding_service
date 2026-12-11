package server.service;

import server.exception.BusinessException;
import server.exception.ErrorCode;
import server.persistence.dao.ProjectDAO;
import server.persistence.dto.ProjectApprovalDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.UserDTO;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;

/** 프로젝트 등록·리워드 관리·심사 처리에서 공통으로 적용하는 규칙. */
public final class ProjectRules {
    public static final String AWAITING = "awaiting";
    public static final String APPROVED = "approved";
    public static final String UNAPPROVED = "unapproved";

    private ProjectRules() { }

    public static void requireRole(UserDTO actor, String role) {
        if (actor == null || actor.getUserId() == null || !role.equals(actor.getRole())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    public static void requireId(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "올바른 ID를 입력해 주세요.");
        }
    }

    public static ProjectDTO ownedProject(Connection conn, ProjectDAO dao, UserDTO actor,
                                           Long projectId) throws SQLException {
        requireRole(actor, "maker");
        requireId(projectId);
        ProjectDTO project = dao.findByIdForUpdate(conn, projectId);
        if (project == null) {
            throw new BusinessException(ErrorCode.PROJECT_NOT_FOUND);
        }
        if (!actor.getUserId().equals(project.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return project;
    }

    public static void ensureEditable(ProjectDTO project, ProjectApprovalDTO latest) {
        String status = project.getApprovalStatus();
        if (APPROVED.equals(status)) {
            throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE, "승인된 프로젝트는 변경할 수 없습니다.");
        }
        if (latest != null && AWAITING.equals(latest.getProjectStatus())) {
            throw new BusinessException(ErrorCode.REVIEW_IN_PROGRESS);
        }
        // ERD에는 draft 상태가 없으므로 신청 이력이 없는 awaiting만 초안으로 취급한다.
        boolean draft = AWAITING.equals(status) && latest == null;
        boolean rejected = UNAPPROVED.equals(status) && latest != null
                && UNAPPROVED.equals(latest.getProjectStatus());
        if (!draft && !rejected) {
            throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE);
        }
    }

    public static void validateProject(ProjectDTO form) {
        if (form == null || blank(form.getTitle()) || form.getTitle().length() > 255
                || form.getSubtitle() != null && form.getSubtitle().length() > 255
                || blank(form.getIntroduction()) || blank(form.getCategory())
                || form.getGoalAmount() == null || form.getGoalAmount() <= 0
                || form.getFundingStartAt() == null || form.getFundingEndAt() == null
                || !form.getFundingEndAt().isAfter(form.getFundingStartAt())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "제목, 소개, 카테고리, 목표 금액, 펀딩 시작·종료일을 확인해 주세요.");
        }
        // category는 팀에서 정의한 DB ENUM과 맞아야 한다. 여기서 임의의 카테고리를 고정하지 않는다.
    }

    public static void validateReward(RewardDTO reward) {
        if (reward == null || blank(reward.getTitle()) || reward.getTitle().length() > 50
                || reward.getContent() != null && reward.getContent().length() > 255
                || reward.getPrice() == null || reward.getPrice() <= 0
                || reward.getTotalCount() == null || reward.getTotalCount() < 1) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "리워드명(50자 이내), 설명(255자 이내), 가격, 수량을 확인해 주세요.");
        }
    }

    public static void validateImage(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > 65535) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE, "이미지는 1~65535바이트여야 합니다(BLOB 제한).");
        }
        boolean png = bytes.length >= 8
                && (bytes[0] & 0xff) == 0x89 && bytes[1] == 0x50
                && bytes[2] == 0x4e && bytes[3] == 0x47
                && bytes[4] == 0x0d && bytes[5] == 0x0a
                && bytes[6] == 0x1a && bytes[7] == 0x0a;
        boolean jpeg = bytes.length >= 4
                && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8
                && (bytes[2] & 0xff) == 0xff;
        if (!png && !jpeg) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE, "PNG 또는 JPEG 이미지만 등록할 수 있습니다.");
        }
    }

    public static void validateSchedule(ProjectDTO project, LocalDateTime payment, LocalDateTime delivery) {
        if (payment == null || delivery == null || !payment.isAfter(project.getFundingEndAt())
                || delivery.isBefore(payment)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "결제 예정일은 펀딩 종료일 이후, 배송 시작일은 결제 예정일 이후여야 합니다.");
        }
    }

    private static boolean blank(String text) {
        return text == null || text.isBlank();
    }
}
