package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.WorldConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * Retaining walls on the cuts (STR13; STR21, {@link RetainingWallRules}: the human, 2026-10-20, a solid mass of stone
 * bricks beside a house on a hill). Run by {@code PortStructure.afterPlace} per chunk after the pads, the beds and the
 * door clearing.
 *
 * <p>A <b>worked column</b> is one a port shaped: a column of a trail piece's bed (its floor from
 * {@link TrailStairs#floors}: the bed row, a stair's step, read from the plan, so a neighbour chunk's trail is known
 * before it is placed), a ring column of a building's pad (its floor the pad's cut target, {@link TerraformRules} and
 * the terrace rule, its planned fill, or its ground when lower), a door's cleared approach or a ramp's column. Only a
 * <b>natural</b> column (outside every box, not worked) is walled: the first one beside a worked column whose ground
 * stands two rows or more over its floor holds that face, one block thick, at most {@code wall_max_rows} rows; the ground
 * behind it stays as it is. A taller face is terraced up the slope ({@code terrace_depth}): the column is cut level with
 * the wall's top, the columns behind it too, planted with the land's surface ({@link PadGround}), and the next wall
 * stands {@code terrace_depth} blocks back. A wall's top row takes the surface where the ground goes on behind it, a slab
 * where it does not. A stair street's columns are no source (its own walls hold its sides). The wall is the set's stone
 * (stone bricks, the island and a sandy shore cobblestone; mossy on a mild shore, cracked on a cold one); on a mild shore
 * vines hang on the wall's face in the worked column, where it is air. A pad ring column under water is not worked (STR13
 * fix): a face under the sea beside the berths' carve is the basins' to shape (STR16), not a land cut.
 */
public final class RetainingWalls {

    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    private RetainingWalls() {
    }

    /** The configured wall rules ({@code world.structures.terraform.wall_max_rows}, {@code terrace_depth}). */
    public static RetainingWallRules.Rules rules() {
        return new RetainingWallRules.Rules(WorldConfig.TERRAFORM_WALL_MAX_ROWS.get(), WorldConfig.TERRAFORM_TERRACE_DEPTH.get());
    }

    /** Builds the walls and terraces of {@code pieces}' cuts inside {@code chunk}; returns the blocks placed or cut. */
    public static int place(WorldGenLevel level, BoundingBox chunk, List<StructurePiece> pieces, StructureTemplateManager templates,
                            PortKind kind, boolean cold) {
        RetainingWallRules.Rules rules = rules();
        int reach = rules.reach();
        Map<Long, Integer> floors = sources(level, chunk.inflatedBy(reach - 1), pieces, templates);
        if (floors.isEmpty()) return 0;
        List<BoundingBox> boxes = new ArrayList<>();
        for (StructurePiece piece : pieces) {
            if (piece.getBoundingBox().intersects(chunk.minX() - reach, chunk.minZ() - reach, chunk.maxX() + reach, chunk.maxZ() + reach)) {
                boxes.add(piece.getBoundingBox());
            }
        }
        RetainingWallRules.Plan plan = plan(floors, boxes);
        List<int[]> limits = cutLimits(chunk, pieces, reach);
        PadGround ground = PadGround.enabled()
                ? new PadGround(level, chunk, pieces, Math.max(Terraform.rules().outerRing(), 1 + WorldConfig.TERRAFORM_APRON.get())) : null;
        int placed = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = chunk.minX(); x <= chunk.maxX(); x++) {
            for (int z = chunk.minZ(); z <= chunk.maxZ(); z++) {
                RetainingWallRules.Source source = RetainingWallRules.source(x, z, plan, rules);
                if (source == null) continue;
                int limit = source.floor() + rules.height() + 1;
                Column column = naturalTop(level, at, x, z, source.floor(), limit);
                if (column == null) continue;
                // a column whose ground is not natural all the way up (a tree, another structure) is walled, never cut
                int cutFloor = column.open() ? cutFloor(limits, x, z) : Integer.MAX_VALUE;
                int natural = column.top();
                int bx = x - source.dx(), bz = z - source.dz();
                RetainingWallRules.Work work = RetainingWallRules.work(natural, source, rules, cutFloor,
                        row -> groundAt(level, plan, bx, row, bz));
                if (!work.walls() && !work.cuts()) continue;
                // ground hanging over a hollow (a pad's ring cut under it to the piece's top row) is no face to hold
                if (work.walls()) {
                    BlockState under = level.getBlockState(at.set(x, work.wallFrom() - 1, z));
                    if (under.isAir() || under.canBeReplaced() || NaturalGround.isFluid(under)) continue;
                }
                BlockState wasTop = level.getBlockState(at.set(x, natural, z));
                boolean sandy = wasTop.is(BlockTags.SAND);
                if (work.cuts()) placed += cut(level, at, x, z, work.cutTo(), natural);
                for (int y = work.wallFrom(); y <= work.wallTo(); y++) {
                    if (!solidGround(level.getBlockState(at.set(x, y, z)))) continue;
                    BlockState put;
                    if (y < work.wallTo() || work.cap() == RetainingWallRules.Cap.STONE) put = wallBlock(kind, cold, sandy, x, y, z);
                    else if (work.cap() == RetainingWallRules.Cap.SLAB) put = slabBlock(kind, cold, sandy, x, y, z);
                    else continue; // the surface: the ground's own top, or the terrace's, dressed below
                    level.setBlock(at, put, Block.UPDATE_CLIENTS);
                    placed++;
                }
                if (work.cuts()) dress(level, at, ground, x, z, work.cutTo(), wasTop);
                if (!cold && source.distance() == 1 && work.walls()) {
                    int face = work.cap() == RetainingWallRules.Cap.STONE ? work.wallTo() : work.wallTo() - 1;
                    placed += vines(level, chunk, floors, x, z, face);
                }
            }
        }
        return placed;
    }

    /** The plan of {@link RetainingWallRules} over {@code floors} and {@code boxes}. */
    static RetainingWallRules.Plan plan(Map<Long, Integer> floors, List<BoundingBox> boxes) {
        return new RetainingWallRules.Plan() {
            @Override
            public Integer floor(int x, int z) {
                return floors.get(TrailStairs.column(x, z));
            }

            @Override
            public boolean boxed(int x, int z) {
                return insideAny(boxes, x, z);
            }
        };
    }

    /**
     * The worked columns a wall may stand against ({@link #floors}) without a stair street's: a stair piece's own walls
     * hold its sides, a second wall beside them would make them two thick.
     */
    public static Map<Long, Integer> sources(BlockGetter level, BoundingBox area, List<StructurePiece> pieces, StructureTemplateManager templates) {
        Map<Long, Integer> out = floors(level, area, pieces, templates);
        for (StructurePiece piece : pieces) {
            if (!TrailStairs.isStair(piece)) continue;
            BoundingBox b = piece.getBoundingBox();
            if (!b.intersects(area.minX() - 1, area.minZ() - 1, area.maxX() + 1, area.maxZ() + 1)) continue;
            for (int x = b.minX(); x <= b.maxX(); x++) for (int z = b.minZ(); z <= b.maxZ(); z++) out.remove(TrailStairs.column(x, z));
        }
        return out;
    }

    /**
     * The pads' ring regions round {@code chunk} and the row each one's columns are never cut to or below (its foundation
     * plus its {@code max_cut}): a ring column that high is no worked column of its pad ({@link #floors}), and a terrace
     * cut must not make it one, or the walls of a neighbouring chunk would depend on which chunk was placed first.
     * {@code {minX, minZ, maxX, maxZ, floor}}.
     */
    private static List<int[]> cutLimits(BoundingBox chunk, List<StructurePiece> pieces, int reach) {
        List<int[]> out = new ArrayList<>();
        if (!WorldConfig.TERRAFORM_ENABLED.get()) return out;
        for (int i = 0; i < pieces.size(); i++) {
            if (!Terraform.padded(pieces, i)) continue;
            TerraformRules.Rules r = Terraform.rules(pieces.get(i));
            BoundingBox b = pieces.get(i).getBoundingBox().inflatedBy(r.outerRing());
            if (!b.intersects(chunk.minX(), chunk.minZ(), chunk.maxX(), chunk.maxZ())) continue;
            out.add(new int[] {b.minX(), b.minZ(), b.maxX(), b.maxZ(), pieces.get(i).getBoundingBox().minY() + r.maxCut()});
        }
        return out;
    }

    private static int cutFloor(List<int[]> limits, int x, int z) {
        int floor = Integer.MIN_VALUE;
        for (int[] l : limits) {
            if (x >= l[0] && x <= l[2] && z >= l[1] && z <= l[3]) floor = Math.max(floor, l[4]);
        }
        return floor;
    }

    /**
     * The natural top of column ({@code x}, {@code z}) over a worked {@code floor}: the highest ground block from
     * {@code limit} down, past air, plants and snow layers; not {@code open} when a block that is no natural ground (a
     * log, leaves, another structure's block) stands over the ground, the top then counted up from the floor through
     * natural ground only; {@code null} for a column under water or with no ground over the floor.
     */
    private static @Nullable Column naturalTop(BlockGetter level, BlockPos.MutableBlockPos at, int x, int z, int floor, int limit) {
        for (int y = limit; y > floor; y--) {
            BlockState s = level.getBlockState(at.set(x, y, z));
            if (NaturalGround.isFluid(s)) return null;
            if (s.isAir() || s.canBeReplaced() && !s.is(BlockTags.LEAVES)) continue;
            if (solidGround(s)) return new Column(y, true);
            int top = floor;
            while (top < limit && solidGround(level.getBlockState(at.set(x, top + 1, z)))) top++;
            return top > floor ? new Column(top, false) : null;
        }
        return null;
    }

    /** A natural column's ground top, and whether only air and plants stand over it (so it may be cut). */
    private record Column(int top, boolean open) {
    }

    /** Whether the column behind a wall ({@code x}, {@code z}) has ground at {@code row}: from the plan where it is worked. */
    private static boolean groundAt(BlockGetter level, RetainingWallRules.Plan plan, int x, int row, int z) {
        Integer f = plan.floor(x, z);
        if (f != null) return f >= row;
        if (plan.boxed(x, z)) return true;
        BlockState s = level.getBlockState(new BlockPos(x, row, z));
        return !s.isAir() && !s.canBeReplaced() && !NaturalGround.isFluid(s);
    }

    /** Clears the natural ground of column ({@code x}, {@code z}) above {@code to} up to {@code top} and what grows on it. */
    private static int cut(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z, int to, int top) {
        int cleared = 0;
        for (int y = top + 2; y > to; y--) {
            BlockState s = level.getBlockState(at.set(x, y, z));
            if (!NaturalGround.is(s) || s.is(BlockTags.LEAVES)) continue;
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            cleared++;
        }
        return cleared;
    }

    /** The new top of a cut column: the land's surface ({@link PadGround}), grass where the slope was grassed without it. */
    private static void dress(WorldGenLevel level, BlockPos.MutableBlockPos at, @Nullable PadGround ground, int x, int z, int top, BlockState wasTop) {
        BlockState now = level.getBlockState(at.set(x, top, z));
        if (!solidGround(now)) return;
        if (ground == null) {
            if (wasTop.is(Blocks.GRASS_BLOCK) && now.is(Blocks.DIRT)) level.setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            return;
        }
        PadGround.Dress dress = ground.dress(x, z, top, false);
        // bare rock stays rock unless the land beside it is rock too (as a pad's cut)
        if ((!now.is(BlockTags.BASE_STONE_OVERWORLD) || dress.top().is(BlockTags.BASE_STONE_OVERWORLD)) && !now.equals(dress.top())) {
            level.setBlock(at, dress.top(), Block.UPDATE_CLIENTS);
        }
        if (dress.snow() && level.getBlockState(at.set(x, top + 1, z)).isAir()) {
            BlockState layer = Blocks.SNOW.defaultBlockState();
            if (layer.canSurvive(level, at)) level.setBlock(at, layer, Block.UPDATE_CLIENTS);
        }
    }

    /** The worked columns round {@code chunk} (one block beyond it) and their floors. */
    static Map<Long, Integer> floors(BlockGetter level, BoundingBox chunk, List<StructurePiece> pieces, StructureTemplateManager templates) {
        Map<Long, Integer> out = new HashMap<>();
        int x0 = chunk.minX() - 1, x1 = chunk.maxX() + 1, z0 = chunk.minZ() - 1, z1 = chunk.maxZ() + 1;
        if (WorldConfig.STRUCTURE_LEVEL_TRAILS.get()) {
            for (int i = 1; i < pieces.size(); i++) {
                if (!TrailSlabs.isTrail(pieces.get(i)) || !(pieces.get(i) instanceof PoolElementStructurePiece trail)) continue;
                if (!trail.getBoundingBox().intersects(x0, z0, x1, z1)) continue;
                for (Map.Entry<Long, Integer> e : TrailStairs.floors(trail, templates).entrySet()) {
                    int x = (int) (e.getKey() >> 32);
                    int z = (int) (long) e.getKey();
                    if (x >= x0 && x <= x1 && z >= z0 && z <= z1) out.merge(e.getKey(), e.getValue(), Math::min);
                }
            }
        }
        // the ramps cut beyond the trails' open ends (TrailEnds)
        if (WorldConfig.STRUCTURE_LEVEL_TRAILS.get() && WorldConfig.HILLS_STAIRS.get()) {
            TrailEnds.floors(TrailEnds.ends(pieces, templates), pieces, x0, z0, x1, z1, out);
        }
        // a door's approach is cleared down to the row under its sill (DoorClearing): its sides are faces as well
        if (WorldConfig.STRUCTURE_CLEAR_DOORS.get()) {
            for (StructurePiece piece : pieces) {
                if (!(piece instanceof PoolElementStructurePiece p)
                        || !piece.getBoundingBox().inflatedBy(DoorClearing.DEPTH + 1).intersects(x0, z0, x1, z1)) {
                    continue;
                }
                for (DoorClearing.Door door : DoorClearing.doors(p, templates)) {
                    for (Direction side : new Direction[] {door.facing(), door.facing().getOpposite()}) {
                        for (int d = 1; d <= DoorClearing.DEPTH; d++) {
                            BlockPos cell = door.pos().relative(side, d);
                            approach(out, cell, door.pos().getY() - 1, x0, z0, x1, z1);
                            if (d == 1) {
                                approach(out, cell.relative(side.getClockWise()), door.pos().getY() - 1, x0, z0, x1, z1);
                                approach(out, cell.relative(side.getCounterClockWise()), door.pos().getY() - 1, x0, z0, x1, z1);
                            }
                        }
                    }
                }
            }
        }
        if (!WorldConfig.TERRAFORM_ENABLED.get()) return out;
        int terraceCut = Terraform.terraceCut();
        List<BoundingBox> boxes = new ArrayList<>();
        for (StructurePiece piece : pieces) boxes.add(piece.getBoundingBox());
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < pieces.size(); i++) {
            if (!Terraform.padded(pieces, i)) continue;
            // STR17: each pad's own rules (a headland tower keeps its full stepped terrace)
            TerraformRules.Rules rules = Terraform.rules(pieces.get(i));
            int reach = rules.outerRing();
            BoundingBox box = pieces.get(i).getBoundingBox();
            if (!box.inflatedBy(reach).intersects(x0, z0, x1, z1)) continue;
            int foundation = box.minY();
            for (int x = Math.max(x0, box.minX() - reach); x <= Math.min(x1, box.maxX() + reach); x++) {
                for (int z = Math.max(z0, box.minZ() - reach); z <= Math.min(z1, box.maxZ() + reach); z++) {
                    int ring = TerraformRules.ring(x, z, box.minX(), box.minZ(), box.maxX(), box.maxZ());
                    if (ring == 0 || insideAny(boxes, x, z)) continue;
                    int top = top(level, at, x, z, foundation + rules.maxCut() + 2, foundation - rules.maxFill() - 2);
                    if (top == Integer.MIN_VALUE || top - foundation > rules.maxCut()) continue;
                    // a ring column under water is sea floor, not a cut: a pad never digs under the sea, and the floor
                    // there is the berths' carve (BerthBasins), placed per chunk, so reading it would make the faces
                    // depend on which chunk was placed first; the basins' own banks are STR16's (natural bowls)
                    if (NaturalGround.isFluid(level.getBlockState(at.set(x, top + 1, z)))) continue;
                    int target = terraceCut >= 0 && HillRules.terraced(top, foundation, terraceCut, rules.maxCut())
                            ? foundation : TerraformRules.cutTarget(ring, foundation);
                    // STR21: a column the pad fills counts at its planned fill, whether the pad has run there or not
                    int fill = TerraformRules.fillTarget(ring, foundation);
                    int floor = top < fill && fill - top <= rules.maxFill() ? fill : Math.min(top, target);
                    out.merge(TrailStairs.column(x, z), floor, Math::min);
                }
            }
        }
        return out;
    }

    private static void approach(Map<Long, Integer> out, BlockPos cell, int floor, int x0, int z0, int x1, int z1) {
        if (cell.getX() < x0 || cell.getX() > x1 || cell.getZ() < z0 || cell.getZ() > z1) return;
        out.merge(TrailStairs.column(cell.getX(), cell.getZ()), floor, Math::min);
    }

    /** The highest solid block of column (x, z) from {@code from} down to {@code to}, or {@code Integer.MIN_VALUE}. */
    private static int top(BlockGetter level, BlockPos.MutableBlockPos at, int x, int z, int from, int to) {
        for (int y = from; y >= to; y--) {
            BlockState s = level.getBlockState(at.set(x, y, z));
            if (s.isAir() || s.canBeReplaced() || NaturalGround.isFluid(s) || s.is(BlockTags.LEAVES)) continue;
            return y;
        }
        return Integer.MIN_VALUE;
    }

    /** Natural ground a wall replaces: soil, sand, stone, snow blocks (not plants, leaves, water). */
    static boolean solidGround(BlockState state) {
        return NaturalGround.is(state) && !state.canBeReplaced() && !state.is(BlockTags.LEAVES);
    }

    /** Vines on the wall of column (x, z) up to {@code top}, in the air of its worked neighbours inside the chunk. */
    private static int vines(WorldGenLevel level, BoundingBox chunk, Map<Long, Integer> floors, int x, int z, int top) {
        int placed = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Direction side : SIDES) {
            int cx = x + side.getStepX();
            int cz = z + side.getStepZ();
            Integer f = floors.get(TrailStairs.column(cx, cz));
            if (f == null || f >= top - 1 || cx < chunk.minX() || cx > chunk.maxX() || cz < chunk.minZ() || cz > chunk.maxZ()) continue;
            // the vine hangs from the wall's top down to two above the floor
            for (int y = top; y >= f + 2; y--) {
                if (hash(cx, y, cz, 17) % 100 >= 45) break;
                if (!level.getBlockState(at.set(cx, y, cz)).isAir()) break;
                level.setBlock(at, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(side.getOpposite()), true),
                        Block.UPDATE_CLIENTS);
                placed++;
            }
        }
        return placed;
    }

    /**
     * The wall block of the set at a position: stone bricks (cobblestone on the island and on a sandy shore,
     * {@code sandy}), weathered by the climate.
     */
    static BlockState wallBlock(PortKind kind, boolean cold, boolean sandy, int x, int y, int z) {
        int r = hash(x, y, z, 5) % 100;
        if (kind == PortKind.PIRATE_ISLAND || sandy) {
            if (!cold && r < 35) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            return cold && r < 20 ? Blocks.STONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
        }
        if (!cold && r < 25) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (r >= 85 || cold && r < 15) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        return Blocks.STONE_BRICKS.defaultBlockState();
    }

    /** The slab that caps a wall standing over lower ground: the wall block's slab (a cracked brick's is a plain one). */
    static BlockState slabBlock(PortKind kind, boolean cold, boolean sandy, int x, int y, int z) {
        BlockState wall = wallBlock(kind, cold, sandy, x, y, z);
        if (wall.is(Blocks.MOSSY_COBBLESTONE)) return Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState();
        if (wall.is(Blocks.COBBLESTONE)) return Blocks.COBBLESTONE_SLAB.defaultBlockState();
        if (wall.is(Blocks.STONE)) return Blocks.STONE_SLAB.defaultBlockState();
        if (wall.is(Blocks.MOSSY_STONE_BRICKS)) return Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState();
        return Blocks.STONE_BRICK_SLAB.defaultBlockState();
    }

    /** Whether a block is one of the sets' wall blocks (for the tests). */
    public static boolean isWall(BlockState state) {
        return state.is(Blocks.STONE_BRICKS) || state.is(Blocks.MOSSY_STONE_BRICKS) || state.is(Blocks.CRACKED_STONE_BRICKS)
                || state.is(Blocks.COBBLESTONE) || state.is(Blocks.MOSSY_COBBLESTONE) || state.is(Blocks.STONE);
    }

    private static int hash(int x, int y, int z, int salt) {
        int h = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (salt * 0x9E3779B1);
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return h & 0x7FFFFFFF;
    }

    private static boolean insideAny(List<BoundingBox> boxes, int x, int z) {
        for (BoundingBox b : boxes) {
            if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) return true;
        }
        return false;
    }
}
