package server.handler;

import global.protocol.ErrorCode;
import global.protocol.dto.GetProjectImageRequest;
import global.protocol.dto.GetRewardImageRequest;
import org.junit.jupiter.api.Test;
import server.persistence.dto.UserDTO;
import server.service.ProjectDetailService;

import static org.junit.jupiter.api.Assertions.*;

class ProjectDetailImageTest {
    // 잘못된 요청은 세션을 열기 전에 차단돼야 한다.
    private final ProjectDetailHandler handler = new ProjectDetailHandler(new ProjectDetailService(null, null, null));
    private final UserDTO viewer = UserDTO.builder().userId(1L).role("supporter").build();

    private static void failure(HandlerResult<?> result, ErrorCode code) {
        assertEquals(code, result.getErrorCode());
        assertNull(result.getSuccessCode());
        assertNull(result.getBody());
    }

    @Test
    void 로그인하지_않은_사용자는_사진을_요청할_수_없다() {
        failure(handler.getProjectImage(null, new GetProjectImageRequest(5)), ErrorCode.USER_NOT_FOUND);
        failure(handler.getRewardImage(null, new GetRewardImageRequest(5, 9)), ErrorCode.USER_NOT_FOUND);
        var invalid = UserDTO.builder().userId(0L).role("admin").build();
        failure(handler.getRewardImage(invalid, new GetRewardImageRequest(5, 9)), ErrorCode.USER_NOT_FOUND);
    }

    @Test
    void 잘못된_프로젝트와_리워드_ID는_조회하지_않는다() {
        failure(handler.getProjectImage(viewer, null), ErrorCode.INVALID_INPUT);
        failure(handler.getRewardImage(viewer, null), ErrorCode.INVALID_INPUT);
        failure(handler.getProjectImage(viewer, new GetProjectImageRequest(0)), ErrorCode.INVALID_INPUT);
        failure(handler.getRewardImage(viewer, new GetRewardImageRequest(-1, 9)), ErrorCode.INVALID_INPUT);
        failure(handler.getRewardImage(viewer, new GetRewardImageRequest(5, 0)), ErrorCode.INVALID_INPUT);
    }
}
