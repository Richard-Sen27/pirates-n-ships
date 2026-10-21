package com.richardsenger.piratesnships.world.structure;

/**
 * The rules of STR13 (design.md §10.1 "Hills used, not flattened"; the human, 2026-10-19: "if the village is crossing
 * ways with a steeper 'hill', instead of removing that hill, it should use it"). Pure: rows in, rows out.
 *
 * <ul>
 *     <li><b>Stair streets</b> ({@link #riseFor}): a trail piece hanging from a trail (or the start) whose ground climbs
 *     away from its parent's joint, two rows or more under its centre and three or more at its far end, is laid as a
 *     stair piece ({@link TrailStairs}) that takes all but the last row of the climb at its far end (2 to
 *     {@value #MAX_RISE} rows); the last row is the slab step to the next piece. The rows of a stair's crown follow
 *     {@link #stepRow}: a landing at both ends, one row a block between them.</li>
 *     <li><b>Terraces</b> ({@link #terraced}): a column round a building's pad whose ground stands more than
 *     {@code terrace_cut} rows above the foundation (and at most {@code max_cut}) is cut level with the foundation
 *     instead of stepping up a row a ring; the face it leaves gets a retaining wall.</li>
 *     <li><b>Retaining walls</b> ({@link #wallRows}): a column of natural ground standing two rows or more above a
 *     worked neighbour (a trail's bed, a pad's cut) is finished with wall blocks from the neighbour's floor up, at most
 *     {@code cap} rows ({@code max_cut}). Since STR21 the walls follow {@link RetainingWallRules} (one block thick,
 *     only in a natural column, terraces over a taller face); this rule stays for the old tests.</li>
 *     <li><b>Door steps</b> ({@link #doorSteps}): a building whose foundation stands two to four rows above its street's
 *     row at the joint gets one to three steps down into the street, so its door is reached by steps of a block.</li>
 * </ul>
 */
public final class HillRules {

    /** The length of a stair piece along its axis (the sets' short straights). */
    public static final int STAIR_LENGTH = 7;
    /** The lowest and highest rise of a stair piece (its three pieces per set). */
    public static final int MIN_RISE = 2;
    public static final int MAX_RISE = 4;
    /** The most steps a door gets down to its street. */
    public static final int MAX_DOOR_STEPS = 3;

    private HillRules() {
    }

    /**
     * The signed rise of the stair a trail piece becomes, or 0 for none: {@code centreGap} and {@code endGap} are the
     * ground under its centre and at its far end minus its parent's joint row. A stair is chosen when the climb is
     * sustained (both gaps the same way, at least 2 under the centre and 3 at the end) and takes {@code |endGap| - 1}
     * rows, between {@value #MIN_RISE} and {@value #MAX_RISE}.
     */
    public static int riseFor(int centreGap, int endGap) {
        if (Integer.signum(centreGap) != Integer.signum(endGap)) return 0;
        if (Math.abs(centreGap) < 2 || Math.abs(endGap) < 3) return 0;
        return Integer.signum(endGap) * Math.max(MIN_RISE, Math.min(MAX_RISE, Math.abs(endGap) - 1));
    }

    /**
     * The signed rise of the stair a dead end (a trail piece with no way on) becomes, or 0: {@code beyondGap} is the ground
     * just beyond its far side minus its parent's joint row. Its ramp would end against a face of {@code |beyondGap| - 1}
     * rows; from three rows on it climbs as a stair the whole way, at most {@value #MAX_RISE}.
     */
    public static int riseForEnd(int beyondGap) {
        if (Math.abs(beyondGap) < 3) return 0;
        return Integer.signum(beyondGap) * Math.min(MAX_RISE, Math.abs(beyondGap));
    }

    /**
     * The signed rise of the stair hung on a trail's open way on (a connector nothing hangs from), or 0:
     * {@code beyondGap} is the ground just beyond it minus the trail's row there, the face it would end against; from two
     * rows on a stair climbs it, at most {@value #MAX_RISE}.
     */
    public static int riseForOpenEnd(int beyondGap) {
        if (Math.abs(beyondGap) < 2) return 0;
        return Integer.signum(beyondGap) * Math.min(MAX_RISE, Math.abs(beyondGap));
    }

    /**
     * The most pieces a trail piece that would be kept as a ramp may lose to become a stair (the side pieces it has no
     * connector for: a short street's two buildings); one that would be dropped may lose any.
     */
    public static final int MAX_STAIR_LOSS = 2;

    /**
     * The crown's walk row at {@code z} (0 at the in end, {@code length - 1} at the out end) of a stair rising
     * {@code rise} rows: a landing at both ends, one row a block between them, centred (the generator's
     * {@code _trail_stairs.step_row}).
     */
    public static int stepRow(int z, int rise, int length) {
        int a = (length - 1 - rise) / 2;
        return Math.max(0, Math.min(rise, z - a));
    }

    /**
     * Whether a pad's ring column whose ground top is {@code top} is cut level with the {@code foundation} (a terrace):
     * it stands more than {@code terraceCut} and at most {@code maxCut} rows above it.
     */
    public static boolean terraced(int top, int foundation, int terraceCut, int maxCut) {
        int above = top - foundation;
        return above > terraceCut && above <= maxCut;
    }

    /**
     * The rows of a retaining wall in a column of natural ground whose ground reaches {@code faceTop} beside a worked
     * neighbour whose floor (its highest kept block) is {@code floor}: {@code [floor + 1, min(faceTop, floor + cap)]},
     * none ({@code from > to}) when the face is at most one block high.
     */
    public static int[] wallRows(int floor, int faceTop, int cap) {
        if (faceTop - floor < 2 || cap < 2) return new int[] {1, 0};
        return new int[] {floor + 1, Math.min(faceTop, floor + cap)};
    }

    /**
     * How many steps lead from a building's door down into its street: its {@code foundation} row above the street's
     * {@code streetRow} at the joint, less one (the street's own row is the last step), when that is one to
     * {@value #MAX_DOOR_STEPS}; 0 otherwise (level, a single step, below the street, or too high for steps).
     */
    public static int doorSteps(int foundation, int streetRow) {
        int steps = foundation - streetRow - 1;
        return steps >= 1 && steps <= MAX_DOOR_STEPS ? steps : 0;
    }
}
