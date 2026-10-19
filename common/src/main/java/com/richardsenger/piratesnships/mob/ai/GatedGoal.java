package com.richardsenger.piratesnships.mob.ai;

import net.minecraft.world.entity.ai.goal.Goal;

import java.util.function.BooleanSupplier;

/**
 * A goal that runs only while {@code gate} holds (MOB4: a pirate's goals are registered in its constructor, before its
 * kind is rolled, so each weapon's goal waits for the kind that carries the weapon). Delegates everything else.
 */
public class GatedGoal extends Goal {

    private final Goal goal;
    private final BooleanSupplier gate;

    public GatedGoal(Goal goal, BooleanSupplier gate) {
        this.goal = goal;
        this.gate = gate;
        setFlags(goal.getFlags());
    }

    public Goal goal() {
        return goal;
    }

    @Override
    public boolean canUse() {
        return gate.getAsBoolean() && goal.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return gate.getAsBoolean() && goal.canContinueToUse();
    }

    @Override
    public boolean isInterruptable() {
        return goal.isInterruptable();
    }

    @Override
    public void start() {
        goal.start();
    }

    @Override
    public void stop() {
        goal.stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return goal.requiresUpdateEveryTick();
    }

    @Override
    public void tick() {
        goal.tick();
    }
}
