package com.richardsenger.piratesnships.sailing.ship;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.sailing.SailingConfig;
import com.richardsenger.piratesnships.sailing.force.SailTrim;
import com.richardsenger.piratesnships.sailing.wind.WindOverride;
import com.richardsenger.piratesnships.sailing.wind.WindSample;
import com.richardsenger.piratesnships.ship.ShipTestCleanup;
import com.richardsenger.piratesnships.ship.assembly.AssemblyResult;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import com.richardsenger.piratesnships.ship.template.ShipTemplatePlacer;
import com.richardsenger.piratesnships.ship.template.ShipTemplates;
import java.util.Collection;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;

/**
 * SH3 trim GameTests (docs/design.md §5.2, "Trim under sail"): every shipped template, placed bow north in a 160 × 160
 * basin, settles, then sets all sail with the strongest wind the wind model makes ({@link SailingGameTestsHeel#STRONGEST})
 * kept dead astern, where a square rig drives hardest and so pitches most. Over the last {@link #STEADY} ticks of the
 * run the steady trim (the pitch against the trim at rest, + = bow down) must lie between −1° (bow up) and
 * {@code stability.max_pitch_degrees} bow down. Every run logs one {@code [trim table]} line (docs/audit/sh3-trim.md has
 * the table before and after SH3). The wind override is level-wide and the ships are under sail, so every test has its
 * own batch.
 */
public final class SailingGameTestsTrim {

    private static final int SIZE = 160;
    private static final int SEA_TOP = 13;
    private static final int SETTLE = 100;
    private static final int SAIL = 300;
    private static final int STEADY = 100;
    private static final int TIMEOUT = SETTLE + SAIL + 40;
    /** The steady trim may be this much bow up [degrees] (a ship that lifts her bow a little under sail is fine). */
    static final double MAX_BOW_UP = 1.0;

    private SailingGameTestsTrim() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(SailingGameTestsTrim.class);
    }

    /** 160 × 160 stone basin (floor y 1, walls at the edges), water y 2..{@value #SEA_TOP}: deep enough for the brig. */
    static void basin(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                boolean wall = x == 0 || x == SIZE - 1 || z == 0 || z == SIZE - 1;
                level.setBlock(h.absolutePos(new BlockPos(x, 1, z)), stone, Block.UPDATE_CLIENTS);
                for (int y = 2; y <= SEA_TOP + 1; y++) {
                    level.setBlock(h.absolutePos(new BlockPos(x, y, z)), wall ? stone : y <= SEA_TOP ? water : air, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** {@code id} placed and assembled bow north, its helm near the south wall. */
    static SailingGameTestsHeel.Rig place(GameTestHelper h, ResourceLocation id) {
        basin(h);
        ShipTemplatePlacer.Result r = ShipTemplatePlacer.place(h.getLevel(), id, h.absolutePos(new BlockPos(SIZE / 2, SEA_TOP + 1, SIZE - 8)),
                Direction.NORTH, true, true, null);
        AssemblyResult a = r.assembly();
        if (a == null || a.shipId() == null) {
            throw new AssertionError(id + " not placed and assembled: " + r.outcome() + " " + a);
        }
        ShipTestCleanup.track(h, a.shipId());
        ShipBody ship = SableShips.byId(h.getLevel(), a.shipId());
        SailingRuntime rt = ship == null ? null : SailingRuntimes.getOrCreate(ship);
        if (rt == null) {
            throw new AssertionError("no ship or no sailing runtime after assembly");
        }
        return new SailingGameTestsHeel.Rig(ship, rt);
    }

    /** What one run measured [degrees; pitch + = bow down against the rest trim, heel + = port side up]. */
    record Trim(String label, double restPitch, double steadyPitch, double maxBowDown, double minPitch, double steadyHeel,
                double speed, double mass, int sails, String hull) {

        String row() {
            return String.format(Locale.ROOT, "%s | rest pitch %.2f (bow up) | steady trim %.2f bow down | most %.2f bow down, least %.2f | "
                            + "steady heel %.2f | fwd %.2f m/s | mass %.0f | sails %d | %s",
                    label, restPitch, steadyPitch, maxBowDown, minPitch, steadyHeel, speed, mass, sails, hull);
        }
    }

    /** The hull's size as the righting model sees it: length, beam and height of the plot box, and the draft at rest. */
    private static String hull(GameTestHelper h, SailingGameTestsHeel.Rig r) {
        int[] b = r.runtime().bounds();
        double length = r.runtime().bow().lengthOf(b[3] - b[0] + 1, b[5] - b[2] + 1);
        double beam = r.runtime().bow().beamOf(b[3] - b[0] + 1, b[5] - b[2] + 1);
        var hr = com.richardsenger.piratesnships.ship.hull.runtime.HullRuntimes.get(h.getLevel(), r.ship().id());
        double draft = hr == null ? Double.NaN : hr.seaWorldY() - SailingGameTestsShips.hullBottomY(r.ship());
        return String.format(Locale.ROOT, "L %.0f B %.0f H %d draft %.2f", length, beam, b[4] - b[1] + 1, draft);
    }

    /** The pitch moments of the last evaluation per kpg [blocks²/s², + = bow down]: all forces (unscaled) and the righting. */
    private static String moments(SailingGameTestsHeel.Rig r) {
        var f = r.runtime().lastBreakdown();
        if (f == null) {
            return "-";
        }
        double m = r.ship().mass();
        double righting = f.get(com.richardsenger.piratesnships.sailing.force.RightingModel.SOURCE).map(c -> c.torque().x()).orElse(0.0);
        return String.format(Locale.ROOT, "pitch moments per kpg: total %.2f, righting %.2f", f.torque().x() / m, righting / m);
    }

    static void run(GameTestHelper h, ResourceLocation id) {
        SailingGameTestsHeel.Rig r = place(h, id);
        String label = id.getPath() + " (pitch righting " + SailingConfig.PITCH_RIGHTING_FACTOR.get() + ", cap "
                + SailingConfig.MAX_PITCH_METACENTRIC_HEIGHT.get() + ")";
        String dim = h.getLevel().dimension().location().toString();
        double[] rest = new double[2]; // pitch sum, samples
        double[] acc = new double[6]; // pitch sum, heel sum, speed sum, samples, max bow down, min bow down
        acc[4] = Double.NEGATIVE_INFINITY;
        acc[5] = Double.POSITIVE_INFINITY;
        String[] hull = {"-"};
        h.onEachTick(() -> {
            long t = h.getTick();
            if (r.ship().isRemoved()) {
                return;
            }
            double pitch = SailingGameTestsHeel.pitchDegrees(r); // + = bow up
            if (t >= SETTLE - 20 && t < SETTLE) {
                rest[0] += pitch;
                rest[1]++;
            }
            if (t >= SETTLE) {
                double hd = r.runtime().headingDegrees(r.ship());
                WindOverride.set(dim, WindSample.normalizeDegrees(hd + 180.0), SailingGameTestsHeel.STRONGEST, h.getLevel().getGameTime() + 40);
            }
            if (t == SETTLE) {
                hull[0] = hull(h, r);
                for (BlockPos p : r.runtime().sailPositions()) {
                    SailingRuntimes.setTrim(h.getLevel(), p, SailTrim.FULL);
                }
            } else if (t > SETTLE + SAIL - STEADY && t <= SETTLE + SAIL) {
                double down = rest[0] / rest[1] - pitch;
                acc[0] += down;
                acc[1] += SailingGameTestsHeel.rollDegrees(r);
                acc[2] += r.runtime().shipFrameVelocity(r.ship(), new Vector3d()).z;
                acc[3]++;
                acc[4] = Math.max(acc[4], down);
                acc[5] = Math.min(acc[5], down);
            }
            if (t % 20 == 0) {
                Constants.LOG.info("[trim test] {} t={} pitch {} roll {} fwd {}", label, t, String.format(Locale.ROOT, "%.2f", pitch),
                        String.format(Locale.ROOT, "%.2f", SailingGameTestsHeel.rollDegrees(r)),
                        String.format(Locale.ROOT, "%.2f", r.runtime().shipFrameVelocity(r.ship(), new Vector3d()).z));
            }
        });
        h.runAfterDelay(SETTLE + SAIL + 1, () -> {
            WindOverride.clear(dim);
            h.assertTrue(!r.ship().isRemoved() && acc[3] > 0, label + ": the ship is gone");
            double n = acc[3];
            Trim res = new Trim(label, rest[0] / rest[1], acc[0] / n, acc[4], acc[5], acc[1] / n, acc[2] / n, r.ship().mass(),
                    r.runtime().sailCount(), hull[0] + " | " + moments(r));
            Constants.LOG.info("[trim table] {}", res.row());
            double max = SailingConfig.MAX_PITCH_DEGREES.get();
            h.assertTrue(res.speed() > 0.3, label + ": makes no way before the wind; " + res.row());
            h.assertTrue(res.steadyPitch() >= -MAX_BOW_UP && res.steadyPitch() <= max,
                    label + ": steady trim " + res.steadyPitch() + " deg bow down, not in -" + MAX_BOW_UP + ".." + max + "; " + res.row());
            h.succeed();
        });
    }

    private static final String BATCH = "pirates_n_ships_sailing_trim_";

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "starter_sloop")
    public static void theStarterSloopTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.STARTER_SLOOP_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "starter_sloop_basic")
    public static void theBasicSloopTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.STARTER_SLOOP_BASIC_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "navy_sloop")
    public static void theNavySloopTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.NAVY_SLOOP_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "pirate_sloop")
    public static void thePirateSloopTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.PIRATE_SLOOP_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "brig")
    public static void theBrigTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.BRIG_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "navy_brig")
    public static void theNavyBrigTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.NAVY_BRIG_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "pirate_brig")
    public static void thePirateBrigTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.PIRATE_BRIG_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "cutter")
    public static void theCutterTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.CUTTER_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "navy_cutter")
    public static void theNavyCutterTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.NAVY_CUTTER_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "pirate_cutter")
    public static void thePirateCutterTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.PIRATE_CUTTER_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "merchant_cog")
    public static void theMerchantCogTrimsLittleUnderFullSail(GameTestHelper h) {
        run(h, ShipTemplates.MERCHANT_COG_ID);
    }
}
