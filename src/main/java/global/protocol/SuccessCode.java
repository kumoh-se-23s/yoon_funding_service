package global.protocol;

/**
 * 성공 결과 코드 - 서버가 요청을 정상 처리했을 때 응답과 함께 보내는 값.
 * 클라이언트는 이 코드의 message를 그대로 안내 문구로 출력할 수 있다.
 *
 * HandlingCode 와 1:1로 대응한다. ( forEvent(HandlingCode) 로 찾을 수 있다 )
 */
public enum SuccessCode {

    SIGN_UP_OK(HandlingCode.SIGN_UP, 2101, "회원가입이 완료되었습니다."),
    LOGIN_OK(HandlingCode.LOGIN, 2102, "로그인했습니다."),
    LOGOUT_OK(HandlingCode.LOGOUT, 2103, "로그아웃했습니다."),
    MY_INFO_OK(HandlingCode.MY_INFO, 2111, "개인정보를 조회했습니다."),
    UPDATE_PROFILE_OK(HandlingCode.UPDATE_PROFILE, 2112, "개인정보를 수정했습니다."),

    SUPPORT_REWARD_OK(HandlingCode.SUPPORT_REWARD, 2301, "리워드 신청이 완료되었습니다."),
    CANCEL_SUPPORT_OK(HandlingCode.CANCEL_SUPPORT, 2302, "리워드 신청이 취소되었습니다."),
    MY_SUPPORT_LIST_OK(HandlingCode.MY_SUPPORT_LIST, 2303, "후원 내역을 조회했습니다."),
    WRITE_REVIEW_OK(HandlingCode.WRITE_REVIEW, 2311, "리뷰가 등록되었습니다."),
    GET_REVIEW_OK(HandlingCode.GET_REVIEW, 2312, "리뷰를 조회했습니다."),
    TOGGLE_LIKE_OK(HandlingCode.TOGGLE_LIKE, 2321, "좋아요 상태가 변경되었습니다."),
    PROJECT_DETAIL_OK(HandlingCode.PROJECT_DETAIL, 2331, "프로젝트 상세 정보를 조회했습니다."),

    REGISTER_PROJECT_OK(HandlingCode.REGISTER_PROJECT, 2201, "프로젝트를 등록했습니다."),
    UPDATE_PROJECT_OK(HandlingCode.UPDATE_PROJECT, 2202, "프로젝트 정보를 수정했습니다."),
    REPLACE_THUMBNAIL_OK(HandlingCode.REPLACE_THUMBNAIL, 2203, "대표 이미지를 교체했습니다."),
    REGISTER_SCHEDULE_OK(HandlingCode.REGISTER_SCHEDULE, 2204, "결제·배송 일정을 등록했습니다."),
    FIND_BY_MAKER_OK(HandlingCode.FIND_BY_MAKER, 2205, "내 프로젝트 목록을 조회했습니다."),
    GET_THUMBNAIL_OK(HandlingCode.GET_THUMBNAIL, 2206, "대표 이미지를 조회했습니다."),
    REGISTER_REWARD_OK(HandlingCode.REGISTER_REWARD, 2211, "리워드를 등록했습니다."),
    UPDATE_REWARD_OK(HandlingCode.UPDATE_REWARD, 2212, "리워드를 수정했습니다."),
    DELETE_REWARD_OK(HandlingCode.DELETE_REWARD, 2213, "리워드를 삭제했습니다."),
    LIST_REWARDS_OK(HandlingCode.LIST_REWARDS, 2214, "리워드 목록을 조회했습니다."),
    SUBMIT_FOR_REVIEW_OK(HandlingCode.SUBMIT_FOR_REVIEW, 2221, "프로젝트 심사를 신청했습니다."),
    FIND_LATEST_REVIEW_OK(HandlingCode.FIND_LATEST_REVIEW, 2222, "최근 심사 결과를 조회했습니다."),
    PENDING_PROJECTS_OK(HandlingCode.PENDING_PROJECTS, 2223, "심사 대기 목록을 조회했습니다."),
    APPROVE_PROJECT_OK(HandlingCode.APPROVE_PROJECT, 2224, "프로젝트를 승인했습니다."),
    REJECT_PROJECT_OK(HandlingCode.REJECT_PROJECT, 2225, "프로젝트를 거절했습니다."),

    GET_REWARD_IMAGE_OK(HandlingCode.GET_REWARD_IMAGE, 2332, "리워드 사진을 조회했습니다."),
    GET_PROJECT_IMAGE_OK(HandlingCode.GET_PROJECT_IMAGE, 2333, "프로젝트 대표 사진을 조회했습니다."),
    PROJECT_LIST_OK(HandlingCode.PROJECT_LIST, 2334, "프로젝트 목록을 조회했습니다."),
    FUNDING_STATUS_OK(HandlingCode.FUNDING_STATUS, 2335, "프로젝트 펀딩 현황을 조회했습니다."),
    ALL_FUNDING_STATUS_OK(HandlingCode.ALL_FUNDING_STATUS, 2226, "전체 프로젝트 펀딩 현황을 조회했습니다.");

    private final HandlingCode event;
    private final int code;
    private final String message;

    SuccessCode(HandlingCode event, int code, String message) {
        this.event = event;
        this.code = code;
        this.message = message;
    }

    public HandlingCode getEvent() { return event; }
    public int getCode() { return code; }
    public String getMessage() { return message; }

    // 요청 종류에 대응하는 성공 코드를 찾는다.
    public static SuccessCode forEvent(HandlingCode event) {
        for (SuccessCode s : values()) {
            if (s.event == event) return s;
        }
        throw new IllegalArgumentException("성공 코드가 정의되지 않은 이벤트: " + event);
    }

    public static SuccessCode fromCode(int code) {
        for (SuccessCode s : values()) {
            if (s.code == code) return s;
        }
        return null;
    }
}
