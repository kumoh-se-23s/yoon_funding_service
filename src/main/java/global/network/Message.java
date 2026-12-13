package global.network;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// 메시지 하나 = 고정 헤더 4B + 블록별 SubHeads + 데이터
// 블록 하나 = byte[] 여러 개 (데이터 하나가 byte[] 하나)
// lengthSizes : 데이터마다 길이를 몇 바이트로 적는지 (이미지 4B, 나머지 3B) -> 한 메시지 안 블록들은 다 같음
public final class Message {
    // 고정 헤더 4B만 먼저 읽은 것
    public record Header(boolean more, int blockCount, int subHeadsLength, int type, int group, int code) {
        @Override
        public String toString() {
            return String.format("Header{more=%d, blocks=%d, subHeadsLength=%d, type=0x%X(%s), group=0x%X, code=0x%02X}",
                    more ? 1 : 0, blockCount, subHeadsLength, type, Protocol.typeName(type), group, code);
        }
    }

    private final boolean moreMessage;
    private final int type;
    private final int group;
    private final int code;
    private final List<List<byte[]>> blocks;
    private final int[] lengthSizes;

    public Message(boolean moreMessage, int type, int group, int code, List<List<byte[]>> blocks, int[] lengthSizes) {
        check4bit("Type", type);
        check4bit("Group", group);
        if (code < 0 || code > 0xFF) throw new IllegalArgumentException("Code 범위 오류: " + code);
        if (blocks == null) blocks = List.of();
        if (blocks.size() > Protocol.MAX_BLOCK_COUNT) {
            throw new IllegalArgumentException("한 메시지의 블록은 최대 " + Protocol.MAX_BLOCK_COUNT + "개: " + blocks.size());
        }
        if (blocks.isEmpty()) lengthSizes = new int[0];
        if (lengthSizes == null) throw new IllegalArgumentException("길이 크기 정보 없음");
        for (List<byte[]> block : blocks) {
            if (block.size() != lengthSizes.length) {
                throw new IllegalArgumentException("한 메시지의 블록들은 구조(데이터 개수)가 같아야 합니다.");
            }
        }
        int sum = 0;
        for (int size : lengthSizes) {
            if (size != Protocol.LENGTH_SIZE && size != Protocol.IMAGE_LENGTH_SIZE) {
                throw new IllegalArgumentException("길이 크기는 3B 또는 4B: " + size);
            }
            sum += size;
        }
        if (sum > Protocol.MAX_SUBHEADS_LENGTH) {
            throw new IllegalArgumentException("SubHeads Length 는 최대 " + Protocol.MAX_SUBHEADS_LENGTH + ": " + sum);
        }
        this.moreMessage = moreMessage;
        this.type = type;
        this.group = group;
        this.code = code;
        this.blocks = Collections.unmodifiableList(new ArrayList<>(blocks));
        this.lengthSizes = lengthSizes.clone();
    }

    public boolean hasMoreMessage() { return moreMessage; }
    public int getType() { return type; }
    public int getGroup() { return group; }
    public int getCode() { return code; }
    public List<List<byte[]>> getBlocks() { return blocks; }

    public int subHeadsLength() {
        int sum = 0;
        for (int size : lengthSizes) sum += size;
        return sum;
    }

    // 헤더 -> SubHeads -> 데이터 순서로 씀
    public void writeTo(DataOutputStream out) throws IOException {
        out.writeByte(bitsToByte(moreMessage ? Protocol.MORE_EXIST : Protocol.MORE_NONE, blocks.size()));
        out.writeByte(subHeadsLength());
        out.writeByte(bitsToByte(type, group));
        out.writeByte(code);

        for (List<byte[]> block : blocks) {
            for (int i = 0; i < block.size(); i++) {
                writeLength(out, block.get(i), lengthSizes[i]);
            }
        }

        for (List<byte[]> block : blocks) {
            for (byte[] data : block) {
                if (data != null) out.write(data);
            }
        }
    }

    // 고정 헤더 4B만 읽음 -> 이걸 보고 어떤 DTO인지 정해야 SubHeads를 나눌 수 있음
    // readFully라 TCP가 쪼개서 보내도 4B 다 올 때까지 기다림
    public static Header readHeader(DataInputStream in) throws IOException {
        byte[] header = new byte[Protocol.FIXED_HEADER_SIZE];
        in.readFully(header);

        byte[] moreAndCount = byteToBits(header[0]);
        byte[] typeAndGroup = byteToBits(header[2]);
        int more = moreAndCount[0];
        if (more != Protocol.MORE_NONE && more != Protocol.MORE_EXIST) {
            throw new ProtocolException("More Message 값 오류: " + more);
        }
        return new Header(more == Protocol.MORE_EXIST, moreAndCount[1], header[1] & 0xFF,
                typeAndGroup[0], typeAndGroup[1], header[3] & 0xFF);
    }

    // 헤더 다음 부분 (SubHeads + 데이터) 읽기, lengthSizes는 DTO 필드 타입 보고 정한 값
    public static Message readBody(DataInputStream in, Header h, int[] lengthSizes) throws IOException {
        if (h.blockCount() == 0) {
            if (h.subHeadsLength() != 0) throw new ProtocolException("블록이 없는데 SubHeads Length 가 " + h.subHeadsLength());
            return new Message(h.more(), h.type(), h.group(), h.code(), List.of(), new int[0]);
        }
        int expected = 0;
        for (int size : lengthSizes) expected += size;
        if (expected != h.subHeadsLength()) {
            throw new ProtocolException("SubHeads Length 불일치: 받은 " + h.subHeadsLength() + ", 필요 " + expected);
        }

        int fieldCount = lengthSizes.length;
        int[][] lengths = new int[h.blockCount()][fieldCount];
        for (int b = 0; b < h.blockCount(); b++) {
            for (int f = 0; f < fieldCount; f++) {
                lengths[b][f] = readLength(in, lengthSizes[f]);
            }
        }

        List<List<byte[]>> blocks = new ArrayList<>(h.blockCount());
        for (int b = 0; b < h.blockCount(); b++) {
            List<byte[]> block = new ArrayList<>(fieldCount);
            for (int f = 0; f < fieldCount; f++) {
                int length = lengths[b][f];
                if (length < 0) {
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
            return new Message(h.more(), h.type(), h.group(), h.code(), blocks, lengthSizes);
        } catch (IllegalArgumentException e) {
            throw new ProtocolException(e.getMessage(), e);
        }
    }

    // 4bit 두 개 -> 1B 로 합치기 (강의자료 bitsToByte)
    public static byte bitsToByte(int high, int low) {
        return (byte) ((0x0F & high) << 4 | (0x0F & low));
    }

    // 1B -> 앞 4bit, 뒤 4bit 로 나누기
    public static byte[] byteToBits(byte data) {
        return new byte[]{(byte) ((data >> 4) & 0x0F), (byte) (data & 0x0F)};
    }

    // 3B : 0xFFFFFF = null / 4B(이미지) : 0xFFFFFFFF = null
    private static void writeLength(DataOutputStream out, byte[] data, int size) throws IOException {
        if (size == Protocol.IMAGE_LENGTH_SIZE) {
            if (data != null && data.length > Protocol.MAX_IMAGE_LENGTH) {
                throw new ProtocolException("이미지가 너무 큽니다: " + data.length + "바이트");
            }
            out.writeInt(data == null ? Protocol.IMAGE_NULL_LENGTH : data.length);
            return;
        }
        if (data != null && data.length > Protocol.MAX_LENGTH) {
            throw new ProtocolException("데이터가 너무 큽니다: " + data.length + "바이트");
        }
        int length = data == null ? Protocol.NULL_LENGTH : data.length;
        out.writeByte((length >> 16) & 0xFF);
        out.writeByte((length >> 8) & 0xFF);
        out.writeByte(length & 0xFF);
    }

    // null이면 -1 돌려줌
    private static int readLength(DataInputStream in, int size) throws IOException {
        if (size == Protocol.IMAGE_LENGTH_SIZE) {
            int length = in.readInt();
            if (length == Protocol.IMAGE_NULL_LENGTH) return -1;
            if (length < 0 || length > Protocol.MAX_IMAGE_LENGTH) throw new ProtocolException("이미지 길이 오류: " + length);
            return length;
        }
        int length = (in.readUnsignedByte() << 16) | (in.readUnsignedByte() << 8) | in.readUnsignedByte();
        return length == Protocol.NULL_LENGTH ? -1 : length;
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
