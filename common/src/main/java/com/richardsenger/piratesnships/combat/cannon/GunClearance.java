package com.richardsenger.piratesnships.combat.cannon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Where a carriage gun's barrel and shot run free (CAN4b, docs/design.md "Guns on wheels"): two straight lines tested
 * against the blocks round the gun, in its block (plot) frame, so on a ship only the ship's own blocks count.
 *
 * <ul>
 *   <li>The <b>barrel</b>: from the pivot to the muzzle ({@link CannonRules#pivot}, {@link CannonRules#muzzle}),
 *       skipping the gun's own two blocks and, when it is the gun's opening (a bulwark, gun port or railing,
 *       {@code #pirates_n_ships:cannon_lashings}), the block ahead of the muzzle, whose own rule (RAIL4's
 *       {@code barrelBlocked}, the port's notch) applies. A traverse that would swing the barrel into a block beside
 *       it is refused.</li>
 *   <li>The <b>shot</b>: from the muzzle {@code cannons.port_clear_blocks} along the aim. An elevation whose shot
 *       would strike a block there (the hull over or under the gun port) is refused.</li>
 * </ul>
 *
 * The lines are tested the way vanilla clips a projectile ({@code BlockGetter#traverseBlocks} with each visited cell's
 * collision shape against the whole line, a start inside a shape counting as a hit, {@code VoxelShape#clip}), so a
 * clear shot is one the ball really flies. The geometry core ({@link #firstHit}) works on any {@link Cells}, so it is
 * unit tested on synthetic hulls and on the template structures.
 */
public final class GunClearance {

    /** The collision boxes of a cell, block-local (a box may reach out of the cell); empty for none. */
    @FunctionalInterface
    public interface Cells {
        List<AABB> boxes(BlockPos pos);
    }

    private GunClearance() {
    }

    // ---- the line test -----------------------------------------------------------------------------------------------

    /**
     * The first point where the line {@code from}..{@code to} meets a box of a cell it passes through, cells in
     * {@code skip} left out; null when it runs free.
     */
    public static @Nullable Vec3 firstHit(Vec3 from, Vec3 to, Cells cells, Predicate<BlockPos> skip) {
        if (from.distanceToSqr(to) < 1.0e-7) return null;
        Vec3 nudged = from.add(to.subtract(from).scale(0.001));
        return net.minecraft.world.level.BlockGetter.traverseBlocks(from, to, cells, (c, pos) -> {
            if (skip.test(pos)) return null;
            List<AABB> boxes = c.boxes(pos);
            if (boxes.isEmpty()) return null;
            Vec3 best = null;
            double bestD = Double.MAX_VALUE;
            for (AABB box : boxes) {
                AABB b = box.move(pos);
                if (b.contains(nudged)) return nudged;
                Optional<Vec3> hit = b.clip(from, to);
                if (hit.isPresent() && hit.get().distanceToSqr(from) < bestD) {
                    bestD = hit.get().distanceToSqr(from);
                    best = hit.get();
                }
            }
            return best;
        }, c -> null);
    }

    // ---- one gun -----------------------------------------------------------------------------------------------------

    /** The barrel of the gun with its master at {@code master}: pivot, aim direction and muzzle (block frame). */
    public record Line(Vec3 pivot, Vec3 direction, Vec3 muzzle) {
    }

    public static Line line(BlockPos master, Direction facing, double elevationDegrees, double traverseDegrees) {
        Vec3 dir = CannonRules.muzzleDirection(facing.getStepX(), facing.getStepZ(), elevationDegrees, traverseDegrees);
        return new Line(CannonRules.pivot(master.getX(), master.getY(), master.getZ()), dir,
                CannonRules.muzzle(master.getX(), master.getY(), master.getZ(), dir));
    }

    /** The gun's own two blocks, and the block ahead when {@code skipAhead}. */
    static Predicate<BlockPos> own(BlockPos master, Direction facing, boolean skipAhead) {
        BlockPos rear = CannonRules.rearOf(master, facing);
        BlockPos ahead = master.relative(facing);
        return p -> p.equals(master) || p.equals(rear) || skipAhead && p.equals(ahead);
    }

    /** Whether the barrel from pivot to muzzle misses every block but the gun's own (and its opening ahead). */
    public static boolean barrelClear(BlockPos master, Direction facing, double elevationDegrees, double traverseDegrees,
                                      Cells cells, boolean openingAhead) {
        Line l = line(master, facing, elevationDegrees, traverseDegrees);
        return firstHit(l.pivot(), l.muzzle(), cells, own(master, facing, openingAhead)) == null;
    }

    /** Whether the shot runs {@code blocks} from the muzzle without striking a block (always for 0 blocks). */
    public static boolean shotClear(BlockPos master, Direction facing, double elevationDegrees, double traverseDegrees,
                                    double blocks, Cells cells) {
        if (blocks <= 0) return true;
        Line l = line(master, facing, elevationDegrees, traverseDegrees);
        return firstHit(l.muzzle(), l.muzzle().add(l.direction().scale(blocks)), cells, own(master, facing, false)) == null;
    }

    /**
     * Whether a gun may move from an aim whose barrel and shot are {@code barrelNow}/{@code shotNow} clear to one that
     * is {@code barrelNext}/{@code shotNext}: each line may not go from clear to blocked (a gun already blocked, behind
     * a plain bulwark or after a block was put in its way, is never trapped).
     */
    public static boolean mayMove(boolean barrelNow, boolean shotNow, boolean barrelNext, boolean shotNext) {
        return (barrelNext || !barrelNow) && (shotNext || !shotNow);
    }

    // ---- the world ---------------------------------------------------------------------------------------------------

    /** The collision boxes of the blocks of {@code level} (on a ship: its plot, so only its own blocks). */
    public static Cells of(BlockGetter level) {
        return pos -> {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) return List.of();
            VoxelShape shape = state.getCollisionShape(level, pos);
            return shape.isEmpty() ? List.of() : shape.toAabbs();
        };
    }

    /** Whether the block ahead of the gun's muzzle is its opening: a bulwark, gun port or railing it is lashed to. */
    public static boolean openingAhead(BlockGetter level, BlockPos master, Direction facing) {
        return CannonWheels.breeching(level, master, facing);
    }
}
