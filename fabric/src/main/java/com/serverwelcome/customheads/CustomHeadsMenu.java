package com.serverwelcome.customheads;

import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.prefix.TextParser;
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
 * Menu Custom Heads: GUI a cassa 9x6 vanilla (nessuna mod lato client) con le schede
 * delle categorie in alto, le teste della categoria selezionata al centro (28 per
 * pagina, centrate) e la barra di navigazione in basso.
 *
 * <p>Layout:</p>
 * <ul>
 *   <li>riga 0 (slot 0..8): una scheda per categoria (icona della categoria, nome
 *       oro con prefisso "» " se selezionata, glint; grigia se inattiva); le categorie
 *       sono al massimo 9 e stanno tutte in una riga; gli slot liberi hanno il bordo
 *       ciano e lo sfondo scuro;</li>
 *   <li>righe 1-4 (slot 9..44): cornice ciano ai lati e teste della categoria,
 *       centrate come nel negozio (griglia 4x7 = 28 teste per pagina); se la categoria
 *       è vuota mostra un'icona con il suggerimento per gli admin;</li>
 *   <li>riga 5 (slot 45..53): frecce pagina precedente/successiva (slot 45 e 53) e
 *       libro informativo al centro (slot 49, pagina e conteggi), con accenti ciano.</li>
 * </ul>
 *
 * <p>Tutti i click sono gestiti lato server: scheda → cambia categoria e azzera la
 * pagina; testa → consegna l'oggetto {@code minecraft:player_head} con la texture
 * personalizzata ({@link CustomHeadsManager#giveHead}); frecce → cambiano pagina; ogni
 * altro click è ignorato e {@code quickMoveStack} restituisce vuoto: nessun oggetto
 * della GUI può essere preso o spostato.</p>
 */
public final class CustomHeadsMenu extends ChestMenu {
    public static final int ROWS = 6;
    public static final int SIZE = ROWS * 9;
    public static final int MAX_HEADS_PER_PAGE = 28;
    private static final int CONTENT_COLS = 7;
    private static final int CONTENT_ROWS = 4;
    private static final int PREV_SLOT = 45;
    private static final int INFO_SLOT = 49;
    private static final int NEXT_SLOT = 53;
    private static final int EMPTY_SLOT = 2 * 9 + 4;
    private static final int[] TAB_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8};

    private final SimpleContainer headsContainer;
    private final Map<Integer, HeadCategory> tabBySlot = new HashMap<>();
    private final Map<Integer, CustomHead> headBySlot = new HashMap<>();
    private String currentCategoryId;
    private int page;

    public CustomHeadsMenu(int containerId, Inventory playerInventory, SimpleContainer container, Player player,
            String initialCategoryId) {
        super(MenuType.GENERIC_9x6, containerId, playerInventory, container, ROWS);
        this.headsContainer = container;
        this.currentCategoryId = initialCategoryId;
        refresh(player);
    }

    /**
     * Apre il menu per il player (con controllo modulo e permesso
     * {@code serverwelcome.customheads.use}); {@code rawCategory} {@code null}/vuoto =
     * prima categoria, altrimenti la categoria indicata (errore se inesistente).
     */
    public static boolean open(ServerPlayer player, String rawCategory) {
        if (player == null) {
            return false;
        }
        Lang lang = Lang.forPlayer(player);
        if (!ModuleManager.isActive(ModuleId.CUSTOMHEADS)) {
            send(player, lang, "customheads.err.disabled", ChatFormatting.RED);
            return false;
        }
        List<HeadCategory> categories = CustomHeadsManager.categories();
        if (categories.isEmpty()) {
            send(player, lang, "customheads.err.noCategories", ChatFormatting.RED);
            return false;
        }
        String startId = categories.get(0).id();
        if (rawCategory != null && !rawCategory.isBlank()) {
            HeadCategory category = CustomHeadsManager.findCategory(rawCategory).orElse(null);
            if (category == null) {
                send(player, lang, "customheads.err.unknownCategory", ChatFormatting.RED, rawCategory.trim(),
                        String.join(", ", CustomHeadsManager.categoryIds()));
                SoundService.error(player);
                return false;
            }
            startId = category.id();
        }
        final String initial = startId;
        SimpleContainer container = new SimpleContainer(SIZE);
        Component title = Component.literal(Messages.tr(lang, "customheads.title")).withStyle(ChatFormatting.GOLD);
        player.openMenu(new SimpleMenuProvider(
                (containerId, playerInventory, p) -> new CustomHeadsMenu(containerId, playerInventory, container, p, initial),
                title));
        return true;
    }

    /** Slot delle teste per {@code count} elementi (max 28), centrati nell'area 4x7. */
    static int[] layoutSlots(int count) {
        int shown = Math.max(0, Math.min(count, MAX_HEADS_PER_PAGE));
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

    private static int totalPagesFor(String categoryId) {
        int size = CustomHeadsManager.headsInCategory(categoryId).size();
        return Math.max(1, (size + MAX_HEADS_PER_PAGE - 1) / MAX_HEADS_PER_PAGE);
    }

    /** Ricostruisce cornice, schede, teste, navigazione e li invia al client. */
    public void refresh(Player player) {
        ServerPlayer viewer = player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        Lang lang = Lang.forPlayer(viewer);

        ItemStack background = buildPane(Items.BLACK_STAINED_GLASS_PANE);
        ItemStack border = buildPane(Items.CYAN_STAINED_GLASS_PANE);
        for (int i = 0; i < headsContainer.getContainerSize(); i++) {
            headsContainer.setItem(i, background.copy());
        }
        for (int row = 1; row <= 4; row++) {
            headsContainer.setItem(row * 9, border.copy());
            headsContainer.setItem(row * 9 + 8, border.copy());
        }
        headsContainer.setItem(PREV_SLOT + 1, border.copy());
        headsContainer.setItem(PREV_SLOT + 2, border.copy());
        headsContainer.setItem(PREV_SLOT + 3, border.copy());
        headsContainer.setItem(INFO_SLOT + 1, border.copy());
        headsContainer.setItem(INFO_SLOT + 2, border.copy());
        headsContainer.setItem(INFO_SLOT + 3, border.copy());
        tabBySlot.clear();
        headBySlot.clear();

        List<HeadCategory> categories = CustomHeadsManager.categories();
        if (viewer == null || categories.isEmpty()) {
            broadcastChanges();
            return;
        }
        HeadCategory current = CustomHeadsManager.findCategory(currentCategoryId).orElse(null);
        if (current == null) {
            current = categories.get(0);
            currentCategoryId = current.id();
            page = 0;
        }
        List<CustomHead> inCategory = CustomHeadsManager.headsInCategory(current.id());
        int totalPages = Math.max(1, (inCategory.size() + MAX_HEADS_PER_PAGE - 1) / MAX_HEADS_PER_PAGE);
        if (page >= totalPages) {
            page = totalPages - 1;
        }
        if (page < 0) {
            page = 0;
        }

        int tabs = Math.min(categories.size(), TAB_SLOTS.length);
        for (int i = 0; i < tabs; i++) {
            HeadCategory category = categories.get(i);
            int slot = TAB_SLOTS[i];
            headsContainer.setItem(slot, buildTabIcon(category, category.id().equals(currentCategoryId), lang));
            tabBySlot.put(slot, category);
        }
        if (tabs < TAB_SLOTS.length) {
            headsContainer.setItem(TAB_SLOTS[tabs], border.copy());
            headsContainer.setItem(TAB_SLOTS[TAB_SLOTS.length - 1], border.copy());
        }

        int from = page * MAX_HEADS_PER_PAGE;
        int count = Math.min(inCategory.size() - from, MAX_HEADS_PER_PAGE);
        if (count <= 0) {
            headsContainer.setItem(EMPTY_SLOT, buildEmptyIcon(lang));
        } else {
            int[] slots = layoutSlots(count);
            for (int i = 0; i < count; i++) {
                CustomHead head = inCategory.get(from + i);
                int slot = slots[i];
                headsContainer.setItem(slot, buildHeadIcon(head, current, lang));
                headBySlot.put(slot, head);
            }
        }
        if (page > 0) {
            headsContainer.setItem(PREV_SLOT, buildNavIcon(Items.ARROW, "customheads.page.prev", lang));
        }
        if (page + 1 < totalPages) {
            headsContainer.setItem(NEXT_SLOT, buildNavIcon(Items.SPECTRAL_ARROW, "customheads.page.next", lang));
        }
        headsContainer.setItem(INFO_SLOT, buildInfoIcon(lang, current, inCategory.size(),
                CustomHeadsManager.heads().size(), page, totalPages));
        broadcastChanges();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        // Nessuna chiamata a super.clicked: gli slot della GUI e dell'inventario sono bloccati.
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!ModuleManager.isActive(ModuleId.CUSTOMHEADS)) {
            serverPlayer.closeContainer();
            return;
        }
        if (!CustomHeadsManager.canUse(serverPlayer)) {
            send(serverPlayer, Lang.forPlayer(serverPlayer), "customheads.err.noPermission", ChatFormatting.RED);
            SoundService.error(serverPlayer);
            serverPlayer.closeContainer();
            return;
        }
        boolean changed = false;
        if (slotId >= 0 && slotId < headsContainer.getContainerSize()) {
            HeadCategory tab = tabBySlot.get(slotId);
            if (tab != null) {
                if (!tab.id().equals(currentCategoryId)) {
                    currentCategoryId = tab.id();
                    page = 0;
                }
                SoundService.click(serverPlayer);
                changed = true;
            } else {
                CustomHead head = headBySlot.get(slotId);
                if (head != null) {
                    CustomHeadsManager.giveHead(serverPlayer, head.id());
                } else if (slotId == PREV_SLOT) {
                    if (page > 0) {
                        page--;
                        SoundService.click(serverPlayer);
                        changed = true;
                    }
                } else if (slotId == NEXT_SLOT) {
                    if (page + 1 < totalPagesFor(currentCategoryId)) {
                        page++;
                        SoundService.click(serverPlayer);
                        changed = true;
                    }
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

    // ------------------------------------------------------------------ Icone

    private static ItemStack buildPane(Item item) {
        ItemStack pane = new ItemStack(item);
        pane.set(DataComponents.CUSTOM_NAME, Component.literal(" ").withStyle(style -> style.withItalic(false)));
        return pane;
    }

    private static ItemStack buildTabIcon(HeadCategory category, boolean selected, Lang lang) {
        ItemStack icon = CustomHeadsManager.categoryIcon(category);
        MutableComponent label = TextParser.parseLegacy(category.name());
        MutableComponent name;
        if (selected) {
            name = Component.literal("» ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                    .append(label.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        } else {
            name = label.withStyle(ChatFormatting.GRAY);
        }
        icon.set(DataComponents.CUSTOM_NAME, name.withStyle(style -> style.withItalic(false)));
        icon.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal(Messages.tr(lang, selected ? "customheads.tab.selected" : "customheads.tab.click"))
                        .withStyle(selected ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY))));
        if (selected) {
            icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        return icon;
    }

    private static ItemStack buildHeadIcon(CustomHead head, HeadCategory category, Lang lang) {
        ItemStack icon = CustomHeadsManager.buildHeadStack(head);
        List<Component> lore = List.of(
                Component.literal(Messages.tr(lang, "customheads.head.loreCategory",
                        CustomHeadsManager.plainName(category.name()))).withStyle(ChatFormatting.GRAY),
                Component.literal(Messages.tr(lang, "customheads.head.loreClick")).withStyle(ChatFormatting.GREEN));
        icon.set(DataComponents.LORE, new ItemLore(lore));
        return icon;
    }

    private static ItemStack buildEmptyIcon(Lang lang) {
        ItemStack icon = new ItemStack(Items.BARRIER);
        MutableComponent name = Component.literal(Messages.tr(lang, "customheads.empty.title"))
                .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
        icon.set(DataComponents.CUSTOM_NAME, name.withStyle(style -> style.withItalic(false)));
        icon.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal(Messages.tr(lang, "customheads.empty.lore")).withStyle(ChatFormatting.GRAY))));
        return icon;
    }

    private static ItemStack buildNavIcon(Item item, String key, Lang lang) {
        ItemStack icon = new ItemStack(item);
        MutableComponent name = Component.literal(Messages.tr(lang, key))
                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
        icon.set(DataComponents.CUSTOM_NAME, name.withStyle(style -> style.withItalic(false)));
        return icon;
    }

    private static ItemStack buildInfoIcon(Lang lang, HeadCategory category, int inCategory, int total,
            int page, int totalPages) {
        ItemStack icon = new ItemStack(Items.BOOK);
        MutableComponent name = Component.literal(Messages.tr(lang, "customheads.page", page + 1, totalPages))
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        List<Component> lore = List.of(
                Component.literal(Messages.tr(lang, "customheads.info.category",
                        CustomHeadsManager.plainName(category.name()))).withStyle(ChatFormatting.GRAY),
                Component.literal(Messages.tr(lang, "customheads.info.count", inCategory, total))
                        .withStyle(ChatFormatting.GRAY),
                Component.literal(Messages.tr(lang, "customheads.info.hint")).withStyle(ChatFormatting.DARK_GRAY));
        icon.set(DataComponents.CUSTOM_NAME, name.withStyle(style -> style.withItalic(false)));
        icon.set(DataComponents.LORE, new ItemLore(lore));
        return icon;
    }

    private static void send(ServerPlayer player, Lang lang, String key, ChatFormatting color, Object... args) {
        player.sendSystemMessage(Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(Messages.tr(lang, key, args)).withStyle(color)));
    }
}
