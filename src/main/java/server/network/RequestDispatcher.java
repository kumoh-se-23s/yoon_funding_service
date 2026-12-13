package server.network;

import global.network.*;
import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import server.error.ErrorHandler;
import server.handler.HandlerResult;
import server.handler.LoginSession;
import server.util.ServerLog;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 받은 요청 메시지 → (Group/Code 로) 요청 종류 찾기 → 요청 DTO 복원 → 담당 핸들러 호출 → 응답 메시지.
 *
 * 핸들러는 통신을 모른다. 여기서 바이트(메시지) ↔ DTO 변환과 공통 검사(로그인 여부)를 맡는다.
 *
 * 응답 규칙
 *  - 성공 : Type 0x2(응답), 요청과 같은 Group/Code, 바디 = 응답 DTO
 *  - 실패 : Type 0x3(결과), Group 0x0(result), Code 0x02(실패), 바디 = ResultBody(ErrorCode 번호)
 */
public class RequestDispatcher {

    /** 요청 하나를 처리하는 함수 (세션, 요청 DTO) → 처리 결과 */
    @FunctionalInterface
    public interface Route<Q> {
        HandlerResult<?> handle(LoginSession session, Q request);
    }

    private record Entry(Class<?> requestType, boolean loginRequired, Route<Object> route) {}

    private final Map<HandlingCode, Entry> routes = new EnumMap<>(HandlingCode.class);

    /**
     * 요청 종류 하나를 등록한다.
     * @param loginRequired true 면 로그인하지 않은 연결의 요청은 핸들러까지 가지 않고 LOGIN_REQUIRED 로 거절
     */
    @SuppressWarnings("unchecked")
    public <Q> RequestDispatcher register(HandlingCode event, Class<Q> requestType, boolean loginRequired, Route<Q> route) {
        if (!MessageCode.isMapped(event)) {
            throw new IllegalArgumentException("MessageCode 에 Group/Code 가 없는 요청: " + event);
        }
        routes.put(event, new Entry(requestType, loginRequired, (Route<Object>) route));
        return this;
    }

    public List<Message> dispatch(LoginSession session, List<Message> request) {
        Message first = request.get(0);

        if (first.getType() != Protocol.TYPE_REQUEST) {
            ServerLog.fail(null, ErrorCode.BAD_REQUEST, "요청(Type 0x1)이 아닌 메시지: " + first);
            return fail(ErrorCode.BAD_REQUEST);
        }

        HandlingCode event = MessageCode.eventOf(first.getGroup(), first.getCode());
        Entry entry = (event == null) ? null : routes.get(event);
        if (entry == null) {
            ServerLog.fail(event, ErrorCode.UNSUPPORTED_REQUEST,
                    MessageCode.describe(first.getGroup(), first.getCode()) + " 를 처리할 핸들러가 없음");
            return fail(ErrorCode.UNSUPPORTED_REQUEST);
        }
        ServerLog.network("요청 종류 : " + event.getEventName() + " (" + MessageCode.describe(first.getGroup(), first.getCode()) + ")");

        // 로그인 전용 기능을 로그인 없이 요청 → 핸들러까지 보내지 않는다 (기능 제한)
        if (entry.loginRequired() && session.getLoginUser() == null) {
            ServerLog.fail(event, ErrorCode.LOGIN_REQUIRED, "로그인하지 않은 연결");
            return fail(ErrorCode.LOGIN_REQUIRED);
        }

        Object req;
        try {
            req = DtoCodec.decode(request, entry.requestType());
        } catch (ProtocolException e) {
            ServerLog.fail(event, ErrorCode.BAD_REQUEST, entry.requestType().getSimpleName() + " 복원 실패: " + e.getMessage());
            return fail(ErrorCode.BAD_REQUEST);
        }

        HandlerResult<?> result;
        try {
            result = entry.route().handle(session, req);
        } catch (RuntimeException e) {
            // 핸들러는 보통 예외를 HandlerResult.fail 로 바꿔 주지만, 혹시 새어 나온 예외도 같은 규칙으로 처리
            return fail(ErrorHandler.handle(event, e));
        }

        if (!result.isSuccess()) {
            return fail(result.getErrorCode());
        }
        try {
            return DtoCodec.encode(Protocol.TYPE_RESPONSE, first.getGroup(), first.getCode(), result.getBody());
        } catch (ProtocolException e) {
            ServerLog.fail(event, ErrorCode.DATABASE_ERROR, "응답 메시지 변환 실패: " + e.getMessage());
            return fail(ErrorCode.DATABASE_ERROR);
        }
    }

    /** 실패 결과 메시지 (Type 0x3 / Group 0x0 / Code 0x02 / 바디 = ErrorCode 번호) */
    public static List<Message> fail(ErrorCode code) {
        try {
            return DtoCodec.encode(Protocol.TYPE_RESULT, Protocol.GROUP_RESULT, Protocol.CODE_FAIL,
                    new ResultBody(code.getCode()));
        } catch (ProtocolException e) {
            throw new IllegalStateException(e);   // int 하나라 실패할 수 없음
        }
    }
}
