package com.richardsenger.piratesnships.mob.seagull;

/**
 * Where and how long a gull perches (MOB8), pure. A perch is the top of a solid block with air above it (a mast top, a
 * yard, the crow's nest, a pier pile, a bollard, a lamp post, a roof, the beach), never in water and never on
 * something moving faster than {@link #MAX_PERCH_SPEED} blocks a second. Among the candidates a gull prefers high
 * posts by the water, then roofs, then the beach.
 */
public final class PerchRules {

    /** Blocks per second a perch may move at most (a ship under sail is too fast). */
    public static final double MAX_PERCH_SPEED = 2.0;
    /** A perch lasts 10 to 60 seconds. */
    public static final int MIN_PERCH_TICKS = 200, MAX_PERCH_TICKS = 1200;
    /** Blocks from a perch (sideways, and as far down) within which water counts as "by the water". */
    public static final int WATER_NEAR = 3;

    /**
     * What a gull knows of a candidate perch.
     *
     * @param solid      the block has a collision shape on top (a full block, a fence or wall post, a slab)
     * @param airAbove   the block above is air (room to stand, open sky)
     * @param fluid      the block is (or holds) a fluid
     * @param leaves     the block is leaves (gulls do not sit in trees)
     * @param speed      how fast the block moves, blocks per second (0 on land)
     * @param height     blocks the perch's top is above the water level
     * @param nearWater  water within {@link #WATER_NEAR} blocks
     * @param post       a narrow top: nothing solid at the same height on at least three sides (a pile, a bollard, a
     *                   post, a masthead)
     */
    public record Candidate(boolean solid, boolean airAbove, boolean fluid, boolean leaves, double speed, double height,
                            boolean nearWater, boolean post) {
    }

    private PerchRules() {
    }

    public static boolean valid(Candidate c) {
        return c.solid() && c.airAbove() && !c.fluid() && !c.leaves() && c.speed() <= MAX_PERCH_SPEED && c.height() >= 0;
    }

    /** How much a gull likes a valid perch (higher is better); {@link Double#NEGATIVE_INFINITY} for an invalid one. */
    public static double score(Candidate c) {
        if (!valid(c)) return Double.NEGATIVE_INFINITY;
        double s = Math.min(c.height(), 12) * 0.5;
        if (c.nearWater()) s += 4;
        if (c.post()) s += 5;
        return s;
    }

    /** Ticks a perch lasts for a uniform {@code u}. */
    public static int perchTicks(double u) {
        double v = u < 0 ? 0 : u > 1 ? 1 : u;
        return MIN_PERCH_TICKS + (int) Math.floor(v * (MAX_PERCH_TICKS - MIN_PERCH_TICKS));
    }
}
