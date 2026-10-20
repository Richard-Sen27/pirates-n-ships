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

/**
 * Retaining walls on every cut (STR13, {@link HillRules#wallRows}; the human, 2026-10-19: a street ending against a bare
 * cut face). Run by {@code PortStructure.afterPlace} per chunk after the pads, the beds and the door clearing.
 *
 * <p>A <b>worked column</b> is one a port shaped: a column of a trail piece's bed (its floor from
 * {@link TrailStairs#floors}: the bed row, a stair's step, read from the plan, so a neighbour chunk's trail is known
 * before it is placed) or a ring column of a building's pad (its floor the pad's cut target, {@link TerraformRules} and
 * the terrace rule, or its ground when lower). A <b>face column</b> is a column of the chunk outside every piece's box
 * whose natural ground stands two rows or more above a worked neighbour's floor: its ground from that floor up, at most
 * {@code max_cut} rows, becomes the set's wall (the village and the outpost stone bricks, the island cobblestone; mossy on
 * a mild shore, cracked on a cold one); on a mild shore vines hang on the wall's face in the worked column, where it is
 * air. A door's cleared approach is air, so no wall grows into it. A pad ring column under water is not worked (STR13
 * fix): a face under the sea beside the berths' carve is the basins' to shape (STR16), not a land cut.
 */
public final class RetainingWalls {

    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    private RetainingWalls() {
    }

    /** Builds the walls of {@code pieces}' cuts inside {@code chunk}; returns the wall blocks placed. */
    public static int place(WorldGenLevel level, BoundingBox chunk, List<StructurePiece> pieces, StructureTemplateManager templates,
                            PortKind kind, boolean cold) {
        int cap = WorldConfig.TERRAFORM_MAX_CUT.get();
        Map<Long, Integer> floors = floors(level, chunk, pieces, templates);
        if (floors.isEmpty()) return 0;
        List<BoundingBox> boxes = new ArrayList<>();
        for (StructurePiece piece : pieces) {
            if (piece.getBoundingBox().intersects(chunk.minX() - 1, chunk.minZ() - 1, chunk.maxX() + 1, chunk.maxZ() + 1)) {
                boxes.add(piece.getBoundingBox());
            }
        }
        int placed = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = chunk.minX(); x <= chunk.maxX(); x++) {
            for (int z = chunk.minZ(); z <= chunk.maxZ(); z++) {
                if (insideAny(boxes, x, z)) continue;
                // every worked neighbour's floor, lowest first: each face of natural ground over one gets its wall
                java.util.TreeSet<Integer> under = new java.util.TreeSet<>();
                for (Direction side : SIDES) {
                    Integer f = floors.get(TrailStairs.column(x + side.getStepX(), z + side.getStepZ()));
                    if (f != null) under.add(f);
                }
                for (int floor : under) {
                    int top = floor;
                    while (top - floor < cap && solidGround(level.getBlockState(at.set(x, top + 1, z)))) top++;
                    int[] rows = HillRules.wallRows(floor, top, cap);
                    if (rows[0] > rows[1]) continue;
                    for (int y = rows[0]; y <= rows[1]; y++) {
                        level.setBlock(at.set(x, y, z), wallBlock(kind, cold, x, y, z), Block.UPDATE_CLIENTS);
                        placed++;
                    }
                    if (!cold) placed += vines(level, chunk, floors, x, z, rows[1]);
                }
            }
        }
        return placed;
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
                    out.merge(TrailStairs.column(x, z), Math.min(top, target), Math::min);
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

    /** The wall block of the set at a position: stone bricks (cobblestone on the island), weathered by the climate. */
    static BlockState wallBlock(PortKind kind, boolean cold, int x, int y, int z) {
        int r = hash(x, y, z, 5) % 100;
        if (kind == PortKind.PIRATE_ISLAND) {
            if (!cold && r < 35) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            return cold && r < 20 ? Blocks.STONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
        }
        if (!cold && r < 25) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (r >= 85 || cold && r < 15) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        return Blocks.STONE_BRICKS.defaultBlockState();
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
