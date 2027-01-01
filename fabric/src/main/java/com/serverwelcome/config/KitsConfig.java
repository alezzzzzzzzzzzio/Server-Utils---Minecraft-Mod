package com.serverwelcome.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.serverwelcome.kit.Kit;
import com.serverwelcome.kit.KitType;
import com.serverwelcome.util.DurationParser;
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
import java.util.Optional;
import java.util.OptionalLong;
import java.util.regex.Pattern;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

/**
 * File dei kit ({@code config/serverwelcome-kits.toml}).
 *
 * <p>Schema: array di tabelle {@code [[kits]]} con {@code id}, {@code displayName},
 * {@code description} e {@code icon} opzionali (testo del negozio e oggetto icona in SNBT),
 * {@code type} ({@code free}|{@code permanent}|{@code single}), {@code price},
 * {@code cooldownSeconds}, {@code firstJoin} (riscatto automatico al primo join) e
 * {@code items} (lista di stringhe SNBT ottenute da {@link ItemStack#CODEC} con
 * {@link RegistryOps}, così da preservare componenti/NBT anche di item moddati).</p>
 *
 * <p>Il file viene creato vuoto se assente e riscritto dal gestore dei kit a ogni
 * modifica; voci non valide vengono ignorate con avviso (il file non viene
 * sovrascritto in caso di errore di lettura).</p>
 */
public final class KitsConfig {
    public static final String FILE_NAME = "serverwelcome-kits.toml";
    public static final Pattern ID_PATTERN = Pattern.compile("^[a-z0-9_-]{1,32}$");
    public static final int DEFAULT_COOLDOWN_SECONDS = 0;
    public static final int MAX_COOLDOWN_SECONDS = 604800;
    public static final int MAX_DESCRIPTION_LENGTH = 256;
    public static final boolean DEFAULT_FIRST_JOIN = false;

    private static final String HEADER = """
            # Kit di ServerWelcome.
            #
            # Ogni kit ([[kits]]):
            #   id              = identificativo usato nei comandi (/serverkits claim <id>, /utils kit ...)
            #   displayName     = nome mostrato nel negozio e nei messaggi
            #   description     = testo mostrato nel negozio sotto il nome (opzionale, max 256 caratteri;
            #                     accetta colori legacy & o sezione; per andare a capo usare \\n)
            #   icon            = oggetto mostrato come icona nel negozio, in formato SNBT (opzionale;
            #                     se assente viene usato il primo oggetto del kit)
            #   type            = "free" | "permanent" | "single"
            #                     free      = gratuito, riscattabile sempre
            #                     permanent = si paga una volta e resta sbloccato per sempre
            #                     single    = si paga ogni volta: ogni acquisto consegna il kit una volta
            #   price           = prezzo (0 per i kit gratuiti, maggiore di 0 per permanent/single)
            #   cooldownSeconds = secondi di attesa tra un riscatto/acquisto e il successivo
            #                     (0 = nessun cooldown; max 604800 = 7 giorni). Vale per tutti i tipi di kit.
            #                     Accetta anche durate brevi come stringa: "30s", "15m", "2h", "1d", "1h 30m".
            #   firstJoin       = true se il kit viene riscattato automaticamente al primo join
            #                     del player (default false). Dopo il riscatto vale cooldownSeconds:
            #                     il player deve attendere la fine del cooldown prima di riscattarlo di nuovo.
            #   items           = oggetti del kit in formato SNBT (creati con /utils kit create)
            #
            # I kit si gestiscono da comando:
            #   /utils kit create|replace|delete|displayname|description|icon|firstjoin|set|cooldown|list|give
            """;

    private static final String DEFAULT_FILE = HEADER + "\nkits = []\n";

    private KitsConfig() {}

    public record LoadResult(List<Kit> kits, boolean created, List<String> warnings) {}

    /**
     * Carica i kit dal file, creandolo vuoto se non esiste.
     *
     * @throws IOException se il file non è leggibile/scrivibile
     * @throws com.electronwill.nightconfig.core.io.ParsingException se il TOML non è valido
     */
    public static LoadResult loadOrCreate(Path file, RegistryOps<Tag> ops) throws IOException {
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
        Object rawKits = root == null ? null : root.get("kits");
        if (rawKits == null) {
            return new LoadResult(List.of(), false, warnings);
        }
        if (!(rawKits instanceof List<?> entries)) {
            warnings.add("kits deve essere una lista di tabelle [[kits]]: nessun kit caricato");
            return new LoadResult(List.of(), false, warnings);
        }

        List<Kit> kits = new ArrayList<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        int index = 0;
        for (Object entry : entries) {
            if (!(entry instanceof UnmodifiableConfig table)) {
                warnings.add("kits[" + index + "]: attesa una tabella, voce ignorata");
                index++;
                continue;
            }

            Object rawId = table.get("id");
            if (!(rawId instanceof String idValue) || idValue.isBlank()) {
                warnings.add("kits[" + index + "]: 'id' mancante o vuoto, kit ignorato");
                index++;
                continue;
            }
            String id = idValue.trim().toLowerCase(Locale.ROOT);
            if (!ID_PATTERN.matcher(id).matches()) {
                warnings.add("kits[" + index + "]: id non valido '" + id + "' (ammessi [a-z0-9_-], max 32), kit ignorato");
                index++;
                continue;
            }
            if (seen.putIfAbsent(id, Boolean.TRUE) != null) {
                warnings.add("kits[" + index + "]: id duplicato '" + id + "', kit ignorato");
                index++;
                continue;
            }

            Object rawDisplayName = table.get("displayName");
            String displayName = rawDisplayName instanceof String s && !s.isBlank() ? s.trim() : id;

            String description = "";
            Object rawDescription = table.get("description");
            if (rawDescription instanceof String s) {
                description = s.trim();
                if (description.length() > MAX_DESCRIPTION_LENGTH) {
                    warnings.add("kits['" + id + "'].description: testo più lungo di " + MAX_DESCRIPTION_LENGTH
                            + " caratteri, troncato");
                    description = description.substring(0, MAX_DESCRIPTION_LENGTH).trim();
                }
            } else if (rawDescription != null) {
                warnings.add("kits['" + id + "'].description: attesa una stringa, ignorata");
            }

            KitType type = KitType.fromId(table.get("type") instanceof String s ? s : null);
            if (type == null) {
                warnings.add("kits['" + id + "']: type non valido (free|permanent|single), kit ignorato");
                index++;
                continue;
            }

            double price = 0.0;
            Object rawPrice = table.get("price");
            if (rawPrice instanceof Number number) {
                price = number.doubleValue();
            } else if (rawPrice != null) {
                warnings.add("kits['" + id + "']: price non numerico, uso 0");
            }
            price = Math.round(price * 100.0) / 100.0;
            if (Double.isNaN(price) || Double.isInfinite(price) || price < 0.0) {
                price = 0.0;
            }
            if (type == KitType.FREE) {
                price = 0.0;
            } else if (price <= 0.0) {
                warnings.add("kits['" + id + "']: prezzo deve essere maggiore di 0 per type=" + type.id() + ", kit ignorato");
                index++;
                continue;
            }

            int cooldownSeconds = readCooldown(table.get("cooldownSeconds"),
                    "kits['" + id + "'].cooldownSeconds", warnings);

            boolean firstJoin = DEFAULT_FIRST_JOIN;
            Object rawFirstJoin = table.get("firstJoin");
            if (rawFirstJoin instanceof Boolean flag) {
                firstJoin = flag;
            } else if (rawFirstJoin != null) {
                warnings.add("kits['" + id + "'].firstJoin: atteso true o false, uso " + DEFAULT_FIRST_JOIN);
            }

            List<ItemStack> items = new ArrayList<>();
            Object rawItems = table.get("items");
            if (rawItems instanceof List<?> itemList) {
                int itemIndex = 0;
                for (Object rawItem : itemList) {
                    if (rawItem instanceof String snbt && !snbt.isBlank()) {
                        Optional<ItemStack> decoded = decodeItem(ops, snbt);
                        if (decoded.isPresent()) {
                            items.add(decoded.get());
                        } else {
                            warnings.add("kits['" + id + "'].items[" + itemIndex + "]: oggetto non valido ignorato");
                        }
                    } else {
                        warnings.add("kits['" + id + "'].items[" + itemIndex + "]: voce non valida ignorata");
                    }
                    itemIndex++;
                }
            } else if (rawItems != null) {
                warnings.add("kits['" + id + "'].items: attesa una lista di stringhe SNBT, ignorata");
            }
            if (items.isEmpty()) {
                warnings.add("kits['" + id + "']: nessun oggetto valido, kit ignorato");
                index++;
                continue;
            }

            ItemStack icon = ItemStack.EMPTY;
            Object rawIcon = table.get("icon");
            if (rawIcon instanceof String snbt) {
                if (!snbt.isBlank()) {
                    Optional<ItemStack> decoded = decodeItem(ops, snbt);
                    if (decoded.isPresent()) {
                        icon = decoded.get().copyWithCount(1);
                    } else {
                        warnings.add("kits['" + id + "'].icon: oggetto non valido ignorato (uso il primo oggetto del kit)");
                    }
                }
            } else if (rawIcon != null) {
                warnings.add("kits['" + id + "'].icon: attesa una stringa SNBT, ignorata (uso il primo oggetto del kit)");
            }

            kits.add(new Kit(id, displayName, type, price, cooldownSeconds, items, description, icon, firstJoin));
            index++;
        }

        return new LoadResult(List.copyOf(kits), false, List.copyOf(warnings));
    }

    /**
     * Legge {@code cooldownSeconds} con validazione tollerante: campo assente = 0
     * (compatibile con i file 0.8-0.19), numero intero di secondi oppure stringa con durata
     * breve ({@code "30s"}, {@code "15m"}, {@code "2h"}, {@code "1d"}, {@code "1h 30m"});
     * valore non valido o fuori 0..604800 = 0 con avviso.
     */
    private static int readCooldown(Object raw, String label, List<String> warnings) {
        if (raw == null) {
            return DEFAULT_COOLDOWN_SECONDS;
        }
        if (raw instanceof String text) {
            OptionalLong parsed = DurationParser.parse(text);
            if (parsed.isEmpty() || parsed.getAsLong() > MAX_COOLDOWN_SECONDS) {
                warnings.add(label + "='" + text + "' non valido (usa secondi oppure s/m/h/d, 0.."
                        + MAX_COOLDOWN_SECONDS + "): uso " + DEFAULT_COOLDOWN_SECONDS);
                return DEFAULT_COOLDOWN_SECONDS;
            }
            return (int) parsed.getAsLong();
        }
        if (!(raw instanceof Number number)) {
            warnings.add(label + " non numerico: uso " + DEFAULT_COOLDOWN_SECONDS);
            return DEFAULT_COOLDOWN_SECONDS;
        }
        double value = number.doubleValue();
        if (Double.isNaN(value) || Double.isInfinite(value) || value != Math.rint(value)
                || value < 0 || value > MAX_COOLDOWN_SECONDS) {
            warnings.add(label + "=" + number + " fuori intervallo (0.." + MAX_COOLDOWN_SECONDS
                    + " secondi, intero): uso " + DEFAULT_COOLDOWN_SECONDS);
            return DEFAULT_COOLDOWN_SECONDS;
        }
        return (int) value;
    }

    /** Riscrive il file dei kit con l'elenco indicato (formato leggibile, commenti di intestazione). */
    public static void save(Path file, List<Kit> kits, RegistryOps<Tag> ops) throws IOException {
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        if (kits.isEmpty()) {
            sb.append("kits = []\n");
        } else {
            for (Kit kit : kits) {
                sb.append("[[kits]]\n");
                sb.append("id = \"").append(escapeToml(kit.id())).append("\"\n");
                sb.append("displayName = \"").append(escapeToml(kit.displayName())).append("\"\n");
                if (kit.hasDescription()) {
                    sb.append("description = \"").append(escapeToml(kit.description())).append("\"\n");
                }
                if (kit.hasCustomIcon()) {
                    String iconSnbt = encodeItem(ops, kit.icon());
                    if (iconSnbt == null) {
                        throw new IOException("impossibile serializzare l'icona del kit '" + kit.id() + "'");
                    }
                    sb.append("icon = \"").append(escapeToml(iconSnbt)).append("\"\n");
                }
                sb.append("type = \"").append(kit.type().id()).append("\"\n");
                sb.append("price = ").append(Double.toString(kit.price())).append('\n');
                sb.append("cooldownSeconds = ").append(kit.cooldownSeconds()).append('\n');
                sb.append("firstJoin = ").append(kit.firstJoin()).append('\n');
                sb.append("items = [\n");
                for (ItemStack stack : kit.items()) {
                    String snbt = encodeItem(ops, stack);
                    if (snbt == null) {
                        throw new IOException("impossibile serializzare un oggetto del kit '" + kit.id() + "'");
                    }
                    sb.append("\t\"").append(escapeToml(snbt)).append("\",\n");
                }
                sb.append("]\n\n");
            }
        }
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------
    // ItemStack <-> SNBT (con registry ops per i componenti che usano registri)
    // ------------------------------------------------------------------

    /** Serializza un ItemStack in SNBT; {@code null} se la codifica fallisce. */
    public static String encodeItem(RegistryOps<Tag> ops, ItemStack stack) {
        try {
            return ItemStack.CODEC.encodeStart(ops, stack).result().map(Tag::toString).orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Deserializza un ItemStack da SNBT; vuoto se non valido. */
    public static Optional<ItemStack> decodeItem(RegistryOps<Tag> ops, String snbt) {
        try {
            CompoundTag tag = TagParser.parseCompoundFully(snbt);
            return ItemStack.CODEC.parse(ops, tag).result().filter(stack -> !stack.isEmpty());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static String escapeToml(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20 || c == 0x7F) {
                        sb.append(String.format("\\u%04X", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
