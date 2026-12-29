package com.serverwelcome.broadcast;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.serverwelcome.util.DurationParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.resources.Identifier;

/**
 * File dei messaggi automatici ({@code config/serverwelcome-broadcasts.toml}, formato 0.19).
 *
 * <p>Schema: {@code worlds} (globale: {@code ["*"]} = tutti i mondi, altrimenti elenco di
 * dimensioni) e una lista di tabelle {@code [[broadcasts]]}; ogni broadcast ha:
 * {@code text} (colori legacy {@code §}/{@code &}, placeholder {@code {server}}),
 * {@code intervalSeconds} (5..604800 = 7 giorni, default 300: secondi di attesa <b>prima</b> di questo
 * broadcast), {@code soundEnabled} (default true), {@code soundId} (suono vanilla del
 * registro, default {@code minecraft:block.note_block.pling}), {@code soundVolume}
 * (0.1..2.0, default 0.9) e {@code soundPitch} (0.5..2.0, default 1.4).</p>
 *
 * <p>Compatibilità: un file del formato 0.16-0.18 (con {@code intervalSeconds},
 * {@code soundEnabled}/{@code soundId}/{@code soundVolume}/{@code soundPitch} globali e
 * {@code messages} come lista di stringhe) viene convertito automaticamente in memoria e
 * segnalato con {@code migrated = true}: ogni vecchio messaggio diventa un broadcast con
 * l'intervallo e il suono globali. Voci non valide vengono ignorate con un avviso.</p>
 */
public final class BroadcastsConfig {
    public static final String FILE_NAME = "serverwelcome-broadcasts.toml";
    public static final int DEFAULT_INTERVAL_SECONDS = 300;
    public static final int MIN_INTERVAL_SECONDS = 5;
    public static final int MAX_INTERVAL_SECONDS = 604800;
    public static final int MAX_BROADCASTS = 100;
    public static final int MAX_TEXT_LENGTH = 512;
    /** Valore speciale di {@code worlds}: invia in tutti i mondi. */
    public static final String ALL_WORLDS = "*";

    public static final boolean DEFAULT_SOUND_ENABLED = true;
    /** Suono di notifica predefinito: "ding" della note block (vanilla). */
    public static final String DEFAULT_SOUND_ID = "minecraft:block.note_block.pling";
    public static final double DEFAULT_SOUND_VOLUME = 0.9;
    public static final double DEFAULT_SOUND_PITCH = 1.4;
    public static final double MIN_SOUND_VOLUME = 0.1;
    public static final double MAX_SOUND_VOLUME = 2.0;
    public static final double MIN_SOUND_PITCH = 0.5;
    public static final double MAX_SOUND_PITCH = 2.0;

    private static final String HEADER = """
            # Messaggi automatici di Server Utils (broadcast periodici).
            #
            # worlds = mondi in cui inviare i messaggi: ["*"] = tutti i mondi, oppure elenco di
            #          dimensioni (es. ["minecraft:overworld", "minecraft:the_nether"]). Vale per tutti.
            #
            # Ogni broadcast ([[broadcasts]]) ha le proprie impostazioni:
            #   text            = testo del messaggio; colori legacy con § o &;
            #                     {server} viene sostituito con welcome.serverName di serverwelcome-common.toml
            #   intervalSeconds = secondi di attesa PRIMA di questo broadcast (5..604800 = 7 giorni; default 300):
            #                     dopo il broadcast precedente (o dall'avvio) si aspetta questo intervallo.
            #                     Accetta anche durate brevi come stringa: "30s", "15m", "2h", "1d", "1h 30m".
            #   soundEnabled    = true/false: suono di notifica per questo broadcast
            #   soundId         = suono vanilla del registro (default "minecraft:block.note_block.pling", tipo ding)
            #   soundVolume     = volume del suono (0.1..2.0; moltiplicato per [sounds] volume; default 0.9)
            #   soundPitch      = pitch del suono (0.5..2.0; default 1.4)
            #
            # I broadcast vengono inviati a rotazione, uno alla volta, ai player nei mondi scelti.
            # Modificabili da comando: /utils broadcast list|add|set|remove|interval|worlds|send|sound
            # (lo stato del modulo e' in serverwelcome-modules.toml: /utils module enable|disable broadcast).
            """;

    private BroadcastsConfig() {}

    /**
     * Un broadcast: {@code text}, {@code intervalSeconds} (attesa prima di questo broadcast),
     * {@code soundEnabled}, {@code soundId}, {@code soundVolume}, {@code soundPitch}.
     */
    public record Entry(String text, int intervalSeconds, boolean soundEnabled, String soundId,
            double soundVolume, double soundPitch) {}

    /** Contenuto del file: mondi destinatari globali e broadcast in rotazione. */
    public record Data(List<String> worlds, List<Entry> broadcasts) {
        public boolean sendsToAllWorlds() {
            return worlds.contains(ALL_WORLDS);
        }
    }

    /**
     * Esito del caricamento: {@code created} = file creato ora; {@code migrated} = file in
     * formato 0.16-0.18 convertito (il chiamante dovrebbe riscriverlo nel nuovo formato).
     */
    public record LoadResult(Data data, boolean created, boolean migrated, List<String> warnings) {}

    /** Broadcast con valori predefiniti (intervallo 300 s, suono ding attivo 0.9 / 1.4). */
    public static Entry defaultEntry(String text) {
        return new Entry(text, DEFAULT_INTERVAL_SECONDS, DEFAULT_SOUND_ENABLED, DEFAULT_SOUND_ID,
                DEFAULT_SOUND_VOLUME, DEFAULT_SOUND_PITCH);
    }

    public static Data defaults() {
        return new Data(List.of(ALL_WORLDS), List.of(
                defaultEntry("&6[Server Utils] &fBenvenuto su &e{server}&f!"),
                defaultEntry("&6[Server Utils] &fUsa &e/utils help &fper vedere i comandi disponibili.")));
    }

    /** Arrotonda volume/pitch a 2 decimali (stessa precisione di comandi e messaggi). */
    public static double round2(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return value;
        }
        return Math.round(value * 100.0) / 100.0;
    }

    public static LoadResult loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            Data defaults = defaults();
            writeFile(file, defaults);
            return new LoadResult(defaults, true, false, List.of());
        }

        CommentedConfig root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = new TomlParser().parse(reader);
        }

        List<String> warnings = new ArrayList<>();
        List<String> worlds = loadWorlds(root, warnings);
        Object rawBroadcasts = root == null ? null : root.get("broadcasts");
        Object rawLegacyMessages = root == null ? null : root.get("messages");
        boolean migrated = false;
        List<Entry> broadcasts;
        if (rawBroadcasts != null) {
            broadcasts = loadBroadcasts(rawBroadcasts, warnings);
        } else if (rawLegacyMessages != null) {
            broadcasts = migrateLegacy(root, rawLegacyMessages, warnings);
            migrated = true;
        } else {
            broadcasts = List.of();
        }
        return new LoadResult(new Data(worlds, broadcasts), false, migrated, List.copyOf(warnings));
    }

    // ------------------------------------------------------------------
    // Formato 0.19: [[broadcasts]]
    // ------------------------------------------------------------------

    private static List<Entry> loadBroadcasts(Object raw, List<String> warnings) {
        if (!(raw instanceof List<?> entries)) {
            warnings.add("broadcasts deve essere una lista di tabelle [[broadcasts]]: nessun broadcast caricato");
            return List.of();
        }
        List<Entry> result = new ArrayList<>();
        int index = 0;
        int skippedForLimit = 0;
        for (Object item : entries) {
            String label = "broadcasts[" + index + "]";
            if (!(item instanceof UnmodifiableConfig table)) {
                warnings.add(label + ": attesa una tabella, broadcast ignorato");
                index++;
                continue;
            }
            Object rawText = table.get("text");
            if (!(rawText instanceof String s)) {
                warnings.add(label + ": 'text' mancante, broadcast ignorato");
                index++;
                continue;
            }
            String text = s.strip();
            if (text.isEmpty()) {
                warnings.add(label + ": 'text' vuoto, broadcast ignorato");
                index++;
                continue;
            }
            if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
                warnings.add(label + ": 'text' con a capo, broadcast ignorato");
                index++;
                continue;
            }
            if (text.length() > MAX_TEXT_LENGTH) {
                warnings.add(label + ": 'text' troppo lungo (" + text.length() + " > "
                        + MAX_TEXT_LENGTH + "), broadcast ignorato");
                index++;
                continue;
            }
            if (result.size() >= MAX_BROADCASTS) {
                skippedForLimit++;
                index++;
                continue;
            }
            int interval = readInterval(table.get("intervalSeconds"), label + ".intervalSeconds", warnings);
            boolean soundEnabled = readSoundEnabled(table.get("soundEnabled"), label + ".soundEnabled", warnings);
            String soundId = readSoundId(table.get("soundId"), label + ".soundId", warnings);
            double volume = readRangedDouble(table.get("soundVolume"), label + ".soundVolume",
                    DEFAULT_SOUND_VOLUME, MIN_SOUND_VOLUME, MAX_SOUND_VOLUME, warnings);
            double pitch = readRangedDouble(table.get("soundPitch"), label + ".soundPitch",
                    DEFAULT_SOUND_PITCH, MIN_SOUND_PITCH, MAX_SOUND_PITCH, warnings);
            result.add(new Entry(text, interval, soundEnabled, soundId, volume, pitch));
            index++;
        }
        if (skippedForLimit > 0) {
            warnings.add("broadcasts: ignorati " + skippedForLimit + " broadcast oltre il massimo di " + MAX_BROADCASTS);
        }
        return List.copyOf(result);
    }

    // ------------------------------------------------------------------
    // Migrazione dal formato 0.16-0.18 (messages + impostazioni globali)
    // ------------------------------------------------------------------

    private static List<Entry> migrateLegacy(CommentedConfig root, Object rawMessages, List<String> warnings) {
        int interval = readInterval(root.get("intervalSeconds"), "intervalSeconds", warnings);
        boolean soundEnabled = readSoundEnabled(root.get("soundEnabled"), "soundEnabled", warnings);
        String soundId = readSoundId(root.get("soundId"), "soundId", warnings);
        double volume = readRangedDouble(root.get("soundVolume"), "soundVolume",
                DEFAULT_SOUND_VOLUME, MIN_SOUND_VOLUME, MAX_SOUND_VOLUME, warnings);
        double pitch = readRangedDouble(root.get("soundPitch"), "soundPitch",
                DEFAULT_SOUND_PITCH, MIN_SOUND_PITCH, MAX_SOUND_PITCH, warnings);
        if (!(rawMessages instanceof List<?> entries)) {
            warnings.add("messages deve essere una lista di testi: nessun broadcast caricato");
            return List.of();
        }
        List<Entry> result = new ArrayList<>();
        int skippedForLimit = 0;
        for (Object item : entries) {
            if (!(item instanceof String s)) {
                warnings.add("messages: voce non testuale ignorata");
                continue;
            }
            String text = s.strip();
            if (text.isEmpty()) {
                warnings.add("messages: messaggio vuoto ignorato");
                continue;
            }
            if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
                warnings.add("messages: messaggio con a capo ignorato");
                continue;
            }
            if (text.length() > MAX_TEXT_LENGTH) {
                warnings.add("messages: messaggio troppo lungo (" + text.length() + " > "
                        + MAX_TEXT_LENGTH + ") ignorato");
                continue;
            }
            if (result.size() >= MAX_BROADCASTS) {
                skippedForLimit++;
                continue;
            }
            result.add(new Entry(text, interval, soundEnabled, soundId, volume, pitch));
        }
        if (skippedForLimit > 0) {
            warnings.add("messages: ignorati " + skippedForLimit + " messaggi oltre il massimo di " + MAX_BROADCASTS);
        }
        return List.copyOf(result);
    }

    // ------------------------------------------------------------------
    // Campi con validazione tollerante
    // ------------------------------------------------------------------

    private static int readInterval(Object raw, String label, List<String> warnings) {
        if (raw == null) {
            return DEFAULT_INTERVAL_SECONDS;
        }
        if (raw instanceof String text) {
            OptionalLong parsed = DurationParser.parse(text);
            if (parsed.isEmpty()) {
                warnings.add(label + "='" + text + "' non valido (usa secondi oppure s/m/h/d): uso "
                        + DEFAULT_INTERVAL_SECONDS);
                return DEFAULT_INTERVAL_SECONDS;
            }
            long value = parsed.getAsLong();
            if (value < MIN_INTERVAL_SECONDS || value > MAX_INTERVAL_SECONDS) {
                warnings.add(label + "=" + value + " fuori intervallo ("
                        + MIN_INTERVAL_SECONDS + ".." + MAX_INTERVAL_SECONDS + "): uso "
                        + DEFAULT_INTERVAL_SECONDS);
                return DEFAULT_INTERVAL_SECONDS;
            }
            return (int) value;
        }
        if (raw instanceof Number number) {
            int value = number.intValue();
            if (value < MIN_INTERVAL_SECONDS || value > MAX_INTERVAL_SECONDS) {
                warnings.add(label + "=" + value + " fuori intervallo ("
                        + MIN_INTERVAL_SECONDS + ".." + MAX_INTERVAL_SECONDS + "): uso "
                        + DEFAULT_INTERVAL_SECONDS);
                return DEFAULT_INTERVAL_SECONDS;
            }
            return value;
        }
        warnings.add(label + " non numerico: uso " + DEFAULT_INTERVAL_SECONDS);
        return DEFAULT_INTERVAL_SECONDS;
    }

    private static boolean readSoundEnabled(Object raw, String label, List<String> warnings) {
        if (raw == null) {
            return DEFAULT_SOUND_ENABLED;
        }
        if (raw instanceof Boolean value) {
            return value;
        }
        warnings.add(label + " non booleano: uso " + DEFAULT_SOUND_ENABLED);
        return DEFAULT_SOUND_ENABLED;
    }

    private static String readSoundId(Object raw, String label, List<String> warnings) {
        if (raw == null) {
            return DEFAULT_SOUND_ID;
        }
        if (!(raw instanceof String s)) {
            warnings.add(label + " non testuale: uso " + DEFAULT_SOUND_ID);
            return DEFAULT_SOUND_ID;
        }
        Identifier id = Identifier.tryParse(s.trim());
        if (id == null) {
            warnings.add(label + " non valido '" + s + "': uso " + DEFAULT_SOUND_ID);
            return DEFAULT_SOUND_ID;
        }
        return id.toString();
    }

    private static double readRangedDouble(Object raw, String label, double fallback, double min, double max,
            List<String> warnings) {
        if (raw == null) {
            return fallback;
        }
        if (!(raw instanceof Number number)) {
            warnings.add(label + " non numerico: uso " + fallback);
            return fallback;
        }
        double value = number.doubleValue();
        if (Double.isNaN(value) || Double.isInfinite(value) || value < min || value > max) {
            warnings.add(label + "=" + value + " fuori intervallo (" + min + ".." + max + "): uso " + fallback);
            return fallback;
        }
        return round2(value);
    }

    private static List<String> loadWorlds(CommentedConfig root, List<String> warnings) {
        Object raw = root == null ? null : root.get("worlds");
        if (raw == null) {
            return List.of(ALL_WORLDS);
        }
        if (!(raw instanceof List<?> entries)) {
            warnings.add("worlds deve essere una lista di dimensioni (es. [\"*\"]): uso tutti i mondi");
            return List.of(ALL_WORLDS);
        }
        if (entries.isEmpty()) {
            warnings.add("worlds vuoto: uso tutti i mondi");
            return List.of(ALL_WORLDS);
        }
        for (Object entry : entries) {
            if (entry instanceof String s && ALL_WORLDS.equals(s.trim())) {
                return List.of(ALL_WORLDS);
            }
        }
        Set<String> result = new LinkedHashSet<>();
        for (Object entry : entries) {
            if (!(entry instanceof String s)) {
                warnings.add("worlds: voce non testuale ignorata");
                continue;
            }
            Identifier id = Identifier.tryParse(s.trim());
            if (id == null) {
                warnings.add("worlds: dimensione non valida '" + s + "' ignorata");
                continue;
            }
            result.add(id.toString());
        }
        if (result.isEmpty()) {
            warnings.add("worlds: nessuna dimensione valida, uso tutti i mondi");
            return List.of(ALL_WORLDS);
        }
        return List.copyOf(result);
    }

    // ------------------------------------------------------------------
    // Scrittura
    // ------------------------------------------------------------------

    /** Riscrive il file dei messaggi automatici con i dati indicati (formato 0.19). */
    public static void save(Path file, Data data) throws IOException {
        writeFile(file, data);
    }

    private static void writeFile(Path file, Data data) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        sb.append("worlds = [");
        for (int i = 0; i < data.worlds().size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(quote(data.worlds().get(i)));
        }
        sb.append("]\n");
        if (data.broadcasts().isEmpty()) {
            sb.append("broadcasts = []\n");
        } else {
            for (Entry entry : data.broadcasts()) {
                sb.append("\n[[broadcasts]]\n");
                sb.append("text = ").append(quote(entry.text())).append('\n');
                sb.append("intervalSeconds = ").append(entry.intervalSeconds()).append('\n');
                sb.append("soundEnabled = ").append(entry.soundEnabled()).append('\n');
                sb.append("soundId = ").append(quote(entry.soundId())).append('\n');
                sb.append("soundVolume = ").append(Double.toString(round2(entry.soundVolume()))).append('\n');
                sb.append("soundPitch = ").append(Double.toString(round2(entry.soundPitch()))).append('\n');
            }
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    /** Stringa TOML con escape di virgolette, barre rovesce e caratteri di controllo. */
    private static String quote(String value) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
