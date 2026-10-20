package com.richardsenger.piratesnships.trade.cargo;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The screen of a cargo crate or barrel (CARGO3): vanilla's chest menu with one to three rows of nine
 * ({@code generic_9x1..3}, so the client shows vanilla's chest screen and needs no menu type of ours), whose
 * container slots ask the container what they take ({@link Container#canPlaceItem}: the configured accepts, no
 * old filled crate, nothing in a locked tail slot past the configured count). Shift-click and every other chest
 * behaviour come from {@link ChestMenu}, which moves items only into slots that accept them. The client builds a plain
 * {@link ChestMenu}; a refused click there is corrected by the server's slot sync.
 */
public class CargoMenu extends ChestMenu {

    public CargoMenu(int containerId, Inventory inventory, Container container, int rows) {
        super(type(rows), containerId, inventory, container, rows);
        for (int i = 0; i < rows * 9; i++) {
            Slot old = slots.get(i);
            Slot guarded = new Slot(container, old.getContainerSlot(), old.x, old.y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return container.canPlaceItem(getContainerSlot(), stack);
                }
            };
            guarded.index = i;
            slots.set(i, guarded);
        }
    }

    /** The vanilla chest menu type with {@code rows} rows (1..3). */
    public static MenuType<?> type(int rows) {
        return switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            default -> MenuType.GENERIC_9x3;
        };
    }
}
