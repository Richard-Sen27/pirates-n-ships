package com.richardsenger.piratesnships.mob.watch;

import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.mob.watch.WatchRoute.Stop;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * A watchman's day and night (MOB7). Runs whenever he has no target (a fight takes over through the armed sailor's
 * weapon goals, which come first; the round resumes at the stop it had reached once the fight is over).
 *
 * <ul>
 *   <li><b>Day</b> (outside {@code patrol_from}..{@code patrol_until}): walks to his post and stands there facing the
 *       street; the lantern goes back.</li>
 *   <li><b>Night</b>: the lantern in the off hand ({@code mobs.village_watch.lantern}); the watch walks the round in
 *       pairs: the even slot of a pair leads along the stops of {@link WatchRoute#withLamps} (waypoints, pausing
 *       {@link #LAMP_PAUSE} ticks at each lamp post near the way, lamps found anew each night), the odd slot follows a
 *       couple of blocks behind its leader; with the leader gone or far away it walks the round itself. Without a round
 *       (a watchman placed by command outside a village) he keeps his post.</li>
 * </ul>
 */
public class WatchGoal extends Goal {

    /** Between the armed sailor's weapon goals (2, 3) and the idle ones (6..8). */
    public static final int PRIORITY = 5;
    public static final double SPEED = 0.7;
    public static final int LAMP_PAUSE = 60;
    /** Ticks without reaching the next stop after which it is skipped (a blocked street). */
    public static final int STUCK_TICKS = 400;
    private static final int LOOKUP_INTERVAL = 100;
    private static final double POST_REACH = 1.2;
    private static final double STOP_REACH = 1.8;
    private static final double LAMP_REACH = 2.6;
    private static final double FOLLOW_GAP = 3.0;
    private static final double FOLLOW_MAX = 24.0;

    private final Sailor watchman;
    private WatchRegistry.@Nullable Located slot;
    private int lookupIn;
    private @Nullable List<Stop> stops;
    private long stopsNight = Long.MIN_VALUE;
    private int index;
    private int paused;
    private int stuck;
    private int repath;

    public WatchGoal(Sailor watchman) {
        this.watchman = watchman;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!WatchConfig.enabled() || watchman.getTarget() != null || !(watchman.level() instanceof ServerLevel)) return false;
        return located() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        repath = 0;
        stuck = 0;
    }

    @Override
    public void stop() {
        watchman.getNavigation().stop();
    }

    /** His registry slot, looked up every {@link #LOOKUP_INTERVAL} ticks. */
    private WatchRegistry.@Nullable Located located() {
        if (lookupIn-- <= 0) {
            lookupIn = LOOKUP_INTERVAL;
            ServerLevel level = (ServerLevel) watchman.level();
            slot = WatchRegistry.get(level.getServer()).find(watchman.getUUID());
        }
        return slot;
    }

    /** Whether the watch walks its round now. */
    public static boolean night(long dayTime) {
        return WatchRoute.patrolling(dayTime, WatchConfig.PATROL_FROM.get(), WatchConfig.PATROL_UNTIL.get());
    }

    @Override
    public void tick() {
        WatchRegistry.Located at = slot;
        if (at == null) return;
        ServerLevel level = (ServerLevel) watchman.level();
        long dayTime = level.getDayTime();
        boolean night = night(dayTime) && !at.entry().route().isEmpty();
        lantern(night && WatchConfig.LANTERN.get());
        if (!night) {
            stops = null;
            keepPost(at.entry());
            return;
        }
        Sailor leader = leader(level, at);
        if (leader != null) {
            follow(leader);
            return;
        }
        long nightNo = Math.floorDiv(dayTime - WatchConfig.PATROL_FROM.get(), 24000L);
        if (stops == null || stopsNight != nightNo) {
            stops = WatchRoute.withLamps(at.entry().route(), Watch.lamps(level, at.entry().route()), WatchRoute.LAMP_RADIUS);
            stopsNight = nightNo;
            if (index >= stops.size()) index = 0;
        }
        walk(stops);
    }

    /** The lantern in the off hand, or not (only a lantern is ever taken away). */
    private void lantern(boolean on) {
        ItemStack off = watchman.getItemInHand(InteractionHand.OFF_HAND);
        if (on && off.isEmpty()) {
            watchman.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.LANTERN));
        } else if (!on && off.is(Items.LANTERN)) {
            watchman.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }
    }

    private void keepPost(WatchRegistry.Entry e) {
        BlockPos post = e.post();
        if (horizontal(post) > POST_REACH) {
            moveTo(post);
            return;
        }
        watchman.getNavigation().stop();
        float yaw = e.facing().toYRot();
        watchman.setYRot(yaw);
        watchman.setYBodyRot(yaw);
    }

    /** The odd slot's leader (the even slot of the pair), alive, loaded and near; else null (walk alone). */
    private @Nullable Sailor leader(ServerLevel level, WatchRegistry.Located at) {
        if (at.slot() % 2 == 0) return null;
        return WatchRegistry.get(level.getServer()).get(at.port(), at.slot() - 1)
                .filter(WatchRegistry.Entry::alive)
                .map(e -> level.getEntity(e.id()))
                .filter(en -> en instanceof Sailor s && s.isAlive() && s.distanceTo(watchman) <= FOLLOW_MAX)
                .map(en -> (Sailor) en).orElse(null);
    }

    private void follow(Sailor leader) {
        if (watchman.distanceTo(leader) > FOLLOW_GAP) {
            if (repath-- <= 0 || watchman.getNavigation().isDone()) {
                repath = 10;
                watchman.getNavigation().moveTo(leader, SPEED);
            }
        } else {
            watchman.getNavigation().stop();
            watchman.getLookControl().setLookAt(leader, 30f, 30f);
        }
    }

    private void walk(List<Stop> round) {
        if (round.isEmpty()) return;
        Stop stop = round.get(index);
        double reach = stop.lamp() ? LAMP_REACH : STOP_REACH;
        if (horizontal(stop.pos()) <= reach && Math.abs(watchman.getY() - stop.pos().getY()) <= 4) {
            stuck = 0;
            if (stop.lamp() && paused < LAMP_PAUSE) {
                paused++;
                watchman.getNavigation().stop();
                watchman.getLookControl().setLookAt(stop.pos().getX() + 0.5, stop.pos().getY() + 0.5, stop.pos().getZ() + 0.5);
                return;
            }
            paused = 0;
            index = WatchRoute.next(index, round.size());
            repath = 0;
            return;
        }
        if (++stuck > STUCK_TICKS) {
            stuck = 0;
            index = WatchRoute.next(index, round.size());
            return;
        }
        moveTo(stop.lamp() ? stop.pos().below() : stop.pos());
    }

    private void moveTo(BlockPos p) {
        if (repath-- <= 0 || watchman.getNavigation().isDone()) {
            repath = 20;
            watchman.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, SPEED);
        }
    }

    private double horizontal(BlockPos p) {
        double dx = p.getX() + 0.5 - watchman.getX(), dz = p.getZ() + 0.5 - watchman.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The index of the stop the round has reached (tests). */
    public int index() {
        return index;
    }
}
