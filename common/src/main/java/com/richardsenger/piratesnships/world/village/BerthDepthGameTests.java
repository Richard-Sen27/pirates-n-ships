package com.richardsenger.piratesnships.world.village;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.ship.ShipTestCleanup;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.template.ShipOrders;
import com.richardsenger.piratesnships.ship.template.ShipTemplates;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.WorldConfig;
import com.richardsenger.piratesnships.world.outpost.OutpostKeys;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import com.richardsenger.piratesnships.world.port.PortService;
import com.richardsenger.piratesnships.world.port.ShipSpot;
import com.richardsenger.piratesnships.world.port.ShipSpots;
import com.richardsenger.piratesnships.world.structure.BasinProfile;
import com.richardsenger.piratesnships.world.structure.BerthBasins;
import com.richardsenger.piratesnships.world.structure.PierExtensions;
import com.richardsenger.piratesnships.world.structure.PileFootings;
import com.richardsenger.piratesnships.world.structure.PortStructure;
import com.richardsenger.piratesnships.world.structure.StructureLayout;
import com.richardsenger.piratesnships.world.structure.StructureLayoutGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * STR7's deep berths (design.md §10.1) on a sloped beach, in the pattern of STR3's placed villages: the sea floor
 * falls one block every {@link #SLOPE} blocks from the shore, so the pier's berths (11 out) stand in three blocks of
 * water and the pier's end (20 out) in five, short of the rule (the brig's draught 4 + berth depth 3 under the surface,
 * SHIP1; the sloops' 2 + 3 before). The
 * village is planned on that terrain through the real jigsaw ({@link PortStructure#plan}) and placed chunk by chunk.
 *
 * <ul>
 *     <li>{@link #shallowBeachGetsADeepBerth}: two {@code pier_extension} sections hang from the pier (the water at the
 *     first one's end is still too shallow for the brig, beyond the second it is deep enough), the port registers six berths, every berth's own mooring meets the depth rule
 *     for the largest shipped template (the floor was carved), no sand within the clearance, the piles reach the carved
 *     floor, and a brig (the largest template, SHIP1) ordered at the port lies at berth 1, assembled.</li>
 *     <li>STR16, the natural basin: {@link #aSlopingSandyCoastGetsANaturalBowl} (the village, seagrass on the beach) and
 *     {@link #theNavyQuayStandsOnTheBowl} (the outpost's quay on pillars): no two neighbouring sea columns of which one
 *     was carved differ by more than a row, the carved floor is sand or gravel with seagrass back, the bowl has slopes
 *     and full-depth columns, no footing hangs over water; {@link #straightSidedBasinsAsBefore} places both with
 *     {@code basin_slope} 0 and the finish off for the comparison renders. Region dumps {@code str16_*.schem}.</li>
 * </ul>
 */
public final class BerthDepthGameTests {

    static final int SEA_Y = 10;
    /** The first land row (canonical z) and the dock head's site, as in {@link VillageLayoutGameTests} but 10 farther in. */
    static final int SHORE_Z = 56;
    static final int SITE_X = 80;
    static final int SITE_Z = SHORE_Z + 9;
    static final int SIZE = 160;
    static final int HEIGHT = 40;
    /** One block deeper every SLOPE blocks out from the shore. */
    static final int SLOPE = 5;
    static final int PLAN_X = 12200;
    static final int PLAN_SHORE_Z = 12256;
    /**
     * STR12a: was 7; the dock head's shore connector changed every layout, and seed 7's now runs a street out over the
     * sloped beach's shallows west of the pier, through berth 1's basin (a street over reclaimable water counts as land,
     * STR10), so the test of the basins moved to 1234.
     */
    static final long SEED = 1234L;

    private BerthDepthGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(BerthDepthGameTests.class);
    }

    /** Water blocks over the floor {@code out} blocks out from the shore (1 at the shore, at most the arena's 9). */
    static int water(int out) {
        return Math.min(SEA_Y - 1, out / SLOPE + 1);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 400, batch = "pirates_n_ships_berth_depth")
    public static void shallowBeachGetsADeepBerth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PortStructure village = VillageLayoutGameTests.village(level);
        helper.assertTrue(WorldConfig.PORTS_PIER_EXTENSION.get() && WorldConfig.PORTS_CARVE_BERTHS.get(), "STR7 defaults on");
        helper.assertTrue(village.extensionPool().isPresent(), "the village names its extension pool");
        buildBeach(helper);
        clearCeiling(helper);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int seaY = origin.getY() + SEA_Y;
        int depth = BerthBasins.depth();
        helper.assertValueEqual(depth, 7, "the brig's draught 4 + berth depth 3");
        // SHIP1: for the brig's draught the pier's end (20 out) and the first extension's end (32 out) are shallow, the
        // second extension's end (44 out) is not
        helper.assertTrue(PierExtensions.shallow(seaY - water(20) + 1, seaY, depth), "the pier's end is shallow");
        helper.assertTrue(PierExtensions.shallow(seaY - water(32) + 1, seaY, depth), "the first section's end is shallow");
        helper.assertFalse(PierExtensions.shallow(seaY - water(44) + 1, seaY, depth), "the second section's end is deep enough");

        List<StructurePiece> pieces = plan(helper, level, seaY);
        BlockPos site = new BlockPos(origin.getX() + SITE_X, seaY, origin.getZ() + SITE_Z);
        int dx = site.getX() - PLAN_X;
        int dz = site.getZ() - (PLAN_SHORE_Z + SITE_Z - SHORE_Z);
        pieces.forEach(piece -> piece.move(dx, 0, dz));
        StructureLayout layout = StructureLayout.of(pieces);
        // STR15: the dock head's pier (a harbour front may add piers of its own)
        BoundingBox pier = VillageLayoutGameTests.dockPier(helper, layout, SEED);
        helper.assertValueEqual(VillageLayoutGameTests.sectionsOf(layout, pier).size(), 2, "two extension sections");
        List<BoundingBox> sections = VillageLayoutGameTests.sectionsOf(layout, pier).stream().map(p -> p.box())
                .sorted(java.util.Comparator.comparingInt(BoundingBox::maxZ).reversed()).toList();
        BoundingBox section = sections.get(0);
        helper.assertValueEqual(section.maxZ(), pier.minZ() - 1, "the section hangs from the pier's seaward end");
        helper.assertValueEqual(sections.get(1).maxZ(), section.minZ() - 1, "the second section hangs from the first");
        helper.assertValueEqual(section.maxY(), pier.maxY(), "deck rows level (the section reaches two rows deeper)");
        StructureStart start = new StructureStart(village, new ChunkPos(site), 0, new PiecesContainer(pieces));
        place(level, start);

        Port port = PortRegistry.get(level.getServer()).index()
                .byId(PortService.portId(PortKind.SEAFARER_VILLAGE, PortService.centreOf(new PiecesContainer(pieces)))).orElse(null);
        helper.assertTrue(port != null, "the port is registered");
        helper.assertValueEqual(port.berths().size(), VillageLayoutGameTests.berthsOf(layout),
                "berths of the pier and the two sections (and of the harbour front's piers, STR15)");

        // every berth's own mooring meets the depth rule for the largest shipped template, with the ground cleared
        ShipSpots.Shape largest = ShipSpots.shape(level, ShipTemplates.NAVY_BRIG_ARMED_ID).orElseThrow();
        helper.assertTrue(largest.hull().length() == ShipSpots.LARGEST_SHIPPED.length()
                && largest.hull().beam() <= ShipSpots.LARGEST_SHIPPED.beam(),
                "the armed brig is the longest shipped hull, its beam within the largest: " + largest.hull());
        List<ShipSpot.Anchor> anchors = ShipSpots.anchors(level, port);
        int clearance = WorldConfig.PORTS_SHIP_CLEARANCE.get();
        int checked = 0;
        for (int i = 0; i < anchors.size(); i++) {
            ShipSpot.Anchor a = anchors.get(i);
            helper.assertTrue(a.pierSide() != null, "berth " + (i + 1) + " knows its pier side");
            // SHIP1: a 32-block brig moored centred on a berth of the second section reaches past the arena's stone rim at
            // z 0 (open sea in a world); those berths are left out here, the pier's and the first section's are checked
            if (a.z() - (largest.hull().length() + 1) / 2 - clearance <= origin.getZ()) {
                continue;
            }
            checked++;
            ShipSpot.Search s = ShipSpot.find((x, z) -> ShipSpots.flags(level, x, z, seaY, largest.draught(), WorldConfig.PORTS_BERTH_DEPTH.get(),
                    largest.above()), List.of(a), largest.hull(), new ShipSpot.Rules(clearance, 0), r -> false);
            helper.assertTrue(s.spot().isPresent(), "berth " + (i + 1) + " at " + a.x() + " " + a.z() + ": a deep mooring (" + s.failure() + ")");
            helper.assertValueEqual(s.spot().get().distance(), 0, "berth " + (i + 1) + ": at the berth itself");
        }
        helper.assertTrue(checked >= 4, "only " + checked + " berths within the arena");
        // SHIP1: the basin carved round one berth for the brig: 32 long slid up to 16 seaward plus the clearance each way
        // (54 blocks along the pier) by the widest beam plus the clearance (SHIP4b: the merchant cog's 11, so 17 across;
        // the brig's 9 gave 15), 7 blocks under the surface
        ShipSpot.Rect basin = com.richardsenger.piratesnships.world.structure.BerthBasins.basin(anchors.get(0), ShipSpots.LARGEST_SHIPPED, clearance);
        int along = basin.maxZ() - basin.minZ() + 1, across = basin.maxX() - basin.minX() + 1;
        Constants.LOG.info("[SHIP1] berth basin {} x {} columns, {} deep", across, along, depth);
        helper.assertValueEqual(along, 32 + 16 + 2 * clearance, "the basin's length along the pier");
        helper.assertValueEqual(across, 11 + 2 * clearance, "the basin's width");
        // the pier's berths stood in three blocks of water before the carve
        BlockPos first = port.berths().get(0).pos();
        int out = SHORE_Z - (first.getZ() - origin.getZ());
        helper.assertTrue(water(out) < depth + 1, "berth 1 was shallow (" + water(out) + " water blocks " + out + " out)");
        // the piles of the pier reach the carved floor: under a footing beside the berth there is no water any more
        int pileX = first.getX() + (anchors.get(0).pierSide().getStepX());
        int pileZ = pier.minZ() + 1;   // the pier's seaward pile row (z 1 of the pier)
        BlockState under = level.getBlockState(new BlockPos(pileX, seaY - depth, pileZ));
        helper.assertFalse(under.is(Blocks.WATER), "the pile at " + pileX + " " + pileZ + " reaches the carved floor: " + under);

        // SHIP1: a brig ordered here (the largest template) lies at berth 1 after the carve, assembled
        ServerPlayer player = serverPlayer(helper, port.centre());
        ShipOrders.Delivery delivery = ShipOrders.deliver(level, port, ShipTemplates.BRIG_ID, player, "STR7 test");
        delivery.berthed().map(b -> b.placed().assembly()).filter(a -> a != null && a.shipId() != null)
                .ifPresent(a -> ShipTestCleanup.track(helper, a.shipId()));
        helper.assertTrue(delivery.berthed().isPresent(), "delivered: " + delivery.failure());
        helper.assertValueEqual(delivery.berthed().get().berth(), 1, "at berth 1");
        UUID ship = delivery.berthed().get().placed().assembly().shipId();
        helper.assertTrue(ship != null && SableShips.byId(level, ship) != null, "assembled");
        PortRegistry.get(level.getServer()).remove(port.id());
        helper.succeed();
    }

    // --- STR16: natural berth basins -----------------------------------------------------------------------------

    /**
     * STR16 (the human, 2026-10-19: "somewhere it just removed the floor and made it flat"): the village on the sloped
     * beach with seagrass on a third of its floor. Every two neighbouring sea columns of which one was carved end within a
     * row of each other (no wall round the basin), every carved floor is sand or gravel, seagrass grows on the carved
     * floor, the bowl has its slopes (columns between the beach and the full depth), the piles reach the floor and the
     * berths are as deep as before ({@link #shallowBeachGetsADeepBerth}).
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_berth_bowl")
    public static void aSlopingSandyCoastGetsANaturalBowl(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Placed placed = placeOnBeach(helper, VillageLayoutGameTests.village(level), SEED, "str16_seafarer_village_" + SEED);
        Survey s = survey(helper, placed);
        Constants.LOG.info("[STR16] village {}: {} carved columns ({} full depth, {} on the slopes), {} with seagrass, {} walls, {} bare floors, "
                + "{} footings over water, {} steps beside a pad", SEED, s.carved, s.full, s.slopes, s.seagrass, s.walls.size(), s.bare.size(), s.hanging.size(), s.padWalls);
        helper.assertTrue(s.carved > 200, "a basin was carved: " + s.carved);
        helper.assertTrue(s.full > 100, "the berths are dug to the full depth: " + s.full);
        helper.assertTrue(s.slopes > 50, "the basin has slopes: " + s.slopes);
        helper.assertTrue(s.walls.isEmpty(), s.walls.size() + " walls round the basin: " + s.walls.subList(0, Math.min(10, s.walls.size())));
        helper.assertTrue(s.bare.isEmpty(), s.bare.size() + " carved floors not sand or gravel: " + s.bare.subList(0, Math.min(10, s.bare.size())));
        helper.assertTrue(s.seagrass * 100 >= s.carved * 15, "seagrass on " + s.seagrass + " of " + s.carved + " carved columns");
        helper.assertTrue(s.hanging.isEmpty(), s.hanging.size() + " footings over water: " + s.hanging);
        helper.assertTrue(s.footings > 0, "the pier stands on footings");
        cleanUp(helper, placed);
        helper.succeed();
    }

    /** STR16: the navy outpost's quay on the sloped beach: its pillars stand on the bowl, no wall, sand and gravel. */
    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_berth_bowl_quay")
    public static void theNavyQuayStandsOnTheBowl(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long seed = 2024L;
        Placed placed = placeOnBeach(helper, structure(level, OutpostKeys.NAVY_OUTPOST), seed, "str16_navy_outpost_" + seed);
        Survey s = survey(helper, placed);
        Constants.LOG.info("[STR16] outpost {}: {} carved columns ({} full depth, {} on the slopes), {} with seagrass, {} walls, {} bare floors, "
                + "{} footings over water, {} steps beside a pad", seed, s.carved, s.full, s.slopes, s.seagrass, s.walls.size(), s.bare.size(), s.hanging.size(), s.padWalls);
        helper.assertTrue(StructureLayout.of(placed.pieces()).named("quay").size() == 1, "one quay");
        helper.assertTrue(s.carved > 200 && s.full > 100 && s.slopes > 50, "a bowl: " + s.carved + " " + s.full + " " + s.slopes);
        helper.assertTrue(s.walls.isEmpty(), s.walls.size() + " walls round the basin: " + s.walls.subList(0, Math.min(10, s.walls.size())));
        helper.assertTrue(s.bare.isEmpty(), s.bare.size() + " carved floors not sand or gravel: " + s.bare.subList(0, Math.min(10, s.bare.size())));
        helper.assertTrue(s.hanging.isEmpty(), s.hanging.size() + " pillar footings over water: " + s.hanging);
        helper.assertTrue(s.footings >= 4, "the quay stands on pillars: " + s.footings);
        cleanUp(helper, placed);
        helper.succeed();
    }

    /**
     * STR16, for the comparison renders: with {@code basin_slope} 0 and the floor finish off the basin is the old pit
     * (walls round it, a bare stone floor), on the village's and the outpost's beach.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 900, batch = "pirates_n_ships_berth_bowl_off")
    public static void straightSidedBasinsAsBefore(GameTestHelper helper) {
        ConfigOverrides.during(helper, WorldConfig.PORTS_BASIN_SLOPE, 0);
        ConfigOverrides.during(helper, WorldConfig.PORTS_BASIN_FLOOR_FINISH, false);
        ServerLevel level = helper.getLevel();
        Placed village = placeOnBeach(helper, VillageLayoutGameTests.village(level), SEED, "str16_off_seafarer_village_" + SEED);
        Survey s = survey(helper, village);
        Constants.LOG.info("[STR16] off, village: {} carved, {} walls, {} bare floors", s.carved, s.walls.size(), s.bare.size());
        helper.assertTrue(!s.walls.isEmpty() && !s.bare.isEmpty(), "the old basin has walls and a bare floor");
        cleanUp(helper, village);
        clearArena(helper);
        Placed outpost = placeOnBeach(helper, structure(level, OutpostKeys.NAVY_OUTPOST), 2024L, "str16_off_navy_outpost_2024");
        cleanUp(helper, outpost);
        helper.succeed();
    }

    /** A port placed on the sloped beach. */
    record Placed(List<StructurePiece> pieces, StructureStart start, BlockPos origin, int seaY) {
    }

    /** What {@link #survey} found on the sea floor of the arena. */
    static final class Survey {
        int carved;
        int full;
        int slopes;
        int seagrass;
        int footings;
        int padWalls;
        final List<String> walls = new ArrayList<>();
        final List<String> bare = new ArrayList<>();
        final List<String> hanging = new ArrayList<>();
    }

    static PortStructure structure(ServerLevel level, net.minecraft.resources.ResourceKey<Structure> key) {
        Structure s = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(key);
        if (!(s instanceof PortStructure port)) throw new IllegalStateException(key.location() + " is not loaded: " + s);
        return port;
    }

    /**
     * Builds the sloped beach with seagrass on every third sea column (by the arena's own coordinates), plans
     * {@code structure} of {@code seed} on it, places every chunk and writes the region to {@code dump}.schem.
     */
    static Placed placeOnBeach(GameTestHelper helper, PortStructure structure, long seed, String dump) {
        ServerLevel level = helper.getLevel();
        buildBeach(helper);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int seaY = origin.getY() + SEA_Y;
        for (int x = 1; x < SIZE - 1; x++) {
            for (int z = 1; z < SHORE_Z; z++) {
                if ((x + 2 * z) % 3 != 0) continue;
                level.setBlock(helper.absolutePos(new BlockPos(x, SEA_Y - water(SHORE_Z - z) + 1, z)), Blocks.SEAGRASS.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
            }
        }
        clearCeiling(helper);
        List<StructurePiece> pieces = plan(helper, level, structure, seaY, seed);
        BlockPos site = new BlockPos(origin.getX() + SITE_X, seaY, origin.getZ() + SITE_Z);
        int dx = site.getX() - PLAN_X;
        int dz = site.getZ() - (PLAN_SHORE_Z + SITE_Z - SHORE_Z);
        pieces.forEach(piece -> {
            piece.move(dx, 0, dz);
            if (piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pe) {
                com.richardsenger.piratesnships.world.structure.PlanRepair.shiftJunctions(pe, 0, dx, dz);
            }
        });
        // pieces reaching out of the arena are left out (the outpost's fort reaches farther inland than the arena)
        int x0 = origin.getX(), z0 = origin.getZ();
        pieces.removeIf(p -> {
            BoundingBox b = p.getBoundingBox();
            return b.minX() < x0 || b.maxX() > x0 + SIZE - 1 || b.minZ() < z0 || b.maxZ() > z0 + SIZE - 1;
        });
        StructureStart start = new StructureStart(structure, new ChunkPos(site), 0, new PiecesContainer(pieces));
        place(level, start);
        BoundingBox b = start.getBoundingBox();
        BoundingBox arena = new BoundingBox(x0, origin.getY(), z0, x0 + SIZE - 1, origin.getY() + HEIGHT - 1, z0 + SIZE - 1);
        BoundingBox region = new BoundingBox(Math.max(b.minX(), arena.minX()), Math.max(level.getMinBuildHeight(), b.minY() - 8),
                Math.max(b.minZ(), arena.minZ()), Math.min(b.maxX(), arena.maxX()), Math.min(level.getMaxBuildHeight() - 1, b.maxY() + 8),
                Math.min(b.maxZ(), arena.maxZ()));
        try {
            com.richardsenger.piratesnships.world.structure.RegionSchematic.write(level, region, origin,
                    java.nio.file.Path.of(System.getProperty(StructureLayoutGameTests.DIR_PROPERTY, "structure-layouts")).resolve(dump + ".schem"));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("could not write the region", e);
        }
        return new Placed(pieces, start, origin, seaY);
    }

    /** The sea floor of the arena after the carve (see {@link #aSlopingSandyCoastGetsANaturalBowl}). */
    static Survey survey(GameTestHelper helper, Placed placed) {
        ServerLevel level = helper.getLevel();
        int seaY = placed.seaY();
        int depth = BerthBasins.depth();
        Survey s = new Survey();
        List<ShipSpot.Rect> basins = BerthBasins.basins(placed.pieces(), level.getStructureManager(), WorldConfig.PORTS_SHIP_CLEARANCE.get());
        List<ShipSpot.Rect> fronts = BerthBasins.fronts(placed.pieces(), level.getStructureManager(), WorldConfig.PORTS_SHIP_CLEARANCE.get());
        int[][] floor = new int[SIZE][SHORE_Z];
        boolean[][] natural = new boolean[SIZE][SHORE_Z];
        boolean[][] carved = new boolean[SIZE][SHORE_Z];
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = 1; x < SIZE - 1; x++) {
            for (int z = 1; z < SHORE_Z; z++) {
                int ax = placed.origin().getX() + x, az = placed.origin().getZ() + z;
                if (!BerthBasins.seaWater(level.getBlockState(at.set(ax, seaY, az)))) continue;
                int y = seaY - 1;
                while (y > seaY - 40 && BerthBasins.seaWater(level.getBlockState(at.set(ax, y, az)))) y--;
                BlockState top = level.getBlockState(at.set(ax, y, az));
                if (!com.richardsenger.piratesnships.world.structure.NaturalGround.is(top)) continue;
                natural[x][z] = true;
                floor[x][z] = y;
                int before = placed.origin().getY() + SEA_Y - water(SHORE_Z - z);
                if (y >= before) continue;
                carved[x][z] = true;
                s.carved++;
                if (y <= seaY - depth - 1) s.full++;
                else s.slopes++;
                if (!BerthBasins.seabedMaterial(top)) s.bare.add(ax + " " + y + " " + az + " " + top.getBlock());
                BlockState on = level.getBlockState(at.set(ax, y + 1, az));
                if (on.is(Blocks.SEAGRASS) || on.is(Blocks.TALL_SEAGRASS)) s.seagrass++;
            }
        }
        for (int x = 1; x < SIZE - 1; x++) {
            for (int z = 1; z < SHORE_Z; z++) {
                if (!natural[x][z]) continue;
                for (int[] d : new int[][] {{1, 0}, {0, 1}}) {
                    int nx = x + d[0], nz = z + d[1];
                    if (nx >= SIZE - 1 || nz >= SHORE_Z || !natural[nx][nz] || !carved[x][z] && !carved[nx][nz]) continue;
                    if (Math.abs(floor[x][z] - floor[nx][nz]) > 1) {
                        // a berth's own basin keeps its full depth beside a pad (the dock head, a bastion): allowed
                        boolean xDeep = floor[x][z] < floor[nx][nz];
                        int dx = placed.origin().getX() + (xDeep ? x : nx), dz = placed.origin().getZ() + (xDeep ? z : nz);
                        int sx = placed.origin().getX() + (xDeep ? nx : x), sz = placed.origin().getZ() + (xDeep ? nz : z);
                        boolean nearShore = nearPad(placed, sx, sz, depth + 1);
                        // and the front keeps it right up to the beach
                        boolean front = BasinProfile.distance(dx, dz, fronts) == 0
                                && (nearShore || sz - placed.origin().getZ() >= SHORE_Z - depth - 1);
                        if (BasinProfile.distance(dx, dz, basins) == 0 && nearShore || front) {
                            s.padWalls++;
                            continue;
                        }
                        s.walls.add((placed.origin().getX() + x) + " " + (placed.origin().getZ() + z) + " " + floor[x][z] + " | "
                                + (placed.origin().getX() + nx) + " " + (placed.origin().getZ() + nz) + " " + floor[nx][nz]
                                + in(placed, placed.origin().getX() + x, placed.origin().getZ() + z));
                    }
                }
            }
        }
        // the piles and pillars: no footing hangs over water
        for (StructurePiece piece : placed.pieces()) {
            if (!PileFootings.applies(piece)) continue;
            BoundingBox b = piece.getBoundingBox();
            for (int x = b.minX(); x <= b.maxX(); x++) {
                for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    for (int y = b.maxY(); y > seaY - 40; y--) {
                        BlockState here = level.getBlockState(at.set(x, y, z));
                        if (!here.is(Blocks.COBBLESTONE) && !here.is(Blocks.MOSSY_COBBLESTONE)) continue;
                        BlockState below = level.getBlockState(at.set(x, y - 1, z));
                        if (below.is(Blocks.COBBLESTONE) || below.is(Blocks.MOSSY_COBBLESTONE)) continue;
                        s.footings++;
                        if (BerthBasins.seaWater(below)) s.hanging.add(x + " " + y + " " + z);
                        break;
                    }
                }
            }
        }
        return s;
    }

    /** Whether column {@code (x, z)} lies within {@code reach} of a pad piece (any but the pier, jetty, quay and extensions). */
    private static boolean nearPad(Placed placed, int x, int z, int reach) {
        for (StructurePiece p : placed.pieces()) {
            if (!BerthBasins.shorePiece(p)) continue;
            BoundingBox b = p.getBoundingBox();
            if (BasinProfile.distance(x, z, List.of(new ShipSpot.Rect(b.minX(), b.minZ(), b.maxX(), b.maxZ()))) <= reach) return true;
        }
        return false;
    }

    /** The pieces whose box holds column {@code (x, z)}, for a failure message. */
    private static String in(Placed placed, int x, int z) {
        StringBuilder out = new StringBuilder();
        for (StructurePiece p : placed.pieces()) {
            BoundingBox b = p.getBoundingBox();
            if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) {
                out.append(" in ").append(p instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pe
                        ? StructureLayout.templateName(pe.getElement().toString()) : "?").append(' ').append(b);
            }
        }
        return out.toString();
    }

    /** Removes the port and the people placed with it. */
    static void cleanUp(GameTestHelper helper, Placed placed) {
        ServerLevel level = helper.getLevel();
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                net.minecraft.world.phys.AABB.of(placed.start().getBoundingBox()).inflate(16))) {
            e.discard();
        }
        PortRegistry registry = PortRegistry.get(level.getServer());
        for (PortKind kind : PortKind.values()) {
            registry.index().byId(PortService.portId(kind, PortService.centreOf(new PiecesContainer(placed.pieces()))))
                    .ifPresent(p -> registry.remove(p.id()));
        }
    }

    /** Everything above the arena's floor back to air (between two ports of one test). */
    static void clearArena(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (BlockPos p : BlockPos.betweenClosed(origin.getX(), origin.getY() + 1, origin.getZ(), origin.getX() + SIZE - 1,
                origin.getY() + HEIGHT - 2, origin.getZ() + SIZE - 1)) {
            if (!level.getBlockState(p).isAir()) {
                level.removeBlockEntity(p);
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
    }

    /** The village planned on the sloped beach at the fixed site (the sea to the north). */
    static List<StructurePiece> plan(GameTestHelper helper, ServerLevel level, int seaY) {
        return plan(helper, level, VillageLayoutGameTests.village(level), seaY, SEED);
    }

    /** {@code structure} of {@code seed} planned on the sloped beach at the fixed site. */
    static List<StructurePiece> plan(GameTestHelper helper, ServerLevel level, PortStructure structure, int seaY, long seed) {
        BlockPos site = new BlockPos(PLAN_X, seaY, PLAN_SHORE_Z + SITE_Z - SHORE_Z);
        PortStructure.Terrain terrain = (x, z) -> z < PLAN_SHORE_Z ? seaY - water(PLAN_SHORE_Z - z) + 1 : seaY + 2;
        ChunkGenerator beach = StructureLayoutGameTests.beachGenerator(helper, level, seaY + 2);
        Structure.GenerationContext context = new Structure.GenerationContext(level.registryAccess(), beach, beach.getBiomeSource(),
                level.getChunkSource().randomState(), level.getStructureManager(), seed, new ChunkPos(site), level, b -> true);
        Optional<Structure.GenerationStub> stub = structure.plan(context, site, seaY, terrain, structure.maxDepth());
        helper.assertTrue(stub.isPresent(), "the shore gives a generation point");
        return new ArrayList<>(stub.get().getPiecesBuilder().build().pieces());
    }

    /**
     * The sloped beach: sand floor under {@link #water} blocks of water north of {@link #SHORE_Z} (stone below the sand),
     * sand up to one above the sea on the land side, a stone rim round the sea.
     */
    static void buildBeach(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState sand = Blocks.SAND.defaultBlockState();
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                boolean sea = z < SHORE_Z;
                boolean rim = x == 0 || x == SIZE - 1 || z == 0;
                int floor = sea ? SEA_Y - water(SHORE_Z - z) : SEA_Y + 1;   // the top ground row
                for (int y = 1; y <= SEA_Y + 1; y++) {
                    BlockState state;
                    if (sea && rim) state = y <= SEA_Y ? stone : null;
                    else if (y < floor) state = stone;
                    else if (y == floor) state = sand;
                    else state = sea && y <= SEA_Y ? water : null;
                    if (state != null) level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static void clearCeiling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = -1; x <= SIZE; x++) {
            for (int z = -1; z <= SIZE; z++) {
                for (int y = HEIGHT - 1; y <= HEIGHT + 2; y++) {
                    BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
                    if (level.getBlockState(pos).is(Blocks.BARRIER)) level.setBlock(pos, air, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Places every chunk of {@code start}, as {@code /place structure} does. */
    static void place(ServerLevel level, StructureStart start) {
        BoundingBox box = start.getBoundingBox();
        ChunkPos min = new ChunkPos(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.minZ()));
        ChunkPos max = new ChunkPos(SectionPos.blockToSectionCoord(box.maxX()), SectionPos.blockToSectionCoord(box.maxZ()));
        ChunkPos.rangeClosed(min, max).forEach(chunk -> start.placeInChunk(level, level.structureManager(),
                level.getChunkSource().getGenerator(), level.getRandom(),
                new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
                        chunk.getMaxBlockX(), level.getMaxBuildHeight(), chunk.getMaxBlockZ()), chunk));
    }

    /** A real server player with a mock connection, not added to the level, standing at {@code at}. */
    static ServerPlayer serverPlayer(GameTestHelper h, BlockPos at) {
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "berth_test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(h.getLevel().getServer(), connection, p, cookie);
        p.setPos(Vec3.atCenterOf(at));
        return p;
    }
}
