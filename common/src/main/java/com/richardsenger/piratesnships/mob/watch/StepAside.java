package com.richardsenger.piratesnships.mob.watch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Where a standing watchman steps when someone comes up in front of him (MOB7b), pure: the world is asked through two
 * predicates (a cell he can stand in: ground under it, room for him, no water, no door; a cell of the walked way).
 *
 * <ol>
 *   <li>the nearest cell round him (the eight neighbours and two blocks to either side) that he can stand in, is off the
 *       way and takes him farther from the passer; of equally near ones a cell straight to his side first, then the one
 *       farther from the passer;</li>
 *   <li>else one block backwards along his facing;</li>
 *   <li>else one block to the side away from the passer, way or not;</li>
 *   <li>else nowhere (he stays).</li>
 * </ol>
 */
public final class StepAside {

    private StepAside() {
    }

    /** Whether a passer at ({@code px}, {@code pz}) is in front of a watchman at ({@code x}, {@code z}) facing {@code yawDeg}. */
    public static boolean inFront(double x, double z, float yawDeg, double px, double pz) {
        double yaw = Math.toRadians(yawDeg);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        return (px - x) * fx + (pz - z) * fz > 0;
    }

    /** The cell to step to from {@code at} (facing {@code facing}) away from a passer at ({@code px}, {@code pz}). */
    public static Optional<BlockPos> choose(BlockPos at, Direction facing, double px, double pz,
                                            Predicate<BlockPos> standable, Predicate<BlockPos> way) {
        double here = dist(at, px, pz);
        List<BlockPos> cells = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) cells.add(at.offset(dx, 0, dz));
            }
        }
        cells.add(at.relative(facing.getClockWise(), 2));
        cells.add(at.relative(facing.getCounterClockWise(), 2));
        Optional<BlockPos> off = cells.stream()
                .filter(c -> dist(c, px, pz) > here + 0.25 && !way.test(c) && standable.test(c))
                .min(Comparator.<BlockPos>comparingDouble(c -> at.distSqr(c))
                        .thenComparingInt(c -> sideways(at, facing, c) ? 0 : 1)
                        .thenComparingDouble(c -> -dist(c, px, pz)));
        if (off.isPresent()) return off;
        BlockPos back = at.relative(facing.getOpposite());
        if (standable.test(back)) return Optional.of(back);
        BlockPos right = at.relative(facing.getClockWise()), left = at.relative(facing.getCounterClockWise());
        BlockPos away = dist(right, px, pz) >= dist(left, px, pz) ? right : left;
        BlockPos other = away == right ? left : right;
        if (standable.test(away)) return Optional.of(away);
        if (standable.test(other) && dist(other, px, pz) > here) return Optional.of(other);
        return Optional.empty();
    }

    /** {@code c} lies straight to his side (across his facing). */
    private static boolean sideways(BlockPos at, Direction facing, BlockPos c) {
        int along = (c.getX() - at.getX()) * facing.getStepX() + (c.getZ() - at.getZ()) * facing.getStepZ();
        return along == 0;
    }

    private static double dist(BlockPos c, double px, double pz) {
        return Math.hypot(c.getX() + 0.5 - px, c.getZ() + 0.5 - pz);
    }
}
