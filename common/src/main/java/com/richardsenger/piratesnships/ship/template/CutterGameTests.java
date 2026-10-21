package com.richardsenger.piratesnships.ship.template;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.combat.cannon.CannonBlock;
import com.richardsenger.piratesnships.combat.cannon.CannonLoad;
import com.richardsenger.piratesnships.combat.cannon.SwivelGunBlock;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.law.flag.Faction;
import com.richardsenger.piratesnships.sailing.SailingConfig;
import com.richardsenger.piratesnships.sailing.block.BoomBlock;
import com.richardsenger.piratesnships.sailing.force.SailTrim;
import com.richardsenger.piratesnships.sailing.force.SailTypes;
import com.richardsenger.piratesnships.sailing.sail.BoomRules;
import com.richardsenger.piratesnships.sailing.ship.SailingRuntime;
import com.richardsenger.piratesnships.sailing.ship.SailingRuntimes;
import com.richardsenger.piratesnships.sailing.wind.WindOverride;
import com.richardsenger.piratesnships.sailing.wind.WindSample;
import com.richardsenger.piratesnships.ship.ShipTestCleanup;
import com.richardsenger.piratesnships.ship.assembly.AssemblyResult;
import com.richardsenger.piratesnships.ship.assembly.ShipHelm;
import com.richardsenger.piratesnships.ship.hull.runtime.HullRuntime;
import com.richardsenger.piratesnships.ship.hull.runtime.HullRuntimes;
import com.richardsenger.piratesnships.ship.rigging.RailingLatchBlock;
import com.richardsenger.piratesnships.ship.rigging.RatlineNets;
import com.richardsenger.piratesnships.ship.rigging.RiggingContent;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import com.richardsenger.piratesnships.station.StationContent;
import com.richardsenger.piratesnships.station.lookout.CrowsNestBlock;
import com.richardsenger.piratesnships.station.lookout.Lookouts;
import com.richardsenger.piratesnships.worldsim.lane.Lane;
import com.richardsenger.piratesnships.worldsim.materialize.Materializer;
import com.richardsenger.piratesnships.worldsim.materialize.VoyageCrew;
import com.richardsenger.piratesnships.worldsim.materialize.VoyageGuns;
import com.richardsenger.piratesnships.worldsim.navy.NavyConfig;
import com.richardsenger.piratesnships.worldsim.raid.RaidConfig;
import com.richardsenger.piratesnships.worldsim.voyage.Voyage;
import com.richardsenger.piratesnships.worldsim.voyage.VoyageData;
import com.richardsenger.piratesnships.worldsim.voyage.VoyageEnd;
import com.richardsenger.piratesnships.worldsim.voyage.VoyageKind;
import com.richardsenger.piratesnships.worldsim.voyage.Voyages;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The cutter (SHIP4a, art/schematics/cutter.py, {@code CutterLayoutTest} for the layout rules) in a world: placed and
 * assembled facing north and east with her nets strung and her two sails rigged by the placer, the helm where the
 * definition says and the waterline row on the surface; at rest upright at her waterline row; on a beam reach on either
 * tack the boom sheets out to leeward and she makes way; every station, the guns' and swivels' places, the door and
 * both hatches reachable on foot from the helm (on the structure placed on land); a navy patrol materialised on her when
 * the cutter's weight is the only one (guns loaded, the locker stocked, the lookout in the nest); and the shipwright
 * sells the cutter, never the armed ones. The net climb to the nest is {@code ShipNetClimbGameTests}. Every test has its
 * own batch.
 */
public final class CutterGameTests {

    private static final String BATCH = "pirates_n_ships_ship_cutter_";
    private static final String CONFIG_BATCH = "pirates_n_ships_config_ship_cutter_";
    /** Water y 2..SURFACE in the 48 basin. */
    private static final int SURFACE = 8;
    private static final int SETTLE = 200, MEASURE_FROM = 160;
    private static final BlockPos HELM = ShipTemplates.CUTTER_HELM;
    /**
     * Her draught: rows under water amidships, from the keel's bottom. The template's waterline row 3 (the wale) at the
     * surface: the keel, the bottom and the lower hold row under water and the surface half a row to a row and a quarter
     * over the wale's bottom, the brig's bounds (BrigTrimGameTests); measured 3.60 (armed 3.70), the main deck 0.4 over the
     * water.
     */
    private static final double MIN_ROWS = ShipTemplates.CUTTER_WATERLINE + 0.5, MAX_ROWS = ShipTemplates.CUTTER_WATERLINE + 1.25;
    private static final double MAX_REST_ANGLE = 2.0;

    private CutterGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(CutterGameTests.class);
    }

    // ------------------------------------------------------------------ fixtures

    /** A 48 × 48 basin: stone floor, water y 2..SURFACE, no barrier ceiling up to y 40 (the masthead's nest). */
    private static void basin(GameTestHelper h) {
        for (int x = 0; x < 48; x++) {
            for (int z = 0; z < 48; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                boolean wall = x == 0 || x == 47 || z == 0 || z == 47;
                for (int y = 2; y <= SURFACE + 1; y++) {
                    h.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE : y <= SURFACE ? Blocks.WATER : Blocks.AIR);
                }
                for (int y = SURFACE + 2; y <= 40; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (h.getBlockState(p).is(Blocks.BARRIER)) h.setBlock(p, Blocks.AIR);
                }
            }
        }
    }

    /** The cutter {@code id} placed and assembled in the basin, bow north. */
    private static ShipBody cutter(GameTestHelper h, ResourceLocation id) {
        basin(h);
        ShipTemplatePlacer.Result r = ShipTemplatePlacer.place(h.getLevel(), id, h.absolutePos(new BlockPos(24, SURFACE + 1, 40)),
                Direction.NORTH, true, true, null);
        AssemblyResult a = r.assembly();
        if (a == null || a.shipId() == null) throw new GameTestAssertException(id + " not placed and assembled: " + r.outcome() + " " + a);
        ShipTestCleanup.track(h, a.shipId());
        ShipBody ship = SableShips.byId(h.getLevel(), a.shipId());
        if (ship == null) throw new GameTestAssertException("no ship body");
        return ship;
    }

    /** The plot cell of template cell {@code t} on a cutter placed bow north (assembly only translates). */
    private static BlockPos plot(ShipBody ship, BlockPos t) {
        return ShipHelm.steering(ship).offset(t.subtract(HELM));
    }

    private static int count(ShipBody ship, ServerLevel level, java.util.function.Predicate<BlockState> what) {
        int n = 0;
        for (BlockPos p : ship.plotBlocks()) if (what.test(level.getBlockState(p))) n++;
        return n;
    }

    private static int heldLatches(ShipBody ship, ServerLevel level) {
        int held = 0;
        for (BlockPos p : ship.plotBlocks()) {
            if (level.getBlockState(p).getBlock() instanceof RailingLatchBlock && RatlineNets.netsOf(level, p).size() == 1) held++;
        }
        return held;
    }

    private static String fmt(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }

    private static final BlockPos MAIN_HEAD = ShipTemplates.CUTTER_STAYS.get(0).head();
    private static final BlockPos JIB_HEAD = ShipTemplates.CUTTER_STAYS.get(1).head();
    private static final BlockPos BOOM = new BlockPos(3, 10, 9);

    /** Her three sails in the sailing runtime (SHIP5): the boomed mainsail (60 blocks²), the jib (45.5) and the staysail (22). */
    private static void assertSails(GameTestHelper h, ShipBody ship) {
        SailingRuntime rt = SailingRuntimes.getOrCreate(ship);
        h.assertTrue(rt != null && rt.sailCount() == 3, "sails " + (rt == null ? "-" : rt.sailPositions()));
        h.assertTrue(rt.boomedSails().size() == 1, "boomed sails " + rt.boomedSails().size());
        BlockPos main = plot(ship, MAIN_HEAD), jib = plot(ship, JIB_HEAD);
        h.assertTrue(rt.typeAt(main) == SailTypes.BOOMED && rt.areaAt(main) == 60.0, "mainsail " + rt.typeAt(main) + " " + rt.areaAt(main));
        h.assertTrue(rt.typeAt(jib) == SailTypes.FORE_AND_AFT && rt.areaAt(jib) == 45.5, "jib " + rt.typeAt(jib) + " " + rt.areaAt(jib));
    }

    // ------------------------------------------------------------------ placing and assembling

    /**
     * The cutter placed and assembled facing north: the waterline row on the surface, every template block and every net
     * cell in the ship and none left in the world, the helm where the definition says; her six nets strung (every latch
     * holds one), and her two sails rigged by the placer: a boomed mainsail and a jib.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 200, batch = BATCH + "north")
    public static void theCutterPlacesAndAssemblesFacingNorthWithHerSailsRigged(GameTestHelper h) {
        basin(h);
        ShipTemplatePlacer.Result r = ShipTemplatePlacer.place(h.getLevel(), ShipTemplates.CUTTER_ID,
                h.absolutePos(new BlockPos(24, SURFACE + 1, 40)), Direction.NORTH, false, true, null);
        AssemblyResult a = r.assembly();
        if (a != null && a.shipId() != null) ShipTestCleanup.track(h, a.shipId());
        h.assertTrue(r.outcome() == ShipTemplatePlacer.Outcome.PLACED, "outcome " + r.outcome() + " at " + r.where());
        h.assertTrue(r.rotation() == Rotation.NONE, "rotation " + r.rotation());
        h.assertTrue(r.surfaceY() == h.absolutePos(new BlockPos(0, SURFACE, 0)).getY(), "surface " + r.surfaceY());
        h.assertTrue(r.origin().getY() + ShipTemplates.CUTTER_WATERLINE == r.surfaceY(), "the waterline row is not at the surface");
        h.assertTrue(r.helm().equals(r.origin().offset(HELM)), "helm " + r.helm() + ", origin " + r.origin());
        h.assertTrue(r.blocks() == ShipOrderMath.CUTTER_BLOCKS, "blocks " + r.blocks());
        h.assertTrue(a != null && a.outcome() == AssemblyResult.Outcome.ASSEMBLED, "assembly " + a);
        ServerLevel level = h.getLevel();
        ShipBody ship = SableShips.byId(level, a.shipId());
        int cells = count(ship, level, s -> s.is(RiggingContent.NET_CELL.get()));
        h.assertTrue(a.count() == r.blocks() + cells, "assembled " + a.count() + " of " + r.blocks() + " blocks and " + cells + " net cells");
        h.assertTrue(cells > 30, "net cells " + cells);
        h.assertTrue(h.getLevel().getBlockState(r.helm()).isAir(), "the helm stayed in the world");
        h.assertTrue(heldLatches(ship, level) == 6, "latches holding a net: " + heldLatches(ship, level));
        h.runAtTickTime(20, () -> {
            assertSails(h, ship);
            h.succeed();
        });
    }

    /**
     * The armed navy cutter placed and assembled facing east (turned a quarter clockwise): assembled whole with her nets
     * and both sails, her two guns, two swivels and the crow's nest aboard.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 200, batch = BATCH + "east")
    public static void theArmedCutterPlacesAndAssemblesFacingEast(GameTestHelper h) {
        basin(h);
        ShipTemplatePlacer.Result r = ShipTemplatePlacer.place(h.getLevel(), ShipTemplates.NAVY_CUTTER_ARMED_ID,
                h.absolutePos(new BlockPos(4, SURFACE + 1, 24)), Direction.EAST, true, true, null);
        AssemblyResult a = r.assembly();
        if (a != null && a.shipId() != null) ShipTestCleanup.track(h, a.shipId());
        h.assertTrue(r.outcome() == ShipTemplatePlacer.Outcome.PLACED, "outcome " + r.outcome() + " at " + r.where());
        h.assertTrue(r.rotation() == Rotation.CLOCKWISE_90, "rotation " + r.rotation());
        h.assertTrue(a != null && a.outcome() == AssemblyResult.Outcome.ASSEMBLED, "assembly " + a);
        ServerLevel level = h.getLevel();
        ShipBody ship = SableShips.byId(level, a.shipId());
        int cells = count(ship, level, s -> s.is(RiggingContent.NET_CELL.get()));
        h.assertTrue(a.count() == r.blocks() + cells, "assembled " + a.count() + " of " + r.blocks() + " blocks and " + cells + " net cells");
        h.assertTrue(heldLatches(ship, level) == 6, "latches holding a net: " + heldLatches(ship, level));
        h.assertTrue(count(ship, level, s -> s.getBlock() instanceof CannonBlock && CannonBlock.isMaster(s)) == 2, "guns");
        h.assertTrue(count(ship, level, s -> s.getBlock() instanceof SwivelGunBlock) == 2, "swivels");
        h.assertTrue(count(ship, level, s -> s.getBlock() instanceof CrowsNestBlock) == 1, "no nest");
        h.runAtTickTime(20, () -> {
            SailingRuntime rt = SailingRuntimes.getOrCreate(ship);
            h.assertTrue(rt != null && rt.sailCount() == 3 && rt.boomedSails().size() == 1,
                    "sails " + (rt == null ? "-" : rt.sailPositions()));
            // CAN4b: both guns are held by their gun ports alone, no rope on them
            for (BlockPos p : ship.plotBlocks()) {
                if (CannonBlock.isMaster(level.getBlockState(p))) {
                    h.assertTrue(com.richardsenger.piratesnships.combat.cannon.CannonWheels.heldByItsPort(level, p),
                            "the gun at " + p + " is not held by its port alone");
                }
            }
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ afloat

    /**
     * At rest (SHIP2's measure): settled for 200 ticks she floats at her waterline row ({@link #MIN_ROWS}..{@link #MAX_ROWS}
     * rows under water amidships), roll and pitch within 2 degrees over the last 40 ticks, the hold dry.
     */
    private static void floatsUpright(GameTestHelper h, ResourceLocation id) {
        ShipBody ship = cutter(h, id);
        double[] max = {0, 0};
        h.onEachTick(() -> {
            if (h.getTick() < MEASURE_FROM || h.getTick() > SETTLE || ship.isRemoved()) return;
            double[] at = BrigTrimGameTests.attitude(ship);
            max[0] = Math.max(max[0], Math.abs(at[0]));
            max[1] = Math.max(max[1], Math.abs(at[1]));
        });
        h.runAtTickTime(SETTLE + 1, () -> {
            double water = h.absolutePos(new BlockPos(0, SURFACE, 0)).getY() + 1.0;
            BlockPos keel = plot(ship, new BlockPos(3, 0, 11));
            double rows = water - ship.toWorld(Vec3.atLowerCornerOf(keel)).y;
            double deck = ship.toWorld(Vec3.atLowerCornerOf(plot(ship, new BlockPos(3, 4, 11)))).y - water;
            Vector3d com = new Vector3d();
            ship.centerOfMass(com);
            HullRuntime hull = HullRuntimes.get(h.getLevel(), ship.id());
            double inside = hull == null ? -1 : hull.simulation().totalVolume();
            Constants.LOG.info("[SHIP4a] {} at rest after {} ticks: {} rows under water, main deck {} over the water, |roll| {}°, "
                            + "|pitch| {}° (ticks {}..{}), mass {} kpg, centre of mass {} rows over the keel bottom, {} across, {} along; "
                            + "water inside {}", id.getPath(), SETTLE, fmt(rows), fmt(deck), fmt(max[0]), fmt(max[1]), MEASURE_FROM, SETTLE,
                    fmt(ship.mass()), fmt(com.y - keel.getY()), fmt(com.x - keel.getX() - 0.5), fmt(com.z - keel.getZ()), fmt(inside));
            h.assertTrue(rows >= MIN_ROWS && rows <= MAX_ROWS, id.getPath() + ": " + rows + " rows under water, not " + MIN_ROWS + ".." + MAX_ROWS);
            h.assertTrue(max[0] <= MAX_REST_ANGLE && max[1] <= MAX_REST_ANGLE, id.getPath() + ": not upright: roll " + max[0] + "°, pitch " + max[1] + "°");
            h.assertTrue(inside == 0.0, id.getPath() + ": water in the hull " + inside);
            h.succeed();
        });
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = SETTLE + 40, batch = BATCH + "rest")
    public static void theCutterFloatsUprightAtHerWaterline(GameTestHelper h) {
        floatsUpright(h, ShipTemplates.CUTTER_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = SETTLE + 40, batch = BATCH + "rest_armed")
    public static void theArmedCutterFloatsUprightAtHerWaterline(GameTestHelper h) {
        floatsUpright(h, ShipTemplates.PIRATE_CUTTER_ARMED_ID);
    }

    /**
     * On a beam reach on each tack (the 160 basin, wind 6 on the beam, both sails set, the boom trimmed by the ship as
     * {@code sailing.boom_auto_trim} does): the boom sheets out to leeward and she makes way; the wind brought round to the
     * other beam swings the boom across and she makes way again; her heel stays within {@code stability.max_heel_degrees}
     * and no water comes in.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 900, batch = BATCH + "reach")
    public static void theBoomSheetsOnBothTacksAndSheSailsOnABeamReach(GameTestHelper h) {
        int seaTop = 13;
        for (int x = 0; x < 160; x++) {
            for (int z = 0; z < 160; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                boolean wall = x == 0 || x == 159 || z == 0 || z == 159;
                for (int y = 2; y <= seaTop + 1; y++) {
                    h.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE : y <= seaTop ? Blocks.WATER : Blocks.AIR);
                }
            }
        }
        ShipTemplatePlacer.Result r = ShipTemplatePlacer.place(h.getLevel(), ShipTemplates.CUTTER_ID,
                h.absolutePos(new BlockPos(80, seaTop + 1, 150)), Direction.NORTH, true, true, null);
        AssemblyResult a = r.assembly();
        if (a == null || a.shipId() == null) throw new GameTestAssertException("not assembled: " + r.outcome() + " " + a);
        ShipTestCleanup.track(h, a.shipId());
        ShipBody ship = SableShips.byId(h.getLevel(), a.shipId());
        ServerLevel level = h.getLevel();
        String dim = level.dimension().location().toString();
        int setAt = 60, tackAt = setAt + 300, endAt = tackAt + 300;
        double[] speed = {0, 0};
        int[] sheet = {-1, -1};
        double[] heel = {0};
        h.onEachTick(() -> {
            long t = h.getTick();
            SailingRuntime rt = SailingRuntimes.getOrCreate(ship);
            if (rt == null || ship.isRemoved()) return;
            double hd = rt.headingDegrees(ship);
            if (t >= setAt && t < endAt) {
                WindOverride.set(dim, WindSample.normalizeDegrees(hd + (t < tackAt ? 90.0 : -90.0)), 6.0, level.getGameTime() + 40);
            }
            if (t == setAt) for (BlockPos p : rt.sailPositions()) SailingRuntimes.setTrim(level, p, SailTrim.FULL);
            if (t > setAt) heel[0] = Math.max(heel[0], Math.abs(BrigTrimGameTests.attitude(ship)[0]));
            if (t == tackAt - 1 || t == endAt - 1) {
                int i = t < tackAt ? 0 : 1;
                speed[i] = rt.shipFrameVelocity(ship, new Vector3d()).length();
                BlockState b = level.getBlockState(plot(ship, BOOM));
                sheet[i] = b.getBlock() instanceof BoomBlock ? b.getValue(BoomBlock.SHEET) : -1;
            }
        });
        h.runAtTickTime(endAt + 1, () -> {
            WindOverride.clear(dim);
            HullRuntime hull = HullRuntimes.get(level, ship.id());
            double water = hull == null ? -1 : hull.simulation().totalVolume();
            Constants.LOG.info("[SHIP4a] cutter on a beam reach (wind 6): {} blocks/s with the boom at sheet {} on the first tack, "
                    + "{} blocks/s at sheet {} on the other; heel at most {}°; water inside {}", fmt(speed[0]), sheet[0], fmt(speed[1]),
                    sheet[1], fmt(heel[0]), fmt(water));
            h.assertTrue(sheet[0] >= 0 && sheet[0] != BoomRules.CENTRE, "the boom is not sheeted out on the first tack: " + sheet[0]);
            h.assertTrue(sheet[1] == BoomRules.mirror(sheet[0]), "the boom did not go across: " + sheet[0] + " then " + sheet[1]);
            h.assertTrue(speed[0] > 0.3 && speed[1] > 0.3, "she makes no way on the reach: " + speed[0] + ", " + speed[1] + " blocks/s");
            h.assertTrue(heel[0] <= SailingConfig.MAX_HEEL_DEGREES.get(), "heeled " + heel[0] + "°");
            h.assertTrue(water == 0.0, "water in the hull: " + water);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ crew

    /** The structure {@code structure} placed on land in the test area at relative {@code at}, its nets strung and stays rigged. */
    private static BlockPos onLand(GameTestHelper h, String structure, BlockPos at) {
        ServerLevel level = h.getLevel();
        StructureTemplate t = level.getStructureManager().get(Constants.id("ships/" + structure)).orElse(null);
        if (t == null) throw new GameTestAssertException("no " + structure + " structure");
        BlockPos origin = h.absolutePos(at);
        Vec3i size = t.getSize();
        for (int x = -2; x <= size.getX() + 1; x++) {
            for (int z = -2; z <= size.getZ() + 1; z++) {
                for (int y = 0; y <= size.getY() + 4; y++) {
                    BlockPos p = origin.offset(x, y, z);
                    if (level.getBlockState(p).is(Blocks.BARRIER)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        t.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);
        ShipTemplate template = ShipTemplates.DEFAULTS.get(Constants.id(structure));
        ShipTemplatePlacer.stringNets(level, Constants.id(structure), template, Rotation.NONE, origin);
        h.assertTrue(ShipTemplatePlacer.rigStays(level, Constants.id(structure), template, Rotation.NONE, origin) == 3, "stays not rigged");
        return origin;
    }

    /**
     * The pathfinder on the armed cutter's structure placed on land (the world's doubles): from the helmsman's place every
     * station's hand's place (winch, capstan, pump), both gun crews' places and the cells before the swivels, the cabin
     * door (the crew does not open doors), the cell over each hatch and the feet of the nets on the quarterdeck are reachable on
     * foot (the quarterdeck's two stairs).
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 100, batch = BATCH + "paths")
    public static void everyStationDoorAndHatchIsReachableFromTheHelm(GameTestHelper h) {
        BlockPos origin = onLand(h, "navy_cutter_armed", new BlockPos(20, 1, 12));
        ServerLevel level = h.getLevel();
        CrewMember c = StationContent.CREW_MEMBER.get().create(level);
        if (c == null) throw new GameTestAssertException("no crew member");
        Vec3 at = Vec3.atBottomCenterOf(origin.offset(3, 8, 17));
        c.moveTo(at.x, at.y, at.z, 0, 0);
        c.setStationary(true);
        level.addFreshEntity(c);
        Map<String, BlockPos> targets = new LinkedHashMap<>();
        targets.put("winch (its hand's place)", new BlockPos(4, 5, 9));
        targets.put("capstan (its hand's place)", new BlockPos(3, 5, 5));
        targets.put("pump (its hand's place)", new BlockPos(4, 5, 12));
        targets.put("port gun's crew", new BlockPos(1, 5, 9));
        targets.put("starboard gun's crew", new BlockPos(5, 5, 9));
        targets.put("port swivel (before it)", new BlockPos(1, 8, 18));
        targets.put("starboard swivel (before it)", new BlockPos(5, 8, 18));
        targets.put("cabin door (before it)", new BlockPos(3, 5, 13));
        targets.put("fore hatch", new BlockPos(3, 5, 7));
        targets.put("cargo hatch", new BlockPos(3, 5, 12));
        targets.put("port net foot", new BlockPos(1, 8, 14));
        targets.put("starboard net foot", new BlockPos(5, 8, 18));
        h.runAfterDelay(10, () -> {
            c.setOnGround(true);
            List<String> unreachable = new ArrayList<>();
            for (Map.Entry<String, BlockPos> e : targets.entrySet()) {
                c.getNavigation().stop();
                Path p = c.getNavigation().createPath(origin.offset(e.getValue()), 1);
                if (p == null || !p.canReach()) unreachable.add(e.getKey() + " " + e.getValue().toShortString()
                        + (p == null ? " (no path)" : " (ends at " + p.getEndNode().asBlockPos().subtract(origin).toShortString() + ")"));
            }
            c.discard();
            h.assertTrue(unreachable.isEmpty(), "not reachable from the helm: " + unreachable);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ the world simulation and the shipwright

    /**
     * With the cutter's weight the only one ({@code world_simulation.navy.sloop_weight} and {@code brig_weight} 0), a
     * patrol always picks the navy cutter, and with {@code world_simulation.raids} the same, a raider the pirate cutter;
     * a navy patrol on her materialises in the basin by the world simulation's own placement: both guns loaded from a
     * stocked shot locker, her nest manned by a lookout, her sails rigged.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 200, batch = CONFIG_BATCH + "patrol")
    public static void aNavyPatrolSailsTheCutterWhenItsWeightIsTheOnlyOne(GameTestHelper h) {
        ConfigOverrides.during(h, NavyConfig.SLOOP_WEIGHT, 0);
        ConfigOverrides.during(h, NavyConfig.BRIG_WEIGHT, 0);
        ConfigOverrides.during(h, NavyConfig.CUTTER_WEIGHT, 1);
        ConfigOverrides.during(h, RaidConfig.SLOOP_WEIGHT, 0);
        ConfigOverrides.during(h, RaidConfig.BRIG_WEIGHT, 0);
        ConfigOverrides.during(h, RaidConfig.CUTTER_WEIGHT, 3);
        RandomSource rng = RandomSource.create(42);
        for (int i = 0; i < 20; i++) {
            ResourceLocation navy = NavyConfig.pickTemplate(rng), pirate = RaidConfig.pickTemplate(rng);
            h.assertTrue(navy.equals(ShipTemplates.NAVY_CUTTER_ARMED_ID), "a patrol picked " + navy);
            h.assertTrue(pirate.equals(ShipTemplates.PIRATE_CUTTER_ARMED_ID), "a raider picked " + pirate);
        }
        basin(h);
        MinecraftServer server = h.getLevel().getServer();
        BlockPos m = h.absolutePos(new BlockPos(24, SURFACE, 24));
        List<Lane.Point> route = List.of(new Lane.Point(m.getX(), m.getZ() + 100), new Lane.Point(m.getX(), m.getZ() - 100));
        ResourceLocation from = Constants.id("gametest/ship4a_" + UUID.randomUUID().toString().substring(0, 8));
        Voyage v = Voyage.depart(UUID.randomUUID(), VoyageKind.PATROL, Faction.NAVY, NavyConfig.pickTemplate(rng), from, from, route,
                Map.of(), h.getLevel().getGameTime()).withProgress(100);
        VoyageData.get(server).put(v);
        ShipBody[] ship = new ShipBody[1];
        h.runAtTickTime(5, () -> {
            Materializer.Outcome o = Materializer.materialize(server, v.id());
            Voyage now = Voyages.get(server, v.id()).orElseThrow();
            now.shipId().ifPresent(id -> ShipTestCleanup.track(h, id));
            h.assertTrue(o == Materializer.Outcome.SPAWNED, "materialize: " + o);
            ship[0] = SableShips.byId(h.getLevel(), now.shipId().orElseThrow());
        });
        h.runAtTickTime(30, () -> {
            ServerLevel level = h.getLevel();
            List<BlockPos> guns = VoyageGuns.guns(level, ship[0]);
            List<BlockPos> lockers = VoyageGuns.lockers(level, ship[0]);
            h.assertTrue(guns.size() == 2, "guns " + guns.size());
            h.assertTrue(lockers.size() == 1, "lockers " + lockers.size());
            h.assertTrue(java.util.Arrays.stream(VoyageGuns.lockerOf(guns, lockers)).allMatch(i -> i == 0), "a gun out of the locker's reach");
            h.assertTrue(guns.stream().allMatch(g -> level.getBlockState(g).getValue(CannonBlock.LOAD) == CannonLoad.LOADED), "a gun is not loaded");
            h.assertTrue(level.getBlockEntity(lockers.get(0)) instanceof net.minecraft.world.Container box && !box.isEmpty(), "an empty locker");
            h.assertTrue(Lookouts.isManned(level, ship[0]), "no lookout in the nest");
            SailingRuntime rt = SailingRuntimes.getOrCreate(ship[0]);
            h.assertTrue(rt != null && rt.sailCount() == 3 && rt.boomedSails().size() == 1, "sails " + (rt == null ? "-" : rt.sailPositions()));
            Voyages.end(server, v.id(), VoyageEnd.CANCELLED);
            VoyageCrew.discard(level, v.id());
            h.succeed();
        });
    }

    /** The shipwright's list: the cutter at 250 doubloons, cheaper than both sloops; never the armed cutters. */
    @ModGameTest(template = GameTestTemplates.EMPTY_3, timeoutTicks = 20, batch = BATCH + "orders")
    public static void theShipwrightSellsTheCutterButNotTheArmedOnes(GameTestHelper h) {
        List<ShipOrders.Quote> quotes = ShipOrders.quotes(h.getLevel());
        ShipOrders.Quote cutter = quotes.stream().filter(q -> q.id().equals(ShipTemplates.CUTTER_ID)).findFirst().orElse(null);
        h.assertTrue(cutter != null, "no cutter among " + quotes.stream().map(ShipOrders.Quote::id).toList());
        h.assertTrue(cutter.price() == 250, "price " + cutter.price());
        for (ShipOrders.Quote q : quotes) {
            h.assertFalse(q.id().getPath().contains("armed"), "the shipwright sells " + q.id());
            if (q.id().getPath().contains("sloop")) h.assertTrue(q.price() > cutter.price(), q.id() + " costs " + q.price());
        }
        h.succeed();
    }
}
