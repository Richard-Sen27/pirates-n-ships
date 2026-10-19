package com.richardsenger.piratesnships.core.gametest;

import com.richardsenger.piratesnships.core.config.ConfigValue;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Reads a GameTest method's bytecode ({@link ClassFileScan}) before it runs and reports the config values it overrides
 * through {@link ConfigOverrides}, so that {@link BatchGrouping} can put tests that override the same values the same
 * way into one batch (TST2). Pure: no game, no world; JUnit reads the real test classes with it.
 *
 * <p>What it reads: the test method, every method of the test class or of another test class of the mod (a class whose
 * name contains {@code Test}, outside {@code core/gametest}) it calls, transitively, and the bodies of the lambdas and
 * method references they create. An override is recognised when its arguments are a config field
 * ({@code getstatic} of a {@link ConfigValue}) and a compile-time constant, an enum constant or another static field,
 * as javac compiles {@code ConfigOverrides.during(helper, ShipConfig.FLOODING, false)}.
 *
 * <p>A test is {@linkplain Result#opaque() opaque} (its overrides are not known before it runs, so it keeps its
 * declared batch) when an override's value is computed, an override happens inside a lambda (later in the test, while
 * the rest of the batch already runs with the old value), it restores an override itself
 * ({@code Handle.restore()}, {@code restoreAll}) or it writes a config value directly ({@link ConfigValue#set},
 * {@link ConfigValue#reset}). It is {@linkplain Result#global() global} when it calls a method that changes the whole
 * level ({@link #GLOBAL_CALLS}: the clock, the weather, the game rules); such tests keep their declared batch too.
 */
public final class OverrideScan {

    /** One override: the config field ({@code owner} internal name, {@code field}) and the value's encoding. */
    public record Setting(String owner, String field, String value) implements Comparable<Setting> {
        @Override
        public int compareTo(Setting o) {
            return toString().compareTo(o.toString());
        }

        @Override
        public String toString() {
            return owner.substring(owner.lastIndexOf('/') + 1) + "." + field + "=" + value;
        }
    }

    /**
     * What a test overrides. {@code overrides} is sorted; {@code opaque} and {@code global} are null or the reason the
     * test cannot share a batch (see class doc).
     */
    public record Result(Set<Setting> overrides, @Nullable String opaque, @Nullable String global) {
        public static final Result NONE = new Result(Set.of(), null, null);

        public boolean shareable() {
            return opaque == null && global == null;
        }
    }

    /**
     * Calls that change state of the whole level, by method name (Mojang names: the names the game runs with in
     * development, where GameTests run, on both loaders).
     */
    static final Set<String> GLOBAL_CALLS = Set.of("setDayTime", "setWeatherParameters", "getGameRules", "setDefaultSpawnPos");

    static final String CONFIG_OVERRIDES = "com/richardsenger/piratesnships/core/gametest/ConfigOverrides";
    static final String HANDLE = CONFIG_OVERRIDES + "$Handle";
    static final String CONFIG_VALUE = "com/richardsenger/piratesnships/core/config/ConfigValue";
    static final String CONFIG_VALUE_DESC = "L" + CONFIG_VALUE + ";";
    private static final String ROOT = "com/richardsenger/piratesnships/";
    private static final String HARNESS = ROOT + "core/gametest/";
    private static final int MAX_DEPTH = 12;

    private static final Map<String, Character> BOXES = Map.of("java/lang/Boolean", 'Z', "java/lang/Integer", 'I',
            "java/lang/Long", 'J', "java/lang/Float", 'F', "java/lang/Double", 'D', "java/lang/Short", 'H',
            "java/lang/Byte", 'B', "java/lang/Character", 'C');

    private static final Map<String, Object> CACHE = new HashMap<>();
    private static final Object MISSING = new Object();

    private OverrideScan() {
    }

    /** Scans {@code testClass}'s GameTest method {@code method} ({@code void name(GameTestHelper)}). */
    public static Result scan(Class<?> testClass, String method) {
        return scan(testClass.getClassLoader(), testClass.getName().replace('.', '/'), method);
    }

    /** {@link #scan(Class, String)} by the class's internal name, without loading the class. */
    static Result scan(ClassLoader loader, String owner, String method) {
        ClassFileScan cls = load(loader, owner);
        if (cls == null) return new Result(Set.of(), "class file not readable", null);
        ClassFileScan.Method m = null;
        for (ClassFileScan.Method c : cls.methods(method)) {
            if (c.desc().endsWith(")V") && c.desc().indexOf(';') == c.desc().length() - 3) m = c;
        }
        if (m == null) return new Result(Set.of(), "method not found", null);
        Walk walk = new Walk(loader, owner);
        walk.visit(cls, m, false, 0);
        return new Result(Collections.unmodifiableSet(new TreeSet<>(walk.overrides)), walk.opaque, walk.global);
    }

    private static @Nullable ClassFileScan load(ClassLoader loader, String owner) {
        synchronized (CACHE) {
            Object cached = CACHE.get(owner);
            if (cached == null) {
                ClassFileScan read = ClassFileScan.load(loader, owner);
                cached = read == null ? MISSING : read;
                CACHE.put(owner, cached);
            }
            return cached == MISSING ? null : (ClassFileScan) cached;
        }
    }

    private static final class Walk {
        private final ClassLoader loader;
        private final String testClass;
        private final Set<Setting> overrides = new HashSet<>();
        private final Set<String> visited = new HashSet<>();
        private @Nullable String opaque;
        private @Nullable String global;

        Walk(ClassLoader loader, String testClass) {
            this.loader = loader;
            this.testClass = testClass;
        }

        private boolean followed(String owner) {
            if (owner.equals(testClass) || owner.startsWith(testClass + "$")) return true;
            if (!owner.startsWith(ROOT) || owner.startsWith(HARNESS)) return false;
            return owner.substring(owner.lastIndexOf('/') + 1).contains("Test");
        }

        private void opaque(String why) {
            if (opaque == null) opaque = why;
        }

        void visit(ClassFileScan cls, ClassFileScan.Method m, boolean inLambda, int depth) {
            if (!visited.add(cls.name() + "." + m.name() + m.desc() + (inLambda ? "#l" : "")) || depth > MAX_DEPTH) return;
            List<ClassFileScan.Insn> code = m.code();
            for (int i = 0; i < code.size(); i++) {
                ClassFileScan.Insn insn = code.get(i);
                ClassFileScan.Ref ref = insn.ref();
                if (ref == null) continue;
                if (insn.op() == ClassFileScan.INVOKEDYNAMIC) {
                    for (ClassFileScan.Ref target : insn.lambda()) follow(target, true, depth);
                    continue;
                }
                if (insn.op() < ClassFileScan.INVOKEVIRTUAL || insn.op() > ClassFileScan.INVOKEINTERFACE) continue;
                String owner = ref.owner();
                if (owner.equals(CONFIG_OVERRIDES)) {
                    if (ref.name().equals("during") || ref.name().equals("apply")) {
                        if (inLambda) {
                            opaque("overrides config inside a lambda");
                        } else {
                            Setting o = match(code, i);
                            if (o == null) opaque("overrides config with a computed value");
                            else overrides.add(o);
                        }
                    } else if (ref.name().equals("restoreAll")) {
                        opaque("restores overrides itself");
                    }
                } else if (owner.equals(HANDLE) && ref.name().equals("restore")) {
                    opaque("restores an override itself");
                } else if (owner.equals(CONFIG_VALUE) && (ref.name().equals("set") || ref.name().equals("reset"))) {
                    opaque("writes a config value directly");
                } else if (GLOBAL_CALLS.contains(ref.name())) {
                    if (global == null) global = "calls " + ref.name();
                } else {
                    follow(ref, inLambda, depth);
                }
            }
        }

        private void follow(ClassFileScan.Ref target, boolean inLambda, int depth) {
            if (!followed(target.owner())) return;
            ClassFileScan cls = load(loader, target.owner());
            if (cls == null) return;
            ClassFileScan.Method m = cls.method(target.name(), target.desc());
            if (m != null) visit(cls, m, inLambda, depth + 1);
        }
    }

    /**
     * The override made by the {@code during}/{@code apply} call at {@code code[call]}: the instructions before it are
     * {@code getstatic <ConfigValue field>}, a value ({@code iconst}, {@code bipush}, {@code ldc}, {@code getstatic})
     * and an optional boxing {@code valueOf}. Null when they are anything else.
     */
    static @Nullable Setting match(List<ClassFileScan.Insn> code, int call) {
        int j = call - 1;
        Character box = null;
        if (j >= 0) {
            ClassFileScan.Insn b = code.get(j);
            if (b.op() == ClassFileScan.INVOKESTATIC && b.ref() != null && b.ref().name().equals("valueOf")
                    && BOXES.containsKey(b.ref().owner())) {
                box = BOXES.get(b.ref().owner());
                j--;
            }
        }
        if (j < 1) return null;
        ClassFileScan.Insn v = code.get(j);
        ClassFileScan.Insn field = code.get(j - 1);
        if (field.op() != ClassFileScan.GETSTATIC || field.ref() == null || !field.ref().desc().equals(CONFIG_VALUE_DESC)) return null;
        String value;
        if (v.op() == ClassFileScan.GETSTATIC && v.ref() != null) {
            value = "E:" + v.ref().owner() + "." + v.ref().name();
        } else if (v.constant() != null && !(v.constant() instanceof ClassFileScan.Ref)) {
            Object c = v.constant();
            if (box == null) {
                if (!(c instanceof String)) return null;
                value = "S:" + c;
            } else if (box == 'Z') {
                value = "Z:" + (((Number) c).intValue() != 0);
            } else if (box == 'C') {
                value = "C:" + ((Number) c).intValue();
            } else {
                value = box + ":" + c;
            }
        } else {
            return null;
        }
        return new Setting(field.ref().owner(), field.ref().name(), value);
    }

    /** A {@link Override} as the running game sees it: the config value object and the value the test sets. */
    public record Pinned(ConfigValue<?> value, Object newValue) {
        @Override
        public boolean equals(Object o) {
            return o instanceof Pinned p && p.value == value && java.util.Objects.equals(p.newValue, newValue);
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(value) * 31 + java.util.Objects.hashCode(newValue);
        }
    }

    /**
     * The overrides resolved through reflection (initialising the config classes), or null if one cannot be: then the
     * test is treated as opaque.
     */
    static @Nullable Set<Pinned> resolve(Set<Setting> overrides, ClassLoader loader) {
        Set<Pinned> out = new HashSet<>();
        try {
            for (Setting o : overrides) {
                Object value = staticField(loader, o.owner(), o.field());
                if (!(value instanceof ConfigValue<?> cv)) return null;
                out.add(new Pinned(cv, decode(o.value(), loader)));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
        return out;
    }

    private static Object staticField(ClassLoader loader, String owner, String name) throws ReflectiveOperationException {
        Class<?> c = Class.forName(owner.replace('/', '.'), true, loader);
        Field f = findField(c, name);
        if (f == null || !Modifier.isStatic(f.getModifiers())) throw new NoSuchFieldException(owner + "." + name);
        f.setAccessible(true);
        return f.get(null);
    }

    private static @Nullable Field findField(Class<?> c, String name) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                return k.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // superclass or interface
            }
        }
        for (Class<?> i : c.getInterfaces()) {
            Field f = findField(i, name);
            if (f != null) return f;
        }
        return null;
    }

    static Object decode(String value, ClassLoader loader) throws ReflectiveOperationException {
        String body = value.substring(value.indexOf(':') + 1);
        return switch (value.substring(0, value.indexOf(':'))) {
            case "Z" -> Boolean.parseBoolean(body);
            case "I" -> Integer.parseInt(body);
            case "J" -> Long.parseLong(body);
            case "F" -> Float.parseFloat(body);
            case "D" -> Double.parseDouble(body);
            case "S" -> body;
            case "C" -> (char) Integer.parseInt(body);
            case "B" -> (byte) Integer.parseInt(body);
            case "H" -> (short) Integer.parseInt(body);
            case "E" -> {
                int dot = body.lastIndexOf('.');
                yield staticField(loader, body.substring(0, dot), body.substring(dot + 1));
            }
            default -> throw new IllegalArgumentException(value);
        };
    }

    /** For tests: every override of a result, as strings. */
    static List<String> strings(Result r) {
        List<String> out = new ArrayList<>();
        for (Setting o : r.overrides()) out.add(o.toString());
        return out;
    }
}
