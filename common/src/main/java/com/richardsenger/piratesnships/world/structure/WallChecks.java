package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * STR21's measures of the retaining walls on placed blocks (design.md §10.1 "Retaining walls, not stone masses"), for
 * {@link HillGameTests} and {@link TerraformGameTests}: the wall blocks outside the pieces, the solid stone volumes
 * outside the pieces, and the wall columns standing away from every worked column.
 */
final class WallChecks {

    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    private WallChecks() {
    }

    /** What the walls of a placed port measure. */
    record Measure(int blocks, List<String> masses, List<String> far) {
        String line() {
            return blocks + " wall blocks outside the pieces, " + masses.size() + " stone masses, " + far.size() + " walls away from the cuts";
        }
    }

    /** A wall's stone (the sets' bricks and cobbles and their slabs; never the natural stone). */
    static boolean wallStone(BlockState s) {
        return s.is(Blocks.STONE_BRICKS) || s.is(Blocks.MOSSY_STONE_BRICKS) || s.is(Blocks.CRACKED_STONE_BRICKS)
                || s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE);
    }

    private static boolean wallBlock(BlockState s) {
        return wallStone(s) || s.is(Blocks.STONE_BRICK_SLAB) || s.is(Blocks.MOSSY_STONE_BRICK_SLAB) || s.is(Blocks.COBBLESTONE_SLAB)
                || s.is(Blocks.MOSSY_COBBLESTONE_SLAB);
    }

    /** Measures the walls round {@code pieces} (their boxes grown by {@code margin} across, the boxes' rows). */
    static Measure measure(BlockGetter level, List<StructurePiece> pieces, StructureTemplateManager templates, int margin) {
        BoundingBox all = null;
        for (StructurePiece p : pieces) all = all == null ? p.getBoundingBox() : BoundingBox.encapsulatingBoxes(List.of(all, p.getBoundingBox())).orElse(all);
        if (all == null) return new Measure(0, List.of(), List.of());
        BoundingBox area = new BoundingBox(all.minX() - margin, all.minY() - 8, all.minZ() - margin, all.maxX() + margin, all.maxY(), all.maxZ() + margin);
        Map<Long, Integer> worked = RetainingWalls.floors(level, area, pieces, templates);
        Set<Long> stone = new HashSet<>();
        Map<Long, Integer> lowest = new HashMap<>();
        int blocks = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                if (boxed(pieces, x, z)) continue;
                for (int y = area.minY(); y <= area.maxY(); y++) {
                    BlockState s = level.getBlockState(at.set(x, y, z));
                    if (!wallBlock(s)) continue;
                    blocks++;
                    lowest.putIfAbsent(TrailStairs.column(x, z), y);
                    if (wallStone(s)) stone.add(BlockPos.asLong(x, y, z));
                }
            }
        }
        List<String> masses = new ArrayList<>();
        for (long p : stone) {
            int x = BlockPos.getX(p), y = BlockPos.getY(p), z = BlockPos.getZ(p);
            boolean full = true;
            for (int dx = 0; dx < 3 && full; dx++) {
                for (int dy = 0; dy < 3 && full; dy++) {
                    for (int dz = 0; dz < 3 && full; dz++) full = stone.contains(BlockPos.asLong(x + dx, y + dy, z + dz));
                }
            }
            if (full) masses.add(x + " " + y + " " + z);
        }
        List<String> far = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : lowest.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey();
            if (!nearACut(level, pieces, worked, x, z, e.getValue())) far.add(x + " " + e.getValue() + " " + z);
        }
        masses.sort(null);
        far.sort(null);
        return new Measure(blocks, masses, far);
    }

    /**
     * Whether a wall column stands against a cut: beside a worked column, or (a terrace's upper wall) beside a natural
     * column whose ground lies a row under the wall's lowest block, which itself stands against a wall or a cut.
     */
    private static boolean nearACut(BlockGetter level, List<StructurePiece> pieces, Map<Long, Integer> worked, int x, int z, int low) {
        for (Direction side : SIDES) {
            int nx = x + side.getStepX(), nz = z + side.getStepZ();
            if (worked.containsKey(TrailStairs.column(nx, nz))) return true;
        }
        for (Direction side : SIDES) {
            int nx = x + side.getStepX(), nz = z + side.getStepZ();
            if (boxed(pieces, nx, nz) || !RetainingWalls.solidGround(level.getBlockState(new BlockPos(nx, low - 1, nz)))
                    || !level.getBlockState(new BlockPos(nx, low, nz)).getCollisionShape(level, new BlockPos(nx, low, nz)).isEmpty()) {
                continue;
            }
            // the terrace's far side: a wall (or a worked column) a row or more lower somewhere along this line
            for (int k = 1; k <= RetainingWallRules.MAX_TIERS * 8; k++) {
                int cx = x + side.getStepX() * k, cz = z + side.getStepZ() * k;
                if (worked.containsKey(TrailStairs.column(cx, cz))) return true;
                if (boxed(pieces, cx, cz)) break;
                if (wallBlock(level.getBlockState(new BlockPos(cx, low - 1, cz)))) return true;
            }
        }
        return false;
    }

    private static boolean boxed(List<StructurePiece> pieces, int x, int z) {
        for (StructurePiece p : pieces) {
            BoundingBox b = p.getBoundingBox();
            if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) return true;
        }
        return false;
    }

    static List<String> first(List<String> problems) {
        return problems.subList(0, Math.min(10, problems.size()));
    }
}
