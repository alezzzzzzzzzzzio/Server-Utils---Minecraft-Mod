package com.serverwelcome.broadcast;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.prefix.TextParser;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Messaggi automatici (modulo {@code broadcast}): invia un messaggio a rotazione ogni
 * {@code intervalSeconds} secondi ai player che si trovano nei mondi selezionati
 * ({@code worlds = ["*"]} = tutti i mondi, altrimenti solo le dimensioni elencate).
 *
 * <p>Dati e impostazioni sono in {@code config/serverwelcome-broadcasts.toml}
 * ({@link BroadcastsConfig}); si modificano da comando ({@code /utils broadcast ...})
 * o a mano (con {@code /utils reload}). Il timer è a tick sul thread server
 * ({@link #onServerTick(MinecraftServer)}); se non ci sono player nei mondi scelti il
 * messaggio non viene inviato e l'indice di rotazione non avanza. Il modulo si attiva
 * e disattiva con {@code /utils module enable|disable broadcast} (stato in
 * {@code serverwelcome-modules.toml}) e con il flag {@code broadcast.enabled} di
 * {@code serverwelcome-common.toml}.</p>
 */
public final class BroadcastManager {
    public static final int TICKS_PER_SECOND = 20;

    private static volatile Path filePath;
    private static volatile int intervalSeconds = BroadcastsConfig.DEFAULT_INTERVAL_SECONDS;
    private static volatile List<String> worlds = List.of(BroadcastsConfig.ALL_WORLDS);
    private static volatile List<String> messages = List.of();
    /** Prossimo messaggio da inviare (0-based) nella rotazione. */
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
            for (String warning : load.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", BroadcastsConfig.FILE_NAME, warning);
            }
            apply(load.data());
            ServerWelcomeMod.LOGGER.info("Messaggi automatici caricati ({} messaggi, intervallo {}s, mondi: {})",
                    messages.size(), intervalSeconds, worldsDisplay());
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.error(
                    "Impossibile leggere {}: uso i valori predefiniti in memoria (il file non viene modificato). Causa: {}",
                    filePath, compactMessage(e));
            apply(new BroadcastsConfig.Data(BroadcastsConfig.DEFAULT_INTERVAL_SECONDS, List.of(BroadcastsConfig.ALL_WORLDS),
                    List.of()));
        }
    }

    /**
     * Rilegge {@code serverwelcome-broadcasts.toml} (usato da {@code /utils reload}). In caso
     * di errore mantiene i messaggi precedenti. Restituisce gli avvisi da mostrare in console.
     */
    public static synchronized List<String> reloadFromDisk() {
        ensurePath();
        try {
            BroadcastsConfig.LoadResult load = BroadcastsConfig.loadOrCreate(filePath);
            if (load.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file messaggi automatici predefinito: {}", filePath);
            }
            for (String warning : load.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", BroadcastsConfig.FILE_NAME, warning);
            }
            apply(load.data());
            ServerWelcomeMod.LOGGER.info("Messaggi automatici ricaricati ({} messaggi, intervallo {}s, mondi: {})",
                    messages.size(), intervalSeconds, worldsDisplay());
            return load.warnings();
        } catch (Exception e) {
            String message = compactMessage(e);
            ServerWelcomeMod.LOGGER.error(
                    "Reload messaggi automatici fallita ({}): mantengo i messaggi precedenti ({}). Causa: {}",
                    filePath, messages.size(), message);
            return List.of("broadcast: " + message);
        }
    }

    private static void apply(BroadcastsConfig.Data data) {
        intervalSeconds = data.intervalSeconds();
        worlds = data.worlds();
        messages = data.messages();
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

    public static int intervalSeconds() {
        return intervalSeconds;
    }

    /** Mondi destinatari: {@code ["*"]} = tutti i mondi, altrimenti elenco di dimensioni. */
    public static List<String> worlds() {
        return worlds;
    }

    public static List<String> messages() {
        return messages;
    }

    public static boolean sendsToAllWorlds() {
        return worlds.contains(BroadcastsConfig.ALL_WORLDS);
    }

    /** Mondi per log e feedback: {@code *} oppure elenco separato da virgole. */
    public static String worldsDisplay() {
        return String.join(", ", worlds);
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

    /** Azzera il conto alla rovescia: il prossimo messaggio automatico arriva dopo un intervallo pieno. */
    public static void resetTimer() {
        ticksRemaining = intervalSeconds * TICKS_PER_SECOND;
    }

    // ------------------------------------------------------------------
    // Timer (ogni tick del server)
    // ------------------------------------------------------------------

    /** Listener NeoForge ({@code ServerTickEvent.Post}): delega al timer a tick. */
    public static void onServerTickEvent(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        onServerTick(event.getServer());
    }

    /**
     * Avanza il timer dei messaggi automatici: allo scadere dell'intervallo invia il
     * messaggio corrente a chi si trova nei mondi selezionati e passa al successivo.
     * Con modulo non attivo o nessun messaggio configurato il timer resta a fine intervallo.
     */
    public static void onServerTick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        if (!ServerWelcomeConfig.SPEC.isLoaded() || !ModuleManager.isActive(ModuleId.BROADCAST)) {
            resetTimer();
            return;
        }
        List<String> snapshot = messages;
        if (snapshot.isEmpty()) {
            resetTimer();
            return;
        }
        int total = intervalSeconds * TICKS_PER_SECOND;
        int remaining = ticksRemaining;
        if (remaining < 0) {
            remaining = total;
        }
        remaining--;
        if (remaining > 0) {
            ticksRemaining = remaining;
            return;
        }
        ticksRemaining = total;
        int index = Math.floorMod(nextIndex, snapshot.size());
        int sent = broadcastAt(server, snapshot, index, true);
        if (sent == 0) {
            ConfigManager.debug("Broadcast: intervallo scaduto ma nessun player nei mondi selezionati (mondi: {})",
                    worldsDisplay());
        }
    }

    // ------------------------------------------------------------------
    // Invio (automatico e da comando)
    // ------------------------------------------------------------------

    private static int broadcastAt(MinecraftServer server, List<String> snapshot, int index, boolean advance) {
        if (server == null || server.getPlayerList() == null || snapshot.isEmpty()) {
            return 0;
        }
        int safeIndex = Math.floorMod(index, snapshot.size());
        List<ServerPlayer> recipients = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (accepts(player)) {
                recipients.add(player);
            }
        }
        if (recipients.isEmpty()) {
            return 0;
        }
        String raw = snapshot.get(safeIndex);
        Component message = buildComponent(raw);
        for (ServerPlayer player : recipients) {
            player.sendSystemMessage(message);
        }
        if (advance) {
            nextIndex = (safeIndex + 1) % snapshot.size();
        }
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: inviato messaggio {}/{} a {} player (mondi: {})",
                safeIndex + 1, snapshot.size(), recipients.size(), worldsDisplay());
        ConfigManager.debug("Broadcast: testo inviato: '{}'", TextParser.toLogText(raw));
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

    /** Esito di un invio manuale: indice 0-based del messaggio, totale messaggi e player raggiunti. */
    public record SendResult(SendStatus status, int index, int total, int players) {}

    /** Invia subito il prossimo messaggio della rotazione (avanza l'indice e azzera il timer). */
    public static SendResult sendNext(MinecraftServer server) {
        List<String> snapshot = messages;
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

    /** Invia subito uno specifico messaggio (1-based) senza avanzare la rotazione. */
    public static SendResult sendIndex(MinecraftServer server, int oneBased) {
        List<String> snapshot = messages;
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
        if (text.length() > BroadcastsConfig.MAX_MESSAGE_LENGTH) {
            return AdminStatus.TOO_LONG;
        }
        return null;
    }

    public static synchronized Result addMessage(String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        AdminStatus error = validateText(text);
        if (error != null) {
            return new Result(error, 0, null);
        }
        List<String> current = messages;
        if (current.size() >= BroadcastsConfig.MAX_MESSAGES) {
            return new Result(AdminStatus.MAX_MESSAGES, current.size(), null);
        }
        List<String> next = new ArrayList<>(current);
        next.add(text);
        if (!saveState(intervalSeconds, worlds, next)) {
            return new Result(AdminStatus.SAVE_FAILED, 0, null);
        }
        messages = List.copyOf(next);
        if (nextIndex >= messages.size()) {
            nextIndex = 0;
        }
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: aggiunto messaggio #{}: '{}'",
                messages.size(), TextParser.toLogText(text));
        return new Result(AdminStatus.OK, messages.size(), null);
    }

    public static synchronized Result setMessage(int oneBased, String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        AdminStatus error = validateText(text);
        if (error != null) {
            return new Result(error, oneBased, null);
        }
        List<String> current = messages;
        if (oneBased < 1 || oneBased > current.size()) {
            return new Result(AdminStatus.INVALID_INDEX, oneBased, null);
        }
        String previous = current.get(oneBased - 1);
        if (previous.equals(text)) {
            return new Result(AdminStatus.OK, oneBased, null);
        }
        List<String> next = new ArrayList<>(current);
        next.set(oneBased - 1, text);
        if (!saveState(intervalSeconds, worlds, next)) {
            return new Result(AdminStatus.SAVE_FAILED, oneBased, null);
        }
        messages = List.copyOf(next);
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: aggiornato messaggio #{}: '{}' -> '{}'",
                oneBased, TextParser.toLogText(previous), TextParser.toLogText(text));
        return new Result(AdminStatus.OK, oneBased, null);
    }

    public static synchronized Result removeMessage(int oneBased) {
        List<String> current = messages;
        if (oneBased < 1 || oneBased > current.size()) {
            return new Result(AdminStatus.INVALID_INDEX, oneBased, null);
        }
        String removed = current.get(oneBased - 1);
        List<String> next = new ArrayList<>(current);
        next.remove(oneBased - 1);
        if (!saveState(intervalSeconds, worlds, next)) {
            return new Result(AdminStatus.SAVE_FAILED, oneBased, null);
        }
        messages = List.copyOf(next);
        nextIndex = messages.isEmpty() ? 0 : nextIndex % messages.size();
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: rimosso messaggio #{}: '{}' (rimasti: {})",
                oneBased, TextParser.toLogText(removed), messages.size());
        return new Result(AdminStatus.OK, oneBased, null);
    }

    public static synchronized Result setInterval(int seconds) {
        if (seconds < BroadcastsConfig.MIN_INTERVAL_SECONDS || seconds > BroadcastsConfig.MAX_INTERVAL_SECONDS) {
            return new Result(AdminStatus.INVALID_INTERVAL, seconds, null);
        }
        int previous = intervalSeconds;
        if (previous == seconds) {
            resetTimer();
            return new Result(AdminStatus.OK, seconds, null);
        }
        if (!saveState(seconds, worlds, messages)) {
            return new Result(AdminStatus.SAVE_FAILED, seconds, null);
        }
        intervalSeconds = seconds;
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: intervallo cambiato da {}s a {}s", previous, seconds);
        return new Result(AdminStatus.OK, seconds, null);
    }

    public static synchronized Result worldsAll() {
        if (worlds.contains(BroadcastsConfig.ALL_WORLDS)) {
            return new Result(AdminStatus.ALREADY, 0, BroadcastsConfig.ALL_WORLDS);
        }
        if (!saveState(intervalSeconds, List.of(BroadcastsConfig.ALL_WORLDS), messages)) {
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
        if (!saveState(intervalSeconds, next, messages)) {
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
        if (!saveState(intervalSeconds, next, messages)) {
            return new Result(AdminStatus.SAVE_FAILED, 0, dimension);
        }
        worlds = List.copyOf(next);
        resetTimer();
        ServerWelcomeMod.LOGGER.info("Messaggi automatici: mondo '{}' rimosso dai destinatari (mondi: {})",
                dimension, worldsDisplay());
        return new Result(AdminStatus.OK, 0, dimension);
    }

    private static boolean saveState(int interval, List<String> worldsList, List<String> msgs) {
        ensurePath();
        try {
            BroadcastsConfig.save(filePath, new BroadcastsConfig.Data(interval, worldsList, msgs));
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
