package com.serverwelcome.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.compat.ServerContext;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Configurazione TOML basata su NightConfig con la stessa forma d'uso di
 * {@code ModConfigSpec} di NeoForge (solo il sottoinsieme di API usato da
 * {@link ServerWelcomeConfig}): {@code define}, {@code defineInRange},
 * {@code defineInList}, {@code defineListAllowEmpty}, commenti, sezioni
 * {@code push}/{@code pop}, {@code get}/{@code set}, {@code save}, {@code isLoaded}.
 *
 * <p>Il file ({@code config/serverwelcome-common.toml}) ha gli stessi nomi di chiave,
 * valori predefiniti e commenti della versione NeoForge. Se il file manca viene creato;
 * le chiavi mancanti vengono aggiunte con il predefinito; i valori non validi vengono
 * sostituiti con il predefinito (o limitati all'intervallo) e segnalati negli avvisi.
 * La rilettura da disco è gestita da {@link ConfigManager} (hot reload).</p>
 */
public final class TomlConfigSpec {
    private final String fileName;
    private final List<ConfigValue<?>> values;
    private final Map<String, List<String>> sectionComments;
    private final List<String> rootComments;
    private volatile boolean loaded = false;

    private TomlConfigSpec(String fileName, List<ConfigValue<?>> values,
            Map<String, List<String>> sectionComments, List<String> rootComments) {
        this.fileName = fileName;
        this.values = List.copyOf(values);
        this.sectionComments = sectionComments;
        this.rootComments = rootComments;
    }

    public boolean isLoaded() {
        return loaded;
    }

    public String fileName() {
        return fileName;
    }

    public Path filePath() {
        return ServerContext.configDir().resolve(fileName);
    }

    /**
     * Primo caricamento: crea il file con i valori predefiniti se assente, altrimenti
     * legge i valori e riscrive il file se mancano chiavi o ci sono valori non validi.
     */
    public synchronized List<String> load() {
        Path path = filePath();
        List<String> warnings = new ArrayList<>();
        boolean dirty = false;
        if (!Files.exists(path)) {
            loaded = true;
            writeToDisk(path);
            return warnings;
        }
        CommentedConfig root = parse(path, warnings);
        if (root == null) {
            // File non valido: uso i predefiniti in memoria e riscrivo il file.
            for (ConfigValue<?> value : values) {
                value.resetToDefault();
            }
            loaded = true;
            writeToDisk(path);
            return warnings;
        }
        dirty = readValues(root, warnings);
        loaded = true;
        if (dirty) {
            writeToDisk(path);
        }
        return warnings;
    }

    /** Rilegge il file da disco (hot reload o {@code /utils reload}): in caso di errore mantiene i valori attuali. */
    public synchronized List<String> reloadFromDisk() {
        Path path = filePath();
        List<String> warnings = new ArrayList<>();
        if (!Files.exists(path)) {
            for (ConfigValue<?> value : values) {
                value.resetToDefault();
            }
            writeToDisk(path);
            return warnings;
        }
        CommentedConfig root = parse(path, warnings);
        if (root == null) {
            warnings.add("file " + fileName + " non valido: mantenuti i valori precedenti");
            return warnings;
        }
        boolean dirty = readValues(root, warnings);
        if (dirty) {
            writeToDisk(path);
        }
        return warnings;
    }

    /** Scrive i valori correnti (con commenti e sezioni) nel file di configurazione. */
    public synchronized void save() {
        writeToDisk(filePath());
    }

    private CommentedConfig parse(Path path, List<String> warnings) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return new TomlParser().parse(reader);
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.error("Impossibile leggere {}: {}", path, e.toString());
            warnings.add("lettura " + fileName + " fallita: " + e.getMessage());
            return null;
        }
    }

    private boolean readValues(UnmodifiableConfig root, List<String> warnings) {
        boolean dirty = false;
        for (ConfigValue<?> value : values) {
            Object raw;
            try {
                raw = root.get(value.path);
            } catch (RuntimeException e) {
                raw = null;
            }
            if (value.load(raw, warnings)) {
                dirty = true;
            }
        }
        return dirty;
    }

    private void writeToDisk(Path path) {
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, render(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ServerWelcomeMod.LOGGER.error("Salvataggio di {} fallito: {}", path, e.toString());
        }
    }

    private String render() {
        StringBuilder sb = new StringBuilder();
        for (String line : rootComments) {
            sb.append("# ").append(line).append('\n');
        }
        if (!rootComments.isEmpty()) {
            sb.append('\n');
        }
        String currentTable = "";
        boolean firstTable = true;
        for (ConfigValue<?> value : values) {
            String table = value.table();
            if (!table.equals(currentTable)) {
                currentTable = table;
                if (!table.isEmpty()) {
                    if (!firstTable) {
                        sb.append('\n');
                    }
                    for (String line : sectionComments.getOrDefault(table, List.of())) {
                        sb.append("# ").append(line).append('\n');
                    }
                    sb.append('[').append(table).append("]\n");
                }
                firstTable = false;
            }
            for (String line : value.comments) {
                sb.append('\t').append("# ").append(line).append('\n');
            }
            sb.append('\t').append(value.key()).append(" = ").append(value.render()).append('\n');
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Builder
    // ------------------------------------------------------------------

    public static final class Builder {
        private final List<String> path = new ArrayList<>();
        private final List<String> pendingComments = new ArrayList<>();
        private final List<ConfigValue<?>> values = new ArrayList<>();
        private final Map<String, List<String>> sectionComments = new LinkedHashMap<>();
        private final List<String> rootComments = new ArrayList<>();

        public Builder comment(String... lines) {
            for (String line : lines) {
                if (line != null) {
                    pendingComments.add(line);
                }
            }
            return this;
        }

        public Builder push(String section) {
            String key = joinPath(path);
            if (!pendingComments.isEmpty()) {
                sectionComments.put(key.isEmpty() ? section : key + "." + section, List.copyOf(pendingComments));
                pendingComments.clear();
            }
            path.add(section);
            return this;
        }

        public Builder pop() {
            if (!path.isEmpty()) {
                path.remove(path.size() - 1);
            }
            return this;
        }

        private String fullPath(String name) {
            String prefix = joinPath(path);
            return prefix.isEmpty() ? name : prefix + "." + name;
        }

        private List<String> takeComments() {
            List<String> copy = List.copyOf(pendingComments);
            pendingComments.clear();
            return copy;
        }

        private <V extends ConfigValue<?>> V add(V value) {
            values.add(value);
            return value;
        }

        public BooleanValue define(String name, boolean defaultValue) {
            return add(new BooleanValue(fullPath(name), takeComments(), defaultValue));
        }

        public ConfigValue<String> define(String name, String defaultValue) {
            return add(new ConfigValue<>(fullPath(name), takeComments(), defaultValue,
                    raw -> {
                        if (raw instanceof String s) {
                            return s;
                        }
                        throw new IllegalArgumentException();
                    },
                    TomlConfigSpec::tomlString));
        }

        public IntValue defineInRange(String name, int defaultValue, int min, int max) {
            return add(new IntValue(fullPath(name), takeComments(), defaultValue, min, max));
        }

        public DoubleValue defineInRange(String name, double defaultValue, double min, double max) {
            return add(new DoubleValue(fullPath(name), takeComments(), defaultValue, min, max));
        }

        public ConfigValue<String> defineInList(String name, String defaultValue, List<String> acceptable) {
            return add(new ConfigValue<>(fullPath(name), takeComments(), defaultValue,
                    raw -> {
                        if (raw instanceof String s && acceptable.contains(s)) {
                            return s;
                        }
                        throw new IllegalArgumentException();
                    },
                    TomlConfigSpec::tomlString));
        }

        public ConfigValue<List<? extends String>> defineListAllowEmpty(String name, List<String> defaults,
                Supplier<String> elementSupplier, Predicate<Object> validator) {
            List<? extends String> def = List.copyOf(defaults);
            return add(new ConfigValue<>(fullPath(name), takeComments(), def,
                    raw -> {
                        if (!(raw instanceof List<?> list)) {
                            throw new IllegalArgumentException();
                        }
                        List<String> result = new ArrayList<>();
                        for (Object item : list) {
                            if (item instanceof String s && validator.test(s)) {
                                result.add(s);
                            }
                        }
                        return List.copyOf(result);
                    },
                    TomlConfigSpec::tomlStringList));
        }

        public TomlConfigSpec build(String fileName) {
            if (!pendingComments.isEmpty()) {
                rootComments.addAll(pendingComments);
                pendingComments.clear();
            }
            return new TomlConfigSpec(fileName, values, sectionComments, rootComments);
        }

        private static String joinPath(List<String> path) {
            return String.join(".", path);
        }
    }

    // ------------------------------------------------------------------
    // Valori
    // ------------------------------------------------------------------

    public static class ConfigValue<T> {
        private final String path;
        private final List<String> comments;
        private final T defaultValue;
        private final Function<Object, T> parser;
        private final Function<T, String> formatter;
        private T value;

        ConfigValue(String path, List<String> comments, T defaultValue, Function<Object, T> parser,
                Function<T, String> formatter) {
            this.path = path;
            this.comments = comments;
            this.defaultValue = defaultValue;
            this.parser = parser;
            this.formatter = formatter;
            this.value = defaultValue;
        }

        public T get() {
            return value;
        }

        public void set(T newValue) {
            this.value = newValue == null ? defaultValue : newValue;
        }

        void resetToDefault() {
            this.value = defaultValue;
        }

        String path() {
            return path;
        }

        String table() {
            int dot = path.lastIndexOf('.');
            return dot < 0 ? "" : path.substring(0, dot);
        }

        String key() {
            int dot = path.lastIndexOf('.');
            return dot < 0 ? path : path.substring(dot + 1);
        }

        String render() {
            return formatter.apply(value == null ? defaultValue : value);
        }

        /** Legge il valore grezzo; restituisce {@code true} se il file va riscritto. */
        boolean load(Object raw, List<String> warnings) {
            if (raw == null) {
                value = defaultValue;
                return true;
            }
            try {
                T parsed = parser.apply(raw);
                if (parsed == null) {
                    throw new IllegalArgumentException();
                }
                value = parsed;
                return false;
            } catch (RuntimeException e) {
                value = defaultValue;
                warnings.add(path + ": valore non valido (" + raw + "), uso il predefinito " + render());
                return true;
            }
        }
    }

    public static final class BooleanValue extends ConfigValue<Boolean> {
        BooleanValue(String path, List<String> comments, boolean defaultValue) {
            super(path, comments, defaultValue,
                    raw -> {
                        if (raw instanceof Boolean b) {
                            return b;
                        }
                        throw new IllegalArgumentException();
                    },
                    v -> Boolean.TRUE.equals(v) ? "true" : "false");
        }
    }

    public static final class IntValue extends ConfigValue<Integer> {
        IntValue(String path, List<String> comments, int defaultValue, int min, int max) {
            super(path, comments, defaultValue,
                    raw -> parseRangedInt(raw, min, max),
                    v -> Integer.toString(v == null ? defaultValue : v));
        }

        private static Integer parseRangedInt(Object raw, int min, int max) {
            if (!(raw instanceof Number number)) {
                throw new IllegalArgumentException();
            }
            double d = number.doubleValue();
            if (d != Math.rint(d)) {
                throw new IllegalArgumentException();
            }
            int value = number.intValue();
            return Math.max(min, Math.min(max, value));
        }
    }

    public static final class DoubleValue extends ConfigValue<Double> {
        DoubleValue(String path, List<String> comments, double defaultValue, double min, double max) {
            super(path, comments, defaultValue,
                    raw -> parseRangedDouble(raw, min, max),
                    v -> formatDouble(v == null ? defaultValue : v));
        }

        private static Double parseRangedDouble(Object raw, double min, double max) {
            if (!(raw instanceof Number number)) {
                throw new IllegalArgumentException();
            }
            double value = number.doubleValue();
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                throw new IllegalArgumentException();
            }
            return Math.max(min, Math.min(max, value));
        }
    }

    // ------------------------------------------------------------------
    // Serializzazione TOML
    // ------------------------------------------------------------------

    private static String formatDouble(double value) {
        if (!Double.isNaN(value) && !Double.isInfinite(value) && value == Math.rint(value)
                && Math.abs(value) < 1.0e15) {
            return ((long) value) + ".0";
        }
        return Double.toString(value);
    }

    private static String tomlString(String s) {
        String text = Objects.requireNonNullElse(s, "");
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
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

    private static String tomlStringList(List<? extends String> values) {
        StringBuilder sb = new StringBuilder("[");
        if (values != null) {
            boolean first = true;
            for (String value : values) {
                if (!first) {
                    sb.append(", ");
                }
                sb.append(tomlString(value));
                first = false;
            }
        }
        return sb.append(']').toString();
    }
}
