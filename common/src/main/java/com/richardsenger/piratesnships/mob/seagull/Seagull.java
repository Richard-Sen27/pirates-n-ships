package com.richardsenger.piratesnships.mob.seagull;

import com.richardsenger.piratesnships.mob.MobConfig;
import com.richardsenger.piratesnships.mob.entity.Shark;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.Salmon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The seagull (MOB8, docs/design.md "Real seagulls"): a GeckoLib bird (rig in {@code art/README.md}, "Seagulls
 * (MOB8)") that flocks over a port, a ship at sea or a wreck by day ({@link SeagullAnchor}, circles from
 * {@link FlockRules}), perches on the tops {@link SeagullPerches} finds, follows a ship for up to
 * {@code follow_ship_blocks}, dives for fish, rests on the water now and then, flees players within
 * {@link #FLEE_RANGE} and flying projectiles, roosts quietly at dusk and sits out or leaves a storm. It flies on its
 * own steering ({@link #travel}), not on a path navigation: its targets always lie above the heightmap, so it never
 * flies into a building. Server-authoritative: the client gets a pose byte, the juvenile flag, a quiet flag and two
 * counters (calls and pecks) that it turns into animations and the cry ({@link #CLIENT_CRY}).
 */
public class Seagull extends PathfinderMob implements GeoEntity, FlyingAnimal {

    public enum State { CIRCLE, APPROACH, PERCHED, DIVE, SWIM, FLEE, LEAVE }

    /** Synced pose: what the body animation shows. */
    public static final byte POSE_FLAP = 0, POSE_GLIDE = 1, POSE_PERCH = 2, POSE_SWIM = 3;

    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(Seagull.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_JUVENILE = SynchedEntityData.defineId(Seagull.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_QUIET = SynchedEntityData.defineId(Seagull.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_CALLS = SynchedEntityData.defineId(Seagull.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PECKS = SynchedEntityData.defineId(Seagull.class, EntityDataSerializers.INT);

    public static final String CONTROLLER_BODY = "body";
    public static final String CONTROLLER_ACTION = "action";
    public static final String ANIM_FLY = "fly", ANIM_GLIDE = "glide", ANIM_PERCH = "perch", ANIM_PECK = "peck", ANIM_CALL = "call";
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop(ANIM_FLY);
    private static final RawAnimation GLIDE = RawAnimation.begin().thenLoop(ANIM_GLIDE);
    private static final RawAnimation PERCH = RawAnimation.begin().thenLoop(ANIM_PERCH);
    private static final RawAnimation PECK = RawAnimation.begin().thenPlay(ANIM_PECK);
    private static final RawAnimation CALL = RawAnimation.begin().thenPlay(ANIM_CALL);

    /** Chance a new gull is a brown-speckled juvenile. */
    public static final double JUVENILE_CHANCE = 0.2;
    /** Blocks within which a player makes a gull fly off. */
    public static final double FLEE_RANGE = 3;
    /** Blocks within which a flying projectile makes a gull fly off. */
    public static final double PROJECTILE_RANGE = 6;
    /** Blocks around its home a gull looks for fish and land perches. */
    public static final int SEARCH_RANGE = 20;
    /** Steering: how much of the difference to the wanted velocity is taken each tick. */
    private static final double STEER = 0.08;
    private static final double DIVE_SPEED = 0.6;
    /** A gull leaving is gone once no player is within this many blocks (or after {@link #LEAVE_TICKS}). */
    private static final double LEAVE_GONE = 48;
    private static final int LEAVE_TICKS = 600;
    /** Blocks a ship's home may move in one tick to count as followed (a sailing ship does well under one). */
    private static final double SHIP_JUMP = 4;

    /** Client hook: plays a gull's cry (set by the client's init; the server never calls it). */
    public static Consumer<Seagull> CLIENT_CRY = g -> { };

    /** Test hook: the cries the server let gulls make, newest last (bounded). */
    public record Cry(UUID gull, Vec3 at, long gameTime) {
    }

    private static final List<Cry> CRIES = Collections.synchronizedList(new ArrayList<>());
    private static final int CRIES_KEPT = 64;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    private State state = State.CIRCLE;
    private @Nullable SeagullAnchor anchor;
    private @Nullable SeagullPerches.Perch perch;
    private @Nullable Vec3 target;
    private @Nullable Entity prey;
    private int stateTicks;
    private int stateLength;
    private int callIn = 200;
    private int flapTicks;
    private double followed;
    private @Nullable Vec3 lastShipHome;
    private boolean roosting;
    private int calls, pecks;
    private long lastCry = Long.MIN_VALUE / 2;

    public Seagull(EntityType<? extends Seagull> type, Level level) {
        super(type, level);
        setNoGravity(true);
        // the brain sets the pitch from the flight; vanilla's look control would level it every tick
        this.lookControl = new LookControl(this) {
            @Override
            protected boolean resetXRotOnTick() {
                return false;
            }
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_POSE, POSE_GLIDE);
        builder.define(DATA_JUVENILE, false);
        builder.define(DATA_QUIET, false);
        builder.define(DATA_CALLS, 0);
        builder.define(DATA_PECKS, 0);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType,
                                                  @Nullable SpawnGroupData data) {
        entityData.set(DATA_JUVENILE, random.nextDouble() < JUVENILE_CHANCE);
        callIn = SeagullTime.callInterval(SeagullConfig.CALL_INTERVAL_SECONDS.get(), random.nextDouble(), false);
        return super.finalizeSpawn(level, difficulty, spawnType, data);
    }

    // --- the gull's own numbers -------------------------------------------------------------------------------

    /** A uniform value of this gull, from its UUID: its circle's radius, height, phase and direction. */
    public double personal() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return (bits >>> 11) * 0x1.0p-53;
    }

    public State state() {
        return state;
    }

    public @Nullable SeagullAnchor anchor() {
        return anchor;
    }

    public @Nullable SeagullPerches.Perch perch() {
        return perch;
    }

    public boolean isJuvenile() {
        return entityData.get(DATA_JUVENILE);
    }

    public void setJuvenile(boolean juvenile) {
        entityData.set(DATA_JUVENILE, juvenile);
    }

    public byte pose() {
        return entityData.get(DATA_POSE);
    }

    /** Roosting or sitting out the weather: no cries, no flock layer. */
    public boolean isQuiet() {
        return entityData.get(DATA_QUIET);
    }

    /** Blocks the gull followed its ship so far. */
    public double followed() {
        return followed;
    }

    @Override
    public boolean isFlying() {
        byte p = pose();
        return p == POSE_FLAP || p == POSE_GLIDE;
    }

    /** Joins {@code a}: circles its home from now on. */
    public void setAnchor(SeagullAnchor a) {
        anchor = a;
        followed = 0;
        lastShipHome = null;
    }

    /** Lands on {@code p} now (tests, and the brain). */
    public void approach(SeagullPerches.Perch p) {
        perch = p;
        enter(State.APPROACH, 400);
    }

    // --- the brain ----------------------------------------------------------------------------------------------

    private void enter(State s, int length) {
        state = s;
        stateTicks = 0;
        stateLength = length;
        if (s != State.APPROACH && s != State.PERCHED) perch = null;
        if (s != State.DIVE) prey = null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (anchor == null) setAnchor(SeagullAnchor.free(position().subtract(0, FlockRules.MIN_ALTITUDE, 0)));
        refreshShipHome(level);
        long dayTime = level.getDayTime();
        SeagullTime.Phase phase = SeagullTime.phase(dayTime);
        boolean storm = SeagullTime.storm(level.getThunderLevel(1f));
        boolean active = phase == SeagullTime.Phase.DAY && !storm;
        stateTicks++;

        if (state != State.LEAVE && state != State.FLEE && threatened(level)) {
            perch = null;
            enter(State.FLEE, 40);
        }
        if (!active && state != State.LEAVE) {
            if (!roosting) {
                roosting = true;
                // a storm sends half the flying gulls away; the rest, and every gull at dusk, look for a perch
                if (storm && state != State.PERCHED && random.nextBoolean()) enter(State.LEAVE, LEAVE_TICKS);
            }
            if ((state == State.CIRCLE || state == State.SWIM || state == State.DIVE) && tickCount % 20 == 0) findPerch(level, true);
        } else if (active && roosting) {
            roosting = false;
            if (state == State.PERCHED) stateLength = stateTicks + PerchRules.perchTicks(random.nextDouble());
        }
        entityData.set(DATA_QUIET, roosting);

        switch (state) {
            case CIRCLE -> circle(level, active);
            case APPROACH -> approachTick(level);
            case PERCHED -> perchedTick(level, active);
            case DIVE -> diveTick(level);
            case SWIM -> swimTick(level, active);
            case FLEE -> fleeTick(level);
            case LEAVE -> leaveTick(level);
        }
        if (active) callTick(level);
        updatePose();
    }

    /** Ships move: their gulls' home goes along, and the distance followed adds up. */
    private void refreshShipHome(ServerLevel level) {
        if (anchor == null || anchor.kind() != SeagullAnchor.Kind.SHIP || anchor.ship() == null) return;
        ShipBody ship = SableShips.byId(level, anchor.ship());
        if (ship == null || ship.isRemoved()) {
            setAnchor(SeagullAnchor.free(anchor.home()));
            return;
        }
        Vec3 home = SeagullAnchors.shipHome(ship);
        // a jump of more than SHIP_JUMP blocks in a tick is the ship's bounds settling or a teleport, not sailing
        double step = lastShipHome == null ? 0 : Math.hypot(home.x - lastShipHome.x, home.z - lastShipHome.z);
        if (step <= SHIP_JUMP) followed += step;
        lastShipHome = home;
        anchor = anchor.withHome(home);
        int limit = SeagullConfig.FOLLOW_SHIP_BLOCKS.get();
        if (followed > limit && state != State.LEAVE) {
            perch = null;
            enter(State.LEAVE, LEAVE_TICKS);
        }
    }

    private @Nullable ShipBody ship(ServerLevel level) {
        return anchor == null || anchor.ship() == null ? null : SableShips.byId(level, anchor.ship());
    }

    /** A player within {@link #FLEE_RANGE} (not a spectator) or a flying projectile within {@link #PROJECTILE_RANGE}. */
    private boolean threatened(ServerLevel level) {
        if (tickCount % 5 != 0) return false;
        Player p = level.getNearestPlayer(this, FLEE_RANGE);
        if (p != null && !p.isSpectator()) return true;
        for (Projectile proj : level.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(PROJECTILE_RANGE))) {
            if (proj.getDeltaMovement().lengthSqr() > 0.25) return true;
        }
        return false;
    }

    private void circle(ServerLevel level, boolean active) {
        Vec3 home = homeForFlight(level);
        double[] c = FlockRules.circle(personal(), level.getGameTime());
        target = safe(level, home.add(c[0], c[1], c[2]));
        if (!active) return;
        if (stateLength == 0) stateLength = 400 + random.nextInt(800);
        if (stateTicks % 40 == 0 && lookForFish(level)) return;
        if (stateTicks < stateLength) return;
        double roll = random.nextDouble();
        if (roll < 0.6) {
            if (!findPerch(level, false)) enter(State.CIRCLE, 0);
        } else if (roll < 0.75 && overWater(level, home)) {
            target = home;
            enter(State.SWIM, 100 + random.nextInt(200));
        } else {
            enter(State.CIRCLE, 0);
        }
    }

    /** The home to fly around: a sailing ship's gulls trail behind it. */
    private Vec3 homeForFlight(ServerLevel level) {
        Vec3 home = anchor == null ? position() : anchor.home();
        ShipBody ship = ship(level);
        if (ship != null) {
            var v = ship.linearVelocity();
            double[] t = FlockRules.trail(v.x / 20, v.z / 20);
            home = home.add(t[0], 0, t[1]);
        }
        return home;
    }

    private double homeSpeed(ServerLevel level) {
        ShipBody ship = ship(level);
        if (ship == null) return 0;
        var v = ship.linearVelocity();
        return Math.hypot(v.x, v.z) / 20;
    }

    /** {@code p}, raised to clear the ground and roofs below it. */
    private Vec3 safe(ServerLevel level, Vec3 p) {
        int x = Mth.floor(p.x), z = Mth.floor(p.z);
        if (!level.hasChunk(x >> 4, z >> 4)) return p;
        double ground = SeagullPerches.height(level, Heightmap.Types.MOTION_BLOCKING, x, z);
        return new Vec3(p.x, FlockRules.safeHeight(p.y, ground), p.z);
    }

    private boolean overWater(ServerLevel level, Vec3 home) {
        BlockPos p = BlockPos.containing(home.x, home.y - 0.5, home.z);
        return level.getFluidState(p).is(FluidTags.WATER) && level.getBlockState(p.above()).isAir();
    }

    /** Looks for a perch (a slow ship's tops for a ship's gulls, else land around home) and flies to it. */
    private boolean findPerch(ServerLevel level, boolean roost) {
        SeagullPerches.Perch p = null;
        java.util.Set<BlockPos> taken = new java.util.HashSet<>();
        for (Seagull other : level.getEntitiesOfClass(Seagull.class, getBoundingBox().inflate(SEARCH_RANGE * 2), g -> g != this)) {
            if (other.perch != null) taken.add(other.perch.pos());
        }
        ShipBody ship = ship(level);
        if (ship != null) p = SeagullPerches.onShip(ship, random, taken);
        if (p == null) {
            Vec3 home = anchor == null ? position() : anchor.home();
            p = SeagullPerches.onLand(level, home, SEARCH_RANGE, home.y, random, taken);
        }
        if (p == null) {
            if (roost) enter(State.LEAVE, LEAVE_TICKS);
            return false;
        }
        approach(p);
        return true;
    }

    private void approachTick(ServerLevel level) {
        if (perch == null || stateTicks > stateLength || !SeagullPerches.holds(level, perch)) {
            enter(State.CIRCLE, 0);
            return;
        }
        Vec3 feet = perch.feet();
        double flat = Math.hypot(feet.x - getX(), feet.z - getZ());
        // come in from above: over the perch first (high while far, a block and a bit above it close by), then
        // straight down, so the bird never brushes the perch's sides
        double over = flat > 3 ? Math.max(feet.y + 3, Math.min(getY(), feet.y + 6)) : feet.y + 1.2;
        target = flat > 0.3 ? new Vec3(feet.x, over, feet.z) : feet;
        if (flat < 0.35 && Math.abs(getY() - feet.y) < 0.4) {
            setPos(feet.x, feet.y, feet.z);
            setDeltaMovement(Vec3.ZERO);
            enter(State.PERCHED, PerchRules.perchTicks(random.nextDouble()));
        }
    }

    private void perchedTick(ServerLevel level, boolean active) {
        if (perch == null || (stateTicks % 10 == 0 && !SeagullPerches.holds(level, perch))) {
            takeOff();
            return;
        }
        Vec3 feet = perch.feet();
        setPos(feet.x, feet.y, feet.z);
        setDeltaMovement(Vec3.ZERO);
        if (active && random.nextInt(160) == 0) peck();
        if (random.nextInt(100) == 0) yHeadRot = getYRot() + (random.nextFloat() - 0.5f) * 80f;
        if (active && stateTicks > stateLength) takeOff();
    }

    private void takeOff() {
        perch = null;
        setDeltaMovement(new Vec3((random.nextDouble() - 0.5) * 0.2, 0.3, (random.nextDouble() - 0.5) * 0.2));
        enter(State.CIRCLE, 0);
    }

    /** A fish item or a cod or salmon near the surface within reach of home: dives for it. */
    private boolean lookForFish(ServerLevel level) {
        Vec3 home = anchor == null ? position() : anchor.home();
        AABB box = new AABB(home, home).inflate(SEARCH_RANGE, 24, SEARCH_RANGE);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(ItemTags.FISHES))) {
            if (openSky(level, item.position())) {
                enter(State.DIVE, 200);
                prey = item;
                return true;
            }
        }
        for (AbstractFish fish : level.getEntitiesOfClass(AbstractFish.class, box, f -> f instanceof Cod || f instanceof Salmon)) {
            if (openSky(level, fish.position().add(0, 1.5, 0))) {
                enter(State.DIVE, 200);
                prey = fish;
                return true;
            }
        }
        return false;
    }

    /** Nothing but water and air above {@code p}. */
    private static boolean openSky(ServerLevel level, Vec3 p) {
        int x = Mth.floor(p.x), z = Mth.floor(p.z);
        return SeagullPerches.height(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) <= Mth.floor(p.y) + 1
                || SeagullPerches.height(level, Heightmap.Types.OCEAN_FLOOR, x, z) <= Mth.floor(p.y) + 1;
    }

    private void diveTick(ServerLevel level) {
        if (prey == null || !prey.isAlive() || stateTicks > stateLength) {
            enter(State.CIRCLE, 0);
            return;
        }
        target = prey.position().add(0, 0.2, 0);
        if (distanceToSqr(prey) < 1.5) {
            if (prey instanceof ItemEntity item) {
                item.getItem().shrink(1);
                if (item.getItem().isEmpty()) item.discard();
            } else {
                prey.discard();
            }
            peck();
            setDeltaMovement(getDeltaMovement().add(0, 0.3, 0));
            enter(State.CIRCLE, 0);
        }
    }

    private void swimTick(ServerLevel level, boolean active) {
        double surface = waterSurface(level);
        if (Double.isNaN(surface)) {
            if (target != null && stateTicks < 200) return; // still flying down to the water
            enter(State.CIRCLE, 0);
            return;
        }
        target = null;
        setPos(getX(), Mth.lerp(0.3, getY(), surface - 0.15), getZ());
        setDeltaMovement(getDeltaMovement().multiply(0.8, 0, 0.8));
        if (active && stateTicks > stateLength) takeOff();
        if (!active && !roosting) takeOff();
    }

    /** The fluid surface of the water the gull is on (within a block below or at its feet), or NaN. */
    public double waterSurface(ServerLevel level) {
        for (int dy = 0; dy >= -1; dy--) {
            BlockPos p = BlockPos.containing(getX(), getY() + dy, getZ());
            if (level.getFluidState(p).is(FluidTags.WATER) && !level.getFluidState(p.above()).is(FluidTags.WATER)) {
                return p.getY() + level.getFluidState(p).getHeight(level, p);
            }
        }
        return Double.NaN;
    }

    private void fleeTick(ServerLevel level) {
        Player p = level.getNearestPlayer(this, 12);
        Vec3 away = p == null ? getLookAngle() : position().subtract(p.position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1e-4) away = new Vec3(1, 0, 0);
        target = safe(level, position().add(away.normalize().scale(10)).add(0, 6, 0));
        if (stateTicks > stateLength) enter(State.CIRCLE, 0);
    }

    private void leaveTick(ServerLevel level) {
        Vec3 home = anchor == null ? position() : anchor.home();
        Vec3 away = position().subtract(home).multiply(1, 0, 1);
        if (away.lengthSqr() < 1e-4) away = new Vec3(1, 0, 0);
        target = position().add(away.normalize().scale(16)).add(0, 2, 0);
        target = new Vec3(target.x, Math.min(target.y, home.y + 40), target.z);
        if (stateTicks > LEAVE_TICKS || level.getNearestPlayer(this, LEAVE_GONE) == null) discard();
    }

    // --- calls and pecks ----------------------------------------------------------------------------------------

    private void callTick(ServerLevel level) {
        if (--callIn > 0) return;
        long now = level.getGameTime();
        // AUD3's lesson: gulls get tiresome fast. A flock lets out one cry at a time, at least a gap apart
        for (Seagull other : level.getEntitiesOfClass(Seagull.class, getBoundingBox().inflate(SeagullVoiceRules.FLOCK_RANGE), g -> g != this)) {
            if (now - other.lastCry < SeagullVoiceRules.CRY_GAP_TICKS) {
                callIn = 20 + random.nextInt(SeagullVoiceRules.CRY_GAP_TICKS);
                return;
            }
        }
        callIn = SeagullTime.callInterval(SeagullConfig.CALL_INTERVAL_SECONDS.get(), random.nextDouble(), level.isRaining());
        cry();
    }

    /** Cries now: the client plays the call and the animation; the server notes it (test hook). */
    public void cry() {
        lastCry = level().getGameTime();
        entityData.set(DATA_CALLS, entityData.get(DATA_CALLS) + 1);
        synchronized (CRIES) {
            CRIES.add(new Cry(getUUID(), position(), level().getGameTime()));
            if (CRIES.size() > CRIES_KEPT) CRIES.remove(0);
        }
    }

    public void peck() {
        entityData.set(DATA_PECKS, entityData.get(DATA_PECKS) + 1);
    }

    /** The cries gulls made on the server, oldest first (tests). */
    public static List<Cry> cries() {
        synchronized (CRIES) {
            return List.copyOf(CRIES);
        }
    }

    public static void forgetCries() {
        CRIES.clear();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide) return;
        if (DATA_CALLS.equals(key) && entityData.get(DATA_CALLS) != calls) {
            boolean first = calls == 0 && tickCount < 2;
            calls = entityData.get(DATA_CALLS);
            if (!first) {
                triggerAnim(CONTROLLER_ACTION, ANIM_CALL);
                CLIENT_CRY.accept(this);
            }
        } else if (DATA_PECKS.equals(key) && entityData.get(DATA_PECKS) != pecks) {
            boolean first = pecks == 0 && tickCount < 2;
            pecks = entityData.get(DATA_PECKS);
            if (!first) triggerAnim(CONTROLLER_ACTION, ANIM_PECK);
        }
    }

    // --- flight -------------------------------------------------------------------------------------------------

    private void updatePose() {
        byte pose;
        if (state == State.PERCHED) pose = POSE_PERCH;
        else if (state == State.SWIM && target == null) pose = POSE_SWIM;
        else {
            if (flapTicks > 0) flapTicks--;
            else if (random.nextInt(120) == 0) flapTicks = 20 + random.nextInt(30);
            Vec3 v = getDeltaMovement();
            boolean climbing = v.y > 0.03, slow = v.horizontalDistance() < 0.15;
            pose = flapTicks > 0 || climbing || slow || state == State.FLEE || state == State.APPROACH ? POSE_FLAP : POSE_GLIDE;
        }
        entityData.set(DATA_POSE, pose);
    }

    @Override
    public void travel(Vec3 input) {
        if (!isEffectiveAi() || level().isClientSide) {
            super.travel(input);
            return;
        }
        if (state == State.PERCHED || (state == State.SWIM && target == null)) {
            return; // held in place by the brain
        }
        Vec3 v = getDeltaMovement();
        if (target != null) {
            Vec3 to = target.subtract(position());
            double dist = to.length();
            double speed = state == State.DIVE ? DIVE_SPEED
                    : state == State.APPROACH ? Math.min(FlockRules.GLIDE_SPEED, Math.max(0.08, dist * 0.25))
                    : FlockRules.speed(level() instanceof ServerLevel sl ? homeSpeed(sl) : 0);
            if (state == State.SWIM && dist < 1.0) {
                setPos(getX(), target.y - 0.15, getZ());
                setDeltaMovement(Vec3.ZERO);
                target = null;
                return;
            }
            Vec3 wanted = dist < 1e-6 ? Vec3.ZERO : to.scale(Math.min(speed, dist) / dist);
            double steer = state == State.APPROACH || state == State.DIVE ? 0.25 : STEER;
            v = v.add(wanted.subtract(v).scale(steer));
        } else {
            v = v.scale(0.9);
        }
        if (horizontalCollision) v = v.add(0, 0.15, 0);
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        if (v.horizontalDistanceSqr() > 1e-4) {
            float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90f;
            setYRot(Mth.approachDegrees(getYRot(), yaw, 12f));
            yBodyRot = getYRot();
            yHeadRot = getYRot();
        }
        float pitch = (float) (-Mth.atan2(v.y, Math.max(0.05, v.horizontalDistance())) * Mth.RAD_TO_DEG);
        setXRot(Mth.approachDegrees(getXRot(), Mth.clamp(pitch, -50f, 50f), 6f));
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                yBodyRot = getYRot();
                if (isFlying()) yHeadRot = getYRot();
            }
        };
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // a shark only reaches a gull that sits on the water
        if (source.getEntity() instanceof Shark && !sitsOnWater()) return false;
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) {
            perch = null;
            enter(State.FLEE, 60);
        }
        return hurt;
    }

    /** Whether the gull sits on the water (a shark may take it). */
    public boolean sitsOnWater() {
        return state == State.SWIM && target == null;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (MobConfig.DROPS.get() && random.nextDouble() < SeagullConfig.FEATHER_CHANCE.get()) spawnAtLocation(Items.FEATHER);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null; // the cries are played on the client from the call counter
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SeagullSounds.CALL.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SeagullSounds.CALL.get();
    }

    @Override
    public float getVoicePitch() {
        return 1.25f + random.nextFloat() * 0.15f;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6f;
    }

    @Override
    public void checkDespawn() {
        if (!SeagullConfig.ENABLED.get()) {
            discard();
            return;
        }
        super.checkDespawn();
    }

    @Override
    public boolean removeWhenFarAway(double distanceSq) {
        return true;
    }

    // --- animation ----------------------------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, CONTROLLER_BODY, 6, s -> switch (pose()) {
            case POSE_FLAP -> s.setAndContinue(FLY);
            case POSE_PERCH, POSE_SWIM -> s.setAndContinue(PERCH);
            default -> s.setAndContinue(GLIDE);
        }));
        controllers.add(new AnimationController<>(this, CONTROLLER_ACTION, 2, s -> PlayState.STOP)
                .triggerableAnim(ANIM_PECK, PECK).triggerableAnim(ANIM_CALL, CALL));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // --- persistence --------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("juvenile", isJuvenile());
        if (anchor != null) tag.put("anchor", anchor.save());
        tag.putDouble("followed", followed);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setJuvenile(tag.getBoolean("juvenile"));
        anchor = tag.contains("anchor") ? SeagullAnchor.load(tag.getCompound("anchor")) : null;
        followed = tag.getDouble("followed");
        setNoGravity(true);
    }
}
