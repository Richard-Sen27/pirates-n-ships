package com.richardsenger.piratesnships.mob.seagull;

/**
 * The seagull's day (MOB8, docs/design.md "Real seagulls"), pure: gulls are out from shortly before sunrise to the
 * evening ({@link Phase#DAY}), fly off to a perch and fall quiet at dusk ({@link Phase#DUSK}) and sit out the night
 * ({@link Phase#NIGHT}). A thunderstorm keeps them perched or sends them away; rain only makes them call less.
 */
public final class SeagullTime {

    /** Ticks of a Minecraft day. */
    public static final int DAY_TICKS = 24000;
    /** Day-time ticks: the day starts at {@link #DAWN}, dusk at {@link #DUSK}, the night at {@link #NIGHT}. */
    public static final int DAWN = 23500, DUSK = 12000, NIGHT = 13000;
    /** A thunder level from which it is a storm. */
    public static final float STORM_THUNDER = 0.5f;

    public enum Phase { DAY, DUSK, NIGHT }

    private SeagullTime() {
    }

    public static Phase phase(long dayTime) {
        long t = Math.floorMod(dayTime, (long) DAY_TICKS);
        if (t >= DAWN || t < DUSK) return Phase.DAY;
        return t < NIGHT ? Phase.DUSK : Phase.NIGHT;
    }

    /** Whether gulls are out and about (flocking, following, calling). */
    public static boolean active(long dayTime, float thunder) {
        return phase(dayTime) == Phase.DAY && !storm(thunder);
    }

    public static boolean storm(float thunder) {
        return thunder >= STORM_THUNDER;
    }

    /** The wait between two calls of one gull, ticks: the configured mean ×0.5 to ×1.5 for a uniform {@code u}, doubled in rain. */
    public static int callInterval(int meanSeconds, double u, boolean raining) {
        double clamped = u < 0 ? 0 : u > 1 ? 1 : u;
        int ticks = (int) Math.round(meanSeconds * 20 * (0.5 + clamped));
        return Math.max(20, raining ? ticks * 2 : ticks);
    }
}
