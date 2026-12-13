package global.network;

import java.io.IOException;

/** 받은 바이트가 프로토콜 형식에 맞지 않을 때 (헤더 값 범위 오류, 블록 구조 불일치, DTO 변환 실패 등) */
public class ProtocolException extends IOException {

    public ProtocolException(String message) {
        super(message);
    }

    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}
