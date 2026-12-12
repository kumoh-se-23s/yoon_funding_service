package server.handler;

import global.protocol.HandlingCode;
import global.protocol.dto.CancelSupportRequest;
import global.protocol.dto.CancelSupportResponse;
import global.protocol.dto.MySupportListRequest;
import global.protocol.dto.MySupportListResponse;
import global.protocol.dto.SupportRewardRequest;
import global.protocol.dto.SupportRewardResponse;
import server.error.ErrorHandler;
import server.persistence.dto.UserDTO;
import server.service.SupportService;
import server.util.ServerLog;

/**
 * 후원(펀딩) 요청 처리기 - 서버 쪽 진입점.
 *
 * 통신 담당 팀원의 서버가 클라이언트 요청을 받으면,
 *   HandlingCode 를 보고 아래 메서드를 호출하고 → 돌려받은 HandlerResult 를 응답으로 보낸다.
 *
 * loginUser 는 클라이언트가 보낸 값이 아니라, 로그인 때 서버가 연결(세션)에 저장해 둔 사용자다.
 *
 * 각 메서드의 공통 흐름
 *   1) ServerLog.request  : 요청 수신 로그
 *   2) Service 호출        : 권한/검증/DB 처리 (처리 단계는 Service 가 ServerLog.step 으로 출력)
 *   3) 성공 → HandlerResult.ok  /  예외 → ErrorHandler 가 ErrorCode 로 변환 → HandlerResult.fail
 */
public class SupportHandler {

    private final SupportService supportService;

    public SupportHandler(SupportService supportService) {
        this.supportService = supportService;
    }

    /** SUPPORT_REWARD - 리워드 신청 */
    public HandlerResult<SupportRewardResponse> supportReward(UserDTO loginUser, SupportRewardRequest req) {
        HandlingCode event = HandlingCode.SUPPORT_REWARD;
        ServerLog.request(event, loginUser, req == null ? "" :
                "projectId=" + req.getProjectId() + ", rewardId=" + req.getRewardId()
                        + ", 수량=" + req.getRewardCount());
        try {
            SupportRewardResponse res = supportService.apply(loginUser, req);
            ServerLog.success(event, "supportId=" + res.getSupportId() + ", 금액=" + res.getAmount()
                    + ", 남은 수량=" + res.getRemainQty());
            return HandlerResult.ok(event, res);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }

    /** MY_SUPPORT_LIST - 후원 내역 조회 (서포터 마이페이지) */
    public HandlerResult<MySupportListResponse> mySupportList(UserDTO loginUser, MySupportListRequest req) {
        HandlingCode event = HandlingCode.MY_SUPPORT_LIST;
        ServerLog.request(event, loginUser, "filter=" + (req == null ? null : req.getFilter()));
        try {
            MySupportListResponse res = supportService.findMySupports(loginUser, req);
            ServerLog.success(event, res.getItems().size() + "건, 합계 금액=" + res.getTotalAmount());
            return HandlerResult.ok(event, res);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }

    /** CANCEL_SUPPORT - 리워드 신청 취소 */
    public HandlerResult<CancelSupportResponse> cancelSupport(UserDTO loginUser, CancelSupportRequest req) {
        HandlingCode event = HandlingCode.CANCEL_SUPPORT;
        ServerLog.request(event, loginUser, req == null ? "" : "supportId=" + req.getSupportId());
        try {
            CancelSupportResponse res = supportService.cancel(loginUser, req);
            ServerLog.success(event, "supportId=" + res.getSupportId() + ", 환불 금액=" + res.getRefundAmount()
                    + ", 남은 수량=" + res.getRemainQty());
            return HandlerResult.ok(event, res);
        } catch (Exception e) {
            return HandlerResult.fail(event, ErrorHandler.handle(event, e));
        }
    }
}
