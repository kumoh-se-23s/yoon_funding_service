package global.network;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 요청 하나 / 응답 하나 = 메시지 여러 개(More Message 로 이어짐)를 한꺼번에 보내고 받는다.
 */
public final class MessageIO {

    private MessageIO() {}

    /** 메시지들을 순서대로 보내고 flush (마지막 메시지만 More Message = 0) */
    public static void send(DataOutputStream out, List<Message> messages) throws IOException {
        for (Message m : messages) {
            m.writeTo(out);
        }
        out.flush();
    }

    /**
     * More Message = 0 인 메시지가 올 때까지 읽는다.
     * 이어지는 메시지들은 Type / Group / Code 가 첫 메시지와 같아야 한다.
     */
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
