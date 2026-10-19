package com.richardsenger.piratesnships.mob.ai;

import com.richardsenger.piratesnships.mob.MusketRules;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.function.Supplier;

/**
 * MOB4: a pirate pistoleer's shot ({@link MusketRules#decidePistol}). With a loaded pistol and the target in sight
 * between {@code mobs.pirate.kinds.pistol_min_range} and {@code pistol_range} it stands, aims for
 * {@code mobs.musket_aim_ticks} and fires; the pistoleer reloads on its own timer. Otherwise this goal does not run and
 * the duelist goal (lower priority, same flags) fights with the cutlass.
 */
public class PistoleerGoal extends Goal {

    /** A mob that carries a pistol beside its blade. */
    public interface Pistoleer {
        boolean keepsTarget(LivingEntity target);

        /** A loaded pistol at hand, firearms enabled. */
        boolean pistolReady();

        /** Pulls the trigger after {@code aimedTicks} of aim. */
        void firePistol(int aimedTicks);

        /** The goal keeps the pistol on a target this tick (or stopped doing so). */
        void setPistolAiming(boolean aiming);
    }

    private final PathfinderMob mob;
    private final Pistoleer pistoleer;
    private final Supplier<MusketRules.PistolParams> params;
    private int aimed;

    public <T extends PathfinderMob & Pistoleer> PistoleerGoal(T mob, Supplier<MusketRules.PistolParams> params) {
        this.mob = mob;
        this.pistoleer = mob;
        this.params = params;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private MusketRules.PistolDecision decide() {
        LivingEntity t = mob.getTarget();
        if (t == null || !t.isAlive() || !pistoleer.keepsTarget(t)) return MusketRules.PistolDecision.CUTLASS;
        return MusketRules.decidePistol(mob.distanceTo(t), mob.getSensing().hasLineOfSight(t), pistoleer.pistolReady(), aimed, params.get());
    }

    @Override
    public boolean canUse() {
        return decide().aim();
    }

    @Override
    public boolean canContinueToUse() {
        return decide().aim();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        aimed = 0;
        mob.getNavigation().stop();
    }

    @Override
    public void stop() {
        aimed = 0;
        pistoleer.setPistolAiming(false);
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null) return;
        MusketRules.PistolDecision d = decide();
        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(target, 30f, 30f);
        if (!d.aim()) {
            pistoleer.setPistolAiming(false);
            aimed = 0;
            return;
        }
        MobAim.face(mob, target);
        pistoleer.setPistolAiming(true);
        if (d.fire()) {
            pistoleer.firePistol(aimed);
            aimed = 0;
        } else {
            aimed++;
        }
    }
}
