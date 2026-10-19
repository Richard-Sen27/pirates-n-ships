package com.richardsenger.piratesnships.mob.watch;

import com.richardsenger.piratesnships.mob.MobConfig;
import com.richardsenger.piratesnships.mob.MobFaction;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.mob.entity.SeafarerMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.Level;

/**
 * The watchman's role (MOB7): a plain {@link Sailor} with the entity tag {@link #TAG} (saved by vanilla with the
 * entity), armed by {@link Watch} and dressed in {@code SailorLooks.WATCH}. The tag makes the difference in three places:
 * {@code SailorDefence} gives him {@code mobs.village_watch.defend_range} and lets him hunt hostile pirates
 * ({@link #huntsPirate}); {@link #onJoin} gives him the {@link WatchGoal}; {@code Sailor#remove} reports his loss to
 * {@link Watch}. Hired, he becomes an ordinary armed crew member in the watch's coat (the tag stays with the discarded
 * sailor).
 */
public final class Watchman {

    public static final String TAG = "pirates_n_ships.watchman";

    private Watchman() {
    }

    /** {@code e} is a watchman. */
    public static boolean is(Entity e) {
        return e instanceof Sailor && e.getTags().contains(TAG);
    }

    /**
     * Whether watchman {@code self} takes on {@code e} as one of the village's enemies besides the villager-hunting
     * monsters: a pirate (any pirate mob, the raiders landed by a raid included) while pirates are hostile
     * ({@code mobs.pirates_hostile}) and its kind is not peaceful. Never for a sailor that is no watchman.
     */
    public static boolean huntsPirate(Sailor self, LivingEntity e) {
        if (!is(self) || !(e instanceof SeafarerMob m) || m.faction() != MobFaction.PIRATE) return false;
        return MobConfig.PIRATES_HOSTILE.get() && !MobConfig.isPeaceful(m.kind());
    }

    /** {@code ENTITY_JOIN_LEVEL}: gives a watchman his watch goal. Never cancels the join. */
    public static boolean onJoin(Entity entity, Level level) {
        if (!level.isClientSide() && entity instanceof Sailor s && is(s)) arm(s);
        return false;
    }

    /** Adds the {@link WatchGoal} to {@code s} unless it has it already; returns whether it was added. */
    public static boolean arm(Sailor s) {
        for (WrappedGoal g : s.goalSelector.getAvailableGoals()) {
            if (g.getGoal() instanceof WatchGoal) return false;
        }
        s.goalSelector.addGoal(WatchGoal.PRIORITY, new WatchGoal(s));
        return true;
    }
}
