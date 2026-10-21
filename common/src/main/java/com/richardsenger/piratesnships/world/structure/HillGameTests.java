package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.CoastBuilder;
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
import com.richardsenger.piratesnships.world.village.VillageKeys;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * STR13 on placed blocks (design.md §10.1 "Hills used, not flattened"): ports on a coast with a hill six rows high crossing
 * it a little inland, built of grass, dirt and stone, planned and placed like {@link TerraformGameTests}' coasts.
 *
 * <ul>
 *     <li>{@link #villageOnAHill} (seeds 7, 1234 and 5150, written as {@code str13_seafarer_village_<seed>.schem} for the
 *     renders), {@link #islandOnAHill}, {@link #outpostOnAHill}: the streets climb the hill by stair pieces
 *     ({@link TrailStairs}; at least one over the village's seeds); <b>no trail piece ends against a face</b> higher than
 *     a block (the cell beyond each of its open connectors, and beyond a dead end's far side, rises at most a block over
 *     its row); <b>every cut taller than a block is walled</b> (no column of bare natural ground two rows or more over a
 *     trail's floor or a pad's cut beside it, within {@code max_cut}); <b>every building's door is reached</b> from its
 *     street by steps of at most a block (a walk over the placed blocks from the joint to a door); the port registers;
 *     STR21: <b>no stone mass</b> (no 3×3×3 volume of the wall's stone outside the pieces) and <b>no wall away from a
 *     cut</b> (every wall column beside a worked column, or a terrace's upper wall), {@link WallChecks}.</li>
 *     <li>{@link #theHillIsCutAwayWithoutTheHillRules}: the village on the same hill with {@code world.structures.hills.*}
 *     off places no stair piece and leaves bare faces (the comparison, logged).</li>
 * </ul>
 */
public final class HillGameTests {

    static final int SEA_Y = PortSiteGameTests.SEA_Y;
    static final int SIZE = PortTerrainGameTests.SIZE;
    static final int HEIGHT = PortTerrainGameTests.HEIGHT;
    /** The hill's foot, rows of rise and run, in plan coordinates: inland of the dock head, across the whole coast. */
    static final int HILL_Z = PortSiteGameTests.PLAN_SHORE_Z + 22;
    static final int HILL_RISE = 6;
    static final int HILL_RUN = 10;
    /**
     * The largest step a walker takes, up or down: a block, measured between collision tops, with a jump's slack (a jump
     * clears 1.25), so a dirt path's 15/16 to a full block's top counts as one block.
     */
    static final double JUMP = 1.2;

    private HillGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(HillGameTests.class);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 900, batch = "pirates_n_ships_hills")
    public static void villageOnAHill(GameTestHelper helper) {
        int stairs = 0;
        long[] seeds = {7L, 1234L, 5150L};
        for (int i = 0; i < seeds.length; i++) {
            if (i > 0) TerraformGameTests.clearArena(helper);
            stairs += placeOnHill(helper, VillageKeys.SEAFARER_VILLAGE, PortKind.SEAFARER_VILLAGE, seeds[i], "str13_", true).stairs;
        }
        helper.assertTrue(stairs >= 1, "the villages climb the hill by stairs: " + stairs + " stair pieces");
        helper.succeed();
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_hills")
    public static void islandOnAHill(GameTestHelper helper) {
        placeOnHill(helper, IslandKeys.PIRATE_ISLAND, PortKind.PIRATE_ISLAND, 11L, "str13_", true);
        helper.succeed();
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_hills")
    public static void outpostOnAHill(GameTestHelper helper) {
        placeOnHill(helper, OutpostKeys.NAVY_OUTPOST, PortKind.NAVY_OUTPOST, 2024L, "str13_", true);
        helper.succeed();
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_config_world_hills_off")
    public static void theHillIsCutAwayWithoutTheHillRules(GameTestHelper helper) {
        com.richardsenger.piratesnships.core.gametest.ConfigOverrides.during(helper, WorldConfig.HILLS_STAIRS, false);
        com.richardsenger.piratesnships.core.gametest.ConfigOverrides.during(helper, WorldConfig.HILLS_TERRACES, false);
        com.richardsenger.piratesnships.core.gametest.ConfigOverrides.during(helper, WorldConfig.HILLS_RETAINING_WALLS, false);
        Found off = placeOnHill(helper, VillageKeys.SEAFARER_VILLAGE, PortKind.SEAFARER_VILLAGE, 7L, "str13_off_", false);
        helper.assertTrue(off.stairs == 0, "no stair piece with the hill rules off: " + off.stairs);
        helper.assertTrue(off.bareFaces > 0, "the hill is cut into, leaving bare faces, with the hill rules off");
        helper.succeed();
    }

    /** What a placement found. */
    record Found(int stairs, int bareFaces) {
    }

    /** The coast's surface row in plan coordinates: {@link PortSiteGameTests#bumpySurface} with the hill on it. */
    static int surface(int seaY, int x, int z) {
        int base = PortSiteGameTests.bumpySurface(seaY, x, z);
        if (z < PortSiteGameTests.PLAN_SHORE_Z) return base;
        return base + hill(z);
    }

    /** The hill's rows at plan row {@code z}: none before its foot, rising evenly over {@link #HILL_RUN} rows, then all. */
    static int hill(int z) {
        if (z < HILL_Z) return 0;
        return Math.min(HILL_RISE, (z - HILL_Z + 1) * HILL_RISE / HILL_RUN);
    }

    private static Found placeOnHill(GameTestHelper helper, ResourceKey<Structure> key, PortKind kind, long seed, String prefix, boolean strict) {
        ServerLevel level = helper.getLevel();
        PortStructure structure = PortSiteGameTests.structure(level, key);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int seaY = origin.getY() + SEA_Y;
        // the site's chunk phase is fixed (x on a chunk's first column), so a run does not depend on the test's grid slot
        int siteX = origin.getX() + PortTerrainGameTests.SITE_X;
        BlockPos site = new BlockPos(siteX + Math.floorMod(-siteX, 16), seaY, origin.getZ() + PortTerrainGameTests.SITE_Z);
        BlockPos planSite = new BlockPos(PortSiteGameTests.PLAN_X, seaY, PortSiteGameTests.PLAN_SHORE_Z + 9);
        int dx = site.getX() - planSite.getX();
        int dz = site.getZ() - planSite.getZ();
        buildHill(helper, seaY, dx, dz);
        ChunkGenerator gen = PortSiteGameTests.bumpyGenerator(level, (x, z) -> surface(seaY, x, z) + 1);
        PortStructure.Terrain terrain = (x, z) -> z < PortSiteGameTests.PLAN_SHORE_Z ? seaY - 4 : surface(seaY, x, z) + 1;
        List<StructurePiece> pieces = PortSiteGameTests.plan(helper, level, structure, gen, planSite, seaY, terrain, seed).orElse(null);
        helper.assertTrue(pieces != null, key.location() + " seed " + seed + ": the hill coast gives a port");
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
        String name = key.location().getPath() + " seed " + seed;

        int stairs = 0;
        for (StructurePiece piece : pieces) if (TrailStairs.isStair(piece)) stairs++;
        List<String> ends = openEnds(level, pieces, templates);
        List<String> bare = bareFaces(level, pieces, templates);
        List<String> doors = unreachableDoors(level, pieces, templates);
        List<String> blocked = DoorAccess.blockedDoors(level, start.getBoundingBox());
        WallChecks.Measure walls = WallChecks.measure(level, pieces, templates, PortTerrainGameTests.MARGIN);
        Constants.LOG.info("STR21 {} on the hill: {}", name, walls.line());
        Port port = PortRegistry.get(level.getServer()).index()
                .byId(PortService.portId(kind, PortService.centreOf(new PiecesContainer(pieces)))).orElse(null);
        Constants.LOG.info("STR13 {} on the hill: {} pieces, {} stair pieces, {} ends against a face, {} bare faces, {} doors not "
                        + "reached, {} blocked doors; {}", name, pieces.size(), stairs, ends.size(), bare.size(), doors.size(), blocked.size(),
                PlanReport.latest(kind).map(PlanReport::line).orElse(""));
        if (!doors.isEmpty()) Constants.LOG.info("STR13 {}: doors not reached {}", name, first(doors));
        write(level, start, origin, prefix + key.location().getPath() + "_" + seed + ".schem");
        helper.assertTrue(port != null, name + ": the port is registered");
        if (strict) {
            helper.assertTrue(ends.isEmpty(), name + ": " + ends.size() + " trail ends against a face: " + first(ends));
            helper.assertTrue(bare.isEmpty(), name + ": " + bare.size() + " cut faces without a wall: " + first(bare));
            helper.assertTrue(doors.isEmpty(), name + ": " + doors.size() + " doors not reached from the street: " + first(doors));
            helper.assertTrue(blocked.isEmpty(), name + ": " + blocked.size() + " blocked doors: " + first(blocked));
            helper.assertTrue(walls.masses().isEmpty(), name + ": " + walls.masses().size() + " solid stone volumes outside the pieces: "
                    + first(walls.masses()));
            helper.assertTrue(walls.far().isEmpty(), name + ": " + walls.far().size() + " wall columns away from every cut: " + first(walls.far()));
        }
        return new Found(stairs, bare.size());
    }

    private static List<String> first(List<String> problems) {
        return problems.subList(0, Math.min(10, problems.size()));
    }

    private static void write(ServerLevel level, StructureStart start, BlockPos origin, String file) {
        BoundingBox b = start.getBoundingBox();
        int m = PortTerrainGameTests.MARGIN;
        BoundingBox region = new BoundingBox(b.minX() - m, Math.max(level.getMinBuildHeight(), b.minY() - m), b.minZ() - m, b.maxX() + m,
                Math.min(level.getMaxBuildHeight() - 1, b.maxY() + m), b.maxZ() + m);
        try {
            RegionSchematic.write(level, region, origin, StructureLayoutGameTests.dir().resolve(file));
        } catch (IOException e) {
            throw new IllegalStateException("could not write the region", e);
        }
    }

    /**
     * The hill coast in the arena (plan column = arena column minus ({@code dx}, {@code dz})): stone under the sea and
     * water up to its surface; on land stone, three rows of dirt and a grass block on top.
     */
    static void buildHill(GameTestHelper helper, int seaY, int dx, int dz) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        // TST3: written per chunk section, without a block update each (CoastBuilder); the same blocks
        BlockPos from = origin.above();
        CoastBuilder.fill(level, from, SIZE, CoastBuilder.TALL, SIZE, (x, ry, z) -> {
            int ax = from.getX() + x;
            int az = from.getZ() + z;
            int y = from.getY() + ry;
            int top = surface(seaY, ax - dx, az - dz);
            if (y > Math.max(seaY, top)) return null;
            boolean sea = az - dz < PortSiteGameTests.PLAN_SHORE_Z;
            boolean rim = x == 0 || x == SIZE - 1 || z == 0;
            if (sea) return y <= seaY - 5 || rim && y <= seaY ? stone : water;
            if (y < top - 3) return stone;
            return y < top ? dirt : grass;
        });
    }

    // --- the checks ---------------------------------------------------------------------------------------------

    /**
     * The trail pieces' open ends against a face: for every connector of a trail piece that leads on (its name not a
     * building's, a hut's or a decoration's) and has no piece beyond it, and beyond a dead end's far side, the cell beyond
     * the box whose ground stands two rows or more over the piece's row there.
     */
    static List<String> openEnds(BlockGetter level, List<StructurePiece> pieces, StructureTemplateManager templates) {
        List<String> out = new ArrayList<>();
        List<LandFilter.Node> nodes = PortStructure.landNodes(pieces);
        for (int i = 1; i < pieces.size(); i++) {
            if (!(pieces.get(i) instanceof PoolElementStructurePiece trail) || !TrailSlabs.isTrail(trail)) continue;
            boolean leadsOn = false;
            for (StructureTemplate.StructureBlockInfo jigsaw : trail.getElement().getShuffledJigsawBlocks(templates, trail.getPosition(),
                    trail.getRotation(), net.minecraft.util.RandomSource.create(0L))) {
                if (!TrailStairs.leadsOnConnector(jigsaw)) continue;
                Direction facing = JigsawBlock.getFrontFacing(jigsaw.state());
                leadsOn = true;
                check(level, pieces, trail, jigsaw.pos().relative(facing), jigsaw.pos().getY() - 1, out);
            }
            if (!leadsOn) {
                BlockPos far = WallRuns.farEnd(pieces, nodes, i, templates);
                if (far == null) continue;
                StructureTemplate.StructureBlockInfo in = PlanRepair.connector(pieces, nodes, i, templates);
                if (in == null) continue;
                Direction ahead = JigsawBlock.getFrontFacing(in.state());
                Integer floor = TrailStairs.floors(trail, templates).get(TrailStairs.column(far.getX(), far.getZ()));
                check(level, pieces, trail, far.relative(ahead), floor == null ? trail.getBoundingBox().minY() - 1 : floor, out);
            }
        }
        return out;
    }

    private static void check(BlockGetter level, List<StructurePiece> pieces, StructurePiece own, BlockPos beyond, int row, List<String> out) {
        for (StructurePiece other : pieces) {
            BoundingBox b = other.getBoundingBox();
            if (beyond.getX() >= b.minX() && beyond.getX() <= b.maxX() && beyond.getZ() >= b.minZ() && beyond.getZ() <= b.maxZ()) return;
        }
        int face = 0;
        while (face < 8 && solid(level, beyond.atY(row + 1 + face))) face++;
        if (face >= 2) {
            out.add(PortSiteGameTests.name(own) + " " + own.getBoundingBox() + " ends at " + beyond.atY(row).toShortString() + " against a face "
                    + face + " high (" + level.getBlockState(beyond.atY(row + 1)).getBlock() + ")");
        }
    }

    private static boolean solid(BlockGetter level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /**
     * Cut faces without a wall: a natural column (outside every piece's box, not worked itself) beside a trail's floor
     * ({@link TrailStairs#floors}, not a stair street's, whose own walls hold its sides) or a pad's cut ring column, whose
     * natural ground stands two rows or more over that floor within {@code wall_max_rows} rows (STR21).
     */
    static List<String> bareFaces(BlockGetter level, List<StructurePiece> pieces, StructureTemplateManager templates) {
        List<String> out = new ArrayList<>();
        int cap = WorldConfig.TERRAFORM_WALL_MAX_ROWS.get();
        BoundingBox all = null;
        for (StructurePiece p : pieces) all = all == null ? p.getBoundingBox() : BoundingBox.encapsulatingBoxes(List.of(all, p.getBoundingBox())).orElse(all);
        if (all == null) return out;
        BoundingBox around = new BoundingBox(all.minX() - 4, all.minY(), all.minZ() - 4, all.maxX() + 4, all.maxY(), all.maxZ() + 4);
        Map<Long, Integer> worked = RetainingWalls.floors(level, around, pieces, templates);
        Map<Long, Integer> floors = RetainingWalls.sources(level, around, pieces, templates);
        Set<Long> seen = new HashSet<>();
        for (Map.Entry<Long, Integer> e : floors.entrySet()) {
            int cx = (int) (e.getKey() >> 32);
            int cz = (int) (long) e.getKey();
            int floor = e.getValue();
            for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                int x = cx + side.getStepX();
                int z = cz + side.getStepZ();
                if (insideAny(pieces, x, z) || worked.containsKey(TrailStairs.column(x, z)) || !seen.add(TrailStairs.column(x, z) ^ ((long) floor << 20))) continue;
                int natural = 0;
                // a face only where it is open: the worked column is free on that row (not walled or built up itself)
                while (natural < cap && RetainingWalls.solidGround(level.getBlockState(new BlockPos(x, floor + 1 + natural, z)))
                        && !solid(level, new BlockPos(cx, floor + 1 + natural, cz))) {
                    natural++;
                }
                if (natural >= 2) {
                    StringBuilder column = new StringBuilder();
                    for (int y = floor - 1; y <= floor + 6; y++) {
                        column.append(' ').append(y).append('=').append(level.getBlockState(new BlockPos(x, y, z)).getBlock().getDescriptionId()
                                .replace("block.minecraft.", "")).append('/')
                                .append(level.getBlockState(new BlockPos(cx, y, cz)).getBlock().getDescriptionId().replace("block.minecraft.", ""));
                    }
                    String owner = "";
                    for (StructurePiece p : pieces) {
                        BoundingBox b = p.getBoundingBox();
                        if (b.inflatedBy(3).isInside(new BlockPos(cx, b.minY(), cz))) owner += " near " + PortSiteGameTests.name(p) + " " + b;
                    }
                    out.add(x + " " + z + ": " + natural + " rows of " + level.getBlockState(new BlockPos(x, floor + 1, z)).getBlock()
                            + " over the floor " + floor + " beside " + cx + " " + cz + " [" + column + "]" + owner);
                }
            }
        }
        return out;
    }

    private static boolean insideAny(List<StructurePiece> pieces, int x, int z) {
        for (StructurePiece p : pieces) {
            BoundingBox b = p.getBoundingBox();
            if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) return true;
        }
        return false;
    }

    /**
     * The buildings on a trail none of whose doors is reached from the joint with their street, walking on the placed
     * blocks: a walker stands on a block with two free rows over it (a door counts as free) and steps to a neighbouring
     * column whose surface lies at most a block higher or lower (a slab's or a stair's top counts as its height), or
     * climbs a ladder beside it (with an open trapdoor at its top as the hatch it climbs through).
     */
    static List<String> unreachableDoors(BlockGetter level, List<StructurePiece> pieces, StructureTemplateManager templates) {
        List<String> out = new ArrayList<>();
        List<LandFilter.Node> nodes = PortStructure.landNodes(pieces);
        for (int i = 1; i < pieces.size(); i++) {
            if (!Terraform.padded(pieces, i)) continue;
            PoolElementStructurePiece building = (PoolElementStructurePiece) pieces.get(i);
            List<DoorClearing.Door> doors = DoorClearing.doors(building, templates);
            if (doors.isEmpty()) continue;
            int p = nodes.get(i).parent();
            if (p < 1 || !(pieces.get(p) instanceof PoolElementStructurePiece street) || !TrailSlabs.isTrail(street)) continue;
            var up = building.getJunctions().get(0);
            StructureTemplate.StructureBlockInfo joint = WallRuns.jigsawAt(street, templates, up.getSourceX(), up.getSourceZ());
            if (joint == null) continue;
            BoundingBox area = BoundingBox.encapsulatingBoxes(List.of(building.getBoundingBox(), street.getBoundingBox())).orElseThrow().inflatedBy(3);
            Set<Long> goals = new HashSet<>();
            // at the door: under it, or on either side of it (a walker there opens it)
            for (DoorClearing.Door door : doors) {
                goals.add(door.pos().below().asLong());
                for (Direction side : new Direction[] {door.facing(), door.facing().getOpposite()}) {
                    for (int dy = -2; dy <= 0; dy++) goals.add(door.pos().relative(side).above(dy).asLong());
                }
            }
            if (!reaches(level, joint.pos(), area, goals)) {
                out.add(PortSiteGameTests.name(building) + " at " + building.getBoundingBox() + " (floor " + building.getBoundingBox().minY()
                        + ", street row " + (joint.pos().getY() - 1) + ", joint " + joint.pos().toShortString() + ", doors "
                        + doors.stream().map(d -> d.pos().toShortString() + " " + d.facing()).toList() + ")");
                StringBuilder map = new StringBuilder();
                int f = building.getBoundingBox().minY();
                for (int z = area.minZ(); z <= area.maxZ(); z++) {
                    map.append('\n').append(z).append(": ");
                    for (int x = area.minX(); x <= area.maxX(); x++) {
                        int best = Integer.MIN_VALUE;
                        for (int y = f + 8; y >= f - 8; y--) {
                            if (standable(level, new BlockPos(x, y, z))) {
                                best = y;
                                break;
                            }
                        }
                        boolean door = false;
                        for (DoorClearing.Door d : doors) door |= d.pos().getX() == x && d.pos().getZ() == z;
                        boolean j = joint.pos().getX() == x && joint.pos().getZ() == z;
                        map.append(door ? 'D' : j ? 'J' : best == Integer.MIN_VALUE ? '#' : (char) ('a' + Math.max(0, Math.min(25, best - f + 8))));
                    }
                }
                Constants.LOG.info("STR13 walk map of {} (x from {}, 'i' = the floor row): {}", PortSiteGameTests.name(building), area.minX(), map);
                Direction in = JigsawBlock.getFrontFacing(joint.state());
                StringBuilder line = new StringBuilder();
                for (int k = -1; k <= 3; k++) {
                    BlockPos c = joint.pos().relative(in, k);
                    line.append("\n ").append(c.getX()).append(' ').append(c.getZ()).append(':');
                    for (int y = f - 3; y <= f + 3; y++) {
                        line.append(' ').append(y).append('=').append(level.getBlockState(c.atY(y)).getBlock().getDescriptionId()
                                .replace("block.minecraft.", ""));
                    }
                }
                Constants.LOG.info("STR13 line from the joint of {}: {}", PortSiteGameTests.name(building), line);
            }
        }
        return out;
    }

    /** Whether a walk from the column of {@code from} (any support within three rows of it) reaches a support in {@code goals}. */
    private static boolean reaches(BlockGetter level, BlockPos from, BoundingBox area, Set<Long> goals) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        for (int y = from.getY() - 3; y <= from.getY() + 3; y++) {
            BlockPos s = from.atY(y);
            if (standable(level, s)) {
                queue.add(s);
                seen.add(s.asLong());
            }
        }
        int steps = 0;
        while (!queue.isEmpty() && steps++ < 40_000) {
            BlockPos s = queue.poll();
            if (goals.contains(s.asLong())) return true;
            double h = surface(level, s);
            for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                BlockPos n = s.relative(side);
                if (n.getX() < area.minX() || n.getX() > area.maxX() || n.getZ() < area.minZ() || n.getZ() > area.maxZ()) continue;
                for (int dy = -2; dy <= 2; dy++) {
                    BlockPos t = n.above(dy);
                    if (t.getY() < area.minY() - 8 || seen.contains(t.asLong()) || !standable(level, t)) continue;
                    if (Math.abs(surface(level, t) - h) > JUMP) continue;
                    seen.add(t.asLong());
                    queue.add(t);
                }
                // STR13b: a ladder beside the walker's feet is climbed up and down its whole run (the net loft's ladder
                // through the hatch in its landing, STR12a); every row of the run is a place the walker stands
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos feet = n.above(dy + 1);
                    if (!climbable(level, feet)) continue;
                    BlockPos bottom = feet;
                    while (climbable(level, bottom.below()) && bottom.getY() > area.minY() - 8) bottom = bottom.below();
                    for (BlockPos f = bottom; climbable(level, f) && f.getY() <= area.maxY() + 8; f = f.above()) {
                        BlockPos t = f.below();
                        if (seen.add(t.asLong())) queue.add(t);
                    }
                }
            }
        }
        return false;
    }

    /**
     * A support: a block with a collision box, the row over it a walker passes (a door or a gate counts as passable, it
     * opens) and the row over that no full block (a hanging lantern or a sign there is ducked under).
     */
    private static boolean standable(BlockGetter level, BlockPos support) {
        VoxelShape shape = level.getBlockState(support).getCollisionShape(level, support);
        if (shape.isEmpty()) return false;
        BlockPos feet = support.above();
        BlockState s = level.getBlockState(feet);
        if (!(s.getBlock() instanceof DoorBlock) && !(s.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock)
                && !DoorAccess.passable(level, feet, s)) {
            return false;
        }
        BlockPos head = feet.above();
        BlockState h = level.getBlockState(head);
        return h.getBlock() instanceof DoorBlock || !h.isCollisionShapeFullBlock(level, head);
    }

    /** A ladder (or a vine), or an open trapdoor over one, which vanilla climbs as the ladder's top. */
    private static boolean climbable(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(net.minecraft.tags.BlockTags.CLIMBABLE)) return true;
        return state.getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock
                && state.getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN)
                && level.getBlockState(pos.below()).is(Blocks.LADDER);
    }

    private static double surface(BlockGetter level, BlockPos support) {
        return support.getY() + level.getBlockState(support).getCollisionShape(level, support).max(Direction.Axis.Y);
    }
}
