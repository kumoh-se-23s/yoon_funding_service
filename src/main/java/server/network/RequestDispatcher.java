package server.network;

import global.network.*;
import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import server.error.ErrorHandler;
import server.handler.HandlerResult;
import server.handler.LoginSession;
import server.util.ServerLog;

import java.io.DataInputStream;
import java.io.IOException;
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

    // 처리 결과 : 받은 메시지(로그용), 보낼 메시지, 연결 끊어야 하는지
    public record Dispatched(List<Message> request, List<Message> response, boolean close) {}

    // 헤더 보고 요청 DTO 정함 -> 그 DTO 기준으로 나머지 읽기 -> 로그인 확인 -> 핸들러
    // 어떤 요청인지 모르면 SubHeads를 어떻게 나눌지도 몰라서 바디를 못 건너뜀 -> 실패 보내고 연결 끊음
    public Dispatched dispatch(LoginSession session, Message.Header first, DataInputStream in) throws IOException {
        if (first.type() != Protocol.TYPE_REQUEST) {
            ServerLog.fail(null, ErrorCode.BAD_REQUEST, "요청(Type 0x1)이 아닌 메시지: " + first);
            return new Dispatched(null, fail(ErrorCode.BAD_REQUEST), true);
        }

        HandlingCode event = MessageCode.eventOf(first.group(), first.code());
        Entry entry = (event == null) ? null : routes.get(event);
        if (entry == null) {
            ServerLog.fail(event, ErrorCode.UNSUPPORTED_REQUEST,
                    MessageCode.describe(first.group(), first.code()) + " 를 처리할 핸들러가 없음");
            return new Dispatched(null, fail(ErrorCode.UNSUPPORTED_REQUEST), true);
        }
        ServerLog.network("요청 종류 : " + event.getEventName() + " (" + MessageCode.describe(first.group(), first.code()) + ")");

        DtoCodec.Received received;
        try {
            received = MessageIO.receive(in, first, entry.requestType());
        } catch (ProtocolException e) {
            ServerLog.fail(event, ErrorCode.BAD_REQUEST, entry.requestType().getSimpleName() + " 복원 실패: " + e.getMessage());
            return new Dispatched(null, fail(ErrorCode.BAD_REQUEST), true);
        }
        List<Message> request = received.messages();

        // 바디까지 다 읽은 다음에 거절해야 다음 요청을 제대로 읽을 수 있음
        if (entry.loginRequired() && session.getLoginUser() == null) {
            ServerLog.fail(event, ErrorCode.LOGIN_REQUIRED, "로그인하지 않은 연결");
            return new Dispatched(request, fail(ErrorCode.LOGIN_REQUIRED), false);
        }

        HandlerResult<?> result;
        try {
            result = entry.route().handle(session, received.body());
        } catch (RuntimeException e) {
            return new Dispatched(request, fail(ErrorHandler.handle(event, e)), false);
        }

        if (!result.isSuccess()) {
            return new Dispatched(request, fail(result.getErrorCode()), false);
        }
        try {
            return new Dispatched(request,
                    DtoCodec.encode(Protocol.TYPE_RESPONSE, first.group(), first.code(), result.getBody()), false);
        } catch (ProtocolException e) {
            ServerLog.fail(event, ErrorCode.DATABASE_ERROR, "응답 메시지 변환 실패: " + e.getMessage());
            return new Dispatched(request, fail(ErrorCode.DATABASE_ERROR), false);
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
