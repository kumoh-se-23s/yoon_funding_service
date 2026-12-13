package server.network;

import server.util.ServerLog;

import java.io.IOException;
import java.net.*;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * TCP 서버 : 대기 소켓(ServerSocket)은 메인 스레드가 맡고,
 * 접속한 클라이언트마다 통신 소켓에 스레드 하나를 붙인다. (강의 "멀티 쓰레드 서버")
 */
public class FundingServer {

    private final int port;
    private final RequestDispatcher dispatcher;
    private final SessionRegistry registry = new SessionRegistry();
    private final AtomicInteger sessionSeq = new AtomicInteger();

    public FundingServer(int port, RequestDispatcher dispatcher) {
        this.port = port;
        this.dispatcher = dispatcher;
    }

    public void start() throws IOException {
        try (ServerSocket listenSocket = new ServerSocket()) {
            listenSocket.setReuseAddress(true);   // 서버를 바로 다시 켤 때 "Address already in use" 방지
            listenSocket.bind(new InetSocketAddress(port));   // 모든 네트워크 카드(0.0.0.0)에서 접속을 받음
            ServerLog.network("서버 시작 : 포트 " + port + " 에서 클라이언트 접속 대기");
            printMyAddresses();

            while (true) {
                Socket commSocket = listenSocket.accept();   // 새 클라이언트가 올 때까지 대기
                commSocket.setTcpNoDelay(true);             // 작은 요청/응답을 바로 전송 (Nagle 끔)
                commSocket.setKeepAlive(true);              // 오래 조용한 연결이 끊겼는지 운영체제가 확인

                int no = sessionSeq.incrementAndGet();
                Thread worker = new Thread(new ClientSession(commSocket, dispatcher, registry, no), "client-" + no);
                worker.start();
            }
        }
    }

    /** 다른 컴퓨터에서 접속할 때 쓸 서버 IP 출력 */
    private void printMyAddresses() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address) {
                        ServerLog.network("다른 컴퓨터에서 접속할 주소 → " + addr.getHostAddress() + ":" + port
                                + " (" + ni.getDisplayName() + ")");
                    }
                }
            }
        } catch (SocketException e) {
            ServerLog.network("서버 IP 확인 실패 : " + e.getMessage());
        }
    }
}
