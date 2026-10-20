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
 * game time of its last shot (a loose gun rolls back after it) and the clock of its rolls.
 *
 * <p>CAN4b: the traverse step ({@link #traverseStep()}, signed, positive clockwise from above, {@link CannonTraverse}),
 * synced so the renderer turns the gun. The rope of a gun that comes without any data (a structure, a {@code setblock})
 * is settled on its first tick ({@link #settleRope}): a gun lashed by the bulwark, port or railing in front of its
 * muzzle gets no rope, any other keeps the old default and stands roped. A gun saved before CAN4a, without the tag,
 * loads roped.
 *
 * <p>CAN5, handling the guns by hand: the carriage's offset in its cell ({@link #along()} forward, {@link #side()} to
 * the gun's right, in blocks), where a shot throws it and a hand or the gunner moves it; it fires only when run out
 * ({@link CannonCarriage#runOut}). {@link #slipped()}: the breeching does not hold the gun although a bulwark, port or
 * railing stands ahead (cast off by hand, or the gun is being moved); it is made fast again when the gun is pushed home
 * against it. Both are saved and synced; the client eases the drawn offset ({@link #drawnOffset}). The run-out timer of
 * CAN4a ({@code run_out_from}, {@code run_out_ticks}) is gone: an older save loads with the gun run out.
 */
public class CannonBlockEntity extends BlockEntity {

    static final String TAG_ELEVATION = "elevation";
    static final String TAG_ROPED = "roped";
    static final String TAG_ALONG = "offset_along";
    static final String TAG_SIDE = "offset_side";
    static final String TAG_SLIPPED = "breeching_slipped";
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
    private float along;
    private float side;
    private boolean slipped;
    private float recoilBlocks;
    private long firedAt = NEVER;
    /** Ticks since the last roll check (server only, not saved). */
    int rollClock;
    /** Client only: the drawn barrel angle eased between steps. */
    private final CannonBarrelTilt tilt = new CannonBarrelTilt();
    /** Client only (CAN4b): the drawn traverse angle eased between steps. */
    private final CannonBarrelTilt turn = new CannonBarrelTilt();
    /** Client only (CAN5): the drawn offset, eased toward the synced one; the time it was last drawn (NaN: never). */
    private double drawnAlong;
    private double drawnSide;
    private double drawnAt = Double.NaN;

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

    /** CAN5: the carriage's offset forward along its axis from its cell, in blocks (negative: drawn back). */
    public double along() {
        return along;
    }

    /** CAN5: the carriage's offset to the gun's right (clockwise from its facing, seen from above), in blocks. */
    public double side() {
        return side;
    }

    /** CAN5: whether the gun stands run out (within {@code cannons.runout_tolerance} of its cell). */
    public boolean isRunOut() {
        return CannonCarriage.runOut(along, side, CannonConfig.RUNOUT_TOLERANCE.get());
    }

    /** CAN5: sets the carriage's offset; saved, and sent to clients when it changed. */
    public void setOffset(double along, double side) {
        float a = (float) along;
        float s = (float) side;
        boolean changed = a != this.along || s != this.side;
        this.along = a;
        this.side = s;
        setChanged();
        if (changed) sync();
    }

    /** CAN5: stands the gun run out at once (a crew's finished run-out, a GameTest's reset). */
    public void runOutNow() {
        setOffset(0.0, 0.0);
    }

    /** CAN5: whether the breeching has slipped (see the class comment). */
    public boolean slipped() {
        return slipped;
    }

    /** CAN5: lets the breeching slip or makes it fast again; saved and synced. */
    public void setSlipped(boolean slipped) {
        boolean changed = slipped != this.slipped;
        this.slipped = slipped;
        setChanged();
        if (changed) sync();
    }

    /** CAN4a: the distance the carriage jumped back at its last shot, in blocks (the drawn run-in behind a shut lid). */
    public float recoilBlocks() {
        return recoilBlocks;
    }

    /** CAN4a: the game time of the gun's last shot. */
    public long firedAt() {
        return firedAt;
    }

    /**
     * CAN5: the gun fired at {@code now}: the carriage jumps {@code cannons.recoil_blocks} back within its cell when the
     * cell behind it has room ({@link CannonCarriage#recoiled}) and stays there. Saved and synced.
     */
    public void recoil(long now, boolean roomBehind) {
        firedAt = now;
        recoilBlocks = (float) (double) CannonConfig.RECOIL_BLOCKS.get();
        double back = CannonConfig.HANDLING.get() ? CannonCarriage.recoiled(along, recoilBlocks, roomBehind) : along;
        along = (float) back;
        setChanged();
        sync();
    }

    /**
     * Client only (CAN5): the offset to draw at {@code now} (game time with the partial tick), eased toward the synced
     * one over a couple of ticks so a hand-moved gun glides and a shot throws it back quickly; {@code {along, side}}.
     */
    public double[] drawnOffset(double now) {
        if (Double.isNaN(drawnAt) || now < drawnAt || now - drawnAt > 40) {
            drawnAlong = along;
            drawnSide = side;
        } else {
            double k = 1.0 - Math.exp(-(now - drawnAt) / 1.5);
            drawnAlong += (along - drawnAlong) * k;
            drawnSide += (side - drawnSide) * k;
        }
        drawnAt = now;
        return new double[]{drawnAlong, drawnSide};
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
        tag.putFloat(TAG_ALONG, along);
        tag.putFloat(TAG_SIDE, side);
        tag.putBoolean(TAG_SLIPPED, slipped);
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
        // CAN5: a save from before has no offset (run out); its CAN4a run-out timer is dropped
        along = tag.getFloat(TAG_ALONG);
        side = tag.getFloat(TAG_SIDE);
        slipped = tag.getBoolean(TAG_SLIPPED);
        recoilBlocks = tag.getFloat(TAG_RECOIL);
        firedAt = tag.contains(TAG_FIRED_AT) ? tag.getLong(TAG_FIRED_AT) : NEVER;
        traverse = tag.getInt(TAG_TRAVERSE);
    }

    /** What a client needs to draw the gun: the elevation step (CAN2), the rope (CAN4a), the traverse (CAN4b), the offset (CAN5). */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(TAG_ELEVATION, elevation);
        tag.putBoolean(TAG_ROPED, roped);
        tag.putFloat(TAG_ALONG, along);
        tag.putFloat(TAG_SIDE, side);
        tag.putBoolean(TAG_SLIPPED, slipped);
        tag.putFloat(TAG_RECOIL, recoilBlocks);
        tag.putInt(TAG_TRAVERSE, traverse);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
