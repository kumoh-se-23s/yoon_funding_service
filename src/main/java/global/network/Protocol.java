package global.network;

// 프로토콜 포멧 문서에 있는 값들 모아둔 곳
// 고정 헤더 4B : More(4bit) BlockCount(4bit) | SubHeads Length(1B) | Type(4bit) Group(4bit) | Code(1B)
// 그 뒤로 블록마다 SubHeads(데이터 길이들) -> 데이터들 순서
public final class Protocol {
    private Protocol() {}

    public static final int DEFAULT_PORT = 5000;

    public static final int FIXED_HEADER_SIZE = 4;

    // More Message
    public static final int MORE_NONE = 0x0;
    public static final int MORE_EXIST = 0x1;

    // Type
    public static final int TYPE_REQUEST = 0x1;
    public static final int TYPE_RESPONSE = 0x2;
    public static final int TYPE_RESULT = 0x3;

    // Group
    public static final int GROUP_RESULT = 0x0;
    public static final int GROUP_SIGN = 0x1;
    public static final int GROUP_MY_INFO = 0x2;
    public static final int GROUP_PROJECT = 0x3;
    public static final int GROUP_REWARD = 0x4;
    public static final int GROUP_SUPPORT = 0x5;
    public static final int GROUP_REVIEW = 0x6;
    public static final int GROUP_INTEREST = 0x7;
    public static final int GROUP_SCREEN = 0x8;

    // Group이 result일 때 Code
    public static final int CODE_SUCCESS = 0x01;
    public static final int CODE_FAIL = 0x02;

    public static final int MAX_BLOCK_COUNT = 0x0F; // 4bit라 15개까지
    public static final int MAX_SUBHEADS_LENGTH = 0xFF; // 1B라 255까지

    // 데이터 길이 하나 = 4B (int) -> 이미지도 길이 그대로 담을 수 있음
    public static final int SUBHEAD_SIZE = 4;
    public static final int MAX_FIELDS_PER_BLOCK = MAX_SUBHEADS_LENGTH / SUBHEAD_SIZE; // 63개
    public static final int NULL_LENGTH = -1; // 0xFFFFFFFF -> 값 없음(null)

    // 길이가 이상하게 크게 오면 메모리 터지니까 막아두기 (DB 이미지 최대가 16MB)
    public static final int MAX_FIELD_LENGTH = 64 * 1024 * 1024;
    public static final int MAX_MESSAGES_PER_EXCHANGE = 100_000;

    public static String typeName(int type) {
        return switch (type) {
            case TYPE_REQUEST -> "요청";
            case TYPE_RESPONSE -> "응답";
            case TYPE_RESULT -> "결과";
            default -> "알 수 없음(" + type + ")";
        };
    }
}
