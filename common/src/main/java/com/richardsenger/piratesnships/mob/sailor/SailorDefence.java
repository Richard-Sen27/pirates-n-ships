package com.richardsenger.piratesnships.mob.sailor;

import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.mob.HostilityRules;
import com.richardsenger.piratesnships.mob.MobConfig;
import com.richardsenger.piratesnships.mob.MobFaction;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.mob.entity.SeafarerMob;
import com.richardsenger.piratesnships.mob.monsters.MonsterTargets;
import com.richardsenger.piratesnships.mob.watch.WatchConfig;
import com.richardsenger.piratesnships.mob.watch.Watchman;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * The world side of {@link HostilityRules#defends} (MOB5): what an armed sailor knows about another entity. Its people
 * are the civilians (sailors, villagers, harbor masters) and crew members within {@code mobs.sailors.defend_range}; who
 * hurt one of them a moment ago is read from vanilla's last-attacker memory (kept about 100 ticks), and the sailor that
 * takes such an attacker on holds a grudge of {@code mobs.grudge_ticks} against it ({@link Sailor#holdGrudge}).
 */
public final class SailorDefence {

    /** A target is kept up to this factor of the defend range (it may step back a little while fighting). */
    public static final double KEEP_RANGE_FACTOR = 1.5;

    private SailorDefence() {
    }

    public static double range() {
        return SailorConfig.DEFEND_RANGE.get();
    }

    /** {@code sailor}'s defend range: a village watchman's is {@code mobs.village_watch.defend_range} (MOB7). */
    public static double range(Sailor sailor) {
        return Watchman.is(sailor) ? WatchConfig.DEFEND_RANGE.get() : range();
    }

    /**
     * Whether {@code e} is one of the enemies {@code sailor} takes on in range unprovoked: a villager-hunting monster,
     * and for a village watchman also a hostile pirate ({@link Watchman#huntsPirate}, MOB7).
     */
    public static boolean hunter(Sailor sailor, LivingEntity e) {
        return e.getType().is(MonsterTargets.HUNTS_NPCS) || Watchman.huntsPirate(sailor, e);
    }

    /** {@code e} is one of the people an armed sailor defends. */
    public static boolean isProtege(LivingEntity e) {
        return e instanceof CrewMember || e instanceof SeafarerMob m && m.faction() == MobFaction.CIVILIAN;
    }

    /** The people within the defend range of {@code sailor}, itself excluded. */
    public static List<LivingEntity> people(Sailor sailor) {
        double r = range(sailor);
        AABB box = sailor.getBoundingBox().inflate(r, r / 2, r);
        return sailor.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sailor && e.isAlive() && isProtege(e) && sailor.distanceToSqr(e) <= r * r);
    }

    /** Whoever hurt one of {@code people} within {@code mobs.grudge_ticks} (and vanilla still remembers). */
    public static List<LivingEntity> attackersOf(List<LivingEntity> people) {
        List<LivingEntity> out = new ArrayList<>();
        int window = MobConfig.GRUDGE_TICKS.get();
        for (LivingEntity p : people) {
            LivingEntity a = p.getLastHurtByMob();
            if (a != null && a.isAlive() && p.tickCount - p.getLastHurtByMobTimestamp() < window && !out.contains(a)) out.add(a);
        }
        return out;
    }

    /** What {@code sailor} knows about {@code e}, with {@code e} counted in range within {@code factor} × the range. */
    public static HostilityRules.Provocation provocation(Sailor sailor, LivingEntity e, List<LivingEntity> attackers, double factor) {
        double r = range(sailor) * factor;
        return new HostilityRules.Provocation(sailor.hasGrudge(e), attackers.contains(e), hunter(sailor, e),
                sailor.distanceToSqr(e) <= r * r);
    }

    /** Whether {@code sailor} fights {@code e} by the rules. */
    public static boolean defends(Sailor sailor, LivingEntity e, HostilityRules.Provocation why) {
        return HostilityRules.defends(MobFaction.CIVILIAN, sailor.describe(e), why, SailorConfig.DEFEND_PLAYERS.get());
    }

    /** Whether {@code sailor} keeps fighting its target {@code e} (checked every tick). */
    public static boolean keeps(Sailor sailor, LivingEntity e) {
        // a grudge or a hunter in (a little more than) range; an attacker of its people was turned into a grudge on picking
        return defends(sailor, e, provocation(sailor, e, List.of(), KEEP_RANGE_FACTOR));
    }
}
