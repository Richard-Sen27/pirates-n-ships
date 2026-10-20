package com.richardsenger.piratesnships.mob.seagull;

import com.richardsenger.piratesnships.ship.sable.ShipBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Finds perches for gulls in the world and on ships (MOB8), judged by {@link PerchRules}. On land a gull looks at the
 * top block of every column around its home (the heightmap's top, so never inside a building); on a ship at the
 * blocks with nothing above them in the ship's plot, highest first (mast tops, yards, the crow's nest). A block
 * another gull perches on or flies to is taken.
 */
public final class SeagullPerches {

    /** How many of a ship's highest tops a gull picks from. */
    private static final int SHIP_TOPS = 6;

    /** A perch: a world block, or a block in a ship's plot ({@code ship} non-null). {@code top} is its surface height above the block. */
    public record Perch(BlockPos pos, double top, @Nullable ShipBody ship) {
        /** Where the gull's feet go, in the world. */
        public Vec3 feet() {
            Vec3 p = new Vec3(pos.getX() + 0.5, pos.getY() + top, pos.getZ() + 0.5);
            return ship == null ? p : ship.toWorld(p);
        }
    }

    private SeagullPerches() {
    }

    /**
     * The best land perch within {@code range} of {@code centre} (every column's top block; water, leaves and blocks
     * without a top are skipped before the closer look), or null. Equal perches are picked at random.
     */
    public static @Nullable Perch onLand(ServerLevel level, Vec3 centre, int range, double waterY, RandomSource random,
                                         java.util.Set<BlockPos> taken) {
        Perch best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        int cx = (int) Math.floor(centre.x), cz = (int) Math.floor(centre.z);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = cx - range; x <= cx + range; x++) {
            for (int z = cz - range; z <= cz + range; z++) {
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                m.set(x, height(level, Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
                if (!level.getFluidState(m).isEmpty() || taken.contains(m)) continue;
                double top = top(level, m);
                if (top <= 0) continue;
                double s = PerchRules.score(describe(level, m, top, 0, waterY));
                if (s == Double.NEGATIVE_INFINITY) continue;
                s += random.nextDouble() * 0.5; // among equals, any
                if (s > bestScore) {
                    bestScore = s;
                    best = new Perch(m.immutable(), top, null);
                }
            }
        }
        return best;
    }

    /** A perch on one of the ship's highest tops, or null (none, or the ship is too fast). */
    public static @Nullable Perch onShip(ShipBody ship, RandomSource random, java.util.Set<BlockPos> taken) {
        ServerLevel level = ship.level();
        List<BlockPos> tops = new ArrayList<>();
        for (BlockPos p : ship.plotBlocks()) {
            if (!ship.plotContains(p.above()) || level.getBlockState(p.above()).isAir()) tops.add(p);
        }
        tops.sort(Comparator.comparingInt((BlockPos b) -> b.getY()).reversed());
        List<Perch> ok = new ArrayList<>();
        for (BlockPos p : tops) {
            if (ok.size() >= SHIP_TOPS) break;
            if (taken.contains(p)) continue;
            double top = top(level, p);
            double speed = ship.velocityAt(Vec3.atCenterOf(p)).length();
            if (PerchRules.valid(describe(level, p, top, speed, Double.NEGATIVE_INFINITY))) ok.add(new Perch(p, top, ship));
        }
        return ok.isEmpty() ? null : ok.get(random.nextInt(ok.size()));
    }

    /**
     * The heightmap's height at (x, z), but under any barriers on top: an invisible wall is neither a perch nor a roof
     * over the water for a gull (and GameTests encase their structures in them).
     */
    public static int height(ServerLevel level, Heightmap.Types type, int x, int z) {
        int h = level.getHeight(type, x, z);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, h - 1, z);
        if (!level.getBlockState(m).is(Blocks.BARRIER)) return h;
        while (m.getY() > level.getMinBuildHeight() && (level.getBlockState(m).is(Blocks.BARRIER) || level.getBlockState(m).isAir())) {
            m.move(0, -1, 0);
        }
        return m.getY() + 1;
    }

    /** Whether a perch still holds: solid, air above, not too fast. */
    public static boolean holds(ServerLevel level, Perch perch) {
        if (perch.ship() != null && perch.ship().isRemoved()) return false;
        double speed = perch.ship() == null ? 0 : perch.ship().velocityAt(Vec3.atCenterOf(perch.pos())).length();
        return PerchRules.valid(describe(level, perch.pos(), top(level, perch.pos()), speed, Double.NEGATIVE_INFINITY));
    }

    /** The surface height of the block's collision shape above its position (0 when it has none). */
    static double top(ServerLevel level, BlockPos pos) {
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
    }

    /** What {@link PerchRules} need of a block; {@code waterY} negative infinity: height not judged. */
    static PerchRules.Candidate describe(ServerLevel level, BlockPos pos, double top, double speed, double waterY) {
        BlockState state = level.getBlockState(pos);
        boolean solid = top > 0;
        BlockState above = level.getBlockState(pos.above());
        boolean fluid = !state.getFluidState().isEmpty();
        boolean nearWater = false;
        int solidSides = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos side = pos.relative(d);
            if (!level.getBlockState(side).getCollisionShape(level, side).isEmpty()) solidSides++;
            for (int n = 1; n <= PerchRules.WATER_NEAR && !nearWater; n++) {
                BlockPos w = pos.relative(d, n);
                for (int dy = 0; dy <= PerchRules.WATER_NEAR && !nearWater; dy++) {
                    if (level.getFluidState(w.below(dy)).is(FluidTags.WATER)) nearWater = true;
                }
            }
        }
        double height = Double.isInfinite(waterY) ? 0 : pos.getY() + top - waterY;
        return new PerchRules.Candidate(solid, above.isAir(), fluid, state.is(BlockTags.LEAVES), speed, height, nearWater, solidSides <= 1);
    }
}
