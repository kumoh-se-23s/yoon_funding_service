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

/**
 * 클라이언트 한 명과의 연결 (통신 소켓 하나 = 스레드 하나).
 *
 * 1) 요청 메시지 수신 (More Message = 0 이 올 때까지)
 * 2) RequestDispatcher 로 처리
 * 3) 응답 메시지 송신
 * 를 클라이언트가 연결을 끊을 때까지 반복한다.
 *
 * 연결 종료 판별 (강의 "TCP 소켓 종료")
 *  - 정상 종료   : 클라이언트가 close() / shutdownOutput() → 서버 read 가 EOF → 서버도 소켓을 닫는다.
 *  - 비정상 종료 : 클라이언트 프로그램이 강제로 꺼짐 → RST 수신 → SocketException("Connection reset")
 * 어느 쪽이든 마지막에 로그인 정보를 정리해서, 같은 계정으로 다시 로그인할 수 있게 한다.
 */
public class ClientSession implements Runnable, LoginSession {

    private final Socket socket;
    private final RequestDispatcher dispatcher;
    private final SessionRegistry registry;
    private final int sessionNo;

    // 이 연결의 로그인 사용자 (이 스레드만 바꾸지만, 로그 등에서 읽을 수 있게 volatile)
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
                List<Message> request;
                try {
                    request = MessageIO.receive(in);
                } catch (EOFException e) {
                    reason = "정상 종료 (클라이언트가 연결을 닫음, EOF)";
                    break;
                } catch (ProtocolException e) {
                    // 형식이 깨지면 이후 바이트의 경계를 믿을 수 없으므로 실패를 알리고 연결을 닫는다
                    ServerLog.network("프로토콜 오류 : " + e.getMessage());
                    MessageIO.send(out, RequestDispatcher.fail(ErrorCode.BAD_REQUEST));
                    reason = "프로토콜 오류로 연결 종료";
                    break;
                }

                ServerLog.network("수신 ← " + summary(request));
                List<Message> response = dispatcher.dispatch(this, request);
                MessageIO.send(out, response);
                ServerLog.network("송신 → " + summary(response));
            }
        } catch (SocketException e) {
            reason = "비정상 종료 (" + e.getMessage() + ")";
        } catch (IOException e) {
            reason = "통신 오류 (" + e.getClass().getSimpleName() + ": " + e.getMessage() + ")";
        } finally {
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

    // ---------------- LoginSession ----------------

    @Override
    public UserDTO getLoginUser() {
        return loginUser;
    }

    @Override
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

    /** 로그용 메시지 요약 : 첫 메시지 헤더 + 메시지/블록 수 + 바디 크기 */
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
