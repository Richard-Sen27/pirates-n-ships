package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.WorldConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Open trail ends on a hill (STR13; the human, 2026-10-19: a street ending against a cut face). The planner hangs a stair
 * piece on a trail's way on that leads nowhere when the ground beyond stands two rows or more off it
 * ({@link TrailStairs#extend}); where no stair fits (another piece in the way), the ground beyond the end is cut into a
 * <b>ramp</b> instead: three columns wide (the crown), a row a block up from the trail's row, as far as the ground stands
 * higher (at most {@code max_trail_step_rows} blocks), so the street runs out onto the slope and never stops at a face.
 * Its sides are faces like any other cut ({@link RetainingWalls}). Columns inside a piece's box are left. Run by
 * {@code PortStructure.afterPlace} per chunk after the door clearing, before the walls; per column, from the plan, so
 * the chunks agree.
 */
public final class TrailEnds {

    private TrailEnds() {
    }

    /** One open way on: its connector's cell, the way out, and the trail's walk row there. */
    public record End(BlockPos cell, Direction ahead, int row) {
    }

    /** The open ways on of {@code pieces}' trails (connectors leading on with no piece hanging from them). */
    public static List<End> ends(List<StructurePiece> pieces, StructureTemplateManager templates) {
        Set<Long> taken = new HashSet<>();
        for (StructurePiece piece : pieces) {
            if (piece instanceof PoolElementStructurePiece p && !p.getJunctions().isEmpty()) {
                JigsawJunction up = p.getJunctions().get(0);
                taken.add(TrailStairs.column(up.getSourceX(), up.getSourceZ()));
            }
        }
        List<End> out = new ArrayList<>();
        for (int i = 1; i < pieces.size(); i++) {
            if (!(pieces.get(i) instanceof PoolElementStructurePiece trail) || !TrailSlabs.isTrail(trail)) continue;
            for (StructureTemplate.StructureBlockInfo jigsaw : trail.getElement().getShuffledJigsawBlocks(templates, trail.getPosition(),
                    trail.getRotation(), RandomSource.create(0L))) {
                if (!TrailStairs.leadsOnConnector(jigsaw) || taken.contains(TrailStairs.column(jigsaw.pos().getX(), jigsaw.pos().getZ()))) continue;
                Direction ahead = JigsawBlock.getFrontFacing(jigsaw.state());
                if (ahead.getAxis().isVertical()) continue;
                out.add(new End(jigsaw.pos(), ahead, jigsaw.pos().getY() - 1));
            }
        }
        return out;
    }

    /** The ramps' columns inside {@code area} (x and z) and their floors: {@code row + d} at {@code d} blocks beyond the end. */
    static void floors(List<End> ends, List<StructurePiece> pieces, int x0, int z0, int x1, int z1, Map<Long, Integer> out) {
        int reach = WorldConfig.STRUCTURE_MAX_TRAIL_STEP_ROWS.get();
        for (End end : ends) {
            Direction side = end.ahead().getClockWise();
            for (int d = 1; d <= reach; d++) {
                for (int w = -1; w <= 1; w++) {
                    BlockPos c = end.cell().relative(end.ahead(), d).relative(side, w);
                    if (c.getX() < x0 || c.getX() > x1 || c.getZ() < z0 || c.getZ() > z1 || insideAny(pieces, c.getX(), c.getZ())) continue;
                    out.merge(TrailStairs.column(c.getX(), c.getZ()), end.row() + d, Math::min);
                }
            }
        }
    }

    /** Cuts the ramps beyond {@code pieces}' open trail ends inside {@code chunk}; returns the blocks cleared. */
    public static int cut(WorldGenLevel level, BoundingBox chunk, List<StructurePiece> pieces, StructureTemplateManager templates) {
        java.util.HashMap<Long, Integer> ramps = new java.util.HashMap<>();
        floors(ends(pieces, templates), pieces, chunk.minX(), chunk.minZ(), chunk.maxX(), chunk.maxZ(), ramps);
        int cleared = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Map.Entry<Long, Integer> e : ramps.entrySet()) {
            int x = (int) (e.getKey() >> 32);
            int z = (int) (long) e.getKey();
            int floor = e.getValue();
            int top = top(level, at, x, z, floor + WorldConfig.TERRAFORM_MAX_CUT.get() + WorldConfig.STRUCTURE_MAX_TRAIL_STEP_ROWS.get(), floor);
            if (top <= floor) continue;
            BlockState was = level.getBlockState(at.set(x, top, z));
            for (int y = floor + 1; y <= top + 1; y++) {
                BlockState s = level.getBlockState(at.set(x, y, z));
                if (!NaturalGround.is(s)) continue;
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                cleared++;
            }
            // the ramp's surface: grass where the slope was grassed
            if (was.is(Blocks.GRASS_BLOCK) && level.getBlockState(at.set(x, floor, z)).is(Blocks.DIRT)) {
                level.setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return cleared;
    }

    /** The highest natural solid block of column (x, z) from {@code from} down to {@code floor}, or {@code floor}. */
    private static int top(BlockGetter level, BlockPos.MutableBlockPos at, int x, int z, int from, int floor) {
        for (int y = from; y > floor; y--) {
            if (RetainingWalls.solidGround(level.getBlockState(at.set(x, y, z)))) return y;
        }
        return floor;
    }

    private static boolean insideAny(List<StructurePiece> pieces, int x, int z) {
        for (StructurePiece p : pieces) {
            BoundingBox b = p.getBoundingBox();
            if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) return true;
        }
        return false;
    }
}
