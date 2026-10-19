package com.richardsenger.piratesnships.mob.village;

import net.minecraft.core.BlockPos;

/**
 * Which of its role's painted looks a villager wears (LIFE4, docs/design.md §10.1 "Villager looks and more roles"),
 * pure: chosen once from the resident's placement seed (its slot and the position of its first station), so the same
 * village always gets the same faces and two residents of one role usually differ. Saved on the villager and synced
 * ({@code VillageResident#look}); the sheet is {@link VillagerOutfit#texture(int)}.
 */
public final class VillagerLooks {

    private VillagerLooks() {
    }

    /** The look of the resident of slot {@code slot} whose first station is {@code home}, 0..LOOKS-1. */
    public static int choose(String slot, BlockPos home) {
        long h = slot.hashCode() * 0x9E3779B97F4A7C15L ^ home.asLong();
        h = (h ^ (h >>> 31)) * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (int) Long.remainderUnsigned(h, VillagerOutfit.LOOKS);
    }

    /** The look of {@code plan}'s resident with {@code mobs.villagers.looks} on or off (off: everyone wears look 0). */
    public static int choose(ResidentPlan plan, boolean looks) {
        return looks ? choose(plan.slot(), plan.home().pos()) : 0;
    }

    /** {@code look} clamped to a painted one (an out-of-range or negative look is 0). */
    public static int valid(int look) {
        return look < 0 || look >= VillagerOutfit.LOOKS ? 0 : look;
    }
}
