package server.handler;

import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import global.protocol.SuccessCode;

/**
 * 서버 핸들러의 처리 결과 (성공 응답 DTO 또는 실패 ErrorCode).
 *
 * 통신할때 이 객체를 받아 공통 Response 메시지로 감싸 클라이언트에 보내면 된다.
 *  - 성공: successCode + body(응답 DTO)
 *  - 실패: errorCode (body 는 null)
 *
 * @param <T> 성공 응답 DTO 타입
 */
public final class HandlerResult<T> {

    private final HandlingCode event;
    private final SuccessCode successCode;
    private final ErrorCode errorCode;
    private final T body;

    private HandlerResult(HandlingCode event, SuccessCode successCode, ErrorCode errorCode, T body) {
        this.event = event;
        this.successCode = successCode;
        this.errorCode = errorCode;
        this.body = body;
    }

    public static <T> HandlerResult<T> ok(HandlingCode event, T body) {
        return new HandlerResult<>(event, SuccessCode.forEvent(event), null, body);
    }

    public static <T> HandlerResult<T> fail(HandlingCode event, ErrorCode errorCode) {
        return new HandlerResult<>(event, null, errorCode, null);
    }

    public boolean isSuccess() { return errorCode == null; }
    public HandlingCode getEvent() { return event; }
    public SuccessCode getSuccessCode() { return successCode; }
    public ErrorCode getErrorCode() { return errorCode; }
    public T getBody() { return body; }

    @Override
    public String toString() {
        return isSuccess()
                ? "HandlerResult{" + event + ", " + successCode + ", body=" + body + "}"
                : "HandlerResult{" + event + ", " + errorCode + "}";
    }
}
