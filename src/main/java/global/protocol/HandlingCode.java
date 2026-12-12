package global.protocol;

/**
 * 요청 종류(이벤트) 코드 - 클라이언트와 서버가 "어떤 요청인가"를 구분할 때 쓰는 값.
 *
 * 각 항목: (코드, 이벤트 이름, 요청 DTO, 성공 응답 DTO, 사용 가능한 사용자 유형)
 */
public enum HandlingCode {

    //리워드 신청 - 요청: SupportRewardRequest / 응답: SupportRewardResponse (supporter)
    SUPPORT_REWARD(301, "리워드 신청"),

    //리워드 신청 취소 - 요청: CancelSupportRequest / 응답: CancelSupportResponse (supporter)
    CANCEL_SUPPORT(302, "리워드 취소"),

    // 후원 내역 조회(마이페이지) - 요청: MySupportListRequest / 응답: MySupportListResponse (supporter)
    MY_SUPPORT_LIST(303, "후원 내역 조회"),

    // 리뷰/별점 등록 - 요청: WriteReviewRequest / 응답: WriteReviewResponse (supporter)
    WRITE_REVIEW(311, "리뷰 등록"),

    // 리뷰 조회 - 요청: GetReviewRequest / 응답: GetReviewResponse (maker)
    GET_REVIEW(312, "리뷰 조회"),

    // 좋아요/좋아요 취소(토글) - 요청: ToggleLikeRequest / 응답: ToggleLikeResponse (supporter)
    TOGGLE_LIKE(321, "좋아요 토글"),

    // 프로젝트 상세보기 - 요청: ProjectDetailRequest / 응답: ProjectDetailResponse (모든 유형, 유형별로 내용이 다름) */
    PROJECT_DETAIL(331, "프로젝트 상세보기");

    private final int code;
    private final String eventName;

    HandlingCode(int code, String eventName) {
        this.code = code;
        this.eventName = eventName;
    }

    public int getCode() { return code; }

    // 콘솔 로그와 화면에 표시할 이벤트 이름
    public String getEventName() { return eventName; }

    // 숫자 코드로 enum을 찾는다. 없으면 null. (수신 측에서 사용)
    public static HandlingCode fromCode(int code) {
        for (HandlingCode h : values()) {
            if (h.code == code) return h;
        }
        return null;
    }
}
