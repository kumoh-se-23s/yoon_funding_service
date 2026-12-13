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

// 받은 메시지의 Group/Code 보고 맞는 핸들러 불러주는 곳
// 요청 Type 확인 -> 로그인 필요한지 확인 -> DTO 복원 -> 핸들러 -> 응답 메시지로 바꾸기
public class RequestDispatcher {
    @FunctionalInterface
    public interface Route<Q> {
        HandlerResult<?> handle(LoginSession session, Q request);
    }

    private record Entry(Class<?> requestType, boolean loginRequired, Route<Object> route) {}

    private final Map<HandlingCode, Entry> routes = new EnumMap<>(HandlingCode.class);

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

    // 처리 실패 -> Type 결과(0x3), Group 0x0, Code 실패(0x02) + ErrorCode 번호
    public static List<Message> fail(ErrorCode code) {
        try {
            return DtoCodec.encode(Protocol.TYPE_RESULT, Protocol.GROUP_RESULT, Protocol.CODE_FAIL,
                    new ResultBody(code.getCode()));
        } catch (ProtocolException e) {
            throw new IllegalStateException(e);
        }
    }
}
