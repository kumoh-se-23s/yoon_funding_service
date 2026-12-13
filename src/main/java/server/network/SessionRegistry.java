package server.network;

import java.util.concurrent.ConcurrentHashMap;

// 지금 로그인 중인 사용자 목록 (userId -> 연결)
// 같은 계정 동시에 두 군데서 로그인 못 하게 막는 용도
public class SessionRegistry {
    private final ConcurrentHashMap<Long, ClientSession> online = new ConcurrentHashMap<>();

    // putIfAbsent임 ->여러 스레드가 동시에 와도 하나만 성공
    public boolean tryBind(long userId, ClientSession session) {
        return online.putIfAbsent(userId, session) == null;
    }

    public void release(long userId, ClientSession session) {
        online.remove(userId, session);
    }

    public int onlineCount() {
        return online.size();
    }
}
