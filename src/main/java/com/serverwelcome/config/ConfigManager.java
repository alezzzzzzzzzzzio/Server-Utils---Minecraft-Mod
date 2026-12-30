package com.serverwelcome.config;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.broadcast.BroadcastManager;
import com.serverwelcome.clearlag.ClearLagManager;
import com.serverwelcome.customheads.CustomHeadsManager;
import com.serverwelcome.login.LoginManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.player.PlayerManager;
import com.serverwelcome.prefix.PrefixManager;
import com.serverwelcome.spawn.SpawnManager;
import com.serverwelcome.teleport.warps.WarpManager;
import com.serverwelcome.update.UpdateManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Stato di configurazione a runtime: gruppi caricati, flag debug e validazione.
 *
 * <p>{@code serverwelcome-common.toml} è gestito da FML ({@link ModConfigEvent}):
 * NeoForge lo ricarica automaticamente quando il file cambia.
 * {@code serverwelcome-groups.toml} è letto da {@link GroupsConfig} e viene
 * riletto anche da {@code /serverwelcome reload}.</p>
 */
public final class ConfigManager {
    private static volatile GroupsConfig groups = GroupsConfig.builtinDefaults();
    private static volatile boolean debug = false;
    private static volatile Path groupsPath;

    private ConfigManager() {}

    /**
     * Da chiamare una sola volta nel costruttore della mod: crea/legge il file dei
     * gruppi e imposta i percorsi. Non dipende dai valori di {@link ServerWelcomeConfig},
     * che FML carica dopo la costruzione delle mod.
     */
    public static synchronized void initialize() {
        // Moduli (serverwelcome-modules.toml): stati letti/creati prima di tutto il resto.
        ModuleManager.initialize();
        groupsPath = FMLPaths.CONFIGDIR.get().resolve(GroupsConfig.FILE_NAME);
        GroupsLoad load = loadGroupsFromDisk();
        if (!load.ok()) {
            ServerWelcomeMod.LOGGER.error("Impossibile leggere {}: uso i gruppi predefiniti in memoria (il file non viene modificato). Causa: {}",
                    groupsPath, load.error());
            groups = GroupsConfig.builtinDefaults();
            return;
        }
        groups = load.config();
        if (load.created()) {
            ServerWelcomeMod.LOGGER.info("Creato file gruppi predefinito: {}", groupsPath);
        }
        for (String warning : load.warnings()) {
            ServerWelcomeMod.LOGGER.warn("[{}] {}", GroupsConfig.FILE_NAME, warning);
        }
        ServerWelcomeMod.LOGGER.info("Gruppi caricati ({}): {}", groups.size(), String.join(", ", groups.ids()));

        // Warp globali (serverwelcome-warps.toml): crea il file predefinito se assente.
        WarpManager.initialize();

        // Messaggi automatici (serverwelcome-broadcasts.toml): crea il file predefinito se assente.
        BroadcastManager.initialize();

        // Spawn del server (serverwelcome-spawn.toml): crea il file predefinito se assente.
        SpawnManager.initialize();

        // ClearLag (serverwelcome-clearlag.toml): crea il file predefinito se assente.
        ClearLagManager.initialize();

        // Login (serverwelcome-login.toml + serverwelcome-login-accounts.toml): crea i file se assenti.
        LoginManager.initialize();

        // Custom Heads (serverwelcome-customheads.toml): crea il file con le categorie predefinite se assente.
        CustomHeadsManager.initialize();

        // Aggiornamento automatico: ripulisce backup/temporanei e verifica un update in sospeso.
        UpdateManager.cleanupOnStart();
    }

    // ------------------------------------------------------------------
    // Eventi FML per serverwelcome-common.toml
    // ------------------------------------------------------------------

    public static void onConfigLoading(ModConfigEvent.Loading event) {
        if (!isOurMainConfig(event.getConfig())) {
            return;
        }
        refreshFromMainConfig();
        logConfigSummary("caricata");
        validateAndLog("Config");
    }

    public static void onConfigReloading(ModConfigEvent.Reloading event) {
        if (!isOurMainConfig(event.getConfig())) {
            return;
        }
        // Nota: questo evento può arrivare dal thread del watcher di FML, non dal thread server:
        // PrefixManager.refreshAllScheduled schedula il refresh sul thread server.
        refreshFromMainConfig();
        logConfigSummary("ricaricata");
        validateAndLog("Config");
        PrefixManager.refreshAllScheduled();
        // Riallinea gli stati temporanei di Player Management ai flag [player] e reinvia l'albero comandi.
        PlayerManager.onConfigReloadScheduled();
        // Il flag broadcast.enabled può essere cambiato: il prossimo messaggio automatico riparte da un intervallo pieno.
        BroadcastManager.resetTimer();
    }

    private static boolean isOurMainConfig(ModConfig config) {
        return ServerWelcomeMod.MOD_ID.equals(config.getModId())
                && ServerWelcomeConfig.FILE_NAME.equals(config.getFileName());
    }

    private static void refreshFromMainConfig() {
        debug = ServerWelcomeConfig.INTEGRATION_DEBUG.get();
    }

    private static void logConfigSummary(String action) {
        ServerWelcomeMod.LOGGER.info(
                "Configurazione {}: welcome={}, prefix={} (mode={}), perms={} (defaultGroup={}), interaction={}, debug={}, moduli={}/{}",
                action,
                ServerWelcomeConfig.WELCOME_ENABLED.get(),
                ServerWelcomeConfig.PREFIX_ENABLED.get(),
                ServerWelcomeConfig.PREFIX_MODE.get(),
                ServerWelcomeConfig.PERMS_ENABLED.get(),
                ServerWelcomeConfig.PERMS_DEFAULT_GROUP.get(),
                ServerWelcomeConfig.INTERACTION_ENABLED.get(),
                debug,
                ModuleManager.countEnabled(),
                ModuleId.values().length);
    }

    private static void validateAndLog(String context) {
        if (!ServerWelcomeConfig.SPEC.isLoaded()) {
            return;
        }
        for (String warning : ServerWelcomeConfig.validate(groups)) {
            ServerWelcomeMod.LOGGER.warn("{}: {}", context, warning);
        }
    }

    // ------------------------------------------------------------------
    // Reload da comando (/serverwelcome reload)
    // ------------------------------------------------------------------

    public record ReloadOutcome(boolean success, boolean created, String error, List<String> warnings,
            int groupCount, List<String> groupIds) {}

    /**
     * Rilegge {@code serverwelcome-groups.toml}, rivalida la config principale
     * (i cui valori sono già tenuti aggiornati da FML) e aggiorna il flag debug.
     * In caso di errore sul file dei gruppi mantiene i gruppi precedenti.
     */
    public static synchronized ReloadOutcome reloadFromCommand() {
        if (groupsPath == null) {
            groupsPath = FMLPaths.CONFIGDIR.get().resolve(GroupsConfig.FILE_NAME);
        }

        GroupsLoad load = loadGroupsFromDisk();
        if (!load.ok()) {
            ServerWelcomeMod.LOGGER.error("Reload gruppi fallita ({}): mantengo i gruppi precedenti ({})", groupsPath, load.error());
            return new ReloadOutcome(false, false, load.error(), List.of(), groups.size(), groups.ids());
        }

        groups = load.config();
        if (load.created()) {
            ServerWelcomeMod.LOGGER.info("Creato file gruppi predefinito: {}", groupsPath);
        }

        List<String> warnings = new ArrayList<>(load.warnings());
        // Rilegge anche serverwelcome-modules.toml (in caso di errore mantiene gli stati precedenti).
        warnings.addAll(ModuleManager.reloadFromDisk());
        // Rilegge anche serverwelcome-warps.toml (in caso di errore mantiene i warp precedenti).
        warnings.addAll(WarpManager.reloadFromDisk());
        // Rilegge anche serverwelcome-broadcasts.toml (in caso di errore mantiene i messaggi precedenti).
        warnings.addAll(BroadcastManager.reloadFromDisk());
        // Rilegge anche serverwelcome-spawn.toml (in caso di errore mantiene lo spawn precedente).
        warnings.addAll(SpawnManager.reloadFromDisk());
        // Rilegge anche serverwelcome-clearlag.toml (in caso di errore mantiene le impostazioni precedenti).
        warnings.addAll(ClearLagManager.reloadFromDisk());
        // Rilegge anche impostazioni e account Login (in caso di errore mantiene i dati precedenti).
        warnings.addAll(LoginManager.reloadFromDisk());
        // Rilegge anche il catalogo Custom Heads (in caso di errore mantiene il catalogo precedente).
        warnings.addAll(CustomHeadsManager.reloadFromDisk());
        if (ServerWelcomeConfig.SPEC.isLoaded()) {
            refreshFromMainConfig();
            warnings.addAll(ServerWelcomeConfig.validate(groups));
        }
        for (String warning : warnings) {
            ServerWelcomeMod.LOGGER.warn("Reload: {}", warning);
        }

        ServerWelcomeMod.LOGGER.info("Configurazione ricaricata: {} gruppi ({}); moduli={}/{}; warp={}; broadcast={}; spawn={}; clearlag={}; login={}; heads={}; debug={}",
                groups.size(), String.join(", ", groups.ids()), ModuleManager.countEnabled(),
                ModuleId.values().length, WarpManager.warps().size(), BroadcastManager.broadcasts().size(),
                SpawnManager.isSet() ? "impostato" : "non impostato",
                ClearLagManager.isEnabled() ? "on" : "off", LoginManager.summary(),
                CustomHeadsManager.summary(), debug);
        // Il refresh del prefisso ai player online viene eseguito dal comando (thread server) con PrefixManager.refreshAll.
        return new ReloadOutcome(true, load.created(), null, List.copyOf(warnings), groups.size(), groups.ids());
    }

    // ------------------------------------------------------------------
    // Modifica da comando (/serverwelcome group displayname)
    // ------------------------------------------------------------------

    public record DisplayNameOutcome(boolean success, String error, String previousDisplayName,
            String newDisplayName, List<String> warnings) {}

    /**
     * Aggiorna il {@code displayName} di un gruppo scrivendolo in
     * {@code serverwelcome-groups.toml} e ricaricando i gruppi. In caso di errore di
     * scrittura o di file non valido, il file viene ripristinato e restano attivi i
     * gruppi precedenti.
     */
    public static synchronized DisplayNameOutcome setGroupDisplayName(String groupId, String newDisplayName) {
        if (groupsPath == null) {
            groupsPath = FMLPaths.CONFIGDIR.get().resolve(GroupsConfig.FILE_NAME);
        }
        Optional<GroupsConfig.Group> existing = groups.find(groupId);
        if (existing.isEmpty()) {
            List<String> available = groups.ids();
            return new DisplayNameOutcome(false, "gruppo '" + groupId + "' inesistente (disponibili: "
                    + (available.isEmpty() ? "nessuno" : String.join(", ", available)) + ")",
                    null, newDisplayName, List.of());
        }
        String previous = existing.get().displayName();
        if (previous.equals(newDisplayName)) {
            return new DisplayNameOutcome(true, null, previous, newDisplayName, List.of());
        }

        byte[] backup;
        try {
            backup = Files.readAllBytes(groupsPath);
        } catch (IOException e) {
            return new DisplayNameOutcome(false, "impossibile leggere " + GroupsConfig.FILE_NAME + ": " + compactMessage(e),
                    previous, newDisplayName, List.of());
        }

        try {
            GroupsConfig.updateDisplayNameInFile(groupsPath, groupId, newDisplayName);
        } catch (Exception e) {
            String message = compactMessage(e);
            ServerWelcomeMod.LOGGER.error("Modifica displayName del gruppo '{}' fallita: {}", groupId, message);
            return new DisplayNameOutcome(false, message, previous, newDisplayName, List.of());
        }

        GroupsLoad load = loadGroupsFromDisk();
        if (!load.ok()) {
            try {
                Files.write(groupsPath, backup);
            } catch (IOException restoreError) {
                ServerWelcomeMod.LOGGER.error("Ripristino di {} fallito dopo modifica non valida: {}",
                        groupsPath, restoreError.toString());
            }
            ServerWelcomeMod.LOGGER.error("File gruppi non valido dopo la modifica (ripristinato): {}", load.error());
            return new DisplayNameOutcome(false, "file gruppi non valido dopo la modifica, ripristinato: " + load.error(),
                    previous, newDisplayName, List.of());
        }

        groups = load.config();
        List<String> warnings = new ArrayList<>(load.warnings());
        if (ServerWelcomeConfig.SPEC.isLoaded()) {
            refreshFromMainConfig();
            warnings.addAll(ServerWelcomeConfig.validate(groups));
        }
        for (String warning : warnings) {
            ServerWelcomeMod.LOGGER.warn("Modifica displayName gruppo '{}': {}", groupId, warning);
        }
        ServerWelcomeMod.LOGGER.info("displayName del gruppo '{}' cambiato: '{}' -> '{}'",
                groupId, previous, newDisplayName);
        return new DisplayNameOutcome(true, null, previous, newDisplayName, List.copyOf(warnings));
    }

    // ------------------------------------------------------------------
    // Gestione gruppi da comando (/utils group create|delete|type|perm ...)
    // ------------------------------------------------------------------

    public record GroupOutcome(boolean success, String error, GroupsConfig.Group group, List<String> warnings) {
        static GroupOutcome ok(GroupsConfig.Group group, List<String> warnings) {
            return new GroupOutcome(true, null, group, List.copyOf(warnings));
        }

        static GroupOutcome error(String error) {
            return new GroupOutcome(false, error, null, List.of());
        }
    }

    /**
     * Riscrive il file dei gruppi con la lista indicata, lo rilegge e lo valida.
     * In caso di errore ripristina il contenuto precedente e mantiene i gruppi attuali.
     */
    private static GroupOutcome writeGroupsAndReload(List<GroupsConfig.Group> next, String action) {
        if (groupsPath == null) {
            groupsPath = FMLPaths.CONFIGDIR.get().resolve(GroupsConfig.FILE_NAME);
        }
        byte[] backup;
        try {
            backup = Files.readAllBytes(groupsPath);
        } catch (IOException e) {
            return GroupOutcome.error("impossibile leggere " + GroupsConfig.FILE_NAME + ": " + compactMessage(e));
        }
        try {
            GroupsConfig.save(groupsPath, next);
        } catch (Exception e) {
            String message = compactMessage(e);
            ServerWelcomeMod.LOGGER.error("{}: scrittura {} fallita: {}", action, GroupsConfig.FILE_NAME, message);
            return GroupOutcome.error(message);
        }
        GroupsLoad load = loadGroupsFromDisk();
        if (!load.ok()) {
            try {
                Files.write(groupsPath, backup);
            } catch (IOException restoreError) {
                ServerWelcomeMod.LOGGER.error("Ripristino di {} fallito dopo modifica non valida: {}",
                        groupsPath, restoreError.toString());
            }
            ServerWelcomeMod.LOGGER.error("{}: file gruppi non valido dopo la modifica (ripristinato): {}",
                    action, load.error());
            return GroupOutcome.error("file gruppi non valido dopo la modifica, ripristinato: " + load.error());
        }
        groups = load.config();
        List<String> warnings = new ArrayList<>(load.warnings());
        if (ServerWelcomeConfig.SPEC.isLoaded()) {
            refreshFromMainConfig();
            warnings.addAll(ServerWelcomeConfig.validate(groups));
        }
        for (String warning : warnings) {
            ServerWelcomeMod.LOGGER.warn("{}: {}", action, warning);
        }
        return GroupOutcome.ok(null, warnings);
    }

    /** Crea un nuovo gruppo vuoto (nessun permesso). */
    public static synchronized GroupOutcome createGroup(String groupId, String displayName,
            GroupsConfig.GroupType type) {
        if (groups.find(groupId).isPresent()) {
            return GroupOutcome.error("gruppo '" + groupId + "' già esistente");
        }
        GroupsConfig.Group created = new GroupsConfig.Group(groupId, displayName,
                List.of(), type == null ? GroupsConfig.GroupType.PRIMARY : type);
        List<GroupsConfig.Group> next = new ArrayList<>(groups.groups());
        next.add(created);
        GroupOutcome outcome = writeGroupsAndReload(next, "Creazione gruppo '" + groupId + "'");
        if (!outcome.success()) {
            return outcome;
        }
        ServerWelcomeMod.LOGGER.info("Gruppo '{}' creato (tipo={}, displayName='{}')",
                created.id(), created.type().id(), created.displayName());
        return GroupOutcome.ok(created, outcome.warnings());
    }

    /** Elimina un gruppo (il chiamante verifica che non sia il gruppo predefinito o usato come principale). */
    public static synchronized GroupOutcome deleteGroup(String groupId) {
        Optional<GroupsConfig.Group> existing = groups.find(groupId);
        if (existing.isEmpty()) {
            return GroupOutcome.error("gruppo '" + groupId + "' inesistente");
        }
        List<GroupsConfig.Group> next = new ArrayList<>(groups.groups());
        next.remove(existing.get());
        GroupOutcome outcome = writeGroupsAndReload(next, "Eliminazione gruppo '" + groupId + "'");
        if (!outcome.success()) {
            return outcome;
        }
        ServerWelcomeMod.LOGGER.info("Gruppo '{}' eliminato", groupId);
        return GroupOutcome.ok(existing.get(), outcome.warnings());
    }

    /** Aggiunge un permesso a un gruppo (nessun duplicato). */
    public static synchronized GroupOutcome addGroupPermission(String groupId, String permission) {
        Optional<GroupsConfig.Group> existing = groups.find(groupId);
        if (existing.isEmpty()) {
            return GroupOutcome.error("gruppo '" + groupId + "' inesistente");
        }
        GroupsConfig.Group group = existing.get();
        if (group.permissions().contains(permission)) {
            return GroupOutcome.error("il gruppo '" + groupId + "' ha già il permesso '" + permission + "'");
        }
        List<String> permissions = new ArrayList<>(group.permissions());
        permissions.add(permission);
        GroupsConfig.Group updated = new GroupsConfig.Group(group.id(), group.displayName(), permissions, group.type());
        List<GroupsConfig.Group> next = new ArrayList<>(groups.groups());
        next.set(next.indexOf(group), updated);
        GroupOutcome outcome = writeGroupsAndReload(next, "Aggiunta permesso al gruppo '" + groupId + "'");
        if (!outcome.success()) {
            return outcome;
        }
        ServerWelcomeMod.LOGGER.info("Gruppo '{}': aggiunto permesso '{}' (permessi: {})",
                groupId, permission, String.join(", ", updated.permissions()));
        return GroupOutcome.ok(updated, outcome.warnings());
    }

    /** Rimuove un permesso da un gruppo. */
    public static synchronized GroupOutcome removeGroupPermission(String groupId, String permission) {
        Optional<GroupsConfig.Group> existing = groups.find(groupId);
        if (existing.isEmpty()) {
            return GroupOutcome.error("gruppo '" + groupId + "' inesistente");
        }
        GroupsConfig.Group group = existing.get();
        if (!group.permissions().contains(permission)) {
            return GroupOutcome.error("il gruppo '" + groupId + "' non ha il permesso '" + permission + "'");
        }
        List<String> permissions = new ArrayList<>(group.permissions());
        permissions.removeIf(permission::equals);
        GroupsConfig.Group updated = new GroupsConfig.Group(group.id(), group.displayName(), permissions, group.type());
        List<GroupsConfig.Group> next = new ArrayList<>(groups.groups());
        next.set(next.indexOf(group), updated);
        GroupOutcome outcome = writeGroupsAndReload(next, "Rimozione permesso dal gruppo '" + groupId + "'");
        if (!outcome.success()) {
            return outcome;
        }
        ServerWelcomeMod.LOGGER.info("Gruppo '{}': rimosso permesso '{}' (permessi: {})",
                groupId, permission, updated.permissions().isEmpty() ? "nessuno" : String.join(", ", updated.permissions()));
        return GroupOutcome.ok(updated, outcome.warnings());
    }

    /** Cambia il tipo di un gruppo (primary/secondary); il chiamante verifica i vincoli. */
    public static synchronized GroupOutcome setGroupType(String groupId, GroupsConfig.GroupType type) {
        Optional<GroupsConfig.Group> existing = groups.find(groupId);
        if (existing.isEmpty()) {
            return GroupOutcome.error("gruppo '" + groupId + "' inesistente");
        }
        GroupsConfig.Group group = existing.get();
        GroupsConfig.GroupType newType = type == null ? GroupsConfig.GroupType.PRIMARY : type;
        if (group.type() == newType) {
            return GroupOutcome.ok(group, List.of());
        }
        GroupsConfig.Group updated = new GroupsConfig.Group(group.id(), group.displayName(),
                group.permissions(), newType);
        List<GroupsConfig.Group> next = new ArrayList<>(groups.groups());
        next.set(next.indexOf(group), updated);
        GroupOutcome outcome = writeGroupsAndReload(next, "Cambio tipo gruppo '" + groupId + "'");
        if (!outcome.success()) {
            return outcome;
        }
        ServerWelcomeMod.LOGGER.info("Gruppo '{}': tipo cambiato da {} a {}", groupId,
                group.type().id(), newType.id());
        return GroupOutcome.ok(updated, outcome.warnings());
    }

    // ------------------------------------------------------------------
    // Accessori runtime
    // ------------------------------------------------------------------

    public static GroupsConfig groups() {
        return groups;
    }

    public static boolean isDebug() {
        return debug;
    }

    public static Path groupsPath() {
        return groupsPath;
    }

    /** Log di dettaglio, attivo solo con {@code integration.debug = true}. */
    public static void debug(String format, Object... args) {
        if (debug) {
            ServerWelcomeMod.LOGGER.info("[debug] " + format, args);
        }
    }

    // ------------------------------------------------------------------
    // Interni
    // ------------------------------------------------------------------

    private record GroupsLoad(GroupsConfig config, boolean created, List<String> warnings, String error) {
        boolean ok() {
            return error == null;
        }
    }

    private static GroupsLoad loadGroupsFromDisk() {
        try {
            GroupsConfig.LoadResult result = GroupsConfig.loadOrCreate(groupsPath);
            return new GroupsLoad(result.config(), result.created(), result.warnings(), null);
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.debug("Dettaglio errore lettura {}: {}", groupsPath, e.toString());
            return new GroupsLoad(null, false, List.of(), compactMessage(e));
        }
    }

    /** Errore su una sola riga per log e chat (gli errori di parsing TOML sono su più righe). */
    private static String compactMessage(Throwable e) {
        String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        return message.replace('\r', ' ').replace('\n', ' ').replaceAll(" {2,}", " ").trim();
    }
}
