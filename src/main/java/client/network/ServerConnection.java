package client.network;

import global.network.*;
import global.protocol.ErrorCode;
import global.protocol.HandlingCode;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.List;

// 서버랑 연결 하나 -> 요청 보내고 응답 받기
public class ServerConnection implements Closeable {
    private static final int CONNECT_TIMEOUT_MS = 5_000;

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final String address;

    public ServerConnection(String host, int port) throws IOException {
        this.socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
        socket.setTcpNoDelay(true);
        this.in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        this.out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        this.address = host + ":" + port;
    }

    public String getAddress() {
        return address;
    }

    // 요청 하나 보내고 응답 올 때까지 기다림
    // 응답(0x2)이면 DTO로, 결과-실패(0x3)면 ErrorCode로 바꿔서 돌려줌
    public synchronized <T> Response<T> request(HandlingCode event, Object requestDto, Class<T> responseType)
            throws IOException {
        int group = MessageCode.groupOf(event);
        int code = MessageCode.codeOf(event);

        MessageIO.send(out, DtoCodec.encode(Protocol.TYPE_REQUEST, group, code, requestDto));

        List<Message> response;
        try {
            response = MessageIO.receive(in);
        } catch (EOFException e) {
            throw new IOException("서버가 연결을 닫았습니다.", e);
        }
        Message first = response.get(0);

        if (first.getType() == Protocol.TYPE_RESULT && first.getGroup() == Protocol.GROUP_RESULT) {
            if (first.getCode() == Protocol.CODE_FAIL) {
                ResultBody body = DtoCodec.decode(response, ResultBody.class);
                ErrorCode error = (body == null) ? null : ErrorCode.fromCode(body.errorCode());
                return Response.fail(event, error == null ? ErrorCode.DATABASE_ERROR : error);
            }
            return Response.ok(event, null);
        }

        if (first.getType() == Protocol.TYPE_RESPONSE && first.getGroup() == group && first.getCode() == code) {
            return Response.ok(event, DtoCodec.decode(response, responseType));
        }
        throw new ProtocolException("요청과 맞지 않는 응답: " + first);
    }

    // 정상 종료 : shutdownOutput(FIN) -> 서버가 닫을 때까지(EOF) 읽기 -> close
    @Override
    public void close() {
        try {
            if (!socket.isClosed()) {
                socket.shutdownOutput();
                socket.setSoTimeout(2_000);
                while (in.read() != -1) {
                }
            }
        } catch (SocketTimeoutException e) {
            // 서버가 2초 안에 안 닫으면 그냥 닫음
        } catch (IOException e) {
            // 이미 끊긴 상태면 할 거 없음
        } finally {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
