package com.serverwelcome.perms;

import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.GroupsConfig.Group;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Lookup dei gruppi interni e dei loro permessi.
 *
 * <p>Il gruppo del player e i flag della mod sono salvati in
 * {@code player.getPersistentData()}, dentro il sotto-compound
 * {@code PlayerPersisted} ({@link Player#PERSISTED_NBT_TAG}): in 1.21.11
 * {@code ServerPlayer.restoreFrom} copia solo questo sotto-compound al respawn
 * (morte / uscita dall'End), quindi le chiavi salvate direttamente alla radice
 * andrebbero perse. I permessi del gruppo sono quelli caricati da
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

    /** Sotto-compound {@code PlayerPersisted} del persistent data, se presente. */
    public static Optional<CompoundTag> persistedData(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    /**
     * Sotto-compound {@code PlayerPersisted} del persistent data, creandolo e
     * agganciandolo al persistent data del player se assente.
     */
    public static CompoundTag persistedDataOrCreate(ServerPlayer player) {
        CompoundTag root = player.getPersistentData();
        return root.getCompound(Player.PERSISTED_NBT_TAG).orElseGet(() -> {
            CompoundTag created = new CompoundTag();
            root.put(Player.PERSISTED_NBT_TAG, created);
            return created;
        });
    }

    /** Id del gruppo salvato sul player, se presente e non vuoto. */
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
