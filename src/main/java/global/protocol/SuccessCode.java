package global.protocol;

/**
 * 성공 결과 코드 - 서버가 요청을 정상 처리했을 때 응답과 함께 보내는 값.
 * 클라이언트는 이 코드의 message를 그대로 안내 문구로 출력할 수 있다.
 *
 * HandlingCode 와 1:1로 대응한다. ( forEvent(HandlingCode) 로 찾을 수 있다 )
 */
public enum SuccessCode {

    SUPPORT_REWARD_OK(HandlingCode.SUPPORT_REWARD, 2301, "리워드 신청이 완료되었습니다."),
    CANCEL_SUPPORT_OK(HandlingCode.CANCEL_SUPPORT, 2302, "리워드 신청이 취소되었습니다."),
    MY_SUPPORT_LIST_OK(HandlingCode.MY_SUPPORT_LIST, 2303, "후원 내역을 조회했습니다."),
    WRITE_REVIEW_OK(HandlingCode.WRITE_REVIEW, 2311, "리뷰가 등록되었습니다."),
    GET_REVIEW_OK(HandlingCode.GET_REVIEW, 2312, "리뷰를 조회했습니다."),
    TOGGLE_LIKE_OK(HandlingCode.TOGGLE_LIKE, 2321, "좋아요 상태가 변경되었습니다."),
    PROJECT_DETAIL_OK(HandlingCode.PROJECT_DETAIL, 2331, "프로젝트 상세 정보를 조회했습니다.");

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
