package server.service;

import global.protocol.ErrorCode;
import server.domain.UserRole;
import server.error.FundingException;
import server.persistence.dto.UserDTO;
import server.util.ServerLog;

/**
 * 접속한 사용자의 유형(userType)을 검사한다.
 *
 * 서버는 클라이언트가 보낸 유형을 믿지 않고, 로그인 때 서버가 저장해 둔 UserDTO(세션)의 role 로 판단한다.
 * (세션 보관은 통신 담당 팀원의 영역이고, 여기서는 넘겨받은 loginUser 만 검사한다)
 *
 * 기능별 허용 유형
 *  - supporter : 리워드 신청/취소, 후원 내역 조회, 리뷰 등록, 좋아요 토글
 *  - maker     : 리뷰 조회
 *  - 모든 유형  : 프로젝트 상세보기 (유형별로 응답 내용이 다름)
 */
public final class RoleGuard {

    private RoleGuard() {
    }

    // 로그인한 사용자가 있는지 확인하고 유형을 돌려준다.
    public static UserRole requireLogin(UserDTO loginUser) {
        if (loginUser == null || loginUser.getUserId() == null || loginUser.getRole() == null) {
            throw new FundingException(ErrorCode.USER_NOT_FOUND, "로그인 정보 없음");
        }
        try {
            return UserRole.fromDbValue(loginUser.getRole());
        } catch (IllegalArgumentException e) {
            throw new FundingException(ErrorCode.USER_NOT_FOUND, "알 수 없는 role=" + loginUser.getRole());
        }
    }

    // supporter 전용 기능
    public static void requireSupporter(UserDTO loginUser) {
        UserRole role = requireLogin(loginUser);
        if (role != UserRole.SUPPORTER) {
            throw new FundingException(ErrorCode.ONLY_SUPPORTER, "현재 유형=" + loginUser.getRole());
        }
        ServerLog.step("권한 확인 통과: supporter");
    }

    // maker 전용 기능
    public static void requireMaker(UserDTO loginUser) {
        UserRole role = requireLogin(loginUser);
        if (role != UserRole.MAKER) {
            throw new FundingException(ErrorCode.ONLY_MAKER, "현재 유형=" + loginUser.getRole());
        }
        ServerLog.step("권한 확인 통과: maker");
    }
}
