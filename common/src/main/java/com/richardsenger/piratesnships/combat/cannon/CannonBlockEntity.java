package com.richardsenger.piratesnships.combat.cannon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Server state of a cannon that is not in the block state: the elevation step and the game time the reload cooldown
 * ends. Saved with the block, so both move with the ship and survive a reload. The elevation step is synced to clients
 * (CAN2: the update tag on chunk load, a block entity data packet on every change), where
 * {@code client/CannonBarrelRenderer} draws the barrel at it; the reload cooldown stays on the server.
 *
 * <p>CAN4a, the gun on wheels: whether a rope lashes the gun ({@link #roped()}; a gun that comes without the tag, from
 * a structure, an older world or a {@code setblock}, counts as lashed, and only a gun placed by hand starts loose), the
 * run-out that began at {@link #runOutFrom()} and takes {@link #runOutTicks()} (after a shot, or after its port
 * opened), the game time of its last shot (a loose gun rolls back after it) and the clock of its rolls. The run-out,
 * its length, the drawn recoil distance and the rope are synced so the renderer can slide the carriage.
 *
 * <p>CAN4b: the traverse step ({@link #traverseStep()}, signed, positive clockwise from above, {@link CannonTraverse}),
 * synced so the renderer turns the gun. The rope of a gun that comes without any data (a structure, a {@code setblock})
 * is settled on its first tick ({@link #settleRope}): a gun lashed by the bulwark, port or railing in front of its
 * muzzle gets no rope, any other keeps the old default and stands roped. A gun saved before CAN4a, without the tag,
 * loads roped.
 */
public class CannonBlockEntity extends BlockEntity {

    static final String TAG_ELEVATION = "elevation";
    static final String TAG_ROPED = "roped";
    static final String TAG_RUN_OUT_FROM = "run_out_from";
    static final String TAG_RUN_OUT_TICKS = "run_out_ticks";
    static final String TAG_RECOIL = "recoil_blocks";
    static final String TAG_FIRED_AT = "fired_at";
    static final String TAG_TRAVERSE = "traverse";
    /** CAN4b: the rope is not settled yet (a gun from a structure that has not ticked). */
    static final String TAG_ROPE_PENDING = "rope_pending";

    /** A game time long before any shot. */
    static final long NEVER = Long.MIN_VALUE / 4;

    /** Elevation step; -1 = not set yet, which means the level step of the current config. */
    private int elevation = -1;
    private long reloadUntil;
    private boolean roped = true;
    /** CAN4b: no rope decision yet (a gun that came without data); settled on its first server tick. */
    private boolean ropePending = true;
    private int traverse;
    private long runOutFrom = NEVER;
    private int runOutTicks;
    private float recoilBlocks;
    private long firedAt = NEVER;
    /** Ticks since the last roll check (server only, not saved). */
    int rollClock;
    /** Client only: the drawn barrel angle eased between steps. */
    private final CannonBarrelTilt tilt = new CannonBarrelTilt();
    /** Client only (CAN4b): the drawn traverse angle eased between steps. */
    private final CannonBarrelTilt turn = new CannonBarrelTilt();

    public CannonBlockEntity(BlockPos pos, BlockState state) {
        super(CannonContent.CANNON_ENTITY.get(), pos, state);
    }

    /** The elevation step, clamped to the configured steps. */
    public int elevationStep() {
        int steps = CannonConfig.ELEVATION_STEPS.get();
        int e = elevation < 0 ? CannonConfig.levelStep() : elevation;
        return Math.max(0, Math.min(steps - 1, e));
    }

    /** Sets the elevation step; on the server a change is saved and sent to clients, which tilt the drawn barrel. */
    public void setElevationStep(int step) {
        boolean changed = step != elevation;
        elevation = step;
        setChanged();
        if (changed) sync();
    }

    /** CAN4b: the traverse step, kept within the configured reach. */
    public int traverseStep() {
        return CannonTraverse.clamp(traverse, CannonConfig.traverseMaxStep());
    }

    /** CAN4b: sets the traverse step; on the server a change is saved and sent to clients, which turn the drawn gun. */
    public void setTraverseStep(int step) {
        boolean changed = step != traverse;
        traverse = step;
        setChanged();
        if (changed) sync();
    }

    /** CAN4b: the client's eased traverse angle, read by the renderer. */
    public CannonBarrelTilt turn() {
        return turn;
    }

    /** CAN4b: whether the rope of this gun is still to be settled ({@link #settleRope}). */
    public boolean ropePending() {
        return ropePending;
    }

    /**
     * CAN4b: settles the rope of a gun that came without data: none when {@code lashedAhead} (the bulwark, gun port or
     * railing in front of the muzzle holds the breeching), else the old default, roped.
     */
    public void settleRope(boolean lashedAhead) {
        if (!ropePending) return;
        setRoped(!lashedAhead);
    }

    public long reloadUntil() {
        return reloadUntil;
    }

    public void setReloadUntil(long gameTime) {
        reloadUntil = gameTime;
        setChanged();
    }

    /** CAN4a: whether a rope lashes the gun (the breeching ahead is {@link CannonWheels#breeching}). */
    public boolean roped() {
        return roped;
    }

    /** CAN4a: puts a rope on the gun or takes it off; saved and synced. */
    public void setRoped(boolean roped) {
        boolean changed = roped != this.roped;
        this.roped = roped;
        ropePending = false;
        setChanged();
        if (changed) sync();
    }

    /** CAN4a: the game time the current run-out began. */
    public long runOutFrom() {
        return runOutFrom;
    }

    /** CAN4a: the ticks the current run-out takes. */
    public int runOutTicks() {
        return runOutTicks;
    }

    /** CAN4a: the distance the carriage jumped back for the current run-out, in blocks (drawn only). */
    public float recoilBlocks() {
        return recoilBlocks;
    }

    /** CAN4a: the game time of the gun's last shot. */
    public long firedAt() {
        return firedAt;
    }

    /**
     * CAN4a: the gun is run in now (a shot or an opened port) and runs out over {@code ticks}; {@code fired} also notes
     * the shot. Saved and synced.
     */
    public void startRunOut(long now, int ticks, boolean fired) {
        runOutFrom = now;
        runOutTicks = Math.max(0, ticks);
        recoilBlocks = (float) (double) CannonConfig.RECOIL_BLOCKS.get();
        if (fired) firedAt = now;
        setChanged();
        sync();
    }

    /** CAN4a: how far the gun has run out at game time {@code now} (fractional on the client), with its port shut or not. */
    public double runOut(double now, boolean portClosed) {
        return CannonCarriage.runOut(portClosed, now - runOutFrom, runOutTicks);
    }

    /** The client's eased barrel angle (CAN2), read by the renderer. */
    public CannonBarrelTilt tilt() {
        return tilt;
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(TAG_ELEVATION, elevation);
        tag.putLong("reload_until", reloadUntil);
        if (ropePending) {
            tag.putBoolean(TAG_ROPE_PENDING, true);
        } else {
            tag.putBoolean(TAG_ROPED, roped);
        }
        tag.putLong(TAG_RUN_OUT_FROM, runOutFrom);
        tag.putInt(TAG_RUN_OUT_TICKS, runOutTicks);
        tag.putFloat(TAG_RECOIL, recoilBlocks);
        tag.putLong(TAG_FIRED_AT, firedAt);
        tag.putInt(TAG_TRAVERSE, traverse);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        elevation = tag.contains(TAG_ELEVATION) ? tag.getInt(TAG_ELEVATION) : -1;
        reloadUntil = tag.getLong("reload_until");
        // CAN4b: a gun saved before CAN4a (no tag at all) came lashed; one not settled yet settles on its next tick
        ropePending = !tag.contains(TAG_ROPED) && tag.getBoolean(TAG_ROPE_PENDING);
        roped = !tag.contains(TAG_ROPED) || tag.getBoolean(TAG_ROPED);
        runOutFrom = tag.contains(TAG_RUN_OUT_FROM) ? tag.getLong(TAG_RUN_OUT_FROM) : NEVER;
        runOutTicks = tag.getInt(TAG_RUN_OUT_TICKS);
        recoilBlocks = tag.getFloat(TAG_RECOIL);
        firedAt = tag.contains(TAG_FIRED_AT) ? tag.getLong(TAG_FIRED_AT) : NEVER;
        traverse = tag.getInt(TAG_TRAVERSE);
    }

    /** What a client needs to draw the gun: the elevation step (CAN2), the rope and the run-out (CAN4a). */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(TAG_ELEVATION, elevation);
        tag.putBoolean(TAG_ROPED, roped);
        tag.putLong(TAG_RUN_OUT_FROM, runOutFrom);
        tag.putInt(TAG_RUN_OUT_TICKS, runOutTicks);
        tag.putFloat(TAG_RECOIL, recoilBlocks);
        tag.putInt(TAG_TRAVERSE, traverse);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
