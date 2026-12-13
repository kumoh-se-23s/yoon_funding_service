package global.protocol;

/**
 * 요청 종류(이벤트) 코드 - 클라이언트와 서버가 "어떤 요청인가"를 구분할 때 쓰는 값.
 *
 * 각 항목: (코드, 이벤트 이름, 요청 DTO, 성공 응답 DTO, 사용 가능한 사용자 유형)
 */
public enum HandlingCode {

    // ---------------- 회원 (sign / my information) ----------------
    // 회원가입 - 요청: SignUpRequest / 응답: SignUpResponse (비로그인)
    SIGN_UP(101, "회원가입"),
    // 로그인 - 요청: LoginRequest / 응답: LoginResponse (비로그인) -> 성공하면 서버가 연결(세션)에 사용자 저장
    LOGIN(102, "로그인"),
    // 로그아웃 - 요청: LogoutRequest / 응답: ResultDTO (모든 유형)
    LOGOUT(103, "로그아웃"),
    // 개인정보 보기 - 요청: MyInfoRequest / 응답: MyInfoResponse (모든 유형)
    MY_INFO(111, "개인정보 보기"),
    // 개인정보 수정 - 요청: UpdateProfileRequest / 응답: MyInfoResponse (모든 유형)
    UPDATE_PROFILE(112, "개인정보 수정"),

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
    PROJECT_DETAIL(331, "프로젝트 상세보기"),

    // 메이커 · RegisterProjectRequest → ProjectRegistrationResultDTO
    REGISTER_PROJECT(201, "프로젝트 등록"),
    // 메이커 · UpdateProjectRequest → ResultDTO
    UPDATE_PROJECT(202, "프로젝트 정보 수정"),
    // 메이커 · ReplaceThumbnailRequest → ResultDTO
    REPLACE_THUMBNAIL(203, "대표 이미지 교체"),
    // 메이커 · RegisterScheduleRequest → ResultDTO
    REGISTER_SCHEDULE(204, "결제·배송 일정 등록"),
    // 메이커 · FindByMakerRequest → FindByMakerResponse
    FIND_BY_MAKER(205, "내 프로젝트 목록 조회"),
    // 메이커 · GetThumbnailRequest → ThumbnailResultDTO
    GET_THUMBNAIL(206, "대표 이미지 조회"),
    // 메이커 · RegisterRewardRequest → RewardRegistrationResultDTO
    REGISTER_REWARD(211, "리워드 등록"),
    // 메이커 · UpdateRewardRequest → ResultDTO
    UPDATE_REWARD(212, "리워드 수정"),
    // 메이커 · DeleteRewardRequest → ResultDTO
    DELETE_REWARD(213, "리워드 삭제"),
    // 메이커 · ListRewardsRequest → ListRewardsResponse
    LIST_REWARDS(214, "내 프로젝트 리워드 목록 조회"),
    // 메이커 · SubmitForReviewRequest → ReviewSubmissionResultDTO
    SUBMIT_FOR_REVIEW(221, "프로젝트 심사 신청"),
    // 메이커 · FindLatestReviewRequest → FindLatestReviewResponse
    FIND_LATEST_REVIEW(222, "최근 심사 결과 조회"),
    // 관리자 · PendingProjectsRequest → PendingProjectsResponse
    PENDING_PROJECTS(223, "심사 대기 목록 조회"),
    // 관리자 · ApproveProjectRequest → ResultDTO
    APPROVE_PROJECT(224, "프로젝트 승인"),
    // 관리자 · RejectProjectRequest → ResultDTO
    REJECT_PROJECT(225, "프로젝트 거절"),

    // 상세보기에서 선택한 사진만 요청 (프로젝트 상세보기와 같은 권한)
    GET_REWARD_IMAGE(332, "리워드 사진 보기"),
    GET_PROJECT_IMAGE(333, "프로젝트 대표 사진 보기"),

    // 프로젝트 기본조회 - 요청: ProjectListRequest / 응답: ProjectListResponse (모든 유형)
    PROJECT_LIST(334, "프로젝트 기본조회"),
    // 프로젝트별 펀딩 현황 - 요청: FundingStatusRequest / 응답: FundingStatusResponse (maker, 본인 프로젝트)
    FUNDING_STATUS(335, "프로젝트 펀딩 현황"),
    // 전체 펀딩 현황 - 요청: AllFundingStatusRequest / 응답: AllFundingStatusResponse (admin)
    ALL_FUNDING_STATUS(226, "전체 펀딩 현황");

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
