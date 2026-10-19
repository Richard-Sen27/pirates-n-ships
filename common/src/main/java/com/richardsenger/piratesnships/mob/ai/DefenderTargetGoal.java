package com.richardsenger.piratesnships.mob.ai;

import com.richardsenger.piratesnships.mob.HostilityRules;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.mob.sailor.SailorDefence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * An armed sailor's target goal (MOB5): every 10 ticks without a target it picks the nearest entity it
 * {@link HostilityRules#defends defends} against within {@code mobs.sailors.defend_range}: whoever hurt one of the people
 * around it a moment ago (it then holds a grudge against that one, {@link Sailor#holdGrudge}), or a villager-hunting
 * monster. Its own attacker it turns on through the grudge ({@code Sailor#takeGrudge}). An unarmed sailor never uses it.
 */
public class DefenderTargetGoal extends TargetGoal {

    private static final int SCAN_INTERVAL = 10;

    private final Sailor sailor;
    private @Nullable LivingEntity found;
    private boolean foundAttacker;
    private int cooldown;

    public DefenderTargetGoal(Sailor sailor) {
        super(sailor, false);
        this.sailor = sailor;
        setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!sailor.isArmed() || mob.getTarget() != null) return false;
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = reducedTickDelay(SCAN_INTERVAL);
        scan();
        return found != null;
    }

    private void scan() {
        found = null;
        List<LivingEntity> attackers = SailorDefence.attackersOf(SailorDefence.people(sailor));
        double r = SailorDefence.range(sailor);
        List<LivingEntity> candidates = new ArrayList<>(attackers);
        AABB box = mob.getBoundingBox().inflate(r, r / 2, r);
        // the villager-hunting monsters; for a village watchman (MOB7) also the hostile pirates
        candidates.addAll(mob.level().getEntitiesOfClass(LivingEntity.class, box, e -> SailorDefence.hunter(sailor, e)));
        double bestSq = Double.MAX_VALUE;
        for (LivingEntity e : candidates) {
            if (e == mob || !e.isAlive()) continue;
            double d = mob.distanceToSqr(e);
            if (d >= bestSq || !mob.canAttack(e)) continue;
            HostilityRules.Provocation why = SailorDefence.provocation(sailor, e, attackers, 1.0);
            if (!SailorDefence.defends(sailor, e, why)) continue;
            found = e;
            foundAttacker = why.attackedPeople();
            bestSq = d;
        }
    }

    @Override
    public void start() {
        if (found != null && foundAttacker) sailor.holdGrudge(found);
        mob.setTarget(found);
        DuelistDebug.report(mob, "target", "acquired (defends)", found, "");
        super.start();
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive() && sailor.keepsTarget(t);
    }

    @Override
    protected double getFollowDistance() {
        return SailorDefence.range(sailor) * SailorDefence.KEEP_RANGE_FACTOR;
    }
}
