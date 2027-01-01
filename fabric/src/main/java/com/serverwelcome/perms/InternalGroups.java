package com.serverwelcome.perms;

import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.GroupsConfig.Group;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * Lookup dei gruppi interni e dei loro permessi.
 *
 * <p>Il gruppo del player e i flag della mod sono salvati in un <b>allegato persistente
 * Fabric</b> ({@link #PERSISTED}, Data Attachment API) il cui valore è un
 * {@link CompoundTag} con le stesse chiavi della versione NeoForge
 * ({@code serverwelcome:group}, {@code serverwelcome:addon_groups}, ecc.):
 * {@code copyOnDeath()} fa sì che l'allegato venga copiato al respawn come faceva
 * {@code PlayerPersisted} di NeoForge. Nel playerdata Fabric lo trova in
 * {@code fabric:attachments} → {@code serverwelcome:persisted}. I permessi dei gruppi
 * sono quelli caricati da {@code config/serverwelcome-groups.toml} (vedi
 * {@link ConfigManager#groups()}).</p>
 *
 * <p><b>Gruppo principale e gruppi aggiuntivi</b> (dalla 0.13.0): il gruppo
 * principale è salvato in {@code serverwelcome:group}; i gruppi aggiuntivi
 * (secondari, {@code type = "secondary"}) sono salvati come chiavi booleane in
 * {@code serverwelcome:addon_groups} (id gruppo → 1b). I permessi effettivi di un
 * player sono l'unione dei permessi del gruppo principale e di tutti i gruppi
 * aggiuntivi; il prefisso mostra la parola del gruppo principale ({@code {rank}})
 * seguita dalle etichette dei gruppi aggiuntivi (vedi {@code PrefixManager}).</p>
 */
public final class InternalGroups {
    /** Permesso interno / nodo NeoForge per i comandi admin. */
    public static final String ADMIN_PERMISSION = "serverwelcome.admin";
    /** Permesso interno / nodo NeoForge per saltare le restrizioni di interazione. */
    public static final String BYPASS_INTERACTION_PERMISSION = "serverwelcome.bypass.interaction";

    /** Chiave nel persistent data del player: id del gruppo interno principale. */
    public static final String KEY_GROUP = "serverwelcome:group";
    /** Chiave nel persistent data del player: compound id gruppo aggiuntivo → 1b. */
    public static final String KEY_ADDON_GROUPS = "serverwelcome:addon_groups";
    /** Chiave nel persistent data del player: prima inizializzazione eseguita. */
    public static final String KEY_INITIALIZED = "serverwelcome:initialized";

    private InternalGroups() {}

    /** Identificativo dell'allegato Fabric con i dati persistiti della mod. */
    public static final Identifier ATTACHMENT_ID = Identifier.fromNamespaceAndPath("serverwelcome", "persisted");
    /** Nome del campo nel playerdata Fabric ({@code fabric:attachments.&lt;id&gt;}). */
    public static final String ATTACHMENT_KEY = "serverwelcome:persisted";
    /** Nome del compound delle Data Attachment nel playerdata Fabric. */
    public static final String FABRIC_ATTACHMENTS_TAG = "fabric:attachments";
    /** Allegato persistente per player (equivalente di {@code PlayerPersisted} NeoForge), copiato al respawn. */
    public static final AttachmentType<CompoundTag> PERSISTED = AttachmentRegistry.<CompoundTag>create(ATTACHMENT_ID,
            builder -> builder.persistent(CompoundTag.CODEC).copyOnDeath());

    /**
     * Forza la registrazione dell'allegato {@link #PERSISTED} presso Fabric Data Attachment.
     * Va chiamato all'avvio della mod, PRIMA che i player vengano caricati dal disco:
     * altrimenti, leggendo il playerdata, Fabric non riconoscerebbe l'id
     * {@code serverwelcome:persisted} (tipo "sconosciuto") e scatterebbe i dati salvati.
     */
    public static void register() {
        java.util.Objects.requireNonNull(PERSISTED, "PERSISTED");
    }

    /** Compound dei dati persistiti della mod sul player, se già creato. */
    public static Optional<CompoundTag> persistedData(ServerPlayer player) {
        return Optional.ofNullable(((AttachmentTarget) player).getAttached(PERSISTED));
    }

    /** Compound dei dati persistiti della mod sul player, creandolo e agganciandolo se assente. */
    public static CompoundTag persistedDataOrCreate(ServerPlayer player) {
        AttachmentTarget target = (AttachmentTarget) player;
        CompoundTag tag = target.getAttached(PERSISTED);
        if (tag == null) {
            tag = new CompoundTag();
            target.setAttached(PERSISTED, tag);
        }
        return tag;
    }

    // ------------------------------------------------------------------
    // Gruppo principale
    // ------------------------------------------------------------------

    /** Id del gruppo principale salvato sul player, se presente e non vuoto. */
    public static Optional<String> storedGroupId(ServerPlayer player) {
        return persistedData(player)
                .flatMap(tag -> tag.getString(KEY_GROUP))
                .map(String::trim)
                .filter(id -> !id.isEmpty());
    }

    /** {@code true} se il player ha il flag {@code serverwelcome:initialized}. */
    public static boolean isInitialized(ServerPlayer player) {
        return persistedData(player)
                .map(tag -> tag.getBooleanOr(KEY_INITIALIZED, false))
                .orElse(false);
    }

    /** Gruppo principale salvato sul player, risolto contro i gruppi caricati (vuoto se assente o non definito). */
    public static Optional<Group> storedGroup(ServerPlayer player) {
        return storedGroupId(player).flatMap(id -> ConfigManager.groups().find(id));
    }

    // ------------------------------------------------------------------
    // Gruppi aggiuntivi (secondari)
    // ------------------------------------------------------------------

    /** Id dei gruppi aggiuntivi salvati sul player (ordine di inserimento nel compound, senza garanzia). */
    public static Set<String> storedAddonIds(ServerPlayer player) {
        Set<String> ids = new LinkedHashSet<>();
        Optional<CompoundTag> addons = persistedData(player).flatMap(tag -> tag.getCompound(KEY_ADDON_GROUPS));
        if (addons.isEmpty()) {
            return ids;
        }
        for (String key : addons.get().keySet()) {
            if (addons.get().getBooleanOr(key, false)) {
                ids.add(key);
            }
        }
        return ids;
    }

    /** {@code true} se il player ha il gruppo aggiuntivo indicato. */
    public static boolean hasAddon(ServerPlayer player, String groupId) {
        if (groupId == null) {
            return false;
        }
        return persistedData(player)
                .flatMap(tag -> tag.getCompound(KEY_ADDON_GROUPS))
                .map(addons -> addons.getBooleanOr(groupId, false))
                .orElse(false);
    }

    /**
     * Gruppi aggiuntivi del player risolti contro la config, nell'ordine in cui
     * compaiono in {@code serverwelcome-groups.toml} (ordine deterministico per il
     * prefisso). Gli id salvati ma non più definiti in config vengono ignorati.
     */
    public static List<Group> storedAddonGroups(ServerPlayer player) {
        Set<String> ids = storedAddonIds(player);
        if (ids.isEmpty()) {
            return List.of();
        }
        List<Group> resolved = new ArrayList<>();
        for (Group group : ConfigManager.groups().groups()) {
            if (ids.contains(group.id())) {
                resolved.add(group);
            }
        }
        return List.copyOf(resolved);
    }

    /** Aggiunge un gruppo aggiuntivo al player; {@code false} se era già presente. */
    public static boolean addAddon(ServerPlayer player, String groupId) {
        if (groupId == null || groupId.isBlank() || hasAddon(player, groupId)) {
            return false;
        }
        CompoundTag root = persistedDataOrCreate(player);
        CompoundTag addons = root.getCompound(KEY_ADDON_GROUPS).orElseGet(() -> {
            CompoundTag created = new CompoundTag();
            root.put(KEY_ADDON_GROUPS, created);
            return created;
        });
        addons.putBoolean(groupId, true);
        return true;
    }

    /** Rimuove un gruppo aggiuntivo dal player; {@code false} se non era presente. */
    public static boolean removeAddon(ServerPlayer player, String groupId) {
        if (groupId == null) {
            return false;
        }
        Optional<CompoundTag> rootOpt = persistedData(player);
        if (rootOpt.isEmpty()) {
            return false;
        }
        CompoundTag root = rootOpt.get();
        Optional<CompoundTag> addonsOpt = root.getCompound(KEY_ADDON_GROUPS);
        if (addonsOpt.isEmpty() || !addonsOpt.get().getBooleanOr(groupId, false)) {
            return false;
        }
        CompoundTag addons = addonsOpt.get();
        addons.remove(groupId);
        if (addons.keySet().isEmpty()) {
            root.remove(KEY_ADDON_GROUPS);
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Permessi effettivi (principale + aggiuntivi)
    // ------------------------------------------------------------------

    /** {@code true} se il gruppo principale o uno dei gruppi aggiuntivi contiene il permesso. */
    public static boolean has(ServerPlayer player, String permission) {
        if (permission == null) {
            return false;
        }
        if (storedGroup(player).map(group -> has(group, permission)).orElse(false)) {
            return true;
        }
        for (Group addon : storedAddonGroups(player)) {
            if (has(addon, permission)) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@code true} se il gruppo contiene il permesso esatto oppure un permesso con wildcard
     * {@code *} che lo copre (es. {@code worldedit.*}, {@code minecraft.command.*}, {@code *}).
     */
    public static boolean has(Group group, String permission) {
        if (group == null || permission == null) {
            return false;
        }
        for (String granted : group.permissions()) {
            if (permissionMatches(granted, permission)) {
                return true;
            }
        }
        return false;
    }

    /** Confronto permesso con supporto a {@code *} (glob semplice, case-sensitive). */
    public static boolean permissionMatches(String granted, String requested) {
        if (granted == null || requested == null) {
            return false;
        }
        if (granted.equals(requested)) {
            return true;
        }
        if (granted.indexOf('*') < 0) {
            return false;
        }
        int g = 0;
        int r = 0;
        int star = -1;
        int match = 0;
        while (r < requested.length()) {
            if (g < granted.length() && granted.charAt(g) == requested.charAt(r)) {
                g++;
                r++;
            } else if (g < granted.length() && granted.charAt(g) == '*') {
                star = g++;
                match = r;
            } else if (star >= 0) {
                g = star + 1;
                r = ++match;
            } else {
                return false;
            }
        }
        while (g < granted.length() && granted.charAt(g) == '*') {
            g++;
        }
        return g == granted.length();
    }

    /** Id del gruppo (principale o aggiuntivo) che concede il permesso, per i log di debug. */
    public static Optional<String> grantingGroupId(ServerPlayer player, String permission) {
        if (permission == null) {
            return Optional.empty();
        }
        Optional<Group> primary = storedGroup(player);
        if (primary.isPresent() && has(primary.get(), permission)) {
            return Optional.of(primary.get().id());
        }
        for (Group addon : storedAddonGroups(player)) {
            if (has(addon, permission)) {
                return Optional.of(addon.id());
            }
        }
        return Optional.empty();
    }

    /** Unione ordinata (senza duplicati) dei permessi di gruppo principale e aggiuntivi. */
    public static Set<String> effectivePermissions(ServerPlayer player) {
        Set<String> permissions = new LinkedHashSet<>();
        storedGroup(player).ifPresent(group -> permissions.addAll(group.permissions()));
        for (Group addon : storedAddonGroups(player)) {
            permissions.addAll(addon.permissions());
        }
        return permissions;
    }
}
