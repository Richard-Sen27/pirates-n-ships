package com.richardsenger.piratesnships.combat.cannon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Pure rules of the gun on wheels (CAN4a, docs/design.md "Guns on wheels"): the lashing, which way a loose gun rolls and
 * which cells it moves through; CAN5 ("Handling the guns by hand"): the carriage's offset in its cell after a shot, the
 * run-out, a hand's push and the move it makes, cell by cell, and the crew's run-out. No world access, unit tested
 * ({@code CannonCarriageTest}); the world side is {@link CannonWheels} and {@link GunPorts}.
 *
 * <p>Frames: everything is in the gun's block frame (the plot frame aboard a ship). The gun's axis is its
 * {@link CannonBlock#FACING}: the muzzle end is "forward" ({@code +1}), the rear "backward" ({@code -1}).
 */
public final class CannonCarriage {

    /** The drawn recoil of a gun behind a shut port that never synced a distance ({@code cannons.recoil_blocks}' default). */
    public static final double DEFAULT_RECOIL_BLOCKS = 0.6;

    /** CAN5: how far the carriage may stand off its cell before the hand-moved gun commits to the next one. */
    public static final double CELL_EDGE = 0.5;

    /** CAN5: the deepest a recoil throws the carriage back within its cell, in blocks. */
    public static final double MAX_RECOIL = 0.95;

    /** CAN5: sideways the gun moves at this share of its speed along its axis. */
    public static final double SIDEWAYS_SHARE = 0.5;

    private CannonCarriage() {
    }

    // ---- run-out (CAN5) ---------------------------------------------------------------------------------------------

    /**
     * Whether a gun standing {@code along} blocks forward and {@code side} blocks to its right of its cell is run out:
     * within {@code tolerance} of its home position (its cell, against its lashing when it has one). Only a run-out gun
     * fires.
     */
    public static boolean runOut(double along, double side, double tolerance) {
        return Math.sqrt(along * along + side * side) <= tolerance + 1e-9;
    }

    /**
     * Where the carriage stands along its axis after a shot from {@code along}: {@code recoilBlocks} further back when
     * the cell behind the gun has room ({@code roomBehind}), never deeper than {@link #MAX_RECOIL}; unchanged when it
     * has none (the gun stands against what is behind it).
     */
    public static double recoiled(double along, double recoilBlocks, boolean roomBehind) {
        if (!roomBehind || recoilBlocks <= 0) return along;
        return Math.max(-MAX_RECOIL, Math.min(along, 0.0) - recoilBlocks);
    }

    /** How far back the carriage is drawn: its offset along the axis, or run in behind a shut lid ({@code shut}). */
    public static double drawnAlong(double along, boolean shut, double recoilBlocks) {
        return shut ? Math.min(along, -recoilBlocks) : along;
    }

    // ---- handling (CAN5) --------------------------------------------------------------------------------------------

    /** The hands that count: at most {@code maxHands}, at least one. */
    public static int hands(int hands, int maxHands) {
        return Math.max(1, Math.min(hands, Math.max(1, maxHands)));
    }

    /**
     * The speed a gun moves along its axis in blocks per second: {@code base} for one hand, each further hand adding
     * {@code bonus} of it, up to {@code maxHands}.
     */
    public static double handlingSpeed(double base, double bonus, int hands, int maxHands) {
        return base * (1.0 + bonus * (hands(hands, maxHands) - 1));
    }

    /**
     * The push of the hands this tick in the gun's frame, in blocks: {@code along} and {@code side} are the summed
     * movement input (forward and to the gun's right, at most 1 long together), {@code speed} blocks per second along the
     * axis, {@link #SIDEWAYS_SHARE} of it sideways.
     */
    public static double[] push(double along, double side, double speed) {
        double len = Math.sqrt(along * along + side * side);
        if (len > 1.0) {
            along /= len;
            side /= len;
        }
        double perTick = speed / 20.0;
        return new double[]{along * perTick, side * perTick * SIDEWAYS_SHARE};
    }

    /**
     * Which neighbouring cells the gun may move into: {@code ahead} (the cell in front of the master), {@code behind}
     * (behind the rear), {@code left} and {@code right} (both cells beside the gun on that side). A cell is free when it
     * is empty and has deck under it; a railing, a bulwark, a door or the open deck edge is not.
     */
    public record Room(boolean ahead, boolean behind, boolean left, boolean right) {
        public static final Room NONE = new Room(false, false, false, false);
        public static final Room ALL = new Room(true, true, true, true);
    }

    /**
     * One tick of handling: the new offset ({@code along} forward, {@code side} to the right, both in blocks from the
     * cell), whether it committed to the next cell ({@code commitAlong}, {@code commitSide}: -1, 0 or +1; the offset is
     * already counted from the new cell) and whether it {@code arrived}: pushed forward home against what stands in
     * front of it, run out.
     */
    public record Move(double along, double side, int commitAlong, int commitSide, boolean arrived) {
    }

    /**
     * Moves a gun standing at {@code along}, {@code side} by {@code dAlong}, {@code dSide}. It never moves toward a cell
     * that is not free past its own cell (it stops touching it), commits to the next cell once it is more than
     * {@link #CELL_EDGE} into a free one, one cell per tick, along first. A {@code tethered} gun (on its rope, not run
     * out) moves only forward along its axis toward home. Pushed forward to within {@code tolerance} of the cell while
     * nothing free is ahead (its port, bulwark, railing or any block), or, tethered, of its rope's cell, it arrives:
     * snapped home, run out.
     */
    public static Move move(double along, double side, double dAlong, double dSide, Room room, boolean tethered, double tolerance) {
        if (tethered) {
            double na = clamp(along + Math.max(0.0, dAlong), Math.min(along, 0.0), 0.0);
            boolean arrived = dAlong > 0 && na >= -tolerance;
            return new Move(arrived ? 0.0 : na, side, 0, 0, arrived);
        }
        double na = clamp(along + dAlong, room.behind() ? Double.NEGATIVE_INFINITY : Math.min(0.0, along),
                room.ahead() ? Double.POSITIVE_INFINITY : Math.max(0.0, along));
        double ns = clamp(side + dSide, room.left() ? Double.NEGATIVE_INFINITY : Math.min(0.0, side),
                room.right() ? Double.POSITIVE_INFINITY : Math.max(0.0, side));
        int ca = 0;
        int cs = 0;
        if (dAlong > 0 && na > CELL_EDGE) {
            ca = 1;
            na -= 1.0;
        } else if (dAlong < 0 && na < -CELL_EDGE) {
            ca = -1;
            na += 1.0;
        }
        if (ca == 0) {
            if (dSide > 0 && ns > CELL_EDGE) {
                cs = 1;
                ns -= 1.0;
            } else if (dSide < 0 && ns < -CELL_EDGE) {
                cs = -1;
                ns += 1.0;
            }
        } else {
            ns = clamp(ns, -CELL_EDGE, CELL_EDGE); // one cell per tick: the side waits for the next
        }
        boolean arrived = ca == 0 && dAlong > 0 && !room.ahead() && na >= -tolerance && runOut(0.0, ns, tolerance);
        if (arrived) return new Move(0.0, 0.0, 0, 0, true);
        return new Move(na, ns, ca, cs, false);
    }

    /**
     * The crew's run-out (CAN5): one tick of a gunner pushing the gun home at {@code step} blocks per tick, toward offset
     * zero along both axes. Returns the new {@code {along, side}}.
     */
    public static double[] crewStep(double along, double side, double step) {
        double len = Math.sqrt(along * along + side * side);
        if (len <= step || len == 0.0) return new double[]{0.0, 0.0};
        double k = (len - step) / len;
        return new double[]{along * k, side * k};
    }

    /**
     * Whether the hand at {@code part} of the gun on face {@code face} takes hold of it (CAN5): either side of the front
     * half (its cheek or the barrel's side) or the end of the trail (the rear's back face). The front's top and muzzle
     * end fire, the rear's top and sides train it.
     */
    public static boolean grips(boolean master, Direction facing, Direction face) {
        if (master) return face.getAxis().isHorizontal() && face.getAxis() != facing.getAxis();
        return face == facing.getOpposite();
    }

    /** The player's distance from the gun at which a hold ends (CAN5). */
    public static final double HOLD_REACH = 1.5;

    /**
     * The distance from the point {@code (px, py, pz)} to the two unit cells of a gun (its master and rear, block
     * coordinates): 0 inside, else to the nearest face, edge or corner of the box around both.
     */
    public static double distanceToCells(double px, double py, double pz, int mx, int my, int mz, int rx, int ry, int rz) {
        double x0 = Math.min(mx, rx), x1 = Math.max(mx, rx) + 1.0;
        double y0 = Math.min(my, ry), y1 = Math.max(my, ry) + 1.0;
        double z0 = Math.min(mz, rz), z1 = Math.max(mz, rz) + 1.0;
        double dx = Math.max(Math.max(x0 - px, 0.0), px - x1);
        double dy = Math.max(Math.max(y0 - py, 0.0), py - y1);
        double dz = Math.max(Math.max(z0 - pz, 0.0), pz - z1);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ---- lashing ---------------------------------------------------------------------------------------------------

    /**
     * Whether a gun is lashed: by a rope on it ({@code roped}) or by its breeching to the bulwark, gun port or railing
     * in the block in front of its muzzle ({@code breechingAhead}).
     */
    public static boolean lashed(boolean roped, boolean breechingAhead) {
        return roped || breechingAhead;
    }

    /**
     * CAN5: whether the gun is made fast: lashed ({@code roped}, or its breeching made fast to the block ahead,
     * {@code breechingAhead} and not {@code slipped}) and run out ({@code home}). A gun made fast does not move by hand.
     */
    public static boolean madeFast(boolean roped, boolean breechingAhead, boolean slipped, boolean home) {
        return home && lashed(roped, breechingAhead && !slipped);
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
