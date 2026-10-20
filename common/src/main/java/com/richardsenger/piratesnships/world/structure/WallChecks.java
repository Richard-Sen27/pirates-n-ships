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
            // a single cobble or brick with open air over it is a path (the headland's footpath), not a wall
            BlockState over = level.getBlockState(new BlockPos(x, e.getValue() + 1, z));
            if (over.isAir() || over.canBeReplaced()) continue;
            if (!nearACut(level, pieces, worked, x, z, e.getValue())) {
                StringBuilder col = new StringBuilder();
                for (int y = e.getValue() - 1; y <= e.getValue() + 3; y++) {
                    col.append(' ').append(level.getBlockState(new BlockPos(x, y, z)).getBlock().getDescriptionId().replace("block.minecraft.", ""));
                }
                int near = 99;
                for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                    if (worked.containsKey(TrailStairs.column(x + dx, z + dz))) near = Math.min(near, Math.abs(dx) + Math.abs(dz));
                }
                far.add(x + " " + e.getValue() + " " + z + " [" + col + " ] cut at " + near);
            }
        }
        masses.sort(null);
        far.sort(null);
        return new Measure(blocks, masses, far);
    }

    /**
     * Whether a wall column stands against a cut: beside a worked column, or a terrace's upper wall: its nearest worked
     * column straight along a side (through columns outside the boxes) lies {@code 1 + n * terrace_depth} blocks away,
     * within the tiers ({@link RetainingWallRules}), and the column in front of it holds no wall at its lowest row (the
     * planted terrace lies there, not more wall).
     */
    private static boolean nearACut(BlockGetter level, List<StructurePiece> pieces, Map<Long, Integer> worked, int x, int z, int low) {
        for (Direction side : SIDES) {
            if (worked.containsKey(TrailStairs.column(x + side.getStepX(), z + side.getStepZ()))) return true;
        }
        RetainingWallRules.Rules rules = RetainingWalls.rules();
        for (Direction side : SIDES) {
            for (int k = 2; k <= rules.reach(); k++) {
                int cx = x + side.getStepX() * k, cz = z + side.getStepZ() * k;
                if (worked.containsKey(TrailStairs.column(cx, cz))) {
                    if ((k - 1) % rules.terraceDepth() == 0
                            && !wallBlock(level.getBlockState(new BlockPos(x + side.getStepX(), low, z + side.getStepZ())))) {
                        return true;
                    }
                    break;
                }
                if (boxed(pieces, cx, cz)) break;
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
