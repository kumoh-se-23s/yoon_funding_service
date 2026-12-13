package server.util;

import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import server.persistence.dto.UserDTO;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * 서버 콘솔 로그 - 클라이언트 요청이 서버에서 어떻게 처리되는지 단계별로 보여준다.
 *
 * 출력 예)
 *   [12:30:01.123][pool-1-thread-2] <요청 수신>  : 리워드 신청 (user=5, supporter) rewardId=3, 수량=2
 *   [12:30:01.130][pool-1-thread-2]   -> 리워드 행 잠금(SELECT ... FOR UPDATE) rewardId=3
 *   [12:30:01.140][pool-1-thread-2] <처리 성공>  : 리워드 신청 supportId=21
 *   [12:30:01.141][pool-1-thread-3] <처리 실패>  : 리워드 신청 [4303 OUT_OF_STOCK] 리워드 잔여 수량이 부족합니다.
 *
 * 스레드 이름을 같이 찍어서, 여러 클라이언트가 동시에 요청할 때(동시성 제어 시연) 순서를 확인할 수 있게 했다.
 * 여러 스레드가 섞어 쓰지 않도록 synchronized 로 한 줄씩 출력한다.
 */
public final class ServerLog {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private ServerLog() {}

    // 요청을 받았을 때
    public static void request(HandlingCode event, UserDTO user, String params) {
        String who = (user == null)
                ? "비로그인"
                : "user=" + user.getUserId() + ", " + user.getRole();
        print("<요청 수신>  : " + event.getEventName() + " (" + who + ") " + nvl(params));
    }

    // 처리 중간 단계 (검증, 쿼리 실행 등)
    public static void step(String message) {
        print("  -> " + message);
    }

    // 처리 성공
    public static void success(HandlingCode event, String result) {
        print("<처리 성공>  : " + event.getEventName() + " " + nvl(result));
    }

    // 처리 실패 (ErrorHandler 가 호출)
    public static void fail(HandlingCode event, ErrorCode code, String reason) {
        String name = (event == null) ? "" : event.getEventName() + " ";
        print("<처리 실패>  : " + name + "[" + code.getCode() + " " + code.name() + "] " + nvl(reason));
    }

    // 통신 계층 : 접속/종료, 주고받은 메시지 헤더 요약
    public static void network(String message) {
        print("[통신] " + nvl(message));
    }

    private static synchronized void print(String body) {
        System.out.println("[" + LocalTime.now().format(TIME) + "][" + Thread.currentThread().getName() + "] " + body);
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }
}
