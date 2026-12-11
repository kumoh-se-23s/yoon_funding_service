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
}
