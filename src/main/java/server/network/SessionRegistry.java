package server.network;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 지금 로그인 중인 계정 목록 (userId → 그 계정이 로그인한 연결).
 *
 * 여러 클라이언트 스레드가 동시에 로그인/로그아웃하므로 ConcurrentHashMap 의 원자적 연산(putIfAbsent, remove)으로
 * "같은 계정이 두 연결에서 동시에 로그인"되는 경우를 막는다.
 */
public class SessionRegistry {

    private final ConcurrentHashMap<Long, ClientSession> online = new ConcurrentHashMap<>();

    /** 아무도 이 계정으로 로그인하지 않았을 때만 등록하고 true */
    public boolean tryBind(long userId, ClientSession session) {
        return online.putIfAbsent(userId, session) == null;
    }

    /** 이 연결이 등록한 경우에만 지운다 */
    public void release(long userId, ClientSession session) {
        online.remove(userId, session);
    }

    public int onlineCount() {
        return online.size();
    }
}
