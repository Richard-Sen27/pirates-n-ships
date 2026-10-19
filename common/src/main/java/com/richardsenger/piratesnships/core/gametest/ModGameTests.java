package com.richardsenger.piratesnships.core.gametest;

import com.richardsenger.piratesnships.Constants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/** Builds vanilla {@link TestFunction}s from {@link ModGameTest} methods. */
public final class ModGameTests {

    private ModGameTests() {
    }

    /**
     * All {@link ModGameTest} methods of {@code testClass}, named {@code pirates_n_ships.<class>.<method>}
     * (lower case). Use from a {@code @GameTestGenerator} method.
     */
    /**
     * Scoped runs: the system property {@code pirates_n_ships.gametest.only} (set it on the forked server through
     * {@code JAVA_TOOL_OPTIONS="-Dpirates_n_ships.gametest.only=FlagGameTests,FlagStackGameTests"}) lists the test
     * classes to register, by simple name, case-insensitive; every other class registers nothing. Unset: everything
     * runs. Agents verify their own classes this way; the merge stage always runs the whole suite.
     */
    public static final String ONLY_PROPERTY = "pirates_n_ships.gametest.only";

    /**
     * The manual performance test (PERF1, {@code core.perf.PerformanceGameTests}) registers only when this system
     * property is {@code true}: {@code ./gradlew :neoforge:runGameTestServer -Ppirates_n_ships.perf=true
     * -Ppirates_n_ships.gametest.only=PerformanceGameTests} (on Fabric {@code :fabric:runGameTest}; both builds forward
     * the project property, and {@code pirates_n_ships.perf.dir} for the report directory). Without it the class
     * registers nothing, so the merge stage, CI and the release pipeline never run it (it takes minutes and its timing
     * depends on the machine).
     */
    public static final String PERF_PROPERTY = "pirates_n_ships.perf";

    /** Whether {@link #PERF_PROPERTY} is set to {@code true}. */
    public static boolean perfEnabled() {
        return Boolean.getBoolean(PERF_PROPERTY);
    }

    static boolean selected(String simpleClassName, String only) {
        if (only == null || only.isBlank()) return true;
        for (String part : only.split(",")) {
            if (part.trim().equalsIgnoreCase(simpleClassName)) return true;
        }
        return false;
    }

    public static Collection<TestFunction> of(Class<?> testClass) {
        List<TestFunction> tests = new ArrayList<>();
        if (!selected(testClass.getSimpleName(), System.getProperty(ONLY_PROPERTY))) return tests;
        Method[] methods = testClass.getDeclaredMethods();
        java.util.Arrays.sort(methods, Comparator.comparing(Method::getName));
        for (Method m : methods) {
            ModGameTest a = m.getAnnotation(ModGameTest.class);
            if (a == null) continue;
            if (!Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 1 || m.getParameterTypes()[0] != GameTestHelper.class) {
                throw new IllegalStateException("@ModGameTest must be public static void " + m.getName() + "(GameTestHelper): " + testClass.getName());
            }
            String name = Constants.MOD_ID + "." + testClass.getSimpleName().toLowerCase() + "." + m.getName().toLowerCase();
            String batch = batch(testClass, m.getName(), a.batch());
            tests.add(new TestFunction(batch, name, a.template(), Rotation.NONE, a.timeoutTicks(), a.setupTicks(), a.required(),
                    helper -> invoke(m, helper, name, batch)));
        }
        return tests;
    }

    /**
     * The batch the test runs in ({@link BatchGrouping}): its config overrides are read from its bytecode
     * ({@link OverrideScan}) and resolved to the game's config values; one that cannot be resolved makes the test keep
     * its declared batch.
     */
    private static String batch(Class<?> testClass, String method, String declared) {
        if (!BatchGrouping.enabled()) return declared;
        OverrideScan.Result scan = OverrideScan.scan(testClass, method);
        Set<OverrideScan.Pinned> pinned = Set.of();
        if (scan.shareable() && !scan.overrides().isEmpty()) {
            Set<OverrideScan.Pinned> resolved = OverrideScan.resolve(scan.overrides(), testClass.getClassLoader());
            if (resolved == null) scan = new OverrideScan.Result(scan.overrides(), "overrides not resolvable", null);
            else pinned = resolved;
        }
        return BatchGrouping.finalBatch(declared, scan, testClass, method, pinned);
    }

    /** The batch of the test whose method runs on this thread right now (its synchronous part), or null. */
    private static final ThreadLocal<String> CURRENT_BATCH = new ThreadLocal<>();

    static @Nullable String currentBatch() {
        return CURRENT_BATCH.get();
    }

    private static void invoke(Method m, GameTestHelper helper, String name, String batch) {
        checkPlacement(helper, name, batch);
        String outer = CURRENT_BATCH.get();
        CURRENT_BATCH.set(batch);
        try {
            m.invoke(null, helper);
        } catch (InvocationTargetException e) {
            // Unwrap so GameTestAssertExceptions are reported as test failures with their message
            if (e.getCause() instanceof RuntimeException re) throw re;
            if (e.getCause() instanceof Error err) throw err;
            throw new RuntimeException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        } finally {
            CURRENT_BATCH.set(outer);
        }
    }

    /**
     * On the GameTest server every test must lie within {@link GameTestGrid#SAFE_RANGE} of the origin, where Sable's
     * 32-bit physics has the precision the tests were calibrated at (TST1). {@code MixinGameTestServer} keeps the
     * grid there; this fails the test loudly if the grid ever grows past it, instead of letting a physics test
     * measure different numbers. Tests started by hand in a game ({@code /test}) are not checked.
     */
    static void checkPlacement(GameTestHelper helper, String name, String batch) {
        if (!(helper.getLevel().getServer() instanceof GameTestServer)) return;
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        // TST2: where each test of each batch lands, to compare runs when a test fails only in the grouped suite
        Constants.LOG.info("GameTest origin {} {} in {}", origin.toShortString(), name, batch);
        if (!GameTestGrid.inSafeRange(origin.getX(), origin.getZ())) {
            throw new GameTestAssertException("test placed at " + origin.toShortString() + ", beyond ±" + GameTestGrid.SAFE_RANGE
                    + " blocks of the origin where ship physics loses precision (see GameTestGrid)");
        }
    }
}
