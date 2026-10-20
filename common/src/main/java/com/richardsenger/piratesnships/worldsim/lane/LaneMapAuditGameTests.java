package com.richardsenger.piratesnships.worldsim.lane;

import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;

import java.util.Collection;
import java.util.List;

/**
 * LANE2's depth maps and cell-rule variants of WG5's village pair (docs/audit/lanes.md), run by hand only like
 * {@link LaneAuditGameTests}: registered only when {@value ModGameTests#ONLY_PROPERTY} names this class.
 */
public final class LaneMapAuditGameTests {

    private static final String BATCH = "pirates_n_ships_worldsim_lane_map_audit";

    private LaneMapAuditGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return LaneAuditGameTests.named(LaneMapAuditGameTests.class) ? ModGameTests.of(LaneMapAuditGameTests.class) : List.of();
    }

    /** The two villages' waters as depth maps (villages.png, villages_wide.png). */
    @ModGameTest(batch = BATCH, timeoutTicks = 2000, required = false)
    public static void villageDepthMap(GameTestHelper h) {
        LaneAuditGameTests.villageDepthMap(h);
    }

    /** The two villages under other cell rules, sizes and depths. */
    @ModGameTest(batch = BATCH, timeoutTicks = 2000, required = false)
    public static void villageVariants(GameTestHelper h) {
        LaneAuditGameTests.villageVariants(h);
    }
}
