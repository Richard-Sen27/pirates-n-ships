package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.combat.cannon.CannonStation.CannonOrder;
import com.richardsenger.piratesnships.core.text.ActionBar;
import com.richardsenger.piratesnships.platform.event.CommonEvents;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import com.richardsenger.piratesnships.station.StationRef;
import com.richardsenger.piratesnships.station.StationState;
import com.richardsenger.piratesnships.station.Stations;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Handling the guns by hand (CAN5, docs/design.md "Handling the guns by hand"): a player holding use on a carriage gun's
 * grip ({@link CannonCarriage#grips}: either side of the front half, the end of the trail) takes hold of it
 * ({@link #take}); while the button stays down the client sends the player's movement input every tick
 * ({@link CannonHandlePayload}) and the level tick moves the gun: its offset in its cell along and across its axis at
 * {@code cannons.handling_speed}, more with each further hand ({@code hand_bonus}, {@code max_hands}; a gunner manning
 * the gun counts as one), and cell by cell once it is more than half a block into a free one ({@link CannonWheels#shift},
 * never into a block or over an open edge). Pushed home against its port, bulwark or railing the breeching is made
 * fast again; a gun on its rope only runs forward to its rope's cell. The hold ends when the client lets go, the player
 * walks more than {@link CannonCarriage#HOLD_REACH} blocks from the carriage, leaves or dies, or the gun is made fast.
 * While holding, the player walks about as slowly as the gun ({@link #SLOW}, a movement speed modifier).
 *
 * <p>The crew: a gunner working an order at a gun that is not run out pushes it home ({@link #crewTick}) at
 * {@code recoil_blocks} per {@code crew_runout_ticks}; the order's time includes that run-out
 * ({@link CannonStation#runOutWait}) and its end stands the gun run out ({@link #crewRunOut}).
 *
 * <p>Holds are kept in memory by player; cleared when a player leaves and when the server stops.
 */
public final class CannonHands {

    /** The movement speed modifier a player holding a gun walks with. */
    static final ResourceLocation SLOW = Constants.id("cannon_handling");
    /** A player's walking speed at movement speed 0.1, in blocks per second. */
    private static final double WALK_SPEED = 4.317;
    /** Ticks between two creaks of the wheels while the gun moves. */
    static final int CREAK_TICKS = 8;

    /** One player's hold on a gun: the gun's master (followed as it moves) and the latest movement input (world frame). */
    static final class Hold {
        final Player player;
        final ServerLevel level;
        BlockPos master;
        double inX;
        double inZ;

        Hold(Player player, ServerLevel level, BlockPos master) {
            this.player = player;
            this.level = level;
            this.master = master;
        }
    }

    private static final Map<UUID, Hold> HOLDS = new HashMap<>();

    private CannonHands() {
    }

    /** Subscribes the level tick and the clean-ups. Called from {@code CannonModule#registerEvents}. */
    static void register() {
        CommonEvents.LEVEL_TICK_END.register(CannonHands::tick);
        CommonEvents.PLAYER_LOGOUT.register(p -> {
            Hold h = HOLDS.remove(p.getUUID());
            if (h != null) unslow(h.player);
        });
        CommonEvents.SERVER_STOPPED.register(server -> HOLDS.clear());
    }

    // ---- the hold ----------------------------------------------------------------------------------------------------

    /**
     * {@code player} takes hold of the gun at {@code pos} (either half). Refused while the gun is made fast ("The gun is
     * lashed": lashed and run out) or handling is off; a player holds one gun at a time.
     */
    public static CannonService.Use take(ServerLevel level, BlockPos pos, Player player) {
        BlockPos master = CannonService.master(level, pos);
        BlockState state = level.getBlockState(master);
        if (!CannonBlock.isMaster(state) || !(level.getBlockEntity(master) instanceof CannonBlockEntity be)) {
            return CannonService.Use.of(CannonService.Outcome.NOT_A_CANNON);
        }
        if (!CannonConfig.ENABLED.get()) return CannonService.Use.of(CannonService.Outcome.DISABLED);
        if (!CannonConfig.HANDLING.get()) return CannonService.Use.of(CannonService.Outcome.HANDLING_OFF);
        if (CannonWheels.madeFast(level, master, state.getValue(CannonBlock.FACING), be)) {
            return CannonService.Use.of(CannonService.Outcome.HELD_FAST);
        }
        Hold previous = HOLDS.put(player.getUUID(), new Hold(player, level, master.immutable()));
        if (previous != null && previous.player != player) unslow(previous.player);
        return CannonService.Use.of(CannonService.Outcome.HOLDING);
    }

    /**
     * The movement input of {@code player} holding a gun: {@code x}, {@code z} in the world frame, at most 1 long (the
     * client's walk direction). Ignored unless the player holds a gun.
     */
    public static void input(Player player, double x, double z) {
        Hold h = HOLDS.get(player.getUUID());
        if (h == null) return; // the hold follows the gun from cell to cell
        double len = Math.sqrt(x * x + z * z);
        if (!Double.isFinite(len)) return;
        if (len > 1.0) {
            x /= len;
            z /= len;
        }
        h.inX = x;
        h.inZ = z;
    }

    /** {@code player} lets go (the client's release of the use button). True when it held a gun. */
    public static boolean release(Player player) {
        Hold h = HOLDS.remove(player.getUUID());
        if (h == null) return false;
        unslow(h.player);
        return true;
    }

    /** The master of the gun {@code player} holds, or null. */
    public static @Nullable BlockPos holding(Player player) {
        Hold h = HOLDS.get(player.getUUID());
        return h == null ? null : h.master;
    }

    /** Whether anyone holds the gun with its master at {@code master}. */
    static boolean held(BlockPos master) {
        for (Hold h : HOLDS.values()) if (h.master.equals(master)) return true;
        return false;
    }

    // ---- the level tick ----------------------------------------------------------------------------------------------

    static void tick(ServerLevel level) {
        if (HOLDS.isEmpty()) return;
        Map<BlockPos, List<Hold>> guns = new LinkedHashMap<>();
        for (Map.Entry<UUID, Hold> e : new ArrayList<>(HOLDS.entrySet())) {
            Hold h = e.getValue();
            if (h.level != level) continue;
            if (!valid(h)) {
                end(e.getKey(), h);
                continue;
            }
            guns.computeIfAbsent(h.master, k -> new ArrayList<>()).add(h);
        }
        guns.forEach((master, hands) -> move(level, master, hands));
    }

    private static boolean valid(Hold h) {
        if (!CannonConfig.ENABLED.get() || !CannonConfig.HANDLING.get()) return false;
        if (h.player.isRemoved() || !h.player.isAlive() || h.player.level() != h.level) return false;
        BlockState state = h.level.getBlockState(h.master);
        if (!CannonBlock.isMaster(state)) return false;
        return distance(h.level, h.master, state.getValue(CannonBlock.FACING), h.player.position()) <= CannonCarriage.HOLD_REACH;
    }

    /** The distance from the world point {@code at} to the gun's carriage (both cells, plot frame on a ship). */
    static double distance(ServerLevel level, BlockPos master, Direction facing, Vec3 at) {
        ShipBody ship = SableShips.containing(level, master);
        Vec3 p = ship == null ? at : ship.toPlot(at);
        BlockPos rear = CannonRules.rearOf(master, facing);
        return CannonCarriage.distanceToCells(p.x, p.y, p.z, master.getX(), master.getY(), master.getZ(),
                rear.getX(), rear.getY(), rear.getZ());
    }

    private static void move(ServerLevel level, BlockPos master, List<Hold> hands) {
        BlockState state = level.getBlockState(master);
        if (!(level.getBlockEntity(master) instanceof CannonBlockEntity be)) return;
        Direction facing = state.getValue(CannonBlock.FACING);
        Direction right = facing.getClockWise();
        ShipBody ship = SableShips.containing(level, master);
        if (CannonWheels.madeFast(level, master, facing, be)) {
            for (Hold h : hands) end(h.player.getUUID(), h);
            return;
        }
        double inAlong = 0;
        double inSide = 0;
        for (Hold h : hands) {
            Vec3 in = new Vec3(h.inX, 0, h.inZ);
            if (ship != null) in = CannonService.rotateInverse(ship.orientation(), in);
            inAlong += in.x * facing.getStepX() + in.z * facing.getStepZ();
            inSide += in.x * right.getStepX() + in.z * right.getStepZ();
        }
        int count = hands.size() + (ship != null && Stations.isManned(new StationRef(ship.id(), master)) ? 1 : 0);
        double speed = CannonCarriage.handlingSpeed(CannonConfig.HANDLING_SPEED.get(), CannonConfig.HAND_BONUS.get(), count,
                CannonConfig.MAX_HANDS.get());
        for (Hold h : hands) slow(h.player, speed, inAlong, inSide);
        double[] push = CannonCarriage.push(inAlong, inSide, speed);
        if (push[0] == 0.0 && push[1] == 0.0) return;
        boolean tethered = be.roped() && !be.isRunOut();
        CannonCarriage.Move m = CannonCarriage.move(be.along(), be.side(), push[0], push[1],
                CannonWheels.room(level, master, facing), tethered, CannonConfig.RUNOUT_TOLERANCE.get());
        boolean moved = m.commitAlong() != 0 || m.commitSide() != 0 || m.along() != be.along() || m.side() != be.side();
        if (!moved) return;
        if (!tethered && !m.arrived()) be.setSlipped(true); // a gun moved freely is off its breeching
        BlockPos at = master;
        if (m.commitAlong() != 0 || m.commitSide() != 0) {
            Direction d = m.commitAlong() > 0 ? facing : m.commitAlong() < 0 ? facing.getOpposite()
                    : m.commitSide() > 0 ? right : right.getOpposite();
            BlockPos moved2 = CannonWheels.shift(level, master, d);
            if (moved2 == null) return;
            at = moved2;
            for (Hold h : hands) h.master = moved2;
        }
        if (!(level.getBlockEntity(at) instanceof CannonBlockEntity gun)) return;
        gun.setOffset(m.along(), m.side());
        creak(level, at);
        if (m.arrived()) {
            arrive(level, at, facing, gun);
            for (Hold h : hands) ActionBar.show(h.player, CannonService.Use.of(CannonService.Outcome.RUN_OUT).message());
            if (CannonWheels.madeFast(level, at, facing, gun)) for (Hold h : hands) end(h.player.getUUID(), h);
        }
    }

    /** The gun stands home: against a bulwark, port or railing its breeching is made fast again. */
    private static void arrive(ServerLevel level, BlockPos master, Direction facing, CannonBlockEntity be) {
        if (!CannonWheels.breeching(level, master, facing) || !be.slipped()) return;
        be.setSlipped(false);
        Vec3 at = CannonService.worldPoint(level, master, Vec3.atCenterOf(master));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
    }

    private static void creak(ServerLevel level, BlockPos master) {
        if (level.getGameTime() % CREAK_TICKS != 0) return;
        Vec3 at = CannonService.worldPoint(level, master, Vec3.atCenterOf(master));
        level.playSound(null, at.x, at.y, at.z, CannonContent.WHEELS.get(), SoundSource.BLOCKS, 0.7f,
                0.6f + level.getRandom().nextFloat() * 0.2f);
    }

    private static void end(UUID id, Hold h) {
        HOLDS.remove(id, h);
        unslow(h.player);
    }

    /** Slows the holder to about the gun's pace in the direction pushed, with some slack to keep up. */
    private static void slow(Player player, double speed, double inAlong, double inSide) {
        double a = Math.abs(inAlong);
        double s = Math.abs(inSide);
        double share = a + s == 0 ? 1.0 : (a + CannonCarriage.SIDEWAYS_SHARE * s) / (a + s);
        double factor = Math.max(0.05, Math.min(1.0, 1.3 * speed * share / WALK_SPEED));
        AttributeInstance attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr != null) {
            attr.addOrUpdateTransientModifier(new AttributeModifier(SLOW, factor - 1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void unslow(Player player) {
        AttributeInstance attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr != null) attr.removeModifier(SLOW);
    }

    // ---- the crew ----------------------------------------------------------------------------------------------------

    /**
     * The master's tick: a gunner working an order (loading or firing) at a gun that is not run out pushes it home, as
     * a hand would, at {@code recoil_blocks} per {@code crew_runout_ticks}.
     */
    static void crewTick(ServerLevel level, BlockPos master, CannonBlockEntity be) {
        if (be.along() == 0.0 && be.side() == 0.0) return;
        if (held(master)) return;
        ShipBody ship = SableShips.containing(level, master);
        if (ship == null) return;
        StationRef ref = new StationRef(ship.id(), master);
        StationState<Object> st = Stations.state(ref);
        if (st == null || !(st.order() instanceof CannonOrder order) || order == CannonOrder.FIRE_AT_WILL) return;
        if (!Stations.isWorking(level, ref)) return;
        int ticks = Math.max(1, CannonConfig.CREW_RUNOUT_TICKS.get());
        double step = Math.max(CannonConfig.RECOIL_BLOCKS.get(), CannonConfig.RUNOUT_TOLERANCE.get()) / ticks;
        double[] next = CannonCarriage.crewStep(be.along(), be.side(), step);
        be.setOffset(next[0], next[1]);
        creak(level, master);
        if (next[0] == 0.0 && next[1] == 0.0) {
            arrive(level, master, level.getBlockState(master).getValue(CannonBlock.FACING), be);
        }
    }

    /** The end of a crew's order: its gun stands run out (and made fast against its port). */
    static void crewRunOut(ServerLevel level, BlockPos master) {
        BlockState state = level.getBlockState(master);
        if (!CannonBlock.isMaster(state) || !(level.getBlockEntity(master) instanceof CannonBlockEntity be)) return;
        if (be.along() == 0.0 && be.side() == 0.0) return;
        be.runOutNow();
        arrive(level, master, state.getValue(CannonBlock.FACING), be);
    }

    /** The crew's extra ticks for running the gun at {@code master} out first: none when it stands run out. */
    static int crewRunOutTicks(ServerLevel level, BlockPos master) {
        if (!CannonConfig.HANDLING.get() || !(level.getBlockEntity(master) instanceof CannonBlockEntity be) || be.isRunOut()) {
            return 0;
        }
        return CannonConfig.CREW_RUNOUT_TICKS.get();
    }
}
