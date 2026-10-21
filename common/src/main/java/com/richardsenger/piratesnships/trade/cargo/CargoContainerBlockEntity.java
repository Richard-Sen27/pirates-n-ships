package com.richardsenger.piratesnships.trade.cargo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * A cargo crate's or barrel's slots (CARGO3, design.md §4.9): a vanilla container of {@code crate_slots} /
 * {@code barrel_slots} slots (nine each by default, never more than a chest's 27) that hoppers, comparators, other
 * mods' pipes and the chest-style screen ({@link CargoMenu}) all work on. The slot count is read from the config when
 * the block entity is created, so a config change reaches a placed container when its chunk loads again.
 *
 * <p><b>Old saves.</b> Before CARGO3 a container held one kind of item in bulk ({@code cargo}: a {@link BulkCargo} of
 * up to 2,048 items, and a {@code residue} stack). Loading such a block entity, or placing an old filled crate item
 * ({@code bulk_cargo} component), unpacks the count into normal stacks: what fits goes into the slots, the rest waits
 * in the overflow ({@link CargoSlots}), which drains into the slots as they come free, counts as content everywhere,
 * and drops when the block breaks. The block entity id ({@code cargo_container}) is unchanged.
 *
 * <p>Code that moves goods in or out uses {@link #insert}, {@link #insertAll}, {@link #count} and {@link #remove}
 * (market, convoys, wages); code that reads the content uses {@link #contents()}.
 */
public class CargoContainerBlockEntity extends BaseContainerBlockEntity {

    private final int usable;
    private NonNullList<ItemStack> items;
    private final List<ItemStack> overflow = new ArrayList<>();
    private final CargoLoad.Tracker load = new CargoLoad.Tracker();

    public CargoContainerBlockEntity(BlockPos pos, BlockState state) {
        super(CargoContainers.BLOCK_ENTITY.get(), pos, state);
        this.usable = state.getBlock() instanceof CargoContainerBlock b ? b.kind().slots() : CargoContainers.Kind.CRATE.slots();
        this.items = NonNullList.withSize(CargoSlots.menuSize(usable), ItemStack.EMPTY);
    }

    public CargoContainers.Kind kind() {
        return getBlockState().getBlock() instanceof CargoContainerBlock b ? b.kind() : CargoContainers.Kind.CRATE;
    }

    /** Slots that take items (the menu may show a few more, locked, to fill its last row of nine). */
    public int usableSlots() {
        return usable;
    }

    // --- Goods API ----------------------------------------------------------------------------------------------

    /** Copies of every stack held, slots first, then the overflow. */
    public List<ItemStack> contents() {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : items) if (!s.isEmpty()) out.add(s.copy());
        for (ItemStack s : overflow) if (!s.isEmpty()) out.add(s.copy());
        return out;
    }

    /** The overflow waiting for free slots (normally empty), read-only. */
    public List<ItemStack> overflow() {
        return Collections.unmodifiableList(overflow);
    }

    /** All items held. */
    public int count() {
        return count(s -> true);
    }

    /** Items held that match {@code which}. */
    public int count(Predicate<ItemStack> which) {
        return CargoSlots.count(which, items, overflow);
    }

    /** How many items of {@code stack}'s kind still fit. */
    public int room(ItemStack stack) {
        return CargoSlots.room(items, usable, stack, CargoContainers::accepts);
    }

    /** Moves as much of {@code stack} in as fits and shrinks it accordingly; returns how many went in. */
    public int insert(ItemStack stack) {
        int n = CargoSlots.insert(items, usable, stack, CargoContainers::accepts);
        if (n > 0) {
            stack.shrink(n);
            setChanged();
        }
        return n;
    }

    /** {@code n} items of {@code kind}'s kind, all of them or none. */
    public boolean insertAll(ItemStack kind, int n) {
        if (n <= 0 || room(kind) < n) return false;
        for (ItemStack s : CargoSlots.split(kind, n)) CargoSlots.insert(items, usable, s, x -> true);
        setChanged();
        return true;
    }

    /** Takes up to {@code n} items matching {@code which} (old overflow first); returns the stacks taken. */
    public List<ItemStack> remove(Predicate<ItemStack> which, int n) {
        List<ItemStack> out = CargoSlots.remove(items, overflow, which, n);
        if (!out.isEmpty()) setChanged();
        return out;
    }

    /** Comparator output over the usable slots, like a chest's. */
    public int signal() {
        return CargoSlots.signal(items, usable);
    }

    // --- Container ----------------------------------------------------------------------------------------------

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> newItems) {
        NonNullList<ItemStack> fresh = NonNullList.withSize(CargoSlots.menuSize(usable), ItemStack.EMPTY);
        for (int i = 0; i < newItems.size(); i++) {
            ItemStack s = newItems.get(i);
            if (s.isEmpty()) continue;
            if (i < usable) fresh.set(i, s);
            else overflow.add(s);
        }
        items = fresh;
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < usable && CargoContainers.accepts(stack);
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new CargoMenu(containerId, inventory, this, CargoSlots.rows(usable), screenData);
    }

    /**
     * What the screen shows beyond the slots (CARGO3b, {@link CargoMenu#DATA_COUNT} values): the usable slots, the
     * content's weight and a full container's weight, in whole units. Synced as shorts, so clamped to their range.
     */
    private final net.minecraft.world.inventory.ContainerData screenData = new net.minecraft.world.inventory.ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case CargoMenu.DATA_USABLE -> usable;
                case CargoMenu.DATA_WEIGHT -> level == null ? 0 : synced(CargoWeighing.weigh(CargoContainerBlockEntity.this,
                        com.richardsenger.piratesnships.trade.TradeService.goods(level)));
                case CargoMenu.DATA_FULL -> synced(getBlockState().getBlock() instanceof CargoContainerBlock b
                        ? b.massProfile().nominalWeight() : CargoMass.CRATE.nominalWeight());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return CargoMenu.DATA_COUNT;
        }
    };

    private static int synced(double weight) {
        return (int) Math.max(0, Math.min(Short.MAX_VALUE, Math.round(weight)));
    }

    @Override
    public void startOpen(Player player) {
        if (!player.isSpectator() && level != null) {
            level.playSound(null, worldPosition, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.5f, 1.0f);
        }
    }

    @Override
    public void stopOpen(Player player) {
        if (!player.isSpectator() && level != null) {
            level.playSound(null, worldPosition, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5f, 1.0f);
        }
    }

    @Override
    public void setChanged() {
        load.markDirty();
        super.setChanged();
    }

    @Override
    public void clearContent() {
        super.clearContent();
        overflow.clear();
        load.markDirty();
    }

    /** Server tick: drains the overflow into free slots and keeps {@link CargoLoad#LOAD} in step (debounced). */
    public static void serverTick(Level level, BlockPos pos, BlockState state, CargoContainerBlockEntity be) {
        if (!be.overflow.isEmpty() && CargoSlots.drain(be.items, be.usable, be.overflow)) be.setChanged();
        CargoMass.Profile profile = state.getBlock() instanceof CargoContainerBlock b ? b.massProfile() : CargoMass.CRATE;
        be.load.tick(level, pos, profile, () -> CargoWeighing.weigh(be, com.richardsenger.piratesnships.trade.TradeService.goods(level)));
    }

    /** Drops the overflow (the slots drop through {@link Containers#dropContentsOnDestroy}). */
    void dropOverflow() {
        if (level == null) return;
        for (ItemStack s : overflow) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), s);
        overflow.clear();
    }

    // --- Save, components ---------------------------------------------------------------------------------------

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(CargoSlots.menuSize(usable), ItemStack.EMPTY);
        overflow.clear();
        List<ItemStack> late = new ArrayList<>();
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int slot = entry.getByte("Slot") & 255;
            ItemStack s = ItemStack.parse(registries, entry).orElse(ItemStack.EMPTY);
            if (s.isEmpty()) continue;
            if (slot < usable && items.get(slot).isEmpty()) items.set(slot, s);
            else late.add(s);
        }
        ListTag waiting = tag.getList("overflow", Tag.TAG_COMPOUND);
        for (int i = 0; i < waiting.size(); i++) {
            ItemStack.parse(registries, waiting.getCompound(i)).ifPresent(late::add);
        }
        // Before CARGO3: one kind in bulk, and a residue stack
        if (tag.contains("cargo")) {
            RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
            BulkCargo.CODEC.parse(ops, tag.get("cargo")).result().ifPresent(c -> late.addAll(CargoSlots.split(c.kind(), c.count())));
        }
        if (tag.contains("residue")) ItemStack.parse(registries, tag.getCompound("residue")).ifPresent(late::add);
        CargoSlots.stow(items, usable, overflow, late);
        load.markDirty();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        if (!overflow.isEmpty()) {
            ListTag waiting = new ListTag();
            for (ItemStack s : overflow) if (!s.isEmpty()) waiting.add(s.save(registries));
            tag.put("overflow", waiting);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        overflow.clear();
        super.applyImplicitComponents(input);
        // An old filled crate or barrel item (before CARGO3) unpacks into the slots
        BulkCargo bulk = input.get(CargoContainers.BULK_CARGO.get());
        if (bulk != null) CargoSlots.stow(items, usable, overflow, CargoSlots.split(bulk.kind(), bulk.count()));
        load.markDirty();
    }
}
