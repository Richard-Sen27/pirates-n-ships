package com.richardsenger.piratesnships.mob.ai;

/**
 * A mob that fights with {@link MusketeerGoal}: the navy soldier, the pirate musketeer (MOB4) and a sailor with a musket
 * (MOB5). It keeps the musket's state (loaded, reloading, shots left) and fires it through {@code FirearmService}; the
 * goal aims, fires, shoves and moves. {@link Duelist#keepsTarget} says whether it keeps fighting its target.
 */
public interface Musketeer extends Duelist {

    /** Musket in hand, loaded (reload done), a shot left, firearms enabled. */
    boolean musketReady();

    /** Pulls the trigger (the caller aimed). */
    void fireMusket();

    /** The goal keeps the musket on a target this tick (or stopped doing so). */
    void setMusketAiming(boolean aiming);

    /** The goal just shoved with the musket butt. */
    void musketShoved();
}
