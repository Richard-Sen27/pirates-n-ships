package com.richardsenger.piratesnships.combat.cannon;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.function.IntPredicate;

/**
 * Pure rules of a carriage gun's traverse (CAN4b, docs/design.md "Guns on wheels"): the gun turns left or right of
 * straight out (its {@link CannonBlock#FACING}) in steps of {@code cannons.traverse_step_degrees} up to
 * {@code traverse_max_degrees} either way. A step is a signed whole number: positive turns the muzzle clockwise seen from
 * above (to the right of a gunner standing behind the gun and looking out), negative to the left, 0 is straight out.
 * No world access, unit tested.
 */
public final class CannonTraverse {

    /** A handspike jump (the sprint key held while using the rear): this many steps at once. */
    public static final int JUMP = 3;

    private CannonTraverse() {
    }

    /** The largest step either way: {@code max / step}, rounded down; 0 when the gun cannot turn. */
    public static int maxStep(double stepDegrees, double maxDegrees) {
        if (stepDegrees <= 0 || maxDegrees <= 0) return 0;
        return (int) Math.floor(maxDegrees / stepDegrees + 1.0e-9);
    }

    /** {@code step} kept within ±{@code maxStep}. */
    public static int clamp(int step, int maxStep) {
        int m = Math.max(0, maxStep);
        return Math.max(-m, Math.min(m, step));
    }

    /** The angle of {@code step} in degrees (positive clockwise from above). */
    public static double degrees(int step, double stepDegrees) {
        return step * stepDegrees;
    }

    /**
     * The side of the gun's axis a hit lies on: +1 right (clockwise), −1 left, seen by a gunner behind the gun looking
     * along {@code facing}. {@code dx}, {@code dz} are the hit's offset from the axis line (any point on it, e.g. the
     * rear block's centre). A hit on the line counts as right.
     */
    public static int side(Direction facing, double dx, double dz) {
        Direction right = facing.getClockWise();
        double lateral = dx * right.getStepX() + dz * right.getStepZ();
        return lateral >= 0 ? 1 : -1;
    }

    /**
     * The step a push toward {@code side} (±1) reaches from {@code current}: {@code count} steps that way, stopping
     * before the first step that is not {@code allowed} or beyond ±{@code maxStep}. Returns {@code current} when even
     * the first step is refused.
     */
    public static int push(int current, int side, int count, int maxStep, IntPredicate allowed) {
        int s = clamp(current, maxStep);
        int dir = side >= 0 ? 1 : -1;
        for (int i = 0; i < count; i++) {
            int next = s + dir;
            if (Math.abs(next) > maxStep || !allowed.test(next)) break;
            s = next;
        }
        return s;
    }

    /** One step from {@code current} toward {@code target}: the step after it, or {@code current} when there. */
    public static int stepToward(int current, int target) {
        return current + Integer.compare(target, current);
    }

    /**
     * The step nearest to {@code bearingDegrees} (the signed horizontal angle from straight out to a target, positive
     * clockwise from above), within ±{@code maxStep}.
     */
    public static int nearestStep(double bearingDegrees, double stepDegrees, int maxStep) {
        if (stepDegrees <= 0) return 0;
        return clamp((int) Math.round(bearingDegrees / stepDegrees), maxStep);
    }

    /**
     * {@code v} turned about the vertical axis by {@code degrees}, positive clockwise seen from above (north to east, as a
     * block state's {@code y} rotation): {@code x' = x cos − z sin}, {@code z' = x sin + z cos}.
     */
    public static Vec3 turn(Vec3 v, double degrees) {
        if (degrees == 0) return v;
        double a = Math.toRadians(degrees);
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }

    /**
     * The signed horizontal angle in degrees (−180..180, positive clockwise from above) from the horizontal direction
     * {@code (fromX, fromZ)} to {@code (toX, toZ)}; 0 when either has no length.
     */
    public static double signedDegrees(double fromX, double fromZ, double toX, double toZ) {
        if (fromX * fromX + fromZ * fromZ < 1.0e-12 || toX * toX + toZ * toZ < 1.0e-12) return 0.0;
        // clockwise from above in Minecraft's x east / z south frame is the ordinary atan2 sense of (x, z)
        double a = Math.atan2(toZ, toX) - Math.atan2(fromZ, fromX);
        double d = Math.toDegrees(a);
        while (d > 180) d -= 360;
        while (d <= -180) d += 360;
        return d;
    }
}
