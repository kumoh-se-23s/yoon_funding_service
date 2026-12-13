package server.network;

import global.network.Message;
import global.network.MessageIO;
import global.network.ProtocolException;
import global.protocol.ErrorCode;
import server.handler.LoginSession;
import server.persistence.dto.UserDTO;
import server.util.ServerLog;

import java.io.*;
import java.net.Socket;
import java.net.SocketException;
import java.util.List;

// 클라이언트 연결 하나 담당하는 스레드
// 요청 받기 -> 핸들러 처리 -> 응답 보내기 반복, 끊기면 로그인 정리
public class ClientSession implements Runnable, LoginSession {
    private final Socket socket;
    private final RequestDispatcher dispatcher;
    private final SessionRegistry registry;
    private final int sessionNo;

    // 이 연결에서 로그인한 사용자 (다른 스레드도 읽으니까 volatile)
    private volatile UserDTO loginUser;

    public ClientSession(Socket socket, RequestDispatcher dispatcher, SessionRegistry registry, int sessionNo) {
        this.socket = socket;
        this.dispatcher = dispatcher;
        this.registry = registry;
        this.sessionNo = sessionNo;
    }

    @Override
    public void run() {
        String peer = String.valueOf(socket.getRemoteSocketAddress());
        ServerLog.network("클라이언트 접속 : " + peer + " (세션 #" + sessionNo + ")");
        String reason = "알 수 없음";

        try (socket;
             DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
             DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()))) {
            while (true) {
                Message.Header header;
                try {
                    header = Message.readHeader(in);
                } catch (EOFException e) { // 상대가 close 하면 read에서 EOF -> 정상 종료
                    reason = "정상 종료 (클라이언트가 연결을 닫음, EOF)";
                    break;
                } catch (ProtocolException e) { // 헤더부터 형식이 깨짐 -> 실패 응답 하나 보내고 끊음
                    ServerLog.network("프로토콜 오류 : " + e.getMessage());
                    MessageIO.send(out, RequestDispatcher.fail(ErrorCode.BAD_REQUEST));
                    reason = "프로토콜 오류로 연결 종료";
                    break;
                }

                RequestDispatcher.Dispatched d = dispatcher.dispatch(this, header, in);
                ServerLog.network("수신 <- " + (d.request() == null ? header.toString() : summary(d.request())));
                MessageIO.send(out, d.response());
                ServerLog.network("송신 -> " + summary(d.response()));
                if (d.close()) { // 바디를 못 읽어서 다음 메시지 위치를 모름 -> 끊음
                    reason = "읽을 수 없는 요청이라 연결 종료";
                    break;
                }
            }
        } catch (SocketException e) { // RST (강제 종료, 랜선 뽑힘 등) -> 비정상 종료
            reason = "비정상 종료 (" + e.getMessage() + ")";
        } catch (IOException e) {
            reason = "통신 오류 (" + e.getClass().getSimpleName() + ": " + e.getMessage() + ")";
        } finally {
            // 어떻게 끊기든 로그인 풀어줘야 다시 로그인 가능
            UserDTO user = loginUser;
            if (user != null) {
                registry.release(user.getUserId(), this);
                loginUser = null;
            }
            ServerLog.network("연결 종료 : " + peer + " (세션 #" + sessionNo + ") - " + reason
                    + (user == null ? "" : ", 로그인 정리 userId=" + user.getUserId())
                    + " / 현재 로그인 " + registry.onlineCount() + "명");
        }
    }

    @Override
    public UserDTO getLoginUser() {
        return loginUser;
    }

    @Override
    // 같은 계정이 다른 연결에서 로그인 중이면 false
    public boolean bind(UserDTO user) {
        if (!registry.tryBind(user.getUserId(), this)) {
            return false;
        }
        loginUser = user;
        return true;
    }

    @Override
    public void unbind() {
        UserDTO user = loginUser;
        if (user != null) {
            registry.release(user.getUserId(), this);
            loginUser = null;
        }
    }

    // 로그 출력용 (첫 메시지 헤더 + 메시지/블록 개수 + 바디 크기)
    private static String summary(List<Message> messages) {
        int blocks = 0;
        long bytes = 0;
        for (Message m : messages) {
            blocks += m.getBlocks().size();
            for (List<byte[]> b : m.getBlocks()) {
                for (byte[] d : b) bytes += (d == null ? 0 : d.length);
            }
        }
        return messages.get(0) + " / 메시지 " + messages.size() + "개, 블록 " + blocks + "개, 바디 " + bytes + "B";
    }
}
