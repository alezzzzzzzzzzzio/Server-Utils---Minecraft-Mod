package com.serverwelcome.customheads;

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
 * File delle Custom Heads ({@code config/serverwelcome-customheads.toml}).
 *
 * <p>Schema: array di tabelle {@code [[categories]]} ({@code id}, {@code name},
 * {@code icon}) e {@code [[heads]]} ({@code id}, {@code name}, {@code category},
 * {@code texture}). La texture può essere il valore Base64 della proprietà
 * {@code textures}, un URL http(s) di un'immagine o l'hash della texture Mojang: in
 * memoria è sempre normalizzata al valore Base64 canonico (vedi {@link HeadTextures}).</p>
 *
 * <p>Il file viene creato con categorie predefinite e nessuna testa se assente;
 * viene riscritto in formato canonico dal gestore a ogni modifica. Voci non valide
 * vengono ignorate con un avviso; in caso di errore di lettura il file non viene
 * sovrascritto.</p>
 */
public final class CustomHeadsConfig {
    public static final String FILE_NAME = "serverwelcome-customheads.toml";
    public static final Pattern ID_PATTERN = Pattern.compile("^[a-z0-9_-]{1,32}$");
    public static final int MAX_CATEGORIES = 9;
    public static final int MAX_HEADS = 1000;
    public static final int MAX_NAME_LENGTH = 64;
    /** Versione del catalogo: 2 = catalogo predefinito di 28 teste e chiavi root corrette (0.26.1). */
    public static final int CATALOG_VERSION = 2;

    private static final String HEADER = """
            # Custom Heads di Server Utils: teste di player con texture personalizzate,
            # organizzate in categorie e mostrate nel menu /customheads.
            #
            # Alla prima creazione il file contiene 5 categorie e 28 teste predefinite
            # (ogni testa ha nome e texture abbinati: cibo, animali, oggetti, decorazioni,
            # simboli). catalogVersion = 2 indica il catalogo predefinito corrente.
            #
            # Il modulo si attiva/disattiva con /utils module enable|disable customheads.
            # I contenuti si gestiscono da comando, senza modificare il codice:
            #   /utils heads list|info|add|remove|rename|settexture|setcategory|give|reload
            #   /utils heads category list|add|rename|seticon|remove|move
            #
            # Le teste usano il player_head vanilla (nessun nuovo blocco o oggetto): il gioco
            # mostra la texture tramite il componente profilo (proprieta' textures).
            #
            # [[categories]]
            #   id    = identificativo della categoria (minuscolo, [a-z0-9_-], max 32)
            #   name  = nome mostrato nel menu e nei messaggi (colori con & o sezione)
            #   icon  = oggetto icona della scheda (id Minecraft, es. minecraft:apple; default minecraft:chest)
            #
            # [[heads]]
            #   id       = identificativo della testa (minuscolo, [a-z0-9_-], max 32)
            #   name     = nome mostrato nel menu e sull'oggetto (colori con & o sezione)
            #   category = id di una categoria definita sopra
            #   texture  = proprieta' "textures" del profilo (Base64), oppure URL http(s)
            #              dell'immagine della skin, oppure hash della texture Mojang
            #              (textures.minecraft.net/texture/<hash>)
            #
            # Modificabile a mano e ricaricabile con /utils reload o /utils heads reload.
            """;

    private CustomHeadsConfig() {}

    /** Catalogo completo in memoria (liste immutabili). */
    public record Catalog(List<HeadCategory> categories, List<CustomHead> heads) {
        public Catalog {
            categories = List.copyOf(categories);
            heads = List.copyOf(heads);
        }

        public static Catalog defaults() {
            return new Catalog(HeadCategory.defaults(), CustomHeadsDefaults.heads());
        }
    }

    public record LoadResult(Catalog catalog, boolean created, boolean upgradedDefaults, List<String> warnings) {}

    public static Catalog defaults() {
        return Catalog.defaults();
    }

    /**
     * Carica il file, creandolo con le categorie predefinite se non esiste.
     *
     * @throws IOException se il file non è leggibile/scrivibile
     * @throws com.electronwill.nightconfig.core.io.ParsingException se il TOML non è valido
     */
    public static LoadResult loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            Catalog defaults = Catalog.defaults();
            save(file, defaults);
            return new LoadResult(defaults, true, false, List.of());
        }

        CommentedConfig root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = new TomlParser().parse(reader);
        }

        List<String> warnings = new ArrayList<>();
        int version = readCatalogVersion(root);
        List<HeadCategory> categories = parseCategories(root, warnings);
        if (categories.isEmpty()) {
            warnings.add("nessuna categoria valida in [[categories]]: uso le categorie predefinite");
            categories = HeadCategory.defaults();
        }
        List<CustomHead> heads = parseHeads(root, categories, warnings);
        // Migrazione 0.26.0 -> 0.26.1: i file creati dalla 0.26.0 nascono con le 5 categorie
        // predefinite e nessuna testa (il vecchio save scriveva heads = [] dentro l'ultima
        // categoria). Solo in questo caso (categorie predefinite, nessuna testa, versione < 2)
        // aggiungo il catalogo predefinito e riscrivo il file in formato canonico.
        if (version < CATALOG_VERSION && heads.isEmpty() && hasDefaultCategoryIds(categories)) {
            Catalog migrated = new Catalog(categories, CustomHeadsDefaults.heads());
            save(file, migrated);
            return new LoadResult(migrated, false, true, List.copyOf(warnings));
        }
        return new LoadResult(new Catalog(categories, heads), false, false, List.copyOf(warnings));
    }

    private static int readCatalogVersion(CommentedConfig root) {
        Object raw = root == null ? null : root.get("catalogVersion");
        if (raw instanceof Number number) {
            return number.intValue();
        }
        return 0;
    }

    private static boolean hasDefaultCategoryIds(List<HeadCategory> categories) {
        List<HeadCategory> defaults = HeadCategory.defaults();
        if (categories.size() != defaults.size()) {
            return false;
        }
        for (int i = 0; i < defaults.size(); i++) {
            if (!categories.get(i).id().equals(defaults.get(i).id())) {
                return false;
            }
        }
        return true;
    }

    private static List<HeadCategory> parseCategories(CommentedConfig root, List<String> warnings) {
        List<HeadCategory> categories = new ArrayList<>();
        Object rawCategories = root == null ? null : root.get("categories");
        if (rawCategories == null) {
            return categories;
        }
        if (!(rawCategories instanceof List<?> entries)) {
            warnings.add("categories deve essere una lista di tabelle [[categories]]: uso le categorie predefinite");
            return categories;
        }
        Map<String, Boolean> seen = new LinkedHashMap<>();
        int index = 0;
        for (Object entry : entries) {
            if (!(entry instanceof UnmodifiableConfig table)) {
                warnings.add("categories[" + index + "]: attesa una tabella, voce ignorata");
                index++;
                continue;
            }
            index++;
            Object rawId = table.get("id");
            if (!(rawId instanceof String idValue) || idValue.isBlank()) {
                warnings.add("categories[" + (index - 1) + "]: 'id' mancante o vuoto, categoria ignorata");
                continue;
            }
            String id = idValue.trim().toLowerCase(Locale.ROOT);
            if (!ID_PATTERN.matcher(id).matches()) {
                warnings.add("categories[" + (index - 1) + "]: id non valido '" + id + "' (ammessi [a-z0-9_-], max 32), categoria ignorata");
                continue;
            }
            if (seen.putIfAbsent(id, Boolean.TRUE) != null) {
                warnings.add("categories[" + (index - 1) + "]: id duplicato '" + id + "', categoria ignorata");
                continue;
            }
            if (categories.size() >= MAX_CATEGORIES) {
                warnings.add("categories['" + id + "']: limite di " + MAX_CATEGORIES + " categorie raggiunto, categoria ignorata");
                continue;
            }
            Object rawName = table.get("name");
            String name;
            if (rawName instanceof String s && !s.isBlank()) {
                name = s.trim();
                if (name.length() > MAX_NAME_LENGTH) {
                    warnings.add("categories['" + id + "']: name troppo lungo, troncato a " + MAX_NAME_LENGTH + " caratteri");
                    name = name.substring(0, MAX_NAME_LENGTH);
                }
                if (visibleText(name).isEmpty()) {
                    warnings.add("categories['" + id + "']: name senza testo visibile, uso '" + id + "'");
                    name = id;
                }
            } else {
                name = id;
            }
            String icon = parseIcon(table.get("icon"), id, warnings);
            categories.add(new HeadCategory(id, name, icon));
        }
        return categories;
    }

    /** Testo senza codici colore legacy: vuoto se il nome e' fatto solo di formattazione. */
    private static String visibleText(String name) {
        return name == null ? "" : name.replaceAll("(?i)[&\u00A7][0-9a-fk-or]", "").trim();
    }

    private static String parseIcon(Object rawIcon, String categoryId, List<String> warnings) {
        if (rawIcon == null) {
            return HeadCategory.DEFAULT_ICON;
        }
        if (!(rawIcon instanceof String s) || s.isBlank()) {
            warnings.add("categories['" + categoryId + "']: icon non valida, uso " + HeadCategory.DEFAULT_ICON);
            return HeadCategory.DEFAULT_ICON;
        }
        Identifier parsed = Identifier.tryParse(s.trim());
        if (parsed == null) {
            warnings.add("categories['" + categoryId + "']: icon non valida '" + s.trim() + "', uso " + HeadCategory.DEFAULT_ICON);
            return HeadCategory.DEFAULT_ICON;
        }
        return parsed.toString();
    }

    private static List<CustomHead> parseHeads(CommentedConfig root, List<HeadCategory> categories, List<String> warnings) {
        List<CustomHead> heads = new ArrayList<>();
        Object rawHeads = root == null ? null : root.get("heads");
        if (rawHeads == null) {
            return heads;
        }
        if (!(rawHeads instanceof List<?> entries)) {
            warnings.add("heads deve essere una lista di tabelle [[heads]]: nessuna testa caricata");
            return heads;
        }
        String fallbackCategory = categories.get(0).id();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        int index = 0;
        for (Object entry : entries) {
            if (!(entry instanceof UnmodifiableConfig table)) {
                warnings.add("heads[" + index + "]: attesa una tabella, voce ignorata");
                index++;
                continue;
            }
            index++;
            Object rawId = table.get("id");
            if (!(rawId instanceof String idValue) || idValue.isBlank()) {
                warnings.add("heads[" + (index - 1) + "]: 'id' mancante o vuoto, testa ignorata");
                continue;
            }
            String id = idValue.trim().toLowerCase(Locale.ROOT);
            if (!ID_PATTERN.matcher(id).matches()) {
                warnings.add("heads[" + (index - 1) + "]: id non valido '" + id + "' (ammessi [a-z0-9_-], max 32), testa ignorata");
                continue;
            }
            if (seen.putIfAbsent(id, Boolean.TRUE) != null) {
                warnings.add("heads[" + (index - 1) + "]: id duplicato '" + id + "', testa ignorata");
                continue;
            }
            if (heads.size() >= MAX_HEADS) {
                warnings.add("heads['" + id + "']: limite di " + MAX_HEADS + " teste raggiunto, testa ignorata");
                continue;
            }
            Object rawName = table.get("name");
            String name;
            if (rawName instanceof String s && !s.isBlank()) {
                name = s.trim();
                if (name.length() > MAX_NAME_LENGTH) {
                    warnings.add("heads['" + id + "']: name troppo lungo, troncato a " + MAX_NAME_LENGTH + " caratteri");
                    name = name.substring(0, MAX_NAME_LENGTH);
                }
                if (visibleText(name).isEmpty()) {
                    warnings.add("heads['" + id + "']: name senza testo visibile, uso '" + id + "'");
                    name = id;
                }
            } else {
                name = id;
            }
            String category = fallbackCategory;
            Object rawCategory = table.get("category");
            if (rawCategory instanceof String s && !s.isBlank()) {
                String wanted = s.trim().toLowerCase(Locale.ROOT);
                if (categories.stream().anyMatch(c -> c.id().equals(wanted))) {
                    category = wanted;
                } else {
                    warnings.add("heads['" + id + "']: categoria '" + s.trim() + "' inesistente, assegno '" + fallbackCategory + "'");
                }
            } else {
                warnings.add("heads['" + id + "']: category mancante, assegno '" + fallbackCategory + "'");
            }
            Object rawTexture = table.get("texture");
            String texture = rawTexture instanceof String s ? HeadTextures.normalize(s) : null;
            if (texture == null) {
                warnings.add("heads['" + id + "']: texture mancante o non valida, testa ignorata");
                continue;
            }
            heads.add(new CustomHead(id, name, category, texture));
        }
        return heads;
    }

    /** Riscrive il file in formato canonico (header + categorie + teste). */
    public static void save(Path file, Catalog catalog) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        // Le chiavi semplici (catalogVersion, categories/heads vuoti) vanno PRIMA delle
        // tabelle [[categories]]/[[heads]]: in TOML dopo un'intestazione di tabella le
        // chiavi appartengono a quella tabella, non alla radice.
        sb.append("catalogVersion = ").append(CATALOG_VERSION).append('\n');
        if (catalog.categories().isEmpty()) {
            sb.append("categories = []\n");
        }
        if (catalog.heads().isEmpty()) {
            sb.append("heads = []\n");
        }
        sb.append('\n');
        for (HeadCategory category : catalog.categories()) {
            sb.append("[[categories]]\n");
            sb.append("id = \"").append(escapeToml(category.id())).append("\"\n");
            sb.append("name = \"").append(escapeToml(category.name())).append("\"\n");
            sb.append("icon = \"").append(escapeToml(category.icon())).append("\"\n\n");
        }
        for (CustomHead head : catalog.heads()) {
            sb.append("[[heads]]\n");
            sb.append("id = \"").append(escapeToml(head.id())).append("\"\n");
            sb.append("name = \"").append(escapeToml(head.name())).append("\"\n");
            sb.append("category = \"").append(escapeToml(head.category())).append("\"\n");
            sb.append("texture = \"").append(escapeToml(head.texture())).append("\"\n\n");
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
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
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
