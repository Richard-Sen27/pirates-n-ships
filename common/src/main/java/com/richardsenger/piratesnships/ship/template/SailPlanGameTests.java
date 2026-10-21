package com.richardsenger.piratesnships.ship.template;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.sailing.SailingConfig;
import com.richardsenger.piratesnships.sailing.block.CleatBlockEntity;
import com.richardsenger.piratesnships.sailing.force.SailTrim;
import com.richardsenger.piratesnships.sailing.force.SailType;
import com.richardsenger.piratesnships.sailing.ship.SailingRuntime;
import com.richardsenger.piratesnships.sailing.ship.SailingRuntimes;
import com.richardsenger.piratesnships.sailing.wind.WindOverride;
import com.richardsenger.piratesnships.sailing.wind.WindParams;
import com.richardsenger.piratesnships.sailing.wind.WindSample;
import com.richardsenger.piratesnships.ship.ShipTestCleanup;
import com.richardsenger.piratesnships.ship.assembly.AssemblyResult;
import com.richardsenger.piratesnships.ship.assembly.ShipHelm;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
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
 * SHIP5 sail plan GameTests (docs/design.md §4.1 "Fuller sail plans on every template, with jibs"): every shipped
 * template placed bow north in a 160 × 160 basin and assembled, then
 * <ol>
 *   <li><b>the audit:</b> every stay its definition names ({@link ShipTemplate#stays}) heads a triangular sail in the
 *       sailing runtime, and its head cleat carries the cloth the renderer draws ({@link CleatBlockEntity#cloth});</li>
 *   <li><b>a beam reach</b> in wind {@value #MODERATE} under all sail for {@value #REACH} ticks: the mean forward speed
 *       and heel over the last {@value #STEADY} ticks (SH3's measuring style);</li>
 *   <li><b>the strongest wind</b> the wind model makes ({@link #STRONGEST}) on the same beam for {@value #GALE} ticks:
 *       the steady heel (the mean over the last {@value #GALE_STEADY} ticks) must stay within
 *       {@code stability.max_heel_degrees}; the largest is logged. A hull pressed this hard is held by the righting
 *       model's fade below the cap ({@code RightingModel.limitHeel}), not by her sail area: the cutter's steady heel
 *       there is 23 to 24 degrees with 81 blocks² of sail and with 87 alike, and her largest swings between 24.1 and 25.6
 *       degrees from run to run (SHIP5, docs/audit/sail-plans.md), so the largest is the stability model's to bound.</li>
 * </ol>
 * Each run logs one {@code [sail plan]} line with the sails (type and area), the speeds and heels
 * (docs/audit/sail-plans.md has the table before and after SHIP5). The wind override is level-wide and the ships are
 * under sail, so every test has its own batch.
 */
public final class SailPlanGameTests {

    private static final int SIZE = 160;
    private static final int SEA_TOP = 13;
    private static final int SET = 100;
    private static final int REACH = 400;
    /** Short enough that the fastest hull (the cutter, 9 to 12 blocks/s) stays clear of the basin's north wall. */
    private static final int GALE = 200;
    private static final int GALE_STEADY = 60;
    private static final int STEADY = 100;
    private static final int END = SET + REACH + GALE;
    static final double MODERATE = 6.0;
    /** The strongest wind the wind model produces: a full thunderstorm at the peak of the strongest gust (SH1). */
    static final double STRONGEST = WindParams.DEFAULTS.maxStrength() * WindParams.DEFAULTS.thunderMultiplier()
            * (1.0 + WindParams.DEFAULTS.gustStrength());

    private SailPlanGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(SailPlanGameTests.class);
    }

    /** 160 × 160 stone basin (floor y 1, walls at the edges), water y 2..{@value #SEA_TOP}. */
    private static void basin(GameTestHelper h) {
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

    private static String fmt(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }

    /** The audit's view of one stay: whether it heads a sail in the runtime and has its cloth, and the sail's area. */
    private record Audit(BlockPos head, boolean sail, boolean cloth, double area, String type, SailTrim trim) {
        String text() {
            return head.toShortString() + (sail ? " " + type + " " + fmt(area) : " NO SAIL") + (cloth ? "" : " NO CLOTH")
                    + " " + (trim == null ? "-" : trim.getSerializedName());
        }
    }

    static void run(GameTestHelper h, ResourceLocation id) {
        basin(h);
        ShipTemplate template = ShipTemplates.DEFAULTS.get(id);
        if (template == null) throw new GameTestAssertException("no default template " + id);
        ShipTemplatePlacer.Result r = ShipTemplatePlacer.place(h.getLevel(), id, h.absolutePos(new BlockPos(SIZE / 2, SEA_TOP + 1, SIZE - 6)),
                Direction.NORTH, true, true, null);
        AssemblyResult a = r.assembly();
        if (a == null || a.shipId() == null) throw new GameTestAssertException(id + " not placed and assembled: " + r.outcome() + " " + a);
        ShipTestCleanup.track(h, a.shipId());
        ShipBody ship = SableShips.byId(h.getLevel(), a.shipId());
        if (ship == null) throw new GameTestAssertException("no ship body");
        ServerLevel level = h.getLevel();
        String dim = level.dimension().location().toString();
        BlockPos helm = template.helm().orElseThrow();
        List<Audit> audit = new ArrayList<>();
        StringBuilder sails = new StringBuilder();
        double[] area = {0, 0}; // square, triangular
        // reach: speed sum, heel sum, samples, max |heel|; gale: speed sum, heel sum, samples, max |heel|
        double[] reach = new double[4];
        double[] gale = new double[4];
        h.onEachTick(() -> {
            long t = h.getTick();
            SailingRuntime rt = SailingRuntimes.getOrCreate(ship);
            if (rt == null || ship.isRemoved()) return;
            if (t == SET - 1) {
                BlockPos steering = ShipHelm.steering(ship);
                for (ShipTemplate.Stay st : template.stays()) {
                    BlockPos head = steering.offset(st.head().subtract(helm));
                    boolean sail = rt.triangularSailAt(head) != null;
                    boolean cloth = level.getBlockEntity(head) instanceof CleatBlockEntity be && be.cloth() != null;
                    SailType type = rt.typeAt(head);
                    audit.add(new Audit(st.head(), sail, cloth, rt.areaAt(head), type == null ? "-" : type.toString(), rt.trimAt(head)));
                }
                for (BlockPos p : rt.sailPositions()) {
                    boolean square = rt.squareSailAt(p) != null;
                    area[square ? 0 : 1] += rt.areaAt(p);
                    BlockPos tp = p.subtract(steering).offset(helm);
                    sails.append(square ? "square" : rt.boomedSails().stream().anyMatch(b -> b.head().equals(p)) ? "boomed" : "triangle")
                            .append(' ').append(fmt(rt.areaAt(p))).append(" at ").append(tp.toShortString()).append("; ");
                }
            }
            double hd = rt.headingDegrees(ship);
            if (t >= SET && t < END) {
                WindOverride.set(dim, WindSample.normalizeDegrees(hd + 90.0), t < SET + REACH ? MODERATE : STRONGEST, level.getGameTime() + 40);
            }
            if (t == SET) {
                for (BlockPos p : rt.sailPositions()) SailingRuntimes.setTrim(level, p, SailTrim.FULL);
            }
            double heel = Math.abs(BrigTrimGameTests.attitude(ship)[0]);
            double fwd = rt.shipFrameVelocity(ship, new Vector3d()).z;
            if (t > SET && t < SET + REACH) {
                reach[3] = Math.max(reach[3], heel);
                if (t >= SET + REACH - STEADY) {
                    reach[0] += fwd;
                    reach[1] += heel;
                    reach[2]++;
                }
            } else if (t >= SET + REACH && t < END) {
                gale[3] = Math.max(gale[3], heel);
                if (t >= END - GALE_STEADY) {
                    gale[0] += fwd;
                    gale[1] += heel;
                    gale[2]++;
                }
            }
            if (t % 40 == 0) {
                Constants.LOG.info("[sail plan test] {} t={} heel {} fwd {}", id.getPath(), t, fmt(heel), fmt(fwd));
            }
        });
        h.runAtTickTime(END + 1, () -> {
            WindOverride.clear(dim);
            h.assertTrue(!ship.isRemoved() && reach[2] > 0 && gale[2] > 0, id.getPath() + ": the ship is gone");
            String auditText = String.join(", ", audit.stream().map(Audit::text).toList());
            Constants.LOG.info("[sail plan] {} | square {} + triangular {} = {} blocks² | reach {}: {} blocks/s, heel {} (most {}) | "
                            + "gale {}: {} blocks/s, heel {} (most {}) | mass {} | sails: {}| stays: {}",
                    id.getPath(), fmt(area[0]), fmt(area[1]), fmt(area[0] + area[1]), fmt(MODERATE), fmt(reach[0] / reach[2]),
                    fmt(reach[1] / reach[2]), fmt(reach[3]), fmt(STRONGEST), fmt(gale[0] / gale[2]), fmt(gale[1] / gale[2]),
                    fmt(gale[3]), fmt(ship.mass()), sails, auditText.isEmpty() ? "none" : auditText);
            for (Audit au : audit) {
                h.assertTrue(au.sail(), id.getPath() + ": the stay headed at " + au.head().toShortString() + " makes no sail; " + auditText);
                h.assertTrue(au.cloth(), id.getPath() + ": the sail headed at " + au.head().toShortString() + " has no cloth; " + auditText);
            }
            // square-riggers make little way on a beam reach in a moderate wind (the cog 0.16, the sloops 0.25 blocks/s before SHIP5)
            h.assertTrue(reach[0] / reach[2] > 0.1, id.getPath() + ": makes no way on a beam reach: " + fmt(reach[0] / reach[2]));
            double max = SailingConfig.MAX_HEEL_DEGREES.get();
            h.assertTrue(reach[3] <= max && gale[1] / gale[2] <= max, id.getPath() + ": heeled past " + max + "°: " + fmt(reach[3])
                    + " on the reach, " + fmt(gale[1] / gale[2]) + " steady in the strongest wind (most " + fmt(gale[3]) + ")");
            h.succeed();
        });
    }

    private static final String BATCH = "pirates_n_ships_ship_sail_plan_";
    private static final int TIMEOUT = END + 40;

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "starter_sloop")
    public static void theStarterSloopsSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.STARTER_SLOOP_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "starter_sloop_basic")
    public static void theBasicSloopsSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.STARTER_SLOOP_BASIC_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "navy_sloop")
    public static void theNavySloopsSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.NAVY_SLOOP_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "pirate_sloop")
    public static void thePirateSloopsSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.PIRATE_SLOOP_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "brig")
    public static void theBrigsSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.BRIG_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "navy_brig")
    public static void theNavyBrigsSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.NAVY_BRIG_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "pirate_brig")
    public static void thePirateBrigsSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.PIRATE_BRIG_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "cutter")
    public static void theCuttersSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.CUTTER_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "navy_cutter")
    public static void theNavyCuttersSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.NAVY_CUTTER_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "pirate_cutter")
    public static void thePirateCuttersSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.PIRATE_CUTTER_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = TIMEOUT, batch = BATCH + "merchant_cog")
    public static void theMerchantCogsSailPlan(GameTestHelper h) {
        run(h, ShipTemplates.MERCHANT_COG_ID);
    }
}
