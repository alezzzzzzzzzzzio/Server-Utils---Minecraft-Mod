package com.serverwelcome.shop;

import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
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
 * Negozio generico di Server Utils: GUI a cassa 9x6 (vanilla, nessuna mod lato client)
 * con categorie a schede (riga in alto, slot 0..n) e offerte nella griglia 4x7
 * (slot 10-16, 19-25, 28-34, 37-43), saldo nello slot 49. Sostituisce il vecchio
 * negozio solo-kit: la scheda Kit mostra i kit (stessa logica di prima), le schede Case
 * e TPA mostrano sblocchi e potenziamenti ({@link ShopCatalog}).
 *
 * <p>Tutti i click vengono gestiti lato server: click su una scheda → cambia categoria
 * e aggiorna la GUI; click su un'offerta → {@link ShopOffer#click(ServerPlayer)} (che
 * rivalida l'acquisto) e aggiornamento; ogni altro click è ignorato e
 * {@code quickMoveStack} restituisce vuoto: nessun oggetto può essere preso o spostato.
 * Se l'economia è disattivata lo slot del saldo mostra "Economia disattivata" e le
 * offerte a pagamento non sono acquistabili; i kit gratuiti/già sbloccati restano
 * utilizzabili.</p>
 */
public final class ShopMenu extends ChestMenu {
    public static final int ROWS = 6;
    public static final int SIZE = ROWS * 9;
    private static final int BALANCE_SLOT = 49;
    private static final int[] CONTENT_SLOTS = buildContentSlots();
    private static final int[] TAB_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8};

    private final SimpleContainer shopContainer;
    private final Map<Integer, ShopOffer> offerBySlot = new HashMap<>();
    private final Map<Integer, ShopCategory> tabBySlot = new HashMap<>();
    private ShopCategory currentCategory;

    public ShopMenu(int containerId, Inventory playerInventory, SimpleContainer container, Player player,
            ShopCategory initialCategory) {
        super(MenuType.GENERIC_9x6, containerId, playerInventory, container, ROWS);
        this.shopContainer = container;
        this.currentCategory = initialCategory;
        refresh(player);
    }

    /** Apre il negozio per il player; {@code initialCategory} {@code null} = prima categoria attiva. */
    public static void open(ServerPlayer player, ShopCategory initialCategory) {
        List<ShopCategory> available = ShopCategory.available();
        if (available.isEmpty()) {
            player.sendSystemMessage(Component.literal(Messages.tr(Lang.forPlayer(player), "shop.err.unavailable"))
                    .withStyle(ChatFormatting.RED));
            return;
        }
        ShopCategory start = initialCategory != null && available.contains(initialCategory)
                ? initialCategory : available.get(0);
        SimpleContainer container = new SimpleContainer(SIZE);
        Component title = Component.literal(Messages.tr(Lang.forPlayer(player), "shop.title"));
        player.openMenu(new SimpleMenuProvider(
                (containerId, playerInventory, p) -> new ShopMenu(containerId, playerInventory, container, p, start),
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

    /** Ricostruisce schede, offerte e saldo e invia gli aggiornamenti al client. */
    public void refresh(Player player) {
        ServerPlayer viewer = player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        Lang lang = Lang.forPlayer(viewer);
        ItemStack filler = buildFiller();
        for (int i = 0; i < shopContainer.getContainerSize(); i++) {
            shopContainer.setItem(i, filler.copy());
        }
        offerBySlot.clear();
        tabBySlot.clear();

        List<ShopCategory> available = ShopCategory.available();
        if (viewer == null || available.isEmpty()) {
            shopContainer.setItem(BALANCE_SLOT, buildBalanceIcon(viewer, lang));
            broadcastChanges();
            return;
        }
        if (currentCategory == null || !available.contains(currentCategory)) {
            currentCategory = available.get(0);
        }

        // Schede delle categorie nella riga in alto.
        int tabs = Math.min(available.size(), TAB_SLOTS.length);
        for (int i = 0; i < tabs; i++) {
            ShopCategory category = available.get(i);
            int slot = TAB_SLOTS[i];
            shopContainer.setItem(slot, buildTabIcon(category, category == currentCategory, lang));
            tabBySlot.put(slot, category);
        }

        // Offerte della categoria selezionata.
        List<ShopOffer> offers = ShopCatalog.offers(currentCategory, viewer);
        int shown = Math.min(offers.size(), CONTENT_SLOTS.length);
        for (int i = 0; i < shown; i++) {
            ShopOffer offer = offers.get(i);
            int slot = CONTENT_SLOTS[i];
            shopContainer.setItem(slot, offer.icon(viewer, lang));
            offerBySlot.put(slot, offer);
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
        boolean changed = false;
        if (slotId >= 0 && slotId < shopContainer.getContainerSize()) {
            ShopCategory tab = tabBySlot.get(slotId);
            if (tab != null) {
                currentCategory = tab;
                SoundService.click(serverPlayer);
                changed = true;
            } else {
                ShopOffer offer = offerBySlot.get(slotId);
                if (offer != null) {
                    offer.click(serverPlayer);
                    changed = true;
                }
            }
        }
        if (changed) {
            refresh(serverPlayer);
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

    private static ItemStack buildTabIcon(ShopCategory category, boolean selected, Lang lang) {
        ItemStack icon = new ItemStack(category.icon());
        MutableComponent name = Component.literal(Messages.tr(lang, "shop.category." + category.id()));
        icon.set(DataComponents.CUSTOM_NAME, name.withStyle(style -> style.withItalic(false)
                .withColor(selected ? ChatFormatting.GOLD : ChatFormatting.GRAY)));
        Component loreLine = Component.literal(Messages.tr(lang,
                selected ? "shop.tab.selected" : "shop.tab.click"))
                .withStyle(selected ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY);
        icon.set(DataComponents.LORE, new ItemLore(List.of(loreLine)));
        if (selected) {
            icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
        }
        return icon;
    }

    private static ItemStack buildBalanceIcon(ServerPlayer viewer, Lang lang) {
        boolean economyActive = ModuleManager.isActive(ModuleId.ECONOMY);
        ItemStack icon = new ItemStack(economyActive ? Items.GOLD_INGOT : Items.BARRIER);
        MutableComponent name;
        Component loreLine;
        if (economyActive) {
            double balance = viewer == null ? 0.0 : EconomyManager.getBalance(viewer);
            name = Component.literal(Messages.tr(lang, "shop.balance", EconomyManager.format(balance)));
            loreLine = Component.literal(Messages.tr(lang, "shop.balanceHint")).withStyle(ChatFormatting.GRAY);
        } else {
            name = Component.literal(Messages.tr(lang, "shop.economyDisabled"));
            loreLine = Component.literal(Messages.tr(lang, "shop.economyDisabledHint")).withStyle(ChatFormatting.GRAY);
        }
        icon.set(DataComponents.CUSTOM_NAME, name.withStyle(style -> style.withItalic(false)
                .withColor(economyActive ? ChatFormatting.GOLD : ChatFormatting.RED)));
        icon.set(DataComponents.LORE, new ItemLore(List.of(loreLine)));
        return icon;
    }

    private static void hideName(ItemStack stack) {
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(" ").withStyle(style -> style.withItalic(false)));
    }
}
