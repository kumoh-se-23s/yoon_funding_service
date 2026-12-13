package client.network;

import global.network.*;
import global.protocol.ErrorCode;
import global.protocol.HandlingCode;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.List;

/**
 * 클라이언트 쪽 서버 연결 (소켓 하나).
 *
 * request(요청 종류, 요청 DTO, 응답 DTO 타입) 한 번 = 요청 메시지 보내기 → 응답 메시지 받기.
 * 화면 코드는 바이트·헤더를 몰라도 되고, 서버의 HandlerResult 와 같은 모양인 Response 만 받는다.
 */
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

    /**
     * 요청을 보내고 응답을 받는다. (한 연결에서는 요청 → 응답 순서가 섞이지 않도록 synchronized)
     *
     * @throws IOException 서버와의 연결이 끊긴 경우 (응답 형식이 깨진 경우 ProtocolException)
     */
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

        // 결과(Type 0x3) : 성공/실패
        if (first.getType() == Protocol.TYPE_RESULT && first.getGroup() == Protocol.GROUP_RESULT) {
            if (first.getCode() == Protocol.CODE_FAIL) {
                ResultBody body = DtoCodec.decode(response, ResultBody.class);
                ErrorCode error = (body == null) ? null : ErrorCode.fromCode(body.errorCode());
                return Response.fail(event, error == null ? ErrorCode.DATABASE_ERROR : error);
            }
            return Response.ok(event, null);
        }

        // 응답(Type 0x2) : 요청과 같은 Group/Code + 응답 DTO
        if (first.getType() == Protocol.TYPE_RESPONSE && first.getGroup() == group && first.getCode() == code) {
            return Response.ok(event, DtoCodec.decode(response, responseType));
        }
        throw new ProtocolException("요청과 맞지 않는 응답: " + first);
    }

    /**
     * 정상 종료 (강의 "일반적인 종료")
     *  1) shutdownOutput() : 더 보낼 데이터가 없다고 알림 (FIN) → 서버는 EOF 를 받고 소켓을 닫는다
     *  2) 서버가 닫을 때까지(EOF) 남은 데이터를 읽어서 버림
     *  3) close() 로 자원 반환
     */
    @Override
    public void close() {
        try {
            if (!socket.isClosed()) {
                socket.shutdownOutput();
                socket.setSoTimeout(2_000);
                while (in.read() != -1) {
                    // 서버가 연결을 닫을 때까지 대기
                }
            }
        } catch (SocketTimeoutException e) {
            // 서버가 늦게 닫아도 클라이언트는 종료
        } catch (IOException e) {
            // 이미 끊긴 연결
        } finally {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
