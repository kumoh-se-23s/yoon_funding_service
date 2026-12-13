package global.network;

import global.protocol.HandlingCode;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import static global.network.Protocol.*;

/**
 * 요청 종류(HandlingCode) ↔ 프로토콜 헤더의 Group(4bit) + Code(1Byte) 변환표.
 *
 * 프로토콜 포멧 문서의 Code 표를 그대로 따르고, 표에 없는 요청은 같은 규칙(조회 0x2_, 등록 0x3_, 수정 0x4_ ...)으로 번호를 이어 붙였다.
 *
 *  Group(sign 0x1)      회원가입 0x11, 로그인 0x12, 로그아웃 0x13
 *  Group(my info 0x2)   개인정보 보기 0x21, 개인정보 수정 0x41
 *  Group(project 0x3)   상세보기 0x22, 이미지 조회 0x23, 등록 0x31, 수정 0x41, 심사 신청 0xA1
 *                       (추가) 내 프로젝트 목록 0x25, 대표 이미지 조회 0x26, 펀딩 일정 등록 0x32, 대표 이미지 교체 0x42
 *                       (예약) 기본보기 0x21, 프로젝트별 펀딩 현황 0x24 → 담당자 핸들러가 생기면 여기에 추가
 *  Group(reward 0x4)    상세조회 0x22, 이미지 조회 0x23, 등록 0x31, 수정 0x41, 삭제 0x51
 *  Group(support 0x5)   조회 0x21, 등록(신청) 0x31, 취소 0xB1
 *  Group(review 0x6)    조회 0x21, 등록 0x31
 *  Group(interest 0x7)  등록 0x31 (좋아요 토글 : 이미 눌렀으면 서버가 취소로 처리)
 *  Group(screen 0x8)    (추가) 심사 대기 목록 0x21, 최근 심사 결과 0x22 / 승인 0xA2, 거절 0xA3
 */
public final class MessageCode {

    private MessageCode() {}

    private static final Map<HandlingCode, Integer> TO_WIRE = new EnumMap<>(HandlingCode.class);
    private static final Map<Integer, HandlingCode> FROM_WIRE = new HashMap<>();

    static {
        // sign
        put(HandlingCode.SIGN_UP, GROUP_SIGN, 0x11);
        put(HandlingCode.LOGIN, GROUP_SIGN, 0x12);
        put(HandlingCode.LOGOUT, GROUP_SIGN, 0x13);
        // my information
        put(HandlingCode.MY_INFO, GROUP_MY_INFO, 0x21);
        put(HandlingCode.UPDATE_PROFILE, GROUP_MY_INFO, 0x41);
        // project
        put(HandlingCode.PROJECT_DETAIL, GROUP_PROJECT, 0x22);
        put(HandlingCode.GET_PROJECT_IMAGE, GROUP_PROJECT, 0x23);
        put(HandlingCode.FIND_BY_MAKER, GROUP_PROJECT, 0x25);
        put(HandlingCode.GET_THUMBNAIL, GROUP_PROJECT, 0x26);
        put(HandlingCode.REGISTER_PROJECT, GROUP_PROJECT, 0x31);
        put(HandlingCode.REGISTER_SCHEDULE, GROUP_PROJECT, 0x32);
        put(HandlingCode.UPDATE_PROJECT, GROUP_PROJECT, 0x41);
        put(HandlingCode.REPLACE_THUMBNAIL, GROUP_PROJECT, 0x42);
        put(HandlingCode.SUBMIT_FOR_REVIEW, GROUP_PROJECT, 0xA1);
        // project 심사 (screen)
        put(HandlingCode.PENDING_PROJECTS, GROUP_SCREEN, 0x21);
        put(HandlingCode.FIND_LATEST_REVIEW, GROUP_SCREEN, 0x22);
        put(HandlingCode.APPROVE_PROJECT, GROUP_SCREEN, 0xA2);
        put(HandlingCode.REJECT_PROJECT, GROUP_SCREEN, 0xA3);
        // reward
        put(HandlingCode.LIST_REWARDS, GROUP_REWARD, 0x22);
        put(HandlingCode.GET_REWARD_IMAGE, GROUP_REWARD, 0x23);
        put(HandlingCode.REGISTER_REWARD, GROUP_REWARD, 0x31);
        put(HandlingCode.UPDATE_REWARD, GROUP_REWARD, 0x41);
        put(HandlingCode.DELETE_REWARD, GROUP_REWARD, 0x51);
        // support
        put(HandlingCode.MY_SUPPORT_LIST, GROUP_SUPPORT, 0x21);
        put(HandlingCode.SUPPORT_REWARD, GROUP_SUPPORT, 0x31);
        put(HandlingCode.CANCEL_SUPPORT, GROUP_SUPPORT, 0xB1);
        // review & 별점
        put(HandlingCode.GET_REVIEW, GROUP_REVIEW, 0x21);
        put(HandlingCode.WRITE_REVIEW, GROUP_REVIEW, 0x31);
        // interest (좋아요)
        put(HandlingCode.TOGGLE_LIKE, GROUP_INTEREST, 0x31);
    }

    private static void put(HandlingCode event, int group, int code) {
        int key = (group << 8) | code;
        if (FROM_WIRE.containsKey(key)) {
            throw new IllegalStateException("Group/Code 중복: " + event + " / " + FROM_WIRE.get(key));
        }
        TO_WIRE.put(event, key);
        FROM_WIRE.put(key, event);
    }

    /** 이 요청 종류를 통신으로 보낼 수 있는지 (변환표에 있는지) */
    public static boolean isMapped(HandlingCode event) {
        return TO_WIRE.containsKey(event);
    }

    public static int groupOf(HandlingCode event) {
        return wire(event) >> 8;
    }

    public static int codeOf(HandlingCode event) {
        return wire(event) & 0xFF;
    }

    /** 헤더의 Group/Code 로 요청 종류를 찾는다. 없으면 null */
    public static HandlingCode eventOf(int group, int code) {
        return FROM_WIRE.get((group << 8) | code);
    }

    private static int wire(HandlingCode event) {
        Integer key = TO_WIRE.get(event);
        if (key == null) {
            throw new IllegalArgumentException("통신 코드(Group/Code)가 정해지지 않은 요청: " + event);
        }
        return key;
    }

    /** 로그 출력용 "Group 0x1 / Code 0x12" */
    public static String describe(int group, int code) {
        return String.format("Group 0x%X / Code 0x%02X", group, code);
    }
}
