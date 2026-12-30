package com.serverwelcome.clearlag;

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
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.resources.Identifier;

/**
 * File ClearLag ({@code config/serverwelcome-clearlag.toml}), gestito dal modulo
 * {@code clearlag}.
 *
 * <p>Schema: {@code enabled} (abilita la pulizia automatica), {@code intervalSeconds}
 * (secondi tra due pulizie, 5..604800, default 300; accetta anche durate come
 * {@code 5m}, {@code 1h}), {@code warningEnabled}/{@code warningSeconds}/ {@code warningText}
 * (avviso prima della pulizia, anticipo 1..3600 s, default 10), {@code cleanupMessageEnabled}/
 * {@code cleanupMessageText} (messaggio a fine pulizia), {@code minAgeSeconds} (0..86400,
 * 0 = tutti i drop), {@code excludedItems} (ID, #tag o wildcard) e {@code worlds}
 * ({@code ["*"]} = tutti i mondi oppure elenco di dimensioni). I testi supportano i
 * colori legacy {@code §}/{@code &} e i segnaposto {@code {server}}, {@code {count}},
 * {@code {seconds}}. Valori mancanti o non validi usano il default con un avviso.</p>
 */
public final class ClearLagConfig {
    public static final String FILE_NAME = "serverwelcome-clearlag.toml";
    public static final boolean DEFAULT_ENABLED = true;
    public static final int DEFAULT_INTERVAL_SECONDS = 300;
    public static final int MIN_INTERVAL_SECONDS = 5;
    public static final int MAX_INTERVAL_SECONDS = 604800;
    public static final boolean DEFAULT_WARNING_ENABLED = true;
    public static final int DEFAULT_WARNING_SECONDS = 10;
    public static final int MIN_WARNING_SECONDS = 1;
    public static final int MAX_WARNING_SECONDS = 3600;
    public static final String DEFAULT_WARNING_TEXT =
            "&e[ClearLag] &fI drop a terra verranno rimossi tra &c{seconds} &fsecondi!";
    public static final boolean DEFAULT_CLEANUP_MESSAGE_ENABLED = true;
    public static final String DEFAULT_CLEANUP_MESSAGE_TEXT =
            "&a[ClearLag] &fRimossi &e{count} &fdrop dal terreno.";
    public static final int DEFAULT_MIN_AGE_SECONDS = 0;
    public static final int MIN_AGE_SECONDS = 0;
    public static final int MAX_AGE_SECONDS = 86400;
    public static final int MAX_TEXT_LENGTH = 512;
    public static final int MAX_EXCLUDED_ITEMS = 200;
    /** Valore speciale di {@code worlds}: pulisce in tutti i mondi. */
    public static final String ALL_WORLDS = "*";

    private static final String HEADER = """
            # ClearLag di Server Utils: pulizia periodica dei drop a terra per liberare RAM.
            #
            # enabled               = true/false: abilita la pulizia automatica (oltre al modulo clearlag
            #                         in serverwelcome-modules.toml: /utils module enable|disable clearlag)
            # intervalSeconds       = secondi tra una pulizia e l'altra (5..604800 = 7 giorni; default 300).
            #                         Accetta anche durate come stringa: "5m", "15m", "1h", "1d".
            # warningEnabled        = true/false: invia un messaggio di avvertenza prima della pulizia
            # warningSeconds        = secondi di anticipo dell'avvertenza rispetto alla pulizia (1..3600; default 10)
            # warningText           = testo dell'avvertenza; segnaposto {seconds} = secondi mancanti,
            #                         {server} = welcome.serverName di serverwelcome-common.toml;
            #                         colori legacy con § o &
            # cleanupMessageEnabled = true/false: invia un messaggio ai player a fine pulizia
            # cleanupMessageText    = testo del messaggio di pulizia; segnaposto {count} = drop rimossi,
            #                         {server}; colori legacy con § o &
            # minAgeSeconds         = eta' minima (secondi) dei drop da rimuovere: 0 = tutti (0..86400; default 0)
            # excludedItems         = elenco di oggetti esclusi dalla pulizia: ID (minecraft:diamond),
            #                         tag (#minecraft:swords) o wildcard (*_sword, minecraft:*_ore).
            #                         Lista vuota = nessuna esclusione.
            # worlds                = mondi in cui pulire: ["*"] = tutti i mondi, oppure elenco di
            #                         dimensioni (es. ["minecraft:overworld", "minecraft:the_nether"]).
            #
            # Modificabili da comando: /utils clearlag status|now|on|off|interval|warning|message|minage|exclude|worlds
            """;

    private ClearLagConfig() {}

    /**
     * Impostazioni del modulo ClearLag: {@code enabled}, {@code intervalSeconds},
     * {@code warningEnabled}/{@code warningSeconds}/{@code warningText},
     * {@code cleanupMessageEnabled}/{@code cleanupMessageText}, {@code minAgeSeconds},
     * {@code excludedItems} e {@code worlds}.
     */
    public record Data(boolean enabled, int intervalSeconds, boolean warningEnabled, int warningSeconds,
            String warningText, boolean cleanupMessageEnabled, String cleanupMessageText, int minAgeSeconds,
            List<String> excludedItems, List<String> worlds) {
        public boolean cleansAllWorlds() {
            return worlds.contains(ALL_WORLDS);
        }

        public Data withEnabled(boolean value) {
            return new Data(value, intervalSeconds, warningEnabled, warningSeconds, warningText,
                    cleanupMessageEnabled, cleanupMessageText, minAgeSeconds, excludedItems, worlds);
        }

        public Data withIntervalSeconds(int value) {
            return new Data(enabled, value, warningEnabled, warningSeconds, warningText,
                    cleanupMessageEnabled, cleanupMessageText, minAgeSeconds, excludedItems, worlds);
        }

        public Data withWarningEnabled(boolean value) {
            return new Data(enabled, intervalSeconds, value, warningSeconds, warningText,
                    cleanupMessageEnabled, cleanupMessageText, minAgeSeconds, excludedItems, worlds);
        }

        public Data withWarningSeconds(int value) {
            return new Data(enabled, intervalSeconds, warningEnabled, value, warningText,
                    cleanupMessageEnabled, cleanupMessageText, minAgeSeconds, excludedItems, worlds);
        }

        public Data withWarningText(String value) {
            return new Data(enabled, intervalSeconds, warningEnabled, warningSeconds, value,
                    cleanupMessageEnabled, cleanupMessageText, minAgeSeconds, excludedItems, worlds);
        }

        public Data withCleanupMessageEnabled(boolean value) {
            return new Data(enabled, intervalSeconds, warningEnabled, warningSeconds, warningText,
                    value, cleanupMessageText, minAgeSeconds, excludedItems, worlds);
        }

        public Data withCleanupMessageText(String value) {
            return new Data(enabled, intervalSeconds, warningEnabled, warningSeconds, warningText,
                    cleanupMessageEnabled, value, minAgeSeconds, excludedItems, worlds);
        }

        public Data withMinAgeSeconds(int value) {
            return new Data(enabled, intervalSeconds, warningEnabled, warningSeconds, warningText,
                    cleanupMessageEnabled, cleanupMessageText, value, excludedItems, worlds);
        }

        public Data withExcludedItems(List<String> value) {
            return new Data(enabled, intervalSeconds, warningEnabled, warningSeconds, warningText,
                    cleanupMessageEnabled, cleanupMessageText, minAgeSeconds, value, worlds);
        }

        public Data withWorlds(List<String> value) {
            return new Data(enabled, intervalSeconds, warningEnabled, warningSeconds, warningText,
                    cleanupMessageEnabled, cleanupMessageText, minAgeSeconds, excludedItems, value);
        }
    }

    public record LoadResult(Data data, boolean created, List<String> warnings) {}

    public static Data defaults() {
        return new Data(DEFAULT_ENABLED, DEFAULT_INTERVAL_SECONDS, DEFAULT_WARNING_ENABLED, DEFAULT_WARNING_SECONDS,
                DEFAULT_WARNING_TEXT, DEFAULT_CLEANUP_MESSAGE_ENABLED, DEFAULT_CLEANUP_MESSAGE_TEXT,
                DEFAULT_MIN_AGE_SECONDS, List.of(), List.of(ALL_WORLDS));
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
        boolean enabled = readBoolean(root == null ? null : root.get("enabled"), "enabled",
                DEFAULT_ENABLED, warnings);
        int interval = readSeconds(root == null ? null : root.get("intervalSeconds"), "intervalSeconds",
                DEFAULT_INTERVAL_SECONDS, MIN_INTERVAL_SECONDS, MAX_INTERVAL_SECONDS, warnings);
        boolean warningEnabled = readBoolean(root == null ? null : root.get("warningEnabled"), "warningEnabled",
                DEFAULT_WARNING_ENABLED, warnings);
        int warningSeconds = readSeconds(root == null ? null : root.get("warningSeconds"), "warningSeconds",
                DEFAULT_WARNING_SECONDS, MIN_WARNING_SECONDS, MAX_WARNING_SECONDS, warnings);
        String warningText = readText(root == null ? null : root.get("warningText"), "warningText",
                DEFAULT_WARNING_TEXT, warnings);
        boolean cleanupMessageEnabled = readBoolean(root == null ? null : root.get("cleanupMessageEnabled"),
                "cleanupMessageEnabled", DEFAULT_CLEANUP_MESSAGE_ENABLED, warnings);
        String cleanupMessageText = readText(root == null ? null : root.get("cleanupMessageText"),
                "cleanupMessageText", DEFAULT_CLEANUP_MESSAGE_TEXT, warnings);
        int minAgeSeconds = readSeconds(root == null ? null : root.get("minAgeSeconds"), "minAgeSeconds",
                DEFAULT_MIN_AGE_SECONDS, MIN_AGE_SECONDS, MAX_AGE_SECONDS, warnings);
        List<String> excludedItems = loadExcluded(root == null ? null : root.get("excludedItems"), warnings);
        List<String> worlds = loadWorlds(root == null ? null : root.get("worlds"), warnings);
        Data data = new Data(enabled, interval, warningEnabled, warningSeconds, warningText,
                cleanupMessageEnabled, cleanupMessageText, minAgeSeconds, excludedItems, worlds);
        return new LoadResult(data, false, List.copyOf(warnings));
    }

    // ------------------------------------------------------------------
    // Campi con validazione tollerante
    // ------------------------------------------------------------------

    private static boolean readBoolean(Object raw, String label, boolean fallback, List<String> warnings) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Boolean value) {
            return value;
        }
        warnings.add(label + " non booleano: uso " + fallback);
        return fallback;
    }

    private static int readSeconds(Object raw, String label, int fallback, int min, int max, List<String> warnings) {
        if (raw == null) {
            return fallback;
        }
        long value;
        if (raw instanceof String text) {
            OptionalLong parsed = DurationParser.parse(text);
            if (parsed.isEmpty()) {
                warnings.add(label + "='" + text + "' non valido (usa secondi oppure s/m/h/d): uso " + fallback);
                return fallback;
            }
            value = parsed.getAsLong();
        } else if (raw instanceof Number number) {
            value = number.longValue();
        } else {
            warnings.add(label + " non numerico: uso " + fallback);
            return fallback;
        }
        if (value < min || value > max) {
            warnings.add(label + "=" + value + " fuori intervallo (" + min + ".." + max + "): uso " + fallback);
            return fallback;
        }
        return (int) value;
    }

    private static String readText(Object raw, String label, String fallback, List<String> warnings) {
        if (raw == null) {
            return fallback;
        }
        if (!(raw instanceof String s)) {
            warnings.add(label + " non testuale: uso il testo predefinito");
            return fallback;
        }
        String text = s.strip();
        if (text.isEmpty()) {
            warnings.add(label + " vuoto: uso il testo predefinito");
            return fallback;
        }
        if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
            warnings.add(label + " con a capo: uso il testo predefinito");
            return fallback;
        }
        if (text.length() > MAX_TEXT_LENGTH) {
            warnings.add(label + " troppo lungo (" + text.length() + " > " + MAX_TEXT_LENGTH
                    + "): uso il testo predefinito");
            return fallback;
        }
        return text;
    }

    private static List<String> loadExcluded(Object raw, List<String> warnings) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> entries)) {
            warnings.add("excludedItems deve essere una lista di oggetti (ID, #tag o wildcard): nessuna esclusione caricata");
            return List.of();
        }
        Set<String> result = new LinkedHashSet<>();
        int skippedForLimit = 0;
        for (Object item : entries) {
            if (!(item instanceof String s)) {
                warnings.add("excludedItems: voce non testuale ignorata");
                continue;
            }
            Optional<String> normalized = ClearLagRules.normalizePattern(s);
            if (normalized.isEmpty()) {
                warnings.add("excludedItems: pattern non valido '" + s + "' ignorato");
                continue;
            }
            if (result.contains(normalized.get())) {
                continue;
            }
            if (result.size() >= MAX_EXCLUDED_ITEMS) {
                skippedForLimit++;
                continue;
            }
            result.add(normalized.get());
        }
        if (skippedForLimit > 0) {
            warnings.add("excludedItems: ignorati " + skippedForLimit + " pattern oltre il massimo di "
                    + MAX_EXCLUDED_ITEMS);
        }
        return List.copyOf(result);
    }

    private static List<String> loadWorlds(Object raw, List<String> warnings) {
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

    public static void save(Path file, Data data) throws IOException {
        writeFile(file, data);
    }

    private static void writeFile(Path file, Data data) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        sb.append("enabled = ").append(data.enabled()).append('\n');
        sb.append("intervalSeconds = ").append(data.intervalSeconds()).append('\n');
        sb.append("warningEnabled = ").append(data.warningEnabled()).append('\n');
        sb.append("warningSeconds = ").append(data.warningSeconds()).append('\n');
        sb.append("warningText = ").append(quote(data.warningText())).append('\n');
        sb.append("cleanupMessageEnabled = ").append(data.cleanupMessageEnabled()).append('\n');
        sb.append("cleanupMessageText = ").append(quote(data.cleanupMessageText())).append('\n');
        sb.append("minAgeSeconds = ").append(data.minAgeSeconds()).append('\n');
        sb.append("excludedItems = [");
        for (int i = 0; i < data.excludedItems().size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(quote(data.excludedItems().get(i)));
        }
        sb.append("]\n");
        sb.append("worlds = [");
        for (int i = 0; i < data.worlds().size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(quote(data.worlds().get(i)));
        }
        sb.append("]\n");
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
