package com.serverwelcome.player;

import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Apertura e chiusura dei menu del modulo Player Management:
 * {@code /enderchest} (proprio o di un altro giocatore in sola lettura),
 * {@code /workbench}, {@code /trash}, {@code /invsee} (copia in sola lettura o menu
 * modificabile collegato all'inventario reale, secondo {@code player.invseeEditable}).
 *
 * <p>Tutti i menu implementano {@link PlayerModuleMenu}: quando il modulo o il singolo
 * comando vengono disattivati, {@link #closeAll(MinecraftServer)} /
 * {@link #closeDisabled(MinecraftServer)} li chiudono in sicurezza (il cursore viene
 * gestito da {@code AbstractContainerMenu.removed}).</p>
 */
public final class PlayerMenus {
    private static final int ENDER_CHEST_SIZE = 27;
    private static final ItemStack FILLER_PANE = createFillerPane();

    private PlayerMenus() {}

    // ------------------------------------------------------------------
    // /enderchest
    // ------------------------------------------------------------------

    /** Apre il proprio ender chest (contenitore reale della mod vanilla, 27 slot). */
    public static void openEnderChest(ServerPlayer viewer) {
        viewer.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new EnderChestMenu(id, inv),
                Component.translatable("container.enderchest")));
    }

    /** Apre una copia in sola lettura dell'ender chest di un altro giocatore. */
    public static void openEnderChestOther(ServerPlayer viewer, ServerPlayer target) {
        PlayerEnderChestContainer enderChest = target.getEnderChestInventory();
        SimpleContainer snapshot = new SimpleContainer(ENDER_CHEST_SIZE);
        for (int i = 0; i < ENDER_CHEST_SIZE; i++) {
            snapshot.setItem(i, enderChest.getItem(i).copy());
        }
        Component title = Component.literal(Messages.tr(Lang.forPlayer(viewer), "player.enderchest.otherTitle",
                target.getGameProfile().name()));
        viewer.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new ReadOnlySnapshotMenu(MenuType.GENERIC_9x3, id, inv, snapshot, 3,
                        PlayerCommand.ENDERCHEST.id()),
                title));
    }

    // ------------------------------------------------------------------
    // /workbench
    // ------------------------------------------------------------------

    /** Apre una crafting table virtuale (stesso menu vanilla: ricette e consumi normali). */
    public static void openWorkbench(ServerPlayer viewer) {
        viewer.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new WorkbenchMenu(id, inv),
                Component.translatable("container.crafting")));
    }

    // ------------------------------------------------------------------
    // /trash
    // ------------------------------------------------------------------

    /** Apre un cestino temporaneo 9x6: il contenuto viene eliminato alla chiusura. */
    public static void openTrash(ServerPlayer viewer) {
        Component title = Component.literal(Messages.tr(Lang.forPlayer(viewer), "player.trash.title"));
        viewer.openMenu(new SimpleMenuProvider((id, inv, p) -> new TrashMenu(id, inv), title));
    }

    // ------------------------------------------------------------------
    // /invsee
    // ------------------------------------------------------------------

    /**
     * Apre l'inventario di {@code target}. Se {@code player.invseeEditable=true} il menu
     * è collegato in tempo reale all'inventario reale (solo se {@code viewer != target});
     * altrimenti mostra una copia in sola lettura (disponibile anche sul proprio).
     */
    public static void openInvsee(ServerPlayer viewer, ServerPlayer target) {
        String targetName = target.getGameProfile().name();
        Component title = Component.literal(Messages.tr(Lang.forPlayer(viewer), "player.invsee.title", targetName));
        if (PlayerConfig.invseeEditable()) {
            viewer.openMenu(new SimpleMenuProvider((id, inv, p) -> new InvseeMenu(id, inv, target), title));
        } else {
            SimpleContainer snapshot = new SimpleContainer(InvseeMenu.CONTAINER_SLOTS);
            fillInvseeSnapshot(snapshot, target);
            viewer.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new ReadOnlySnapshotMenu(MenuType.GENERIC_9x6, id, inv, snapshot, InvseeMenu.ROWS,
                            PlayerCommand.INVSEE.id()),
                    title));
        }
    }

    /**
     * Copia l'inventario del target (0..40: hotbar, inventario principale, armatura,
     * offhand) in un contenitore 9x6 in sola lettura: riga 0 armatura + offhand, righe
     * 1-3 inventario principale, riga 4 hotbar, riga 5 segnaposto.
     */
    private static void fillInvseeSnapshot(SimpleContainer snapshot, ServerPlayer target) {
        Inventory inv = target.getInventory();
        snapshot.setItem(0, inv.getItem(InvseeMenu.TARGET_HELMET).copy());
        snapshot.setItem(1, inv.getItem(InvseeMenu.TARGET_CHEST).copy());
        snapshot.setItem(2, inv.getItem(InvseeMenu.TARGET_LEGS).copy());
        snapshot.setItem(3, inv.getItem(InvseeMenu.TARGET_BOOTS).copy());
        snapshot.setItem(4, inv.getItem(InvseeMenu.TARGET_OFFHAND).copy());
        for (int col = 5; col < 9; col++) {
            snapshot.setItem(col, fillerCopy());
        }
        for (int i = 9; i <= 35; i++) {
            snapshot.setItem(i, inv.getItem(i).copy());
        }
        for (int i = 0; i <= 8; i++) {
            snapshot.setItem(36 + i, inv.getItem(i).copy());
        }
        for (int i = 45; i < InvseeMenu.CONTAINER_SLOTS; i++) {
            snapshot.setItem(i, fillerCopy());
        }
    }

    // ------------------------------------------------------------------
    // Chiusura in sicurezza
    // ------------------------------------------------------------------

    /** Chiude tutti i menu del modulo Player Management aperti dai giocatori online. */
    public static void closeAll(MinecraftServer server) {
        close(server, false);
    }

    /** Chiude i menu del modulo il cui comando non è più attivo (modulo spento o flag false). */
    public static void closeDisabled(MinecraftServer server) {
        close(server, true);
    }

    private static void close(MinecraftServer server, boolean onlyDisabled) {
        if (server == null || server.getPlayerList() == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.containerMenu instanceof PlayerModuleMenu menu)) {
                continue;
            }
            if (onlyDisabled) {
                PlayerCommand command = PlayerCommand.byId(menu.commandId()).orElse(null);
                boolean stillActive = command != null
                        && ModuleManager.isActive(ModuleId.PLAYER)
                        && PlayerConfig.isCommandEnabled(command);
                if (stillActive) {
                    continue;
                }
            }
            player.closeContainer();
        }
    }

    // ------------------------------------------------------------------
    // Helpers e menu interni
    // ------------------------------------------------------------------

    private static ItemStack fillerCopy() {
        return FILLER_PANE.copy();
    }

    private static ItemStack createFillerPane() {
        ItemStack pane = new ItemStack(Items.BLACK_STAINED_GLASS_PANE);
        pane.set(DataComponents.CUSTOM_NAME, Component.literal(" ").withStyle(style -> style.withItalic(false)));
        return pane;
    }

    /** Ender chest proprio (contenitore reale) contraddistinto come menu del modulo. */
    private static final class EnderChestMenu extends ChestMenu implements PlayerModuleMenu {
        EnderChestMenu(int containerId, Inventory viewerInventory) {
            super(MenuType.GENERIC_9x3, containerId, viewerInventory, viewerInventory.player.getEnderChestInventory(), 3);
        }

        @Override
        public String commandId() {
            return PlayerCommand.ENDERCHEST.id();
        }
    }

    /** Crafting table virtuale contraddistinta come menu del modulo. */
    private static final class WorkbenchMenu extends CraftingMenu implements PlayerModuleMenu {
        WorkbenchMenu(int containerId, Inventory viewerInventory) {
            super(containerId, viewerInventory);
        }

        @Override
        public String commandId() {
            return PlayerCommand.WORKBENCH.id();
        }
    }
}
