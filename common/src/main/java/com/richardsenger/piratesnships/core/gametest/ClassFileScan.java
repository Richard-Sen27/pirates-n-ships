package com.richardsenger.piratesnships.core.gametest;

import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A minimal reader of compiled class files (pure Java, no game, no ASM): the constant pool, every method's bytecode as
 * a list of {@link Insn}s and the bootstrap methods of {@code invokedynamic}. {@link OverrideScan} reads the GameTest
 * methods with it to see which config values a test overrides before the test runs (TST2).
 *
 * <p>Why not ASM: common does not compile against it, and the reader needs only what javac emits for the calls
 * {@link OverrideScan} looks for. It decodes every opcode of the JVM spec (Java 21 class files), so a method it reads
 * is read completely; anything it cannot read (a class not on the class path) gives {@code null}, and the scan treats
 * the test as unreadable, which keeps it in its declared batch.
 */
final class ClassFileScan {

    /** A field or method reference ({@code owner} in internal form, e.g. {@code java/lang/Boolean}). */
    record Ref(String owner, String name, String desc) {
    }

    /**
     * One instruction: {@code op} the opcode; {@code ref} for field and method instructions; {@code constant} for the
     * constant-pushing ones (an {@link Integer}, {@link Long}, {@link Float}, {@link Double} or {@link String}; ldc of
     * a class or method type gives a {@link Ref} with the type in {@code desc}); {@code lambda} for an
     * {@code invokedynamic}: the methods its bootstrap arguments name (a lambda's body, a method reference).
     */
    record Insn(int op, @Nullable Ref ref, @Nullable Object constant, List<Ref> lambda) {
    }

    /**
     * A method: name, descriptor, its code (empty for abstract and native methods) and its runtime-visible annotations
     * (type descriptor to the elements with a constant value: strings, numbers, booleans as {@link Integer}).
     */
    record Method(String name, String desc, List<Insn> code, Map<String, Map<String, Object>> annotations) {
    }

    static final int ICONST_M1 = 0x02, ICONST_5 = 0x08, LCONST_0 = 0x09, LCONST_1 = 0x0a, FCONST_0 = 0x0b, FCONST_2 = 0x0d,
            DCONST_0 = 0x0e, DCONST_1 = 0x0f, BIPUSH = 0x10, SIPUSH = 0x11, LDC = 0x12, LDC_W = 0x13, LDC2_W = 0x14,
            GETSTATIC = 0xb2, PUTSTATIC = 0xb3, GETFIELD = 0xb4, PUTFIELD = 0xb5, INVOKEVIRTUAL = 0xb6,
            INVOKESPECIAL = 0xb7, INVOKESTATIC = 0xb8, INVOKEINTERFACE = 0xb9, INVOKEDYNAMIC = 0xba;

    private final String name;
    private final Map<String, Method> methods;

    private ClassFileScan(String name, Map<String, Method> methods) {
        this.name = name;
        this.methods = methods;
    }

    /** The class's internal name, e.g. {@code com/richardsenger/piratesnships/ship/ShipGameTests}. */
    String name() {
        return name;
    }

    /** The method {@code name + desc}, or null. */
    @Nullable Method method(String name, String desc) {
        return methods.get(name + desc);
    }

    /** Every method. */
    List<Method> methods() {
        return List.copyOf(methods.values());
    }

    /** Every method with this name (any descriptor). */
    List<Method> methods(String name) {
        List<Method> out = new ArrayList<>();
        for (Method m : methods.values()) if (m.name().equals(name)) out.add(m);
        return out;
    }

    /** Reads {@code internalName}'s class file through {@code loader}; null if it is not there or not readable. */
    static @Nullable ClassFileScan load(ClassLoader loader, String internalName) {
        try (InputStream in = loader.getResourceAsStream(internalName + ".class")) {
            if (in == null) return null;
            return read(in.readAllBytes());
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Parses a class file. Throws {@link IllegalArgumentException} on a malformed one. */
    static ClassFileScan read(byte[] bytes) {
        try {
            return new Reader(bytes).read();
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("unreadable class file: " + e, e);
        }
    }

    private static final class Reader {
        private final DataInputStream in;
        private Object[] pool;
        private int[] tags;

        Reader(byte[] bytes) {
            this.in = new DataInputStream(new ByteArrayInputStream(bytes));
        }

        ClassFileScan read() throws IOException {
            if (in.readInt() != 0xCAFEBABE) throw new IOException("not a class file");
            in.readUnsignedShort(); // minor
            in.readUnsignedShort(); // major
            readPool();
            in.readUnsignedShort(); // access
            String thisClass = className(in.readUnsignedShort());
            in.readUnsignedShort(); // super
            int interfaces = in.readUnsignedShort();
            for (int i = 0; i < interfaces; i++) in.readUnsignedShort();
            int fields = in.readUnsignedShort();
            for (int i = 0; i < fields; i++) {
                in.readUnsignedShort();
                in.readUnsignedShort();
                in.readUnsignedShort();
                skipAttributes();
            }
            int methodCount = in.readUnsignedShort();
            List<String[]> heads = new ArrayList<>();
            List<byte[]> codes = new ArrayList<>();
            List<Map<String, Map<String, Object>>> annotationsOf = new ArrayList<>();
            for (int i = 0; i < methodCount; i++) {
                in.readUnsignedShort();
                String name = utf(in.readUnsignedShort());
                String desc = utf(in.readUnsignedShort());
                byte[] code = null;
                Map<String, Map<String, Object>> annotations = Map.of();
                int attributes = in.readUnsignedShort();
                for (int a = 0; a < attributes; a++) {
                    String attr = utf(in.readUnsignedShort());
                    int length = in.readInt();
                    if (attr.equals("Code")) {
                        in.readUnsignedShort(); // max stack
                        in.readUnsignedShort(); // max locals
                        code = new byte[in.readInt()];
                        in.readFully(code);
                        int exceptions = in.readUnsignedShort();
                        in.skipNBytes(exceptions * 8L);
                        skipAttributes();
                    } else if (attr.equals("RuntimeVisibleAnnotations")) {
                        annotations = new HashMap<>();
                        int n = in.readUnsignedShort();
                        for (int k = 0; k < n; k++) readAnnotation(annotations);
                    } else {
                        in.skipNBytes(length);
                    }
                }
                heads.add(new String[]{name, desc});
                codes.add(code);
                annotationsOf.add(annotations);
            }
            List<int[]> bootstraps = new ArrayList<>();
            int attributes = in.readUnsignedShort();
            for (int a = 0; a < attributes; a++) {
                String attr = utf(in.readUnsignedShort());
                int length = in.readInt();
                if (attr.equals("BootstrapMethods")) {
                    int n = in.readUnsignedShort();
                    for (int b = 0; b < n; b++) {
                        int handle = in.readUnsignedShort();
                        int[] entry = new int[in.readUnsignedShort() + 1];
                        entry[0] = handle;
                        for (int k = 1; k < entry.length; k++) entry[k] = in.readUnsignedShort();
                        bootstraps.add(entry);
                    }
                } else {
                    in.skipNBytes(length);
                }
            }
            Map<String, Method> methods = new HashMap<>();
            for (int i = 0; i < heads.size(); i++) {
                String[] h = heads.get(i);
                byte[] code = codes.get(i);
                methods.put(h[0] + h[1], new Method(h[0], h[1], code == null ? List.of() : decode(code, bootstraps), annotationsOf.get(i)));
            }
            return new ClassFileScan(thisClass, methods);
        }

        private void readAnnotation(@Nullable Map<String, Map<String, Object>> into) throws IOException {
            String type = utf(in.readUnsignedShort());
            Map<String, Object> elements = new HashMap<>();
            int pairs = in.readUnsignedShort();
            for (int i = 0; i < pairs; i++) {
                String name = utf(in.readUnsignedShort());
                Object value = readElement();
                if (value != null) elements.put(name, value);
            }
            if (into != null) into.put(type, elements);
        }

        /** An element value: the constant for constant elements, null for enums, classes, nested annotations, arrays. */
        private @Nullable Object readElement() throws IOException {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 'B', 'C', 'D', 'F', 'I', 'J', 'S', 'Z', 's' -> {
                    return pool[in.readUnsignedShort()];
                }
                case 'e' -> {
                    in.readUnsignedShort();
                    in.readUnsignedShort();
                    return null;
                }
                case 'c' -> {
                    in.readUnsignedShort();
                    return null;
                }
                case '@' -> {
                    readAnnotation(null);
                    return null;
                }
                case '[' -> {
                    int n = in.readUnsignedShort();
                    for (int i = 0; i < n; i++) readElement();
                    return null;
                }
                default -> throw new IOException("element value tag " + tag);
            }
        }

        private void skipAttributes() throws IOException {
            int n = in.readUnsignedShort();
            for (int i = 0; i < n; i++) {
                in.readUnsignedShort();
                in.skipNBytes(in.readInt() & 0xFFFFFFFFL);
            }
        }

        private void readPool() throws IOException {
            int count = in.readUnsignedShort();
            pool = new Object[count];
            tags = new int[count];
            for (int i = 1; i < count; i++) {
                int tag = in.readUnsignedByte();
                tags[i] = tag;
                switch (tag) {
                    case 1 -> pool[i] = in.readUTF();
                    case 3 -> pool[i] = in.readInt();
                    case 4 -> pool[i] = in.readFloat();
                    case 5 -> { pool[i] = in.readLong(); i++; }
                    case 6 -> { pool[i] = in.readDouble(); i++; }
                    case 7, 8, 16, 19, 20 -> pool[i] = new int[]{in.readUnsignedShort()};
                    case 9, 10, 11, 12, 17, 18 -> pool[i] = new int[]{in.readUnsignedShort(), in.readUnsignedShort()};
                    case 15 -> pool[i] = new int[]{in.readUnsignedByte(), in.readUnsignedShort()};
                    default -> throw new IOException("constant pool tag " + tag);
                }
            }
        }

        private String utf(int index) {
            return (String) pool[index];
        }

        private String className(int index) {
            return utf(((int[]) pool[index])[0]);
        }

        /** A Fieldref, Methodref or InterfaceMethodref. */
        private Ref ref(int index) {
            int[] r = (int[]) pool[index];
            int[] nat = (int[]) pool[r[1]];
            return new Ref(className(r[0]), utf(nat[0]), utf(nat[1]));
        }

        private Object constant(int index) {
            return switch (tags[index]) {
                case 3, 4, 5, 6 -> pool[index];
                case 8 -> utf(((int[]) pool[index])[0]);
                case 7 -> new Ref("java/lang/Class", "", className(index));
                case 16 -> new Ref("java/lang/invoke/MethodType", "", utf(((int[]) pool[index])[0]));
                default -> new Ref("?", "", "tag " + tags[index]);
            };
        }

        /** The methods a bootstrap's arguments name through method handles (a lambda's implementation, a method reference). */
        private List<Ref> handles(int[] bootstrap) {
            List<Ref> out = new ArrayList<>();
            for (int k = 1; k < bootstrap.length; k++) {
                int arg = bootstrap[k];
                if (tags[arg] == 15) out.add(ref(((int[]) pool[arg])[1]));
            }
            return out;
        }

        private List<Insn> decode(byte[] code, List<int[]> bootstraps) {
            List<Insn> out = new ArrayList<>();
            int pc = 0;
            while (pc < code.length) {
                int op = code[pc] & 0xFF;
                int length;
                Ref ref = null;
                Object constant = null;
                List<Ref> lambda = List.of();
                switch (op) {
                    case BIPUSH -> { constant = (int) code[pc + 1]; length = 2; }
                    case SIPUSH -> { constant = (int) (short) u2(code, pc + 1); length = 3; }
                    case LDC -> { constant = constant(code[pc + 1] & 0xFF); length = 2; }
                    case LDC_W, LDC2_W -> { constant = constant(u2(code, pc + 1)); length = 3; }
                    case GETSTATIC, PUTSTATIC, GETFIELD, PUTFIELD, INVOKEVIRTUAL, INVOKESPECIAL, INVOKESTATIC -> {
                        ref = ref(u2(code, pc + 1));
                        length = 3;
                    }
                    case INVOKEINTERFACE -> { ref = ref(u2(code, pc + 1)); length = 5; }
                    case INVOKEDYNAMIC -> {
                        int[] indy = (int[]) pool[u2(code, pc + 1)];
                        int[] nat = (int[]) pool[indy[1]];
                        ref = new Ref("<indy>", utf(nat[0]), utf(nat[1]));
                        lambda = handles(bootstraps.get(indy[0]));
                        length = 5;
                    }
                    case 0xaa -> { // tableswitch
                        int base = (pc + 4) & ~3;
                        int low = s4(code, base + 4), high = s4(code, base + 8);
                        length = base - pc + 12 + (high - low + 1) * 4;
                    }
                    case 0xab -> { // lookupswitch
                        int base = (pc + 4) & ~3;
                        length = base - pc + 8 + s4(code, base + 4) * 8;
                    }
                    case 0xc4 -> length = (code[pc + 1] & 0xFF) == 0x84 ? 6 : 4; // wide
                    default -> length = LENGTHS[op];
                }
                if (length <= 0) throw new IllegalArgumentException("opcode " + op + " at " + pc);
                if (op >= ICONST_M1 && op <= ICONST_5) constant = op - 0x03;
                else if (op == LCONST_0 || op == LCONST_1) constant = (long) (op - LCONST_0);
                else if (op >= FCONST_0 && op <= FCONST_2) constant = (float) (op - FCONST_0);
                else if (op == DCONST_0 || op == DCONST_1) constant = (double) (op - DCONST_0);
                out.add(new Insn(op, ref, constant, lambda));
                pc += length;
            }
            return out;
        }

        private static int u2(byte[] b, int i) {
            return ((b[i] & 0xFF) << 8) | (b[i + 1] & 0xFF);
        }

        private static int s4(byte[] b, int i) {
            return ((b[i] & 0xFF) << 24) | ((b[i + 1] & 0xFF) << 16) | ((b[i + 2] & 0xFF) << 8) | (b[i + 3] & 0xFF);
        }
    }

    /** Fixed instruction lengths (0: variable or undefined, decoded separately). */
    private static final int[] LENGTHS = new int[256];

    static {
        for (int op = 0x00; op <= 0x0f; op++) LENGTHS[op] = 1; // nop .. dconst_1
        for (int op = 0x15; op <= 0x19; op++) LENGTHS[op] = 2; // iload .. aload
        for (int op = 0x1a; op <= 0x35; op++) LENGTHS[op] = 1; // xload_n, xaload
        for (int op = 0x36; op <= 0x3a; op++) LENGTHS[op] = 2; // istore .. astore
        for (int op = 0x3b; op <= 0x83; op++) LENGTHS[op] = 1; // xstore_n, xastore, stack ops, arithmetic
        LENGTHS[0x84] = 3; // iinc
        for (int op = 0x85; op <= 0x98; op++) LENGTHS[op] = 1; // conversions, compares
        for (int op = 0x99; op <= 0xa8; op++) LENGTHS[op] = 3; // if*, goto, jsr
        LENGTHS[0xa9] = 2; // ret
        for (int op = 0xac; op <= 0xb1; op++) LENGTHS[op] = 1; // returns
        LENGTHS[0xbb] = 3; // new
        LENGTHS[0xbc] = 2; // newarray
        LENGTHS[0xbd] = 3; // anewarray
        LENGTHS[0xbe] = 1; // arraylength
        LENGTHS[0xbf] = 1; // athrow
        LENGTHS[0xc0] = 3; // checkcast
        LENGTHS[0xc1] = 3; // instanceof
        LENGTHS[0xc2] = 1; // monitorenter
        LENGTHS[0xc3] = 1; // monitorexit
        LENGTHS[0xc5] = 4; // multianewarray
        LENGTHS[0xc6] = 3; // ifnull
        LENGTHS[0xc7] = 3; // ifnonnull
        LENGTHS[0xc8] = 5; // goto_w
        LENGTHS[0xc9] = 5; // jsr_w
    }
}
