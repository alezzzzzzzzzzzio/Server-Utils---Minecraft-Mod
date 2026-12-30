package com.serverwelcome.customheads;

import com.google.common.collect.LinkedHashMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.compat.ServerContext;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.prefix.TextParser;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * Gestore del modulo Custom Heads: catalogo in memoria, caricamento/salvataggio di
 * {@code config/serverwelcome-customheads.toml}, costruzione delle teste vanilla con
 * texture personalizzata, consegna ai player e modifiche da comando.
 *
 * <p>Le teste sono {@code minecraft:player_head} con il componente
 * {@link DataComponents#PROFILE} ({@link ResolvableProfile} risolto) contenente la
 * proprietà {@code textures}: il client scarica e mostra la skin come per una testa
 * di player normale. Nessun nuovo blocco o oggetto viene registrato.</p>
 *
 * <p>Ogni modifica riscrive il file in formato canonico, lo rilegge e valida: in caso
 * di errore ripristina il contenuto precedente e mantiene il catalogo attuale.</p>
 */
public final class CustomHeadsManager {
    private static final Pattern LEGACY_CODE = Pattern.compile("(?i)[&\u00A7][0-9a-fk-or]");

    private static volatile Path filePath;
    private static volatile CustomHeadsConfig.Catalog catalog = CustomHeadsConfig.defaults();
    private static volatile boolean initialized = false;

    private CustomHeadsManager() {}

    // ------------------------------------------------------------------ Load / reload

    /** Da chiamare all'avvio (dentro {@code ConfigManager.initialize()}): crea/legge il file. */
    public static synchronized void initialize() {
        ensurePath();
        DiskLoad load = loadFromDisk();
        if (!load.ok()) {
            ServerWelcomeMod.LOGGER.error(
                    "Impossibile leggere {}: uso le categorie predefinite in memoria (il file non viene modificato). Causa: {}",
                    filePath, load.error());
            catalog = CustomHeadsConfig.defaults();
            initialized = true;
            return;
        }
        catalog = load.catalog();
        initialized = true;
        if (load.created()) {
            ServerWelcomeMod.LOGGER.info("Creato file Custom Heads predefinito: {}", filePath);
        }
        if (load.upgradedDefaults()) {
            ServerWelcomeMod.LOGGER.info("Custom Heads: aggiunto il catalogo predefinito di {} teste (migrazione file 0.26.0)", catalog.heads().size());
        }
        logWarnings(load.warnings());
        logLoaded("caricate");
    }

    /** Risultato di un reload manuale (usato da {@code /utils heads reload}). */
    public record ReloadOutcome(boolean success, String error, List<String> warnings,
            int heads, int categories) {}

    /** Rilegge il file da disco; in caso di errore mantiene il catalogo precedente. */
    public static synchronized ReloadOutcome reload() {
        ensurePath();
        DiskLoad load = loadFromDisk();
        if (!load.ok()) {
            String message = load.error();
            ServerWelcomeMod.LOGGER.error(
                    "Reload Custom Heads fallita ({}): mantengo i dati precedenti ({} teste, {} categorie). Causa: {}",
                    filePath, catalog.heads().size(), catalog.categories().size(), message);
            return new ReloadOutcome(false, message, List.of(), catalog.heads().size(), catalog.categories().size());
        }
        catalog = load.catalog();
        if (load.created()) {
            ServerWelcomeMod.LOGGER.info("Creato file Custom Heads predefinito: {}", filePath);
        }
        if (load.upgradedDefaults()) {
            ServerWelcomeMod.LOGGER.info("Custom Heads: aggiunto il catalogo predefinito di {} teste (migrazione file 0.26.0)", catalog.heads().size());
        }
        logWarnings(load.warnings());
        logLoaded("ricaricate");
        return new ReloadOutcome(true, null, load.warnings(), catalog.heads().size(), catalog.categories().size());
    }

    /** Variante per {@code /utils reload}: warning/errori da mostrare in console. */
    public static synchronized List<String> reloadFromDisk() {
        ReloadOutcome outcome = reload();
        if (!outcome.success()) {
            return List.of("customheads: " + outcome.error());
        }
        List<String> warnings = new ArrayList<>();
        for (String warning : outcome.warnings()) {
            warnings.add("[" + CustomHeadsConfig.FILE_NAME + "] " + warning);
        }
        return List.copyOf(warnings);
    }

    private static void ensurePath() {
        if (filePath == null) {
            filePath = ServerContext.configDir().resolve(CustomHeadsConfig.FILE_NAME);
        }
    }

    private static void logWarnings(List<String> warnings) {
        for (String warning : warnings) {
            ServerWelcomeMod.LOGGER.warn("[{}] {}", CustomHeadsConfig.FILE_NAME, warning);
        }
    }

    private static void logLoaded(String action) {
        CustomHeadsConfig.Catalog current = catalog;
        ServerWelcomeMod.LOGGER.info("Custom Heads {}: {} teste in {} categorie ({})", action,
                current.heads().size(), current.categories().size(), String.join(", ", categoryIds()));
    }

    public static boolean isInitialized() {
        return initialized;
    }

    /** Riassunto per il log di {@code /utils reload}. */
    public static String summary() {
        CustomHeadsConfig.Catalog current = catalog;
        return current.heads().size() + " teste in " + current.categories().size() + " categorie";
    }

    private record DiskLoad(CustomHeadsConfig.Catalog catalog, boolean created, boolean upgradedDefaults,
            List<String> warnings, String error) {
        boolean ok() {
            return error == null;
        }
    }

    private static DiskLoad loadFromDisk() {
        try {
            CustomHeadsConfig.LoadResult result = CustomHeadsConfig.loadOrCreate(filePath);
            return new DiskLoad(result.catalog(), result.created(), result.upgradedDefaults(), result.warnings(), null);
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.debug("Dettaglio errore lettura {}: {}", filePath, e.toString());
            return new DiskLoad(CustomHeadsConfig.defaults(), false, false, List.of(), compactMessage(e));
        }
    }

    // ------------------------------------------------------------------ Catalogo (lettura)

    public static List<HeadCategory> categories() {
        return catalog.categories();
    }

    public static List<CustomHead> heads() {
        return catalog.heads();
    }

    public static List<String> categoryIds() {
        return categories().stream().map(HeadCategory::id).toList();
    }

    public static List<String> headIds() {
        return heads().stream().map(CustomHead::id).toList();
    }

    public static Optional<HeadCategory> findCategory(String rawId) {
        if (rawId == null) {
            return Optional.empty();
        }
        String wanted = rawId.trim().toLowerCase(Locale.ROOT);
        for (HeadCategory category : categories()) {
            if (category.id().equals(wanted)) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }

    public static Optional<CustomHead> findHead(String rawId) {
        if (rawId == null) {
            return Optional.empty();
        }
        String wanted = rawId.trim().toLowerCase(Locale.ROOT);
        for (CustomHead head : heads()) {
            if (head.id().equals(wanted)) {
                return Optional.of(head);
            }
        }
        return Optional.empty();
    }

    public static List<CustomHead> headsInCategory(String categoryId) {
        if (categoryId == null) {
            return List.of();
        }
        return heads().stream().filter(head -> head.category().equals(categoryId)).toList();
    }

    public static long headsInCategoryCount(String categoryId) {
        if (categoryId == null) {
            return 0;
        }
        return heads().stream().filter(head -> head.category().equals(categoryId)).count();
    }

    public static boolean canUse(ServerPlayer player) {
        return player != null && PermissionManager.canUseCustomHeads(player);
    }

    // ------------------------------------------------------------------ Item / testa vanilla

    /** Nome profilo sicuro (lettere/numeri/underscore, max 16) ricavato dal nome visualizzato. */
    public static String profileName(CustomHead head) {
        String plain = plainName(head.name()).replaceAll("[^A-Za-z0-9_]", "");
        if (plain.isEmpty()) {
            plain = "CustomHead";
        }
        return plain.length() > 16 ? plain.substring(0, 16) : plain;
    }

    /** UUID deterministico da id + texture: texture diverse non condividono la cache skin del client. */
    private static UUID headUuid(CustomHead head) {
        String key = "serverwelcome:customhead:" + head.id() + ":" + head.texture();
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Crea l'oggetto {@code minecraft:player_head} con profilo risolto (proprietà
     * {@code textures}) e nome personalizzato: è la testa che il player riceve dal menu.
     */
    public static ItemStack buildHeadStack(CustomHead head) {
        LinkedHashMultimap<String, Property> properties = LinkedHashMultimap.create();
        properties.put("textures", new Property("textures", head.texture()));
        GameProfile profile = new GameProfile(headUuid(head), profileName(head), new PropertyMap(properties));
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
        stack.set(DataComponents.CUSTOM_NAME,
                TextParser.parseLegacy(head.name()).withStyle(style -> style.withItalic(false)));
        return stack;
    }

    /** Icona della scheda di categoria (fallback {@code minecraft:chest} se l'oggetto non esiste). */
    public static ItemStack categoryIcon(HeadCategory category) {
        Identifier id = Identifier.tryParse(category.icon());
        if (id != null) {
            Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            if (item != null && item != Items.AIR) {
                return new ItemStack(item);
            }
        }
        return new ItemStack(Items.CHEST);
    }

    // ------------------------------------------------------------------ Consegna teste

    /** Consegna una testa per id (usata dal click nel menu); errori inviati al player. */
    public static boolean giveHead(ServerPlayer player, String rawHeadId) {
        if (player == null) {
            return false;
        }
        if (!ModuleManager.isActive(ModuleId.CUSTOMHEADS)) {
            message(player, ChatFormatting.RED, "customheads.err.disabled");
            SoundService.error(player);
            return false;
        }
        String wanted = rawHeadId == null ? "" : rawHeadId.trim();
        Optional<CustomHead> head = findHead(wanted);
        if (head.isEmpty()) {
            String available = headIds().isEmpty() ? "-" : String.join(", ", headIds());
            message(player, ChatFormatting.RED, "customheads.err.headNotFound", wanted, available);
            SoundService.error(player);
            return false;
        }
        giveHeadItem(player, head.get());
        return true;
    }

    /** Dà l'oggetto testa al player (inventario, oppure a terra se pieno) con messaggio e suono. */
    public static void giveHeadItem(ServerPlayer player, CustomHead head) {
        if (player == null || head == null) {
            return;
        }
        ItemStack stack = buildHeadStack(head);
        boolean added = player.getInventory().add(stack);
        if (!added && !stack.isEmpty()) {
            player.drop(stack, false);
            message(player, ChatFormatting.YELLOW, "customheads.giveDropped");
        }
        message(player, ChatFormatting.GREEN, "customheads.given", plainName(head.name()));
        SoundService.claim(player);
    }

    // ------------------------------------------------------------------ Modifiche (admin)

    public enum MutationStatus {
        OK,
        INVALID_ID,
        INVALID_NAME,
        ALREADY_EXISTS,
        NOT_FOUND,
        CATEGORY_NOT_FOUND,
        CATEGORY_NOT_EMPTY,
        LAST_CATEGORY,
        CATEGORY_LIMIT,
        HEAD_LIMIT,
        INVALID_TEXTURE,
        INVALID_ICON,
        SAVE_FAILED
    }

    public record MutationResult(MutationStatus status, String detail, List<String> warnings) {
        public boolean ok() {
            return status == MutationStatus.OK;
        }

        static MutationResult ok(List<String> warnings) {
            return new MutationResult(MutationStatus.OK, null, warnings == null ? List.of() : List.copyOf(warnings));
        }

        static MutationResult error(MutationStatus status, String detail) {
            return new MutationResult(status, detail == null ? "" : detail, List.of());
        }
    }

    public static synchronized MutationResult addHead(String rawId, String rawCategory, String rawTexture, String rawName) {
        String id = normalizeId(rawId);
        if (id == null) {
            return MutationResult.error(MutationStatus.INVALID_ID, safeTrim(rawId));
        }
        if (findHead(id).isPresent()) {
            return MutationResult.error(MutationStatus.ALREADY_EXISTS, id);
        }
        String categoryId = normalizeId(rawCategory);
        if (categoryId == null || findCategory(categoryId).isEmpty()) {
            return MutationResult.error(MutationStatus.CATEGORY_NOT_FOUND, safeTrim(rawCategory));
        }
        String texture = HeadTextures.normalize(rawTexture);
        if (texture == null) {
            return MutationResult.error(MutationStatus.INVALID_TEXTURE, "");
        }
        String name = normalizeName(rawName == null || rawName.isBlank() ? id : rawName);
        if (name == null) {
            return MutationResult.error(MutationStatus.INVALID_NAME, String.valueOf(CustomHeadsConfig.MAX_NAME_LENGTH));
        }
        if (catalog.heads().size() >= CustomHeadsConfig.MAX_HEADS) {
            return MutationResult.error(MutationStatus.HEAD_LIMIT, String.valueOf(CustomHeadsConfig.MAX_HEADS));
        }
        List<CustomHead> next = new ArrayList<>(catalog.heads());
        next.add(new CustomHead(id, name, categoryId, texture));
        return writeAndReload(catalog.categories(), next, "aggiunta testa '" + id + "' (" + plainName(name) + ")");
    }

    public static synchronized MutationResult removeHead(String rawId) {
        String id = normalizeId(rawId);
        Optional<CustomHead> existing = id == null ? Optional.empty() : findHead(id);
        if (existing.isEmpty()) {
            return MutationResult.error(MutationStatus.NOT_FOUND, safeTrim(rawId));
        }
        List<CustomHead> next = new ArrayList<>(catalog.heads());
        next.removeIf(head -> head.id().equals(id));
        return writeAndReload(catalog.categories(), next, "rimossa testa '" + id + "'");
    }

    public static synchronized MutationResult renameHead(String rawId, String rawName) {
        String id = normalizeId(rawId);
        Optional<CustomHead> existing = id == null ? Optional.empty() : findHead(id);
        if (existing.isEmpty()) {
            return MutationResult.error(MutationStatus.NOT_FOUND, safeTrim(rawId));
        }
        String name = normalizeName(rawName);
        if (name == null) {
            return MutationResult.error(MutationStatus.INVALID_NAME, String.valueOf(CustomHeadsConfig.MAX_NAME_LENGTH));
        }
        CustomHead old = existing.get();
        if (old.name().equals(name)) {
            return MutationResult.ok(List.of());
        }
        List<CustomHead> next = new ArrayList<>(catalog.heads());
        next.replaceAll(head -> head.id().equals(id)
                ? new CustomHead(head.id(), name, head.category(), head.texture()) : head);
        return writeAndReload(catalog.categories(), next, "rinominata testa '" + id + "' in '" + plainName(name) + "'");
    }

    public static synchronized MutationResult setHeadTexture(String rawId, String rawTexture) {
        String id = normalizeId(rawId);
        Optional<CustomHead> existing = id == null ? Optional.empty() : findHead(id);
        if (existing.isEmpty()) {
            return MutationResult.error(MutationStatus.NOT_FOUND, safeTrim(rawId));
        }
        String texture = HeadTextures.normalize(rawTexture);
        if (texture == null) {
            return MutationResult.error(MutationStatus.INVALID_TEXTURE, "");
        }
        CustomHead old = existing.get();
        if (old.texture().equals(texture)) {
            return MutationResult.ok(List.of());
        }
        List<CustomHead> next = new ArrayList<>(catalog.heads());
        next.replaceAll(head -> head.id().equals(id)
                ? new CustomHead(head.id(), head.name(), head.category(), texture) : head);
        return writeAndReload(catalog.categories(), next, "aggiornata texture della testa '" + id + "'");
    }

    public static synchronized MutationResult setHeadCategory(String rawId, String rawCategory) {
        String id = normalizeId(rawId);
        Optional<CustomHead> existing = id == null ? Optional.empty() : findHead(id);
        if (existing.isEmpty()) {
            return MutationResult.error(MutationStatus.NOT_FOUND, safeTrim(rawId));
        }
        String categoryId = normalizeId(rawCategory);
        if (categoryId == null || findCategory(categoryId).isEmpty()) {
            return MutationResult.error(MutationStatus.CATEGORY_NOT_FOUND, safeTrim(rawCategory));
        }
        CustomHead old = existing.get();
        if (old.category().equals(categoryId)) {
            return MutationResult.ok(List.of());
        }
        List<CustomHead> next = new ArrayList<>(catalog.heads());
        next.replaceAll(head -> head.id().equals(id)
                ? new CustomHead(head.id(), head.name(), categoryId, head.texture()) : head);
        return writeAndReload(catalog.categories(), next, "spostata testa '" + id + "' nella categoria '" + categoryId + "'");
    }

    public static synchronized MutationResult addCategory(String rawId, String rawName) {
        String id = normalizeId(rawId);
        if (id == null) {
            return MutationResult.error(MutationStatus.INVALID_ID, safeTrim(rawId));
        }
        if (findCategory(id).isPresent()) {
            return MutationResult.error(MutationStatus.ALREADY_EXISTS, id);
        }
        if (catalog.categories().size() >= CustomHeadsConfig.MAX_CATEGORIES) {
            return MutationResult.error(MutationStatus.CATEGORY_LIMIT, String.valueOf(CustomHeadsConfig.MAX_CATEGORIES));
        }
        String name = normalizeName(rawName == null || rawName.isBlank() ? id : rawName);
        if (name == null) {
            return MutationResult.error(MutationStatus.INVALID_NAME, String.valueOf(CustomHeadsConfig.MAX_NAME_LENGTH));
        }
        List<HeadCategory> next = new ArrayList<>(catalog.categories());
        next.add(new HeadCategory(id, name, HeadCategory.DEFAULT_ICON));
        return writeAndReload(next, catalog.heads(), "aggiunta categoria '" + id + "' (" + plainName(name) + ")");
    }

    public static synchronized MutationResult renameCategory(String rawId, String rawName) {
        String id = normalizeId(rawId);
        Optional<HeadCategory> existing = id == null ? Optional.empty() : findCategory(id);
        if (existing.isEmpty()) {
            return MutationResult.error(MutationStatus.NOT_FOUND, safeTrim(rawId));
        }
        String name = normalizeName(rawName);
        if (name == null) {
            return MutationResult.error(MutationStatus.INVALID_NAME, String.valueOf(CustomHeadsConfig.MAX_NAME_LENGTH));
        }
        HeadCategory old = existing.get();
        if (old.name().equals(name)) {
            return MutationResult.ok(List.of());
        }
        List<HeadCategory> next = new ArrayList<>(catalog.categories());
        next.replaceAll(category -> category.id().equals(id)
                ? new HeadCategory(category.id(), name, category.icon()) : category);
        return writeAndReload(next, catalog.heads(), "rinominata categoria '" + id + "' in '" + plainName(name) + "'");
    }

    public static synchronized MutationResult setCategoryIcon(String rawId, String rawIcon) {
        String id = normalizeId(rawId);
        Optional<HeadCategory> existing = id == null ? Optional.empty() : findCategory(id);
        if (existing.isEmpty()) {
            return MutationResult.error(MutationStatus.NOT_FOUND, safeTrim(rawId));
        }
        String raw = safeTrim(rawIcon);
        Identifier parsed = Identifier.tryParse(raw);
        Item item = parsed == null ? null : BuiltInRegistries.ITEM.getOptional(parsed).orElse(null);
        if (parsed == null || item == null || item == Items.AIR) {
            return MutationResult.error(MutationStatus.INVALID_ICON, raw);
        }
        String icon = parsed.toString();
        HeadCategory old = existing.get();
        if (old.icon().equals(icon)) {
            return MutationResult.ok(List.of());
        }
        List<HeadCategory> next = new ArrayList<>(catalog.categories());
        next.replaceAll(category -> category.id().equals(id)
                ? new HeadCategory(category.id(), category.name(), icon) : category);
        return writeAndReload(next, catalog.heads(), "impostata icona categoria '" + id + "' a " + icon);
    }

    public static synchronized MutationResult removeCategory(String rawId) {
        String id = normalizeId(rawId);
        Optional<HeadCategory> existing = id == null ? Optional.empty() : findCategory(id);
        if (existing.isEmpty()) {
            return MutationResult.error(MutationStatus.NOT_FOUND, safeTrim(rawId));
        }
        long inCategory = headsInCategoryCount(id);
        if (inCategory > 0) {
            return MutationResult.error(MutationStatus.CATEGORY_NOT_EMPTY, String.valueOf(inCategory));
        }
        if (catalog.categories().size() <= 1) {
            return MutationResult.error(MutationStatus.LAST_CATEGORY, "");
        }
        List<HeadCategory> next = new ArrayList<>(catalog.categories());
        next.removeIf(category -> category.id().equals(id));
        return writeAndReload(next, catalog.heads(), "rimossa categoria '" + id + "'");
    }

    /** Sposta la categoria di {@code delta} posizioni (-1 su, +1 giù); agli estremi non cambia nulla. */
    public static synchronized MutationResult moveCategory(String rawId, int delta) {
        String id = normalizeId(rawId);
        Optional<HeadCategory> existing = id == null ? Optional.empty() : findCategory(id);
        if (existing.isEmpty()) {
            return MutationResult.error(MutationStatus.NOT_FOUND, safeTrim(rawId));
        }
        List<HeadCategory> next = new ArrayList<>(catalog.categories());
        int index = next.indexOf(existing.get());
        int target = Math.max(0, Math.min(next.size() - 1, index + Integer.signum(delta)));
        if (target == index) {
            return MutationResult.ok(List.of());
        }
        HeadCategory moved = next.remove(index);
        next.add(target, moved);
        return writeAndReload(next, catalog.heads(), "spostata categoria '" + id + "' in posizione " + (target + 1));
    }

    private static MutationResult writeAndReload(List<HeadCategory> nextCategories, List<CustomHead> nextHeads,
            String action) {
        ensurePath();
        byte[] backup = null;
        try {
            if (Files.exists(filePath)) {
                backup = Files.readAllBytes(filePath);
            }
        } catch (IOException e) {
            String message = compactMessage(e);
            ServerWelcomeMod.LOGGER.error("Custom Heads: impossibile leggere {} prima della modifica: {}", filePath, message);
            return MutationResult.error(MutationStatus.SAVE_FAILED, message);
        }
        try {
            CustomHeadsConfig.save(filePath, new CustomHeadsConfig.Catalog(nextCategories, nextHeads));
        } catch (Exception e) {
            String message = compactMessage(e);
            ServerWelcomeMod.LOGGER.error("Salvataggio di {} fallito ({}): {}", filePath, action, message);
            return MutationResult.error(MutationStatus.SAVE_FAILED, message);
        }
        DiskLoad check = loadFromDisk();
        if (!check.ok()) {
            try {
                if (backup != null) {
                    Files.write(filePath, backup);
                }
            } catch (IOException restoreError) {
                ServerWelcomeMod.LOGGER.error("Ripristino di {} fallito dopo modifica non valida: {}",
                        filePath, restoreError.toString());
            }
            ServerWelcomeMod.LOGGER.error("File Custom Heads non valido dopo la modifica ({}), ripristinato: {}",
                    action, check.error());
            return MutationResult.error(MutationStatus.SAVE_FAILED, check.error());
        }
        catalog = check.catalog();
        logWarnings(check.warnings());
        ServerWelcomeMod.LOGGER.info("Custom Heads: {}", action);
        return MutationResult.ok(check.warnings());
    }

    // ------------------------------------------------------------------ Modulo / menu

    /** Chiude i menu Custom Heads aperti (usato quando il modulo viene disattivato). */
    public static void closeOpenMenus(MinecraftServer server) {
        if (server == null || server.getPlayerList() == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof CustomHeadsMenu) {
                player.closeContainer();
            }
        }
    }

    public static void onModuleStateChanged(MinecraftServer server, boolean enabled) {
        if (!enabled) {
            closeOpenMenus(server);
            ServerWelcomeMod.LOGGER.info("Custom Heads: modulo disattivato (menu chiusi, dati intatti)");
            return;
        }
        ServerWelcomeMod.LOGGER.info("Custom Heads: modulo attivato ({} teste in {} categorie)",
                catalog.heads().size(), catalog.categories().size());
    }

    // ------------------------------------------------------------------ Helper

    /** Rimuove i codici colore legacy da un nome per messaggi e log in testo semplice. */
    public static String plainName(String name) {
        return name == null ? "" : LEGACY_CODE.matcher(name).replaceAll("");
    }

    private static String normalizeId(String raw) {
        if (raw == null) {
            return null;
        }
        String id = raw.trim().toLowerCase(Locale.ROOT);
        return CustomHeadsConfig.ID_PATTERN.matcher(id).matches() ? id : null;
    }

    private static String normalizeName(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.trim();
        if (name.isEmpty() || name.length() > CustomHeadsConfig.MAX_NAME_LENGTH
                || plainName(name).trim().isEmpty()) {
            return null;
        }
        return name;
    }

    private static String safeTrim(String raw) {
        return raw == null ? "" : raw.trim();
    }

    private static String compactMessage(Throwable e) {
        String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        return message.replace('\r', ' ').replace('\n', ' ').replaceAll(" {2,}", " ").trim();
    }

    private static void message(ServerPlayer player, ChatFormatting color, String key, Object... args) {
        String text = Messages.tr(Lang.forPlayer(player), key, args);
        player.sendSystemMessage(Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)));
    }
}
