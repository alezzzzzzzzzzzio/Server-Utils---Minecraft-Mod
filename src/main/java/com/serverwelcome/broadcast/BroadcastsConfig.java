package com.serverwelcome.broadcast;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.Identifier;

/**
 * File dei messaggi automatici ({@code config/serverwelcome-broadcasts.toml}).
 *
 * <p>Schema: {@code intervalSeconds} (secondi tra un messaggio e il successivo,
 * 5..86400, default 300), {@code worlds} (lista di dimensioni in cui inviare i
 * messaggi; {@code ["*"]} = tutti i mondi), {@code messages} (testi inviati a
 * rotazione, uno per intervallo; colori legacy {@code §}/{@code &} e placeholder
 * {@code {server}}), piu' il suono di notifica: {@code soundEnabled} (default true),
 * {@code soundId} (suono vanilla del registro, default {@code minecraft:block.note_block.pling}),
 * {@code soundVolume} (0.1..2.0, default 0.9) e {@code soundPitch} (0.5..2.0, default 1.4).
 * Il file viene creato con valori predefiniti se assente e riscritto dal gestore a ogni
 * modifica da comando; voci non valide vengono ignorate con un avviso.</p>
 */
public final class BroadcastsConfig {
    public static final String FILE_NAME = "serverwelcome-broadcasts.toml";
    public static final int DEFAULT_INTERVAL_SECONDS = 300;
    public static final int MIN_INTERVAL_SECONDS = 5;
    public static final int MAX_INTERVAL_SECONDS = 86400;
    public static final int MAX_MESSAGES = 100;
    public static final int MAX_MESSAGE_LENGTH = 512;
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

    private static final List<String> DEFAULT_MESSAGES = List.of(
            "&6[Server Utils] &fBenvenuto su &e{server}&f!",
            "&6[Server Utils] &fUsa &e/utils help &fper vedere i comandi disponibili.");

    private static final String HEADER = """
            # Messaggi automatici di Server Utils (broadcast periodici).
            #
            # Ogni intervallo viene inviato un messaggio, in rotazione nell'ordine di 'messages'.
            #   intervalSeconds = secondi tra un messaggio e il successivo (5..86400; default 300)
            #   worlds          = mondi in cui inviare i messaggi: ["*"] = tutti i mondi, oppure
            #                     elenco di dimensioni (es. ["minecraft:overworld", "minecraft:the_nether"])
            #   messages        = testi dei messaggi; colori legacy con § o &;
            #                     {server} viene sostituito con welcome.serverName di serverwelcome-common.toml
            #   soundEnabled    = true/false: suono di notifica a ogni destinatario del messaggio
            #   soundId         = suono vanilla del registro (default "minecraft:block.note_block.pling", tipo ding)
            #   soundVolume     = volume del suono (0.1..2.0; moltiplicato per [sounds] volume; default 0.9)
            #   soundPitch      = pitch del suono (0.5..2.0; default 1.4)
            #
            # Modificabili da comando: /utils broadcast list|add|set|remove|interval|worlds|send|sound
            # (lo stato del modulo e' in serverwelcome-modules.toml: /utils module enable|disable broadcast).
            """;

    private BroadcastsConfig() {}

    /**
     * Contenuto del file: intervallo in secondi, mondi destinatari, messaggi in rotazione
     * e suono di notifica (attivo/disattivo, id registro, volume, pitch).
     */
    public record Data(int intervalSeconds, List<String> worlds, List<String> messages,
            boolean soundEnabled, String soundId, double soundVolume, double soundPitch) {
        public boolean sendsToAllWorlds() {
            return worlds.contains(ALL_WORLDS);
        }
    }

    public record LoadResult(Data data, boolean created, List<String> warnings) {}

    public static Data defaults() {
        return new Data(DEFAULT_INTERVAL_SECONDS, List.of(ALL_WORLDS), DEFAULT_MESSAGES,
                DEFAULT_SOUND_ENABLED, DEFAULT_SOUND_ID, DEFAULT_SOUND_VOLUME, DEFAULT_SOUND_PITCH);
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
            return new LoadResult(defaults, true, List.of());
        }

        CommentedConfig root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = new TomlParser().parse(reader);
        }

        List<String> warnings = new ArrayList<>();
        int interval = DEFAULT_INTERVAL_SECONDS;
        Object rawInterval = root == null ? null : root.get("intervalSeconds");
        if (rawInterval != null) {
            if (rawInterval instanceof Number number) {
                int value = number.intValue();
                if (value < MIN_INTERVAL_SECONDS || value > MAX_INTERVAL_SECONDS) {
                    warnings.add("intervalSeconds=" + value + " fuori intervallo ("
                            + MIN_INTERVAL_SECONDS + ".." + MAX_INTERVAL_SECONDS + "): uso "
                            + DEFAULT_INTERVAL_SECONDS);
                } else {
                    interval = value;
                }
            } else {
                warnings.add("intervalSeconds non numerico: uso " + DEFAULT_INTERVAL_SECONDS);
            }
        }

        List<String> worlds = loadWorlds(root, warnings);
        List<String> messages = loadMessages(root, warnings);
        boolean soundEnabled = loadSoundEnabled(root, warnings);
        String soundId = loadSoundId(root, warnings);
        double soundVolume = loadRangedDouble(root, warnings, "soundVolume", DEFAULT_SOUND_VOLUME,
                MIN_SOUND_VOLUME, MAX_SOUND_VOLUME);
        double soundPitch = loadRangedDouble(root, warnings, "soundPitch", DEFAULT_SOUND_PITCH,
                MIN_SOUND_PITCH, MAX_SOUND_PITCH);
        return new LoadResult(new Data(interval, worlds, messages, soundEnabled, soundId, soundVolume, soundPitch),
                false, List.copyOf(warnings));
    }

    private static boolean loadSoundEnabled(CommentedConfig root, List<String> warnings) {
        Object raw = root == null ? null : root.get("soundEnabled");
        if (raw == null) {
            return DEFAULT_SOUND_ENABLED;
        }
        if (raw instanceof Boolean value) {
            return value;
        }
        warnings.add("soundEnabled non booleano: uso " + DEFAULT_SOUND_ENABLED);
        return DEFAULT_SOUND_ENABLED;
    }

    private static String loadSoundId(CommentedConfig root, List<String> warnings) {
        Object raw = root == null ? null : root.get("soundId");
        if (raw == null) {
            return DEFAULT_SOUND_ID;
        }
        if (!(raw instanceof String s)) {
            warnings.add("soundId non testuale: uso " + DEFAULT_SOUND_ID);
            return DEFAULT_SOUND_ID;
        }
        Identifier id = Identifier.tryParse(s.trim());
        if (id == null) {
            warnings.add("soundId non valido '" + s + "': uso " + DEFAULT_SOUND_ID);
            return DEFAULT_SOUND_ID;
        }
        return id.toString();
    }

    private static double loadRangedDouble(CommentedConfig root, List<String> warnings, String key,
            double fallback, double min, double max) {
        Object raw = root == null ? null : root.get(key);
        if (raw == null) {
            return fallback;
        }
        if (!(raw instanceof Number number)) {
            warnings.add(key + " non numerico: uso " + fallback);
            return fallback;
        }
        double value = number.doubleValue();
        if (Double.isNaN(value) || Double.isInfinite(value) || value < min || value > max) {
            warnings.add(key + "=" + value + " fuori intervallo (" + min + ".." + max + "): uso " + fallback);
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

    private static List<String> loadMessages(CommentedConfig root, List<String> warnings) {
        Object raw = root == null ? null : root.get("messages");
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> entries)) {
            warnings.add("messages deve essere una lista di testi: nessun messaggio caricato");
            return List.of();
        }
        List<String> messages = new ArrayList<>();
        int skippedForLimit = 0;
        for (Object entry : entries) {
            if (!(entry instanceof String s)) {
                warnings.add("messages: voce non testuale ignorata");
                continue;
            }
            String text = s.strip();
            if (text.isEmpty()) {
                warnings.add("messages: messaggio vuoto ignorato");
                continue;
            }
            if (text.length() > MAX_MESSAGE_LENGTH) {
                warnings.add("messages: messaggio troppo lungo (" + text.length() + " > "
                        + MAX_MESSAGE_LENGTH + ") ignorato");
                continue;
            }
            if (messages.size() >= MAX_MESSAGES) {
                skippedForLimit++;
                continue;
            }
            messages.add(text);
        }
        if (skippedForLimit > 0) {
            warnings.add("messages: ignorati " + skippedForLimit + " messaggi oltre il massimo di " + MAX_MESSAGES);
        }
        return List.copyOf(messages);
    }

    /** Riscrive il file dei messaggi automatici con i dati indicati. */
    public static void save(Path file, Data data) throws IOException {
        writeFile(file, data);
    }

    private static void writeFile(Path file, Data data) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        sb.append("intervalSeconds = ").append(data.intervalSeconds()).append('\n');
        sb.append("worlds = [");
        for (int i = 0; i < data.worlds().size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(quote(data.worlds().get(i)));
        }
        sb.append("]\n");
        sb.append("soundEnabled = ").append(data.soundEnabled()).append('\n');
        sb.append("soundId = ").append(quote(data.soundId())).append('\n');
        sb.append("soundVolume = ").append(Double.toString(round2(data.soundVolume()))).append('\n');
        sb.append("soundPitch = ").append(Double.toString(round2(data.soundPitch()))).append('\n');
        if (data.messages().isEmpty()) {
            sb.append("messages = []\n");
        } else {
            sb.append("messages = [\n");
            for (String message : data.messages()) {
                sb.append("    ").append(quote(message)).append(",\n");
            }
            sb.append("]\n");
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
