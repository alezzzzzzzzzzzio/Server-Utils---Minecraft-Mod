package com.serverwelcome.shop;

import com.serverwelcome.customheads.CustomHead;
import com.serverwelcome.customheads.CustomHeadsDefaults;
import com.serverwelcome.customheads.CustomHeadsManager;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/**
 * Negozio generico di Server Utils: GUI a cassa 9x6 (vanilla, nessuna mod lato client)
 * con tema scuro e accenti ciano.
 *
 * <p>Layout:</p>
 * <ul>
 *   <li>riga 0 (slot 0..8): schede delle categorie attive a sinistra come teste
 *       personalizzate (Custom Heads: icona della categoria, fallback all'oggetto icona;
 *       la selezionata ha glint, nome oro in grassetto, prefisso "» " e lore "Categoria
 *       selezionata"; le inattive nome grigio e lore "Clicca per aprire questa categoria"),
 *       separatore ciano dopo l'ultima scheda, icona della categoria attiva al centro
 *       (slot 4, non cliccabile) e cornice ciano nell'ultimo slot;</li>
 *   <li>righe 1-4 (slot 9..44): area offerte con cornice ciano ai lati e sfondo scuro;
 *       le offerte vengono centrate (orizzontalmente e verticalmente) nello spazio
 *       disponibile: 1 offerta al centro, poche offerte in riga al centro, fino a
 *       28 offerte nella griglia 4x7;</li>
 *   <li>riga 5 (slot 45..53): saldo nello slot 49 (lingotto d'oro; barriera con
 *       "Economia disattivata" se il modulo economy è spento) con due accenti ciano
 *       negli slot 48 e 50.</li>
 * </ul>
 *
 * <p>Tutti i click vengono gestiti lato server: click su una scheda → cambia categoria
 * e aggiorna la GUI; click su un'offerta → {@link ShopOffer#click(ServerPlayer)} (che
 * rivalida l'acquisto) e aggiornamento; ogni altro click è ignorato e
 * {@code quickMoveStack} restituisce vuoto: nessun oggetto può essere preso o spostato.</p>
 */
public final class ShopMenu extends ChestMenu {
    public static final int ROWS = 6;
    public static final int SIZE = ROWS * 9;
    private static final int BALANCE_SLOT = 49;
    private static final int CATEGORY_HEADER_SLOT = 4;
    private static final int CONTENT_COLS = 7;
    private static final int CONTENT_ROWS = 4;
    private static final int MAX_OFFERS = CONTENT_COLS * CONTENT_ROWS;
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
        Component title = Component.literal(Messages.tr(Lang.forPlayer(player), "shop.title"))
                .withStyle(ChatFormatting.GOLD);
        player.openMenu(new SimpleMenuProvider(
                (containerId, playerInventory, p) -> new ShopMenu(containerId, playerInventory, container, p, start),
                title));
    }

    /**
     * Slot delle offerte per {@code count} elementi (max 28), centrati nell'area
     * contenuti (righe 1-4, colonne 1-7): le righe vengono centrate verticalmente e
     * ogni riga orizzontalmente.
     */
    static int[] layoutSlots(int count) {
        int shown = Math.max(0, Math.min(count, MAX_OFFERS));
        if (shown == 0) {
            return new int[0];
        }
        int rows = (shown + CONTENT_COLS - 1) / CONTENT_COLS;
        int startRow = 1 + (CONTENT_ROWS - rows) / 2;
        int[] slots = new int[shown];
        int index = 0;
        for (int row = 0; row < rows; row++) {
            int inRow = Math.min(CONTENT_COLS, shown - index);
            int startCol = 1 + (CONTENT_COLS - inRow) / 2;
            for (int i = 0; i < inRow; i++) {
                slots[index++] = (startRow + row) * 9 + (startCol + i);
            }
        }
        return slots;
    }

    /** Ricostruisce cornice, schede, offerte e saldo e invia gli aggiornamenti al client. */
    public void refresh(Player player) {
        ServerPlayer viewer = player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        Lang lang = Lang.forPlayer(viewer);

        ItemStack background = buildPane(Items.BLACK_STAINED_GLASS_PANE);
        ItemStack border = buildPane(Items.CYAN_STAINED_GLASS_PANE);
        for (int i = 0; i < shopContainer.getContainerSize(); i++) {
            shopContainer.setItem(i, background.copy());
        }
        // Cornice laterale dell'area offerte (righe 1-4, colonne 0 e 8) e accenti del saldo.
        for (int row = 1; row <= 4; row++) {
            shopContainer.setItem(row * 9, border.copy());
            shopContainer.setItem(row * 9 + 8, border.copy());
        }
        shopContainer.setItem(BALANCE_SLOT - 1, border.copy());
        shopContainer.setItem(BALANCE_SLOT + 1, border.copy());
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

        // Schede in alto a sinistra + separatore ciano dopo l'ultima scheda + angolo destro.
        int tabs = Math.min(available.size(), TAB_SLOTS.length);
        for (int i = 0; i < tabs; i++) {
            ShopCategory category = available.get(i);
            int slot = TAB_SLOTS[i];
            shopContainer.setItem(slot, buildTabIcon(category, category == currentCategory, lang));
            tabBySlot.put(slot, category);
        }
        if (tabs < TAB_SLOTS.length) {
            shopContainer.setItem(TAB_SLOTS[tabs], border.copy());
            shopContainer.setItem(TAB_SLOTS[TAB_SLOTS.length - 1], border.copy());
        }
        // Indicatore centrale della categoria attuale (icona della categoria, non cliccabile).
        if (!tabBySlot.containsKey(CATEGORY_HEADER_SLOT)) {
            shopContainer.setItem(CATEGORY_HEADER_SLOT, buildCategoryHeaderIcon(currentCategory, lang));
        }

        // Offerte della categoria selezionata, centrate nell'area contenuti.
        List<ShopOffer> offers = ShopCatalog.offers(currentCategory, viewer);
        int shown = Math.min(offers.size(), MAX_OFFERS);
        int[] slots = layoutSlots(shown);
        for (int i = 0; i < shown; i++) {
            ShopOffer offer = offers.get(i);
            int slot = slots[i];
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

    private static ItemStack buildPane(Item item) {
        ItemStack pane = new ItemStack(item);
        pane.set(DataComponents.CUSTOM_NAME, Component.literal(" ").withStyle(style -> style.withItalic(false)));
        return pane;
    }

    /** Testa della categoria dal catalogo Custom Heads, con fallback alle teste predefinite. */
    private static ItemStack buildCategoryHead(ShopCategory category) {
        String headId = category.headId();
        if (headId != null) {
            CustomHead head = CustomHeadsManager.findHead(headId).orElse(null);
            if (head == null) {
                head = CustomHeadsDefaults.heads().stream()
                        .filter(candidate -> candidate.id().equals(headId))
                        .findFirst().orElse(null);
            }
            if (head != null) {
                return CustomHeadsManager.buildHeadStack(head);
            }
        }
        return new ItemStack(category.icon());
    }

    private static ItemStack buildTabIcon(ShopCategory category, boolean selected, Lang lang) {
        // Scheda = testa personalizzata della categoria (Custom Heads) con nome, lore e
        // glint quando selezionata; nessun pannello di vetro come icona delle sezioni.
        ItemStack icon = buildCategoryHead(category);
        MutableComponent label = Component.literal(Messages.tr(lang, "shop.category." + category.id()));
        MutableComponent name;
        if (selected) {
            name = Component.literal("» ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                    .append(label.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        } else {
            name = label.withStyle(ChatFormatting.GRAY);
        }
        icon.set(DataComponents.CUSTOM_NAME, name.withStyle(style -> style.withItalic(false)));
        Component loreLine = Component.literal(Messages.tr(lang,
                selected ? "shop.tab.selected" : "shop.tab.click"))
                .withStyle(selected ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY);
        icon.set(DataComponents.LORE, new ItemLore(List.of(loreLine)));
        if (selected) {
            icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        return icon;
    }

    private static ItemStack buildCategoryHeaderIcon(ShopCategory category, Lang lang) {
        // Icona della categoria attiva al centro della barra superiore (non cliccabile).
        ItemStack icon = new ItemStack(category.icon());
        MutableComponent name = Component.literal(Messages.tr(lang, "shop.category." + category.id()))
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        icon.set(DataComponents.CUSTOM_NAME, name.withStyle(style -> style.withItalic(false)));
        icon.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal(Messages.tr(lang, "shop.tab.selected")).withStyle(ChatFormatting.GREEN))));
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
}
