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
 * {@code {server}}). Il file viene creato con valori predefiniti se assente e
 * riscritto dal gestore a ogni modifica da comando; voci non valide vengono
 * ignorate con un avviso.</p>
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
            #
            # Modificabili da comando: /utils broadcast list|add|set|remove|interval|worlds|send
            # (lo stato del modulo e' in serverwelcome-modules.toml: /utils module enable|disable broadcast).
            """;

    private BroadcastsConfig() {}

    /** Contenuto del file: intervallo in secondi, mondi destinatari e messaggi in rotazione. */
    public record Data(int intervalSeconds, List<String> worlds, List<String> messages) {
        public boolean sendsToAllWorlds() {
            return worlds.contains(ALL_WORLDS);
        }
    }

    public record LoadResult(Data data, boolean created, List<String> warnings) {}

    public static LoadResult loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            Data defaults = new Data(DEFAULT_INTERVAL_SECONDS, List.of(ALL_WORLDS), DEFAULT_MESSAGES);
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
        return new LoadResult(new Data(interval, worlds, messages), false, List.copyOf(warnings));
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
