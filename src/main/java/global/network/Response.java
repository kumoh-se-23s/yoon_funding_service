package global.network;

import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import global.protocol.SuccessCode;

/**
 * 클라이언트가 받은 응답 (성공 : SuccessCode + 응답 DTO / 실패 : ErrorCode).
 * 서버의 HandlerResult 와 같은 모양이라 화면 코드(ResultView 등)를 그대로 쓸 수 있다.
 */
public final class Response<T> {

    private final HandlingCode event;
    private final SuccessCode successCode;
    private final ErrorCode errorCode;
    private final T body;

    private Response(HandlingCode event, SuccessCode successCode, ErrorCode errorCode, T body) {
        this.event = event;
        this.successCode = successCode;
        this.errorCode = errorCode;
        this.body = body;
    }

    public static <T> Response<T> ok(HandlingCode event, T body) {
        return new Response<>(event, SuccessCode.forEvent(event), null, body);
    }

    public static <T> Response<T> fail(HandlingCode event, ErrorCode errorCode) {
        return new Response<>(event, null, errorCode, null);
    }

    public boolean isSuccess() { return errorCode == null; }
    public HandlingCode getEvent() { return event; }
    public SuccessCode getSuccessCode() { return successCode; }
    public ErrorCode getErrorCode() { return errorCode; }
    public T getBody() { return body; }

    @Override
    public String toString() {
        return isSuccess() ? "Response{" + event + ", " + successCode + "}" : "Response{" + event + ", " + errorCode + "}";
    }
}
