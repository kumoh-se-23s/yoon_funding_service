package server.error;

import global.protocol.ErrorCode;

/**
 * - errorCode : 클라이언트에게 응답으로 보낼 실패 유형 (global.protocol.ErrorCode)
 * - detail    : 서버 콘솔 로그에만 남기는 상세 사유 (예: "rewardId=3 잔여=0, 요청=2")
 *
 */
public class FundingException extends RuntimeException {

    private final ErrorCode errorCode;

    public FundingException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public FundingException(ErrorCode errorCode, String detail) {
        super(errorCode.getMessage() + " (" + detail + ")");
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
