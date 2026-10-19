package com.richardsenger.piratesnships.mob.client;

import net.minecraft.util.Mth;

/**
 * MOB4: the pistoleer's aim. The pistol arm (the off arm, left for the right-handed pistoleer) is raised straight
 * forward and the wrist tips the pistol level along it; the look's pitch and turn are added to the arm like the
 * musket aim's ({@code SeafarerModel}). Angles in the rig's animation-file convention (negative x swings an arm
 * forward), converted to GeckoLib code rotations here (x and y negated, art/README.md "GeckoLib bone rotations in code",
 * rule 1). Proven by {@code PirateRigTest#thePistolAimHoldsThePistolLevelAndForward}.
 */
public final class PistolArmPose {

    /** The arm's x in file degrees: straight forward. */
    public static final float ARM_X = -90f;
    /** The wrist's x in file degrees: tips the pistol from along the arm to level. */
    public static final float HAND_X = 90f;

    private PistolArmPose() {
    }

    /** The arm's code rotation x, with {@code EntityModelData}'s (already flipped) head pitch in degrees. */
    public static float armRotX(float modelDataHeadPitchDeg) {
        return (-ARM_X + modelDataHeadPitchDeg) * Mth.DEG_TO_RAD;
    }

    /** The arm's code rotation y, with {@code EntityModelData}'s (already flipped) net head yaw in degrees. */
    public static float armRotY(float modelDataNetHeadYawDeg) {
        return modelDataNetHeadYawDeg * Mth.DEG_TO_RAD;
    }

    /** The wrist's code rotation x. */
    public static float handRotX() {
        return -HAND_X * Mth.DEG_TO_RAD;
    }
}
