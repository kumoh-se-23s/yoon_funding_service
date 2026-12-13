package global.network;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 프로토콜 메시지 하나 (= 고정 헤더 + 블록헤더들 + 바디).
 *
 * blocks : 블록 목록. 블록 하나는 "데이터 목록"이고, 데이터 하나는 byte[] (null 가능).
 *          한 메시지 안의 블록들은 데이터 개수(서브헤더 구조)가 모두 같아야 한다.
 *
 * 바이트 변환(패킷 직렬화)은 강의 "프로그램 구현 개선 - 패킷 직렬화" 방식을 따른다.
 *  - 4bit 두 개를 1바이트로 합치기 / 나누기 (bitsToByte, byteToBits)
 *  - 고정 길이 헤더를 먼저 읽고, 그 안의 길이 정보만큼 readFully 로 끝까지 읽기 (TCP 데이터 경계 처리)
 */
public final class Message {

    private final boolean moreMessage;
    private final int type;
    private final int group;
    private final int code;
    private final List<List<byte[]>> blocks;

    public Message(boolean moreMessage, int type, int group, int code, List<List<byte[]>> blocks) {
        check4bit("Type", type);
        check4bit("Group", group);
        if (code < 0 || code > 0xFF) throw new IllegalArgumentException("Code 범위 오류: " + code);
        if (blocks == null) blocks = List.of();
        if (blocks.size() > Protocol.MAX_BLOCK_COUNT) {
            throw new IllegalArgumentException("한 메시지의 블록은 최대 " + Protocol.MAX_BLOCK_COUNT + "개: " + blocks.size());
        }
        int fieldCount = blocks.isEmpty() ? 0 : blocks.get(0).size();
        for (List<byte[]> block : blocks) {
            if (block.size() != fieldCount) {
                throw new IllegalArgumentException("한 메시지의 블록들은 구조(데이터 개수)가 같아야 합니다.");
            }
        }
        if (fieldCount > Protocol.MAX_FIELDS_PER_BLOCK) {
            throw new IllegalArgumentException("한 블록의 데이터는 최대 " + Protocol.MAX_FIELDS_PER_BLOCK + "개: " + fieldCount);
        }
        this.moreMessage = moreMessage;
        this.type = type;
        this.group = group;
        this.code = code;
        this.blocks = Collections.unmodifiableList(new ArrayList<>(blocks));
    }

    public boolean hasMoreMessage() { return moreMessage; }
    public int getType() { return type; }
    public int getGroup() { return group; }
    public int getCode() { return code; }
    public List<List<byte[]>> getBlocks() { return blocks; }

    /** 블록 하나의 서브헤더 총 길이 (= 데이터 개수 × 3바이트) */
    public int subHeadsLength() {
        return blocks.isEmpty() ? 0 : blocks.get(0).size() * Protocol.SUBHEAD_SIZE;
    }

    // =====================================================================
    // 보내기 : 헤더 → 블록헤더(서브헤더)들 → 바디
    // =====================================================================
    public void writeTo(DataOutputStream out) throws IOException {
        int subHeadsLength = subHeadsLength();

        // 고정 헤더 4바이트
        out.writeByte(bitsToByte(moreMessage ? Protocol.MORE_EXIST : Protocol.MORE_NONE, blocks.size()));
        out.writeByte(subHeadsLength);
        out.writeByte(bitsToByte(type, group));
        out.writeByte(code);

        // 블록헤더 : 블록마다 데이터 길이들(3바이트씩)
        for (List<byte[]> block : blocks) {
            for (byte[] data : block) {
                int length = (data == null) ? Protocol.NULL_LENGTH : data.length;
                if (data != null && data.length > Protocol.MAX_FIELD_LENGTH) {
                    throw new ProtocolException("데이터가 너무 큽니다: " + data.length + "바이트");
                }
                writeLength(out, length);
            }
        }

        // 바디 : 블록 순서대로 데이터 이어 붙이기
        for (List<byte[]> block : blocks) {
            for (byte[] data : block) {
                if (data != null) out.write(data);
            }
        }
    }

    // =====================================================================
    // 받기 : 고정 헤더 4바이트를 먼저 읽고, 그 안의 길이 정보로 나머지를 정확히 읽는다
    // =====================================================================
    public static Message readFrom(DataInputStream in) throws IOException {
        byte[] header = new byte[Protocol.FIXED_HEADER_SIZE];
        in.readFully(header);   // 상대가 연결을 끊었으면 EOFException

        byte[] moreAndCount = byteToBits(header[0]);
        int more = moreAndCount[0];
        int blockCount = moreAndCount[1];
        int subHeadsLength = header[1] & 0xFF;
        byte[] typeAndGroup = byteToBits(header[2]);
        int type = typeAndGroup[0];
        int group = typeAndGroup[1];
        int code = header[3] & 0xFF;

        if (more != Protocol.MORE_NONE && more != Protocol.MORE_EXIST) {
            throw new ProtocolException("More Message 값 오류: " + more);
        }
        if (subHeadsLength % Protocol.SUBHEAD_SIZE != 0) {
            throw new ProtocolException("SubHeads Length 는 " + Protocol.SUBHEAD_SIZE + "의 배수여야 합니다: " + subHeadsLength);
        }
        int fieldCount = subHeadsLength / Protocol.SUBHEAD_SIZE;

        // 블록헤더(서브헤더)들 읽기
        int[][] lengths = new int[blockCount][fieldCount];
        for (int b = 0; b < blockCount; b++) {
            for (int f = 0; f < fieldCount; f++) {
                lengths[b][f] = readLength(in);
            }
        }

        // 바디 읽기 : 서브헤더에 적힌 길이만큼 readFully
        List<List<byte[]>> blocks = new ArrayList<>(blockCount);
        for (int b = 0; b < blockCount; b++) {
            List<byte[]> block = new ArrayList<>(fieldCount);
            for (int f = 0; f < fieldCount; f++) {
                int length = lengths[b][f];
                if (length == Protocol.NULL_LENGTH) {
                    block.add(null);
                } else {
                    byte[] data = new byte[length];
                    in.readFully(data);
                    block.add(data);
                }
            }
            blocks.add(block);
        }

        try {
            return new Message(more == Protocol.MORE_EXIST, type, group, code, blocks);
        } catch (IllegalArgumentException e) {
            throw new ProtocolException(e.getMessage(), e);
        }
    }

    // =====================================================================
    // 비트 / 바이트 변환 (강의 자료의 bitsToByte, byteToBits)
    // =====================================================================

    /** 4bit 값 두 개를 한 바이트로 (high: 상위 4비트, low: 하위 4비트) */
    public static byte bitsToByte(int high, int low) {
        return (byte) ((0x0F & high) << 4 | (0x0F & low));
    }

    /** 한 바이트를 4bit 값 두 개로 */
    public static byte[] byteToBits(byte data) {
        return new byte[]{(byte) ((data >> 4) & 0x0F), (byte) (data & 0x0F)};
    }

    private static void writeLength(DataOutputStream out, int length) throws IOException {
        out.writeByte((length >> 16) & 0xFF);
        out.writeByte((length >> 8) & 0xFF);
        out.writeByte(length & 0xFF);
    }

    private static int readLength(DataInputStream in) throws IOException {
        int b1 = in.readUnsignedByte();
        int b2 = in.readUnsignedByte();
        int b3 = in.readUnsignedByte();
        return (b1 << 16) | (b2 << 8) | b3;
    }

    private static void check4bit(String name, int value) {
        if (value < 0 || value > 0x0F) throw new IllegalArgumentException(name + " 는 4bit(0~15) 값이어야 합니다: " + value);
    }

    @Override
    public String toString() {
        return String.format("Message{more=%d, blocks=%d, subHeadsLength=%d, type=0x%X(%s), group=0x%X, code=0x%02X}",
                moreMessage ? 1 : 0, blocks.size(), subHeadsLength(), type, Protocol.typeName(type), group, code);
    }
}
