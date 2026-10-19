package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.mob.village.VillageRoutine.Activity;
import com.richardsenger.piratesnships.mob.village.VillageRoutine.Step;

/**
 * What a villager holds while at a step of its day (LIFE1's lantern, LIFE4's rod and bottle), pure: the goal puts it
 * in the main hand when the villager arrives and takes it away when the step ends.
 */
public final class ResidentTools {

    /**
     * A held item: {@link #NONE}, the lamplighter's lantern, the fisherman's rod, the old salt's bottle of rum; STR11 the
     * smith's hammer and the clerk's ledger.
     */
    public enum Tool { NONE, LANTERN, FISHING_ROD, RUM, HAMMER, LEDGER }

    private ResidentTools() {
    }

    /** What {@code role} holds at {@code step}. */
    public static Tool at(VillageRole role, Step step) {
        if (step.activity() == Activity.LAMP_ROUND) return Tool.LANTERN;
        if (role == VillageRole.FISHERMAN && step.activity() == Activity.WORK && step.station() == 1) return Tool.FISHING_ROD;
        if (role == VillageRole.OLD_SALT && step.activity() == Activity.SIT) return Tool.RUM;
        // STR11: the smith hammers at the anvil (station 0); the clerk keeps his ledger at the desk
        if (role == VillageRole.SMITH && step.activity() == Activity.WORK && step.station() == 0) return Tool.HAMMER;
        if (role == VillageRole.CLERK && step.activity() == Activity.SIT) return Tool.LEDGER;
        return Tool.NONE;
    }
}
