package com.richardsenger.piratesnships.world.village;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.structure.GroundFillPiece;
import com.richardsenger.piratesnships.world.structure.PlanReport;
import com.richardsenger.piratesnships.world.structure.PondRule;
import com.richardsenger.piratesnships.world.structure.PortStructure;
import com.richardsenger.piratesnships.world.structure.RegionSchematic;
import com.richardsenger.piratesnships.world.structure.RoadEndRules;
import com.richardsenger.piratesnships.world.structure.RoadEnds;
import com.richardsenger.piratesnships.world.structure.ShoreBuildings;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Streets never over water, road ends that go somewhere (STR20, design.md §10.1), on {@link VillageLayoutGameTests}'
 * beach and site.
 *
 * <ul>
 *     <li>{@link #outerStreetsEndAtRoadEnds}: over the layout seeds every village has road ends, each hung from a fade
 *     (or straight from a street) that hangs from a street, on the beach's natural ground (dry, the ground within a row of
 *     its bed), more than four blocks from every door; and no street end is left open or at a turning place where the
 *     ground beyond it is open, dry and in reach.</li>
 *     <li>{@link #aLakeEndsTheStreetsBeforeIt}: a lake above the sea over a building of the plan: the building is left
 *     out, no street and no road end stands over the lake, the report counts it.</li>
 *     <li>{@link #aPondUnderAStreetIsFilled}: a pond of 25 columns under a street: the plan keeps the street and fills
 *     the pond; placed for real, no water is left in the pond and the street lies on ground; written as
 *     {@code str20_pond_<seed>.schem}.</li>
 * </ul>
 */
public final class RoadEndGameTests {

    static final long POND_SEED = 1234L;
    static final long LAKE_SEED = 5150L;
    /** The pond's side (25 columns, under {@code pond_fill_columns}). */
    static final int POND = 5;

    private RoadEndGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(RoadEndGameTests.class);
    }

    /** The beach's terrain and water at the plan's site, with {@code pond} (plan columns) a pond whose water top is {@code seaY + 1}. */
    record Coast(int seaY, BoundingBox pond, boolean lake) {

        int firstFree(int x, int z) {
            if (z < VillageLayoutGameTests.PLAN_SHORE_Z) return seaY - 4;
            // a lake as shallow as the pond (its floor above the sea, so the shore rules never take it for the sea)
            if (inPond(x, z)) return seaY + 1;
            return seaY + 2;
        }

        int water(int x, int z) {
            if (z < VillageLayoutGameTests.PLAN_SHORE_Z) return seaY;
            return inPond(x, z) ? seaY + 1 : PondRule.DRY;
        }

        boolean inPond(int x, int z) {
            return pond != null && x >= pond.minX() && x <= pond.maxX() && z >= pond.minZ() && z <= pond.maxZ();
        }
    }

    static List<StructurePiece> plan(GameTestHelper helper, ServerLevel level, int seaY, long seed, Coast coast) {
        return VillageLayoutGameTests.planVillage(helper, level, seaY, seed, null, coast::firstFree, coast::water);
    }

    @ModGameTest(timeoutTicks = 300)
    public static void outerStreetsEndAtRoadEnds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = helper.absolutePos(BlockPos.ZERO).getY() + VillageLayoutGameTests.SEA_Y;
        Coast beach = new Coast(seaY, null, false);
        int total = 0;
        for (long seed : VillageLayoutGameTests.VILLAGE_SEEDS) {
            List<StructurePiece> pieces = plan(helper, level, seaY, seed, beach);
            PlanReport report = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow();
            List<BlockPos> doors = doors(pieces);
            int ends = 0;
            for (int i = 0; i < pieces.size(); i++) {
                StructurePiece piece = pieces.get(i);
                if (!RoadEnds.isRoadEnd(piece)) continue;
                ends++;
                StructurePiece parent = parentOf(pieces, i);
                helper.assertTrue(parent != null, "seed " + seed + ": " + ShoreBuildings.name(piece) + " hangs from a piece");
                if (RoadEnds.isFade(parent)) parent = parentOf(pieces, pieces.indexOf(parent));
                helper.assertTrue(parent != null && isStreet(parent) && !RoadEnds.isRoadPiece(parent),
                        "seed " + seed + ": " + ShoreBuildings.name(piece) + " ends a street, not " + (parent == null ? "nothing" : ShoreBuildings.name(parent)));
                BoundingBox box = piece.getBoundingBox();
                helper.assertTrue(box.minZ() >= VillageLayoutGameTests.PLAN_SHORE_Z, "seed " + seed + ": " + box + " stands on land");
                helper.assertTrue(RoadEndRules.awayFromDoors(box, doors), "seed " + seed + ": " + box + " keeps away from the doors");
                // the beach is flat one above the sand row: the bed lies on the natural surface row (the sand)
                helper.assertTrue(Math.abs(box.minY() - 1 - (seaY + 1)) <= RoadEndRules.MAX_STEP,
                        "seed " + seed + ": " + box + " lies on the ground (bed " + (box.minY() - 1) + ")");
            }
            helper.assertTrue(ends >= 1, "seed " + seed + ": the village has road ends (" + report.line() + ")");
            helper.assertValueEqual(report.roadEnds, ends, "seed " + seed + ": the report counts the road ends");
            // no street end left where the ground beyond it is open
            for (String open : openEnds(pieces, level, seaY)) {
                helper.fail("seed " + seed + ": " + open + " (" + report.line() + ")");
            }
            total += ends;
            Constants.LOG.info("STR20 seed {}: {} road ends, {} turning places replaced", seed, ends, report.replacedEnds);
        }
        helper.assertTrue(total >= VillageLayoutGameTests.VILLAGE_SEEDS.length, "road ends over the seeds: " + total);
        helper.succeed();
    }

    @ModGameTest(timeoutTicks = 200)
    public static void aLakeEndsTheStreetsBeforeIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = helper.absolutePos(BlockPos.ZERO).getY() + VillageLayoutGameTests.SEA_Y;
        List<StructurePiece> dry = plan(helper, level, seaY, LAKE_SEED, new Coast(seaY, null, false));
        // the building farthest inland (the village's edge, so the lake does not take the network behind it): a lake of
        // 14 by 10 (140 columns) round it
        BoundingBox house = null;
        for (StructurePiece p : dry) {
            if (PortStructure.sinksIntoTerrain(p) && (house == null || p.getBoundingBox().maxZ() > house.maxZ())) house = p.getBoundingBox();
        }
        helper.assertTrue(house != null, "the village has a building inland");
        int cx = (house.minX() + house.maxX()) / 2, cz = (house.minZ() + house.maxZ()) / 2;
        BoundingBox lake = new BoundingBox(cx - 7, seaY, cz - 5, cx + 6, seaY + 1, cz + 4);
        Coast coast = new Coast(seaY, lake, true);
        List<StructurePiece> pieces = plan(helper, level, seaY, LAKE_SEED, coast);
        PlanReport report = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow();
        helper.assertTrue(report.water >= 1, "the report counts the pieces left out over the lake: " + report.line());
        for (StructurePiece p : pieces) {
            if (!(p instanceof PoolElementStructurePiece)) continue;
            BoundingBox b = p.getBoundingBox();
            boolean street = isStreet(p) || RoadEnds.isRoadPiece(p);
            boolean building = PortStructure.sinksIntoTerrain(p);
            if (!street && !building) continue;
            BoundingBox own = building ? b.inflatedBy(1, 0, 1) : b;
            for (int x : RoadEndRules.samples(own.minX(), own.maxX())) {
                for (int z : RoadEndRules.samples(own.minZ(), own.maxZ())) {
                    helper.assertFalse(coast.inPond(x, z), ShoreBuildings.name(p) + " at " + b + " stands over the lake at " + x + " " + z);
                }
            }
        }
        helper.assertTrue(pieces.stream().noneMatch(p -> p.getBoundingBox().equals(dryBox(dry, cx, cz))),
                "the building in the lake is left out");
        helper.succeed();
    }

    private static BoundingBox dryBox(List<StructurePiece> dry, int cx, int cz) {
        for (StructurePiece p : dry) {
            BoundingBox b = p.getBoundingBox();
            if (PortStructure.sinksIntoTerrain(p) && b.minX() <= cx && b.maxX() >= cx && b.minZ() <= cz && b.maxZ() >= cz) return b;
        }
        return null;
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 400, batch = "pirates_n_ships_road_ends")
    public static void aPondUnderAStreetIsFilled(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int seaY = origin.getY() + VillageLayoutGameTests.SEA_Y;
        List<StructurePiece> dry = plan(helper, level, seaY, POND_SEED, new Coast(seaY, null, false));
        // a straight street well inland: the pond under its middle
        BoundingBox street = null;
        for (StructurePiece p : dry) {
            String name = ShoreBuildings.name(p);
            if ((name.equals("street") || name.equals("street_long")) && p.getBoundingBox().minZ() >= VillageLayoutGameTests.PLAN_SHORE_Z + 12) {
                street = p.getBoundingBox();
                break;
            }
        }
        helper.assertTrue(street != null, "the village has a straight street inland");
        int cx = (street.minX() + street.maxX()) / 2, cz = (street.minZ() + street.maxZ()) / 2;
        BoundingBox pond = new BoundingBox(cx - POND / 2, seaY, cz - POND / 2, cx + POND / 2, seaY + 1, cz + POND / 2);
        Coast coast = new Coast(seaY, pond, false);
        List<StructurePiece> pieces = plan(helper, level, seaY, POND_SEED, coast);
        PlanReport report = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow();
        helper.assertValueEqual(report.ponds, 1, "one pond filled: " + report.line());
        BoundingBox kept = street;
        helper.assertTrue(pieces.stream().anyMatch(p -> p.getBoundingBox().equals(kept)), "the street over the pond is kept");
        GroundFillPiece fill = (GroundFillPiece) pieces.stream().filter(p -> p instanceof GroundFillPiece).findFirst().orElseThrow();
        helper.assertValueEqual(fill.columns().length, POND * POND, "the whole pond is filled");
        helper.assertTrue(pieces.indexOf(fill) == 1, "the fill comes right after the start, before the streets");

        // placed for real: the beach with the pond dug into it, one deep under the sand row
        VillageLayoutGameTests.buildBeach(helper, VillageLayoutGameTests.SIZE);
        BlockPos site = new BlockPos(origin.getX() + VillageLayoutGameTests.SIZE / 2, seaY, origin.getZ() + VillageLayoutGameTests.SITE_Z);
        int dx = site.getX() - VillageLayoutGameTests.PLAN_X;
        int dz = site.getZ() - (VillageLayoutGameTests.PLAN_SHORE_Z + VillageLayoutGameTests.SITE_Z - VillageLayoutGameTests.SHORE_Z);
        for (int x = pond.minX(); x <= pond.maxX(); x++) {
            for (int z = pond.minZ(); z <= pond.maxZ(); z++) {
                level.setBlock(new BlockPos(x + dx, seaY + 1, z + dz), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        pieces.forEach(p -> p.move(dx, 0, dz));
        StructureStart start = new StructureStart(VillageLayoutGameTests.village(level), new ChunkPos(site), 0, new PiecesContainer(pieces));
        VillageLayoutGameTests.clearCeiling(helper, VillageLayoutGameTests.SIZE);
        VillageLayoutGameTests.place(level, start);
        for (int x = pond.minX(); x <= pond.maxX(); x++) {
            for (int z = pond.minZ(); z <= pond.maxZ(); z++) {
                BlockPos top = new BlockPos(x + dx, seaY + 1, z + dz);
                BlockState s = level.getBlockState(top);
                helper.assertTrue(s.getFluidState().isEmpty() && !s.isAir(), "the pond at " + top.toShortString() + " is ground: " + s);
                helper.assertTrue(level.getBlockState(top.below()).getFluidState().isEmpty(), "no water under " + top.toShortString());
            }
        }
        BoundingBox region = new BoundingBox(origin.getX(), Math.max(level.getMinBuildHeight(), seaY - 8), origin.getZ(),
                origin.getX() + VillageLayoutGameTests.SIZE - 1, seaY + 24, origin.getZ() + VillageLayoutGameTests.SIZE - 1);
        try {
            RegionSchematic.write(level, region, origin, VillageLayoutGameTests.dir().resolve("str20_pond_" + POND_SEED + ".schem"));
        } catch (IOException e) {
            throw new IllegalStateException("could not write the pond village", e);
        }
        helper.succeed();
    }

    // --- helpers ----------------------------------------------------------------------------------------------

    static boolean isStreet(StructurePiece piece) {
        return piece instanceof PoolElementStructurePiece p && p.getElement().getProjection() == StructureTemplatePool.Projection.TERRAIN_MATCHING;
    }

    /** The piece {@code i} hangs from (the earlier pool piece holding its first junction's column), or null. */
    static StructurePiece parentOf(List<StructurePiece> pieces, int i) {
        if (!(pieces.get(i) instanceof PoolElementStructurePiece p) || p.getJunctions().isEmpty()) return null;
        JigsawJunction up = p.getJunctions().get(0);
        StructurePiece found = null;
        for (int j = 0; j < i; j++) {
            if (!(pieces.get(j) instanceof PoolElementStructurePiece)) continue;
            BoundingBox b = pieces.get(j).getBoundingBox();
            if (up.getSourceX() >= b.minX() && up.getSourceX() <= b.maxX() && up.getSourceZ() >= b.minZ() && up.getSourceZ() <= b.maxZ()) {
                found = pieces.get(j);
                if (up.getSourceGroundY() >= b.minY() - 1 && up.getSourceGroundY() <= b.maxY() + 1) break;
            }
        }
        return found;
    }

    static List<BlockPos> doors(List<StructurePiece> pieces) {
        List<BlockPos> out = new ArrayList<>();
        for (StructurePiece piece : pieces) {
            if (piece instanceof PoolElementStructurePiece p && PortStructure.sinksIntoTerrain(p)) {
                JigsawJunction up = p.getJunctions().get(0);
                out.add(new BlockPos(up.getSourceX(), up.getSourceGroundY(), up.getSourceZ()));
            }
        }
        return out;
    }

    /**
     * The street ends left open or at a turning place although the ground beyond them is open: a strip as wide as a street
     * and as long as the longest fade and a road end, clear of every piece by more than the door distance, dry (on the
     * beach) and within the reference window.
     */
    static List<String> openEnds(List<StructurePiece> pieces, ServerLevel level, int seaY) {
        List<String> out = new ArrayList<>();
        var templates = level.getStructureManager();
        for (int i = 1; i < pieces.size(); i++) {
            if (!(pieces.get(i) instanceof PoolElementStructurePiece trail) || !isStreet(trail) || RoadEnds.isRoadPiece(trail)) continue;
            String name = ShoreBuildings.name(trail);
            if (name.contains("square") || name.contains("stairs") || name.startsWith("shore_path") || RoadEnds.TERMINATORS.contains(name)) continue;
            for (StructureTemplate.StructureBlockInfo jigsaw : trail.getElement().getShuffledJigsawBlocks(templates, trail.getPosition(),
                    trail.getRotation(), RandomSource.create(0L))) {
                if (!com.richardsenger.piratesnships.world.structure.TrailStairs.leadsOnConnector(jigsaw)) continue;
                StructurePiece child = null;
                for (int j = i + 1; j < pieces.size(); j++) {
                    if (pieces.get(j) instanceof PoolElementStructurePiece c && !c.getJunctions().isEmpty()
                            && c.getJunctions().get(0).getSourceX() == jigsaw.pos().getX() && c.getJunctions().get(0).getSourceZ() == jigsaw.pos().getZ()) {
                        child = c;
                        break;
                    }
                }
                if (child != null && !RoadEnds.TERMINATORS.contains(ShoreBuildings.name(child))) continue;
                var ahead = JigsawBlock.getFrontFacing(jigsaw.state());
                var side = ahead.getClockWise();
                BlockPos a = jigsaw.pos().relative(ahead).relative(side, 3);
                BlockPos c = jigsaw.pos().relative(ahead, 10 + 11).relative(side, -5);
                BoundingBox strip = BoundingBox.fromCorners(a, c);
                boolean blocked = strip.minZ() < VillageLayoutGameTests.PLAN_SHORE_Z;
                for (StructurePiece other : pieces) {
                    if (other == trail || other == child || blocked) continue;
                    BoundingBox o = other.getBoundingBox().inflatedBy(RoadEndRules.DOOR_DISTANCE + 1, 0, RoadEndRules.DOOR_DISTANCE + 1);
                    if (o.minX() <= strip.maxX() && o.maxX() >= strip.minX() && o.minZ() <= strip.maxZ() && o.maxZ() >= strip.minZ()) blocked = true;
                }
                int r = com.richardsenger.piratesnships.world.structure.HarbourPlanner.WINDOW_REACH;
                ChunkPos chunk = new ChunkPos(new BlockPos(VillageLayoutGameTests.PLAN_X, 0,
                        VillageLayoutGameTests.PLAN_SHORE_Z + VillageLayoutGameTests.SITE_Z - VillageLayoutGameTests.SHORE_Z));
                if (strip.minX() < chunk.getMiddleBlockX() - r || strip.maxX() > chunk.getMiddleBlockX() + r
                        || strip.minZ() < chunk.getMiddleBlockZ() - r || strip.maxZ() > chunk.getMiddleBlockZ() + r) {
                    blocked = true;
                }
                if (!blocked) {
                    out.add((child == null ? "an open end of " : "a turning place on ") + name + " at " + jigsaw.pos().toShortString()
                            + " with open ground beyond it");
                }
            }
        }
        return out;
    }
}
