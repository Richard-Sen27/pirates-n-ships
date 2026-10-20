package com.richardsenger.piratesnships.mob.seagull;

/**
 * How a flock flies (MOB8), pure: 3 to 8 gulls circle their anchor's home point over the water, each on its own
 * circle ({@link #MIN_RADIUS} to {@link #MAX_RADIUS} blocks out, {@link #MIN_ALTITUDE} to {@link #MAX_ALTITUDE} blocks
 * above the water) and at its own phase, so the flock spreads over the sky instead of flying in a line. A gull's
 * personal numbers come from a uniform value it keeps ({@code u}, from its UUID).
 */
public final class FlockRules {

    public static final int MIN_FLOCK = 3, MAX_FLOCK = 8;
    public static final double MIN_RADIUS = 6, MAX_RADIUS = 14;
    /** The circle breathes in and out by this much. */
    public static final double BREATH = 2;
    /** Blocks above the water (the home point). */
    public static final double MIN_ALTITUDE = 8, MAX_ALTITUDE = 20;
    /** Gliding speed, blocks per tick (7 blocks a second). */
    public static final double GLIDE_SPEED = 0.35;
    /** Blocks a flight target keeps above the ground or the roofs below it. */
    public static final double CLEARANCE = 4;
    /** The farthest a circling gull is from its home, horizontally. */
    public static final double MAX_DISTANCE = MAX_RADIUS + BREATH;
    /** A ship faster than this (blocks per tick) is followed from behind, not circled. */
    public static final double TRAIL_SPEED = 0.2;
    /** Blocks behind a sailing ship's centre that its gulls circle. */
    public static final double TRAIL_BEHIND = 8;

    private FlockRules() {
    }

    /** The size of a new flock for a uniform {@code u}, at most {@code room} (0 when there is no room for three). */
    public static int flockSize(double u, int room) {
        if (room < MIN_FLOCK) return 0;
        int size = MIN_FLOCK + (int) Math.floor(clamp01(u) * (MAX_FLOCK - MIN_FLOCK + 1));
        return Math.min(Math.min(size, MAX_FLOCK), room);
    }

    public static double radius(double u) {
        return MIN_RADIUS + clamp01(u) * (MAX_RADIUS - MIN_RADIUS);
    }

    public static double altitude(double u) {
        return MIN_ALTITUDE + clamp01(u) * (MAX_ALTITUDE - MIN_ALTITUDE);
    }

    /** Ticks for one turn of a circle of {@code radius} at {@link #GLIDE_SPEED}. */
    public static double period(double radius) {
        return 2 * Math.PI * radius / GLIDE_SPEED;
    }

    /**
     * The point on a gull's circle at {@code tick}, relative to its home: {x, y, z}. Gulls with an even {@code u}
     * digit turn the other way. {@code u} picks radius, altitude, phase and direction.
     */
    public static double[] circle(double u, long tick) {
        double r = radius(u);
        double dir = ((int) Math.floor(clamp01(u) * 1000)) % 2 == 0 ? 1 : -1;
        double phase = clamp01(u) * 7919 % (2 * Math.PI);
        double a = phase + dir * tick * (2 * Math.PI / period(r));
        double breath = BREATH * Math.sin(tick * (2 * Math.PI / 900.0) + phase);
        double h = altitude(u) + 1.5 * Math.sin(tick * (2 * Math.PI / 600.0) + 2 * phase);
        return new double[]{Math.cos(a) * (r + breath), h, Math.sin(a) * (r + breath)};
    }

    /**
     * The home of a flock following a ship, relative to the ship's centre: on it while the ship is slow, behind it
     * (against its velocity {@code vx, vz}, blocks per tick) once it sails faster than {@link #TRAIL_SPEED}.
     */
    public static double[] trail(double vx, double vz) {
        double speed = Math.sqrt(vx * vx + vz * vz);
        if (speed <= TRAIL_SPEED) return new double[]{0, 0};
        return new double[]{-vx / speed * TRAIL_BEHIND, -vz / speed * TRAIL_BEHIND};
    }

    /** The speed a gull flies at to keep up with a home moving at {@code homeSpeed} blocks per tick. */
    public static double speed(double homeSpeed) {
        return Math.max(GLIDE_SPEED, homeSpeed * 1.4 + 0.1);
    }

    /** The flight target's height: the circle's height, but at least {@link #CLEARANCE} above what is below. */
    public static double safeHeight(double wantedY, double groundY) {
        return Math.max(wantedY, groundY + CLEARANCE);
    }

    static double clamp01(double v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }
}
