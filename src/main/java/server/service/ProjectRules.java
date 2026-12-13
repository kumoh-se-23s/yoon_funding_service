package server.service;

import server.exception.BusinessException;
import server.exception.ErrorCode;
import server.persistence.dao.ProjectDAO;
import server.persistence.dto.ProjectApprovalDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.UserDTO;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Set;

/** 프로젝트 등록·리워드 관리·심사 처리에서 공통으로 적용하는 규칙. */
public final class ProjectRules {
    public static final String AWAITING = "awaiting";
    public static final String APPROVED = "approved";
    public static final String UNAPPROVED = "unapproved";

    // 01_schema.sql의 project.category와 project_image/reward.img_blob에 맞춘다.
    private static final Set<String> CATEGORIES = Set.of(
            "tech", "fashion", "beauty", "food", "living", "hobby", "pet", "culture");
    public static final int MAX_IMAGE_BYTES = 16_777_215; // MEDIUMBLOB

    private ProjectRules() { }

    public static void requireRole(UserDTO actor, String role) {
        if (actor == null || actor.getUserId() == null || actor.getUserId() <= 0
                || !role.equals(actor.getRole())) {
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
        return requireOwner(actor, dao.findByIdForUpdate(conn, projectId));
    }

    /** 메이커 권한 확인 후 읽기와 잠금 조회에 같은 소유권 조건을 적용한다. */
    static ProjectDTO requireOwner(UserDTO actor, ProjectDTO project) {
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
        if (form == null || form.getCategory() == null || !CATEGORIES.contains(form.getCategory())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "올바른 프로젝트 카테고리를 선택해 주세요.");
        }
        if (blank(form.getTitle()) || tooLong(form.getTitle(), 255)
                || tooLong(form.getSubtitle(), 255)
                || blank(form.getIntroduction()) || exceedsTextLimit(form.getIntroduction())
                || exceedsTextLimit(form.getItemInfo())
                || form.getGoalAmount() == null || form.getGoalAmount() <= 0
                || !hasValidPeriod(form)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "제목, 부제목, 소개, 상품 정보, 목표 금액, 펀딩 시작·종료일을 확인해 주세요.");
        }
    }

    private static boolean hasValidPeriod(ProjectDTO project) {
        return project.getFundingStartAt() != null && project.getFundingEndAt() != null
                && project.getFundingEndAt().isAfter(project.getFundingStartAt());
    }

    /** 기존 반려 데이터에는 펀딩 기간이 비어 있을 수 있다. */
    public static void requireFundingPeriod(ProjectDTO project) {
        if (!hasValidPeriod(project)) {
            throw new BusinessException(ErrorCode.INVALID_PROJECT_STATE, "펀딩 시작일과 종료일을 먼저 설정해 주세요.");
        }
    }

    public static void validateReward(RewardDTO reward) {
        if (reward == null || blank(reward.getTitle()) || tooLong(reward.getTitle(), 50)
                || tooLong(reward.getContent(), 255)
                || reward.getPrice() == null || reward.getPrice() <= 0
                || reward.getTotalCount() == null || reward.getTotalCount() < 1) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "리워드명(50자 이내), 설명(255자 이내), 가격, 수량을 확인해 주세요.");
        }
    }

    public static void validateImage(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE, "이미지는 1~16,777,215바이트여야 합니다.");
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
        requireFundingPeriod(project);
        if (payment == null || delivery == null || !payment.isAfter(project.getFundingEndAt())
                || delivery.isBefore(payment)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "결제 예정일은 펀딩 종료일보다 늦어야 하고, 배송 시작일은 결제 예정일과 같거나 늦어야 합니다.");
        }
    }

    // MySQL utf8mb4의 VARCHAR 길이는 문자 수, TEXT 한도는 바이트 수다.
    static boolean tooLong(String text, int maxChars) {
        return text != null && text.codePointCount(0, text.length()) > maxChars;
    }

    private static boolean exceedsTextLimit(String text) {
        return text != null && (text.length() > 65_535
                || text.getBytes(StandardCharsets.UTF_8).length > 65_535);
    }

    private static boolean blank(String text) {
        return text == null || text.isBlank();
    }
}
