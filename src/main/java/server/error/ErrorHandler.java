package server.error;

import global.protocol.ErrorCode;
import global.protocol.HandlingCode;
import server.util.ServerLog;

/**
 * 요청 처리 중 발생한 예외를 클라이언트에게 보낼 ErrorCode 로 바꾸는 곳.
 *
 * - FundingException      : 업무 규칙 위반 → 예외에 담긴 ErrorCode 그대로 사용
 * - 그 밖의 모든 예외       : DB 오류(MyBatis PersistenceException 등) 또는 예상하지 못한 오류
 *                           → DATABASE_ERROR 로 감추고, 서버 콘솔에만 원인을 출력
 */
public final class ErrorHandler {

    public static ErrorCode handle(HandlingCode event, Throwable t) {
        if (t instanceof FundingException fe) {
            // 사용자가 고칠 수 있는 오류: 사유만 간단히 출력
            ServerLog.fail(event, fe.getErrorCode(), fe.getMessage());
            return fe.getErrorCode();
        }

        // 서버 오류: 원인 추적을 위해 스택 트레이스까지 서버 콘솔에 출력 (클라이언트에는 숨김)
        ServerLog.fail(event, ErrorCode.DATABASE_ERROR, t.getClass().getSimpleName() + ": " + t.getMessage());
        t.printStackTrace();

        return ErrorCode.DATABASE_ERROR;
    }
}
