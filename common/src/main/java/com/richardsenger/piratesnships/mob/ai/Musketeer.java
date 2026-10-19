package com.richardsenger.piratesnships.mob.ai;

import net.minecraft.world.entity.LivingEntity;

/**
 * A mob that fights with {@link MusketeerGoal}: the navy soldier and, since MOB4, the pirate musketeer. It keeps its
 * own reload timer and shot count; the goal aims, fires, shoves and moves.
 */
public interface Musketeer {

    /** Whether it keeps fighting {@code target} (checked every tick by the goal). */
    boolean keepsTarget(LivingEntity target);

    /** Musket in hand, loaded (reload done), a shot left, firearms enabled. */
    boolean musketReady();

    /** Pulls the trigger (the caller aimed). */
    void fireMusket();

    /** The goal keeps the musket on a target this tick (or stopped doing so). */
    void setMusketAiming(boolean aiming);

    /** The goal just shoved with the musket butt. */
    void musketShoved();
}
