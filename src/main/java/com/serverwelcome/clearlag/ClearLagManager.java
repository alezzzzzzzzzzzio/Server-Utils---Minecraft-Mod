package com.serverwelcome.clearlag;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.prefix.TextParser;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;

/**
 * ClearLag (modulo {@code clearlag}): ogni {@code intervalSeconds} secondi rimuove i drop
 * a terra ({@link ItemEntity}) nei mondi configurati, per liberare RAM. Molto
 * personalizzabile tramite {@code config/serverwelcome-clearlag.toml} ({@link ClearLagConfig})
 * e i comandi {@code /utils clearlag ...}: pulizia automatica on/off, intervallo, avviso
 * opzionale con anticipo e testo modificabili, messaggio di pulizia opzionale e testo
 * modificabile, eta' minima dei drop, oggetti esclusi (ID, {@code #tag}, wildcard) e mondi.
 *
 * <p>Il timer e' a tick sul thread server ({@link #onServerTick(MinecraftServer)}), come
 * per i messaggi automatici: a ogni tick decrementa i tick mancanti alla prossima pulizia;
 * quando restano al massimo {@code warningSeconds} secondi invia una sola volta l'avviso
 * ai player nei mondi puliti; allo scadere rimuove i drop e ricarica il timer
 * dall'intervallo. Se l'avviso e' piu' lungo dell'intervallo viene inviato subito dopo la
 * pulizia precedente (con i secondi effettivi mancanti). I drop esclusi o piu' recenti di
 * {@code minAgeSeconds} restano a terra. L'avviso e il messaggio di fine pulizia vengono
 * inviati solo ai player che si trovano nei mondi in cui si pulisce; il messaggio di
 * pulizia viene inviato anche quando non ci sono drop rimossi ({@code {count}} = 0).</p>
 *
 * <p>Il modulo si attiva/disattiva con {@code /utils module enable|disable clearlag}; il
 * flag {@code enabled} del file (comandi {@code /utils clearlag on|off}) abilita o sospende
 * solo la pulizia automatica: con {@code enabled = false} il comando manuale
 * {@code /utils clearlag now} resta disponibile. Modulo e flag sono entrambi richiesti
 * perche' {@link ModuleManager#isActive} consideri attivo {@code CLEARLAG}.</p>
 */
public final class ClearLagManager {
    public static final int TICKS_PER_SECOND = 20;

    private static volatile Path filePath;
    private static volatile ClearLagConfig.Data data = ClearLagConfig.defaults();
    /** Tick rimanenti alla prossima pulizia automatica; -1 = da inizializzare. */
    private static volatile int ticksRemaining = -1;
    /** {@code true} se l'avviso della pulizia in corso e' gia' stato inviato. */
    private static volatile boolean warningSent = false;

    // Statistiche dell'ultima pulizia (lastCleanupMillis 0 = nessuna pulizia ancora eseguita).
    private static volatile long lastCleanupMillis = 0L;
    private static volatile int lastRemoved = 0;
    private static volatile int lastExcluded = 0;
    private static volatile int lastTooRecent = 0;

    private ClearLagManager() {}

    // ------------------------------------------------------------------
    // Inizializzazione e reload
    // ------------------------------------------------------------------

    /** Chiamato da {@code ConfigManager.initialize()}: crea/legge {@code serverwelcome-clearlag.toml}. */
    public static synchronized void initialize() {
        ensurePath();
        lastCleanupMillis = 0L;
        lastRemoved = 0;
        lastExcluded = 0;
        lastTooRecent = 0;
        try {
            ClearLagConfig.LoadResult load = ClearLagConfig.loadOrCreate(filePath);
            if (load.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file ClearLag predefinito: {}", filePath);
            }
            for (String warning : load.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", ClearLagConfig.FILE_NAME, warning);
            }
            apply(load.data());
            logLoaded("caricate");
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.error(
                    "Impossibile leggere {}: uso i valori predefiniti in memoria (il file non viene modificato). Causa: {}",
                    filePath, compactMessage(e));
            apply(ClearLagConfig.defaults());
        }
    }

    /**
     * Rilegge {@code serverwelcome-clearlag.toml} (usato da {@code /utils reload}). In caso
     * di errore mantiene le impostazioni precedenti. Restituisce gli avvisi da mostrare in console.
     */
    public static synchronized List<String> reloadFromDisk() {
        ensurePath();
        try {
            ClearLagConfig.LoadResult load = ClearLagConfig.loadOrCreate(filePath);
            if (load.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file ClearLag predefinito: {}", filePath);
            }
            for (String warning : load.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", ClearLagConfig.FILE_NAME, warning);
            }
            apply(load.data());
            logLoaded("ricaricate");
            return load.warnings();
        } catch (Exception e) {
            String message = compactMessage(e);
            ServerWelcomeMod.LOGGER.error(
                    "Reload ClearLag fallita ({}): mantengo le impostazioni precedenti (intervallo {}s). Causa: {}",
                    filePath, data.intervalSeconds(), message);
            return List.of("clearlag: " + message);
        }
    }

    private static void apply(ClearLagConfig.Data next) {
        data = next;
        resetTimer();
    }

    private static void logLoaded(String action) {
        ClearLagConfig.Data snapshot = data;
        ServerWelcomeMod.LOGGER.info(
                "ClearLag {}: pulizia automatica={}, intervallo={}s, avviso={} ({}s), messaggio={}, eta' minima={}s, esclusioni={}, mondi={}",
                action, snapshot.enabled() ? "on" : "off", snapshot.intervalSeconds(),
                snapshot.warningEnabled() ? "on" : "off", snapshot.warningSeconds(),
                snapshot.cleanupMessageEnabled() ? "on" : "off", snapshot.minAgeSeconds(),
                snapshot.excludedItems().size(), worldsDisplay(snapshot));
    }

    private static void ensurePath() {
        if (filePath == null) {
            filePath = FMLPaths.CONFIGDIR.get().resolve(ClearLagConfig.FILE_NAME);
        }
    }

    // ------------------------------------------------------------------
    // Stato (lettura)
    // ------------------------------------------------------------------

    /** Impostazioni correnti del modulo (persistite nel file). */
    public static ClearLagConfig.Data data() {
        return data;
    }

    /** {@code true} se la pulizia automatica e' abilitata ({@code enabled} nel file). */
    public static boolean isEnabled() {
        return data.enabled();
    }

    /** Mondi in cui si pulisce: {@code *} oppure elenco separato da virgole. */
    public static String worldsDisplay() {
        return worldsDisplay(data);
    }

    private static String worldsDisplay(ClearLagConfig.Data snapshot) {
        return String.join(", ", snapshot.worlds());
    }

    /** Secondi mancanti alla prossima pulizia automatica (arrotondati per eccesso). */
    public static int secondsUntilCleanup() {
        int remaining = ticksRemaining;
        if (remaining < 0) {
            return data.intervalSeconds();
        }
        if (remaining == 0) {
            return 0;
        }
        return (remaining + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND;
    }

    /** {@code true} se almeno una pulizia (automatica o manuale) e' gia' stata eseguita. */
    public static boolean hasLastCleanup() {
        return lastCleanupMillis != 0L;
    }

    public static int lastRemoved() {
        return lastRemoved;
    }

    public static int lastExcluded() {
        return lastExcluded;
    }

    public static int lastTooRecent() {
        return lastTooRecent;
    }

    /** Azzera il conto alla rovescia: la prossima pulizia automatica arriva dopo un intervallo pieno. */
    public static void resetTimer() {
        ticksRemaining = data.intervalSeconds() * TICKS_PER_SECOND;
        warningSent = false;
    }

    // ------------------------------------------------------------------
    // Timer (ogni tick del server)
    // ------------------------------------------------------------------

    /** Listener NeoForge ({@code ServerTickEvent.Post}): delega al timer a tick. */
    public static void onServerTickEvent(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        onServerTick(event.getServer());
    }

    /**
     * Avanza il timer di ClearLag: invia l'avviso quando mancano al massimo
     * {@code warningSeconds} secondi (una sola volta per ciclo), allo scadere esegue la
     * pulizia e ricarica il timer. Con modulo o pulizia automatica disattivati il timer
     * resta a fine intervallo.
     */
    public static void onServerTick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        if (!ModuleManager.isActive(ModuleId.CLEARLAG)) {
            resetTimer();
            return;
        }
        ClearLagConfig.Data snapshot = data;
        int remaining = ticksRemaining;
        if (remaining < 0) {
            remaining = snapshot.intervalSeconds() * TICKS_PER_SECOND;
        }
        if (snapshot.warningEnabled() && !warningSent && remaining > 0) {
            int warningTicks = snapshot.warningSeconds() * TICKS_PER_SECOND;
            if (remaining <= warningTicks) {
                warningSent = true;
                int seconds = (remaining + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND;
                int notified = broadcastWarning(server, snapshot, seconds);
                ConfigManager.debug("ClearLag: avviso inviato a {} player ({}s alla pulizia)", notified, seconds);
            }
        }
        remaining--;
        if (remaining > 0) {
            ticksRemaining = remaining;
            return;
        }
        ticksRemaining = snapshot.intervalSeconds() * TICKS_PER_SECOND;
        warningSent = false;
        CleanupResult result = performCleanup(server, snapshot, true);
        logCleanup("automatica", result);
    }

    // ------------------------------------------------------------------
    // Pulizia (automatica e da comando)
    // ------------------------------------------------------------------

    /** Esito di una pulizia: drop rimossi, esclusi, troppo recenti, mondi visitati e player avvisati. */
    public record CleanupResult(int removed, int excluded, int tooRecent, int worlds, int notifiedPlayers) {}

    /**
     * Esegue subito una pulizia con le impostazioni correnti (stessi filtri: mondi,
     * esclusioni, eta' minima) e, se il messaggio di pulizia e' attivo, lo invia ai player
     * nei mondi puliti. Azzera il timer: la prossima pulizia automatica arriva dopo un
     * intervallo pieno.
     */
    public static synchronized CleanupResult cleanupNow(MinecraftServer server) {
        if (server == null) {
            return new CleanupResult(0, 0, 0, 0, 0);
        }
        CleanupResult result = performCleanup(server, data, true);
        resetTimer();
        logCleanup("manuale", result);
        return result;
    }

    private static CleanupResult performCleanup(MinecraftServer server, ClearLagConfig.Data snapshot,
            boolean announce) {
        int removed = 0;
        int excluded = 0;
        int tooRecent = 0;
        int worldsScanned = 0;
        List<ItemEntity> toRemove = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            if (!acceptsWorld(level.dimension().identifier().toString(), snapshot)) {
                continue;
            }
            worldsScanned++;
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof ItemEntity item) || item.isRemoved()) {
                    continue;
                }
                ItemStack stack = item.getItem();
                if (stack.isEmpty()) {
                    continue;
                }
                if (ClearLagRules.matchesItem(stack, snapshot.excludedItems())) {
                    excluded++;
                    continue;
                }
                if (snapshot.minAgeSeconds() > 0
                        && item.getAge() < snapshot.minAgeSeconds() * TICKS_PER_SECOND) {
                    tooRecent++;
                    continue;
                }
                toRemove.add(item);
            }
            for (ItemEntity item : toRemove) {
                if (!item.isRemoved()) {
                    item.discard();
                    removed++;
                }
            }
            toRemove.clear();
        }
        int notified = 0;
        if (announce && snapshot.cleanupMessageEnabled()) {
            Component message = buildComponent(snapshot.cleanupMessageText(),
                    Map.of("count", String.valueOf(removed)));
            if (server.getPlayerList() != null) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    if (acceptsWorld(player.level().dimension().identifier().toString(), snapshot)) {
                        player.sendSystemMessage(message);
                        notified++;
                    }
                }
            }
        }
        lastCleanupMillis = System.currentTimeMillis();
        lastRemoved = removed;
        lastExcluded = excluded;
        lastTooRecent = tooRecent;
        return new CleanupResult(removed, excluded, tooRecent, worldsScanned, notified);
    }

    private static int broadcastWarning(MinecraftServer server, ClearLagConfig.Data snapshot, int seconds) {
        if (server.getPlayerList() == null) {
            return 0;
        }
        Component message = buildComponent(snapshot.warningText(), Map.of("seconds", String.valueOf(seconds)));
        int notified = 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (acceptsWorld(player.level().dimension().identifier().toString(), snapshot)) {
                player.sendSystemMessage(message);
                notified++;
            }
        }
        if (notified > 0) {
            ServerWelcomeMod.LOGGER.info("ClearLag: avviso di pulizia inviato a {} player ({}s alla pulizia)",
                    notified, seconds);
        }
        return notified;
    }

    private static void logCleanup(String kind, CleanupResult result) {
        if (result.removed() > 0) {
            ServerWelcomeMod.LOGGER.info(
                    "ClearLag ({}): rimossi {} drop in {} mondi (esclusi {}, troppo recenti {}, player raggiunti dal messaggio {})",
                    kind, result.removed(), result.worlds(), result.excluded(), result.tooRecent(),
                    result.notifiedPlayers());
        } else {
            ConfigManager.debug("ClearLag ({}): nessun drop rimosso in {} mondi (esclusi {}, troppo recenti {})",
                    kind, result.worlds(), result.excluded(), result.tooRecent());
        }
    }

    private static boolean acceptsWorld(String dimension, ClearLagConfig.Data snapshot) {
        List<String> worlds = snapshot.worlds();
        return worlds.contains(ClearLagConfig.ALL_WORLDS) || worlds.contains(dimension);
    }

    /** Testo con colori legacy {@code §}/{@code &} e segnaposto {@code {server}} + {@code placeholders}. */
    private static Component buildComponent(String raw, Map<String, String> placeholders) {
        String text = raw == null ? "" : raw;
        Map<String, String> values = new HashMap<>(placeholders);
        if (ServerWelcomeConfig.SPEC.isLoaded()) {
            values.put("server", ServerWelcomeConfig.WELCOME_SERVER_NAME.get());
        }
        return TextParser.parseLegacy(TextParser.applyPlaceholders(text, values));
    }

    // ------------------------------------------------------------------
    // Modifiche da comando (persistite su file)
    // ------------------------------------------------------------------

    public enum AdminStatus {
        OK,
        ALREADY,
        EMPTY_TEXT,
        INVALID_TEXT,
        TOO_LONG,
        INVALID_INTERVAL,
        INVALID_WARNING_SECONDS,
        INVALID_MIN_AGE,
        INVALID_PATTERN,
        UNKNOWN_ITEM,
        MAX_EXCLUDED,
        NOT_FOUND,
        INVALID_WORLD,
        ALL_WORLDS,
        WORLD_NOT_FOUND,
        SAVE_FAILED
    }

    /** Esito di una modifica: {@code value} e' il pattern, la dimensione o il valore normalizzato. */
    public record Result(AdminStatus status, String value) {}

    private static AdminStatus validateText(String text) {
        if (text.isEmpty()) {
            return AdminStatus.EMPTY_TEXT;
        }
        if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
            return AdminStatus.INVALID_TEXT;
        }
        if (text.length() > ClearLagConfig.MAX_TEXT_LENGTH) {
            return AdminStatus.TOO_LONG;
        }
        return null;
    }

    public static synchronized Result setEnabled(boolean enabled) {
        ClearLagConfig.Data old = data;
        if (old.enabled() == enabled) {
            return new Result(AdminStatus.ALREADY, String.valueOf(enabled));
        }
        ClearLagConfig.Data next = old.withEnabled(enabled);
        if (!saveState(next)) {
            return new Result(AdminStatus.SAVE_FAILED, null);
        }
        data = next;
        resetTimer();
        ServerWelcomeMod.LOGGER.info("ClearLag: pulizia automatica {}", enabled ? "attivata" : "disattivata");
        return new Result(AdminStatus.OK, String.valueOf(enabled));
    }

    public static synchronized Result setInterval(int seconds) {
        if (seconds < ClearLagConfig.MIN_INTERVAL_SECONDS || seconds > ClearLagConfig.MAX_INTERVAL_SECONDS) {
            return new Result(AdminStatus.INVALID_INTERVAL, String.valueOf(seconds));
        }
        ClearLagConfig.Data old = data;
        if (old.intervalSeconds() == seconds) {
            resetTimer();
            return new Result(AdminStatus.OK, String.valueOf(seconds));
        }
        ClearLagConfig.Data next = old.withIntervalSeconds(seconds);
        if (!saveState(next)) {
            return new Result(AdminStatus.SAVE_FAILED, String.valueOf(seconds));
        }
        data = next;
        resetTimer();
        ServerWelcomeMod.LOGGER.info("ClearLag: intervallo cambiato da {}s a {}s", old.intervalSeconds(), seconds);
        return new Result(AdminStatus.OK, String.valueOf(seconds));
    }

    public static synchronized Result setWarningEnabled(boolean enabled) {
        ClearLagConfig.Data old = data;
        if (old.warningEnabled() == enabled) {
            return new Result(AdminStatus.ALREADY, String.valueOf(enabled));
        }
        ClearLagConfig.Data next = old.withWarningEnabled(enabled);
        if (!saveState(next)) {
            return new Result(AdminStatus.SAVE_FAILED, null);
        }
        data = next;
        warningSent = false;
        ServerWelcomeMod.LOGGER.info("ClearLag: avviso di pulizia {}", enabled ? "attivato" : "disattivato");
        return new Result(AdminStatus.OK, String.valueOf(enabled));
    }

    public static synchronized Result setWarningSeconds(int seconds) {
        if (seconds < ClearLagConfig.MIN_WARNING_SECONDS || seconds > ClearLagConfig.MAX_WARNING_SECONDS) {
            return new Result(AdminStatus.INVALID_WARNING_SECONDS, String.valueOf(seconds));
        }
        ClearLagConfig.Data old = data;
        if (old.warningSeconds() == seconds) {
            return new Result(AdminStatus.OK, String.valueOf(seconds));
        }
        ClearLagConfig.Data next = old.withWarningSeconds(seconds);
        if (!saveState(next)) {
            return new Result(AdminStatus.SAVE_FAILED, String.valueOf(seconds));
        }
        data = next;
        warningSent = false;
        ServerWelcomeMod.LOGGER.info("ClearLag: anticipo avviso cambiato da {}s a {}s", old.warningSeconds(), seconds);
        return new Result(AdminStatus.OK, String.valueOf(seconds));
    }

    public static synchronized Result setWarningText(String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        AdminStatus error = validateText(text);
        if (error != null) {
            return new Result(error, text);
        }
        ClearLagConfig.Data old = data;
        if (old.warningText().equals(text)) {
            return new Result(AdminStatus.OK, text);
        }
        ClearLagConfig.Data next = old.withWarningText(text);
        if (!saveState(next)) {
            return new Result(AdminStatus.SAVE_FAILED, text);
        }
        data = next;
        ServerWelcomeMod.LOGGER.info("ClearLag: testo avviso aggiornato: '{}' -> '{}'",
                TextParser.toLogText(old.warningText()), TextParser.toLogText(text));
        return new Result(AdminStatus.OK, text);
    }

    public static synchronized Result setCleanupMessageEnabled(boolean enabled) {
        ClearLagConfig.Data old = data;
        if (old.cleanupMessageEnabled() == enabled) {
            return new Result(AdminStatus.ALREADY, String.valueOf(enabled));
        }
        ClearLagConfig.Data next = old.withCleanupMessageEnabled(enabled);
        if (!saveState(next)) {
            return new Result(AdminStatus.SAVE_FAILED, null);
        }
        data = next;
        ServerWelcomeMod.LOGGER.info("ClearLag: messaggio di fine pulizia {}", enabled ? "attivato" : "disattivato");
        return new Result(AdminStatus.OK, String.valueOf(enabled));
    }

    public static synchronized Result setCleanupMessageText(String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        AdminStatus error = validateText(text);
        if (error != null) {
            return new Result(error, text);
        }
        ClearLagConfig.Data old = data;
        if (old.cleanupMessageText().equals(text)) {
            return new Result(AdminStatus.OK, text);
        }
        ClearLagConfig.Data next = old.withCleanupMessageText(text);
        if (!saveState(next)) {
            return new Result(AdminStatus.SAVE_FAILED, text);
        }
        data = next;
        ServerWelcomeMod.LOGGER.info("ClearLag: testo messaggio di fine pulizia aggiornato: '{}' -> '{}'",
                TextParser.toLogText(old.cleanupMessageText()), TextParser.toLogText(text));
        return new Result(AdminStatus.OK, text);
    }

    public static synchronized Result setMinAge(int seconds) {
        if (seconds < ClearLagConfig.MIN_AGE_SECONDS || seconds > ClearLagConfig.MAX_AGE_SECONDS) {
            return new Result(AdminStatus.INVALID_MIN_AGE, String.valueOf(seconds));
        }
        ClearLagConfig.Data old = data;
        if (old.minAgeSeconds() == seconds) {
            return new Result(AdminStatus.OK, String.valueOf(seconds));
        }
        ClearLagConfig.Data next = old.withMinAgeSeconds(seconds);
        if (!saveState(next)) {
            return new Result(AdminStatus.SAVE_FAILED, String.valueOf(seconds));
        }
        data = next;
        ServerWelcomeMod.LOGGER.info("ClearLag: eta' minima dei drop cambiata da {}s a {}s", old.minAgeSeconds(), seconds);
        return new Result(AdminStatus.OK, String.valueOf(seconds));
    }

    public static synchronized Result addExcluded(String rawPattern) {
        String token = rawPattern == null ? "" : rawPattern.trim();
        var normalized = ClearLagRules.normalizePattern(token);
        if (normalized.isEmpty()) {
            return new Result(AdminStatus.INVALID_PATTERN, token);
        }
        String pattern = normalized.get();
        List<String> current = data.excludedItems();
        if (current.contains(pattern)) {
            return new Result(AdminStatus.ALREADY, pattern);
        }
        if (current.size() >= ClearLagConfig.MAX_EXCLUDED_ITEMS) {
            return new Result(AdminStatus.MAX_EXCLUDED, pattern);
        }
        if (!ClearLagRules.patternExists(pattern)) {
            return new Result(AdminStatus.UNKNOWN_ITEM, pattern);
        }
        List<String> next = new ArrayList<>(current);
        next.add(pattern);
        ClearLagConfig.Data updated = data.withExcludedItems(List.copyOf(next));
        if (!saveState(updated)) {
            return new Result(AdminStatus.SAVE_FAILED, pattern);
        }
        data = updated;
        ServerWelcomeMod.LOGGER.info("ClearLag: oggetto '{}' aggiunto alle esclusioni (totale: {})",
                pattern, next.size());
        return new Result(AdminStatus.OK, pattern);
    }

    public static synchronized Result removeExcluded(String rawPattern) {
        String token = rawPattern == null ? "" : rawPattern.trim();
        var normalized = ClearLagRules.normalizePattern(token);
        if (normalized.isEmpty()) {
            return new Result(AdminStatus.INVALID_PATTERN, token);
        }
        String pattern = normalized.get();
        List<String> current = data.excludedItems();
        if (!current.contains(pattern)) {
            return new Result(AdminStatus.NOT_FOUND, pattern);
        }
        List<String> next = new ArrayList<>(current);
        next.removeIf(pattern::equals);
        ClearLagConfig.Data updated = data.withExcludedItems(List.copyOf(next));
        if (!saveState(updated)) {
            return new Result(AdminStatus.SAVE_FAILED, pattern);
        }
        data = updated;
        ServerWelcomeMod.LOGGER.info("ClearLag: oggetto '{}' rimosso dalle esclusioni (rimasti: {})",
                pattern, next.size());
        return new Result(AdminStatus.OK, pattern);
    }

    public static synchronized Result worldsAll() {
        if (data.worlds().contains(ClearLagConfig.ALL_WORLDS)) {
            return new Result(AdminStatus.ALREADY, ClearLagConfig.ALL_WORLDS);
        }
        ClearLagConfig.Data next = data.withWorlds(List.of(ClearLagConfig.ALL_WORLDS));
        if (!saveState(next)) {
            return new Result(AdminStatus.SAVE_FAILED, ClearLagConfig.ALL_WORLDS);
        }
        data = next;
        ServerWelcomeMod.LOGGER.info("ClearLag: mondi impostati a tutti (*)");
        return new Result(AdminStatus.OK, ClearLagConfig.ALL_WORLDS);
    }

    public static synchronized Result worldsAdd(String rawWorld) {
        String token = rawWorld == null ? "" : rawWorld.trim();
        if (ClearLagConfig.ALL_WORLDS.equals(token)) {
            return worldsAll();
        }
        Identifier id = Identifier.tryParse(token);
        if (id == null) {
            return new Result(AdminStatus.INVALID_WORLD, token);
        }
        String dimension = id.toString();
        List<String> current = data.worlds();
        if (current.contains(dimension)) {
            return new Result(AdminStatus.ALREADY, dimension);
        }
        List<String> next = new ArrayList<>();
        if (!current.contains(ClearLagConfig.ALL_WORLDS)) {
            next.addAll(current);
        }
        next.add(dimension);
        ClearLagConfig.Data updated = data.withWorlds(List.copyOf(next));
        if (!saveState(updated)) {
            return new Result(AdminStatus.SAVE_FAILED, dimension);
        }
        data = updated;
        ServerWelcomeMod.LOGGER.info("ClearLag: mondo '{}' aggiunto ai mondi della pulizia (mondi: {})",
                dimension, worldsDisplay());
        return new Result(AdminStatus.OK, dimension);
    }

    public static synchronized Result worldsRemove(String rawWorld) {
        String token = rawWorld == null ? "" : rawWorld.trim();
        if (ClearLagConfig.ALL_WORLDS.equals(token)) {
            return data.worlds().contains(ClearLagConfig.ALL_WORLDS)
                    ? new Result(AdminStatus.ALL_WORLDS, token)
                    : new Result(AdminStatus.WORLD_NOT_FOUND, token);
        }
        Identifier id = Identifier.tryParse(token);
        if (id == null) {
            return new Result(AdminStatus.INVALID_WORLD, token);
        }
        String dimension = id.toString();
        List<String> current = data.worlds();
        if (current.contains(ClearLagConfig.ALL_WORLDS)) {
            return new Result(AdminStatus.ALL_WORLDS, dimension);
        }
        if (!current.contains(dimension)) {
            return new Result(AdminStatus.WORLD_NOT_FOUND, dimension);
        }
        List<String> next = new ArrayList<>(current);
        next.removeIf(dimension::equals);
        if (next.isEmpty()) {
            next.add(ClearLagConfig.ALL_WORLDS);
        }
        ClearLagConfig.Data updated = data.withWorlds(List.copyOf(next));
        if (!saveState(updated)) {
            return new Result(AdminStatus.SAVE_FAILED, dimension);
        }
        data = updated;
        ServerWelcomeMod.LOGGER.info("ClearLag: mondo '{}' rimosso dai mondi della pulizia (mondi: {})",
                dimension, worldsDisplay());
        return new Result(AdminStatus.OK, dimension);
    }

    private static boolean saveState(ClearLagConfig.Data snapshot) {
        ensurePath();
        try {
            ClearLagConfig.save(filePath, snapshot);
            return true;
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.error("Salvataggio di {} fallito: {}", filePath, compactMessage(e));
            return false;
        }
    }

    private static String compactMessage(Throwable e) {
        String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        return message.replace('\r', ' ').replace('\n', ' ').replaceAll(" {2,}", " ").trim();
    }
}
