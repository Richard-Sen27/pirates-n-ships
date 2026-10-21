package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

/**
 * STR12c: the footpath from a lighthouse on a headland to the village (design.md §10.1 "Where the lighthouse stands"). A
 * headland's tower stands on its own ({@link LighthousePlanner}: no junction, no parent); per chunk, after the pads,
 * {@code PortStructure.afterPlace} lays a cobbled trail on the ground from the cell before its doorstep straight to the
 * nearest cell of the nearest street (or the dock head): each column's top natural block becomes cobblestone, mossy
 * cobblestone, gravel or a dirt path (plants on it are cleared), with a lamp post (a fence two high under a lantern)
 * beside it every {@link #LAMP_EVERY} blocks, so the lamplighter's round reaches the tower. Water, structure blocks and
 * the boxes of other pieces are stepped over, not built on. Only columns inside the chunk being placed are touched.
 */
public final class HeadlandPath {

    /** Blocks between two lamp posts along the path. */
    public static final int LAMP_EVERY = 8;
    /** How far above and below the tower's foundation the ground is looked for. */
    static final int REACH_UP = 16, REACH_DOWN = 24;

    private HeadlandPath() {
    }

    /** Whether {@code piece} is a headland's tower: a shore building standing on its own (no junction). */
    public static boolean isHeadlandTower(StructurePiece piece) {
        return ShoreBuildings.isShoreBuilding(piece) && piece instanceof PoolElementStructurePiece p && p.getJunctions().isEmpty();
    }

    /** The column before a lighthouse's doorstep (its template's [3, 0, -1]) and the way its door faces. */
    public static BlockPos doorApproach(PoolElementStructurePiece tower) {
        return tower.getPosition().offset(new BlockPos(3, 0, -1).rotate(tower.getRotation()));
    }

    /** The way out of a lighthouse's door (the template's north, rotated). */
    public static Direction doorFacing(PoolElementStructurePiece tower) {
        return tower.getRotation().rotate(Direction.NORTH);
    }

    /** The cell of {@code box} nearest ({@code x}, {@code z}). */
    static int[] nearestCell(BoundingBox box, int x, int z) {
        return new int[] {Math.max(box.minX(), Math.min(box.maxX(), x)), Math.max(box.minZ(), Math.min(box.maxZ(), z))};
    }

    /**
     * The columns of the path (pure): from ({@code sx}, {@code sz}) two blocks on along {@code out} (off the doorstep),
     * then a line to ({@code tx}, {@code tz}), each step to a neighbour sharing a side (so it can be walked).
     */
    public static List<int[]> route(int sx, int sz, int outX, int outZ, int tx, int tz) {
        List<int[]> cells = new ArrayList<>();
        int x = sx, z = sz;
        cells.add(new int[] {x, z});
        for (int i = 0; i < 2; i++) {
            x += outX;
            z += outZ;
            cells.add(new int[] {x, z});
        }
        int dx = Math.abs(tx - x), dz = Math.abs(tz - z);
        int stepX = Integer.signum(tx - x), stepZ = Integer.signum(tz - z);
        int err = dx - dz;
        while (x != tx || z != tz) {
            // a side step at a time: the larger error first
            if (x != tx && (err > 0 || z == tz)) {
                x += stepX;
                err -= dz;
            } else {
                z += stepZ;
                err += dx;
            }
            cells.add(new int[] {x, z});
        }
        return cells;
    }

    /** Lays the footpaths of the headland towers of {@code pieces} inside {@code chunkBox}; returns the blocks changed. */
    public static int lay(WorldGenLevel level, BoundingBox chunkBox, List<StructurePiece> pieces) {
        int changed = 0;
        for (StructurePiece piece : pieces) {
            if (!isHeadlandTower(piece)) continue;
            PoolElementStructurePiece tower = (PoolElementStructurePiece) piece;
            BlockPos from = doorApproach(tower);
            Direction out = doorFacing(tower);
            BoundingBox target = null;
            int best = Integer.MAX_VALUE;
            for (int i = 0; i < pieces.size(); i++) {
                StructurePiece p = pieces.get(i);
                // STR15: or a quay of the harbour front (the footpath comes down to the quay)
                if (!(i == 0 || TrailSlabs.isTrail(p) || HarbourPlanner.isQuayPiece(p))) continue;
                int[] c = nearestCell(p.getBoundingBox(), from.getX(), from.getZ());
                int d = Math.abs(c[0] - from.getX()) + Math.abs(c[1] - from.getZ());
                if (d < best) {
                    best = d;
                    target = p.getBoundingBox();
                }
            }
            if (target == null) continue;
            int[] to = nearestCell(target, from.getX(), from.getZ());
            List<int[]> cells = route(from.getX(), from.getZ(), out.getStepX(), out.getStepZ(), to[0], to[1]);
            int y0 = tower.getBoundingBox().minY();
            for (int i = 0; i < cells.size(); i++) {
                int x = cells.get(i)[0], z = cells.get(i)[1];
                if (target.isInside(new BlockPos(x, target.minY(), z))) break;
                if (insideOther(pieces, x, z)) continue;
                if (insideXZ(chunkBox, x, z)) {
                    Integer top = ground(level, x, z, y0);
                    if (top != null) changed += pave(level, x, top, z);
                }
                // FIXHEAD: the post is placed by the chunk that holds its own column, whichever chunk holds the path's
                // cell (a post across a chunk border from its cell was lost: neither chunk placed it)
                int[] post = lampColumn(cells, i);
                if (post == null || insideOther(pieces, post[0], post[1]) || !insideXZ(chunkBox, post[0], post[1])) continue;
                Integer side = ground(level, post[0], post[1], y0);
                if (side != null) changed += lampPost(level, post[0], side, post[1]);
            }
        }
        return changed;
    }

    /**
     * The column of the lamp post beside path cell {@code i} of {@code cells} (pure), or null: every {@link #LAMP_EVERY}th
     * cell after the first, on the path's left walking down from the tower. It depends on the route alone, never on the
     * chunk being placed.
     */
    public static int @Nullable [] lampColumn(List<int[]> cells, int i) {
        if (i <= 0 || i % LAMP_EVERY != 0 || i >= cells.size()) return null;
        int[] cell = cells.get(i);
        int[] next = cells.get(Math.min(cells.size() - 1, i + 1));
        int ax = next[0] - cell[0], az = next[1] - cell[1];
        return new int[] {cell[0] + az, cell[1] - ax};
    }

    private static boolean insideXZ(BoundingBox box, int x, int z) {
        return x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ();
    }

    private static boolean insideOther(List<StructurePiece> pieces, int x, int z) {
        for (StructurePiece p : pieces) {
            BoundingBox b = p.getBoundingBox();
            if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) return true;
        }
        return false;
    }

    /** The row of the column's top natural solid block near {@code y0} (plants skipped), or null (water, a structure). */
    static Integer ground(WorldGenLevel level, int x, int z, int y0) {
        for (int y = y0 + REACH_UP; y >= Math.max(level.getMinBuildHeight(), y0 - REACH_DOWN); y--) {
            BlockState s = level.getBlockState(new BlockPos(x, y, z));
            if (s.isAir() || (s.canBeReplaced() && !NaturalGround.isFluid(s))) continue;
            return NaturalGround.is(s) ? y : null;
        }
        return null;
    }

    private static int pave(WorldGenLevel level, int x, int y, int z) {
        int h = Math.floorMod(x * 73856093 ^ z * 83492791, 100);
        BlockState path = (h < 55 ? Blocks.COBBLESTONE : h < 72 ? Blocks.MOSSY_COBBLESTONE : h < 86 ? Blocks.GRAVEL : Blocks.DIRT_PATH)
                .defaultBlockState();
        level.setBlock(new BlockPos(x, y, z), path, Block.UPDATE_CLIENTS);
        int n = 1;
        for (int dy = 1; dy <= 2; dy++) {
            BlockPos above = new BlockPos(x, y + dy, z);
            BlockState s = level.getBlockState(above);
            if (!s.isAir() && NaturalGround.is(s)) {
                level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                n++;
            }
        }
        return n;
    }

    private static int lampPost(WorldGenLevel level, int x, int y, int z) {
        for (int dy = 1; dy <= 3; dy++) {
            BlockState s = level.getBlockState(new BlockPos(x, y + dy, z));
            if (!s.isAir() && !(s.canBeReplaced() && !NaturalGround.isFluid(s))) return 0;
        }
        level.setBlock(new BlockPos(x, y + 1, z), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x, y + 2, z), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x, y + 3, z), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), Block.UPDATE_CLIENTS);
        return 3;
    }
}
