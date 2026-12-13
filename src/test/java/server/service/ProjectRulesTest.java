package server.service;

import server.exception.BusinessException;
import server.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import server.persistence.dto.ProjectApprovalDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.UserDTO;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ProjectRulesTest {
    @Test
    void 심사중이거나_승인된_프로젝트는_수정할_수_없다() {
        ProjectDTO pending = ProjectDTO.builder().approvalStatus("awaiting").build();
        ProjectApprovalDTO submitted = ProjectApprovalDTO.builder().projectStatus("awaiting").build();
        BusinessException inProgress = assertThrows(BusinessException.class,
                () -> ProjectRules.ensureEditable(pending, submitted));
        assertEquals(ErrorCode.REVIEW_IN_PROGRESS, inProgress.getErrorCode());

        ProjectDTO approved = ProjectDTO.builder().approvalStatus("approved").build();
        assertThrows(BusinessException.class, () -> ProjectRules.ensureEditable(approved, null));
    }

    @Test
    void 심사이력이_없는_초안과_거절된_프로젝트는_수정할_수_있다() {
        ProjectRules.ensureEditable(ProjectDTO.builder().approvalStatus("awaiting").build(), null);
        ProjectRules.ensureEditable(ProjectDTO.builder().approvalStatus("unapproved").build(),
                ProjectApprovalDTO.builder().projectStatus("unapproved").build());
    }

    @Test
    void 메이커가_아닌_사용자는_등록할_수_없다() {
        UserDTO user = UserDTO.builder().userId(10L).role("supporter").build();
        assertEquals(ErrorCode.FORBIDDEN, assertThrows(BusinessException.class,
                () -> ProjectRules.requireRole(user, "maker")).getErrorCode());
    }

    @Test
    void 이미지_형식과_펀딩기간을_검사한다() {
        byte[] validPngHeader = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        ProjectRules.validateImage(validPngHeader);
        assertThrows(BusinessException.class, () -> ProjectRules.validateImage("plain text".getBytes()));

        LocalDateTime start = LocalDateTime.of(2027, 1, 1, 10, 0);
        ProjectDTO invalid = ProjectDTO.builder().title("프로젝트").introduction("소개")
                .category("tech").goalAmount(100_000L)
                .fundingStartAt(start).fundingEndAt(start.minusDays(1)).build();
        assertThrows(BusinessException.class, () -> ProjectRules.validateProject(invalid));
    }

    @Test
    void 없는_카테고리는_SQL_실행_전에_거절한다() {
        LocalDateTime start = LocalDateTime.of(2027, 1, 1, 10, 0);
        ProjectDTO form = ProjectDTO.builder().title("프로젝트").introduction("소개")
                .category("unknown").goalAmount(100_000L)
                .fundingStartAt(start).fundingEndAt(start.plusDays(1)).build();
        assertEquals(ErrorCode.INVALID_INPUT, assertThrows(BusinessException.class,
                () -> ProjectRules.validateProject(form)).getErrorCode());
        form.setCategory("tech");
        assertDoesNotThrow(() -> ProjectRules.validateProject(form));
    }

    @Test
    void 펀딩_기간이_누락된_기존_데이터는_업무_오류로_처리한다() {
        ProjectDTO project = ProjectDTO.builder().approvalStatus("approved").build();
        LocalDateTime payment = LocalDateTime.of(2027, 1, 1, 10, 0);
        assertEquals(ErrorCode.INVALID_PROJECT_STATE, assertThrows(BusinessException.class,
                () -> ProjectRules.validateSchedule(project, payment, payment.plusDays(1))).getErrorCode());
    }

    @Test
    void 이미지_상한은_MEDIUMBLOB_기준이다() {
        byte[] jpeg = new byte[65_536];
        jpeg[0] = (byte) 0xff;
        jpeg[1] = (byte) 0xd8;
        jpeg[2] = (byte) 0xff;
        assertDoesNotThrow(() -> ProjectRules.validateImage(jpeg));
        byte[] tooLarge = java.util.Arrays.copyOf(jpeg, 16_777_216);
        assertEquals(ErrorCode.INVALID_IMAGE, assertThrows(BusinessException.class,
                () -> ProjectRules.validateImage(tooLarge)).getErrorCode());
    }

    @Test
    void 소유자는_아이디_값으로_확인하고_다른_사용자와_없는_프로젝트를_구분한다() {
        UserDTO maker = UserDTO.builder().role("maker").userId(1000L).build();
        ProjectDTO project = ProjectDTO.builder().userId(1000L).build();
        assertSame(project, ProjectRules.requireOwner(maker, project));
        project.setUserId(1001L);
        assertEquals(ErrorCode.FORBIDDEN, assertThrows(BusinessException.class,
                () -> ProjectRules.requireOwner(maker, project)).getErrorCode());
        assertEquals(ErrorCode.PROJECT_NOT_FOUND, assertThrows(BusinessException.class,
                () -> ProjectRules.requireOwner(maker, null)).getErrorCode());
    }

    @Test
    void 비로그인과_잘못된_사용자_ID는_거절한다() {
        assertThrows(BusinessException.class, () -> ProjectRules.requireRole(null, "maker"));
        for (Long id : new Long[]{null, 0L, -1L}) {
            UserDTO maker = UserDTO.builder().role("maker").userId(id).build();
            assertEquals(ErrorCode.FORBIDDEN, assertThrows(BusinessException.class,
                    () -> ProjectRules.requireRole(maker, "maker")).getErrorCode());
            assertEquals(ErrorCode.INVALID_INPUT, assertThrows(BusinessException.class,
                    () -> ProjectRules.requireId(id)).getErrorCode());
        }
    }

    @Test
    void 결제일은_마감보다_늦고_배송은_결제와_같은_시각부터_가능하다() {
        LocalDateTime end = LocalDateTime.of(2027, 1, 31, 12, 0);
        LocalDateTime payment = end.plusDays(1);
        ProjectDTO project = ProjectDTO.builder().fundingStartAt(end.minusDays(1)).fundingEndAt(end).build();
        assertDoesNotThrow(() -> ProjectRules.validateSchedule(project, payment, payment));
        assertThrows(BusinessException.class, () -> ProjectRules.validateSchedule(project, end, payment));
        assertThrows(BusinessException.class, () -> ProjectRules.validateSchedule(project, payment, end));
    }

    @Test
    void 제목_문자_수와_소개_저장_바이트_한도를_각각_검사한다() {
        LocalDateTime start = LocalDateTime.of(2027, 1, 1, 10, 0);
        ProjectDTO form = ProjectDTO.builder().title("🍎".repeat(255))
                .introduction("가".repeat(21_845)).category("food").goalAmount(100L)
                .fundingStartAt(start).fundingEndAt(start.plusDays(1)).build();
        assertDoesNotThrow(() -> ProjectRules.validateProject(form));
        form.setItemInfo(form.getIntroduction() + "a");
        assertThrows(BusinessException.class, () -> ProjectRules.validateProject(form));
        form.setItemInfo(null);
        form.setTitle(form.getTitle() + "a");
        assertThrows(BusinessException.class, () -> ProjectRules.validateProject(form));
    }
}
