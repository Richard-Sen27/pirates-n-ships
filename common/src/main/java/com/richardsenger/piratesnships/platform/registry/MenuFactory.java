package com.richardsenger.piratesnships.platform.registry;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Builds the client's copy of a menu of ours when the server opens it (CARGO3b): the twin of vanilla's
 * {@code MenuType.MenuSupplier}, which vanilla keeps package-private. See {@code IRegistryHelper#menuType}.
 */
@FunctionalInterface
public interface MenuFactory<M extends AbstractContainerMenu> {

    M create(int containerId, Inventory inventory);
}
