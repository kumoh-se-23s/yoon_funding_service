package global.network;

import java.io.IOException;

// 헤더나 데이터가 프로토콜 형식이랑 안 맞을 때
public class ProtocolException extends IOException {
    public ProtocolException(String message) {
        super(message);
    }

    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}
