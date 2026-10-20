package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.core.block.Waterlogging;
import com.richardsenger.piratesnships.sailing.sail.TriangularSailContent;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import com.richardsenger.piratesnships.station.StationRef;
import com.richardsenger.piratesnships.station.Stations;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The world side of the gun on wheels (CAN4a, docs/design.md "Guns on wheels"): the lashing, the rope a player puts on
 * or casts off, the crew's re-lashing, and the rolls of a loose gun, from the master's block entity ticker. Rules:
 * {@link CannonCarriage}.
 *
 * <p>A loose gun rolls only aboard a ship (a gun on land stands on level ground or is a fort's), every
 * {@code cannons.roll_interval} ticks: backwards while it recoils, downhill when the deck tilts past
 * {@code cannons.loose_angle} along its barrel. Both halves move one block, the rotation and the block entity's data
 * kept; it stops at any block, hurts and pushes every living entity in the cell it rolls into, and goes overboard (both
 * halves removed, the item dropped at that cell's world point) where that cell has nothing to stand on. The plot is the
 * ship's frame, so the cells and the tilt are all ship-local (sable-notes §9.0e); entities and the dropped item are in
 * world space ({@link ShipBody#toWorld(Vec3)}).
 */
public final class CannonWheels {

    /** What one roll did. */
    public enum Roll { MOVED, BLOCKED, OVERBOARD, NOT_A_CANNON }

    /** Flags for moving the halves: tell the clients, no neighbour shape updates until both halves stand again. */
    private static final int MOVE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final Predicate<ItemStack> ROPE = CannonWheels::isRope;

    private CannonWheels() {
    }

    static boolean isRope(ItemStack stack) {
        return stack.is(TriangularSailContent.ROPE.get());
    }

    // ---- lashing ---------------------------------------------------------------------------------------------------

    /**
     * Whether the block in front of the muzzle of the gun with its master at {@code master} holds its breeching: a
     * bulwark, a gun port or a railing ({@code #pirates_n_ships:cannon_lashings}) in the same plot, so on the same ship.
     */
    public static boolean breeching(BlockGetter level, BlockPos master, Direction facing) {
        return level.getBlockState(master.relative(facing)).is(CannonContent.LASHINGS);
    }

    /**
     * Whether the gun with its master at {@code master} is lashed (rope, or breeching that has not slipped, CAN5); false
     * for no gun.
     */
    public static boolean lashed(BlockGetter level, BlockPos master) {
        BlockState state = level.getBlockState(master);
        if (!CannonBlock.isMaster(state) || !(level.getBlockEntity(master) instanceof CannonBlockEntity be)) return false;
        return lashed(level, master, state.getValue(CannonBlock.FACING), be);
    }

    static boolean lashed(BlockGetter level, BlockPos master, Direction facing, CannonBlockEntity be) {
        return CannonCarriage.lashed(be.roped(), breechingHolds(level, master, facing, be));
    }

    /** CAN5: whether the gun's breeching is made fast to the block ahead (a bulwark, port or railing, not slipped). */
    static boolean breechingHolds(BlockGetter level, BlockPos master, Direction facing, CannonBlockEntity be) {
        return breeching(level, master, facing) && !be.slipped();
    }

    /** CAN5: whether the gun is made fast: lashed and run out; it does not move by hand. */
    static boolean madeFast(BlockGetter level, BlockPos master, Direction facing, CannonBlockEntity be) {
        return CannonCarriage.madeFast(be.roped(), breeching(level, master, facing), be.slipped(), be.isRunOut());
    }

    /**
     * CAN4b: whether the gun at {@code master} is held by the block in front of its muzzle alone, with no rope on it
     * (a template gun behind its port, once its rope has settled).
     */
    public static boolean heldByItsPort(BlockGetter level, BlockPos master) {
        BlockState state = level.getBlockState(master);
        if (!CannonBlock.isMaster(state) || !(level.getBlockEntity(master) instanceof CannonBlockEntity be)) return false;
        return !be.ropePending() && !be.roped() && breechingHolds(level, master, state.getValue(CannonBlock.FACING), be);
    }

    // ---- the ticker ------------------------------------------------------------------------------------------------

    /** The master's server tick: every {@code roll_interval} ticks a loose gun aboard a ship is re-lashed or rolls. */
    static void serverTick(net.minecraft.world.level.Level l, BlockPos pos, BlockState state, CannonBlockEntity be) {
        if (!(l instanceof ServerLevel level) || !state.getValue(CannonBlock.PART).isMaster()) return;
        // CAN4b: a gun that came without data (a structure) needs no rope where its port, bulwark or railing holds it
        if (be.ropePending()) be.settleRope(breeching(level, pos, state.getValue(CannonBlock.FACING)));
        CannonHands.crewTick(level, pos, be); // CAN5: a gunner at work runs the gun out
        if (++be.rollClock < CannonConfig.ROLL_INTERVAL.get()) return;
        be.rollClock = 0;
        if (!CannonConfig.ENABLED.get() || !CannonConfig.LOOSE_GUNS.get()) return;
        ShipBody ship = SableShips.containing(level, pos);
        if (ship == null) return;
        Direction facing = state.getValue(CannonBlock.FACING);
        if (lashed(level, pos, facing, be)) return;
        if (CannonHands.held(pos)) return; // CAN5: a gun in someone's hands goes where they push it
        if (crewLashes(level, ship, pos, be)) return;
        Vec3 up = CannonService.rotateInverse(ship.orientation(), new Vec3(0, 1, 0));
        boolean recoiling = CannonCarriage.recoiling(level.getGameTime(), be.firedAt(), CannonConfig.RECOIL_ROLL_TICKS.get());
        int direction = CannonCarriage.rollDirection(CannonCarriage.slopeDegrees(up, facing), CannonConfig.LOOSE_ANGLE.get(), recoiling);
        if (direction != 0) roll(level, pos, direction);
    }

    /**
     * A gunner manning the loose gun lashes it with a rope from the gun's supply ({@link CrewSupply}, the containers
     * crew loading reaches). True when it did.
     */
    static boolean crewLashes(ServerLevel level, ShipBody ship, BlockPos master, CannonBlockEntity be) {
        if (!CrewLoading.enabled() || !Stations.isManned(new StationRef(ship.id(), master))) return false;
        CrewSupply supply = CrewSupply.around(level, ship.id(), master, CannonConfig.CREW_SUPPLY_RANGE.get());
        if (!supply.take(ROPE, 1)) return false;
        be.setRoped(true);
        Vec3 at = CannonService.worldPoint(level, master, Vec3.atCenterOf(master));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        return true;
    }

    // ---- a roll ----------------------------------------------------------------------------------------------------

    /**
     * Rolls the gun with its master at {@code master} one block in {@code direction} ({@code ±1} along its facing),
     * whatever its lashing: blocked by anything in the cell it rolls into, hurting and pushing whoever stands there,
     * overboard where that cell has nothing to stand on. Package-private for the GameTests.
     */
    static Roll roll(ServerLevel level, BlockPos master, int direction) {
        BlockState masterState = level.getBlockState(master);
        if (!CannonBlock.isMaster(masterState) || !(level.getBlockEntity(master) instanceof CannonBlockEntity be)) {
            return Roll.NOT_A_CANNON;
        }
        Direction facing = masterState.getValue(CannonBlock.FACING);
        BlockPos rear = CannonRules.rearOf(master, facing);
        BlockState rearState = level.getBlockState(rear);
        BlockPos entered = CannonCarriage.entered(master, facing, direction);
        BlockState there = level.getBlockState(entered);
        if (!free(level, entered, there)) return Roll.BLOCKED;
        ShipBody ship = SableShips.containing(level, master);
        Vec3 push = CannonCarriage.rollVector(facing, direction);
        if (ship != null) push = CannonService.rotate(ship.orientation(), push);
        hurt(level, entered, push);
        if (!CannonBlock.standsOn(level, entered)) {
            overboard(level, master, masterState, rear, rearState, entered);
            return Roll.OVERBOARD;
        }
        CompoundTag data = be.saveWithoutMetadata(level.registryAccess());
        clear(level, master, masterState);
        clear(level, rear, rearState);
        BlockPos newMaster = CannonCarriage.movedMaster(master, facing, direction);
        BlockPos newRear = CannonRules.rearOf(newMaster, facing);
        level.setBlock(newMaster, Waterlogging.at(dry(masterState), level, newMaster), MOVE_FLAGS);
        level.setBlock(newRear, Waterlogging.at(dry(rearState), level, newRear), MOVE_FLAGS);
        if (level.getBlockEntity(newMaster) instanceof CannonBlockEntity moved) {
            moved.loadWithComponents(data, level.registryAccess());
            moved.setChanged();
            level.sendBlockUpdated(newMaster, level.getBlockState(newMaster), level.getBlockState(newMaster), Block.UPDATE_CLIENTS);
        }
        neighbours(level, List.of(master, rear, newMaster, newRear));
        Vec3 at = CannonService.worldPoint(level, newMaster, Vec3.atCenterOf(newMaster));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WOOD_STEP, SoundSource.BLOCKS, 1.0f, 0.5f);
        return Roll.MOVED;
    }

    /**
     * CAN5: moves the gun with its master at {@code master} one block toward {@code dir} (any horizontal direction: along
     * its axis or sideways), both halves with the block entity's data; nothing is hurt (the hands move it slowly). The
     * caller checked the cells ({@link #room}). Returns the new master, or null when it is no gun.
     */
    static @Nullable BlockPos shift(ServerLevel level, BlockPos master, Direction dir) {
        BlockState masterState = level.getBlockState(master);
        if (!CannonBlock.isMaster(masterState) || !(level.getBlockEntity(master) instanceof CannonBlockEntity be)) return null;
        Direction facing = masterState.getValue(CannonBlock.FACING);
        BlockPos rear = CannonRules.rearOf(master, facing);
        BlockState rearState = level.getBlockState(rear);
        CompoundTag data = be.saveWithoutMetadata(level.registryAccess());
        clear(level, master, masterState);
        clear(level, rear, rearState);
        BlockPos newMaster = master.relative(dir);
        BlockPos newRear = CannonRules.rearOf(newMaster, facing);
        level.setBlock(newMaster, Waterlogging.at(dry(masterState), level, newMaster), MOVE_FLAGS);
        level.setBlock(newRear, Waterlogging.at(dry(rearState), level, newRear), MOVE_FLAGS);
        if (level.getBlockEntity(newMaster) instanceof CannonBlockEntity moved) {
            moved.loadWithComponents(data, level.registryAccess());
            moved.setChanged();
        }
        neighbours(level, List.of(master, rear, newMaster, newRear));
        return newMaster;
    }

    /**
     * CAN5: which cells around the gun at {@code master} it may move into by hand: empty (air or a replaceable block
     * without collision) with deck under it, so never into a block, a door, a railing or over an open deck edge.
     */
    static CannonCarriage.Room room(ServerLevel level, BlockPos master, Direction facing) {
        BlockPos rear = CannonRules.rearOf(master, facing);
        Direction right = facing.getClockWise();
        return new CannonCarriage.Room(
                open(level, master.relative(facing)),
                open(level, rear.relative(facing.getOpposite())),
                open(level, master.relative(right.getOpposite())) && open(level, rear.relative(right.getOpposite())),
                open(level, master.relative(right)) && open(level, rear.relative(right)));
    }

    /** CAN5: a cell a gun may move into by hand or recoil into: free, with something to stand on. */
    static boolean open(ServerLevel level, BlockPos pos) {
        return free(level, pos, level.getBlockState(pos)) && CannonBlock.standsOn(level, pos);
    }

    /** A cell a gun may roll into: air or something a block may replace, with no collision (grass, water, snow layers off). */
    private static boolean free(ServerLevel level, BlockPos pos, BlockState state) {
        return state.isAir() || state.canBeReplaced() && state.getCollisionShape(level, pos).isEmpty();
    }

    private static BlockState dry(BlockState state) {
        return state.hasProperty(Waterlogging.WATERLOGGED) ? state.setValue(Waterlogging.WATERLOGGED, false) : state;
    }

    private static void clear(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, Waterlogging.leftBehind(state), MOVE_FLAGS);
    }

    /** The shape and block updates the move held back, once both halves stand again (or are gone). */
    private static void neighbours(ServerLevel level, List<BlockPos> cells) {
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            s.updateNeighbourShapes(level, p, Block.UPDATE_ALL);
            level.blockUpdated(p, s.getBlock());
        }
    }

    /** Everyone alive in the cell {@code cell} takes {@code cannons.loose_damage} and is pushed along {@code push}. */
    private static void hurt(ServerLevel level, BlockPos cell, Vec3 push) {
        Vec3 c = CannonService.worldPoint(level, cell, Vec3.atCenterOf(cell));
        AABB box = new AABB(c.x - 0.5, c.y - 0.5, c.z - 0.5, c.x + 0.5, c.y + 0.75, c.z + 0.5);
        float damage = (float) (double) CannonConfig.LOOSE_DAMAGE.get();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            if (damage > 0) e.hurt(level.damageSources().generic(), damage);
            // knockback pushes against the given direction
            e.knockback(0.8, -push.x, -push.z);
            e.hurtMarked = true;
        }
    }

    private static void overboard(ServerLevel level, BlockPos master, BlockState masterState, BlockPos rear, BlockState rearState,
                                  BlockPos entered) {
        Vec3 at = CannonService.worldPoint(level, entered, Vec3.atCenterOf(entered));
        clear(level, master, masterState);
        clear(level, rear, rearState);
        neighbours(level, List.of(master, rear));
        if (CannonConfig.LOOSE_DROPS_ITEM.get()) {
            ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(masterState.getBlock()));
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 1.0f, 0.6f);
    }

    // ---- the player's rope ------------------------------------------------------------------------------------------

    /**
     * A player's rope on the gun at {@code pos} (either half): lashes it and takes the rope (none in creative); a gun
     * that already has a rope keeps the item.
     */
    static CannonService.Use lash(ServerLevel level, BlockPos pos, @Nullable net.minecraft.world.entity.player.Player player,
                                  ItemStack rope) {
        BlockPos master = CannonService.master(level, pos);
        if (!(level.getBlockEntity(master) instanceof CannonBlockEntity be)) return CannonService.Use.of(CannonService.Outcome.NOT_A_CANNON);
        if (be.roped()) return CannonService.Use.of(CannonService.Outcome.ALREADY_LASHED);
        if (player == null || !player.hasInfiniteMaterials()) rope.shrink(1);
        be.setRoped(true);
        Vec3 at = CannonService.worldPoint(level, master, Vec3.atCenterOf(master));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        return CannonService.Use.of(CannonService.Outcome.LASHED);
    }

    /** Casts the rope off the gun at {@code pos} (either half) and hands it to {@code player}; refused without a rope. */
    static CannonService.Use unlash(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
        BlockPos master = CannonService.master(level, pos);
        if (!(level.getBlockEntity(master) instanceof CannonBlockEntity be)) return CannonService.Use.of(CannonService.Outcome.NOT_A_CANNON);
        if (!be.roped()) return CannonService.Use.of(CannonService.Outcome.NOT_LASHED);
        be.setRoped(false);
        ItemStack rope = new ItemStack(TriangularSailContent.ROPE.get());
        if (!player.hasInfiniteMaterials() && !player.getInventory().add(rope)) player.drop(rope, false);
        Vec3 at = CannonService.worldPoint(level, master, Vec3.atCenterOf(master));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 0.8f, 1.0f);
        return CannonService.Use.of(CannonService.Outcome.UNLASHED);
    }
}
