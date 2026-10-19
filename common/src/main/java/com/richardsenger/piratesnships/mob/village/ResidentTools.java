package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.mob.village.VillageRoutine.Activity;
import com.richardsenger.piratesnships.mob.village.VillageRoutine.Step;

/**
 * What a villager holds while at a step of its day (LIFE1's lantern, LIFE4's rod and bottle), pure: the goal puts it
 * in the main hand when the villager arrives and takes it away when the step ends.
 */
public final class ResidentTools {

    /** A held item: {@link #NONE}, the lamplighter's lantern, the fisherman's rod, the old salt's bottle of rum. */
    public enum Tool { NONE, LANTERN, FISHING_ROD, RUM }

    private ResidentTools() {
    }

    /** What {@code role} holds at {@code step}. */
    public static Tool at(VillageRole role, Step step) {
        if (step.activity() == Activity.LAMP_ROUND) return Tool.LANTERN;
        if (role == VillageRole.FISHERMAN && step.activity() == Activity.WORK && step.station() == 1) return Tool.FISHING_ROD;
        if (role == VillageRole.OLD_SALT && step.activity() == Activity.SIT) return Tool.RUM;
        return Tool.NONE;
    }
}
