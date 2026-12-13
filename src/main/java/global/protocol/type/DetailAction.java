package global.protocol.type;

import global.protocol.HandlingCode;

/**
 * 프로젝트 상세보기 화면에서 다음에 할 수 있는 동작.
 * 서버가 로그인 유저 유형과 프로젝트 상태를 보고 ProjectDetailResponse.availableActions 에 담아 보내고,
 * 클라이언트는 이 목록대로 메뉴를 만든다. ("돌아가기"는 항상 있으므로 넣지 않는다)
 *
 *  - SUPPORT_REWARD : 서포터 + 진행 중(ongoing) 프로젝트
 *  - TOGGLE_LIKE    : 서포터 (승인된 프로젝트)
 *  - GET_REWARD_IMAGE / GET_PROJECT_IMAGE : 상세보기 권한이 있는 사용자
 *  - GET_REVIEW     : 프로젝트를 만든 메이커 + 마감(성공/실패) 프로젝트
 */
public enum DetailAction {
    SUPPORT_REWARD(HandlingCode.SUPPORT_REWARD, "리워드 신청"),
    TOGGLE_LIKE(HandlingCode.TOGGLE_LIKE, "좋아요 / 좋아요 취소"),
    GET_REVIEW(HandlingCode.GET_REVIEW, "리뷰 보기"),
    GET_REWARD_IMAGE(HandlingCode.GET_REWARD_IMAGE, "리워드 사진 보기"),
    GET_PROJECT_IMAGE(HandlingCode.GET_PROJECT_IMAGE, "프로젝트 대표 사진 보기");

    private final HandlingCode event;
    private final String label;

    DetailAction(HandlingCode event, String label) {
        this.event = event;
        this.label = label;
    }

    public HandlingCode getEvent() {
        return event;
    }

    public String getLabel() {
        return label;
    }
}
