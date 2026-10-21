package com.richardsenger.piratesnships.trade.cargo;

import com.richardsenger.piratesnships.core.registry.ModRegistry;
import com.richardsenger.piratesnships.platform.Services;
import com.richardsenger.piratesnships.platform.registry.RegistryEntry;
import com.richardsenger.piratesnships.ship.decor.ShipDecor;
import com.richardsenger.piratesnships.trade.TradeConfig;
import com.richardsenger.piratesnships.trade.TradeService;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * Registration of the bulk cargo containers (design.md §10.3, §4.9). The blocks themselves stay registered in
 * {@code ship.decor.ShipDecor} (the wood families {@code cargo_crate} and {@code cargo_barrel}, WOOD2: oak's crate
 * and spruce's barrel keep the legacy ids); this class adds their block entity type, the slot counts (CARGO3) and the
 * legacy {@code bulk_cargo} item component.
 */
public final class CargoContainers {

    /** The two container kinds; both hold slots like a chest's (CARGO3), as many as the config gives each. */
    public enum Kind implements StringRepresentable {
        CRATE, BARREL;

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        /** Usable slots of this kind under the current config (1..{@link CargoSlots#MAX_SLOTS}). */
        public int slots() {
            return CargoSlots.clampSlots(switch (this) {
                case CRATE -> TradeConfig.CRATE_SLOTS.get();
                case BARREL -> TradeConfig.BARREL_SLOTS.get();
            });
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * The content of a filled crate or barrel item from before CARGO3 (a {@link BulkCargo}, up to 2,048 items of one
     * kind). Nothing writes it any more; it stays registered so such items still load, show their cargo in the
     * tooltip, weigh, and unpack into the slots when placed ({@link CargoContainerBlockEntity}).
     */
    public static final RegistryEntry<DataComponentType<?>, DataComponentType<BulkCargo>> BULK_CARGO = ModRegistry.dataComponent("bulk_cargo",
            b -> b.persistent(BulkCargo.CODEC).networkSynchronized(BulkCargo.STREAM_CODEC));

    /** One block entity type for every crate and barrel of every wood (WOOD2: both families' members are valid blocks). */
    @SuppressWarnings("unchecked")
    public static final RegistryEntry<BlockEntityType<?>, BlockEntityType<CargoContainerBlockEntity>> BLOCK_ENTITY = ModRegistry.blockEntity(
            "cargo_container", CargoContainerBlockEntity::new, java.util.stream.Stream.concat(ShipDecor.CARGO_CRATES.entries().stream(),
                    ShipDecor.CARGO_BARRELS.entries().stream()).toArray(java.util.function.Supplier[]::new));

    /**
     * The screen's menu types (CARGO3b), one per row count like vanilla's chest menus ({@code cargo_container_9x1..3}):
     * the client learns the row count only from the type, and it must build as many slots as the server.
     */
    public static final List<RegistryEntry<MenuType<?>, MenuType<CargoMenu>>> MENUS = IntStream.rangeClosed(1, CargoSlots.rows(CargoSlots.MAX_SLOTS))
            .mapToObj(rows -> ModRegistry.menu("cargo_container_9x" + rows,
                    () -> Services.REGISTRY.menuType((id, inventory) -> CargoMenu.client(rows, id, inventory))))
            .toList();

    private CargoContainers() {
    }

    /** The menu type of a cargo screen with {@code rows} rows (1..3). */
    public static MenuType<CargoMenu> menuType(int rows) {
        return MENUS.get(Math.max(1, Math.min(MENUS.size(), rows)) - 1).get();
    }

    /**
     * Loads the class so the entries are registered, and exposes the slots to other mods' pipes (item handler
     * capability / transfer API). Called from {@code registerContent()}.
     */
    public static void init() {
        Services.CAPABILITIES.registerBlockContainer(BLOCK_ENTITY);
    }

    /** Whether a cargo container's slots take {@code stack}: the config's {@code containers.accepts}, never an old filled crate. */
    public static boolean accepts(ItemStack stack) {
        if (stack.has(BULK_CARGO.get())) return false;
        return switch (TradeConfig.CONTAINER_ACCEPTS.get()) {
            case ANY -> true;
            case TRADE_GOODS_ONLY -> TradeService.goods(false).of(stack).isPresent();
        };
    }

    /** Loot table: the block itself, keeping a custom name; the contents spill like a chest's when it breaks. */
    public static LootTable.Builder lootTable(Block block) {
        return LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1.0f))
                .add(LootItem.lootTableItem(block).apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                        .include(DataComponents.CUSTOM_NAME))));
    }
}
