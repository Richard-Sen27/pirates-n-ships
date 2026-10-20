package com.richardsenger.piratesnships.ship.decor.railing;

import com.richardsenger.piratesnships.ship.decor.wood.WoodBlock;
import com.richardsenger.piratesnships.ship.decor.wood.ShipWood;
import com.mojang.serialization.MapCodec;
import com.richardsenger.piratesnships.combat.boarding.BoardingContent;
import com.richardsenger.piratesnships.combat.cannon.CannonBlock;
import com.richardsenger.piratesnships.combat.cannon.GunPorts;
import net.minecraft.server.level.ServerLevel;
import com.richardsenger.piratesnships.core.block.Waterlogging;
import com.richardsenger.piratesnships.ship.decor.DecorConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The bulwark gun port (RAIL4, docs/design.md §4.8 "Railing extras (RAIL3–RAIL5)"): a bulwark section on its
 * {@link #FACING} edge (the outboard edge) with a square notch from a 4 px sill up through the cap rail, 10 px wide,
 * and a lid hinged at the notch's top that swings up and out. A bulwark beside it on the same edge runs on into it (no
 * stanchion against it).
 *
 * <p><b>The lid</b> ({@link BulwarkRules#lidOpen}): a carriage cannon that comes to stand in the block inboard of the
 * port with its muzzle toward it opens it; with the gun there, a use with an empty hand shuts it over the gun and opens
 * it again ({@link #SHUT}, CAN4a: shut, the gun is run in and cannot fire; opened, it runs out again, see
 * {@code combat.cannon.GunPorts}). Without a gun the lid stays as a player left it: a use with an empty hand props it
 * open or shuts it ({@link #PROPPED}). The crew shuts the ports in a storm and opens them for action through
 * {@link #setLid}. A carriage cannon fires through the open port at every elevation; the port is not in
 * {@code barrel_blocking}.
 *
 * <p><b>Gangway.</b> In {@code #pirates_n_ships:gangway_openings}: a boarding plank used on the sill's top facing
 * outboard lays the gangway from the block beyond the port, while the lid is open (the plank reads {@link #OPEN} as
 * for the railing gate; a plank in hand never works the lid).
 *
 * <p><b>Shapes</b> ({@link BulwarkRules#portBoxes}): outline, the jambs, the cap rail's ends, the sill and the closed
 * lid; collision, closed like a bulwark (the whole wall raised to {@code ship_decor.railing_collision_blocks}), open the
 * jambs 2 px wide in the outer corners and the sill, so a player steps out over it as through a railing port. Crew path
 * through it only while open. Waterloggable (WLOG1), refused while {@code ship_decor.railings_enabled} is off.
 */
public class BulwarkPortBlock extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock, WoodBlock {
    /** The wood of this member (WOOD1). */
    private final ShipWood wood;

    @Override
    public ShipWood wood() {
        return wood;
    }


    public static final MapCodec<BulwarkPortBlock> CODEC = simpleCodec(p -> new BulwarkPortBlock(ShipWood.OAK, p));
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** The lid as a player left it, open or shut, while no cannon stands inboard. */
    public static final BooleanProperty PROPPED = BooleanProperty.create("propped");
    /** CAN4a: the lid shut over the cannon inboard (false whenever no cannon stands there). */
    public static final BooleanProperty SHUT = BooleanProperty.create("shut");
    /**
     * CAN4b: the cell's place in its opening: a one-block port, or the lower or upper cell of a two-high port (two gun
     * ports facing the same way stacked, {@link BulwarkRules#portHeight}). The lower cell keeps the lid's state (the gun
     * stands inboard of it); the upper one follows it and draws the tall lid's upper leaf.
     */
    public static final EnumProperty<PortHeight> HEIGHT = EnumProperty.create("height", PortHeight.class);

    private final Map<BlockState, VoxelShape> outlines = new ConcurrentHashMap<>();
    private final Map<BlockState, VoxelShape> supports = new ConcurrentHashMap<>();
    private volatile double collisionHeight = -1;
    private volatile Map<BlockState, VoxelShape> collisions = new ConcurrentHashMap<>();

    public BulwarkPortBlock(ShipWood wood, Properties properties) {
        super(properties);
        this.wood = wood;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false)
                .setValue(PROPPED, false).setValue(SHUT, false).setValue(HEIGHT, PortHeight.SINGLE)
                .setValue(Waterlogging.WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, PROPPED, SHUT, HEIGHT, Waterlogging.WATERLOGGED);
    }

    // ------------------------------------------------------------------ placement and the lid

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!DecorConfig.RAILINGS_ENABLED.get()) {
            if (context.getPlayer() != null && !context.getLevel().isClientSide) {
                context.getPlayer().displayClientMessage(Component.translatable(RailingBlock.KEY_DISABLED), true);
            }
            return null;
        }
        BlockPos pos = context.getClickedPos();
        Vec3 hit = context.getClickLocation();
        Direction edge = RailingRules.edgeForClick(Math.max(0, Math.min(1, hit.x - pos.getX())),
                Math.max(0, Math.min(1, hit.z - pos.getZ())), context.getClickedFace().getAxis() == Direction.Axis.Y,
                context.getHorizontalDirection());
        BlockState state = defaultBlockState().setValue(FACING, edge);
        return Waterlogging.placed(withLid(state, context.getLevel(), pos), context);
    }

    /** Whether a carriage cannon stands in the block inboard of the port at {@code pos} with its muzzle toward it. */
    public static boolean cannonInboard(BlockState port, BlockGetter level, BlockPos pos) {
        Direction facing = port.getValue(FACING);
        BlockState inboard = level.getBlockState(pos.relative(facing.getOpposite()));
        return inboard.getBlock() instanceof CannonBlock
                && BulwarkRules.cannonFacesPort(facing, inboard.getValue(CannonBlock.FACING));
    }

    /**
     * {@code state} with its lid worked out from the block inboard, {@link #SHUT} and {@link #PROPPED}; {@link #SHUT}
     * goes back to false when no cannon stands inboard.
     */
    public static BlockState withLid(BlockState state, BlockGetter level, BlockPos pos) {
        state = state.setValue(HEIGHT, heightAt(state, level, pos));
        if (state.getValue(HEIGHT) == PortHeight.UPPER) {
            // CAN4b: the upper cell of a tall port follows the lid of the cell below it
            BlockState below = level.getBlockState(pos.below());
            return state.setValue(SHUT, false).setValue(OPEN, below.getBlock() instanceof BulwarkPortBlock && below.getValue(OPEN));
        }
        boolean gun = cannonInboard(state, level, pos);
        BlockState s = gun ? state : state.setValue(SHUT, false);
        return s.setValue(OPEN, BulwarkRules.lidOpen(gun, s.getValue(PROPPED), s.getValue(SHUT)));
    }

    /** Whether {@code s} is a gun port facing {@code facing}. */
    private static boolean samePort(BlockState s, Direction facing) {
        return s.getBlock() instanceof BulwarkPortBlock && s.getValue(FACING) == facing;
    }

    /** CAN4b: the cell's place in its opening from the gun ports below and above it ({@link BulwarkRules#portHeight}). */
    public static PortHeight heightAt(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return BulwarkRules.portHeight(samePort(level.getBlockState(pos.below()), facing),
                samePort(level.getBlockState(pos.above()), facing));
    }

    /**
     * CAN4a: opens or shuts the lid of the gun port at {@code pos} as the crew does (a storm, an order): over a cannon
     * through {@link #SHUT} (the gun runs in or out, {@code GunPorts.lidMoved}), otherwise through {@link #PROPPED}.
     * False when {@code pos} is no gun port or the lid already stands so.
     */
    public static boolean setLid(Level level, BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BulwarkPortBlock)) return false;
        if (state.getValue(HEIGHT) == PortHeight.UPPER) return false; // CAN4b: the cell below works the tall lid
        boolean gun = cannonInboard(state, level, pos);
        BlockState next = withLid(gun ? state.setValue(SHUT, !open) : state.setValue(PROPPED, open), level, pos);
        if (next == state) return false;
        level.setBlock(pos, next, Block.UPDATE_ALL);
        if (next.getValue(OPEN) != state.getValue(OPEN)) {
            lidSound(level, null, pos, next.getValue(OPEN));
            if (gun && level instanceof ServerLevel server) GunPorts.lidMoved(server, pos, next.getValue(OPEN));
        }
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        Waterlogging.tickFluid(state, level, pos);
        if (direction.getAxis() == Direction.Axis.Y) {
            // CAN4b: a port stacked on or under this one makes a tall opening; the upper cell follows the lower's lid
            return withLid(state, level, pos);
        }
        if (direction == state.getValue(FACING).getOpposite()) {
            BlockState next = withLid(state, level, pos);
            if (next.getValue(OPEN) != state.getValue(OPEN) && level instanceof Level l && !l.isClientSide) {
                lidSound(l, null, pos, next.getValue(OPEN));
            }
            return next;
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    /** A boarding plank in hand skips the lid so the plank lays its gangway from the sill (as on the railing gate). */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.is(BoardingContent.PLANK_ITEM.get())) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /**
     * Props the lid open or shuts it; over a cannon inboard (CAN4a) it shuts over the gun, which runs in, or opens, and
     * the gun runs out again. Any weather: the captain's hand always opens a port.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(HEIGHT) == PortHeight.UPPER) {
            // CAN4b: a hand on the tall lid's upper leaf works the lid through the cell below
            BlockState below = level.getBlockState(pos.below());
            return below.getBlock() instanceof BulwarkPortBlock ? below.useWithoutItem(level, player, hit.withPosition(pos.below()))
                    : InteractionResult.PASS;
        }
        boolean gun = cannonInboard(state, level, pos);
        BlockState next = withLid(gun ? state.cycle(SHUT) : state.cycle(PROPPED), level, pos);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        if (next.getValue(OPEN) != state.getValue(OPEN)) {
            lidSound(level, player, pos, next.getValue(OPEN));
            if (gun && level instanceof ServerLevel server) GunPorts.lidMoved(server, pos, next.getValue(OPEN));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void lidSound(Level level, @Nullable Player player, BlockPos pos, boolean open) {
        level.playSound(player, pos, open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE,
                SoundSource.BLOCKS, 1.0f, level.getRandom().nextFloat() * 0.1f + 0.9f);
        level.gameEvent(player, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
    }

    // ------------------------------------------------------------------ shapes

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outlines.computeIfAbsent(state, s -> RailingBlock.shape(
                BulwarkRules.portBoxes(s.getValue(FACING), s.getValue(OPEN), false, BulwarkRules.WALL_TOP, s.getValue(HEIGHT))));
    }

    /** Closed like a bulwark; open, the jambs 2 px wide and the sill, so a player steps out over the sill. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        double height = RailingBlock.collisionHeightPx();
        if (height != collisionHeight) {
            collisions = new ConcurrentHashMap<>();
            collisionHeight = height;
        }
        return collisions.computeIfAbsent(state, s -> RailingBlock.shape(
                BulwarkRules.portBoxes(s.getValue(FACING), s.getValue(OPEN), true, height, s.getValue(HEIGHT))));
    }

    /** No post to carry a lantern: only the wall's own faces (a lantern needs a bulwark's stanchion). */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return supports.computeIfAbsent(state, s -> RailingBlock.shape(
                BulwarkRules.portBoxes(s.getValue(FACING), s.getValue(OPEN), false, BulwarkRules.WALL_TOP, s.getValue(HEIGHT))));
    }

    /** Crew walk out through an open port onto a gangway, not through a shut one. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type != PathComputationType.WATER && state.getValue(OPEN);
    }

    // ------------------------------------------------------------------ turning

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return Waterlogging.fluid(state, super.getFluidState(state));
    }
}
