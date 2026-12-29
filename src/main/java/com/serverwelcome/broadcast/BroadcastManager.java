package com.serverwelcome.broadcast;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.prefix.TextParser;
import com.serverwelcome.sound.SoundService;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Messaggi automatici (modulo {@code broadcast}): invia i broadcast a rotazione ai player
 * che si trovano nei mondi selezionati ({@code worlds = ["*"]} = tutti i mondi, altrimenti
 * solo le dimensioni elencate). Ogni broadcast ha le proprie impostazioni: testo,
 * intervallo di attesa prima di esso ({@code intervalSeconds}), suono di notifica
 * ({@code soundEnabled}, {@code soundId}, {@code soundVolume}, {@code soundPitch}).
 *
 * <p>Dati e impostazioni sono in {@code config/serverwelcome-broadcasts.toml}
 * ({@link BroadcastsConfig}); si modificano da comando ({@code /utils broadcast ...})
 * o a mano (con {@code /utils reload}). Il timer è a tick sul thread server
 * ({@link #onServerTick(MinecraftServer)}): dopo ogni invio si aspetta l'intervallo del
 * broadcast successivo; se non ci sono player nei mondi scelti il messaggio non viene
 * inviato, l'indice non avanza e si riprova dopo l'intervallo dello stesso broadcast. Il
 * modulo si attiva e disattiva con {@code /utils module enable|disable broadcast} (stato
 * in {@code serverwelcome-modules.toml}) e con il flag {@code broadcast.enabled} di
 * {@code serverwelcome-common.toml}.</p>
 */
public final class BroadcastManager {
    public static final int TICKS_PER_SECOND = 20;

    private static volatile Path filePath;
    private static volatile List<String> worlds = List.of(BroadcastsConfig.ALL_WORLDS);
    private static volatile List<BroadcastsConfig.Entry> broadcasts = List.of();
    /** Prossimo broadcast da inviare (0-based) nella rotazione. */
    private static volatile int nextIndex = 0;
    /** Tick rimanenti al prossimo invio automatico; -1 = da inizializzare. */
    private static volatile int ticksRemaining = -1;

    private BroadcastManager() {}

    // ------------------------------------------------------------------
    // Inizializzazione e reload
    // ------------------------------------------------------------------

    /** Chiamato da {@code ConfigManager.initialize()}: crea/legge {@code serverwelcome-broadcasts.toml}. */
    public static synchronized void initialize() {
        ensurePath();
        try {
            BroadcastsConfig.LoadResult load = BroadcastsConfig.loadOrCreate(filePath);
            if (load.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file messaggi automatici predefinito: {}", filePath);
            }
            if (load.migrated()) {
                migrateFile(load.data());
            }
            for (String warning : load.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", BroadcastsConfig.FILE_NAME, warning);
            }
            apply(load.data());
            logLoaded("caricati");
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.error(
                    "Impossibile leggere {}: uso i valori predefiniti in memoria (il file non viene modificato). Causa: {}",
                    filePath, compactMessage(e));
            apply(new BroadcastsConfig.Data(List.of(BroadcastsConfig.ALL_WORLDS), List.of()));
        }
    }

    /**
     * Rilegge {@code serverwelcome-broadcasts.toml} (usato da {@code /utils reload}). In caso
     * di errore mantiene i broadcast precedenti. Restituisce gli avvisi da mostrare in console.
     */
    public static synchronized List<String> reloadFromDisk() {
        ensurePath();
        try {
            BroadcastsConfig.LoadResult load = BroadcastsConfig.loadOrCreate(filePath);
            if (load.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file messaggi automatici predefinito: {}", filePath);
            }
            if (load.migrated()) {
                migrateFile(load.data());
            }
            for (String warning : load.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", BroadcastsConfig.FILE_NAME, warning);
            }
            apply(load.data());
            logLoaded("ricaricati");
            return load.warnings();
        } catch (Exception e) {
            String message = compactMessage(e);
            ServerWelcomeMod.LOGGER.error(
                    "Reload messaggi automatici fallita ({}): mantengo i broadcast precedenti ({}). Causa: {}",
                    filePath, broadcasts.size(), message);
            return List.of("broadcast: " + message);
        }
    }

    /** Riscrive il file nel formato 0.19 dopo la conversione da un file 0.16-0.18. */
    private static void migrateFile(BroadcastsConfig.Data data) {
        ServerWelcomeMod.LOGGER.info("File messaggi automatici in formato 0.16-0.18: convertito a [[broadcasts]] ({} broadcast)",
                data.broadcasts().size());
        try {
            BroadcastsConfig.save(filePath, data);
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.warn("Impossibile riscrivere {} nel nuovo formato: {}",
                    filePath, compactMessage(e));
        }
    }

    private static void logLoaded(String action) {
        ServerWelcomeMod.LOGGER.info("Messaggi automatici {} ({} messaggi, intervalli: {}, mondi: {})",
                action, broadcasts.size(), intervalsSummary(), worldsDisplay());
    }

    private static String intervalsSummary() {
        List<BroadcastsConfig.Entry> snapshot = broadcasts;
        if (snapshot.isEmpty()) {
            return "nessuno";
        }
        StringBuilder sb = new StringBuilder();
        for (BroadcastsConfig.Entry entry : snapshot) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(entry.intervalSeconds()).append('s');
        }
        return sb.toString();
    }

    private static void apply(BroadcastsConfig.Data data) {
        worlds = data.worlds();
        broadcasts = data.broadcasts();
        nextIndex = 0;
        resetTimer();
    }

    private static void ensurePath() {
        if (filePath == null) {
            filePath = FMLPaths.CONFIGDIR.get().resolve(BroadcastsConfig.FILE_NAME);
        }
    }

    // ------------------------------------------------------------------
    // Stato (lettura)
    // ------------------------------------------------------------------

    /** Mondi destinatari: {@code ["*"]} = tutti i mondi, altrimenti elenco di dimensioni. */
    public static List<String> worlds() {
        return worlds;
    }

    public static List<BroadcastsConfig.Entry> broadcasts() {
        return broadcasts;
    }

    /** Broadcast 1-based, oppure {@code null} se l'indice non esiste. */
    public static BroadcastsConfig.Entry broadcast(int oneBased) {
        List<BroadcastsConfig.Entry> snapshot = broadcasts;
        return oneBased >= 1 && oneBased <= snapshot.size() ? snapshot.get(oneBased - 1) : null;
    }

    public static boolean sendsToAllWorlds() {
        return worlds.contains(BroadcastsConfig.ALL_WORLDS);
    }

    /** Mondi per log e feedback: {@code *} oppure elenco separato da virgole. */
    public static String worldsDisplay() {
        return String.join(", ", worlds);
    }

    /** Riepilogo del suono di un broadcast per log e messaggi: {@code on (id, vol .., pitch ..)} oppure {@code off}. */
    public static String soundSummary(BroadcastsConfig.Entry entry) {
        if (entry == null || !entry.soundEnabled()) {
            return "off";
        }
        return "on (" + entry.soundId() + ", vol " + fmt(entry.soundVolume()) + ", pitch " + fmt(entry.soundPitch()) + ")";
    }

    public static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /** {@code true} se il player si trova in un mondo scelto per i messaggi automatici. */
    public static boolean accepts(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        String dimension = player.level().dimension().identifier().toString();
        List<String> snapshot = worlds;
        return snapshot.contains(BroadcastsConfig.ALL_WORLDS) || snapshot.contains(dimension);
    }

    private static int intervalTicks(List<BroadcastsConfig.Entry> snapshot, int index) {
        if (snapshot.isEmpty()) {
            return BroadcastsConfig.DEFAULT_INTERVAL_SECONDS * TICKS_PER_SECOND;
        }
        int safeIndex = Math.floorMod(index, snapshot.size());
        return snapshot.get(safeIndex).intervalSeconds() * TICKS_PER_SECOND;
    }

    /**
     * Azzera il conto alla rovescia: il prossimo broadcast automatico (quello puntato da
     * {@code nextIndex}) arriva dopo il proprio {@code intervalSeconds}.
     */
    public static void resetTimer() {
        ticksRemaining = intervalTicks(broadcasts, nextIndex);
    }

    // ------------------------------------------------------------------
    // Timer (ogni tick del server)
    // ------------------------------------------------------------------

    /** Listener NeoForge ({@code ServerTickEvent.Post}): delega al timer a tick. */
    public static void onServerTickEvent(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        onServerTick(event.getServer());
    }

    /**
     * Avanza il timer dei messaggi automatici: allo scadere dell'intervallo del prossimo
     * broadcast lo invia a chi si trova nei mondi selezionati, passa al successivo e
     * ricarica il timer con l'intervallo di quel broadcast. Se non ci sono destinatari
     * l'indice non avanza e si riprova dopo l'intervallo dello stesso broadcast. Con modulo
     * non attivo o nessun broadcast configurato il timer resta a fine intervallo.
     */
    public static void onServerTick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        if (!ServerWelcomeConfig.SPEC.isLoaded() || !ModuleManager.isActive(ModuleId.BROADCAST)) {
            resetTimer();
            return;
        }
        List<BroadcastsConfig.Entry> snapshot = broadcasts;
        if (snapshot.isEmpty()) {
            resetTimer();
            return;
        }
        int remaining = ticksRemaining;
        if (remaining < 0) {
            remaining = intervalTicks(snapshot, nextIndex);
        }
        remaining--;
        if (remaining > 0) {
            ticksRemaining = remaining;
            return;
        }
        int index = Math.floorMod(nextIndex, snapshot.size());
        int sent = broadcastAt(server, snapshot, index, true);
        // Se inviato: nextIndex punta al prossimo (intervallo del prossimo);
        // se nessun destinatario: nextIndex invariato (si riprova dopo lo stesso intervallo).
        ticksRemaining = intervalTicks(snapshot, nextIndex);
        if (sent == 0) {
            ConfigManager.debug("Broadcast: intervallo scaduto ma nessun player nei mondi selezionati (mondi: {})",
                    worldsDisplay());
        }
    }

    // ------------------------------------------------------------------
    // Invio (automatico e da comando)
    // ------------------------------------------------------------------

    private static int broadcastAt(MinecraftServer server, List<BroadcastsConfig.Entry> snapshot, int index,
            boolean advance) {
        if (server == null || server.getPlayerList() == null || snapshot.isEmpty()) {
            return 0;
        }
        int safeIndex = Math.floorMod(index, snapshot.size());
        BroadcastsConfig.Entry entry = snapshot.get(safeIndex);
        List<ServerPlayer> recipients = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (accepts(player)) {
                recipients.add(player);
            }
        }
        if (recipients.isEmpty()) {
            return 0;
        }
        Component message = buildComponent(entry.text());
        boolean ding = entry.soundEnabled();
        Identifier sound = ding ? Identifier.tryParse(entry.soundId()) : null;
        float volume = (float) entry.soundVolume();
        float pitch = (float) entry.soundPitch();
        for (ServerPlayer player : recipients) {
            player.sendSystemMessage(message);
            if (ding && sound != null) {
                SoundService.notification(player, sound, volume, pitch);
            }
        }
        if (advance) {
            nextIndex = (safeIndex + 1) % snapshot.size();
        }
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: inviato messaggio {}/{} a {} player (mondi: {})",
                safeIndex + 1, snapshot.size(), recipients.size(), worldsDisplay());
        ConfigManager.debug("Broadcast: testo inviato: '{}' (intervallo={}s, suono={})",
                TextParser.toLogText(entry.text()), entry.intervalSeconds(), soundSummary(entry));
        return recipients.size();
    }

    /** Testo del messaggio: placeholder {@code {server}} e colori legacy {@code §}/{@code &}. */
    private static Component buildComponent(String raw) {
        String text = raw == null ? "" : raw;
        if (ServerWelcomeConfig.SPEC.isLoaded()) {
            text = TextParser.applyPlaceholders(text, Map.of("server", ServerWelcomeConfig.WELCOME_SERVER_NAME.get()));
        }
        return TextParser.parseLegacy(text);
    }

    public enum SendStatus {
        SENT,
        NO_RECIPIENTS,
        NO_MESSAGES,
        INVALID_INDEX
    }

    /** Esito di un invio manuale: indice 0-based del broadcast, totale e player raggiunti. */
    public record SendResult(SendStatus status, int index, int total, int players) {}

    /** Invia subito il prossimo broadcast della rotazione (avanza l'indice e azzera il timer). */
    public static SendResult sendNext(MinecraftServer server) {
        List<BroadcastsConfig.Entry> snapshot = broadcasts;
        if (snapshot.isEmpty()) {
            return new SendResult(SendStatus.NO_MESSAGES, -1, 0, 0);
        }
        int index = Math.floorMod(nextIndex, snapshot.size());
        int count = broadcastAt(server, snapshot, index, true);
        resetTimer();
        if (count == 0) {
            return new SendResult(SendStatus.NO_RECIPIENTS, index, snapshot.size(), 0);
        }
        return new SendResult(SendStatus.SENT, index, snapshot.size(), count);
    }

    /** Invia subito uno specifico broadcast (1-based) senza avanzare la rotazione. */
    public static SendResult sendIndex(MinecraftServer server, int oneBased) {
        List<BroadcastsConfig.Entry> snapshot = broadcasts;
        if (snapshot.isEmpty()) {
            return new SendResult(SendStatus.NO_MESSAGES, -1, 0, 0);
        }
        if (oneBased < 1 || oneBased > snapshot.size()) {
            return new SendResult(SendStatus.INVALID_INDEX, oneBased - 1, snapshot.size(), 0);
        }
        int index = oneBased - 1;
        int count = broadcastAt(server, snapshot, index, false);
        if (count == 0) {
            return new SendResult(SendStatus.NO_RECIPIENTS, index, snapshot.size(), 0);
        }
        return new SendResult(SendStatus.SENT, index, snapshot.size(), count);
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
        MAX_MESSAGES,
        INVALID_INDEX,
        INVALID_INTERVAL,
        INVALID_WORLD,
        ALL_WORLDS,
        WORLD_NOT_FOUND,
        INVALID_SOUND,
        INVALID_VOLUME,
        INVALID_PITCH,
        SAVE_FAILED
    }

    /** Esito di una modifica: {@code index} (1-based dove applicabile) e {@code world}. */
    public record Result(AdminStatus status, int index, String world) {}

    private static AdminStatus validateText(String text) {
        if (text.isEmpty()) {
            return AdminStatus.EMPTY_TEXT;
        }
        if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
            return AdminStatus.INVALID_TEXT;
        }
        if (text.length() > BroadcastsConfig.MAX_TEXT_LENGTH) {
            return AdminStatus.TOO_LONG;
        }
        return null;
    }

    public static synchronized Result addBroadcast(String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        AdminStatus error = validateText(text);
        if (error != null) {
            return new Result(error, 0, null);
        }
        List<BroadcastsConfig.Entry> current = broadcasts;
        if (current.size() >= BroadcastsConfig.MAX_BROADCASTS) {
            return new Result(AdminStatus.MAX_MESSAGES, current.size(), null);
        }
        List<BroadcastsConfig.Entry> next = new ArrayList<>(current);
        next.add(BroadcastsConfig.defaultEntry(text));
        if (!saveState(new BroadcastsConfig.Data(worlds, next))) {
            return new Result(AdminStatus.SAVE_FAILED, 0, null);
        }
        broadcasts = List.copyOf(next);
        if (nextIndex >= broadcasts.size()) {
            nextIndex = 0;
        }
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: aggiunto broadcast #{}: '{}' (intervallo {}s, suono {})",
                broadcasts.size(), TextParser.toLogText(text), BroadcastsConfig.DEFAULT_INTERVAL_SECONDS,
                BroadcastsConfig.DEFAULT_SOUND_ID);
        return new Result(AdminStatus.OK, broadcasts.size(), null);
    }

    public static synchronized Result setBroadcastText(int oneBased, String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        AdminStatus error = validateText(text);
        if (error != null) {
            return new Result(error, oneBased, null);
        }
        List<BroadcastsConfig.Entry> current = broadcasts;
        if (oneBased < 1 || oneBased > current.size()) {
            return new Result(AdminStatus.INVALID_INDEX, oneBased, null);
        }
        BroadcastsConfig.Entry old = current.get(oneBased - 1);
        if (old.text().equals(text)) {
            return new Result(AdminStatus.OK, oneBased, null);
        }
        List<BroadcastsConfig.Entry> next = new ArrayList<>(current);
        next.set(oneBased - 1, new BroadcastsConfig.Entry(text, old.intervalSeconds(), old.soundEnabled(),
                old.soundId(), old.soundVolume(), old.soundPitch()));
        if (!saveState(new BroadcastsConfig.Data(worlds, next))) {
            return new Result(AdminStatus.SAVE_FAILED, oneBased, null);
        }
        broadcasts = List.copyOf(next);
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: broadcast #{} testo aggiornato: '{}' -> '{}'",
                oneBased, TextParser.toLogText(old.text()), TextParser.toLogText(text));
        return new Result(AdminStatus.OK, oneBased, null);
    }

    public static synchronized Result removeBroadcast(int oneBased) {
        List<BroadcastsConfig.Entry> current = broadcasts;
        if (oneBased < 1 || oneBased > current.size()) {
            return new Result(AdminStatus.INVALID_INDEX, oneBased, null);
        }
        BroadcastsConfig.Entry removed = current.get(oneBased - 1);
        List<BroadcastsConfig.Entry> next = new ArrayList<>(current);
        next.remove(oneBased - 1);
        if (!saveState(new BroadcastsConfig.Data(worlds, next))) {
            return new Result(AdminStatus.SAVE_FAILED, oneBased, null);
        }
        broadcasts = List.copyOf(next);
        nextIndex = broadcasts.isEmpty() ? 0 : nextIndex % broadcasts.size();
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: rimosso broadcast #{}: '{}' (rimasti: {})",
                oneBased, TextParser.toLogText(removed.text()), broadcasts.size());
        return new Result(AdminStatus.OK, oneBased, null);
    }

    public static synchronized Result setBroadcastInterval(int oneBased, int seconds) {
        if (seconds < BroadcastsConfig.MIN_INTERVAL_SECONDS || seconds > BroadcastsConfig.MAX_INTERVAL_SECONDS) {
            return new Result(AdminStatus.INVALID_INTERVAL, oneBased, null);
        }
        List<BroadcastsConfig.Entry> current = broadcasts;
        if (oneBased < 1 || oneBased > current.size()) {
            return new Result(AdminStatus.INVALID_INDEX, oneBased, null);
        }
        BroadcastsConfig.Entry old = current.get(oneBased - 1);
        if (old.intervalSeconds() == seconds) {
            resetTimer();
            return new Result(AdminStatus.OK, oneBased, null);
        }
        List<BroadcastsConfig.Entry> next = new ArrayList<>(current);
        next.set(oneBased - 1, new BroadcastsConfig.Entry(old.text(), seconds, old.soundEnabled(),
                old.soundId(), old.soundVolume(), old.soundPitch()));
        if (!saveState(new BroadcastsConfig.Data(worlds, next))) {
            return new Result(AdminStatus.SAVE_FAILED, oneBased, null);
        }
        broadcasts = List.copyOf(next);
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: broadcast #{} intervallo cambiato da {}s a {}s",
                oneBased, old.intervalSeconds(), seconds);
        return new Result(AdminStatus.OK, oneBased, null);
    }

    public static synchronized Result worldsAll() {
        if (worlds.contains(BroadcastsConfig.ALL_WORLDS)) {
            return new Result(AdminStatus.ALREADY, 0, BroadcastsConfig.ALL_WORLDS);
        }
        if (!saveState(new BroadcastsConfig.Data(List.of(BroadcastsConfig.ALL_WORLDS), broadcasts))) {
            return new Result(AdminStatus.SAVE_FAILED, 0, null);
        }
        worlds = List.of(BroadcastsConfig.ALL_WORLDS);
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: mondi impostati a tutti (*)");
        return new Result(AdminStatus.OK, 0, BroadcastsConfig.ALL_WORLDS);
    }

    public static synchronized Result worldsAdd(String rawWorld) {
        String token = rawWorld == null ? "" : rawWorld.trim();
        if (BroadcastsConfig.ALL_WORLDS.equals(token)) {
            return worldsAll();
        }
        Identifier id = Identifier.tryParse(token);
        if (id == null) {
            return new Result(AdminStatus.INVALID_WORLD, 0, token);
        }
        String dimension = id.toString();
        List<String> current = worlds;
        if (current.contains(dimension)) {
            return new Result(AdminStatus.ALREADY, 0, dimension);
        }
        List<String> next = new ArrayList<>();
        if (!current.contains(BroadcastsConfig.ALL_WORLDS)) {
            next.addAll(current);
        }
        next.add(dimension);
        if (!saveState(new BroadcastsConfig.Data(next, broadcasts))) {
            return new Result(AdminStatus.SAVE_FAILED, 0, dimension);
        }
        worlds = List.copyOf(next);
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: mondo '{}' aggiunto ai destinatari (mondi: {})",
                dimension, worldsDisplay());
        return new Result(AdminStatus.OK, 0, dimension);
    }

    public static synchronized Result worldsRemove(String rawWorld) {
        String token = rawWorld == null ? "" : rawWorld.trim();
        if (BroadcastsConfig.ALL_WORLDS.equals(token)) {
            return worlds.contains(BroadcastsConfig.ALL_WORLDS)
                    ? new Result(AdminStatus.ALL_WORLDS, 0, token)
                    : new Result(AdminStatus.WORLD_NOT_FOUND, 0, token);
        }
        Identifier id = Identifier.tryParse(token);
        if (id == null) {
            return new Result(AdminStatus.INVALID_WORLD, 0, token);
        }
        String dimension = id.toString();
        List<String> current = worlds;
        if (current.contains(BroadcastsConfig.ALL_WORLDS)) {
            return new Result(AdminStatus.ALL_WORLDS, 0, dimension);
        }
        if (!current.contains(dimension)) {
            return new Result(AdminStatus.WORLD_NOT_FOUND, 0, dimension);
        }
        List<String> next = new ArrayList<>(current);
        next.removeIf(dimension::equals);
        if (next.isEmpty()) {
            next.add(BroadcastsConfig.ALL_WORLDS);
        }
        if (!saveState(new BroadcastsConfig.Data(next, broadcasts))) {
            return new Result(AdminStatus.SAVE_FAILED, 0, dimension);
        }
        worlds = List.copyOf(next);
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: mondo '{}' rimosso dai destinatari (mondi: {})",
                dimension, worldsDisplay());
        return new Result(AdminStatus.OK, 0, dimension);
    }

    // ------------------------------------------------------------------
    // Suono di notifica per broadcast (da comando)
    // ------------------------------------------------------------------

    public static synchronized Result setBroadcastSoundEnabled(int oneBased, boolean enabled) {
        BroadcastsConfig.Entry old = broadcast(oneBased);
        if (old == null) {
            return new Result(AdminStatus.INVALID_INDEX, oneBased, null);
        }
        if (old.soundEnabled() == enabled) {
            return new Result(AdminStatus.ALREADY, oneBased, old.soundId());
        }
        BroadcastsConfig.Entry updated = new BroadcastsConfig.Entry(old.text(), old.intervalSeconds(), enabled,
                old.soundId(), old.soundVolume(), old.soundPitch());
        if (!replaceBroadcast(oneBased, updated)) {
            return new Result(AdminStatus.SAVE_FAILED, oneBased, null);
        }
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: broadcast #{} suono di notifica {} (suono '{}', vol {}, pitch {})",
                oneBased, enabled ? "attivato" : "disattivato", old.soundId(), fmt(old.soundVolume()), fmt(old.soundPitch()));
        return new Result(AdminStatus.OK, oneBased, old.soundId());
    }

    public static synchronized Result setBroadcastSoundId(int oneBased, String rawSound) {
        if (broadcast(oneBased) == null) {
            return new Result(AdminStatus.INVALID_INDEX, oneBased, null);
        }
        String token = rawSound == null ? "" : rawSound.trim();
        Identifier id = Identifier.tryParse(token);
        if (id == null || !BuiltInRegistries.SOUND_EVENT.containsKey(id)) {
            return new Result(AdminStatus.INVALID_SOUND, oneBased, token);
        }
        BroadcastsConfig.Entry old = broadcast(oneBased);
        String normalized = id.toString();
        if (old.soundId().equals(normalized)) {
            return new Result(AdminStatus.OK, oneBased, normalized);
        }
        BroadcastsConfig.Entry updated = new BroadcastsConfig.Entry(old.text(), old.intervalSeconds(),
                old.soundEnabled(), normalized, old.soundVolume(), old.soundPitch());
        if (!replaceBroadcast(oneBased, updated)) {
            return new Result(AdminStatus.SAVE_FAILED, oneBased, normalized);
        }
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: broadcast #{} suono di notifica cambiato da '{}' a '{}'",
                oneBased, old.soundId(), normalized);
        return new Result(AdminStatus.OK, oneBased, normalized);
    }

    public static synchronized Result setBroadcastSoundVolume(int oneBased, double value) {
        BroadcastsConfig.Entry old = broadcast(oneBased);
        if (old == null) {
            return new Result(AdminStatus.INVALID_INDEX, oneBased, null);
        }
        double rounded = BroadcastsConfig.round2(value);
        if (Double.isNaN(rounded) || Double.isInfinite(rounded)
                || rounded < BroadcastsConfig.MIN_SOUND_VOLUME || rounded > BroadcastsConfig.MAX_SOUND_VOLUME) {
            return new Result(AdminStatus.INVALID_VOLUME, oneBased, null);
        }
        if (Math.abs(old.soundVolume() - rounded) < 1e-9) {
            return new Result(AdminStatus.OK, oneBased, null);
        }
        BroadcastsConfig.Entry updated = new BroadcastsConfig.Entry(old.text(), old.intervalSeconds(),
                old.soundEnabled(), old.soundId(), rounded, old.soundPitch());
        if (!replaceBroadcast(oneBased, updated)) {
            return new Result(AdminStatus.SAVE_FAILED, oneBased, null);
        }
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: broadcast #{} volume suono cambiato da {} a {}",
                oneBased, fmt(old.soundVolume()), fmt(rounded));
        return new Result(AdminStatus.OK, oneBased, null);
    }

    public static synchronized Result setBroadcastSoundPitch(int oneBased, double value) {
        BroadcastsConfig.Entry old = broadcast(oneBased);
        if (old == null) {
            return new Result(AdminStatus.INVALID_INDEX, oneBased, null);
        }
        double rounded = BroadcastsConfig.round2(value);
        if (Double.isNaN(rounded) || Double.isInfinite(rounded)
                || rounded < BroadcastsConfig.MIN_SOUND_PITCH || rounded > BroadcastsConfig.MAX_SOUND_PITCH) {
            return new Result(AdminStatus.INVALID_PITCH, oneBased, null);
        }
        if (Math.abs(old.soundPitch() - rounded) < 1e-9) {
            return new Result(AdminStatus.OK, oneBased, null);
        }
        BroadcastsConfig.Entry updated = new BroadcastsConfig.Entry(old.text(), old.intervalSeconds(),
                old.soundEnabled(), old.soundId(), old.soundVolume(), rounded);
        if (!replaceBroadcast(oneBased, updated)) {
            return new Result(AdminStatus.SAVE_FAILED, oneBased, null);
        }
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: broadcast #{} pitch suono cambiato da {} a {}",
                oneBased, fmt(old.soundPitch()), fmt(rounded));
        return new Result(AdminStatus.OK, oneBased, null);
    }

    /** Sostituisce il broadcast 1-based salvando il file; in caso di errore nulla cambia. */
    private static boolean replaceBroadcast(int oneBased, BroadcastsConfig.Entry updated) {
        List<BroadcastsConfig.Entry> current = broadcasts;
        if (oneBased < 1 || oneBased > current.size()) {
            return false;
        }
        List<BroadcastsConfig.Entry> next = new ArrayList<>(current);
        next.set(oneBased - 1, updated);
        if (!saveState(new BroadcastsConfig.Data(worlds, next))) {
            return false;
        }
        broadcasts = List.copyOf(next);
        return true;
    }

    private static boolean saveState(BroadcastsConfig.Data data) {
        ensurePath();
        try {
            BroadcastsConfig.save(filePath, data);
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
