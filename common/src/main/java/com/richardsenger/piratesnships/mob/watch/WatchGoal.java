package com.richardsenger.piratesnships.mob.watch;

import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.mob.village.VillageResident;
import com.richardsenger.piratesnships.mob.watch.WatchPosts.Post;
import com.richardsenger.piratesnships.mob.watch.WatchRoute.Stop;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A watchman's day and night (MOB7, MOB7b). Runs whenever he has no target (a fight takes over through the armed
 * sailor's weapon goals, which come first; the round resumes at the stop it had reached once the fight is over).
 *
 * <ul>
 *   <li><b>Day</b> (outside {@code patrol_from}..{@code patrol_until}), MOB7b: {@link WatchDuty} says whether he stands
 *       at one of the village's posts beside the way this shift (facing the street or the square) or walks the round at
 *       a stroll ({@code day_round_speed}), stopping {@code day_pause_ticks} at each free post near the way (a square's,
 *       the dock head's); the lantern goes back.</li>
 *   <li><b>Night</b>: the lantern in the off hand ({@code mobs.village_watch.lantern}); the watch walks the round in
 *       pairs: the even slot of a pair leads along the stops of {@link WatchRoute#withLamps} (waypoints, pausing
 *       {@link #LAMP_PAUSE} ticks at each lamp post near the way, lamps found anew each night), the odd slot follows a
 *       couple of blocks behind its leader; with the leader gone or far away it walks the round itself. Without a round
 *       (a watchman placed by command outside a village) he keeps his post.</li>
 *   <li><b>Making way</b> (MOB7b): standing or pausing, he steps aside ({@link StepAside}) for a player or villager
 *       within {@code yield_distance} in front of him, stays there {@code yield_ticks} (longer while someone still
 *       stands on his place) and goes back; walking, he keeps to the right of someone coming towards him.</li>
 * </ul>
 */
public class WatchGoal extends Goal {

    /** Between the armed sailor's weapon goals (2, 3) and the idle ones (6..8). */
    public static final int PRIORITY = 5;
    public static final double SPEED = 0.7;
    public static final int LAMP_PAUSE = 60;
    /** Ticks without reaching the next stop after which it is skipped (a blocked street). */
    public static final int STUCK_TICKS = 400;
    /** MOB7b: a free post within this many blocks of a waypoint is a stop of the day round. */
    public static final double DAY_PAUSE_RADIUS = 12.0;
    private static final int LOOKUP_INTERVAL = 100;
    private static final double POST_REACH = 1.2;
    private static final double STOP_REACH = 1.8;
    private static final double LAMP_REACH = 2.6;
    private static final double FOLLOW_GAP = 3.0;
    private static final double FOLLOW_MAX = 24.0;
    private static final int YIELD_CHECK = 5;
    private static final double PASSING_RANGE = 3.0;
    private static final int SIDESTEP_TICKS = 20;
    /** Nearer than this a watchman walks straight to his cell instead of by path. */
    private static final double CLOSE = 2.0;
    /** The floor of the walked way (the streets' crown, its steps, the footpaths): where a watchman does not step aside to. */
    private static final Set<Block> WAY_FLOORS = Set.of(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE,
            Blocks.COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.ANDESITE_SLAB, Blocks.COBBLESTONE_STAIRS,
            Blocks.MOSSY_COBBLESTONE_STAIRS, Blocks.ANDESITE_STAIRS, Blocks.STONE_BRICK_STAIRS, Blocks.DIRT_PATH, Blocks.GRAVEL);

    private final Sailor watchman;
    private WatchRegistry.@Nullable Located slot;
    private int lookupIn;
    private @Nullable List<Stop> stops;
    private long stopsNight = Long.MIN_VALUE;
    private int index;
    private int paused;
    private int stuck;
    private int repath;
    // MOB7b: the day round
    private @Nullable List<Stop> dayStops;
    private final Map<BlockPos, Post> pausePosts = new HashMap<>();
    private long dayShift = Long.MIN_VALUE;
    private int dayIndex;
    private int dayPaused;
    private int dayStuck;
    private boolean walkingByDay;
    // MOB7b: making way
    private boolean standingStill;
    private int yieldCheckIn;
    private int yieldLeft;
    private @Nullable BlockPos yieldTo;
    private @Nullable BlockPos yieldFrom;
    private int sidestepLeft;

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
        dayStuck = 0;
        yieldLeft = 0;
        sidestepLeft = 0;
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
        if (yieldLeft > 0) {
            yieldTick(level);
            return;
        }
        standingStill = false;
        if (!night) {
            stops = null;
            day(level, at, dayTime);
        } else {
            dayStops = null;
            walkingByDay = false;
            Sailor leader = leader(level, at);
            if (leader != null) {
                follow(leader);
            } else {
                long nightNo = Math.floorDiv(dayTime - WatchConfig.PATROL_FROM.get(), 24000L);
                if (stops == null || stopsNight != nightNo) {
                    stops = WatchRoute.withLamps(at.entry().route(), Watch.lamps(level, at.entry().route()), WatchRoute.LAMP_RADIUS);
                    stopsNight = nightNo;
                    if (index >= stops.size()) index = 0;
                }
                walk(stops);
            }
        }
        if (standingStill && yieldCheckIn-- <= 0) {
            yieldCheckIn = YIELD_CHECK;
            makeWay(level);
        }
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

    // ------------------------------------------------------------------ the day

    private void day(ServerLevel level, WatchRegistry.Located at, long dayTime) {
        WatchRegistry.Entry e = at.entry();
        List<Post> posts = e.dayPosts();
        boolean rounds = WatchConfig.DAY_ROUNDS.get();
        List<Integer> living = WatchRegistry.get(level.getServer()).livingSlots(at.port());
        int n = living.size(), rank = WatchDuty.rank(living, at.slot());
        if (rank < 0) {
            n = 1;
            rank = 0;
        }
        long shift = WatchDuty.shift(dayTime, WatchConfig.DAY_SHIFT_TICKS.get());
        int post = WatchDuty.dayPost(rank, n, posts.size(), shift, rounds);
        if (post == WatchDuty.WALK && e.route().isEmpty()) {
            dayStops = null;
            walkingByDay = false;
            keepPost(new Post(e.post(), e.facing()));
            return;
        }
        if (post != WatchDuty.WALK) {
            dayStops = null;
            walkingByDay = false;
            keepPost(posts.get(post));
            return;
        }
        if (dayStops == null || dayShift != shift) {
            Set<Integer> manned = new HashSet<>();
            for (int r = 0; r < n; r++) {
                int p = WatchDuty.dayPost(r, n, posts.size(), shift, rounds);
                if (p != WatchDuty.WALK) manned.add(p);
            }
            pausePosts.clear();
            List<BlockPos> free = new ArrayList<>();
            for (int i = 0; i < posts.size(); i++) {
                if (manned.contains(i)) continue;
                pausePosts.put(posts.get(i).pos(), posts.get(i));
                free.add(posts.get(i).pos());
            }
            boolean fresh = dayStops == null || !walkingByDay;
            dayStops = WatchRoute.withLamps(e.route(), free, DAY_PAUSE_RADIUS);
            dayShift = shift;
            if (fresh) {
                dayIndex = WatchDuty.startIndex(rank, n, dayStops.size());
                dayPaused = 0;
            } else if (dayIndex >= dayStops.size()) {
                dayIndex = 0;
            }
        }
        walkingByDay = true;
        walkDay(dayStops);
    }

    private void keepPost(Post post) {
        if (horizontal(post.pos()) > POST_REACH) {
            moveTo(post.pos(), SPEED);
            return;
        }
        standStill(post.facing());
    }

    private void standStill(Direction facing) {
        watchman.getNavigation().stop();
        float yaw = facing.toYRot();
        watchman.setYRot(yaw);
        watchman.setYBodyRot(yaw);
        watchman.setYHeadRot(yaw);
        standingStill = true;
    }

    /** The day round: waypoints and free posts, pausing at the posts. */
    private void walkDay(List<Stop> round) {
        if (round.isEmpty()) return;
        Stop stop = round.get(dayIndex);
        Post post = stop.lamp() ? pausePosts.get(stop.pos()) : null;
        double reach = post != null ? POST_REACH : STOP_REACH;
        if (horizontal(stop.pos()) <= reach && Math.abs(watchman.getY() - stop.pos().getY()) <= 4) {
            dayStuck = 0;
            if (post != null && dayPaused < WatchConfig.DAY_PAUSE_TICKS.get()) {
                dayPaused++;
                standStill(post.facing());
                return;
            }
            dayPaused = 0;
            dayIndex = WatchRoute.next(dayIndex, round.size());
            repath = 0;
            return;
        }
        if (++dayStuck > STUCK_TICKS) {
            dayStuck = 0;
            dayIndex = WatchRoute.next(dayIndex, round.size());
            return;
        }
        double speed = WatchConfig.DAY_ROUND_SPEED.get();
        if (!keepRight(stop.pos(), speed)) moveTo(stop.pos(), speed);
    }

    // ------------------------------------------------------------------ the night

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
                standingStill = true;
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
        BlockPos target = stop.lamp() ? stop.pos().below() : stop.pos();
        if (!keepRight(target, SPEED)) moveTo(target, SPEED);
    }

    private void moveTo(BlockPos p, double speed) {
        if (horizontal(p) < CLOSE && Math.abs(watchman.getY() - p.getY()) < 0.6) {
            // the navigation counts a path's end within a block as reached: the last step goes straight
            watchman.getNavigation().stop();
            watchman.getMoveControl().setWantedPosition(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, speed);
            return;
        }
        if (repath-- <= 0 || watchman.getNavigation().isDone()) {
            repath = 20;
            watchman.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, speed);
        }
    }

    // ------------------------------------------------------------------ making way

    /** A player or villager within {@code range} in front of him, or null. */
    private @Nullable LivingEntity passer(ServerLevel level, double range, float yaw) {
        if (range <= 0) return null;
        AABB box = watchman.getBoundingBox().inflate(range, 1.0, range);
        LivingEntity best = null;
        double bestD = range;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, WatchGoal::makesWay)) {
            if (e == watchman) continue;
            double d = Math.hypot(e.getX() - watchman.getX(), e.getZ() - watchman.getZ());
            if (d <= bestD && StepAside.inFront(watchman.getX(), watchman.getZ(), yaw, e.getX(), e.getZ())) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    /** The people a watchman makes way for: players (not spectators) and villagers. */
    private static boolean makesWay(Entity e) {
        if (!e.isAlive()) return false;
        if (e instanceof Player p) return !p.isSpectator();
        return e instanceof VillageResident || e instanceof AbstractVillager;
    }

    /** Standing still: a passer in front of him sends him aside. */
    private void makeWay(ServerLevel level) {
        LivingEntity p = passer(level, WatchConfig.YIELD_DISTANCE.get(), watchman.getYRot());
        if (p == null || WatchConfig.YIELD_TICKS.get() <= 0) return;
        BlockPos at = watchman.blockPosition();
        Direction facing = Direction.fromYRot(watchman.getYRot());
        Optional<BlockPos> aside = StepAside.choose(at, facing, p.getX(), p.getZ(), c -> standable(level, c), c -> way(level, c));
        if (aside.isEmpty()) return;
        yieldFrom = at;
        yieldTo = aside.get();
        yieldLeft = WatchConfig.YIELD_TICKS.get();
        repath = 0;
    }

    private void yieldTick(ServerLevel level) {
        BlockPos to = yieldTo;
        if (to == null) {
            yieldLeft = 0;
            return;
        }
        if (horizontal(to) > 0.45) {
            moveTo(to, SPEED);
        } else {
            watchman.getNavigation().stop();
        }
        if (--yieldLeft <= 0 && yieldFrom != null) {
            double range = Math.max(WatchConfig.YIELD_DISTANCE.get(), 0.75);
            AABB place = new AABB(yieldFrom).inflate(range, 1.0, range);
            if (!level.getEntitiesOfClass(LivingEntity.class, place, WatchGoal::makesWay).isEmpty()) {
                yieldLeft = YIELD_CHECK * 4; // someone still stands on his place
            } else {
                yieldTo = null;
                yieldFrom = null;
                repath = 0;
                yieldCheckIn = YIELD_CHECK * 2;
            }
        }
    }

    /**
     * Walking towards {@code target}: with someone coming the other way within {@link #PASSING_RANGE}, a few steps to
     * the right of the way instead. True while he steps over.
     */
    private boolean keepRight(BlockPos target, double speed) {
        if (sidestepLeft > 0) {
            sidestepLeft--;
            return !watchman.getNavigation().isDone();
        }
        Vec3 dir = new Vec3(target.getX() + 0.5 - watchman.getX(), 0, target.getZ() + 0.5 - watchman.getZ());
        if (dir.lengthSqr() < 4.0) return false;
        dir = dir.normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        ServerLevel level = (ServerLevel) watchman.level();
        if ((watchman.tickCount & 7) != 0) return false;
        LivingEntity p = passer(level, PASSING_RANGE, yaw);
        if (p == null) return false;
        // the right of a walker heading (dx, dz) is (-dz, dx)
        BlockPos right = BlockPos.containing(watchman.getX() + dir.x * 2 - dir.z * 1.5, watchman.getY(),
                watchman.getZ() + dir.z * 2 + dir.x * 1.5);
        if (!standable(level, right)) return false;
        watchman.getNavigation().moveTo(right.getX() + 0.5, right.getY(), right.getZ() + 0.5, speed);
        sidestepLeft = SIDESTEP_TICKS;
        repath = 0;
        return true;
    }

    /** Ground under {@code c}, room for a man in it, no water and no door. */
    static boolean standable(ServerLevel level, BlockPos c) {
        BlockPos below = c.below();
        BlockState floor = level.getBlockState(below);
        if (floor.getCollisionShape(level, below).isEmpty() || !floor.getFluidState().isEmpty()) return false;
        for (BlockPos p : List.of(c, c.above())) {
            BlockState s = level.getBlockState(p);
            if (!s.getCollisionShape(level, p).isEmpty() || !s.getFluidState().isEmpty()) return false;
            Block b = s.getBlock();
            if (b instanceof DoorBlock || b instanceof FenceGateBlock || b instanceof TrapDoorBlock) return false;
        }
        return true;
    }

    /** Whether {@code c} is a cell of the walked way (its floor is a street's crown or a footpath). */
    static boolean way(ServerLevel level, BlockPos c) {
        return WAY_FLOORS.contains(level.getBlockState(c.below()).getBlock());
    }

    private double horizontal(BlockPos p) {
        double dx = p.getX() + 0.5 - watchman.getX(), dz = p.getZ() + 0.5 - watchman.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The index of the stop the round has reached (tests). */
    public int index() {
        return index;
    }

    /** Whether he walks the day round now (tests). */
    public boolean walkingByDay() {
        return walkingByDay;
    }

    /** Whether he is stepping aside for someone now (tests). */
    public boolean makingWay() {
        return yieldLeft > 0;
    }
}
