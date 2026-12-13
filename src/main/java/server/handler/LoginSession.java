package server.handler;

import server.persistence.dto.UserDTO;

// 핸들러가 연결(세션)의 로그인 정보 읽고 바꿀 때 쓰는 인터페이스
public interface LoginSession {
    UserDTO getLoginUser();

    boolean bind(UserDTO user);

    void unbind();
}
