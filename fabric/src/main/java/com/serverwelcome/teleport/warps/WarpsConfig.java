package com.serverwelcome.teleport.warps;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.resources.Identifier;

/**
 * File dei warp globali ({@code config/serverwelcome-warps.toml}).
 *
 * <p>Schema: array di tabelle {@code [[warps]]} con {@code name}, {@code world}
 * (dimensione, es. {@code minecraft:overworld}), {@code x}, {@code y}, {@code z},
 * {@code yaw}, {@code pitch} e {@code price} (0 = gratuito). Il file viene creato
 * vuoto ({@code warps = []}) se assente e riscritto dal gestore a ogni modifica; voci
 * non valide vengono ignorate con un avviso.</p>
 */
public final class WarpsConfig {
    public static final String FILE_NAME = "serverwelcome-warps.toml";
    public static final Pattern NAME_PATTERN = Pattern.compile("^[a-z0-9_-]{1,32}$");

    private static final String HEADER = """
            # Warp globali di Server Utils.
            #
            # Ogni warp ([[warps]]):
            #   name   = identificativo del warp (/warp <name>, /setwarp <name>, /delwarp <name>)
            #   world  = dimensione (es. "minecraft:overworld")
            #   x, y, z, yaw, pitch = posizione e rotazione di destinazione
            #   price  = costo di utilizzo (0 = gratuito; si imposta con /utils warp setprice)
            #
            # I warp si creano nel punto in cui si trova l'admin con /setwarp <name> e si
            # eliminano con /delwarp <name>; il prezzo si modifica con /utils warp setprice.
            """;

    private static final String DEFAULT_FILE = HEADER + "\nwarps = []\n";

    private WarpsConfig() {}

    public record LoadResult(List<Warp> warps, boolean created, List<String> warnings) {}

    public static LoadResult loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.writeString(file, DEFAULT_FILE, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            return new LoadResult(List.of(), true, List.of());
        }

        CommentedConfig root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = new TomlParser().parse(reader);
        }

        List<String> warnings = new ArrayList<>();
        Object rawWarps = root == null ? null : root.get("warps");
        if (rawWarps == null) {
            return new LoadResult(List.of(), false, warnings);
        }
        if (!(rawWarps instanceof List<?> entries)) {
            warnings.add("warps deve essere una lista di tabelle [[warps]]: nessun warp caricato");
            return new LoadResult(List.of(), false, warnings);
        }

        List<Warp> warps = new ArrayList<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        int index = 0;
        for (Object entry : entries) {
            if (!(entry instanceof UnmodifiableConfig table)) {
                warnings.add("warps[" + index + "]: attesa una tabella, voce ignorata");
                index++;
                continue;
            }
            Object rawName = table.get("name");
            if (!(rawName instanceof String nameValue) || nameValue.isBlank()) {
                warnings.add("warps[" + index + "]: 'name' mancante o vuoto, warp ignorato");
                index++;
                continue;
            }
            String name = nameValue.trim().toLowerCase(Locale.ROOT);
            if (!NAME_PATTERN.matcher(name).matches()) {
                warnings.add("warps[" + index + "]: nome non valido '" + name + "' (ammessi [a-z0-9_-], max 32), ignorato");
                index++;
                continue;
            }
            if (seen.putIfAbsent(name, Boolean.TRUE) != null) {
                warnings.add("warps[" + index + "]: nome duplicato '" + name + "', warp ignorato");
                index++;
                continue;
            }
            Object rawWorld = table.get("world");
            Identifier world = rawWorld instanceof String s ? Identifier.tryParse(s.trim()) : null;
            if (world == null) {
                warnings.add("warps['" + name + "']: 'world' mancante o non valido, warp ignorato");
                index++;
                continue;
            }
            double x = numberOr(table.get("x"), 0.0);
            double y = numberOr(table.get("y"), 0.0);
            double z = numberOr(table.get("z"), 0.0);
            float yaw = (float) numberOr(table.get("yaw"), 0.0);
            float pitch = (float) numberOr(table.get("pitch"), 0.0);
            double price = Math.max(0.0, numberOr(table.get("price"), 0.0));
            if (Double.isNaN(price) || Double.isInfinite(price)) {
                price = 0.0;
            }
            price = Math.round(price * 100.0) / 100.0;
            warps.add(new Warp(name, world, x, y, z, yaw, pitch, price));
            index++;
        }
        return new LoadResult(List.copyOf(warps), false, List.copyOf(warnings));
    }

    private static double numberOr(Object raw, double fallback) {
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            return Double.isNaN(value) || Double.isInfinite(value) ? fallback : value;
        }
        return fallback;
    }

    /** Riscrive il file dei warp con l'elenco indicato. */
    public static void save(Path file, List<Warp> warps) throws IOException {
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        if (warps.isEmpty()) {
            sb.append("warps = []\n");
        } else {
            for (Warp warp : warps) {
                sb.append("[[warps]]\n");
                sb.append("name = \"").append(warp.name()).append("\"\n");
                sb.append("world = \"").append(warp.dimension()).append("\"\n");
                sb.append("x = ").append(Double.toString(warp.x())).append('\n');
                sb.append("y = ").append(Double.toString(warp.y())).append('\n');
                sb.append("z = ").append(Double.toString(warp.z())).append('\n');
                sb.append("yaw = ").append(Float.toString(warp.yaw())).append('\n');
                sb.append("pitch = ").append(Float.toString(warp.pitch())).append('\n');
                sb.append("price = ").append(Double.toString(warp.price())).append("\n\n");
            }
        }
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
    }
}
