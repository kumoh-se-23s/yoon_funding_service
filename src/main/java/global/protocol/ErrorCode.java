package global.protocol;


public enum ErrorCode {

    // 사용자(권한)
    // 로그인 정보가 없거나 DB에 존재하지 않는 사용자
    USER_NOT_FOUND(4001, "존재하지 않는 사용자입니다."),
    // userType 오류: supporter 전용 기능 (리워드 신청/취소, 후원 내역, 리뷰 등록, 좋아요)
    ONLY_SUPPORTER(4002, "서포터만 이용할 수 있는 기능입니다."),
    // userType 오류: maker 전용 기능 (리뷰 조회), 또는 본인 프로젝트가 아님
    ONLY_MAKER(4003, "해당 프로젝트의 메이커만 이용할 수 있는 기능입니다."),

    // 입력값
    // 필수값 누락/범위 오류 (배송정보 누락, 수량 1 미만, 별점 1~5 밖, 리뷰 내용 없음 등) 3
    INVALID_INPUT(4101, "입력값이 올바르지 않습니다."),

    // 프로젝트
    PROJECT_NOT_FOUND(4201, "존재하지 않는 프로젝트입니다."),
    // 승인되지 않은 프로젝트 (심사중/미승인)
    PROJECT_NOT_APPROVED(4202, "승인되지 않은 프로젝트입니다."),
    // 진행 중이 아닌 프로젝트 (준비중/마감) - 신청·취소 불가
    PROJECT_NOT_ONGOING(4203, "진행 중인 프로젝트가 아닙니다."),
    // 마감되지 않은 프로젝트 - 리뷰 조회 불가
    PROJECT_NOT_CLOSED(4204, "마감된 프로젝트가 아닙니다."),
    // 펀딩에 성공하지 않은 프로젝트 - 리뷰 등록 불가
    PROJECT_NOT_SUCCESS(4205, "펀딩에 성공한 프로젝트만 리뷰를 등록할 수 있습니다."),

    // 리워드
    REWARD_NOT_FOUND(4301, "존재하지 않는 리워드입니다."),
    // 요청한 리워드가 요청한 프로젝트 소속이 아님
    REWARD_NOT_IN_PROJECT(4302, "해당 프로젝트의 리워드가 아닙니다."),
    // 수량 초과 신청 (동시성 제어 결과 포함)
    OUT_OF_STOCK(4303, "리워드 잔여 수량이 부족합니다."),

    // 후원
    // 하나의 프로젝트에는 한종류의 리워드만 신청 가능
    ALREADY_SUPPORTED(4401, "이미 이 프로젝트에 후원 신청한 리워드가 있습니다."),
    // 존재하지 않는 후원 ID, 본인 후원이 아님, 또는 이미 취소된 후원
    SUPPORT_NOT_FOUND(4402, "존재하지 않는 후원 내역입니다."),

    // 리뷰
    //후원 1건당 리뷰는 1개
    ALREADY_REVIEWED(4501, "이미 리뷰를 등록한 후원입니다."),

    // 서버
    DATABASE_ERROR(5001, "서버에서 데이터 처리 중 오류가 발생했습니다."),

    // 프로젝트 등록·리워드 관리·심사
    ONLY_ADMIN(4004, "관리자만 이용할 수 있습니다."),
    INVALID_IMAGE(4102, "PNG 또는 JPEG 이미지를 확인해 주세요."),
    INVALID_PROJECT_STATE(4206, "현재 프로젝트 상태에서는 처리할 수 없습니다."),
    REVIEW_IN_PROGRESS(4207, "이미 심사가 진행 중입니다."),
    REWARD_REQUIRED(4208, "심사 신청 전에 리워드를 등록해 주세요."),
    APPROVAL_NOT_FOUND(4209, "심사 신청 이력을 찾을 수 없습니다."),
    IMAGE_NOT_FOUND(4103, "등록된 사진이 없습니다."),

    // 회원 (회원가입 / 로그인 / 개인정보 수정)
    // 로그인하지 않은 연결이 로그인 전용 기능을 요청
    LOGIN_REQUIRED(4005, "로그인이 필요합니다."),
    // 아이디가 없거나 비밀번호 불일치 (어느 쪽이 틀렸는지는 알려주지 않음)
    LOGIN_FAILED(4006, "아이디 또는 비밀번호가 올바르지 않습니다."),
    // 같은 계정이 다른 연결에서 이미 로그인 중
    ALREADY_LOGGED_IN(4007, "이미 다른 곳에서 로그인 중인 계정입니다."),
    // 이 연결이 이미 로그인한 상태에서 회원가입/로그인 요청
    LOGOUT_REQUIRED(4008, "이미 로그인되어 있습니다. 로그아웃 후 이용해 주세요."),
    DUPLICATE_LOGIN_ID(4104, "이미 사용 중인 아이디입니다."),
    DUPLICATE_NICKNAME(4105, "이미 사용 중인 닉네임입니다."),
    DUPLICATE_EMAIL(4106, "이미 사용 중인 이메일입니다."),
    // 비밀번호 변경 시 현재 비밀번호 확인 실패
    WRONG_PASSWORD(4107, "현재 비밀번호가 일치하지 않습니다."),

    // 통신 (프로토콜)
    // 헤더/바디 형식이 프로토콜과 맞지 않음
    BAD_REQUEST(4901, "요청 형식이 올바르지 않습니다."),
    // 서버가 처리할 수 없는 요청 종류 (Group/Code)
    UNSUPPORTED_REQUEST(4902, "지원하지 않는 요청입니다.");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }

    public static ErrorCode fromCode(int code) {
        for (ErrorCode e : values()) {
            if (e.code == code) return e;
        }
        return null;
    }
}
