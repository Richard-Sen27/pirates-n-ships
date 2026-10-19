package com.richardsenger.piratesnships.core.gametest;

import com.richardsenger.piratesnships.core.CoreConfig;
import com.richardsenger.piratesnships.station.StationConfig;
import net.minecraft.gametest.framework.GameTestHelper;

/** GameTest-shaped methods that {@link OverrideScanTest} reads as bytecode; none of them ever runs. */
final class ScanFixtures {

    private ScanFixtures() {
    }

    @ModGameTest(batch = "pirates_n_ships_config_fixture")
    static void constants(GameTestHelper h) {
        ConfigOverrides.during(h, CoreConfig.DEBUG, true);
        ConfigOverrides.during(h, StationConfig.TICKS_PER_TRIM_STEP, 40);
    }

    @ModGameTest
    static void sameReversed(GameTestHelper h) {
        ConfigOverrides.during(h, StationConfig.TICKS_PER_TRIM_STEP, 40);
        ConfigOverrides.during(h, CoreConfig.DEBUG, true);
    }

    @ModGameTest
    static void otherValue(GameTestHelper h) {
        ConfigOverrides.during(h, StationConfig.TICKS_PER_TRIM_STEP, 41);
        ConfigOverrides.during(h, CoreConfig.DEBUG, true);
    }

    @ModGameTest
    static void negativeAndBig(GameTestHelper h) {
        ConfigOverrides.during(h, StationConfig.TICKS_PER_TRIM_STEP, -1);
        ConfigOverrides.during(h, StationConfig.TICKS_PER_TRIM_STEP, 100_000);
    }

    @ModGameTest
    static void viaHelper(GameTestHelper h) {
        pin(h);
    }

    private static void pin(GameTestHelper h) {
        ConfigOverrides.during(h, CoreConfig.DEBUG, true);
    }

    @ModGameTest
    static void inLambda(GameTestHelper h) {
        h.runAfterDelay(5, () -> ConfigOverrides.during(h, CoreConfig.DEBUG, true));
    }

    @ModGameTest
    static void computed(GameTestHelper h) {
        int ticks = Integer.parseInt("4");
        ConfigOverrides.during(h, StationConfig.TICKS_PER_TRIM_STEP, ticks);
    }

    @ModGameTest
    static void restoresItself(GameTestHelper h) {
        ConfigOverrides.Handle<Boolean> handle = ConfigOverrides.apply(CoreConfig.DEBUG, true);
        handle.restore();
    }

    @ModGameTest
    static void writesDirectly(GameTestHelper h) {
        CoreConfig.DEBUG.set(true);
    }

    @ModGameTest
    static void setsTheClock(GameTestHelper h) {
        h.getLevel().setDayTime(0);
    }

    @ModGameTest
    static void plain(GameTestHelper h) {
        h.succeed();
    }
}
