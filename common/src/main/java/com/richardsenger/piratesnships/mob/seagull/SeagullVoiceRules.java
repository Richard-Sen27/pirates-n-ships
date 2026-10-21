package com.richardsenger.piratesnships.mob.seagull;

/**
 * How loud the gulls are where the listener is (MOB8), pure. A cry comes from its gull: full within
 * {@link #CRY_NEAR} blocks, fading linearly to nothing at {@link #CRY_RANGE} (gulls circle 8 to 20 blocks up, so
 * vanilla's 16-block attenuation would lose most of them). The flock layer, the soft murmur of many gulls, plays only
 * with at least {@link #FLOCK_MIN} gulls within {@link #FLOCK_RANGE} blocks of the listener, louder with more of them.
 */
public final class SeagullVoiceRules {

    public static final double CRY_NEAR = 8, CRY_RANGE = 48;
    public static final int FLOCK_MIN = 3;
    public static final double FLOCK_RANGE = 24;
    /** The flock layer's gain with {@link #FLOCK_MIN} gulls, and with {@link #FLOCK_FULL} or more. */
    public static final double FLOCK_LOW = 0.4;
    public static final int FLOCK_FULL = 8;
    /** Ticks between two cries of gulls within {@link #FLOCK_RANGE} of each other (a flock cries one at a time). */
    public static final int CRY_GAP_TICKS = 160;

    private SeagullVoiceRules() {
    }

    /** A cry's gain at {@code distance} blocks from its gull. */
    public static double cry(double distance) {
        if (distance <= CRY_NEAR) return 1;
        if (distance >= CRY_RANGE) return 0;
        return 1 - (distance - CRY_NEAR) / (CRY_RANGE - CRY_NEAR);
    }

    /** The flock layer's gain for {@code gulls} calling gulls within {@link #FLOCK_RANGE}. */
    public static double flock(int gulls) {
        if (gulls < FLOCK_MIN) return 0;
        if (gulls >= FLOCK_FULL) return 1;
        return FLOCK_LOW + (1 - FLOCK_LOW) * (gulls - FLOCK_MIN) / (double) (FLOCK_FULL - FLOCK_MIN);
    }
}
