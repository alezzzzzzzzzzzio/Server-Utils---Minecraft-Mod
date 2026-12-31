package com.serverwelcome.perms;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.GroupsConfig;
import com.serverwelcome.config.GroupsConfig.Group;
import com.serverwelcome.config.GroupsConfig.GroupType;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.mixin.CommandSourceStackAccessor;
import java.util.Optional;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import org.jspecify.annotations.Nullable;

/**
 * Autorizzazione della mod (fallback gruppo interno -> OP level 2 -> PermissionAPI)
 * e gestione del gruppo interno del player.
 */
public final class PermissionManager {
    private PermissionManager() {}

    // ------------------------------------------------------------------
    // Autorizzazione
    // ------------------------------------------------------------------

    /**
     * OP level 2 (gamemaster). In 1.21.11 il vecchio {@code player.hasPermissions(2)}
     * non esiste più: si usa il {@code PermissionSet} del player.
     */
    public static boolean isOpLevel2(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static boolean canAdmin(ServerPlayer player) {
        return hasPermission(player, PermissionNodes.ADMIN);
    }

    public static boolean canBypassInteraction(ServerPlayer player) {
        return hasPermission(player, PermissionNodes.BYPASS_INTERACTION);
    }

    public static boolean canUseCustomHeads(ServerPlayer player) {
        return hasPermission(player, PermissionNodes.CUSTOMHEADS_USE);
    }

    /**
     * Controllo permesso con fallback, nell'ordine:
     * <ol>
     *   <li>gruppo interno del player ({@code serverwelcome-groups.toml});</li>
     *   <li>OP level 2 ({@link Permissions#COMMANDS_GAMEMASTER});</li>
     *   <li>{@code PermissionAPI} (con ArcLight può essere inoltrata a Bukkit).</li>
     * </ol>
     *
     * <p>Il gruppo interno e l'OP vengono controllati prima della {@code PermissionAPI}
     * perché con ArcLight e {@code forward-permission = true} la query può tornare
     * {@code false} senza un plugin permessi Bukkit.</p>
     */
    public static boolean hasPermission(ServerPlayer player, PermissionNode<Boolean> node) {
        String playerName = player.getGameProfile().name();
        String nodeName = node.getNodeName();

        if (InternalGroups.has(player, nodeName)) {
            ConfigManager.debug("Permesso {} per {}: concesso dal gruppo interno '{}'",
                    nodeName, playerName, InternalGroups.grantingGroupId(player, nodeName).orElse("?"));
            return true;
        }
        if (isOpLevel2(player)) {
            ConfigManager.debug("Permesso {} per {}: concesso da OP level 2", nodeName, playerName);
            return true;
        }

        boolean viaApi = queryPermissionApi(player, node, playerName);
        ConfigManager.debug("Permesso {} per {}: PermissionAPI -> {}", nodeName, playerName, viaApi);
        return viaApi;
    }

    private static boolean queryPermissionApi(ServerPlayer player, PermissionNode<Boolean> node, String playerName) {
        if (PermissionAPI.getActivePermissionHandler() == null) {
            // PermissionAPI non ancora inizializzata (es. prima dell'avvio del server).
            return false;
        }
        try {
            return Boolean.TRUE.equals(PermissionAPI.getPermission(player, node));
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.warn("Query PermissionAPI fallita per {} ({}): {}",
                    node.getNodeName(), playerName, e.toString());
            return false;
        }
    }

    // ------------------------------------------------------------------
    // Identità del chiamante (anti-spoofing)
    // ------------------------------------------------------------------

    /**
     * Player che ha realmente eseguito il comando, ricavato dal campo {@code source}
     * originale di {@link CommandSourceStack} (che {@code /execute as <player>} non
     * modifica: {@code withEntity} copia {@code source} e {@code permissions} dal stack
     * originale).
     *
     * <p>In 1.21.11 i comandi di un player nascono da {@code ServerPlayer#createCommandSourceStack()}
     * il cui {@code source} è l'istanza interna restituita da {@link ServerPlayer#commandSource()},
     * unica per ogni player: il chiamante si riconosce confrontando per identità il campo
     * {@code source} con {@code player.commandSource()} dei giocatori online. Se il campo
     * {@code source} è direttamente un {@link ServerPlayer} (altri mod/loader) si usa quello.</p>
     *
     * <p>Ogni controllo di permesso basato su un comando deve usare questo metodo e mai
     * {@code source.getPlayer()}: quest'ultimo restituisce l'entity corrente, che
     * {@code /execute as <altro>} può sostituire con un player diverso da chi ha digitato
     * il comando.</p>
     *
     * @return il {@link ServerPlayer} che ha originato il comando, oppure {@code null} se il
     *         comando proviene da console, RCON, command block, funzione o altra sorgente.
     *         In caso di errore restituisce {@code null} (fail-closed: a un player non OP
     *         i permessi non vengono concessi).
     */
    public static @Nullable ServerPlayer callerPlayer(CommandSourceStack source) {
        if (source == null) {
            return null;
        }
        try {
            CommandSource original = ((CommandSourceStackAccessor) (Object) source).serverwelcome$getOriginalSource();
            ServerPlayer resolved = resolveCaller(source, original);
            if (resolved != null) {
                ConfigManager.debug("Chiamante comando: player={} (entity={})",
                        resolved.getGameProfile().name(), source.getTextName());
                return resolved;
            }
            ConfigManager.debug("Chiamante comando: sorgente non-player (entity={})", source.getTextName());
            return null;
        } catch (RuntimeException | LinkageError e) {
            ServerWelcomeMod.LOGGER.warn("Impossibile determinare il chiamante del comando ({}): {}",
                    source.getTextName(), e.toString());
            return null;
        }
    }

    /** Risale dal {@code source} originale al {@link ServerPlayer} che lo possiede, se esiste. */
    private static @Nullable ServerPlayer resolveCaller(CommandSourceStack source, @Nullable CommandSource original) {
        if (original == null) {
            return null;
        }
        if (original instanceof ServerPlayer player) {
            return player;
        }
        // Durante l'invio dell'albero comandi nel join (PlayerList.placeNewPlayer ->
        // sendPlayerPermissionLevel -> Commands.sendCommands) il player non e' ancora in
        // playerList.getPlayers(): l'entita' del source e' pero' il player stesso.
        // Accettarla solo se il suo commandSource() coincide con il source originale:
        // sotto /execute as <altro> il source resta quello del chiamante, quindi la
        // verifica per identita' continua a fermare lo spoofing.
        if (source.getEntity() instanceof ServerPlayer entity && entity.commandSource() == original) {
            return entity;
        }
        MinecraftServer server = source.getServer();
        if (server == null || server.getPlayerList() == null) {
            return null;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            // commandSource() è l'istanza unica creata nel costruttore di ServerPlayer e usata
            // da createCommandSourceStack(): il confronto per identità non è falsificabile.
            if (player.commandSource() == original) {
                return player;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Gruppo interno: assegnazione al join e modifica da comando
    // ------------------------------------------------------------------

    /**
     * Assegna il gruppo di default al join secondo {@code perms.firstJoinOnly}.
     *
     * <ul>
     *   <li>{@code firstJoinOnly = true}: assegna solo se {@code serverwelcome:initialized}
     *       non è {@code true}. Un player già inizializzato non viene mai toccato.</li>
     *   <li>{@code firstJoinOnly = false} ("ensure group"): assegna a ogni join in cui
     *       manca {@code serverwelcome:group}; un gruppo esistente viene lasciato invariato.</li>
     * </ul>
     *
     * <p>In nessun caso un gruppo esistente viene sovrascritto. Se il gruppo esiste già
     * al primo join, viene mantenuto e {@code serverwelcome:initialized} viene marcato
     * {@code true}. Se il gruppo di default non esiste in config, non viene assegnato
     * nulla e {@code initialized} resta non marcato (così l'assegnazione può riuscire
     * dopo aver corretto la config).</p>
     */
    public static void applyOnJoin(ServerPlayer player) {
        String playerName = player.getGameProfile().name();
        GroupsConfig groups = ConfigManager.groups();
        boolean firstJoinOnly = ServerWelcomeConfig.PERMS_FIRST_JOIN_ONLY.get();
        String defaultGroupId = ServerWelcomeConfig.PERMS_DEFAULT_GROUP.get();

        Optional<String> storedId = InternalGroups.storedGroupId(player);
        boolean initialized = InternalGroups.isInitialized(player);

        if (firstJoinOnly && initialized) {
            logKeptGroup(playerName, storedId, groups, "player già inizializzato");
            return;
        }

        if (storedId.isPresent()) {
            // Gruppo esistente (es. impostato da un admin): mai sovrascritto.
            if (!initialized) {
                InternalGroups.persistedDataOrCreate(player)
                        .putBoolean(InternalGroups.KEY_INITIALIZED, true);
            }
            logKeptGroup(playerName, storedId, groups,
                    firstJoinOnly ? "primo ingresso, gruppo già presente" : "ensure group, gruppo già presente");
            return;
        }

        Optional<Group> defaultGroup = groups.find(defaultGroupId);
        if (defaultGroup.isEmpty() || defaultGroup.get().type() != GroupType.PRIMARY) {
            ServerWelcomeMod.LOGGER.warn(
                    "Join di {}: gruppo mancante ma perms.defaultGroup='{}' non esiste o non è un gruppo principale (type=primary) in {}: nessun gruppo assegnato",
                    playerName, defaultGroupId, GroupsConfig.FILE_NAME);
            return;
        }

        Group group = defaultGroup.get();
        CompoundTag data = InternalGroups.persistedDataOrCreate(player);
        data.putString(InternalGroups.KEY_GROUP, group.id());
        data.putBoolean(InternalGroups.KEY_INITIALIZED, true);
        ServerWelcomeMod.LOGGER.info("Join di {}: assegnato gruppo interno '{}' ({}) [{}]",
                playerName, group.id(), group.displayName(), firstJoinOnly ? "primo ingresso" : "ensure group");
        ConfigManager.debug("Join {}: persistent data aggiornati (PlayerPersisted: {}='{}', {}=true)",
                playerName, InternalGroups.KEY_GROUP, group.id(), InternalGroups.KEY_INITIALIZED);
    }

    /** Imposta il gruppo principale del player (gruppo già validato dal chiamante) e marca {@code initialized}. */
    public static void setGroup(ServerPlayer player, Group group) {
        CompoundTag data = InternalGroups.persistedDataOrCreate(player);
        data.putString(InternalGroups.KEY_GROUP, group.id());
        data.putBoolean(InternalGroups.KEY_INITIALIZED, true);
    }

    /** Aggiunge un gruppo aggiuntivo (secondario) al player; {@code false} se era già presente. */
    public static boolean addAddonGroup(ServerPlayer player, Group group) {
        return group != null && InternalGroups.addAddon(player, group.id());
    }

    /** Rimuove un gruppo aggiuntivo dal player; {@code false} se non era presente. */
    public static boolean removeAddonGroup(ServerPlayer player, String groupId) {
        return InternalGroups.removeAddon(player, groupId);
    }

    private static void logKeptGroup(String playerName, Optional<String> storedId, GroupsConfig groups, String reason) {
        if (storedId.isEmpty()) {
            ServerWelcomeMod.LOGGER.info("Join di {}: nessun gruppo interno ({})", playerName, reason);
            return;
        }
        String id = storedId.get();
        if (groups.contains(id)) {
            ServerWelcomeMod.LOGGER.info("Join di {}: gruppo interno '{}' mantenuto ({})", playerName, id, reason);
        } else {
            ServerWelcomeMod.LOGGER.warn("Join di {}: gruppo interno '{}' mantenuto ma non definito in {} ({})",
                    playerName, id, GroupsConfig.FILE_NAME, reason);
        }
    }
}
