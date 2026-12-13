package server.network;

import server.util.ServerLog;

import java.io.IOException;
import java.net.*;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

// ServerSocket 열고 접속 받는 곳
// main 스레드는 accept만 하고, 접속 하나당 스레드 하나 만들어서 ClientSession한테 넘김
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
            listenSocket.setReuseAddress(true);
            listenSocket.bind(new InetSocketAddress(port));
            ServerLog.network("서버 시작 : 포트 " + port + " 에서 클라이언트 접속 대기");
            printMyAddresses();

            while (true) {
                Socket commSocket = listenSocket.accept();
                commSocket.setTcpNoDelay(true);
                commSocket.setKeepAlive(true);

                int no = sessionSeq.incrementAndGet();
                Thread worker = new Thread(new ClientSession(commSocket, dispatcher, registry, no), "client-" + no);
                worker.start();
            }
        }
    }

    // 다른 컴퓨터에서 접속할 때 쓸 IP 출력
    private void printMyAddresses() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address) {
                        ServerLog.network("다른 컴퓨터에서 접속할 주소 -> " + addr.getHostAddress() + ":" + port
                                + " (" + ni.getDisplayName() + ")");
                    }
                }
            }
        } catch (SocketException e) {
            ServerLog.network("서버 IP 확인 실패 : " + e.getMessage());
        }
    }
}
