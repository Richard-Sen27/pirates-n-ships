package com.richardsenger.piratesnships.core.gametest;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import net.minecraft.gametest.framework.GameTestAssertException;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.CRC32;

/**
 * Decides the batch a GameTest finally runs in (TST2), centrally, from what the test declares and what it does, so
 * that test classes keep declaring today's batch names and still share batches where that is safe.
 *
 * <p>Why: vanilla's runner runs the tests of one batch at the same time and the batches one after another, each with
 * its own placement and settling, so the suite's time follows the number of batches, not of tests (750 batches for
 * 1,514 tests on 2026-10-19, 406 of them config batches of one test). The rule ({@link #decide}):
 * <ol>
 *     <li>A class or method listed in {@link IsolatedTests} keeps its declared batch: it sails or moves ships, runs
 *     voyages, squads or patrols, places structures, changes level-wide state, ... (each entry says why).</li>
 *     <li>A test whose config overrides are not known before it runs, or that changes the whole level
 *     ({@link OverrideScan.Result#shareable()}), keeps its declared batch.</li>
 *     <li>A test that overrides config joins the batch of the tests that override exactly the same values the same
 *     way ({@code pirates_n_ships_config_set_<first value>_<hash>}): all of them see the same values for the whole
 *     batch, each restores its own on its end as before ({@link ConfigOverrides}).</li>
 *     <li>Every other test joins its module's batch ({@code pirates_n_ships_group_<module>}, the package below the
 *     mod's root: {@code ship}, {@code mob}, {@code trade}, ...).</li>
 * </ol>
 * Shared batches are cut into numbered parts of at most {@link #cap()} tests ({@value #CAP_PROPERTY}, default
 * {@value #DEFAULT_CAP}), so a batch never places hundreds of templates at once. A test that overrides config in a
 * shared batch anyway, in a way the scan did not see, fails with a message that names the fix
 * ({@link #checkOverride}). {@code -D}{@value #ENABLED_PROPERTY}{@code =false} turns the grouping off (every test in
 * its declared batch, as before TST2), for bisecting a failure that only the grouped suite shows.
 */
public final class BatchGrouping {

    /** Prefix of the module batches. */
    public static final String GROUP_PREFIX = Constants.MOD_ID + "_group_";
    /** Prefix of the batches of tests sharing one set of config overrides. */
    public static final String CONFIG_PREFIX = Constants.MOD_ID + "_config_set_";
    /** System property: the most tests in one shared batch. */
    public static final String CAP_PROPERTY = "pirates_n_ships.gametest.batch_cap";
    /** System property: {@code false} keeps every test in its declared batch. */
    public static final String ENABLED_PROPERTY = "pirates_n_ships.gametest.grouping";
    public static final int DEFAULT_CAP = 40;

    private static final String ROOT_PACKAGE = "com.richardsenger.piratesnships.";

    /** How a test's batch was chosen. */
    public enum Kind { DECLARED, MODULE, CONFIG }

    /** A decision: the kind, the batch key (before the part number) and why. */
    public record Decision(Kind kind, String key, String reason) {
    }

    /** The overrides every shared batch allows (empty for module batches), by final batch name. */
    private static final Map<String, Set<OverrideScan.Pinned>> EXPECTED = new ConcurrentHashMap<>();
    private static final Parts PARTS = new Parts(cap());

    private BatchGrouping() {
    }

    public static boolean enabled() {
        return !"false".equalsIgnoreCase(System.getProperty(ENABLED_PROPERTY));
    }

    public static int cap() {
        try {
            int cap = Integer.parseInt(System.getProperty(CAP_PROPERTY, String.valueOf(DEFAULT_CAP)).trim());
            return Math.max(1, Math.min(cap, 50)); // vanilla cuts batches at 50 itself
        } catch (NumberFormatException e) {
            return DEFAULT_CAP;
        }
    }

    /** The module of a class: the first package below the mod's root ({@code ship} for {@code ...ship.decor.Foo}). */
    public static String module(Class<?> testClass) {
        return module(testClass.getPackageName());
    }

    static String module(String packageName) {
        if (!packageName.startsWith(ROOT_PACKAGE)) return "other";
        String rest = packageName.substring(ROOT_PACKAGE.length());
        int dot = rest.indexOf('.');
        return (dot < 0 ? rest : rest.substring(0, dot)).toLowerCase(Locale.ROOT);
    }

    /**
     * The rule (pure; see class doc). {@code className} is the test class's name below the mod's root package
     * ({@code ship.template.BrigGameTests}), {@code method} the test method's name.
     */
    public static Decision decide(String declaredBatch, OverrideScan.Result overrides, String className, String method, String module) {
        String isolated = IsolatedTests.reason(className, method);
        if (isolated != null) return new Decision(Kind.DECLARED, declaredBatch, "isolated: " + isolated);
        if (overrides.opaque() != null) return new Decision(Kind.DECLARED, declaredBatch, overrides.opaque());
        if (overrides.global() != null) return new Decision(Kind.DECLARED, declaredBatch, overrides.global());
        if (!overrides.overrides().isEmpty()) {
            return new Decision(Kind.CONFIG, configKey(overrides.overrides()), "overrides " + overrides.overrides());
        }
        return new Decision(Kind.MODULE, GROUP_PREFIX + module, "module " + module);
    }

    /** The batch key of a set of overrides: the first one's field name and a hash of all of them, order-independent. */
    static String configKey(Set<OverrideScan.Setting> overrides) {
        StringBuilder all = new StringBuilder();
        String first = null;
        for (OverrideScan.Setting o : new java.util.TreeSet<>(overrides)) {
            if (first == null) first = o.field().toLowerCase(Locale.ROOT);
            all.append(o).append(';');
        }
        CRC32 crc = new CRC32();
        crc.update(all.toString().getBytes(StandardCharsets.UTF_8));
        String name = first == null ? "none" : first;
        if (name.length() > 32) name = name.substring(0, 32);
        return CONFIG_PREFIX + name + "_" + String.format(Locale.ROOT, "%08x", crc.getValue());
    }

    /**
     * The batch a registered test runs in: {@link #decide}, then the part of a shared batch; remembers the overrides a
     * shared batch allows for {@link #checkOverride}. {@code pinned} are the test's overrides resolved in the game.
     */
    public static String finalBatch(String declaredBatch, OverrideScan.Result overrides, Class<?> testClass, String method,
                                    Set<OverrideScan.Pinned> pinned) {
        if (!enabled()) return declaredBatch;
        Decision d = decide(declaredBatch, overrides, IsolatedTests.name(testClass), method, module(testClass));
        if (d.kind() == Kind.DECLARED) return declaredBatch;
        String name = PARTS.assign(d.key());
        EXPECTED.put(name, d.kind() == Kind.CONFIG ? Set.copyOf(pinned) : Set.of());
        return name;
    }

    /**
     * Called by {@link ConfigOverrides} for every override a running test makes: in a shared batch, only the overrides
     * the batch was formed for are allowed, since every other test of the batch sees them too.
     */
    static void checkOverride(@Nullable String batch, ConfigValue<?> value, @Nullable Object newValue) {
        if (batch == null) return;
        Set<OverrideScan.Pinned> allowed = EXPECTED.get(batch);
        if (allowed == null || allowed.contains(new OverrideScan.Pinned(value, newValue))) return;
        throw new GameTestAssertException("config " + String.join(".", value.path()) + " = " + newValue
                + " overridden in the shared batch " + batch + ", where the other tests would see it: override only constants at"
                + " the test's start (outside lambdas), or list the test in core/gametest/IsolatedTests");
    }

    /** Numbers the parts of shared batches: a new part every {@code cap} tests of a key, in registration order. */
    static final class Parts {
        private final int cap;
        private final Map<String, Integer> counts = new HashMap<>();

        Parts(int cap) {
            this.cap = cap;
        }

        synchronized String assign(String key) {
            int n = counts.merge(key, 1, Integer::sum) - 1;
            return key + "_" + (n / cap);
        }
    }
}
