package com.serverwelcome.player;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * Menu a cassa in <b>sola lettura</b> su una copia (snapshot) di un contenitore:
 * usato da {@code /invsee} quando {@code player.invseeEditable=false} e da
 * {@code /enderchest <player>} per l'ender chest altrui.
 *
 * <p>Ogni click viene ignorato ({@code clicked} non chiama {@code super}) e lo
 * shift-click restituisce vuoto: nessun oggetto può essere preso, inserito o spostato,
 * quindi la copia non può mai essere scritta nell'inventario reale né causare
 * duplicazioni o perdite. Il menu ha gli stessi 90 slot del {@code ChestMenu} vanilla
 * (54 del contenitore + 36 dell'inventario del viewer), così i click fuori dagli slot
 * gestiti restano sicuri.</p>
 */
public final class ReadOnlySnapshotMenu extends ChestMenu implements PlayerModuleMenu {
    private final String commandId;

    public ReadOnlySnapshotMenu(MenuType<?> type, int containerId, Inventory playerInventory,
            net.minecraft.world.Container container, int rows, String commandId) {
        super(type, containerId, playerInventory, container, rows);
        this.commandId = commandId;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        // Sola lettura: nessun click gestito.
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Shift-click disabilitato.
        return ItemStack.EMPTY;
    }

    @Override
    public String commandId() {
        return commandId;
    }
}
