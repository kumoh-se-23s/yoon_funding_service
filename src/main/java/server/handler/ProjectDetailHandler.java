package server.handler;

import global.protocol.HandlingCode;
import global.protocol.dto.ProjectDetailRequest;
import global.protocol.dto.ProjectDetailResponse;
import server.error.ErrorHandler;
import server.persistence.dto.UserDTO;
import server.service.ProjectDetailService;
import server.util.ServerLog;


public class ProjectDetailHandler {

    private final ProjectDetailService detailService;

    public ProjectDetailHandler(ProjectDetailService detailService) {
        this.detailService = detailService;
    }

    // PROJECT_DETAIL - 프로젝트 상세보기 (모든 유저 유형)
    public HandlerResult<ProjectDetailResponse> projectDetail(UserDTO loginUser, ProjectDetailRequest req) {
        HandlingCode event = HandlingCode.PROJECT_DETAIL;
        ServerLog.request(event, loginUser, req == null ? "" : "projectId=" + req.getProjectId());
        try {
            ProjectDetailResponse res = detailService.findDetail(loginUser, req);
            ServerLog.success(event, "[" + res.getProjectId() + "] 리워드 " + res.getRewards().size()
                    + "개, 다음 메뉴 " + res.getAvailableActions());
            return HandlerResult.ok(event, res);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }
}
