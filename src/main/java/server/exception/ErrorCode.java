package server.exception;

/** 콘솔과 TCP 응답에서 공통으로 사용하는 업무 오류 코드. 번호는 팀 규격 확정 전까지 임시값이다. */
public enum ErrorCode {
    INVALID_INPUT(101, "입력값이 올바르지 않습니다."),
    FORBIDDEN(102, "해당 작업을 수행할 권한이 없습니다."),
    PROJECT_NOT_FOUND(103, "프로젝트를 찾을 수 없습니다."),
    REWARD_NOT_FOUND(104, "리워드를 찾을 수 없습니다."),
    INVALID_PROJECT_STATE(105, "현재 프로젝트 상태에서는 처리할 수 없습니다."),
    REVIEW_IN_PROGRESS(106, "이미 심사가 진행 중입니다."),
    REWARD_REQUIRED(107, "심사를 신청하려면 리워드가 필요합니다."),
    INVALID_IMAGE(108, "이미지 파일을 확인해 주세요."),
    APPROVAL_NOT_FOUND(109, "심사 신청 이력이 없습니다."),
    DATABASE_ERROR(190, "데이터베이스 작업에 실패했습니다.");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }
}
