package com.serverwelcome.perms;

import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.GroupsConfig.Group;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/**
 * Lookup dei gruppi interni e dei loro permessi.
 *
 * <p>Il gruppo del player è salvato in {@code player.getPersistentData()} sotto
 * {@code serverwelcome:group}. I permessi del gruppo sono quelli caricati da
 * {@code config/serverwelcome-groups.toml} (vedi {@link ConfigManager#groups()}).</p>
 */
public final class InternalGroups {
    /** Permesso interno / nodo NeoForge per i comandi admin. */
    public static final String ADMIN_PERMISSION = "serverwelcome.admin";
    /** Permesso interno / nodo NeoForge per saltare le restrizioni di interazione. */
    public static final String BYPASS_INTERACTION_PERMISSION = "serverwelcome.bypass.interaction";

    /** Chiave nel persistent data del player: id del gruppo interno corrente. */
    public static final String KEY_GROUP = "serverwelcome:group";
    /** Chiave nel persistent data del player: prima inizializzazione eseguita. */
    public static final String KEY_INITIALIZED = "serverwelcome:initialized";

    private InternalGroups() {}

    /** Id del gruppo salvato sul player, se presente e non vuoto. */
    public static Optional<String> storedGroupId(ServerPlayer player) {
        return player.getPersistentData()
                .getString(KEY_GROUP)
                .map(String::trim)
                .filter(id -> !id.isEmpty());
    }

    /** {@code true} se il player ha il flag {@code serverwelcome:initialized}. */
    public static boolean isInitialized(ServerPlayer player) {
        return player.getPersistentData().getBooleanOr(KEY_INITIALIZED, false);
    }

    /** Gruppo salvato sul player, risolto contro i gruppi caricati (vuoto se assente o non definito). */
    public static Optional<Group> storedGroup(ServerPlayer player) {
        return storedGroupId(player).flatMap(id -> ConfigManager.groups().find(id));
    }

    /** {@code true} se il gruppo salvato sul player contiene il permesso indicato. */
    public static boolean has(ServerPlayer player, String permission) {
        return storedGroup(player).map(group -> has(group, permission)).orElse(false);
    }

    public static boolean has(Group group, String permission) {
        return group != null && permission != null && group.permissions().contains(permission);
    }
}
