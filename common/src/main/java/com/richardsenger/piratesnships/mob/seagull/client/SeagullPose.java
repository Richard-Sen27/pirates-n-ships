package com.richardsenger.piratesnships.mob.seagull.client;

/**
 * The seagull's code-driven pitch (MOB8), pure. Input is Minecraft's pitch (the entity's x rotation, degrees,
 * positive = nose down); output is the {@code root} bone's x rotation in GeckoLib bone space (radians). GeckoLib's
 * bones are mirrored against vanilla's (art/README.md, "GeckoLib bone rotations in code", rule 1), so the pitch is
 * negated once, here: a diving gull's bill goes below its tail ({@code SeagullRigTest} proves it with the real
 * transforms). Perched or on the water the body stays level.
 */
public final class SeagullPose {

    /** Largest body pitch in flight, degrees. */
    public static final float BODY_LIMIT = 50f;
    /** Largest head turn against the body while perched, degrees. */
    public static final float HEAD_LIMIT = 60f;

    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);

    private SeagullPose() {
    }

    /** {@code root}'s x rotation (radians, bone space) for a Minecraft pitch. */
    public static float rootRotX(float pitchDeg, boolean flying) {
        if (!flying) return 0f;
        return -Math.max(-BODY_LIMIT, Math.min(BODY_LIMIT, pitchDeg)) * DEG_TO_RAD;
    }
}
