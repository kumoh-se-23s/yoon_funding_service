package server.handler;

import global.protocol.HandlingCode;
import global.protocol.dto.GetReviewRequest;
import global.protocol.dto.GetReviewResponse;
import global.protocol.dto.WriteReviewRequest;
import global.protocol.dto.WriteReviewResponse;
import server.error.ErrorHandler;
import server.persistence.dto.UserDTO;
import server.service.ReviewService;
import server.util.ServerLog;

public class ReviewHandler {

    private final ReviewService reviewService;

    public ReviewHandler(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    // WRITE_REVIEW - 리뷰/별점 등록
    public HandlerResult<WriteReviewResponse> writeReview(UserDTO loginUser, WriteReviewRequest req) {
        HandlingCode event = HandlingCode.WRITE_REVIEW;
        ServerLog.request(event, loginUser, req == null ? "" :
                "supportId=" + req.getSupportId() + ", 별점=" + req.getRating()
                        + ", 내용 " + (req.getContent() == null ? 0 : req.getContent().length()) + "자");
        try {
            WriteReviewResponse res = reviewService.write(loginUser, req);
            ServerLog.success(event, "reviewId=" + res.getReviewId() + ", 프로젝트=[" + res.getProjectId() + "]");
            return HandlerResult.ok(event, res);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }

    // GET_REVIEW - 프로젝트 리뷰 조회 (메이커)
    public HandlerResult<GetReviewResponse> getReview(UserDTO loginUser, GetReviewRequest req) {
        HandlingCode event = HandlingCode.GET_REVIEW;
        ServerLog.request(event, loginUser, req == null ? "" : "projectId=" + req.getProjectId());
        try {
            GetReviewResponse res = reviewService.findProjectReviews(loginUser, req);
            ServerLog.success(event, res.getTotalCount() + "건, 평균 별점 " + res.getAverageRating());
            return HandlerResult.ok(event, res);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }
}
