package com.serverwelcome.shop;

import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.economy.PurchaseResult;
import com.serverwelcome.kit.Kit;
import com.serverwelcome.kit.KitManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.prefix.TextParser;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.teleport.homes.HomeManager;
import com.serverwelcome.teleport.tpa.TpaManager;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/**
 * Catalogo del negozio: costruisce le offerte per ogni {@link ShopCategory} in base
 * allo stato del player (kit, sblocco Case/TPA, potenziamenti) e gestisce gli acquisti
 * delle funzioni. Tutti gli acquisti passano dai gestori dei moduli
 * ({@link HomeManager}, {@link TpaManager}), che rivalidano stato, modulo ed economia
 * lato server e restituiscono un {@link PurchaseResult}.
 */
public final class ShopCatalog {
    private ShopCatalog() {}

    @FunctionalInterface
    private interface IconBuilder {
        ItemStack build(ServerPlayer viewer, Lang lang);
    }

    @FunctionalInterface
    private interface ClickHandler {
        boolean click(ServerPlayer viewer);
    }

    // ------------------------------------------------------------------
    // API del catalogo
    // ------------------------------------------------------------------

    /** {@code true} se almeno una categoria del negozio è attiva. */
    public static boolean shopAvailable() {
        return !ShopCategory.available().isEmpty();
    }

    /** Offerte della categoria per il player (vuoto se la categoria non è attiva). */
    public static List<ShopOffer> offers(ShopCategory category, ServerPlayer viewer) {
        if (category == null || !category.isAvailable()) {
            return List.of();
        }
        return switch (category) {
            case KITS -> kitOffers(viewer);
            case HOMES -> homeOffers(viewer);
            case TPA -> tpaOffers(viewer);
        };
    }

    /** Tutti gli id delle offerte disponibili per il player nelle categorie attive. */
    public static List<String> availableOfferIds(ServerPlayer viewer) {
        List<String> ids = new ArrayList<>();
        for (ShopCategory category : ShopCategory.available()) {
            for (ShopOffer offer : offers(category, viewer)) {
                ids.add(offer.id());
            }
        }
        return ids;
    }

    /**
     * Cerca un'offerta per id tra le categorie attive (ricostruita sullo stato attuale
     * del player, così un'offerta non più valida non è acquistabile).
     */
    public static Optional<ShopOffer> findOffer(ServerPlayer viewer, String rawId) {
        if (rawId == null) {
            return Optional.empty();
        }
        String wanted = rawId.trim().toLowerCase(Locale.ROOT);
        for (ShopCategory category : ShopCategory.available()) {
            for (ShopOffer offer : offers(category, viewer)) {
                if (offer.id().equalsIgnoreCase(wanted)) {
                    return Optional.of(offer);
                }
            }
        }
        return Optional.empty();
    }

    /** Percorso testuale usato da {@code /shop buy <offerta>} (stessa logica del click in GUI). */
    public static boolean buy(ServerPlayer player, String rawId) {
        String wanted = rawId == null ? "" : rawId.trim().toLowerCase(Locale.ROOT);
        Optional<ShopOffer> offer = findOffer(player, wanted);
        if (offer.isEmpty()) {
            List<String> ids = availableOfferIds(player);
            msg(player, ChatFormatting.RED, "shop.err.unknownOffer", wanted,
                    ids.isEmpty() ? "-" : String.join(", ", ids));
            SoundService.error(player);
            return false;
        }
        return offer.get().click(player);
    }

    // ------------------------------------------------------------------
    // Categoria KITS
    // ------------------------------------------------------------------

    private static List<ShopOffer> kitOffers(ServerPlayer viewer) {
        List<ShopOffer> offers = new ArrayList<>();
        for (Kit kit : KitManager.kits()) {
            offers.add(offer("kit:" + kit.id(),
                    (v, lang) -> buildKitIcon(v, kit, lang),
                    v -> KitManager.useKit(v, kit.id())));
        }
        return offers;
    }

    /**
     * Icona del kit nel negozio: usa l'icona personalizzata se impostata
     * ({@link Kit#iconStack()}), altrimenti il primo oggetto del kit; titolo = displayName,
     * lore = descrizione (se presente) + tipo/prezzo/stato/cooldown/numero oggetti.
     */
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
        // Descrizione personalizzata (dalla 0.28.0): righe grigie non in corsivo, colori legacy supportati.
        if (kit.hasDescription()) {
            for (String rawLine : kit.description().split("\\R")) {
                if (rawLine.isBlank()) {
                    lore.add(Component.empty());
                } else {
                    lore.add(TextParser.parseLegacy(rawLine)
                            .withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)));
                }
            }
            lore.add(Component.empty());
        }
        switch (kit.type()) {
            case FREE -> {
                lore.add(line(lang, ChatFormatting.GREEN, "kit.icon.free"));
                lore.add(line(lang, ChatFormatting.GRAY, "kit.icon.clickClaim"));
            }
            case PERMANENT -> {
                lore.add(line(lang, ChatFormatting.YELLOW, "kit.icon.price", EconomyManager.format(kit.price())));
                boolean owned = viewer != null && KitManager.ownsPermanent(viewer, kit.id());
                if (owned) {
                    lore.add(line(lang, ChatFormatting.GREEN, "kit.icon.unlocked"));
                    lore.add(line(lang, ChatFormatting.GRAY, "kit.icon.clickClaim"));
                } else if (economyActive) {
                    lore.add(line(lang, ChatFormatting.RED, "kit.icon.locked"));
                    lore.add(line(lang, ChatFormatting.GRAY, "kit.icon.clickBuyPermanent"));
                } else {
                    lore.add(line(lang, ChatFormatting.RED, "kit.icon.unavailable"));
                }
            }
            case SINGLE -> {
                lore.add(line(lang, ChatFormatting.YELLOW, "kit.icon.price", EconomyManager.format(kit.price())));
                lore.add(line(lang, ChatFormatting.AQUA, "kit.icon.single"));
                if (economyActive) {
                    lore.add(line(lang, ChatFormatting.GRAY, "kit.icon.clickBuySingle"));
                } else {
                    lore.add(line(lang, ChatFormatting.RED, "kit.icon.unavailable"));
                }
            }
        }
        if (kit.claimsOnFirstJoin()) {
            lore.add(line(lang, ChatFormatting.GOLD, "kit.icon.firstJoin"));
        }
        if (kit.hasCooldown()) {
            lore.add(line(lang, ChatFormatting.GRAY, "kit.icon.cooldown", String.valueOf(kit.cooldownSeconds())));
            if (viewer != null) {
                long remaining = KitManager.cooldownRemainingSeconds(viewer, kit);
                if (remaining > 0) {
                    lore.add(line(lang, ChatFormatting.YELLOW, "kit.icon.cooldownRemaining",
                            String.valueOf(remaining)));
                }
            }
        }
        lore.add(line(lang, ChatFormatting.DARK_GRAY, "kit.icon.items", String.valueOf(kit.items().size())));
        icon.set(DataComponents.LORE, new ItemLore(lore));
        return icon;
    }

    // ------------------------------------------------------------------
    // Categoria HOMES
    // ------------------------------------------------------------------

    private static List<ShopOffer> homeOffers(ServerPlayer viewer) {
        List<ShopOffer> offers = new ArrayList<>();
        if (!ModuleManager.isActive(ModuleId.HOMES)) {
            return offers;
        }
        if (HomeManager.needsUnlock(viewer)) {
            offers.add(offer("homes_unlock",
                    (v, lang) -> buildHomesUnlockIcon(lang),
                    ShopCatalog::purchaseHomesUnlock));
        } else if (HomeManager.canBuySlot(viewer)) {
            offers.add(offer("homes_slot",
                    (v, lang) -> buildHomesSlotIcon(v, lang),
                    ShopCatalog::purchaseHomesSlot));
        } else {
            offers.add(offer("homes_info",
                    (v, lang) -> buildHomesInfoIcon(v, lang),
                    v -> {
                        msg(v, ChatFormatting.YELLOW, "shop.homes.maxInfo",
                                String.valueOf(HomeManager.allowedHomes(v)), String.valueOf(HomeManager.maxHomes()));
                        SoundService.click(v);
                        return false;
                    }));
        }
        return offers;
    }

    private static ItemStack buildHomesUnlockIcon(Lang lang) {
        ItemStack icon = new ItemStack(Items.RED_BED);
        double price = HomeManager.unlockCost();
        List<Component> lore = new ArrayList<>();
        lore.add(line(lang, ChatFormatting.GRAY, "shop.homes.unlock.lore", String.valueOf(HomeManager.initialHomes())));
        lore.add(priceLine(lang, price));
        lore.add(clickLine(lang, price));
        return named(icon, line(lang, ChatFormatting.GOLD, "shop.homes.unlock.name"), lore);
    }

    private static ItemStack buildHomesSlotIcon(ServerPlayer viewer, Lang lang) {
        ItemStack icon = new ItemStack(Items.OAK_DOOR);
        int allowed = HomeManager.allowedHomes(viewer);
        int max = HomeManager.maxHomes();
        double price = HomeManager.nextSlotCost(viewer);
        List<Component> lore = new ArrayList<>();
        lore.add(line(lang, ChatFormatting.GRAY, "shop.homes.slot.lore", String.valueOf(allowed), String.valueOf(max)));
        lore.add(line(lang, ChatFormatting.GRAY, "shop.homes.slot.next",
                String.valueOf(Math.min(max, allowed + 1)), String.valueOf(max)));
        lore.add(priceLine(lang, price));
        lore.add(clickLine(lang, price));
        return named(icon, line(lang, ChatFormatting.GOLD, "shop.homes.slot.name"), lore);
    }

    private static ItemStack buildHomesInfoIcon(ServerPlayer viewer, Lang lang) {
        ItemStack icon = new ItemStack(Items.RED_BED);
        List<Component> lore = List.of(
                line(lang, ChatFormatting.GRAY, "shop.homes.max.lore",
                        String.valueOf(HomeManager.allowedHomes(viewer)), String.valueOf(HomeManager.maxHomes())));
        return named(icon, line(lang, ChatFormatting.GOLD, "shop.homes.max.name"), lore);
    }

    private static boolean purchaseHomesUnlock(ServerPlayer player) {
        PurchaseResult result = HomeManager.purchaseUnlock(player);
        if (!result.ok()) {
            return sendPurchaseError(player, result);
        }
        msg(player, ChatFormatting.GREEN, "shop.buy.homes.unlocked",
                EconomyManager.format(result.price()), EconomyManager.format(result.balance()));
        SoundService.success(player);
        return true;
    }

    private static boolean purchaseHomesSlot(ServerPlayer player) {
        PurchaseResult result = HomeManager.purchaseSlot(player);
        if (!result.ok()) {
            return sendPurchaseError(player, result);
        }
        msg(player, ChatFormatting.GREEN, "shop.buy.homes.slot",
                String.valueOf(HomeManager.allowedHomes(player)), String.valueOf(HomeManager.maxHomes()),
                EconomyManager.format(result.price()), EconomyManager.format(result.balance()));
        SoundService.success(player);
        return true;
    }

    // ------------------------------------------------------------------
    // Categoria TPA
    // ------------------------------------------------------------------

    private static List<ShopOffer> tpaOffers(ServerPlayer viewer) {
        List<ShopOffer> offers = new ArrayList<>();
        if (!ModuleManager.isActive(ModuleId.TPA)) {
            return offers;
        }
        if (TpaManager.needsUnlock(viewer)) {
            offers.add(offer("tpa_unlock",
                    (v, lang) -> buildTpaUnlockIcon(lang),
                    ShopCatalog::purchaseTpaUnlock));
        } else if (TpaManager.canUpgradeCooldown(viewer)) {
            offers.add(offer("tpa_cooldown",
                    (v, lang) -> buildTpaCooldownIcon(v, lang),
                    ShopCatalog::purchaseTpaCooldown));
        } else {
            offers.add(offer("tpa_info",
                    (v, lang) -> buildTpaInfoIcon(v, lang),
                    v -> {
                        msg(v, ChatFormatting.YELLOW, "shop.tpa.minInfo",
                                String.valueOf(TpaManager.effectiveCooldownSeconds(v)));
                        SoundService.click(v);
                        return false;
                    }));
        }
        return offers;
    }

    private static ItemStack buildTpaUnlockIcon(Lang lang) {
        ItemStack icon = new ItemStack(Items.ENDER_PEARL);
        double price = TpaManager.unlockCost();
        List<Component> lore = new ArrayList<>();
        lore.add(line(lang, ChatFormatting.GRAY, "shop.tpa.unlock.lore"));
        lore.add(priceLine(lang, price));
        lore.add(clickLine(lang, price));
        return named(icon, line(lang, ChatFormatting.GOLD, "shop.tpa.unlock.name"), lore);
    }

    private static ItemStack buildTpaCooldownIcon(ServerPlayer viewer, Lang lang) {
        ItemStack icon = new ItemStack(Items.CLOCK);
        double price = TpaManager.nextUpgradeCost(viewer);
        List<Component> lore = new ArrayList<>();
        lore.add(line(lang, ChatFormatting.GRAY, "shop.tpa.cooldown.lore",
                String.valueOf(TpaManager.effectiveCooldownSeconds(viewer))));
        lore.add(line(lang, ChatFormatting.GRAY, "shop.tpa.cooldown.next",
                String.valueOf(TpaManager.nextCooldownSeconds(viewer))));
        lore.add(priceLine(lang, price));
        lore.add(clickLine(lang, price));
        return named(icon, line(lang, ChatFormatting.GOLD, "shop.tpa.cooldown.name"), lore);
    }

    private static ItemStack buildTpaInfoIcon(ServerPlayer viewer, Lang lang) {
        ItemStack icon = new ItemStack(Items.ENDER_PEARL);
        List<Component> lore = List.of(
                line(lang, ChatFormatting.GRAY, "shop.tpa.maxed.lore",
                        String.valueOf(TpaManager.effectiveCooldownSeconds(viewer))));
        return named(icon, line(lang, ChatFormatting.GOLD, "shop.tpa.min.name"), lore);
    }

    private static boolean purchaseTpaUnlock(ServerPlayer player) {
        PurchaseResult result = TpaManager.purchaseUnlock(player);
        if (!result.ok()) {
            return sendPurchaseError(player, result);
        }
        msg(player, ChatFormatting.GREEN, "shop.buy.tpa.unlocked",
                EconomyManager.format(result.price()), EconomyManager.format(result.balance()));
        SoundService.success(player);
        return true;
    }

    private static boolean purchaseTpaCooldown(ServerPlayer player) {
        PurchaseResult result = TpaManager.purchaseCooldownUpgrade(player);
        if (!result.ok()) {
            return sendPurchaseError(player, result);
        }
        msg(player, ChatFormatting.GREEN, "shop.buy.tpa.cooldown",
                String.valueOf(TpaManager.effectiveCooldownSeconds(player)),
                EconomyManager.format(result.price()), EconomyManager.format(result.balance()));
        SoundService.success(player);
        return true;
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    private static ShopOffer offer(String id, IconBuilder icon, ClickHandler click) {
        return new ShopOffer() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public ItemStack icon(ServerPlayer viewer, Lang lang) {
                return icon.build(viewer, lang);
            }

            @Override
            public boolean click(ServerPlayer viewer) {
                return click.click(viewer);
            }
        };
    }

    private static ItemStack named(ItemStack icon, Component name, List<Component> lore) {
        icon.set(DataComponents.CUSTOM_NAME, name.copy().withStyle(style -> style.withItalic(false)));
        icon.set(DataComponents.LORE, new ItemLore(lore));
        return icon;
    }

    private static Component line(Lang lang, ChatFormatting color, String key, Object... args) {
        return Component.literal(Messages.tr(lang, key, args)).withStyle(color);
    }

    private static Component priceLine(Lang lang, double price) {
        if (price <= 0.0) {
            return line(lang, ChatFormatting.YELLOW, "shop.icon.free");
        }
        return line(lang, ChatFormatting.YELLOW, "shop.icon.price", EconomyManager.format(price));
    }

    private static Component clickLine(Lang lang, double price) {
        if (price > 0.0 && !ModuleManager.isActive(ModuleId.ECONOMY)) {
            return line(lang, ChatFormatting.RED, "shop.icon.unavailable");
        }
        return line(lang, ChatFormatting.GRAY, "shop.icon.clickBuy");
    }

    private static boolean sendPurchaseError(ServerPlayer player, PurchaseResult result) {
        String key = switch (result.status()) {
            case ALREADY_OWNED -> "shop.err.alreadyOwned";
            case NO_ACCESS -> "shop.err.noAccess";
            case MAX_REACHED -> "shop.err.maxReached";
            case ECONOMY_DISABLED -> "shop.err.economyDisabled";
            case INSUFFICIENT -> "shop.err.insufficient";
            case MODULE_DISABLED -> "shop.err.moduleDisabled";
            case SAVE_FAILED -> "shop.err.saveFailed";
            case OK -> null;
        };
        if (key == null) {
            return true;
        }
        SoundService.error(player);
        ChatFormatting color = result.status() == PurchaseResult.Status.INSUFFICIENT
                ? ChatFormatting.RED : ChatFormatting.YELLOW;
        if (result.status() == PurchaseResult.Status.INSUFFICIENT) {
            msg(player, color, key, EconomyManager.format(result.price()), EconomyManager.format(result.balance()));
        } else {
            msg(player, color, key);
        }
        return false;
    }

    private static void msg(ServerPlayer player, ChatFormatting color, String key, Object... args) {
        String text = Messages.tr(Lang.forPlayer(player), key, args);
        player.sendSystemMessage(Component.literal(text).withStyle(color));
        ConfigManager.debug("Shop: messaggio a {}: {}", player.getGameProfile().name(), text);
    }
}
