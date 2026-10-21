package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.hazards.waves.SeaState;
import com.richardsenger.piratesnships.hazards.waves.SeaStates;
import com.richardsenger.piratesnships.platform.event.CommonEvents;
import com.richardsenger.piratesnships.ship.decor.railing.BulwarkPortBlock;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import com.richardsenger.piratesnships.station.StationRef;
import com.richardsenger.piratesnships.station.Stations;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Gun port lids and the guns behind them (CAN4a, docs/design.md "Guns on wheels"). A lid shut over a carriage gun
 * ({@link BulwarkPortBlock#SHUT}) holds the gun in: it cannot fire ("The gun port is closed") and is drawn run in;
 * opened, it stands where it stood (CAN5: no gun runs out by itself any more).
 *
 * <p>The crew: when the sea state of a level becomes {@link SeaState#STORM} ({@code cannons.ports_close_in_storm}), every
 * gun port of every ship there is shut once; nothing keeps them shut. The captain's order ({@link #toggle}, the
 * whistle's "Gun ports"), a hand on the lid, a gun crew's "Fire!" at its own port and the gunnery engaging
 * ({@link #openShip}) open them in any weather (the human, 2026-10-20: "there shouldn't be any blockade, it is in the
 * will of the captain"). Only a shut lid ever blocks a shot.
 */
public final class GunPorts {

    /** The sea state each level was in at its last tick, to see a storm set in. */
    private static final Map<ResourceKey<Level>, SeaState> LAST = new ConcurrentHashMap<>();

    private GunPorts() {
    }

    /** Subscribes the storm watch. Called from {@code CannonModule#registerEvents}. */
    public static void register() {
        CommonEvents.LEVEL_TICK_END.register(GunPorts::onLevelTick);
        CommonEvents.SERVER_STOPPED.register(server -> LAST.clear());
    }

    // ---- one gun -----------------------------------------------------------------------------------------------------

    /** The gun port the gun with its master at {@code master} looks through (the block ahead, facing the same way), or null. */
    public static @Nullable BlockPos portAhead(BlockGetter level, BlockPos master, Direction facing) {
        BlockPos p = master.relative(facing);
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof BulwarkPortBlock && s.getValue(BulwarkPortBlock.FACING) == facing ? p : null;
    }

    /** Whether the gun with its master at {@code master} sits behind a shut gun port. */
    public static boolean closedAhead(BlockGetter level, BlockPos master, Direction facing) {
        BlockPos p = portAhead(level, master, facing);
        return p != null && !level.getBlockState(p).getValue(BulwarkPortBlock.OPEN);
    }

    /**
     * The lid of the gun port at {@code port} moved over the gun inboard of it (called by the port). CAN5: the gun keeps
     * its place either way (the renderer draws it run in behind the shut lid, reading the lid); nothing to do here.
     */
    public static void lidMoved(ServerLevel level, BlockPos port, boolean open) {
        // CAN4a started a run-out here; CAN5 runs guns out only by hand or by their gunner
    }

    /** Opens the port in front of the gun at {@code master} if it is shut (a crew's "Fire!"); true when it did. */
    static boolean openAhead(ServerLevel level, BlockPos master) {
        BlockState state = level.getBlockState(master);
        if (!CannonBlock.isMaster(state)) return false;
        BlockPos p = portAhead(level, master, state.getValue(CannonBlock.FACING));
        return p != null && !level.getBlockState(p).getValue(BulwarkPortBlock.OPEN) && BulwarkPortBlock.setLid(level, p, true);
    }

    // ---- a whole ship ------------------------------------------------------------------------------------------------

    /** Every gun port of {@code ship} (plot positions). */
    static List<BlockPos> ports(ServerLevel level, ShipBody ship) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : ship.plotBlocks()) {
            if (level.getBlockState(p).getBlock() instanceof BulwarkPortBlock) out.add(p.immutable());
        }
        return out;
    }

    /** Shuts every gun port of {@code ship}; the number of lids that moved. */
    public static int closeShip(ServerLevel level, ShipBody ship) {
        int n = 0;
        for (BlockPos p : ports(level, ship)) if (BulwarkPortBlock.setLid(level, p, false)) n++;
        return n;
    }

    /** Opens every gun port of {@code ship} with a gun behind it (clear for action); the number of lids that moved. */
    public static int openShip(ServerLevel level, ShipBody ship) {
        int n = 0;
        for (BlockPos p : ports(level, ship)) {
            BlockState s = level.getBlockState(p);
            if (BulwarkPortBlock.cannonInboard(s, level, p) && BulwarkPortBlock.setLid(level, p, true)) n++;
        }
        return n;
    }

    /** What the captain's port order did. */
    public enum Toggle { CLOSED, OPENED, NO_PORTS }

    /**
     * The captain's port order on {@code ship}: shuts every port while any port with a gun behind it stands open,
     * otherwise opens the ports with guns behind them, in any weather.
     */
    public static Toggle toggle(ServerLevel level, ShipBody ship) {
        List<BlockPos> ports = ports(level, ship);
        List<BlockPos> gunned = ports.stream().filter(p -> BulwarkPortBlock.cannonInboard(level.getBlockState(p), level, p)).toList();
        if (gunned.isEmpty()) return Toggle.NO_PORTS;
        boolean anyOpen = gunned.stream().anyMatch(p -> level.getBlockState(p).getValue(BulwarkPortBlock.OPEN));
        if (anyOpen) {
            closeShip(level, ship);
            return Toggle.CLOSED;
        }
        openShip(level, ship);
        return Toggle.OPENED;
    }

    // ---- the storm ---------------------------------------------------------------------------------------------------

    /**
     * Whether a storm sets in between two ticks: the state became {@link SeaState#STORM} from anything else (also from
     * nothing yet seen). Pure.
     */
    public static boolean stormSetsIn(@Nullable SeaState before, SeaState now) {
        return now == SeaState.STORM && before != SeaState.STORM;
    }

    static void onLevelTick(ServerLevel level) {
        SeaState now = SeaStates.current(level);
        SeaState before = LAST.put(level.dimension(), now);
        if (!stormSetsIn(before, now) || !CannonConfig.PORTS_CLOSE_IN_STORM.get()) return;
        for (ShipBody ship : SableShips.all(level)) closeShip(level, ship);
    }
}
