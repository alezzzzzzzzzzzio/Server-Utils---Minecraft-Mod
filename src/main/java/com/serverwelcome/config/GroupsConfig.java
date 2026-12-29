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
 * {@code id} (obbligatorio), {@code displayName} (opzionale, default = id) e
 * {@code permissions} (lista di stringhe, opzionale).</p>
 *
 * <p>Il file viene creato con i gruppi predefiniti se assente. Un file con
 * errori di sintassi non viene mai sovrascritto: il chiamante decide se
 * mantenere i gruppi precedenti.</p>
 */
public final class GroupsConfig {
    public static final String FILE_NAME = "serverwelcome-groups.toml";

    private static final String DEFAULT_FILE = """
            # Gruppi interni di ServerWelcome (nessuna dipendenza da LuckPerms).
            #
            # Ogni gruppo:
            #   id          = identificativo usato in perms.defaultGroup e /serverwelcome group set
            #   displayName = nome mostrato nel prefisso al posto di {rank}
            #   permissions = lista di permessi interni / nodi NeoForge
            #
            # Dopo una modifica eseguire /serverwelcome reload.

            [[perms.groups]]
            id = "member"
            displayName = "Novizio"
            permissions = []

            [[perms.groups]]
            id = "vip"
            displayName = "VIP"
            permissions = ["serverwelcome.bypass.interaction"]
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

    public record Group(String id, String displayName, List<String> permissions) {
        public Group {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(displayName, "displayName");
            permissions = List.copyOf(permissions);
        }
    }

    public record LoadResult(GroupsConfig config, boolean created, List<String> warnings) {}

    /** Gruppi predefiniti in memoria (usati come fallback se il file non è leggibile). */
    public static GroupsConfig builtinDefaults() {
        return new GroupsConfig(List.of(
                new Group("member", "Novizio", List.of()),
                new Group("vip", "VIP", List.of("serverwelcome.bypass.interaction"))));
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

            parsed.add(new Group(id, displayName, permissions));
            index++;
        }

        return new LoadResult(new GroupsConfig(parsed), false, List.copyOf(warnings));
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
