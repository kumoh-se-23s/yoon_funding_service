package server.handler;

import global.protocol.HandlingCode;
import global.protocol.dto.ToggleLikeRequest;
import global.protocol.dto.ToggleLikeResponse;
import server.error.ErrorHandler;
import server.persistence.dto.UserDTO;
import server.service.LikeService;
import server.util.ServerLog;


public class LikeHandler {

    private final LikeService likeService;

    public LikeHandler(LikeService likeService) {
        this.likeService = likeService;
    }

    // TOGGLE_LIKE - 좋아요 / 좋아요 취소
    public HandlerResult<ToggleLikeResponse> toggleLike(UserDTO loginUser, ToggleLikeRequest req) {
        HandlingCode event = HandlingCode.TOGGLE_LIKE;
        ServerLog.request(event, loginUser, req == null ? "" : "projectId=" + req.getProjectId());
        try {
            ToggleLikeResponse res = likeService.toggle(loginUser, req);
            ServerLog.success(event, (res.isLiked() ? "좋아요 등록" : "좋아요 취소")
                    + " (likeId=" + res.getLikeId() + ", 좋아요 수=" + res.getLikeCount() + ")");
            return HandlerResult.ok(event, res);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }
}
