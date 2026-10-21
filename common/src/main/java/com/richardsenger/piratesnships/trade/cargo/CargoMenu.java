package com.richardsenger.piratesnships.trade.cargo;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The screen of a cargo crate or barrel (CARGO3, CARGO3b): vanilla's chest menu logic (shift-click and every other
 * chest behaviour) with one to three rows of nine, under a menu type of ours per row count
 * ({@code cargo_container_9x1..3}, {@link CargoContainers#menuType}), so the client opens the mod's own screen
 * ({@code trade.client.CargoScreen}) with the slots where {@link CargoLayout} puts them.
 *
 * <p>The container slots ask the container what they take ({@link Container#canPlaceItem}: the configured accepts, no
 * old filled crate, nothing in a locked tail slot past the configured count). The tail of the last row past the usable
 * slots is <b>locked</b>: it takes nothing and is inactive, so the screen draws a closed hatch there instead of a slot.
 * Three synced values tell the client what only the server knows ({@link #usableSlots()}, {@link #weight()},
 * {@link #fullWeight()}). The client builds its copy with {@link #client}; a refused click there is corrected by the
 * server's slot sync.
 */
public class CargoMenu extends ChestMenu {

    /** Synced values: the usable slot count, the content's weight and a full container's weight (whole units). */
    public static final int DATA_USABLE = 0;
    public static final int DATA_WEIGHT = 1;
    public static final int DATA_FULL = 2;
    public static final int DATA_COUNT = 3;

    private final ContainerData data;

    public CargoMenu(int containerId, Inventory inventory, Container container, int rows, ContainerData data) {
        this(CargoContainers.menuType(rows), containerId, inventory, container, rows, data);
    }

    CargoMenu(MenuType<?> type, int containerId, Inventory inventory, Container container, int rows, ContainerData data) {
        super(type, containerId, inventory, container, rows);
        checkContainerDataCount(data, DATA_COUNT);
        this.data = data;
        int cargo = rows * 9;
        for (int i = 0; i < slots.size(); i++) {
            Slot old = slots.get(i);
            Slot slot;
            if (i < cargo) {
                slot = new CargoSlot(container, old.getContainerSlot(), CargoLayout.slotX(i % 9), CargoLayout.cargoSlotY(i / 9));
            } else {
                int k = i - cargo; // ChestMenu adds the three inventory rows, then the hotbar
                int y = k < 27 ? CargoLayout.inventorySlotY(rows, k / 9) : CargoLayout.hotbarY(rows);
                slot = new Slot(old.container, old.getContainerSlot(), CargoLayout.slotX(k % 9), y);
            }
            slot.index = i;
            slots.set(i, slot);
        }
        addDataSlots(data);
    }

    /** The client's copy, built when the server opens a menu of {@code rows} rows. */
    public static CargoMenu client(int rows, int containerId, Inventory inventory) {
        return new CargoMenu(containerId, inventory, new SimpleContainer(rows * 9), rows, new SimpleContainerData(DATA_COUNT));
    }

    /** Slots that take items; the rest of the last row is locked. 0 on the client until the first sync. */
    public int usableSlots() {
        return data.get(DATA_USABLE);
    }

    public int weight() {
        return data.get(DATA_WEIGHT);
    }

    public int fullWeight() {
        return data.get(DATA_FULL);
    }

    /** Whether container slot {@code containerSlot} is a locked tail slot (never before the first sync). */
    public boolean isLocked(int containerSlot) {
        int usable = usableSlots();
        return usable > 0 && containerSlot >= usable;
    }

    /** A container slot: locked past the usable count, otherwise taking what the container accepts. */
    private final class CargoSlot extends Slot {

        CargoSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return !isLocked(getContainerSlot()) && container.canPlaceItem(getContainerSlot(), stack);
        }

        @Override
        public boolean isActive() {
            return !isLocked(getContainerSlot());
        }
    }
}
