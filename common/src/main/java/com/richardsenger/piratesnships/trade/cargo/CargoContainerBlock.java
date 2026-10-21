package com.richardsenger.piratesnships.trade.cargo;

import com.richardsenger.piratesnships.ship.decor.wood.ShipWood;
import com.richardsenger.piratesnships.ship.decor.wood.WoodBlock;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Cargo crate or barrel (CARGO3, design.md §4.9): a container with slots like a chest's ({@link CargoContainerBlockEntity},
 * nine by default). Using it opens its screen ({@link CargoMenu}, the block's name as the title); breaking it spills the
 * contents like a chest; a comparator reads how full it is; hoppers and pipes fill and empty it. The models are
 * hand-made in Blockbench (art/models/cargo_crate.bbmodel, cargo_barrel.bbmodel, design.md §4.8) and do not change with
 * the load; the blocks are registered with {@code noOcclusion} in {@code ShipDecor}. {@link CargoLoad#LOAD} carries the
 * content's weight as Sable mass (CW1, physics only).
 */
public class CargoContainerBlock extends BaseEntityBlock implements WoodBlock {

    public static final MapCodec<CargoContainerBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            CargoContainers.Kind.CODEC.fieldOf("kind").forGetter(CargoContainerBlock::kind),
            propertiesCodec()
    ).apply(i, (k, p) -> new CargoContainerBlock(k == CargoContainers.Kind.BARREL ? ShipWood.SPRUCE : ShipWood.OAK, p, k)));

    private final CargoContainers.Kind kind;
    /** The wood of this member of the crate or barrel family (WOOD2). */
    private final ShipWood wood;

    public CargoContainerBlock(ShipWood wood, Properties properties, CargoContainers.Kind kind) {
        super(properties);
        this.wood = wood;
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(CargoLoad.LOAD, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CargoLoad.LOAD);
    }

    /** The mass profile of this container ({@link CargoMass}). */
    public CargoMass.Profile massProfile() {
        return kind == CargoContainers.Kind.BARREL ? CargoMass.BARREL : CargoMass.CRATE;
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, CargoContainers.BLOCK_ENTITY.get(), CargoContainerBlockEntity::serverTick);
    }

    @Override
    public ShipWood wood() {
        return wood;
    }

    public CargoContainers.Kind kind() {
        return kind;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CargoContainerBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof CargoContainerBlockEntity be) player.openMenu(be);
        return InteractionResult.CONSUME;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CargoContainerBlockEntity be ? be.signal() : 0;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CargoContainerBlockEntity be) {
            be.dropOverflow();
        }
        Containers.dropContentsOnDestroy(state, newState, level, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
