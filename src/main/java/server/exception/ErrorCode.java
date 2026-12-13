package server.exception;

/** 서버 내부에서 업무상 거절 사유를 구분한다. 통신용 번호는 사용하지 않는다. */
public enum ErrorCode {
    INVALID_INPUT("입력값이 올바르지 않습니다."),
    FORBIDDEN("해당 작업을 수행할 권한이 없습니다."),
    PROJECT_NOT_FOUND("프로젝트를 찾을 수 없습니다."),
    REWARD_NOT_FOUND("리워드를 찾을 수 없습니다."),
    INVALID_PROJECT_STATE("현재 프로젝트 상태에서는 처리할 수 없습니다."),
    REVIEW_IN_PROGRESS("이미 심사가 진행 중입니다."),
    REWARD_REQUIRED("심사를 신청하려면 리워드가 필요합니다."),
    INVALID_IMAGE("이미지 파일을 확인해 주세요."),
    APPROVAL_NOT_FOUND("심사 신청 이력이 없습니다.");

    private final String message;

    ErrorCode(String message) {
        this.message = message;
    }

    public String getMessage() { return message; }
}
