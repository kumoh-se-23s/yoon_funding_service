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

        Message.Header first;
        try {
            first = Message.readHeader(in);
        } catch (EOFException e) {
            throw new IOException("서버가 연결을 닫았습니다.", e);
        }

        // 결과(0x3) 메시지면 ErrorCode, 응답(0x2)이면 요청한 DTO 기준으로 나머지 읽음
        if (first.type() == Protocol.TYPE_RESULT && first.group() == Protocol.GROUP_RESULT) {
            ResultBody body = (ResultBody) MessageIO.receive(in, first, ResultBody.class).body();
            if (first.code() == Protocol.CODE_FAIL) {
                ErrorCode error = (body == null) ? null : ErrorCode.fromCode(body.errorCode());
                return Response.fail(event, error == null ? ErrorCode.DATABASE_ERROR : error);
            }
            return Response.ok(event, null);
        }

        if (first.type() == Protocol.TYPE_RESPONSE && first.group() == group && first.code() == code) {
            return Response.ok(event, responseType.cast(MessageIO.receive(in, first, responseType).body()));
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
