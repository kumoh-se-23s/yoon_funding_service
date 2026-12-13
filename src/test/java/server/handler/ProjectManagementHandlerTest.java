package server.handler;

import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import global.protocol.SuccessCode;
import global.protocol.dto.*;
import org.apache.commons.dbcp2.BasicDataSource;
import org.junit.jupiter.api.Test;
import server.persistence.dto.UserDTO;

import java.sql.Connection;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** 잘못된 세션과 요청은 연결을 빌리기 전에 걸러야 한다. 실제 DB 설정 없이 실행한다. */
class ProjectManagementHandlerTest {
    private final ProjectManagementHandler handler = new ProjectManagementHandler(new BasicDataSource() {
        @Override
        public Connection getConnection() {
            throw new AssertionError("유효하지 않은 요청에서 DB 연결을 시도했습니다.");
        }
    });
    private final UserDTO maker = UserDTO.builder().userId(1L).role("maker").build();
    private final UserDTO admin = UserDTO.builder().userId(2L).role("admin").build();

    private static void failure(HandlerResult<?> result, ErrorCode expected) {
        assertFalse(result.isSuccess());
        assertEquals(expected, result.getErrorCode());
        assertNull(result.getBody());
        assertNull(result.getSuccessCode());
    }

    @Test
    void 모든_요청과_응답_번호가_중복_없이_복원된다() {
        for (HandlingCode event : HandlingCode.values()) {
            assertSame(event, HandlingCode.fromCode(event.getCode()));
            assertSame(event, SuccessCode.forEvent(event).getEvent());
        }
        for (SuccessCode code : SuccessCode.values()) {
            assertSame(code, SuccessCode.fromCode(code.getCode()));
            assertSame(code, SuccessCode.forEvent(code.getEvent()));
        }
        for (ErrorCode code : ErrorCode.values()) {
            assertSame(code, ErrorCode.fromCode(code.getCode()));
        }
    }

    @Test
    void 비로그인과_권한_부족을_구분한다() {
        failure(handler.findByMaker(null, new FindByMakerRequest()), ErrorCode.USER_NOT_FOUND);
        failure(handler.findByMaker(UserDTO.builder().userId(0L).role("maker").build(),
                new FindByMakerRequest()), ErrorCode.USER_NOT_FOUND);
        failure(handler.findByMaker(admin, new FindByMakerRequest()), ErrorCode.ONLY_MAKER);
        failure(handler.pendingProjects(maker, new PendingProjectsRequest()), ErrorCode.ONLY_ADMIN);
        failure(handler.approveProject(maker, new ApproveProjectRequest(1L)), ErrorCode.ONLY_ADMIN);
        failure(handler.rejectProject(maker, new RejectProjectRequest(1L, "사유")), ErrorCode.ONLY_ADMIN);
    }

    @Test
    void 누락된_요청과_유효하지_않은_입력에는_실패_코드만_전달한다() {
        failure(handler.registerProject(maker, null), ErrorCode.INVALID_INPUT);
        failure(handler.updateProject(maker, new UpdateProjectRequest(1L, null)), ErrorCode.INVALID_INPUT);
        failure(handler.getThumbnail(maker, new GetThumbnailRequest(-1L)), ErrorCode.INVALID_INPUT);
        failure(handler.registerReward(maker, new RegisterRewardRequest(1L, null)), ErrorCode.INVALID_INPUT);
        failure(handler.rejectProject(admin, new RejectProjectRequest(1L, "  ")), ErrorCode.INVALID_INPUT);
        failure(handler.rejectProject(admin, new RejectProjectRequest(1L, "가".repeat(501))), ErrorCode.INVALID_INPUT);
    }

    @Test
    void 프로젝트_기본_정보와_이미지의_검증_오류를_구분한다() {
        LocalDateTime start = LocalDateTime.of(2027, 1, 1, 0, 0);
        ProjectForm form = new ProjectForm("제목", null, "소개", null, "tech", 1000L, start, start.plusDays(1));
        failure(handler.registerProject(maker, new RegisterProjectRequest(form, new byte[]{1})),
                ErrorCode.INVALID_IMAGE);
        failure(handler.replaceThumbnail(maker, new ReplaceThumbnailRequest(1L, null)), ErrorCode.INVALID_IMAGE);
        failure(handler.registerReward(maker, new RegisterRewardRequest(1L,
                new RewardForm("리워드", null, null, 1, 20L))), ErrorCode.INVALID_IMAGE);
    }
}
