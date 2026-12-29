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

    private static void writeDefaultFile(Path file) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, DEFAULT_FILE, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
    }
}
