package com.serverwelcome.player;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * Menu di {@code /trash}: cassa 9x6 con un contenitore temporaneo nuovo a ogni
 * apertura. I click funzionano come in una cassa vanilla (anche shift-click), ma alla
 * chiusura il contenuto viene azzerato e il contenitore non è più referenziato: nessun
 * oggetto resta nel cestino. Gli oggetti sull'eventuale cursore vengono restituiti
 * all'inventario del giocatore da {@code super.removed} (o fatti cadere se non c'è
 * spazio), come in un menu vanilla.
 */
public final class TrashMenu extends ChestMenu implements PlayerModuleMenu {
    public static final int ROWS = 6;
    public static final int SIZE = ROWS * 9;

    public TrashMenu(int containerId, Inventory playerInventory) {
        super(MenuType.GENERIC_9x6, containerId, playerInventory, new SimpleContainer(SIZE), ROWS);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        Container container = this.getContainer();
        for (int i = 0; i < container.getContainerSize(); i++) {
            container.setItem(i, ItemStack.EMPTY);
        }
    }

    @Override
    public String commandId() {
        return PlayerCommand.TRASH.id();
    }
}
