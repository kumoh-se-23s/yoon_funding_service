package global.network;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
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

    // More Message가 0인 메시지 나올 때까지 계속 읽음
    public static List<Message> receive(DataInputStream in) throws IOException {
        List<Message> messages = new ArrayList<>();
        Message first = Message.readFrom(in);
        messages.add(first);
        Message last = first;
        while (last.hasMoreMessage()) {
            if (messages.size() >= Protocol.MAX_MESSAGES_PER_EXCHANGE) {
                throw new ProtocolException("이어지는 메시지가 너무 많습니다.");
            }
            last = Message.readFrom(in);
            if (last.getType() != first.getType() || last.getGroup() != first.getGroup()
                    || last.getCode() != first.getCode()) {
                throw new ProtocolException("이어지는 메시지의 Type/Group/Code 가 다릅니다: " + first + " / " + last);
            }
            messages.add(last);
        }
        return messages;
    }
}
