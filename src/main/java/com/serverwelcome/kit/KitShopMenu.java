package com.serverwelcome.kit;

import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.prefix.TextParser;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/**
 * Negozio kit: GUI a cassa 9x6 (vanilla, nessuna mod lato client).
 *
 * <p>Vengono mostrati fino a 28 kit (griglia 4x7) con icona = primo oggetto del kit,
 * nome del kit e lore con tipo/prezzo/stato; nella riga in basso (slot 49) c'è
 * l'indicazione del saldo. Cliccare un kit esegue la stessa azione di
 * {@code /serverkits buy <kit>} ({@link KitManager#useKit}): riscatta i kit gratuiti e
 * quelli permanenti già sbloccati, acquista i permanenti non sbloccati (li sblocca per
 * sempre) e i kit a acquisto singolo (una consegna per acquisto). Tutti gli altri click
 * vengono ignorati: non è possibile prendere/posare oggetti nella GUI.</p>
 *
 * <p><b>Moduli</b>: se il modulo {@code economy} è disattivato, lo slot del saldo mostra
 * "Economia disattivata" e i kit a pagamento non ancora sbloccati (permanenti non
 * posseduti e singoli) mostrano "Non disponibile: economia disattivata" e non possono
 * essere acquistati; i kit gratuiti e i permanenti già sbloccati restano utilizzabili.
 * Se il modulo {@code kits} è disattivato, eventuali click su una GUI ancora aperta
 * vengono rifiutati da {@link KitManager#useKit(ServerPlayer, String)}.</p>
 */
public final class KitShopMenu extends ChestMenu {
    public static final int ROWS = 6;
    public static final int SIZE = ROWS * 9;
    private static final int BALANCE_SLOT = 49;
    private static final int[] CONTENT_SLOTS = buildContentSlots();

    private final SimpleContainer shopContainer;
    private final Map<Integer, String> kitIdBySlot = new HashMap<>();

    public KitShopMenu(int containerId, Inventory playerInventory, SimpleContainer container, Player player) {
        super(MenuType.GENERIC_9x6, containerId, playerInventory, container, ROWS);
        this.shopContainer = container;
        refresh(player);
    }

    /** Apre il negozio kit per il player (titolo nella lingua del client). */
    public static void open(ServerPlayer player) {
        SimpleContainer container = new SimpleContainer(SIZE);
        Component title = Component.literal(Messages.tr(Lang.forPlayer(player), "kit.shop.title"));
        player.openMenu(new SimpleMenuProvider(
                (containerId, playerInventory, p) -> new KitShopMenu(containerId, playerInventory, container, p),
                title));
    }

    private static int[] buildContentSlots() {
        int[] slots = new int[4 * 7];
        int index = 0;
        for (int row = 1; row <= 4; row++) {
            for (int col = 1; col <= 7; col++) {
                slots[index++] = row * 9 + col;
            }
        }
        return slots;
    }

    /** Ricostruisce le icone (kit, stato, saldo) e invia gli aggiornamenti al client. */
    public void refresh(Player player) {
        Lang lang = Lang.forPlayer(player instanceof ServerPlayer serverPlayer ? serverPlayer : null);
        ServerPlayer viewer = player instanceof ServerPlayer serverPlayer ? serverPlayer : null;

        ItemStack filler = buildFiller();
        for (int i = 0; i < shopContainer.getContainerSize(); i++) {
            shopContainer.setItem(i, filler.copy());
        }
        kitIdBySlot.clear();

        List<Kit> kits = KitManager.kits();
        int shown = Math.min(kits.size(), CONTENT_SLOTS.length);
        for (int i = 0; i < shown; i++) {
            Kit kit = kits.get(i);
            int slot = CONTENT_SLOTS[i];
            shopContainer.setItem(slot, buildKitIcon(viewer, kit, lang));
            kitIdBySlot.put(slot, kit.id());
        }
        shopContainer.setItem(BALANCE_SLOT, buildBalanceIcon(viewer, lang));
        broadcastChanges();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        // Nessuna chiamata a super.clicked: gli slot della GUI e dell'inventario sono bloccati.
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (slotId >= 0 && slotId < shopContainer.getContainerSize()) {
            String kitId = kitIdBySlot.get(slotId);
            if (kitId != null) {
                KitManager.useKit(serverPlayer, kitId);
                refresh(serverPlayer);
            }
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Shift-click disabilitato: nessun trasferimento di oggetti nella/dalla GUI.
        return ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------
    // Icone
    // ------------------------------------------------------------------

    private static ItemStack buildFiller() {
        ItemStack pane = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
        hideName(pane);
        return pane;
    }

    private static ItemStack buildBalanceIcon(ServerPlayer viewer, Lang lang) {
        boolean economyActive = ModuleManager.isActive(ModuleId.ECONOMY);
        ItemStack icon = new ItemStack(economyActive ? Items.GOLD_INGOT : Items.BARRIER);
        MutableComponent name;
        Component loreLine;
        if (economyActive) {
            double balance = viewer == null ? 0.0 : EconomyManager.getBalance(viewer);
            name = Component.literal(Messages.tr(lang, "kit.shop.balance", EconomyManager.format(balance)));
            loreLine = Component.literal(Messages.tr(lang, "kit.shop.hint")).withStyle(ChatFormatting.GRAY);
        } else {
            name = Component.literal(Messages.tr(lang, "kit.shop.economyDisabled"));
            loreLine = Component.literal(Messages.tr(lang, "kit.shop.economyDisabledHint")).withStyle(ChatFormatting.GRAY);
        }
        icon.set(DataComponents.CUSTOM_NAME, name.withStyle(style -> style.withItalic(false)
                .withColor(economyActive ? ChatFormatting.GOLD : ChatFormatting.RED)));
        icon.set(DataComponents.LORE, new ItemLore(List.of(loreLine)));
        return icon;
    }

    private static ItemStack buildKitIcon(ServerPlayer viewer, Kit kit, Lang lang) {
        ItemStack icon = kit.iconStack();
        if (icon.isEmpty()) {
            icon = new ItemStack(Items.CHEST);
        }
        MutableComponent title = TextParser.parseLegacy(kit.displayName())
                .withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GOLD));
        icon.set(DataComponents.CUSTOM_NAME, title);

        boolean economyActive = ModuleManager.isActive(ModuleId.ECONOMY);
        List<Component> lore = new ArrayList<>();
        switch (kit.type()) {
            case FREE -> {
                lore.add(Component.literal(Messages.tr(lang, "kit.icon.free")).withStyle(ChatFormatting.GREEN));
                lore.add(Component.literal(Messages.tr(lang, "kit.icon.clickClaim")).withStyle(ChatFormatting.GRAY));
            }
            case PERMANENT -> {
                lore.add(Component.literal(Messages.tr(lang, "kit.icon.price", EconomyManager.format(kit.price())))
                        .withStyle(ChatFormatting.YELLOW));
                boolean owned = viewer != null && KitManager.ownsPermanent(viewer, kit.id());
                if (owned) {
                    lore.add(Component.literal(Messages.tr(lang, "kit.icon.unlocked")).withStyle(ChatFormatting.GREEN));
                    lore.add(Component.literal(Messages.tr(lang, "kit.icon.clickClaim")).withStyle(ChatFormatting.GRAY));
                } else if (economyActive) {
                    lore.add(Component.literal(Messages.tr(lang, "kit.icon.locked")).withStyle(ChatFormatting.RED));
                    lore.add(Component.literal(Messages.tr(lang, "kit.icon.clickBuyPermanent")).withStyle(ChatFormatting.GRAY));
                } else {
                    lore.add(Component.literal(Messages.tr(lang, "kit.icon.unavailable")).withStyle(ChatFormatting.RED));
                }
            }
            case SINGLE -> {
                lore.add(Component.literal(Messages.tr(lang, "kit.icon.price", EconomyManager.format(kit.price())))
                        .withStyle(ChatFormatting.YELLOW));
                lore.add(Component.literal(Messages.tr(lang, "kit.icon.single")).withStyle(ChatFormatting.AQUA));
                if (economyActive) {
                    lore.add(Component.literal(Messages.tr(lang, "kit.icon.clickBuySingle")).withStyle(ChatFormatting.GRAY));
                } else {
                    lore.add(Component.literal(Messages.tr(lang, "kit.icon.unavailable")).withStyle(ChatFormatting.RED));
                }
            }
        }
        lore.add(Component.literal(Messages.tr(lang, "kit.icon.items", String.valueOf(kit.items().size())))
                .withStyle(ChatFormatting.DARK_GRAY));
        icon.set(DataComponents.LORE, new ItemLore(lore));
        return icon;
    }

    private static void hideName(ItemStack stack) {
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(" ").withStyle(style -> style.withItalic(false)));
    }
}
