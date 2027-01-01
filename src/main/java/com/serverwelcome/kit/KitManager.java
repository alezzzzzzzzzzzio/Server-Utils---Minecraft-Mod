package com.serverwelcome.kit;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.KitsConfig;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.InternalGroups;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Gestore dei kit: caricamento/salvataggio in {@code config/serverwelcome-kits.toml},
 * creazione/modifica da comando, riscatto e acquisto (con l'economia esistente),
 * negozio GUI ({@link com.serverwelcome.shop.ShopMenu}, scheda Kit).
 *
 * <p>Tipi di kit ({@link KitType}): {@code free} (gratis, riscattabile sempre),
 * {@code permanent} (si paga una volta e resta sbloccato per sempre; stato salvato in
 * {@code PlayerPersisted} sotto {@code serverwelcome:kits}), {@code single} (si paga
 * ogni volta: ogni acquisto consegna il kit una volta, senza stato salvato).</p>
 *
 * <p>Al primo acquisto/riscatto gli oggetti vengono aggiunti all'inventario del player;
 * se l'inventario è pieno il resto viene fatto cadere ai suoi piedi.</p>
 *
 * <p><b>Cooldown</b> (dalla 0.20.0): ogni kit può avere un {@code cooldownSeconds} proprio
 * (0 = nessun cooldown). Dopo ogni consegna riuscita (riscatto o acquisto, non {@code give}
 * admin) il player deve attendere il cooldown del kit prima di poterlo riscattare o
 * acquistare di nuovo. La scadenza è salvata per player in {@code PlayerPersisted} sotto
 * {@code serverwelcome:kit_cooldowns} (kitId → epoch millis), quindi sopravvive a logout e
 * riavvii del server; i kit con cooldown 0 non scrivono nulla.</p>
 *
 * <p><b>Personalizzazione</b> (dalla 0.28.0): nome ({@code displayname}), descrizione
 * ({@code description}) e icona del negozio ({@code icon}). Descrizione e icona sono
 * opzionali (campi {@code description} e {@code icon} in {@code serverwelcome-kits.toml});
 * senza icona il negozio usa il primo oggetto del kit.</p>
 *
 * <p><b>Primo join</b> (dalla 0.28.0): un kit può avere {@code firstJoin = true}
 * ({@code /utils kit firstjoin <id> on|off}); in tal caso viene riscattato
 * automaticamente al primo join del player (una sola volta, flag
 * {@code serverwelcome:kit_first_join} in {@code PlayerPersisted}). Dopo il riscatto
 * vale il cooldown del kit: il player deve attendere la sua scadenza prima di poterlo
 * riscattare di nuovo. I kit {@code permanent} riscattati al primo join vengono anche
 * marcati come sbloccati; i kit {@code single} restano acquistabili singolarmente.</p>
 *
 * <p><b>Moduli</b>: con il modulo {@code kits} disattivato riscatto e acquisto vengono
 * rifiutati (i comandi sono già esclusi dall'albero). Il modulo {@code kits} dipende in
 * modo opzionale da {@code economy}: senza economia restano disponibili i kit gratuiti e
 * i permanenti già sbloccati, mentre l'acquisto/sblocco dei kit a pagamento viene
 * rifiutato con un messaggio dedicato; sblocchi e saldi non vengono toccati e tornano
 * operativi quando l'economia viene riattivata.</p>
 */
public final class KitManager {
    /** Chiave nel persistent data del player (dentro PlayerPersisted): compound dei kit permanenti sbloccati. */
    public static final String KEY_KITS = "serverwelcome:kits";
    /** Chiave nel persistent data del player (dentro PlayerPersisted): compound kitId → scadenza cooldown (epoch ms). */
    public static final String KEY_KIT_COOLDOWNS = "serverwelcome:kit_cooldowns";
    /** Chiave nel persistent data del player (dentro PlayerPersisted): riscatto kit del primo join già gestito. */
    public static final String KEY_FIRST_JOIN = "serverwelcome:kit_first_join";

    private static volatile List<Kit> kits = List.of();
    private static volatile RegistryOps<Tag> ops;
    private static volatile Path kitsPath;

    private KitManager() {}

    // ------------------------------------------------------------------
    // Inizializzazione (dopo l'avvio del server, con i registri disponibili)
    // ------------------------------------------------------------------

    public static void onServerStarted(ServerStartedEvent event) {
        try {
            initialize(event.getServer());
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nell'inizializzazione dei kit", e);
        }
    }

    /** Carica i kit dal file (o crea il file vuoto se assente) usando i registri del server. */
    public static synchronized void initialize(MinecraftServer server) {
        ops = RegistryOps.create(NbtOps.INSTANCE, server.registryAccess());
        kitsPath = FMLPaths.CONFIGDIR.get().resolve(KitsConfig.FILE_NAME);
        try {
            KitsConfig.LoadResult result = KitsConfig.loadOrCreate(kitsPath, ops);
            kits = List.copyOf(result.kits());
            if (result.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file kit predefinito: {}", kitsPath);
            }
            for (String warning : result.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", KitsConfig.FILE_NAME, warning);
            }
            ServerWelcomeMod.LOGGER.info("Kit caricati ({}): {}", kits.size(),
                    kits.isEmpty() ? "nessuno" : String.join(", ", ids()));
        } catch (Exception e) {
            String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            message = message.replace('\r', ' ').replace('\n', ' ').trim();
            ServerWelcomeMod.LOGGER.error("Impossibile leggere {}: nessun kit caricato (il file non viene modificato). Causa: {}",
                    kitsPath, message);
            kits = List.of();
        }
    }

    // ------------------------------------------------------------------
    // Accessori
    // ------------------------------------------------------------------

    /** {@code true} se i kit sono stati inizializzati (server avviato e registri disponibili). */
    public static boolean isInitialized() {
        return ops != null && kitsPath != null;
    }

    public static List<Kit> kits() {
        return kits;
    }

    public static List<String> ids() {
        return kits.stream().map(Kit::id).toList();
    }

    /** Cerca un kit per id (case-insensitive). */
    public static Optional<Kit> find(String id) {
        if (id == null) {
            return Optional.empty();
        }
        String normalized = id.trim().toLowerCase(Locale.ROOT);
        for (Kit kit : kits) {
            if (kit.id().equals(normalized)) {
                return Optional.of(kit);
            }
        }
        return Optional.empty();
    }

    /** Normalizza e valida un id kit; {@code null} se non valido. */
    public static String normalizeId(String raw) {
        if (raw == null) {
            return null;
        }
        String id = raw.trim().toLowerCase(Locale.ROOT);
        return KitsConfig.ID_PATTERN.matcher(id).matches() ? id : null;
    }

    // ------------------------------------------------------------------
    // Gestione admin (creazione/modifica)
    // ------------------------------------------------------------------

    public enum AdminStatus {
        OK,
        INVALID_ID,
        ALREADY_EXISTS,
        NOT_FOUND,
        EMPTY_INVENTORY,
        INVALID_PRICE,
        INVALID_NAME,
        INVALID_DESCRIPTION,
        INVALID_COOLDOWN,
        EMPTY_HAND,
        SAVE_FAILED
    }

    public record AdminResult(AdminStatus status, Kit kit) {
        static AdminResult ok(Kit kit) {
            return new AdminResult(AdminStatus.OK, kit);
        }

        static AdminResult error(AdminStatus status) {
            return new AdminResult(status, null);
        }
    }

    /** Copia gli oggetti non vuoti dell'inventario del player (tutti gli slot: inventario, armatura, mano secondaria). */
    public static List<ItemStack> collectInventory(ServerPlayer player) {
        List<ItemStack> items = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack != null && !stack.isEmpty()) {
                items.add(stack.copy());
            }
        }
        return items;
    }

    /** Crea un nuovo kit gratuito con gli oggetti indicati. */
    public static synchronized AdminResult create(String rawId, String displayName, List<ItemStack> items) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        if (find(id).isPresent()) {
            return AdminResult.error(AdminStatus.ALREADY_EXISTS);
        }
        List<ItemStack> copies = copyItems(items);
        if (copies.isEmpty()) {
            return AdminResult.error(AdminStatus.EMPTY_INVENTORY);
        }
        String name = displayName == null ? "" : displayName.trim();
        if (name.isEmpty()) {
            name = id;
        } else if (name.length() > 64) {
            name = name.substring(0, 64);
        }

        Kit kit = new Kit(id, name, KitType.FREE, 0.0, KitsConfig.DEFAULT_COOLDOWN_SECONDS, copies,
                "", ItemStack.EMPTY, KitsConfig.DEFAULT_FIRST_JOIN);
        List<Kit> next = new ArrayList<>(kits);
        next.add(kit);
        if (!save(next)) {
            return AdminResult.error(AdminStatus.SAVE_FAILED);
        }
        kits = List.copyOf(next);
        ServerWelcomeMod.LOGGER.info("Kit '{}' creato ({} oggetti, gratuito)", id, kit.items().size());
        return AdminResult.ok(kit);
    }

    /** Sostituisce gli oggetti di un kit esistente (mantiene nome, tipo e prezzo). */
    public static synchronized AdminResult replaceItems(String rawId, List<ItemStack> items) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        Kit existing = find(id).orElse(null);
        if (existing == null) {
            return AdminResult.error(AdminStatus.NOT_FOUND);
        }
        List<ItemStack> copies = copyItems(items);
        if (copies.isEmpty()) {
            return AdminResult.error(AdminStatus.EMPTY_INVENTORY);
        }
        Kit updated = new Kit(existing.id(), existing.displayName(), existing.type(), existing.price(),
                existing.cooldownSeconds(), copies, existing.description(), existing.icon(), existing.firstJoin());
        List<Kit> next = new ArrayList<>(kits);
        next.set(next.indexOf(existing), updated);
        if (!save(next)) {
            return AdminResult.error(AdminStatus.SAVE_FAILED);
        }
        kits = List.copyOf(next);
        ServerWelcomeMod.LOGGER.info("Kit '{}': oggetti aggiornati ({} oggetti)", id, updated.items().size());
        return AdminResult.ok(updated);
    }

    public static synchronized AdminResult delete(String rawId) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        Kit existing = find(id).orElse(null);
        if (existing == null) {
            return AdminResult.error(AdminStatus.NOT_FOUND);
        }
        List<Kit> next = new ArrayList<>(kits);
        next.remove(existing);
        if (!save(next)) {
            return AdminResult.error(AdminStatus.SAVE_FAILED);
        }
        kits = List.copyOf(next);
        ServerWelcomeMod.LOGGER.info("Kit '{}' eliminato", id);
        return AdminResult.ok(existing);
    }

    public static synchronized AdminResult setDisplayName(String rawId, String rawName) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        Kit existing = find(id).orElse(null);
        if (existing == null) {
            return AdminResult.error(AdminStatus.NOT_FOUND);
        }
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty() || name.length() > 64) {
            return AdminResult.error(AdminStatus.INVALID_NAME);
        }
        Kit updated = new Kit(existing.id(), name, existing.type(), existing.price(), existing.cooldownSeconds(),
                existing.items(), existing.description(), existing.icon(), existing.firstJoin());
        List<Kit> next = new ArrayList<>(kits);
        next.set(next.indexOf(existing), updated);
        if (!save(next)) {
            return AdminResult.error(AdminStatus.SAVE_FAILED);
        }
        kits = List.copyOf(next);
        ServerWelcomeMod.LOGGER.info("Kit '{}': nome visualizzato impostato a '{}'", id, name);
        return AdminResult.ok(updated);
    }

    /**
     * Imposta la descrizione mostrata nel negozio sotto il nome del kit
     * (testo non vuoto dopo trim, max {@value KitsConfig#MAX_DESCRIPTION_LENGTH} caratteri).
     * Per rimuoverla usare {@link #clearDescription(String)}.
     */
    public static synchronized AdminResult setDescription(String rawId, String rawDescription) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        Kit existing = find(id).orElse(null);
        if (existing == null) {
            return AdminResult.error(AdminStatus.NOT_FOUND);
        }
        String description = rawDescription == null ? "" : rawDescription.trim();
        if (description.isEmpty() || description.length() > KitsConfig.MAX_DESCRIPTION_LENGTH) {
            return AdminResult.error(AdminStatus.INVALID_DESCRIPTION);
        }
        return applyDescription(id, existing, description);
    }

    /** Rimuove la descrizione del kit (nel negozio resta solo il nome e le righe informative). */
    public static synchronized AdminResult clearDescription(String rawId) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        Kit existing = find(id).orElse(null);
        if (existing == null) {
            return AdminResult.error(AdminStatus.NOT_FOUND);
        }
        return applyDescription(id, existing, "");
    }

    private static AdminResult applyDescription(String id, Kit existing, String description) {
        Kit updated = new Kit(existing.id(), existing.displayName(), existing.type(), existing.price(),
                existing.cooldownSeconds(), existing.items(), description, existing.icon(), existing.firstJoin());
        List<Kit> next = new ArrayList<>(kits);
        next.set(next.indexOf(existing), updated);
        if (!save(next)) {
            return AdminResult.error(AdminStatus.SAVE_FAILED);
        }
        kits = List.copyOf(next);
        if (description.isEmpty()) {
            ServerWelcomeMod.LOGGER.info("Kit '{}': descrizione rimossa", id);
        } else {
            ServerWelcomeMod.LOGGER.info("Kit '{}': descrizione impostata ({} caratteri)", id, description.length());
        }
        return AdminResult.ok(updated);
    }

    /**
     * Imposta l'icona del negozio del kit copiando l'oggetto indicato (es. l'item in mano
     * all'admin) con quantità 1; componenti e NBT dell'oggetto vengono preservati.
     */
    public static synchronized AdminResult setIcon(String rawId, ItemStack rawIcon) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        Kit existing = find(id).orElse(null);
        if (existing == null) {
            return AdminResult.error(AdminStatus.NOT_FOUND);
        }
        if (rawIcon == null || rawIcon.isEmpty()) {
            return AdminResult.error(AdminStatus.EMPTY_HAND);
        }
        return applyIcon(id, existing, rawIcon.copyWithCount(1));
    }

    /** Rimuove l'icona personalizzata: nel negozio torna il primo oggetto del kit. */
    public static synchronized AdminResult clearIcon(String rawId) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        Kit existing = find(id).orElse(null);
        if (existing == null) {
            return AdminResult.error(AdminStatus.NOT_FOUND);
        }
        return applyIcon(id, existing, ItemStack.EMPTY);
    }

    private static AdminResult applyIcon(String id, Kit existing, ItemStack icon) {
        Kit updated = new Kit(existing.id(), existing.displayName(), existing.type(), existing.price(),
                existing.cooldownSeconds(), existing.items(), existing.description(), icon, existing.firstJoin());
        List<Kit> next = new ArrayList<>(kits);
        next.set(next.indexOf(existing), updated);
        if (!save(next)) {
            return AdminResult.error(AdminStatus.SAVE_FAILED);
        }
        kits = List.copyOf(next);
        if (icon.isEmpty()) {
            ServerWelcomeMod.LOGGER.info("Kit '{}': icona personalizzata rimossa (uso il primo oggetto del kit)", id);
        } else {
            ServerWelcomeMod.LOGGER.info("Kit '{}': icona impostata a '{}'", id, icon.getHoverName().getString());
        }
        return AdminResult.ok(updated);
    }

    /**
     * Imposta tipo e prezzo di un kit: {@code FREE} forza prezzo 0; {@code PERMANENT}
     * e {@code SINGLE} richiedono un prezzo maggiore di 0.
     */
    public static synchronized AdminResult setTypePrice(String rawId, KitType type, double price) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        Kit existing = find(id).orElse(null);
        if (existing == null) {
            return AdminResult.error(AdminStatus.NOT_FOUND);
        }
        if (type == null) {
            return AdminResult.error(AdminStatus.INVALID_PRICE);
        }
        double normalizedPrice = type == KitType.FREE ? 0.0 : EconomyManager.normalize(price);
        if (type != KitType.FREE && normalizedPrice <= 0.0) {
            return AdminResult.error(AdminStatus.INVALID_PRICE);
        }
        Kit updated = new Kit(existing.id(), existing.displayName(), type, normalizedPrice, existing.cooldownSeconds(),
                existing.items(), existing.description(), existing.icon(), existing.firstJoin());
        List<Kit> next = new ArrayList<>(kits);
        next.set(next.indexOf(existing), updated);
        if (!save(next)) {
            return AdminResult.error(AdminStatus.SAVE_FAILED);
        }
        kits = List.copyOf(next);
        ServerWelcomeMod.LOGGER.info("Kit '{}': tipo impostato a {} (prezzo {})", id, type.id(),
                EconomyManager.format(normalizedPrice));
        return AdminResult.ok(updated);
    }

    /** Imposta il cooldown del kit in secondi (0 = nessun cooldown; range 0..{@value KitsConfig#MAX_COOLDOWN_SECONDS}). */
    public static synchronized AdminResult setCooldown(String rawId, int seconds) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        Kit existing = find(id).orElse(null);
        if (existing == null) {
            return AdminResult.error(AdminStatus.NOT_FOUND);
        }
        if (seconds < 0 || seconds > KitsConfig.MAX_COOLDOWN_SECONDS) {
            return AdminResult.error(AdminStatus.INVALID_COOLDOWN);
        }
        Kit updated = new Kit(existing.id(), existing.displayName(), existing.type(), existing.price(), seconds,
                existing.items(), existing.description(), existing.icon(), existing.firstJoin());
        List<Kit> next = new ArrayList<>(kits);
        next.set(next.indexOf(existing), updated);
        if (!save(next)) {
            return AdminResult.error(AdminStatus.SAVE_FAILED);
        }
        kits = List.copyOf(next);
        ServerWelcomeMod.LOGGER.info("Kit '{}': cooldown impostato a {} secondi", id, seconds);
        return AdminResult.ok(updated);
    }

    /**
     * Attiva o disattiva il riscatto automatico del kit al primo join di un player.
     * Dopo il riscatto il player deve attendere il cooldown del kit prima di riscattarlo di nuovo.
     */
    public static synchronized AdminResult setFirstJoin(String rawId, boolean enabled) {
        String id = normalizeId(rawId);
        if (id == null) {
            return AdminResult.error(AdminStatus.INVALID_ID);
        }
        Kit existing = find(id).orElse(null);
        if (existing == null) {
            return AdminResult.error(AdminStatus.NOT_FOUND);
        }
        Kit updated = new Kit(existing.id(), existing.displayName(), existing.type(), existing.price(),
                existing.cooldownSeconds(), existing.items(), existing.description(), existing.icon(), enabled);
        List<Kit> next = new ArrayList<>(kits);
        next.set(next.indexOf(existing), updated);
        if (!save(next)) {
            return AdminResult.error(AdminStatus.SAVE_FAILED);
        }
        kits = List.copyOf(next);
        ServerWelcomeMod.LOGGER.info("Kit '{}': riscatto automatico al primo join {}",
                id, enabled ? "attivato" : "disattivato");
        return AdminResult.ok(updated);
    }

    /** Consegna gli oggetti del kit al player (inventario, o a terra se pieno). Non controlla prezzi/stato. */
    public static void giveKitItems(ServerPlayer player, Kit kit) {
        for (ItemStack template : kit.items()) {
            ItemStack stack = template.copy();
            if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                player.drop(stack, false);
            }
        }
    }

    // ------------------------------------------------------------------
    // Sblocco permanente (PlayerPersisted.serverwelcome:kits)
    // ------------------------------------------------------------------

    public static boolean ownsPermanent(ServerPlayer player, String kitId) {
        return InternalGroups.persistedData(player)
                .flatMap(tag -> tag.getCompound(KEY_KITS))
                .map(owned -> owned.getBooleanOr(kitId, false))
                .orElse(false);
    }

    private static void markOwned(ServerPlayer player, String kitId) {
        CompoundTag root = InternalGroups.persistedDataOrCreate(player);
        CompoundTag owned = root.getCompound(KEY_KITS).orElseGet(() -> {
            CompoundTag created = new CompoundTag();
            root.put(KEY_KITS, created);
            return created;
        });
        owned.putBoolean(kitId, true);
    }

    // ------------------------------------------------------------------
    // Cooldown per kit (PlayerPersisted.serverwelcome:kit_cooldowns)
    // ------------------------------------------------------------------

    /**
     * Secondi rimanenti prima che il player possa riscattare o acquistare di nuovo il kit
     * (0 = disponibile subito oppure kit senza cooldown). La scadenza è salvata in
     * {@code PlayerPersisted} ({@code serverwelcome:kit_cooldowns}: kitId → epoch millis).
     */
    public static long cooldownRemainingSeconds(ServerPlayer player, Kit kit) {
        if (player == null || kit == null || !kit.hasCooldown()) {
            return 0;
        }
        long until = InternalGroups.persistedData(player)
                .flatMap(tag -> tag.getCompound(KEY_KIT_COOLDOWNS))
                .map(cooldowns -> cooldowns.getLongOr(kit.id(), 0L))
                .orElse(0L);
        long remaining = until - System.currentTimeMillis();
        return remaining > 0 ? (remaining + 999) / 1000 : 0;
    }

    /** Se il kit è in cooldown per il player invia il messaggio/errore e restituisce {@code true}. */
    private static boolean blockedByCooldown(ServerPlayer player, Kit kit) {
        long remaining = cooldownRemainingSeconds(player, kit);
        if (remaining <= 0) {
            return false;
        }
        msg(player, ChatFormatting.YELLOW, "kit.cooldown", String.valueOf(remaining), kit.displayName());
        SoundService.error(player);
        ConfigManager.debug("Kit: {} in cooldown per '{}' ({}s rimanenti)",
                player.getGameProfile().name(), kit.id(), remaining);
        return true;
    }

    /** Registra la scadenza del cooldown del kit per il player (nessuna scrittura se cooldown 0). */
    private static void markCooldown(ServerPlayer player, Kit kit) {
        if (player == null || kit == null || !kit.hasCooldown()) {
            return;
        }
        CompoundTag root = InternalGroups.persistedDataOrCreate(player);
        CompoundTag cooldowns = root.getCompound(KEY_KIT_COOLDOWNS).orElseGet(() -> {
            CompoundTag created = new CompoundTag();
            root.put(KEY_KIT_COOLDOWNS, created);
            return created;
        });
        cooldowns.putLong(kit.id(), System.currentTimeMillis() + kit.cooldownSeconds() * 1000L);
    }

    // ------------------------------------------------------------------
    // Primo join (riscatto automatico dei kit con firstJoin=true)
    // ------------------------------------------------------------------

    /** {@code true} se il player ha già superato la fase di riscatto kit del primo join. */
    public static boolean hasHandledFirstJoin(ServerPlayer player) {
        return InternalGroups.persistedData(player)
                .map(tag -> tag.getBooleanOr(KEY_FIRST_JOIN, false))
                .orElse(false);
    }

    private static void markFirstJoinHandled(ServerPlayer player) {
        InternalGroups.persistedDataOrCreate(player).putBoolean(KEY_FIRST_JOIN, true);
    }

    /**
     * Riscatto automatico dei kit con {@code firstJoin = true} al primo join del player.
     *
     * <p>Un player è considerato al primo join se non risultava ancora inizializzato
     * ({@code serverwelcome:initialized}, rilevato prima della fase permessi della pipeline)
     * e non ha ancora superato questa fase ({@code serverwelcome:kit_first_join} in
     * {@code PlayerPersisted}); il flag viene salvato anche quando non ci sono kit da
     * riscattare, così i kit attivati in seguito non vengono riscattati retroattivamente
     * a chi ha già fatto il primo join.</p>
     *
     * <p>Per ogni kit riscattato viene applicato il cooldown del kit (come un riscatto
     * normale): il player deve attendere la fine del cooldown prima di poterlo riscattare
     * di nuovo dal negozio. I kit {@code permanent} riscattati vengono anche marcati come
     * sbloccati; i kit {@code single} restano acquistabili singolarmente dopo il cooldown.</p>
     */
    public static void applyOnJoin(ServerPlayer player, boolean alreadyInitialized) {
        try {
            if (player == null || !ModuleManager.isEnabled(ModuleId.KITS)) {
                return;
            }
            if (hasHandledFirstJoin(player)) {
                return;
            }
            String playerName = player.getGameProfile().name();
            boolean firstJoin = !alreadyInitialized;
            markFirstJoinHandled(player);
            if (!firstJoin) {
                ConfigManager.debug("Join {}: player già inizializzato, nessun kit con riscatto automatico al primo join",
                        playerName);
                return;
            }
            int claimed = 0;
            for (Kit kit : kits) {
                if (!kit.claimsOnFirstJoin()) {
                    continue;
                }
                giveKitItems(player, kit);
                if (kit.type() == KitType.PERMANENT) {
                    markOwned(player, kit.id());
                }
                markCooldown(player, kit);
                msg(player, ChatFormatting.GREEN, "kit.firstjoin.claimed", kit.displayName());
                if (kit.hasCooldown()) {
                    msg(player, ChatFormatting.GRAY, "kit.firstjoin.cooldown",
                            String.valueOf(kit.cooldownSeconds()));
                }
                SoundService.claim(player);
                claimed++;
                ServerWelcomeMod.LOGGER.info("Kit: {} ha riscattato automaticamente il kit '{}' al primo join (cooldown {}s)",
                        playerName, kit.id(), kit.cooldownSeconds());
            }
            if (claimed == 0) {
                ConfigManager.debug("Join {}: nessun kit con riscatto automatico al primo join", playerName);
            } else {
                ConfigManager.debug("Join {}: riscattati {} kit automatici al primo join", playerName, claimed);
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel riscatto automatico dei kit al primo join", e);
        }
    }

    // ------------------------------------------------------------------
    // Riscatto e acquisto (comandi /serverkits e click nel negozio)
    // ------------------------------------------------------------------

    /**
     * Azione completa usata da {@code /serverkits buy <kit>} e dal click nel negozio:
     * free → riscatta; permanent già sbloccato → riscatta; permanent non sbloccato →
     * acquista (sblocca per sempre) e consegna; single → acquista e consegna (ogni volta).
     *
     * @return {@code true} se il kit è stato consegnato
     */
    public static boolean useKit(ServerPlayer player, String rawId) {
        if (!ModuleManager.isEnabled(ModuleId.KITS)) {
            msg(player, ChatFormatting.RED, "kit.moduleDisabled");
            SoundService.error(player);
            return false;
        }
        String wanted = rawId == null ? "" : rawId.trim().toLowerCase(Locale.ROOT);
        Kit kit = find(rawId).orElse(null);
        if (kit == null) {
            msg(player, ChatFormatting.RED, "kit.err.notFound", wanted);
            SoundService.error(player);
            return false;
        }
        if (blockedByCooldown(player, kit)) {
            return false;
        }
        switch (kit.type()) {
            case FREE -> {
                giveKitItems(player, kit);
                markCooldown(player, kit);
                msg(player, ChatFormatting.GREEN, "kit.claimed", kit.displayName());
                SoundService.claim(player);
                ConfigManager.debug("Kit: {} ha riscattato il kit gratuito '{}'", player.getGameProfile().name(), kit.id());
                return true;
            }
            case PERMANENT -> {
                if (ownsPermanent(player, kit.id())) {
                    giveKitItems(player, kit);
                    markCooldown(player, kit);
                    msg(player, ChatFormatting.GREEN, "kit.claimed", kit.displayName());
                    SoundService.claim(player);
                    ConfigManager.debug("Kit: {} ha riscattato il kit permanente '{}'", player.getGameProfile().name(), kit.id());
                    return true;
                }
                if (!economyAvailable(player)) {
                    return false;
                }
                if (!charge(player, kit)) {
                    return false;
                }
                markOwned(player, kit.id());
                giveKitItems(player, kit);
                markCooldown(player, kit);
                double balance = EconomyManager.getBalance(player);
                msg(player, ChatFormatting.GREEN, "kit.purchased.permanent", kit.displayName(),
                        EconomyManager.format(kit.price()), EconomyManager.format(balance));
                SoundService.success(player);
                ServerWelcomeMod.LOGGER.info("Kit: {} ha sbloccato definitivamente il kit '{}' per {} (saldo {})",
                        player.getGameProfile().name(), kit.id(), EconomyManager.format(kit.price()),
                        EconomyManager.format(balance));
                return true;
            }
            case SINGLE -> {
                if (!economyAvailable(player)) {
                    return false;
                }
                if (!charge(player, kit)) {
                    return false;
                }
                giveKitItems(player, kit);
                markCooldown(player, kit);
                double balance = EconomyManager.getBalance(player);
                msg(player, ChatFormatting.GREEN, "kit.purchased.single", kit.displayName(),
                        EconomyManager.format(kit.price()), EconomyManager.format(balance));
                SoundService.success(player);
                ServerWelcomeMod.LOGGER.info("Kit: {} ha acquistato il kit singolo '{}' per {} (saldo {})",
                        player.getGameProfile().name(), kit.id(), EconomyManager.format(kit.price()),
                        EconomyManager.format(balance));
                return true;
            }
        }
        return false;
    }

    /**
     * Riscatto puro usato da {@code /serverkits claim <kit>}: funziona solo per i kit
     * gratuiti e per i kit permanenti già sbloccati; i kit singoli e i permanenti non
     * sbloccati vanno acquistati dal negozio/{@code /serverkits buy}.
     */
    public static boolean claimKit(ServerPlayer player, String rawId) {
        if (!ModuleManager.isEnabled(ModuleId.KITS)) {
            msg(player, ChatFormatting.RED, "kit.moduleDisabled");
            SoundService.error(player);
            return false;
        }
        String wanted = rawId == null ? "" : rawId.trim().toLowerCase(Locale.ROOT);
        Kit kit = find(rawId).orElse(null);
        if (kit == null) {
            msg(player, ChatFormatting.RED, "kit.err.notFound", wanted);
            SoundService.error(player);
            return false;
        }
        switch (kit.type()) {
            case FREE -> {
                if (blockedByCooldown(player, kit)) {
                    return false;
                }
                giveKitItems(player, kit);
                markCooldown(player, kit);
                msg(player, ChatFormatting.GREEN, "kit.claimed", kit.displayName());
                SoundService.claim(player);
                ConfigManager.debug("Kit: {} ha riscattato il kit gratuito '{}'", player.getGameProfile().name(), kit.id());
                return true;
            }
            case PERMANENT -> {
                if (!ownsPermanent(player, kit.id())) {
                    if (!economyAvailable(player)) {
                        return false;
                    }
                    msg(player, ChatFormatting.YELLOW, "kit.claim.locked", kit.displayName(), kit.id());
                    SoundService.error(player);
                    return false;
                }
                if (blockedByCooldown(player, kit)) {
                    return false;
                }
                giveKitItems(player, kit);
                markCooldown(player, kit);
                msg(player, ChatFormatting.GREEN, "kit.claimed", kit.displayName());
                SoundService.claim(player);
                ConfigManager.debug("Kit: {} ha riscattato il kit permanente '{}'", player.getGameProfile().name(), kit.id());
                return true;
            }
            case SINGLE -> {
                msg(player, ChatFormatting.YELLOW, "kit.claim.singleOnly", kit.displayName(), kit.id());
                SoundService.error(player);
                return false;
            }
        }
        return false;
    }

    /**
     * {@code true} se il modulo economia è attivo. Se non lo è, invia al player il
     * messaggio dedicato (i kit a pagamento non sono disponibili) e restituisce
     * {@code false}: nessun addebito e nessuno sblocco.
     */
    private static boolean economyAvailable(ServerPlayer player) {
        if (ModuleManager.isActive(ModuleId.ECONOMY)) {
            return true;
        }
        msg(player, ChatFormatting.YELLOW, "kit.pay.economyDisabled");
        SoundService.error(player);
        ConfigManager.debug("Kit: operazione a pagamento bloccata per {}: modulo economy non attivo",
                player.getGameProfile().name());
        return false;
    }

    private static boolean charge(ServerPlayer player, Kit kit) {
        double price = EconomyManager.normalize(kit.price());
        double balance = EconomyManager.getBalance(player);
        if (balance < price) {
            msg(player, ChatFormatting.RED, "kit.insufficient", kit.displayName(),
                    EconomyManager.format(price), EconomyManager.format(balance));
            SoundService.error(player);
            return false;
        }
        EconomyManager.addBalance(player, -price);
        return true;
    }

    private static void msg(ServerPlayer player, ChatFormatting color, String key, Object... args) {
        String text = Messages.tr(Lang.forPlayer(player), key, args);
        player.sendSystemMessage(Component.literal(text).withStyle(color));
        ConfigManager.debug("Kit: messaggio a {}: {}", player.getGameProfile().name(), text);
    }

    // ------------------------------------------------------------------
    // Interni
    // ------------------------------------------------------------------

    private static List<ItemStack> copyItems(List<ItemStack> items) {
        List<ItemStack> copies = new ArrayList<>();
        if (items != null) {
            for (ItemStack stack : items) {
                if (stack != null && !stack.isEmpty()) {
                    copies.add(stack.copy());
                }
            }
        }
        return copies;
    }

    private static boolean save(List<Kit> next) {
        if (kitsPath == null || ops == null) {
            ServerWelcomeMod.LOGGER.error("Salvataggio kit impossibile: inizializzazione non eseguita");
            return false;
        }
        try {
            KitsConfig.save(kitsPath, next, ops);
            return true;
        } catch (Exception e) {
            String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            ServerWelcomeMod.LOGGER.error("Salvataggio di {} fallito: {}", kitsPath, message);
            return false;
        }
    }
}
