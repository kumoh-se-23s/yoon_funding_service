package global.network;

import java.io.DataInputStream;
import java.io.IOException;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

// DTO <-> 블록(byte[] 목록) 변환
// 필드 하나 = 데이터 하나, DTO 하나 = 블록 하나
// List 필드는 개수만 부모 블록에 넣고 원소들은 뒤에 블록으로 따로 붙임
// 같은 구조 블록끼리 최대 15개씩 메시지 하나로 묶고, 넘치면 More Message = 1
// 데이터 길이는 byte[](이미지) 필드만 4B, 나머지는 3B
public final class DtoCodec {
    private DtoCodec() {}

    private static final int MAX_DEPTH = 16;

    // dto -> 메시지 목록
    public static List<Message> encode(int type, int group, int code, Object dto) throws ProtocolException {
        List<Entry> entries = new ArrayList<>();
        if (dto != null) {
            encodeObject(dto, dto.getClass(), entries, 0);
        }

        List<List<List<byte[]>>> grouped = new ArrayList<>();
        List<int[]> groupSizes = new ArrayList<>();
        List<List<byte[]>> current = new ArrayList<>();
        Object currentKey = null;
        for (Entry e : entries) {
            if (!current.isEmpty() && (current.size() == Protocol.MAX_BLOCK_COUNT || !e.key.equals(currentKey))) {
                grouped.add(current);
                current = new ArrayList<>();
            }
            if (current.isEmpty()) groupSizes.add(e.sizes);
            current.add(e.fields);
            currentKey = e.key;
        }
        if (!current.isEmpty() || grouped.isEmpty()) {
            grouped.add(current);
            if (groupSizes.size() < grouped.size()) groupSizes.add(new int[0]);
        }

        List<Message> messages = new ArrayList<>(grouped.size());
        for (int i = 0; i < grouped.size(); i++) {
            boolean more = i < grouped.size() - 1;
            try {
                messages.add(new Message(more, type, group, code, grouped.get(i), groupSizes.get(i)));
            } catch (IllegalArgumentException ex) {
                throw new ProtocolException("메시지를 만들 수 없습니다: " + ex.getMessage(), ex);
            }
        }
        return messages;
    }

    private static void encodeObject(Object obj, Class<?> cls, List<Entry> out, int depth) throws ProtocolException {
        if (depth > MAX_DEPTH) throw new ProtocolException("DTO 가 너무 깊게 중첩되어 있습니다: " + cls.getName());
        Shape shape = shapeOf(cls);
        List<byte[]> fields = new ArrayList<>(shape.props.size());
        List<Object[]> children = new ArrayList<>();

        for (Prop p : shape.props) {
            Object value = p.get(obj);
            switch (p.kind) {
                case SCALAR -> fields.add(encodeScalar(value, p.raw));
                case LIST -> {
                    List<?> list = (List<?>) value;
                    fields.add(list == null ? null : intBytes(list.size()));
                    if (list != null) children.add(new Object[]{p, list});
                }
                case OBJECT -> {
                    fields.add(intBytes(value == null ? 0 : 1));
                    if (value != null) children.add(new Object[]{p, value});
                }
            }
        }
        out.add(new Entry(cls, fields, shape.lengthSizes));

        for (Object[] child : children) {
            Prop p = (Prop) child[0];
            if (p.kind == Kind.OBJECT) {
                encodeObject(child[1], p.raw, out, depth + 1);
            } else {
                for (Object element : (List<?>) child[1]) {
                    if (isScalar(p.element)) {
                        List<byte[]> one = new ArrayList<>(1);
                        one.add(encodeScalar(element, p.element));
                        out.add(new Entry("element:" + p.element.getName(), one, new int[]{lengthSize(p.element)}));
                    } else {
                        if (element == null) throw new ProtocolException("목록에 null 항목이 있습니다: " + p.name);
                        encodeObject(element, p.element, out, depth + 1);
                    }
                }
            }
        }
    }

    // 받은 결과 (로그용 메시지 목록 + 복원한 dto)
    public record Received(List<Message> messages, Object body) {}

    // 첫 헤더를 읽은 다음 호출 -> cls 기준으로 블록을 하나씩 읽으면서 dto 채움
    // 블록 순서가 보낸 순서랑 같으니까, 다음에 올 블록이 어떤 클래스인지 알고 그 길이 크기로 SubHeads를 나눔
    public static Received read(DataInputStream in, Message.Header first, Class<?> cls) throws IOException {
        Reader reader = new Reader(in, first);
        if (first.blockCount() == 0) {
            reader.messages.add(Message.readBody(in, first, new int[0]));
            if (first.more()) throw new ProtocolException("블록 없는 메시지 뒤에 이어지는 메시지가 있습니다.");
            return new Received(reader.messages, null);
        }
        Object body = decodeObject(cls, reader, 0);
        if (!reader.current.isEmpty()) {
            throw new ProtocolException(cls.getSimpleName() + " 를 복원하고도 블록 " + reader.current.size() + "개가 남았습니다.");
        }
        if (!reader.ended) {
            throw new ProtocolException(cls.getSimpleName() + " 를 복원했는데 이어지는 메시지가 더 있습니다.");
        }
        return new Received(reader.messages, body);
    }

    // 스트림에서 블록 꺼내주는 곳 (지금 메시지 블록 다 쓰면 다음 메시지 읽음)
    private static final class Reader {
        final DataInputStream in;
        final Message.Header first;
        final List<Message> messages = new ArrayList<>();
        final Deque<List<byte[]>> current = new ArrayDeque<>();
        Object currentKey;
        boolean started;
        boolean ended;

        Reader(DataInputStream in, Message.Header first) {
            this.in = in;
            this.first = first;
        }

        List<byte[]> next(Object key, int[] sizes, String what) throws IOException {
            if (!current.isEmpty()) {
                if (!key.equals(currentKey)) throw new ProtocolException("한 메시지 안에 구조가 다른 블록이 있습니다: " + what);
                return current.poll();
            }
            if (ended) throw new ProtocolException(what + " 블록이 부족합니다.");
            Message.Header h = started ? Message.readHeader(in) : first;
            if (started && (h.type() != first.type() || h.group() != first.group() || h.code() != first.code())) {
                throw new ProtocolException("이어지는 메시지의 Type/Group/Code 가 다릅니다: " + first + " / " + h);
            }
            if (messages.size() >= Protocol.MAX_MESSAGES_PER_EXCHANGE) throw new ProtocolException("이어지는 메시지가 너무 많습니다.");
            started = true;
            Message m = Message.readBody(in, h, sizes);
            if (m.getBlocks().isEmpty()) throw new ProtocolException("중간에 블록 없는 메시지가 있습니다.");
            messages.add(m);
            current.addAll(m.getBlocks());
            currentKey = key;
            ended = !h.more();
            return current.poll();
        }
    }

    private static Object decodeObject(Class<?> cls, Reader blocks, int depth) throws IOException {
        if (depth > MAX_DEPTH) throw new ProtocolException("DTO 가 너무 깊게 중첩되어 있습니다: " + cls.getName());
        Shape shape = shapeOf(cls);
        List<byte[]> block = blocks.next(cls, shape.lengthSizes, cls.getSimpleName());
        if (block.size() != shape.props.size()) {
            throw new ProtocolException(cls.getSimpleName() + " 데이터 개수 불일치: 받은 " + block.size()
                    + "개, 필요 " + shape.props.size() + "개");
        }

        Object[] values = new Object[shape.props.size()];
        int[] counts = new int[shape.props.size()];
        for (int i = 0; i < shape.props.size(); i++) {
            Prop p = shape.props.get(i);
            byte[] data = block.get(i);
            switch (p.kind) {
                case SCALAR -> values[i] = decodeScalar(data, p.raw, p.name);
                case LIST, OBJECT -> counts[i] = (data == null) ? -1 : readInt(data, p.name);
            }
        }

        for (int i = 0; i < shape.props.size(); i++) {
            Prop p = shape.props.get(i);
            if (p.kind == Kind.OBJECT) {
                values[i] = counts[i] > 0 ? decodeObject(p.raw, blocks, depth + 1) : null;
            } else if (p.kind == Kind.LIST) {
                if (counts[i] < 0) {
                    values[i] = null;
                    continue;
                }
                List<Object> list = new ArrayList<>(Math.min(counts[i], 1024));
                for (int k = 0; k < counts[i]; k++) {
                    if (isScalar(p.element)) {
                        List<byte[]> one = blocks.next("element:" + p.element.getName(),
                                new int[]{lengthSize(p.element)}, p.name);
                        if (one.size() != 1) {
                            throw new ProtocolException(p.name + " 목록 항목 블록이 올바르지 않습니다.");
                        }
                        list.add(decodeScalar(one.get(0), p.element, p.name));
                    } else {
                        list.add(decodeObject(p.element, blocks, depth + 1));
                    }
                }
                values[i] = list;
            }
        }
        return shape.create(values);
    }

    // 데이터 하나로 보낼 수 있는 타입들 (숫자, 문자열, byte[], 날짜, enum ...)
    private static boolean isScalar(Class<?> c) {
        return c.isPrimitive() || c == String.class || c == byte[].class || c.isEnum()
                || c == Long.class || c == Integer.class || c == Short.class || c == Byte.class
                || c == Boolean.class || c == Double.class || c == Float.class || c == Character.class
                || c == LocalDateTime.class || c == LocalDate.class || c == LocalTime.class || c == BigDecimal.class;
    }

    private static byte[] encodeScalar(Object v, Class<?> c) {
        if (v == null) return null;
        if (c == long.class || c == Long.class) return ByteBuffer.allocate(8).putLong((Long) v).array();
        if (c == int.class || c == Integer.class) return intBytes((Integer) v);
        if (c == short.class || c == Short.class) return ByteBuffer.allocate(2).putShort((Short) v).array();
        if (c == byte.class || c == Byte.class) return new byte[]{(Byte) v};
        if (c == boolean.class || c == Boolean.class) return new byte[]{(byte) ((Boolean) v ? 1 : 0)};
        if (c == double.class || c == Double.class) return ByteBuffer.allocate(8).putDouble((Double) v).array();
        if (c == float.class || c == Float.class) return ByteBuffer.allocate(4).putFloat((Float) v).array();
        if (c == char.class || c == Character.class) return ByteBuffer.allocate(2).putChar((Character) v).array();
        if (c == byte[].class) return (byte[]) v;
        if (c.isEnum()) return utf8(((Enum<?>) v).name());
        if (c == BigDecimal.class) return utf8(((BigDecimal) v).toPlainString());
        return utf8(v.toString());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object decodeScalar(byte[] d, Class<?> c, String name) throws ProtocolException {
        if (d == null) return c.isPrimitive() ? primitiveDefault(c) : null;
        try {
            if (c == long.class || c == Long.class) return fixed(d, 8, name).getLong();
            if (c == int.class || c == Integer.class) return readInt(d, name);
            if (c == short.class || c == Short.class) return fixed(d, 2, name).getShort();
            if (c == byte.class || c == Byte.class) return fixed(d, 1, name).get();
            if (c == boolean.class || c == Boolean.class) return fixed(d, 1, name).get() != 0;
            if (c == double.class || c == Double.class) return fixed(d, 8, name).getDouble();
            if (c == float.class || c == Float.class) return fixed(d, 4, name).getFloat();
            if (c == char.class || c == Character.class) return fixed(d, 2, name).getChar();
            if (c == byte[].class) return d;
            String s = new String(d, StandardCharsets.UTF_8);
            if (c == String.class) return s;
            if (c.isEnum()) return Enum.valueOf((Class<? extends Enum>) c, s);
            if (c == LocalDateTime.class) return LocalDateTime.parse(s);
            if (c == LocalDate.class) return LocalDate.parse(s);
            if (c == LocalTime.class) return LocalTime.parse(s);
            if (c == BigDecimal.class) return new BigDecimal(s);
        } catch (RuntimeException e) {
            throw new ProtocolException(name + " 값을 " + c.getSimpleName() + " 로 바꿀 수 없습니다.", e);
        }
        throw new ProtocolException("지원하지 않는 자료형: " + c.getName());
    }

    private static ByteBuffer fixed(byte[] d, int size, String name) throws ProtocolException {
        if (d.length != size) throw new ProtocolException(name + " 길이 오류: " + d.length + "바이트 (필요 " + size + ")");
        return ByteBuffer.wrap(d);
    }

    private static int readInt(byte[] d, String name) throws ProtocolException {
        return fixed(d, 4, name).getInt();
    }

    private static byte[] intBytes(int v) {
        return ByteBuffer.allocate(4).putInt(v).array();
    }

    private static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private static Object primitiveDefault(Class<?> c) {
        if (c == boolean.class) return false;
        if (c == char.class) return '\0';
        if (c == long.class) return 0L;
        if (c == double.class) return 0.0;
        if (c == float.class) return 0f;
        if (c == short.class) return (short) 0;
        if (c == byte.class) return (byte) 0;
        return 0;
    }

    private enum Kind { SCALAR, LIST, OBJECT }

    private record Entry(Object key, List<byte[]> fields, int[] sizes) {}

    // 이미지(byte[])만 길이 4B
    private static int lengthSize(Class<?> c) {
        return c == byte[].class ? Protocol.IMAGE_LENGTH_SIZE : Protocol.LENGTH_SIZE;
    }

    private static final class Prop {
        final String name;
        final Class<?> raw;
        final Class<?> element;
        final Kind kind;
        final Method accessor;
        final Field field;

        Prop(String name, Class<?> raw, Type generic, Method accessor, Field field) {
            this.name = name;
            this.raw = raw;
            this.accessor = accessor;
            this.field = field;
            if (List.class.isAssignableFrom(raw)) {
                this.kind = Kind.LIST;
                this.element = elementType(generic, name);
            } else if (isScalar(raw)) {
                this.kind = Kind.SCALAR;
                this.element = null;
            } else if (raw.isArray() || Map.class.isAssignableFrom(raw) || Collection.class.isAssignableFrom(raw)) {
                throw new IllegalStateException("통신으로 보낼 수 없는 필드 타입: " + name + " (" + raw.getName() + ")");
            } else {
                this.kind = Kind.OBJECT;
                this.element = null;
            }
        }

        Object get(Object obj) throws ProtocolException {
            try {
                return accessor != null ? accessor.invoke(obj) : field.get(obj);
            } catch (ReflectiveOperationException e) {
                throw new ProtocolException(name + " 값을 읽을 수 없습니다.", e);
            }
        }

        private static Class<?> elementType(Type generic, String name) {
            if (generic instanceof ParameterizedType pt) {
                Type arg = pt.getActualTypeArguments()[0];
                if (arg instanceof WildcardType w) arg = w.getUpperBounds()[0];
                if (arg instanceof Class<?> c) return c;
            }
            throw new IllegalStateException("List 필드의 항목 타입을 알 수 없습니다: " + name);
        }
    }

    // 클래스별 필드 목록 (record면 생성자 순서, 일반 클래스면 선언 순서)
    private static final class Shape {
        final Class<?> cls;
        final List<Prop> props;
        final Constructor<?> constructor;
        final boolean record;
        final int[] lengthSizes;

        Shape(Class<?> cls) {
            this.cls = cls;
            this.record = cls.isRecord();
            List<Prop> list = new ArrayList<>();
            try {
                if (record) {
                    RecordComponent[] comps = cls.getRecordComponents();
                    Class<?>[] types = new Class<?>[comps.length];
                    for (int i = 0; i < comps.length; i++) {
                        RecordComponent rc = comps[i];
                        Method acc = rc.getAccessor();
                        acc.setAccessible(true);
                        list.add(new Prop(rc.getName(), rc.getType(), rc.getGenericType(), acc, null));
                        types[i] = rc.getType();
                    }
                    constructor = cls.getDeclaredConstructor(types);
                } else {
                    for (Field f : cls.getDeclaredFields()) {
                        int mod = f.getModifiers();
                        if (Modifier.isStatic(mod) || Modifier.isTransient(mod) || f.isSynthetic()) continue;
                        f.setAccessible(true);
                        list.add(new Prop(f.getName(), f.getType(), f.getGenericType(), null, f));
                    }
                    constructor = cls.getDeclaredConstructor();
                }
                constructor.setAccessible(true);
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException(cls.getName() + " 는 기본 생성자(또는 레코드 생성자)가 필요합니다.", e);
            }
            this.props = List.copyOf(list);
            this.lengthSizes = new int[props.size()];
            int sum = 0;
            for (int i = 0; i < props.size(); i++) {
                Prop p = props.get(i);
                lengthSizes[i] = p.kind == Kind.SCALAR ? lengthSize(p.raw) : Protocol.LENGTH_SIZE;
                sum += lengthSizes[i];
            }
            if (sum > Protocol.MAX_SUBHEADS_LENGTH) {
                throw new IllegalStateException(cls.getName() + " 필드가 너무 많습니다 (SubHeads " + sum + "B)");
            }
        }

        Object create(Object[] values) throws ProtocolException {
            try {
                if (record) return constructor.newInstance(values);
                Object obj = constructor.newInstance();
                for (int i = 0; i < props.size(); i++) {
                    props.get(i).field.set(obj, values[i]);
                }
                return obj;
            } catch (ReflectiveOperationException | IllegalArgumentException e) {
                throw new ProtocolException(cls.getSimpleName() + " 객체를 만들 수 없습니다.", e);
            }
        }
    }

    private static final Map<Class<?>, Shape> SHAPES = new ConcurrentHashMap<>();

    private static Shape shapeOf(Class<?> cls) throws ProtocolException {
        try {
            return SHAPES.computeIfAbsent(cls, Shape::new);
        } catch (IllegalStateException e) {
            throw new ProtocolException(e.getMessage(), e);
        }
    }
}
