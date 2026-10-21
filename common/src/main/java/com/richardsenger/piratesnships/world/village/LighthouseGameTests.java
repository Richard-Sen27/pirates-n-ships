package com.richardsenger.piratesnships.world.village;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.CoastBuilder;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.mob.harbor.HarborMasters;
import com.richardsenger.piratesnships.mob.village.ResidentPlan;
import com.richardsenger.piratesnships.mob.village.ResidentRegistry;
import com.richardsenger.piratesnships.mob.village.Residents;
import com.richardsenger.piratesnships.mob.village.VillagePlan;
import com.richardsenger.piratesnships.mob.village.VillageResident;
import com.richardsenger.piratesnships.mob.village.VillageRole;
import com.richardsenger.piratesnships.mob.village.VillagerConfig;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.WorldConfig;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import com.richardsenger.piratesnships.world.port.PortService;
import com.richardsenger.piratesnships.world.structure.DoorAccess;
import com.richardsenger.piratesnships.world.structure.HeadlandPath;
import com.richardsenger.piratesnships.world.structure.LighthouseSites;
import com.richardsenger.piratesnships.world.structure.PierExtensions;
import com.richardsenger.piratesnships.world.structure.PlanReport;
import com.richardsenger.piratesnships.world.structure.PortStructure;
import com.richardsenger.piratesnships.world.structure.RegionSchematic;
import com.richardsenger.piratesnships.world.structure.ShoreBuildings;
import com.richardsenger.piratesnships.world.structure.StructureLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Where the lighthouse stands (STR12c, design.md §10.1 "Where the lighthouse stands"; {@code LighthousePlanner}), on
 * {@link VillageLayoutGameTests}' beach and site.
 *
 * <ul>
 *     <li>{@link #everyVillageHasOneLighthouseWhereItsRollPutsIt}: over the layout seeds and forty more, every village
 *     has one lighthouse, standing where a placement puts it ({@link #placementOf}), the one the plan's report names;
 *     on the flat beach no headland (it falls back to the shore path).</li>
 *     <li>{@code placed<Placement>}: one seeded village per placement (the first seed from {@link #SEED_BASE} whose roll
 *     is that placement and whose plan keeps it), placed for real: the placement's own checks (the shore path on the
 *     sand, the tower on the mole standing on the floor over the water, the headland's tower above the sea with its
 *     footpath), the door walkable, a lamp post near the tower, the lamplighter at his post with the tower on his
 *     round; written as {@code str12c_<placement>_<seed>.schem}. The headland's beach has a bluff on the shore east of
 *     the dock head ({@link #bluff}).</li>
 * </ul>
 */
public final class LighthouseGameTests {

    /** The first seed tried for each placement's village. */
    static final long SEED_BASE = 9100L;
    /** How many seeds a placement's village is looked for in. */
    static final int SEED_TRIES = 40;
    /** The bluff's core and ring, in plan columns east of {@link VillageLayoutGameTests#PLAN_X} and inland of the shore. */
    /**
     * The headland village's site (its dock head's plan column) in the world, mod 16 (FIXHEAD): the alignment of the
     * full Fabric suite's arena that lost the lamp post beside the footpath where the post's column and its path cell
     * lay in different chunks. The fixture moves the beach, the bluff and the site onto it, so the test no longer
     * depends on where the arena lands.
     */
    static final int HEADLAND_SITE_X16 = 7, HEADLAND_SITE_Z16 = 3;
    static final int BLUFF_X0 = 30, BLUFF_X1 = 44, BLUFF_Z1 = 14, BLUFF_CORE = 2, BLUFF_CORE_RISE = 7, BLUFF_RING_RISE = 4;

    private LighthouseGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(LighthouseGameTests.class);
    }

    // --- what a layout's lighthouse is -----------------------------------------------------------------------------

    /** The layout's lighthouses (either design). */
    static List<StructureLayout.Piece> towers(StructureLayout layout) {
        List<StructureLayout.Piece> out = new ArrayList<>();
        for (StructureLayout.Piece p : layout.pieces()) {
            if (ShoreBuildings.isLighthouse(p.name())) out.add(p);
        }
        return out;
    }

    private static boolean touches(BoundingBox a, BoundingBox b) {
        return a.inflatedBy(1).intersects(b) && !a.intersects(b);
    }

    /**
     * The placement {@code tower} stands in, or null for none: <b>quay</b> beside the dock head, level with it;
     * <b>mole</b> beside a mole's box, level with the quay; <b>shore</b> beside a shore path, its foundation on the
     * path's bed row; <b>headland</b> beside no piece at all, its foundation at least {@code headland_min_rise} above the
     * sea surface {@code seaY}.
     */
    static LighthouseSites.Placement placementOf(StructureLayout layout, StructureLayout.Piece tower, int seaY) {
        BoundingBox t = tower.box();
        BoundingBox dock = layout.named("dock_head").get(0).box();
        if (touches(t, dock) && t.minY() == dock.minY()) return LighthouseSites.Placement.QUAY;
        // STR15: or beside the far end of the harbour front's quays, level with them
        for (StructureLayout.Piece p : layout.pieces()) {
            if (p != tower && com.richardsenger.piratesnships.world.structure.HarbourPlanner.QUAY_PIECES.contains(p.name())
                    && touches(t, p.box()) && t.minY() == dock.minY()) {
                return LighthouseSites.Placement.QUAY;
            }
        }
        boolean alone = true;
        for (StructureLayout.Piece p : layout.pieces()) {
            if (p == tower || !touches(t, p.box())) continue;
            alone = false;
            if (p.name().startsWith(ShoreBuildings.MOLE_PREFIX) && t.minY() == dock.minY()) return LighthouseSites.Placement.MOLE;
            if (p.name().startsWith("shore_path") && t.minY() == p.box().minY() - 1) return LighthouseSites.Placement.SHORE;
        }
        if (alone && t.minY() >= seaY + WorldConfig.LIGHTHOUSE_HEADLAND_MIN_RISE.get()) return LighthouseSites.Placement.HEADLAND;
        return null;
    }

    // --- the layouts -------------------------------------------------------------------------------------------------

    /**
     * Over the layout seeds and forty more (101 to 4040 by 101) on the flat beach: one lighthouse each, where the plan's
     * report says it went and where that placement puts it; no headland (the beach rises one block), so a headland roll
     * falls back to the shore path; every placement but the headland turns up.
     */
    @ModGameTest(timeoutTicks = 600)
    public static void everyVillageHasOneLighthouseWhereItsRollPutsIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = helper.absolutePos(BlockPos.ZERO).getY() + VillageLayoutGameTests.SEA_Y;
        List<Long> seeds = new ArrayList<>();
        for (long s : VillageLayoutGameTests.VILLAGE_SEEDS) seeds.add(s);
        for (long s = 101; s <= 4040; s += 101) seeds.add(s);
        Map<LighthouseSites.Placement, Integer> placed = new EnumMap<>(LighthouseSites.Placement.class);
        Map<LighthouseSites.Placement, Integer> rolled = new EnumMap<>(LighthouseSites.Placement.class);
        int stone = 0;
        for (long seed : seeds) {
            List<StructurePiece> pieces = VillageLayoutGameTests.planVillage(helper, level, seaY, seed);
            PlanReport report = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow();
            StructureLayout layout = StructureLayout.of(PierExtensions.landward(pieces));
            LighthouseSites.Placement where = VillageLayoutGameTests.assertOneLighthouse(helper, layout, seed, true, seaY);
            helper.assertTrue(report.lighthouseSite != null, "seed " + seed + ": the report names the lighthouse's placement");
            helper.assertValueEqual(where, report.lighthouseSite.placed(), "seed " + seed + ": the tower stands where the plan put it ("
                    + report.lighthouseSite + ")");
            helper.assertTrue(where != LighthouseSites.Placement.HEADLAND, "seed " + seed + ": no headland on the flat beach");
            helper.assertValueEqual(towers(layout).get(0).name(), report.lighthouseSite.design().template(), "seed " + seed + ": the design");
            placed.merge(where, 1, Integer::sum);
            rolled.merge(report.lighthouseSite.rolled(), 1, Integer::sum);
            if (report.lighthouseSite.design() == LighthouseSites.Design.STONE) stone++;
            assertPlacementRules(helper, pieces, layout, where, seed, seaY);
        }
        Constants.LOG.info("STR12c lighthouses over {} seeds: rolled {}, placed {}, stone {}", seeds.size(), rolled, placed, stone);
        for (LighthouseSites.Placement p : new LighthouseSites.Placement[] {LighthouseSites.Placement.QUAY, LighthouseSites.Placement.SHORE,
                LighthouseSites.Placement.MOLE}) {
            helper.assertTrue(placed.getOrDefault(p, 0) > 0, "some village has its lighthouse " + p.key() + ": " + placed);
        }
        helper.assertTrue(stone > 0 && stone < seeds.size(), "both designs turn up: " + stone + " stone of " + seeds.size());
        helper.succeed();
    }

    /** The placement's own rules on the plan. */
    private static void assertPlacementRules(GameTestHelper helper, List<StructurePiece> pieces, StructureLayout layout,
                                             LighthouseSites.Placement where, long seed, int seaY) {
        BoundingBox dock = layout.named("dock_head").get(0).box();
        BoundingBox tower = towers(layout).get(0).box();
        LandWater water = new LandWater(seaY);
        switch (where) {
            case SHORE -> {
                List<StructureLayout.Piece> paths = layout.pieces().stream().filter(p -> p.name().startsWith("shore_path")).toList();
                helper.assertTrue(!paths.isEmpty() && paths.size() <= LighthouseSites.MAX_PATHS, "seed " + seed + ": 1 to 3 shore path pieces");
                for (StructureLayout.Piece p : paths) {
                    helper.assertTrue(!water.anyWater(p.box()), "seed " + seed + ": the shore path " + p.box() + " lies on land");
                }
                // 8 to 24 blocks along the shore from the dock head, or (STR15) from the far end of the east quays the
                // first path piece hangs from
                BoundingBox base = dock;
                for (StructureLayout.Piece q : layout.pieces()) {
                    if (com.richardsenger.piratesnships.world.structure.HarbourPlanner.QUAY_PIECES.contains(q.name())
                            && paths.stream().anyMatch(p -> p.box().inflatedBy(1).intersects(q.box()))) {
                        base = q.box();
                    }
                }
                int dx = Math.abs(tower.getCenter().getX() - base.getCenter().getX());
                int dz = Math.abs(tower.getCenter().getZ() - base.getCenter().getZ());
                int along = dx >= dz ? dx - base.getXSpan() / 2 : dz - base.getZSpan() / 2;
                helper.assertTrue(along >= 3 + LighthouseSites.HALF && along <= 24 + LighthouseSites.HALF + 4,
                        "seed " + seed + ": the tower " + along + " blocks beyond the dock head's or the quays' face along the shore");
                helper.assertTrue(water.cornersOnLand(tower), "seed " + seed + ": the tower's corners on land");
            }
            case MOLE -> {
                List<StructureLayout.Piece> moles = layout.pieces().stream().filter(p -> p.name().startsWith(ShoreBuildings.MOLE_PREFIX)).toList();
                helper.assertValueEqual(moles.size(), 1, "seed " + seed + ": one mole");
                helper.assertTrue(water.waterColumns(tower) * 2 >= tower.getXSpan() * tower.getZSpan(), "seed " + seed
                        + ": the tower on the mole's tip stands over the sea");
                // off the berths: no berth basin's water under the mole (the pier's berths lie within 22 of its middle)
                BoundingBox pier = layout.named("pier").get(0).box();
                BoundingBox mole = moles.get(0).box();
                int gap = mole.minX() > pier.maxX() ? mole.minX() - pier.maxX() : pier.minX() - mole.maxX();
                helper.assertTrue(gap > 11 + 3, "seed " + seed + ": the mole " + mole + " keeps a ship's beam and the clearance from the pier "
                        + pier);
            }
            // STR15: beside the dock head, or beyond the far end of the harbour front's quays
            case QUAY -> helper.assertTrue(touches(tower, dock) || layout.pieces().stream().anyMatch(q ->
                    com.richardsenger.piratesnships.world.structure.HarbourPlanner.QUAY_PIECES.contains(q.name()) && touches(tower, q.box())),
                    "seed " + seed + ": beside the quay");
            case HEADLAND -> helper.assertTrue(tower.minY() >= seaY + WorldConfig.LIGHTHOUSE_HEADLAND_MIN_RISE.get(), "seed " + seed
                    + ": above the sea");
        }
    }

    /** The flat beach's sea (plan columns north of the shore row) for the layout checks. */
    private record LandWater(int seaY) {
        boolean water(int x, int z) {
            return z < VillageLayoutGameTests.PLAN_SHORE_Z;
        }

        boolean anyWater(BoundingBox b) {
            return waterColumns(b) > 0;
        }

        int waterColumns(BoundingBox b) {
            int n = 0;
            for (int x = b.minX(); x <= b.maxX(); x++) for (int z = b.minZ(); z <= b.maxZ(); z++) if (water(x, z)) n++;
            return n;
        }

        boolean cornersOnLand(BoundingBox b) {
            return !water(b.minX(), b.minZ()) && !water(b.maxX(), b.minZ()) && !water(b.minX(), b.maxZ()) && !water(b.maxX(), b.maxZ());
        }
    }

    // --- one village per placement, placed ---------------------------------------------------------------------

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_lighthouse_quay")
    public static void placedByTheQuay(GameTestHelper helper) {
        placed(helper, LighthouseSites.Placement.QUAY);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_lighthouse_shore")
    public static void placedAlongTheShore(GameTestHelper helper) {
        placed(helper, LighthouseSites.Placement.SHORE);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_lighthouse_mole")
    public static void placedOnAMole(GameTestHelper helper) {
        placed(helper, LighthouseSites.Placement.MOLE);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_lighthouse_headland")
    public static void placedOnAHeadland(GameTestHelper helper) {
        placed(helper, LighthouseSites.Placement.HEADLAND);
    }

    /** The plan's terrain: the flat beach, and with {@code bluff} the headland east of the dock head. */
    private static PortStructure.Terrain terrain(int seaY, boolean bluff) {
        return (x, z) -> {
            if (z < VillageLayoutGameTests.PLAN_SHORE_Z) return seaY - 4;
            if (!bluff) return seaY + 2;
            return seaY + 2 + bluffRise(x - VillageLayoutGameTests.PLAN_X, z - VillageLayoutGameTests.PLAN_SHORE_Z);
        };
    }

    /** The bluff's rise over the beach at plan column ({@code dx} east of the site, {@code dz} inland of the shore). */
    static int bluffRise(int dx, int dz) {
        if (dx < BLUFF_X0 || dx > BLUFF_X1 || dz < 0 || dz > BLUFF_Z1) return 0;
        boolean core = dx >= BLUFF_X0 + BLUFF_CORE && dx <= BLUFF_X1 - BLUFF_CORE && dz <= BLUFF_Z1 - BLUFF_CORE;
        return core ? BLUFF_CORE_RISE : BLUFF_RING_RISE;
    }

    /**
     * The bluff built on the test beach: stone under grass on the sand, at the arena's columns of the plan's, the beach
     * and the site moved {@code ax} east and {@code az} south.
     */
    static void bluff(GameTestHelper helper, int size, int ax, int az) {
        ServerLevel level = helper.getLevel();
        int beach = VillageLayoutGameTests.SEA_Y + 1;
        for (int dx = BLUFF_X0; dx <= BLUFF_X1; dx++) {
            for (int dz = 0; dz <= BLUFF_Z1; dz++) {
                int rise = bluffRise(dx, dz);
                int x = size / 2 + dx + ax, z = VillageLayoutGameTests.SHORE_Z + dz + az;
                for (int y = beach + 1; y <= beach + rise; y++) {
                    BlockState s = y == beach + rise ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), s, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** The first seed from {@link #SEED_BASE} whose roll is {@code placement} and whose plan keeps it, with its pieces. */
    private static Map.Entry<Long, List<StructurePiece>> seedFor(GameTestHelper helper, ServerLevel level, int seaY,
                                                                LighthouseSites.Placement placement, PortStructure.Terrain terrain) {
        ChunkPos chunk = new ChunkPos(new BlockPos(VillageLayoutGameTests.PLAN_X, seaY, VillageLayoutGameTests.PLAN_SHORE_Z
                + VillageLayoutGameTests.SITE_Z - VillageLayoutGameTests.SHORE_Z));
        LighthouseSites.Weights weights = new LighthouseSites.Weights(WorldConfig.LIGHTHOUSE_QUAY_WEIGHT.get(),
                WorldConfig.LIGHTHOUSE_SHORE_WEIGHT.get(), WorldConfig.LIGHTHOUSE_MOLE_WEIGHT.get(), WorldConfig.LIGHTHOUSE_HEADLAND_WEIGHT.get(),
                WorldConfig.LIGHTHOUSE_STONE_WEIGHT.get(), WorldConfig.LIGHTHOUSE_STONE_COLD_WEIGHT.get());
        int tried = 0;
        for (long seed = SEED_BASE; tried < SEED_TRIES; seed++) {
            if (LighthouseSites.roll(LighthouseSites.seed(seed, chunk.x, chunk.z), weights) != placement) continue;
            tried++;
            List<StructurePiece> pieces = VillageLayoutGameTests.planVillage(helper, level, seaY, seed, null, terrain);
            PlanReport report = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow();
            if (report.lighthouseSite != null && report.lighthouseSite.placed() == placement) return Map.entry(seed, pieces);
            Constants.LOG.info("STR12c: seed {} rolled {} and fell back: {}", seed, placement.key(), report.lighthouseSite);
        }
        throw new IllegalStateException("no seed of " + SEED_TRIES + " from " + SEED_BASE + " keeps its lighthouse " + placement.key());
    }

    /** The village of the first seed that keeps its lighthouse at {@code placement}, placed and checked. */
    private static void placed(GameTestHelper helper, LighthouseSites.Placement placement) {
        ServerLevel level = helper.getLevel();
        int size = VillageLayoutGameTests.SIZE;
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int seaY = origin.getY() + VillageLayoutGameTests.SEA_Y;
        boolean headland = placement == LighthouseSites.Placement.HEADLAND;
        // the headland's site on one fixed chunk alignment, whatever the arena's origin ({@link #HEADLAND_SITE_X16})
        int ax = headland ? Math.floorMod(HEADLAND_SITE_X16 - (origin.getX() + size / 2), 16) : 0;
        int az = headland ? Math.floorMod(HEADLAND_SITE_Z16 - (origin.getZ() + VillageLayoutGameTests.SITE_Z), 16) : 0;
        CoastBuilder.straightBeach(helper, size, VillageLayoutGameTests.SHORE_Z + az, VillageLayoutGameTests.SEA_Y);
        if (headland) bluff(helper, size, ax, az);
        Map.Entry<Long, List<StructurePiece>> found = seedFor(helper, level, seaY, placement, terrain(seaY, headland));
        long seed = found.getKey();
        List<StructurePiece> pieces = found.getValue();
        PlanReport report = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow();
        BlockPos site = new BlockPos(origin.getX() + size / 2 + ax, seaY, origin.getZ() + VillageLayoutGameTests.SITE_Z + az);
        int dx = site.getX() - VillageLayoutGameTests.PLAN_X;
        int dz = site.getZ() - (VillageLayoutGameTests.PLAN_SHORE_Z + VillageLayoutGameTests.SITE_Z - VillageLayoutGameTests.SHORE_Z);
        pieces.forEach(piece -> piece.move(dx, 0, dz));
        // the planner's own junctions move with the pieces (vanilla's move leaves them)
        for (StructurePiece piece : pieces) {
            if (piece instanceof PoolElementStructurePiece p) com.richardsenger.piratesnships.world.structure.PlanRepair.shiftJunctions(p, 0, dx, dz);
        }
        BoundingBox arena = new BoundingBox(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + size - 1,
                origin.getY() + VillageLayoutGameTests.HEIGHT - 1, origin.getZ() + size - 1);
        List<StructurePiece> inside = pieces.stream().filter(p -> arena.isInside(p.getBoundingBox().getCenter().atY(arena.minY()))).toList();
        StructureStart start = new StructureStart(VillageLayoutGameTests.village(level), new ChunkPos(site), 0, new PiecesContainer(inside));
        StructureLayout layout = StructureLayout.of(inside);
        LighthouseSites.Placement where = VillageLayoutGameTests.assertOneLighthouse(helper, layout, seed, true, seaY);
        helper.assertValueEqual(where, placement, "seed " + seed + ": the lighthouse's placement (" + report.lighthouseSite + ")");
        VillageLayoutGameTests.clearCeiling(helper, size);
        VillageLayoutGameTests.place(level, start);

        PoolElementStructurePiece tower = (PoolElementStructurePiece) inside.stream().filter(ShoreBuildings::isShoreBuilding).findFirst().orElseThrow();
        BoundingBox t = tower.getBoundingBox();
        switch (placement) {
            case SHORE -> {
                for (StructurePiece p : inside) {
                    if (!ShoreBuildings.name(p).startsWith("shore_path")) continue;
                    BoundingBox b = p.getBoundingBox();
                    BlockPos mid = new BlockPos((b.minX() + b.maxX()) / 2, b.minY() - 1, (b.minZ() + b.maxZ()) / 2);
                    BlockState crown = level.getBlockState(mid);
                    helper.assertTrue(crown.is(Blocks.COBBLESTONE) || crown.is(Blocks.MOSSY_COBBLESTONE) || crown.is(Blocks.ANDESITE),
                            "seed " + seed + ": the shore path's crown on its bed at " + mid.toShortString() + ": " + crown);
                }
            }
            case MOLE -> {
                // the tower stands on the floor: no water under its middle down to the sea floor
                BlockPos mid = t.getCenter().atY(t.minY());
                for (int y = t.minY() - 1; y >= origin.getY() + 5; y--) {
                    BlockState s = level.getBlockState(new BlockPos(mid.getX(), y, mid.getZ()));
                    helper.assertTrue(!s.getFluidState().isSource() && !s.isAir(), "seed " + seed + ": the mole's footing under the tower at y " + y
                            + ": " + s);
                }
                helper.assertTrue(level.getBlockState(new BlockPos(t.maxX() + 1, seaY, mid.getZ())).is(Blocks.WATER)
                        || level.getBlockState(new BlockPos(t.minX() - 1, seaY, mid.getZ())).is(Blocks.WATER), "seed " + seed + ": the sea beside the tower");
            }
            case HEADLAND -> {
                helper.assertTrue(t.minY() >= seaY + WorldConfig.LIGHTHOUSE_HEADLAND_MIN_RISE.get(), "seed " + seed + ": the tower above the sea: " + t);
                // the footpath leaves the door
                BlockPos approach = HeadlandPath.doorApproach(tower);
                BlockPos step = approach.relative(HeadlandPath.doorFacing(tower), 2);
                boolean paved = false;
                for (int y = t.minY() + 3; y >= t.minY() - 6 && !paved; y--) {
                    BlockState s = level.getBlockState(new BlockPos(step.getX(), y, step.getZ()));
                    paved = s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(Blocks.GRAVEL) || s.is(Blocks.DIRT_PATH);
                }
                helper.assertTrue(paved, "seed " + seed + ": the footpath before the tower's door at " + step.toShortString());
            }
            default -> {
            }
        }
        // a lamp post near the tower, so the lamplighter's round reaches it
        BlockPos lamp = nearestLamp(level, t, 12);
        helper.assertTrue(lamp != null, "seed " + seed + ": a lamp post within 12 blocks of the tower " + t);
        // the lamplighter lives at the tower and has it on his round
        if (VillagerConfig.enabled()) assertLamplighter(helper, level, start, t, seed);

        BoundingBox b = layout.bounds();
        BoundingBox region = new BoundingBox(b.minX() - 8, Math.max(level.getMinBuildHeight(), b.minY() - 8), b.minZ() - 8, b.maxX() + 8,
                Math.min(level.getMaxBuildHeight() - 1, b.maxY() + 8), b.maxZ() + 8);
        try {
            RegionSchematic.write(level, region, origin, VillageLayoutGameTests.dir().resolve("str12c_" + placement.key() + "_" + seed + ".schem"));
        } catch (IOException e) {
            throw new IllegalStateException("could not write the region of seed " + seed, e);
        }
        List<String> blockedDoors = DoorAccess.blockedDoors(level, start.getBoundingBox());
        helper.assertTrue(blockedDoors.isEmpty(), "seed " + seed + ": " + blockedDoors.size() + " blocked doors: " + blockedDoors);
        Constants.LOG.info("STR12c placed seed {}: {}", seed, report.lighthouseSite);
        cleanUp(level, start);
        helper.succeed();
    }

    /** A standing lantern on a fence within {@code reach} blocks of {@code box} (outside it), or null. */
    static BlockPos nearestLamp(ServerLevel level, BoundingBox box, int reach) {
        for (BlockPos p : BlockPos.betweenClosed(box.minX() - reach, box.minY() - 8, box.minZ() - reach, box.maxX() + reach, box.minY() + 8,
                box.maxZ() + reach)) {
            if (box.isInside(p)) continue;
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.LANTERN) && !s.getValue(LanternBlock.HANGING) && level.getBlockState(p.below()).is(BlockTags.FENCES)) return p.immutable();
        }
        return null;
    }

    private static void assertLamplighter(GameTestHelper helper, ServerLevel level, StructureStart start, BoundingBox tower, long seed) {
        List<ResidentPlan> plans = VillagePlan.plan(HarborMasters.placedPieces(new PiecesContainer(start.getPieces())), VillagerConfig.planOptions());
        Port port = PortRegistry.get(level.getServer()).index()
                .byId(PortService.portId(PortKind.SEAFARER_VILLAGE, PortService.centreOf(new PiecesContainer(start.getPieces())))).orElseThrow();
        ResidentPlan lamplighter = plans.stream().filter(p -> p.role() == VillageRole.LAMPLIGHTER).findFirst().orElse(null);
        helper.assertTrue(lamplighter != null, "seed " + seed + ": the tower has its lamplighter");
        Optional<ResidentRegistry.Entry> entry = ResidentRegistry.get(level.getServer()).get(port.id(), lamplighter.slot());
        helper.assertTrue(entry.isPresent() && entry.get().alive(), "seed " + seed + ": the lamplighter is placed");
        if (level.getEntity(entry.get().id()) instanceof VillageResident v) {
            List<BlockPos> round = Residents.lampsNear(level, v);
            boolean near = round.stream().anyMatch(p -> p.getX() >= tower.minX() - 12 && p.getX() <= tower.maxX() + 12
                    && p.getZ() >= tower.minZ() - 12 && p.getZ() <= tower.maxZ() + 12);
            helper.assertTrue(near, "seed " + seed + ": the lamplighter's round passes the tower: " + round);
        }
    }

    private static void cleanUp(ServerLevel level, StructureStart start) {
        level.getEntitiesOfClass(VillageResident.class, new net.minecraft.world.phys.AABB(start.getBoundingBox().getCenter()).inflate(160))
                .forEach(VillageResident::discard);
        PortRegistry.get(level.getServer()).index()
                .byId(PortService.portId(PortKind.SEAFARER_VILLAGE, PortService.centreOf(new PiecesContainer(start.getPieces()))))
                .ifPresent(p -> ResidentRegistry.get(level.getServer()).remove(p.id()));
    }
}
