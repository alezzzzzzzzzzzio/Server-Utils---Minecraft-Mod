package com.serverwelcome.spawn;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;

/**
 * File dello spawn del server ({@code config/serverwelcome-spawn.toml}), gestito dal
 * modulo {@code spawn}.
 *
 * <p>Schema: {@code active} (boolean: {@code true} dopo il primo {@code /utils setspawn}),
 * {@code world} (dimensione, es. {@code minecraft:overworld}), {@code x}, {@code y},
 * {@code z} (coordinate intere del blocco), {@code yaw} e {@code pitch} (rotazione).
 * Il file viene creato con {@code active = false} se assente e riscritto a ogni
 * {@code /utils setspawn}; valori mancanti o non validi usano il default con un avviso.</p>
 */
public final class SpawnConfig {
    public static final String FILE_NAME = "serverwelcome-spawn.toml";

    private static final String HEADER = """
            # Spawn del server di Server Utils (modulo spawn).
            #
            # active      = true dopo /utils setspawn: con il modulo spawn attivo ogni player che
            #               entra nel server viene portato esattamente in questo punto (e lo spawn
            #               della world viene aggiornato per il rispawn).
            # world       = dimensione dello spawn (es. "minecraft:overworld")
            # x, y, z     = blocco dello spawn (coordinate intere del blocco dove si trovava il player)
            # yaw, pitch  = rotazione dello spawn
            #
            # Il file viene aggiornato da /utils setspawn [player]; non serve modificarlo a mano.
            # Per disattivare il comportamento usare /utils module disable spawn.
            """;

    private SpawnConfig() {}

    /** Dati dello spawn: {@code active} indica se e' stato impostato con {@code /utils setspawn}. */
    public record SpawnData(boolean active, Identifier world, int x, int y, int z, float yaw, float pitch) {
        public static SpawnData defaultData() {
            return new SpawnData(false, Identifier.withDefaultNamespace("overworld"), 0, 64, 0, 0.0F, 0.0F);
        }
    }

    public record LoadResult(SpawnData data, boolean created, List<String> warnings) {}

    public static LoadResult loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            SpawnData defaults = SpawnData.defaultData();
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.writeString(file, render(defaults), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            return new LoadResult(defaults, true, List.of());
        }

        CommentedConfig root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = new TomlParser().parse(reader);
        }

        List<String> warnings = new ArrayList<>();
        SpawnData defaults = SpawnData.defaultData();
        boolean active = false;
        Object rawActive = root == null ? null : root.get("active");
        if (rawActive instanceof Boolean value) {
            active = value;
        } else if (rawActive != null) {
            warnings.add("active: atteso true/false, uso false");
        }

        Identifier world = defaults.world();
        Object rawWorld = root == null ? null : root.get("world");
        if (rawWorld instanceof String text) {
            Identifier parsed = Identifier.tryParse(text.trim());
            if (parsed != null) {
                world = parsed;
            } else {
                warnings.add("world non valido '" + text + "': uso " + world);
            }
        } else if (rawWorld != null) {
            warnings.add("world: atteso un id di dimensione, uso " + world);
        }

        int x = intOr(root, "x", defaults.x(), warnings);
        int y = intOr(root, "y", defaults.y(), warnings);
        int z = intOr(root, "z", defaults.z(), warnings);
        float yaw = floatOr(root, "yaw", defaults.yaw(), warnings);
        float pitch = floatOr(root, "pitch", defaults.pitch(), warnings);
        return new LoadResult(new SpawnData(active, world, x, y, z, yaw, pitch), false, List.copyOf(warnings));
    }

    /** Riscrive il file dello spawn con i dati indicati. */
    public static void save(Path file, SpawnData data) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, render(data), StandardCharsets.UTF_8);
    }

    private static String render(SpawnData data) {
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        sb.append("active = ").append(data.active()).append('\n');
        sb.append("world = \"").append(data.world()).append("\"\n");
        sb.append("x = ").append(data.x()).append('\n');
        sb.append("y = ").append(data.y()).append('\n');
        sb.append("z = ").append(data.z()).append('\n');
        sb.append("yaw = ").append(Float.toString(data.yaw())).append('\n');
        sb.append("pitch = ").append(Float.toString(data.pitch())).append('\n');
        return sb.toString();
    }

    private static int intOr(CommentedConfig root, String key, int fallback, List<String> warnings) {
        Object raw = root == null ? null : root.get(key);
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (!Double.isNaN(value) && !Double.isInfinite(value)) {
                return (int) Math.round(value);
            }
        }
        warnings.add(key + ": atteso un numero intero, uso " + fallback);
        return fallback;
    }

    private static float floatOr(CommentedConfig root, String key, float fallback, List<String> warnings) {
        Object raw = root == null ? null : root.get(key);
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (!Double.isNaN(value) && !Double.isInfinite(value)) {
                return (float) value;
            }
        }
        warnings.add(key + ": atteso un numero, uso " + fallback);
        return fallback;
    }
}
