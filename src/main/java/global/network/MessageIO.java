package global.network;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

// 요청 하나 / 응답 하나를 메시지 단위로 주고받는 곳
public final class MessageIO {
    private MessageIO() {}

    // 메시지 여러 개 쭉 쓰고 마지막에 flush
    public static void send(DataOutputStream out, List<Message> messages) throws IOException {
        for (Message m : messages) {
            m.writeTo(out);
        }
        out.flush();
    }

    // 헤더 먼저 읽고 -> 그 헤더로 정한 DTO 기준으로 나머지(More Message 이어지는 것까지) 읽음
    public static DtoCodec.Received receive(DataInputStream in, Message.Header first, Class<?> bodyType) throws IOException {
        return DtoCodec.read(in, first, bodyType);
    }
}
