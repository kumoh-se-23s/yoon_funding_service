package global.network;

/**
 * 팀 프로토콜(11.23. 발표, "프로토콜 포멧") 상수 모음.
 *
 * <pre>
 *  고정 헤더 4바이트
 *  ┌──────────────┬─────────────┬──────────────────┬──────────┬───────────┬──────────┐
 *  │ More Message │ Block Count │ SubHeads Length  │ Type     │ Group     │ Code     │
 *  │ 4bit         │ 4bit        │ 1Byte            │ 4bit     │ 4bit      │ 1Byte    │
 *  └──────────────┴─────────────┴──────────────────┴──────────┴───────────┴──────────┘
 *  블록헤더 1 : SubHeads (SubHeads Length 바이트)   ← 블록 1의 각 데이터 길이
 *  블록헤더 2 : SubHeads (SubHeads Length 바이트)
 *  ...                                          (Block Count 개)
 *  바디      : 블록 1 DATA | 블록 2 DATA | ...
 *
 *  헤더 전체 길이 = 고정 4B + Block Count × SubHeads Length
 * </pre>
 *
 * - SubHead 하나는 "데이터 하나의 길이"만 담는다. 이 구현에서는 SubHead 하나를 3바이트로 고정했다.
 *   (이미지처럼 큰 데이터도 담을 수 있게 최대 16MB, 0xFFFFFF 는 값이 없음(null) 표시)
 * - 한 메시지 안의 블록들은 구조(서브헤더 개수와 순서)가 모두 같다.
 * - 보낼 블록이 15개를 넘거나 구조가 다른 블록이 이어지면 More Message = 1 로 다음 메시지를 이어 보낸다.
 */
public final class Protocol {

    private Protocol() {}

    /** 서버 기본 포트 */
    public static final int DEFAULT_PORT = 5000;

    /** 고정 헤더 길이 (바이트) */
    public static final int FIXED_HEADER_SIZE = 4;

    // ---------------- More Message (4bit) ----------------
    public static final int MORE_NONE = 0x0;   // 다음에 올 메시지 없음
    public static final int MORE_EXIST = 0x1;  // 다음에 올 메시지 있음

    // ---------------- Type (4bit) : 전송 유형 ----------------
    public static final int TYPE_REQUEST = 0x1;   // 요청 (클라이언트 → 서버)
    public static final int TYPE_RESPONSE = 0x2;  // 응답 (서버 → 클라이언트, 요청한 데이터)
    public static final int TYPE_RESULT = 0x3;    // 결과 (서버 → 클라이언트, 성공/실패)

    // ---------------- Group (4bit) : 서비스 단위 ----------------
    public static final int GROUP_RESULT = 0x0;
    public static final int GROUP_SIGN = 0x1;
    public static final int GROUP_MY_INFO = 0x2;
    public static final int GROUP_PROJECT = 0x3;
    public static final int GROUP_REWARD = 0x4;
    public static final int GROUP_SUPPORT = 0x5;
    public static final int GROUP_REVIEW = 0x6;
    public static final int GROUP_INTEREST = 0x7;
    public static final int GROUP_SCREEN = 0x8;   // 프로젝트 심사

    // ---------------- Code (1Byte) : Group(result) 일 때 ----------------
    public static final int CODE_SUCCESS = 0x01;
    public static final int CODE_FAIL = 0x02;

    // ---------------- 블록 / 서브헤더 제한 ----------------
    /** Block Count 는 4bit → 한 메시지에 최대 15개 블록 */
    public static final int MAX_BLOCK_COUNT = 0x0F;
    /** SubHeads Length 는 1Byte → 한 블록의 서브헤더 총 길이 최대 255바이트 */
    public static final int MAX_SUBHEADS_LENGTH = 0xFF;
    /** SubHead 하나(데이터 하나의 길이)의 크기 */
    public static final int SUBHEAD_SIZE = 3;
    /** 한 블록에 담을 수 있는 데이터 개수 (255 / 3) */
    public static final int MAX_FIELDS_PER_BLOCK = MAX_SUBHEADS_LENGTH / SUBHEAD_SIZE;
    /** SubHead 값이 이 값이면 "값 없음(null)" */
    public static final int NULL_LENGTH = 0xFFFFFF;
    /** 데이터 하나의 최대 길이 (약 16MB) */
    public static final int MAX_FIELD_LENGTH = NULL_LENGTH - 1;
    /** 하나의 요청/응답을 이루는 메시지 수 상한 (잘못된 상대가 끝없이 보내는 것 방지) */
    public static final int MAX_MESSAGES_PER_EXCHANGE = 100_000;

    // ---------------- 디버깅 출력용 ----------------
    public static String typeName(int type) {
        return switch (type) {
            case TYPE_REQUEST -> "요청";
            case TYPE_RESPONSE -> "응답";
            case TYPE_RESULT -> "결과";
            default -> "알 수 없음(" + type + ")";
        };
    }
}
