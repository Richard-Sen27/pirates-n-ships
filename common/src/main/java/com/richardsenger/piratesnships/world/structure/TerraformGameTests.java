package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.WorldConfig;
import com.richardsenger.piratesnships.world.island.IslandKeys;
import com.richardsenger.piratesnships.world.outpost.OutpostKeys;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import com.richardsenger.piratesnships.world.port.PortService;
import com.richardsenger.piratesnships.world.port.ShipSpot;
import com.richardsenger.piratesnships.world.village.VillageKeys;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * STR10 on placed blocks and on plans (design.md §10.1 "Port sites by pattern and terraforming").
 *
 * <ul>
 *     <li>{@code villagePadsOnABumpyCoast}, {@code islandPadsOnABumpyCoast}, {@code outpostPadsOnABumpyCoast}: the port on
 *     {@link PortSiteGameTests}' bumpy, snowy shore with a three-deep lagoon behind it, placed with the pads: every
 *     building has ground under every foundation cell and no natural ground inside its box above the floor, every door
 *     is clear, the port registers, the water in front of the pier is ship-deep; the region goes to
 *     {@code str10_<structure>_<seed>.schem} for the renders.</li>
 *     <li>{@link #villageWithoutTerraformAsBefore}: the village on the same shore without the lagoon and with
 *     {@code terraform.enabled} off: STR8/STR9's results (clear doors, the port; the pads' counts only logged), written as
 *     {@code str10_off_...} for the comparison renders.</li>
 *     <li>{@link #aHouseOverAShallowLagoonStandsOnReclaimedGround}: one house over three rows of water gets a filled
 *     footprint to the floor; over six rows (deeper than {@code max_fill_depth}) only the bounded fill under its floor.</li>
 *     <li>{@link #theLagoonIsReclaimedInThePlan}: a plan over a three-deep lagoon keeps more pieces with the pads than
 *     without; over a six-deep one the same as without (the old rules stay the fallback).</li>
 *     <li>{@link #theSearchMovesOffACliff}: a chunk whose middle faces the sea from a cliff gets its port at the flat
 *     shore beside it through {@link PortStructure#search}; the middle alone gives none.</li>
 * </ul>
 */
public final class TerraformGameTests {

    static final int SEA_Y = PortSiteGameTests.SEA_Y;
    static final int SIZE = PortTerrainGameTests.SIZE;
    static final int HEIGHT = PortTerrainGameTests.HEIGHT;
    /** The lagoon in plan coordinates: behind the shore, west of the site (the town spreads there). */
    static final int LAGOON_X0 = PortSiteGameTests.PLAN_X - 34;
    static final int LAGOON_X1 = PortSiteGameTests.PLAN_X + 34;
    static final int LAGOON_Z0 = PortSiteGameTests.PLAN_SHORE_Z + 18;
    static final int LAGOON_Z1 = PortSiteGameTests.PLAN_SHORE_Z + 40;

    private TerraformGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(TerraformGameTests.class);
    }

    // --- whole ports ------------------------------------------------------------------------------------------

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_terraform")
    public static void villagePadsOnABumpyCoast(GameTestHelper helper) {
        placeOnCoast(helper, VillageKeys.SEAFARER_VILLAGE, PortKind.SEAFARER_VILLAGE, new long[] {7L, 1234L, 5150L}, true, "str10_", 3);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_terraform")
    public static void islandPadsOnABumpyCoast(GameTestHelper helper) {
        placeOnCoast(helper, IslandKeys.PIRATE_ISLAND, PortKind.PIRATE_ISLAND, new long[] {11L, 2024L, 4242L}, true, "str10_", 3);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_terraform")
    public static void outpostPadsOnABumpyCoast(GameTestHelper helper) {
        placeOnCoast(helper, OutpostKeys.NAVY_OUTPOST, PortKind.NAVY_OUTPOST, new long[] {2024L, 11L, 4242L}, true, "str10_", 3);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_config_world_terraform_off")
    public static void villageWithoutTerraformAsBefore(GameTestHelper helper) {
        ConfigOverrides.during(helper, WorldConfig.TERRAFORM_ENABLED, false);
        placeOnCoast(helper, VillageKeys.SEAFARER_VILLAGE, PortKind.SEAFARER_VILLAGE, new long[] {7L, 1234L, 5150L}, false, "str10_off_", 0);
    }

    /** The first free row of the coast in plan coordinates (the lagoon {@code lagoonDepth} rows of water). */
    static int firstFree(int seaY, int x, int z, int lagoonDepth) {
        if (z < PortSiteGameTests.PLAN_SHORE_Z) return seaY - 4;
        if (lagoonDepth > 0 && inLagoon(x, z)) return seaY - lagoonDepth + 1;
        return PortSiteGameTests.bumpySurface(seaY, x, z) + 1;
    }

    static boolean inLagoon(int x, int z) {
        return x >= LAGOON_X0 && x <= LAGOON_X1 && z >= LAGOON_Z0 && z <= LAGOON_Z1;
    }

    private static void placeOnCoast(GameTestHelper helper, ResourceKey<Structure> key, PortKind kind, long[] seeds, boolean pads,
                                     String prefix, int lagoon) {
        for (int i = 0; i < seeds.length; i++) {
            if (i > 0) clearArena(helper);
            placeOnCoast(helper, key, kind, seeds[i], pads, prefix, lagoon);
        }
        helper.succeed();
    }

    /** Everything above the arena's floor back to air (between the seeds of one test). */
    static void clearArena(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(origin.getX(), origin.getY() + 1, origin.getZ(), origin.getX() + SIZE - 1,
                origin.getY() + HEIGHT - 2, origin.getZ() + SIZE - 1)) {
            if (!level.getBlockState(p).isAir()) {
                level.removeBlockEntity(p);
                level.setBlock(p, air, Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
    }

    private static void placeOnCoast(GameTestHelper helper, ResourceKey<Structure> key, PortKind kind, long seed, boolean pads, String prefix,
                                     int lagoon) {
        ServerLevel level = helper.getLevel();
        PortStructure structure = PortSiteGameTests.structure(level, key);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int seaY = origin.getY() + SEA_Y;
        BlockPos site = new BlockPos(origin.getX() + PortTerrainGameTests.SITE_X, seaY, origin.getZ() + PortTerrainGameTests.SITE_Z);
        BlockPos planSite = new BlockPos(PortSiteGameTests.PLAN_X, seaY, PortSiteGameTests.PLAN_SHORE_Z + 9);
        int dx = site.getX() - planSite.getX();
        int dz = site.getZ() - planSite.getZ();
        buildCoast(helper, seaY, dx, dz, lagoon);
        ChunkGenerator gen = PortSiteGameTests.bumpyGenerator(level, (x, z) -> lagoon > 0 && inLagoon(x, z) && z >= PortSiteGameTests.PLAN_SHORE_Z
                ? seaY + 1 : PortSiteGameTests.bumpySurface(seaY, x, z) + 1);
        PortStructure.Terrain terrain = (x, z) -> firstFree(seaY, x, z, lagoon);
        List<StructurePiece> pieces = PortSiteGameTests.plan(helper, level, structure, gen, planSite, seaY, terrain, seed).orElse(null);
        helper.assertTrue(pieces != null, key.location() + " seed " + seed + ": the coast gives a port");
        pieces.forEach(p -> {
            p.move(dx, 0, dz);
            if (p instanceof PoolElementStructurePiece pe) PlanRepair.shiftJunctions(pe, 0, dx, dz);
        });
        BoundingBox arena = new BoundingBox(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + SIZE - 1,
                origin.getY() + HEIGHT - 1, origin.getZ() + SIZE - 1);
        pieces.removeIf(p -> !PortTerrainGameTests.insideXZ(arena, p.getBoundingBox()));
        StructureStart start = new StructureStart(structure, new ChunkPos(site), 0, new PiecesContainer(pieces));
        PortTerrainGameTests.clearCeiling(helper);
        PortTerrainGameTests.place(level, start);
        StructureTemplateManager templates = level.getStructureManager();

        // the pads: ground under every foundation cell, no terrain inside the walls
        int padded = 0;
        int reclaimed = 0;
        List<String> unsupported = new ArrayList<>();
        List<String> inside = new ArrayList<>();
        for (int i = 1; i < pieces.size(); i++) {
            if (!Terraform.padded(pieces, i)) continue;
            PoolElementStructurePiece p = (PoolElementStructurePiece) pieces.get(i);
            padded++;
            BoundingBox box = p.getBoundingBox();
            boolean overLagoon = lagoon > 0 && inLagoon((box.minX() + box.maxX()) / 2 - dx, (box.minZ() + box.maxZ()) / 2 - dz);
            if (overLagoon) reclaimed++;
            for (BlockPos cell : DoorClearing.cells(p, templates, 0)) {
                BlockState under = level.getBlockState(cell.below());
                if (under.isAir() || NaturalGround.isFluid(under) || under.canBeReplaced()) {
                    unsupported.add(PortSiteGameTests.name(p) + " " + cell.below().toShortString() + " " + under.getBlock());
                }
            }
            Predicate<BlockPos> own = DoorClearing.templateCells(p, templates);
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY() + 1, box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (!own.test(pos) && DoorClearing.owner(pos, p, pieces) == null && NaturalGround.is(level.getBlockState(pos))
                        && !level.getBlockState(pos).canBeReplaced()) {
                    String in = "";
                    for (StructurePiece o : pieces) {
                        if (o != p && o.getBoundingBox().isInside(pos)) in += " in " + PortSiteGameTests.name(o) + " " + o.getBoundingBox();
                    }
                    inside.add(PortSiteGameTests.name(p) + " " + box + " " + pos.toShortString() + " " + level.getBlockState(pos).getBlock() + in);
                }
            }
        }
        List<String> blocked = DoorAccess.blockedDoors(level, start.getBoundingBox());
        Port port = PortRegistry.get(level.getServer()).index()
                .byId(PortService.portId(kind, PortService.centreOf(new PiecesContainer(pieces)))).orElse(null);
        int[] front = frontDepth(level, pieces, templates, arena, seaY);
        Constants.LOG.info("STR10 {} seed {} pads {}: {} pieces, {} padded ({} over the lagoon), {} cells unsupported, {} terrain cells "
                        + "inside, {} blocked doors, front columns {} of {} ship-deep", key.location(), seed, pads, pieces.size(), padded,
                reclaimed, unsupported.size(), inside.size(), blocked.size(), front[1], front[0]);
        write(level, start, origin, prefix + key.location().getPath() + "_" + seed + ".schem");
        helper.assertTrue(port != null, key.location() + ": the port is registered");
        helper.assertTrue(blocked.isEmpty(), key.location() + ": " + blocked.size() + " blocked doors: " + blocked);
        if (pads) {
            helper.assertTrue(padded >= 3, key.location() + ": padded pieces " + padded);
            helper.assertTrue(unsupported.isEmpty(), key.location() + ": " + unsupported.size() + " foundation cells over nothing: "
                    + unsupported.subList(0, Math.min(12, unsupported.size())));
            helper.assertTrue(inside.isEmpty(), key.location() + ": " + inside.size() + " terrain cells inside buildings: "
                    + inside.subList(0, Math.min(12, inside.size())));
            helper.assertTrue(front[0] == 0 || front[1] * 10 >= front[0] * 9, key.location() + ": only " + front[1] + " of " + front[0]
                    + " water columns in front of the pier are ship-deep");
        }
    }

    /**
     * {water, deep}: the columns in front of the port's berth pieces ({@link BerthBasins#fronts}) inside the arena that are
     * water at the sea surface, and how many of them are water {@link BerthBasins#depth()} rows down (or a structure block).
     */
    static int[] frontDepth(ServerLevel level, List<StructurePiece> pieces, StructureTemplateManager templates, BoundingBox arena, int seaY) {
        int water = 0;
        int deep = 0;
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (ShipSpot.Rect r : BerthBasins.fronts(pieces, templates, WorldConfig.PORTS_SHIP_CLEARANCE.get())) {
            for (int x = Math.max(r.minX(), arena.minX() + 1); x <= Math.min(r.maxX(), arena.maxX() - 1); x++) {
                for (int z = Math.max(r.minZ(), arena.minZ() + 1); z <= Math.min(r.maxZ(), arena.maxZ() - 1); z++) {
                    if (!seen.add(BlockPos.asLong(x, 0, z))) continue;
                    if (!level.getBlockState(new BlockPos(x, seaY, z)).is(Blocks.WATER)) continue;
                    water++;
                    BlockState bottom = level.getBlockState(new BlockPos(x, seaY - BerthBasins.depth(), z));
                    if (bottom.is(Blocks.WATER) || BerthBasins.isStructure(bottom)) deep++;
                }
            }
        }
        return new int[] {water, deep};
    }

    private static void write(ServerLevel level, StructureStart start, BlockPos origin, String name) {
        BoundingBox b = start.getBoundingBox();
        int m = PortTerrainGameTests.MARGIN;
        BoundingBox region = new BoundingBox(b.minX() - m, Math.max(level.getMinBuildHeight(), b.minY() - m), b.minZ() - m, b.maxX() + m,
                Math.min(level.getMaxBuildHeight() - 1, b.maxY() + m), b.maxZ() + m);
        try {
            RegionSchematic.write(level, region, origin, StructureLayoutGameTests.dir().resolve(name));
        } catch (IOException e) {
            throw new IllegalStateException("could not write the region", e);
        }
    }

    /** {@link PortTerrainGameTests#buildBumpyShore} with the lagoon: stone, sand under {@code lagoonDepth} rows of water. */
    static void buildCoast(GameTestHelper helper, int seaY, int dx, int dz, int lagoonDepth) {
        PortTerrainGameTests.buildBumpyShore(helper, seaY, dx, dz);
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int ax = origin.getX() + x;
                int az = origin.getZ() + z;
                if (lagoonDepth <= 0 || !inLagoon(ax - dx, az - dz)) continue;
                for (int y = seaY - lagoonDepth - 2; y <= seaY + 8; y++) {
                    BlockState state = y < seaY - lagoonDepth ? Blocks.STONE.defaultBlockState()
                            : y == seaY - lagoonDepth ? Blocks.SAND.defaultBlockState()
                            : y <= seaY ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    level.setBlock(new BlockPos(ax, y, az), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    // --- one house over a lagoon ------------------------------------------------------------------------------

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 200)
    public static void aHouseOverAShallowLagoonStandsOnReclaimedGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplateManager manager = level.getStructureManager();
        TerraformRules.Rules rules = new TerraformRules.Rules(2, 6, 4, 4);
        int[] reclaimedColumns = house(helper, manager, 3, rules, new BlockPos(4, 1, 4));
        helper.assertTrue(reclaimedColumns[0] > 0 && reclaimedColumns[1] == reclaimedColumns[0],
                "three rows of water: every footprint column filled to the floor (" + reclaimedColumns[1] + " of " + reclaimedColumns[0] + ")");
        int[] deep = house(helper, manager, 6, rules, new BlockPos(24, 1, 24));
        helper.assertTrue(deep[1] == 0, "six rows of water (deeper than max_fill_depth): nothing reclaimed (" + deep[1] + ")");
        helper.succeed();
    }

    /**
     * A {@code house_small} with its foundation on the row above a pool {@code depth} deep (sand floor) at {@code at}
     * (relative), padded as a building: {footprint columns, columns solid from under the foundation to the pool's floor}.
     */
    private static int[] house(GameTestHelper helper, StructureTemplateManager manager, int depth, TerraformRules.Rules rules, BlockPos at) {
        ServerLevel level = helper.getLevel();
        StructureTemplate template = manager.get(Constants.id("village/house_small")).orElseThrow();
        BlockPos origin = helper.absolutePos(at.above(depth + 1));
        StructurePlaceSettings settings = new StructurePlaceSettings();
        BoundingBox box = template.getBoundingBox(settings, origin);
        int floor = origin.getY() - depth - 1;
        for (int x = box.minX() - 4; x <= box.maxX() + 4; x++) {
            for (int z = box.minZ() - 4; z <= box.maxZ() + 4; z++) {
                level.setBlock(new BlockPos(x, floor, z), Blocks.SAND.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = floor + 1; y < origin.getY(); y++) level.setBlock(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        template.placeInWorld(level, origin, origin, settings, level.getRandom(), Block.UPDATE_CLIENTS);
        PoolElementStructurePiece piece = new PoolElementStructurePiece(manager,
                StructurePoolElement.single(Constants.id("village/house_small").toString()).apply(StructureTemplatePool.Projection.RIGID),
                origin, 0, Rotation.NONE, box, LiquidSettings.APPLY_WATERLOGGING);
        BoundingBox column = new BoundingBox(box.minX() - 8, level.getMinBuildHeight(), box.minZ() - 8, box.maxX() + 8,
                level.getMaxBuildHeight(), box.maxZ() + 8);
        Terraform.pad(level, column, piece, List.of(piece), manager, rules, true);
        int columns = 0;
        int solid = 0;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                columns++;
                boolean full = true;
                for (int y = floor + 1; y < box.minY(); y++) {
                    BlockState s = level.getBlockState(new BlockPos(x, y, z));
                    if (s.isAir() || NaturalGround.isFluid(s)) full = false;
                }
                if (full) solid++;
            }
        }
        return new int[] {columns, solid};
    }

    // --- the plan ---------------------------------------------------------------------------------------------

    @ModGameTest(timeoutTicks = 1200, batch = "pirates_n_ships_config_world_terraform_plan")
    public static void theLagoonIsReclaimedInThePlan(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = PortSiteGameTests.seaY(helper);
        BlockPos site = new BlockPos(PortSiteGameTests.PLAN_X, seaY, PortSiteGameTests.PLAN_SHORE_Z + 9);
        PortStructure structure = PortSiteGameTests.structure(level, VillageKeys.SEAFARER_VILLAGE);
        ChunkGenerator gen = PortSiteGameTests.bumpyGenerator(level, (x, z) -> inLagoon(x, z) ? seaY + 1 : PortSiteGameTests.bumpySurface(seaY, x, z) + 1);
        // a share of 0: the plan is kept however much of it the lagoon takes, so the kept pieces can be compared
        ConfigOverrides.Handle<Double> share = ConfigOverrides.apply(WorldConfig.STRUCTURE_MIN_PORT_SHARE, 0.0);
        try {
            int sumOn3 = 0, sumOff3 = 0, sumOn6 = 0, sumOff6 = 0;
            for (long seed : new long[] {7L, 11L, 2024L}) {
                int on3 = kept(helper, level, structure, gen, site, seaY, 3, seed);
                int on6 = kept(helper, level, structure, gen, site, seaY, 6, seed);
                ConfigOverrides.Handle<Boolean> off = ConfigOverrides.apply(WorldConfig.TERRAFORM_ENABLED, false);
                int off3, off6;
                try {
                    off3 = kept(helper, level, structure, gen, site, seaY, 3, seed);
                    off6 = kept(helper, level, structure, gen, site, seaY, 6, seed);
                } finally {
                    off.restore();
                }
                Constants.LOG.info("STR10 lagoon plan seed {}: kept over 3 deep {} with pads, {} without; over 6 deep {} with, {} without",
                        seed, on3, off3, on6, off6);
                helper.assertTrue(on6 == off6, "seed " + seed + ": six deep is not reclaimed (" + on6 + " vs " + off6 + ")");
                sumOn3 += on3;
                sumOff3 += off3;
                sumOn6 += on6;
                sumOff6 += off6;
            }
            helper.assertTrue(sumOn3 > sumOff3, "three deep: the pads keep more pieces (" + sumOn3 + " vs " + sumOff3 + ")");
        } finally {
            share.restore();
        }
        helper.succeed();
    }

    private static int kept(GameTestHelper helper, ServerLevel level, PortStructure structure, ChunkGenerator gen, BlockPos site, int seaY,
                            int depth, long seed) {
        PortStructure.Terrain terrain = (x, z) -> firstFree(seaY, x, z, depth);
        return PortSiteGameTests.plan(helper, level, structure, gen, site, seaY, terrain, seed).map(List::size).orElse(0);
    }

    // --- the search -------------------------------------------------------------------------------------------

    @ModGameTest(timeoutTicks = 600)
    public static void theSearchMovesOffACliff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = PortSiteGameTests.seaY(helper);
        // the chunk at (PLAN_X, PLAN_SHORE_Z + 8); a cliff ten high east of x PLAN_X - 12, a flat low shore west of it
        BlockPos middle = new BlockPos(PortSiteGameTests.PLAN_X + 8, seaY, PortSiteGameTests.PLAN_SHORE_Z + 8);
        int cliffFrom = PortSiteGameTests.PLAN_X - 12;
        PortStructure.Terrain terrain = (x, z) -> z < PortSiteGameTests.PLAN_SHORE_Z ? seaY - 6 : x >= cliffFrom ? seaY + 12 : seaY + 2;
        ChunkGenerator gen = PortSiteGameTests.bumpyGenerator(level, (x, z) -> z < PortSiteGameTests.PLAN_SHORE_Z ? seaY + 1
                : x >= cliffFrom ? seaY + 12 : seaY + 2);
        PortStructure structure = PortSiteGameTests.structure(level, VillageKeys.SEAFARER_VILLAGE);
        Structure.GenerationContext context = new Structure.GenerationContext(level.registryAccess(), gen, gen.getBiomeSource(),
                level.getChunkSource().randomState(), level.getStructureManager(), 7L, new ChunkPos(middle), level, b -> true);
        Optional<Structure.GenerationStub> atMiddle = structure.plan(context, middle, seaY, terrain, structure.maxDepth());
        helper.assertTrue(atMiddle.isEmpty(), "the cliff at the chunk's middle gives no port");
        Optional<Structure.GenerationStub> searched = structure.search(context, middle, seaY, terrain, structure.maxDepth());
        helper.assertTrue(searched.isPresent(), "the search finds the flat shore");
        PlanReport report = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow();
        helper.assertTrue(report.site != null && report.site.x() < cliffFrom, "the site lies west of the cliff: " + report.line());
        Constants.LOG.info("STR10 search off a cliff: {}", report.line());
        // the same with the search's radius at its cap: every point keeps the port in vanilla's window
        helper.assertTrue(Math.abs(report.site.dx()) <= SiteSearch.radiusCap(structure.maxDistanceFromCenter())
                && Math.abs(report.site.dz()) <= SiteSearch.radiusCap(structure.maxDistanceFromCenter()), "within the cap");
        helper.succeed();
    }
}
