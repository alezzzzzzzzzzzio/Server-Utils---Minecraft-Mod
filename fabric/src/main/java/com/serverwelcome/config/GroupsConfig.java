package com.serverwelcome.config;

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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Gruppi interni letti da {@code config/serverwelcome-groups.toml}.
 *
 * <p>Schema TOML: array di tabelle {@code [[perms.groups]]} con i campi
 * {@code id} (obbligatorio), {@code displayName} (opzionale, default = id),
 * {@code type} ({@code "primary"} | {@code "secondary"}, opzionale: default
 * {@code "primary"} per compatibilità con i file esistenti) e {@code permissions}
 * (lista di stringhe, opzionale).</p>
 *
 * <p><b>Tipi di gruppo</b> (dalla 0.13.0): ogni player ha un solo gruppo
 * <b>principale</b> ({@code primary}), che dà i comandi/permessi base e la parola
 * {@code {rank}} del prefisso, più un insieme di gruppi <b>aggiuntivi</b>
 * ({@code secondary}) che si sommano al principale: i loro permessi vengono uniti a
 * quelli del principale e il loro {@code displayName} compare come etichetta
 * aggiuntiva nel prefisso (formato {@code prefix.addonFormat}). Un player può quindi
 * essere ad esempio principale {@code admin} e aggiuntivo {@code vip}.</p>
 *
 * <p>Il file viene creato con i gruppi predefiniti se assente. Un file con errori di
 * sintassi non viene mai sovrascritto: il chiamante decide se mantenere i gruppi
 * precedenti. I comandi {@code /utils group ...} riscrivono il file con
 * {@link #save(Path, List)}.</p>
 */
public final class GroupsConfig {
    public static final String FILE_NAME = "serverwelcome-groups.toml";
    /** Pattern per gli id dei nuovi gruppi creati da comando. */
    public static final Pattern ID_PATTERN = Pattern.compile("^[a-z0-9_-]{1,32}$");

    private static final String HEADER = """
            # Gruppi interni di Server Utils (nessuna dipendenza da LuckPerms).
            #
            # Ogni player ha un gruppo principale (primary) e può avere più gruppi
            # aggiuntivi (secondary) che si sommano ad esso.
            #
            # Ogni gruppo:
            #   id          = identificativo usato in perms.defaultGroup e /utils group ...
            #   displayName = gruppo principale: parola mostrata al posto di {rank};
            #                 gruppo secondario: etichetta del prefisso aggiuntivo
            #   type        = "primary" | "secondary"
            #                 primary   = gruppo principale (comandi/permessi base)
            #                 secondary = gruppo aggiuntivo (aggiunge permessi e prefisso)
            #   permissions = lista di permessi interni / nodi NeoForge
            #
            # I gruppi si gestiscono da comando (/utils group list|create|delete|set|add|remove|
            # type|displayname|perm add|remove). Dopo una modifica manuale eseguire /utils reload.
            """;

    private static final String DEFAULT_FILE = HEADER + """
            
            [[perms.groups]]
            id = "member"
            displayName = "Novizio"
            type = "primary"
            permissions = []

            [[perms.groups]]
            id = "vip"
            displayName = "VIP"
            type = "secondary"
            permissions = ["serverwelcome.bypass.interaction"]

            [[perms.groups]]
            id = "admin"
            displayName = "Admin"
            type = "primary"
            permissions = ["serverwelcome.admin"]
            """;

    private final List<Group> groups;
    private final Map<String, Group> byId;

    private GroupsConfig(List<Group> groups) {
        this.groups = List.copyOf(groups);
        Map<String, Group> map = new LinkedHashMap<>();
        for (Group group : groups) {
            map.put(group.id(), group);
        }
        this.byId = Collections.unmodifiableMap(map);
    }

    /** Tipo di gruppo: principale (base) o secondario (aggiuntivo). */
    public enum GroupType {
        PRIMARY("primary"),
        SECONDARY("secondary");

        private final String id;

        GroupType(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        /** Converte {@code "primary"}/{@code "secondary"} (case-insensitive); vuoto se non valido. */
        public static Optional<GroupType> fromId(String raw) {
            if (raw == null) {
                return Optional.empty();
            }
            String normalized = raw.trim().toLowerCase(java.util.Locale.ROOT);
            for (GroupType type : values()) {
                if (type.id.equals(normalized)) {
                    return Optional.of(type);
                }
            }
            return Optional.empty();
        }
    }

    public record Group(String id, String displayName, List<String> permissions, GroupType type) {
        public Group {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(displayName, "displayName");
            permissions = List.copyOf(permissions);
            type = type == null ? GroupType.PRIMARY : type;
        }

        public boolean isPrimary() {
            return type == GroupType.PRIMARY;
        }

        public boolean isSecondary() {
            return type == GroupType.SECONDARY;
        }
    }

    public record LoadResult(GroupsConfig config, boolean created, List<String> warnings) {}

    /** Gruppi predefiniti in memoria (usati come fallback se il file non è leggibile). */
    public static GroupsConfig builtinDefaults() {
        return new GroupsConfig(List.of(
                new Group("member", "Novizio", List.of(), GroupType.PRIMARY),
                new Group("vip", "VIP", List.of("serverwelcome.bypass.interaction"), GroupType.SECONDARY),
                new Group("admin", "Admin", List.of("serverwelcome.admin"), GroupType.PRIMARY)));
    }

    public List<Group> groups() {
        return groups;
    }

    public int size() {
        return groups.size();
    }

    public Optional<Group> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public boolean contains(String id) {
        return byId.containsKey(id);
    }

    public List<String> ids() {
        return groups.stream().map(Group::id).toList();
    }

    /**
     * Carica il file dei gruppi, creandolo con i valori predefiniti se non esiste.
     *
     * @throws IOException se il file non è leggibile/scrivibile
     * @throws com.electronwill.nightconfig.core.io.ParsingException se il TOML non è valido
     */
    public static LoadResult loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            writeDefaultFile(file);
            return new LoadResult(builtinDefaults(), true, List.of());
        }

        CommentedConfig root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = new TomlParser().parse(reader);
        }

        List<String> warnings = new ArrayList<>();
        Object rawGroups = root == null ? null : root.get(List.of("perms", "groups"));

        if (rawGroups == null) {
            warnings.add("nessun gruppo definito in [[perms.groups]]");
            return new LoadResult(new GroupsConfig(List.of()), false, List.copyOf(warnings));
        }
        if (!(rawGroups instanceof List<?> entries)) {
            warnings.add("perms.groups deve essere una lista di tabelle [[perms.groups]]: nessun gruppo caricato");
            return new LoadResult(new GroupsConfig(List.of()), false, List.copyOf(warnings));
        }

        List<Group> parsed = new ArrayList<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        int index = 0;
        for (Object entry : entries) {
            if (!(entry instanceof UnmodifiableConfig table)) {
                warnings.add("perms.groups[" + index + "]: attesa una tabella, voce ignorata");
                index++;
                continue;
            }

            Object rawId = table.get("id");
            if (!(rawId instanceof String idValue) || idValue.isBlank()) {
                warnings.add("perms.groups[" + index + "]: 'id' mancante o vuoto, gruppo ignorato");
                index++;
                continue;
            }
            String id = idValue.trim();
            if (seen.putIfAbsent(id, Boolean.TRUE) != null) {
                warnings.add("perms.groups[" + index + "]: id duplicato '" + id + "', gruppo ignorato");
                index++;
                continue;
            }

            Object rawDisplayName = table.get("displayName");
            String displayName;
            if (rawDisplayName == null) {
                displayName = id;
            } else if (rawDisplayName instanceof String s && !s.isBlank()) {
                displayName = s.trim();
            } else {
                warnings.add("perms.groups['" + id + "']: displayName non valido, uso l'id");
                displayName = id;
            }

            List<String> permissions = new ArrayList<>();
            Object rawPermissions = table.get("permissions");
            if (rawPermissions != null) {
                if (rawPermissions instanceof List<?> list) {
                    for (Object permission : list) {
                        if (permission instanceof String s && !s.isBlank()) {
                            String trimmed = s.trim();
                            if (!permissions.contains(trimmed)) {
                                permissions.add(trimmed);
                            }
                        } else {
                            warnings.add("perms.groups['" + id + "'].permissions: voce non valida ignorata (" + permission + ")");
                        }
                    }
                } else {
                    warnings.add("perms.groups['" + id + "'].permissions: attesa una lista di stringhe, ignorata");
                }
            }

            GroupType type = GroupType.PRIMARY;
            Object rawType = table.get("type");
            if (rawType != null) {
                if (rawType instanceof String s) {
                    Optional<GroupType> parsedType = GroupType.fromId(s);
                    if (parsedType.isPresent()) {
                        type = parsedType.get();
                    } else {
                        warnings.add("perms.groups['" + id + "']: type non valido '" + s
                                + "' (primary|secondary), uso primary");
                    }
                } else {
                    warnings.add("perms.groups['" + id + "']: type non valido, uso primary");
                }
            }

            parsed.add(new Group(id, displayName, permissions, type));
            index++;
        }

        return new LoadResult(new GroupsConfig(parsed), false, List.copyOf(warnings));
    }

    /**
     * Riscrive il file dei gruppi con l'elenco indicato (header commentato + una
     * tabella {@code [[perms.groups]]} per gruppo con {@code id}, {@code displayName},
     * {@code type}, {@code permissions}). Il chiamante gestisce backup/ripristino in
     * caso di errore.
     */
    public static void save(Path file, List<Group> groups) throws IOException {
        StringBuilder sb = new StringBuilder(HEADER);
        for (Group group : groups) {
            sb.append('\n');
            sb.append("[[perms.groups]]\n");
            sb.append("id = \"").append(escapeBasic(group.id())).append("\"\n");
            sb.append("displayName = \"").append(escapeBasic(group.displayName())).append("\"\n");
            sb.append("type = \"").append(group.type().id()).append("\"\n");
            if (group.permissions().isEmpty()) {
                sb.append("permissions = []\n");
            } else {
                sb.append("permissions = [");
                for (int i = 0; i < group.permissions().size(); i++) {
                    if (i > 0) {
                        sb.append(", ");
                    }
                    sb.append('"').append(escapeBasic(group.permissions().get(i))).append('"');
                }
                sb.append("]\n");
            }
        }
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
    }

    private static final Pattern TABLE_HEADER = Pattern.compile("^\\[\\[?[^\\[\\]]+\\]\\]?$");
    private static final Pattern ID_LINE = Pattern.compile(
            "^\\s*id\\s*=\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|'([^']*)')\\s*(?:#.*)?$");
    private static final Pattern DISPLAY_NAME_LINE = Pattern.compile("^\\s*displayName\\s*=.*$");

    /**
     * Aggiorna il {@code displayName} del gruppo {@code groupId} direttamente nel file
     * TOML, preservando il resto del contenuto (commenti, ordine, altri gruppi).
     *
     * <p>Supporta lo schema predefinito con una tabella {@code [[perms.groups]]} per
     * gruppo e {@code id}/{@code displayName} su una riga ciascuno; se {@code displayName}
     * manca viene inserito dopo {@code id}. Se il gruppo non viene trovato in questo
     * formato viene sollevata {@link IOException} senza modificare il file.</p>
     */
    public static void updateDisplayNameInFile(Path file, String groupId, String newDisplayName) throws IOException {
        String content = Files.readString(file, StandardCharsets.UTF_8);
        String newline = content.contains("\r\n") ? "\r\n" : "\n";
        boolean trailingNewline = content.endsWith("\n");

        List<String> lines = new ArrayList<>(List.of(content.split("\\R", -1)));
        if (trailingNewline && !lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
            lines.remove(lines.size() - 1);
        }

        // Blocchi [[perms.groups]]: [inizio, fine esclusiva)
        List<int[]> blocks = new ArrayList<>();
        int blockStart = -1;
        for (int i = 0; i < lines.size(); i++) {
            String trimmed = lines.get(i).trim();
            if (TABLE_HEADER.matcher(trimmed).matches()) {
                if (blockStart >= 0) {
                    blocks.add(new int[] {blockStart, i});
                    blockStart = -1;
                }
                if (trimmed.equals("[[perms.groups]]")) {
                    blockStart = i;
                }
            }
        }
        if (blockStart >= 0) {
            blocks.add(new int[] {blockStart, lines.size()});
        }

        for (int[] block : blocks) {
            int idIndex = -1;
            String foundId = null;
            for (int i = block[0] + 1; i < block[1]; i++) {
                Matcher matcher = ID_LINE.matcher(lines.get(i));
                if (matcher.matches()) {
                    foundId = matcher.group(1) != null ? unescapeBasic(matcher.group(1)) : matcher.group(2);
                    idIndex = i;
                    break;
                }
            }
            if (idIndex < 0 || !groupId.equals(foundId)) {
                continue;
            }

            String newLine = "displayName = \"" + escapeBasic(newDisplayName) + "\"";
            for (int i = block[0] + 1; i < block[1]; i++) {
                if (DISPLAY_NAME_LINE.matcher(lines.get(i)).matches()) {
                    lines.set(i, newLine);
                    writeLines(file, lines, newline, trailingNewline);
                    return;
                }
            }
            lines.add(idIndex + 1, newLine);
            writeLines(file, lines, newline, trailingNewline);
            return;
        }

        throw new IOException("gruppo '" + groupId + "' non trovato come tabella [[perms.groups]] in "
                + file.getFileName() + " (modifica manuale necessaria)");
    }

    private static void writeLines(Path file, List<String> lines, String newline, boolean trailingNewline) throws IOException {
        String out = String.join(newline, lines) + (trailingNewline ? newline : "");
        Files.writeString(file, out, StandardCharsets.UTF_8);
    }

    private static String escapeBasic(String value) {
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

    private static String unescapeBasic(String value) {
        if (value.indexOf('\\') < 0) {
            return value;
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\' || i + 1 >= value.length()) {
                sb.append(c);
                continue;
            }
            char next = value.charAt(++i);
            switch (next) {
                case '\\' -> sb.append('\\');
                case '"' -> sb.append('"');
                case 'n' -> sb.append('\n');
                case 'r' -> sb.append('\r');
                case 't' -> sb.append('\t');
                case 'u' -> {
                    if (i + 4 < value.length()) {
                        try {
                            sb.append((char) Integer.parseInt(value.substring(i + 1, i + 5), 16));
                            i += 4;
                        } catch (NumberFormatException e) {
                            sb.append("\\u");
                        }
                    } else {
                        sb.append("\\u");
                    }
                }
                default -> sb.append(next);
            }
        }
        return sb.toString();
    }

    private static void writeDefaultFile(Path file) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, DEFAULT_FILE, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
    }
}
