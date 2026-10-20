package com.richardsenger.piratesnships.combat.cannon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Pure rules of the gun on wheels (CAN4a, docs/design.md "Guns on wheels"): the run-out after a shot or an opened port,
 * the lashing, which way a loose gun rolls and which cells it moves through. No world access, unit tested
 * ({@code CannonCarriageTest}); the world side is {@link CannonWheels} and {@link GunPorts}.
 *
 * <p>Frames: everything is in the gun's block frame (the plot frame aboard a ship). The gun's axis is its
 * {@link CannonBlock#FACING}: the muzzle end is "forward" ({@code +1}), the rear "backward" ({@code -1}).
 */
public final class CannonCarriage {

    /** The drawn recoil of a gun behind a shut port that never synced a distance ({@code cannons.recoil_blocks}' default). */
    public static final double DEFAULT_RECOIL_BLOCKS = 0.6;

    private CannonCarriage() {
    }

    // ---- run-out --------------------------------------------------------------------------------------------------

    /**
     * How far the gun has run out to its port, 0 (run in: just fired, or the port is shut) to 1 (run out, ready to fire):
     * {@code elapsed} ticks into a run-out of {@code duration} ticks, linear; 0 while {@code portClosed}; 1 for a run-out
     * of no length or long past.
     */
    public static double runOut(boolean portClosed, double elapsed, int duration) {
        if (portClosed) return 0.0;
        if (duration <= 0) return 1.0;
        return Math.max(0.0, Math.min(1.0, elapsed / duration));
    }

    /** Whether a gun at run-out {@code runOut} may fire: only when fully run out. */
    public static boolean ready(double runOut) {
        return runOut >= 1.0;
    }

    /** Ticks left until the run-out ends: 0 once run out; {@code duration} for a shut port (opening starts it anew). */
    public static int ticksLeft(boolean portClosed, long elapsed, int duration) {
        if (portClosed) return Math.max(0, duration);
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, duration - elapsed));
    }

    /** The run-out time: {@code crew} ticks while a gunner mans the gun, else {@code alone}. */
    public static int runOutTicks(boolean manned, int alone, int crew) {
        return manned ? crew : alone;
    }

    /** How far back the carriage is drawn at run-out {@code runOut}, in blocks. */
    public static double drawnRecoil(double runOut, double recoilBlocks) {
        return (1.0 - Math.max(0.0, Math.min(1.0, runOut))) * recoilBlocks;
    }

    // ---- lashing ---------------------------------------------------------------------------------------------------

    /**
     * Whether a gun is lashed: by a rope on it ({@code roped}) or by its breeching to the bulwark, gun port or railing
     * in the block in front of its muzzle ({@code breechingAhead}).
     */
    public static boolean lashed(boolean roped, boolean breechingAhead) {
        return roped || breechingAhead;
    }

    // ---- rolling ---------------------------------------------------------------------------------------------------

    /**
     * The tilt of the deck along the gun's axis in degrees: positive when the muzzle end lies lower than the rear.
     * {@code up} is the world's up direction seen in the gun's block frame (on a ship: world up turned into the plot by
     * the ship's inverse orientation; {@code (0, 1, 0)} on level ground).
     */
    public static double slopeDegrees(Vec3 up, Direction facing) {
        double along = up.x * facing.getStepX() + up.z * facing.getStepZ();
        return Math.toDegrees(Math.atan2(-along, up.y));
    }

    /**
     * Which way a loose gun rolls this time: {@code -1} (backwards) while it is still recoiling ({@code recoiling}, it
     * fired within {@code cannons.recoil_roll_ticks}), else {@code +1} toward the muzzle when the muzzle end lies more
     * than {@code looseAngle} degrees low, {@code -1} when the rear does, {@code 0} on a deck flatter than that.
     */
    public static int rollDirection(double slopeDegrees, double looseAngle, boolean recoiling) {
        if (recoiling) return -1;
        if (slopeDegrees > looseAngle) return 1;
        if (slopeDegrees < -looseAngle) return -1;
        return 0;
    }

    /**
     * The cell a gun with its master at {@code master} enters rolling one block in {@code direction} ({@code ±1}): the
     * block ahead of the muzzle end rolling forward, the block behind the rear rolling backward. The other half moves
     * into the cell its partner leaves.
     */
    public static BlockPos entered(BlockPos master, Direction facing, int direction) {
        return direction > 0 ? master.relative(facing) : CannonRules.rearOf(master, facing).relative(facing.getOpposite());
    }

    /** Where the master of a gun at {@code master} stands after rolling one block in {@code direction}. */
    public static BlockPos movedMaster(BlockPos master, Direction facing, int direction) {
        return master.relative(facing, direction);
    }

    /** The unit roll direction in the block frame: along the facing for {@code +1}, against it for {@code -1}. */
    public static Vec3 rollVector(Direction facing, int direction) {
        return new Vec3(facing.getStepX() * direction, 0, facing.getStepZ() * direction);
    }

    /** Whether a gun that fired at {@code firedAt} is still recoiling at {@code now} (within {@code ticks}). */
    public static boolean recoiling(long now, long firedAt, int ticks) {
        return now - firedAt >= 0 && now - firedAt <= ticks;
    }
}
