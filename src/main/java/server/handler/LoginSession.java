package server.handler;

import server.persistence.dto.UserDTO;

/**
 * 클라이언트 연결 하나의 로그인 상태 (세션).
 *
 * 서버는 클라이언트가 보낸 사용자 ID를 믿지 않고, 로그인에 성공했을 때 이 세션에 저장해 둔 사용자로
 * 모든 요청의 권한을 판단한다. (통신 계층의 ClientSession 이 구현)
 */
public interface LoginSession {

    /** 로그인한 사용자. 로그인 전이면 null */
    UserDTO getLoginUser();

    /**
     * 이 연결에 사용자를 로그인시킨다.
     * 같은 계정이 다른 연결에서 이미 로그인 중이면 false (중복 로그인 막기)
     */
    boolean bind(UserDTO user);

    /** 로그아웃 : 이 연결의 로그인 정보를 지운다. (연결은 유지) */
    void unbind();
}
