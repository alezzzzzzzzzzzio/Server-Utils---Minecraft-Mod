package com.serverwelcome.prefix;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.compat.ServerContext;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.GroupsConfig.Group;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.InternalGroups;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;

/**
 * Prefisso davanti al nome del player.
 *
 * <p>Due modalità ({@code prefix.mode}):</p>
 * <ul>
 *   <li>{@code scoreboard}: team {@code sw_<uuid>} con prefisso del team
 *       ({@link PlayerTeam#setPlayerPrefix(Component)}); vanilla lo mostra in tab list,
 *       nametag e chat.</li>
 *   <li>{@code events}: prefisso in tab list ({@link #applyTabListFormat}, richiamato
 *       dal mixin su {@code ServerPlayer#getTabListDisplayName}), nel nome lato server
 *       ({@link #applyNameFormat}, mixin su {@code Player#getDisplayName}: chat, join,
 *       morti) e, opzionale e non combinabile con il nome, nel solo corpo del messaggio
 *       di chat ({@link #applyChatFormat}, mixin su {@code ServerGamePacketListenerImpl}).
 *       Il nametag resta scoperto (come la modalita' events di NeoForge).</li>
 * </ul>
 *
 * <p>Testo del prefisso: override per player ({@code serverwelcome:prefix}, se
 * {@code prefix.customOverridesEnabled}) oppure {@code prefix.format}; placeholder
 * {@code {player}} e {@code {rank}} (displayName del gruppo principale); colori
 * legacy {@code §} o {@code &}. Dopo il prefisso principale vengono accodate le
 * etichette dei gruppi aggiuntivi (secondari) del player risolte con
 * {@code prefix.addonFormat} ({@code {addon}} = displayName del gruppo secondario).</p>
 */
public final class PrefixManager {
    /** Chiave nel persistent data del player (dentro PlayerPersisted): override del prefisso. */
    public static final String KEY_PREFIX = "serverwelcome:prefix";
    /** Prefisso dei nomi dei team creati dalla mod (per riconoscerli). */
    public static final String TEAM_PREFIX = "sw_";

    private static final String MODE_EVENTS = "events";

    private PrefixManager() {}

    // ------------------------------------------------------------------
    // Join, refresh, logout
    // ------------------------------------------------------------------

    /** Applica il prefisso al join (dopo l'assegnazione del gruppo, per {@code {rank}}). */
    public static void applyOnJoin(ServerPlayer player) {
        if (!ModuleManager.isActive(ModuleId.PREFIX)) {
            return;
        }
        if (isEventsMode()) {
            applyEvents(player);
        } else {
            applyScoreboard(player);
        }
        ServerWelcomeMod.LOGGER.info("Join di {}: prefisso applicato (mode={}, rank={}, testo='{}')",
                player.getGameProfile().name(), ServerWelcomeConfig.PREFIX_MODE.get(), resolveRank(player),
                TextParser.toLogText(buildPrefixText(player)));
    }

    /**
     * Riapplica il prefisso secondo config e modalità correnti; se il modulo {@code prefix}
     * è disattivato o {@code prefix.enabled=false} lo rimuove (team e nomi tornano vanilla).
     */
    public static void refresh(ServerPlayer player) {
        if (!ModuleManager.isActive(ModuleId.PREFIX)) {
            removePrefix(player, "modulo prefix non attivo o prefix.enabled=false");
            return;
        }
        if (isEventsMode()) {
            applyEvents(player);
        } else {
            applyScoreboard(player);
        }
    }

    /** Riapplica il prefisso a tutti i player online (da chiamare sul thread server). */
    public static void refreshAll(MinecraftServer server) {
        if (server == null || server.getPlayerList() == null) {
            return;
        }
        int count = 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            refresh(player);
            count++;
        }
        ServerWelcomeMod.LOGGER.info("Prefisso riapplicato ai player online: {} (attivo={}, mode={})",
                count, ModuleManager.isActive(ModuleId.PREFIX), ServerWelcomeConfig.PREFIX_MODE.get());
    }

    /**
     * Riapplica il prefisso a tutti i player online schedulando il lavoro sul thread
     * server. Utile quando la config cambia dall'esterno (hot reload FML, che arriva
     * dal thread del FileWatcher).
     */
    public static void refreshAllScheduled() {
        MinecraftServer server = ServerContext.getCurrentServer();
        if (server == null || server.isStopped()) {
            return;
        }
        if (server.isSameThread()) {
            refreshAll(server);
            return;
        }
        try {
            server.execute(() -> refreshAll(server));
        } catch (RuntimeException e) {
            // Es. server in chiusura: nessun player da aggiornare.
            ConfigManager.debug("Refresh prefisso schedulato ignorato: {}", e.toString());
        }
    }

    /** Cleanup al logout: rimuove il player e l'eventuale team {@code sw_<uuid>} vuoto. */
    public static void onPlayerLoggedOut(ServerPlayer player) {
        try {
            if (player != null) {
                removeScoreboardTeam(player);
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel cleanup del prefisso al logout", e);
        }
    }

    // ------------------------------------------------------------------
    // Modalità scoreboard
    // ------------------------------------------------------------------

    private static void applyScoreboard(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        ServerScoreboard board = server.getScoreboard();
        String teamName = teamName(player);
        String scoreboardName = player.getScoreboardName();

        PlayerTeam team = board.getPlayerTeam(teamName);
        if (team == null) {
            team = board.addPlayerTeam(teamName);
        }
        team.setPlayerPrefix(buildPrefix(player));
        if (board.getPlayersTeam(scoreboardName) != team) {
            // Se il player era in un altro team (es. residuo di un'altra modalità/plugin), addPlayerToTeam lo rimuove.
            board.addPlayerToTeam(scoreboardName, team);
        }

        // Aggiorna il nome in tab list (passaggio dalla modalità events alla scoreboard).
        refreshPlayerListName(player);

        ConfigManager.debug("Prefisso {}: mode=scoreboard, team={}, rank='{}', template='{}', testo='{}', override={}",
                player.getGameProfile().name(), teamName, resolveRank(player),
                TextParser.toLogText(effectiveTemplate(player)), TextParser.toLogText(buildPrefixText(player)),
                storedOverride(player).map(TextParser::toLogText).orElse("nessuno"));
    }

    private static void removeScoreboardTeam(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        ServerScoreboard board = server.getScoreboard();
        PlayerTeam team = board.getPlayerTeam(teamName(player));
        if (team == null) {
            return;
        }
        String scoreboardName = player.getScoreboardName();
        if (board.getPlayersTeam(scoreboardName) == team) {
            board.removePlayerFromTeam(scoreboardName, team);
        }
        if (team.getPlayers().isEmpty()) {
            board.removePlayerTeam(team);
        }
    }

    private static String teamName(ServerPlayer player) {
        return TEAM_PREFIX + player.getUUID();
    }

    // ------------------------------------------------------------------
    // Modalità events
    // ------------------------------------------------------------------

    private static void applyEvents(ServerPlayer player) {
        // Pulizia di un eventuale team scoreboard della mod (cambio modalità).
        removeScoreboardTeam(player);
        refreshPlayerListName(player);
        ConfigManager.debug("Prefisso {}: mode=events, rank='{}', template='{}', testo='{}' (tabList={}, displayName={}, chat={}, override={})",
                player.getGameProfile().name(), resolveRank(player),
                TextParser.toLogText(effectiveTemplate(player)), TextParser.toLogText(buildPrefixText(player)),
                ServerWelcomeConfig.PREFIX_APPLY_TO_TAB_LIST.get(),
                ServerWelcomeConfig.PREFIX_APPLY_TO_DISPLAY_NAME.get(),
                ServerWelcomeConfig.PREFIX_APPLY_TO_CHAT.get(),
                storedOverride(player).map(TextParser::toLogText).orElse("nessuno"));
    }

    private static void removePrefix(ServerPlayer player, String reason) {
        removeScoreboardTeam(player);
        refreshPlayerListName(player);
        ConfigManager.debug("Prefisso {}: rimosso ({})", player.getGameProfile().name(), reason);
    }

    /**
     * Nome mostrato in tab list (chiamato dal mixin su {@code ServerPlayer#getTabListDisplayName}):
     * in modalità {@code events} con {@code prefix.applyToTabList} antepone il prefisso.
     */
    public static Component applyTabListFormat(ServerPlayer player, Component base) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded() || player == null || !isEventsMode()
                    || !ModuleManager.isActive(ModuleId.PREFIX)
                    || !ServerWelcomeConfig.PREFIX_APPLY_TO_TAB_LIST.get()) {
                return base;
            }
            Component name = base == null ? Component.literal(player.getGameProfile().name()) : base;
            return buildPrefix(player).append(name);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel prefisso TabListNameFormat", e);
            return base;
        }
    }

    /**
     * Nome visualizzato lato server (chiamato dal mixin su {@code Player#getDisplayName}):
     * in modalità {@code events} con {@code prefix.applyToDisplayName} antepone il prefisso.
     */
    public static Component applyNameFormat(ServerPlayer player, Component base) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded() || player == null || !isEventsMode()
                    || !ModuleManager.isActive(ModuleId.PREFIX)
                    || !ServerWelcomeConfig.PREFIX_APPLY_TO_DISPLAY_NAME.get()) {
                return base;
            }
            Component name = base == null ? player.getName() : base;
            return buildPrefix(player).append(name);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel prefisso NameFormat", e);
            return base;
        }
    }

    /**
     * Corpo del messaggio di chat (chiamato dal mixin su {@code ServerGamePacketListenerImpl}):
     * in modalità {@code events} con {@code prefix.applyToChat} antepone il prefisso al solo corpo.
     */
    public static Component applyChatFormat(ServerPlayer player, Component message) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded() || player == null || !isEventsMode()
                    || !ModuleManager.isActive(ModuleId.PREFIX)
                    || !ServerWelcomeConfig.PREFIX_APPLY_TO_CHAT.get()) {
                return message;
            }
            return buildPrefix(player).append(message);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel prefisso ServerChatEvent", e);
            return message;
        }
    }

    /** Invia a tutti i client l'aggiornamento del nome in tab list (dopo un cambio di prefisso). */
    private static void refreshPlayerListName(ServerPlayer player) {
        try {
            MinecraftServer server = player.level().getServer();
            if (server != null && server.getPlayerList() != null) {
                server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                        ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME, player));
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nell'aggiornamento del nome in tab list", e);
        }
    }

    public static boolean isEventsMode() {
        return MODE_EVENTS.equals(ServerWelcomeConfig.PREFIX_MODE.get());
    }

    // ------------------------------------------------------------------
    // Testo del prefisso, rank, override
    // ------------------------------------------------------------------

    /** Prefisso renderizzato (colori/placeholder risolti) per il player. */
    public static MutableComponent buildPrefix(ServerPlayer player) {
        return TextParser.parseLegacy(buildPrefixText(player));
    }

    /** Testo del prefisso con placeholder risolti (codici colore non ancora interpretati). */
    public static String buildPrefixText(ServerPlayer player) {
        String rank = resolveRank(player);
        String template = TextParser.hoistLeadingStyle(effectiveTemplate(player), "{rank}", rank);
        String main = TextParser.applyPlaceholders(template, player.getGameProfile().name(), rank);
        return main + buildAddonPrefixText(player);
    }

    /**
     * Etichette dei gruppi aggiuntivi (secondari) del player, accodate al prefisso
     * principale: per ogni gruppo aggiuntivo risolve {@code prefix.addonFormat}
     * ({@code {addon}} = displayName del gruppo, {@code {player}}). Vuoto se il modulo
     * {@code perms} non è attivo, se il formato è vuoto o se il player non ha gruppi
     * aggiuntivi. I gruppi aggiuntivi sono in ordine di config.
     */
    public static String buildAddonPrefixText(ServerPlayer player) {
        if (!ModuleManager.isActive(ModuleId.PERMS)) {
            return "";
        }
        String format = ServerWelcomeConfig.PREFIX_ADDON_FORMAT.get();
        if (format == null || format.isBlank()) {
            return "";
        }
        String playerName = player.getGameProfile().name();
        String rank = resolveRank(player);
        StringBuilder out = new StringBuilder();
        for (Group group : InternalGroups.storedAddonGroups(player)) {
            String addon = group.displayName();
            String template = TextParser.hoistLeadingStyle(format, "{addon}", addon)
                    .replace("{addon}", addon);
            out.append(TextParser.applyPlaceholders(template, playerName, rank));
        }
        return out.toString();
    }

    /** Template attivo per il player: override (se abilitato e presente) oppure {@code prefix.format}. */
    public static String effectiveTemplate(ServerPlayer player) {
        if (ServerWelcomeConfig.PREFIX_CUSTOM_OVERRIDES_ENABLED.get()) {
            Optional<String> custom = storedOverride(player);
            if (custom.isPresent()) {
                return custom.get();
            }
        }
        return ServerWelcomeConfig.PREFIX_FORMAT.get();
    }

    /**
     * Valore per {@code {rank}}: displayName del gruppo interno del player. Se il
     * player non ha un gruppo (o il modulo {@code perms} / {@code perms.enabled} non è
     * attivo) usa il displayName di {@code perms.defaultGroup} (fallback: id del gruppo
     * di default). I gruppi salvati non vengono toccati: riattivando {@code perms} il
     * rank torna quello del gruppo del player.
     */
    public static String resolveRank(ServerPlayer player) {
        if (ModuleManager.isActive(ModuleId.PERMS)) {
            Optional<Group> group = InternalGroups.storedGroup(player);
            if (group.isPresent()) {
                return group.get().displayName();
            }
        }
        String defaultId = ServerWelcomeConfig.PERMS_DEFAULT_GROUP.get();
        if (defaultId == null || defaultId.isBlank()) {
            return "?";
        }
        return ConfigManager.groups().find(defaultId).map(Group::displayName).orElse(defaultId);
    }

    /** Override salvato del player, se presente e non vuoto. */
    public static Optional<String> storedOverride(ServerPlayer player) {
        return InternalGroups.persistedData(player)
                .flatMap(tag -> tag.getString(KEY_PREFIX))
                .filter(text -> !text.isBlank());
    }

    public static void setOverride(ServerPlayer player, String text) {
        InternalGroups.persistedDataOrCreate(player).putString(KEY_PREFIX, text);
    }

    /** Rimuove l'override; restituisce {@code true} se esisteva. */
    public static boolean clearOverride(ServerPlayer player) {
        Optional<CompoundTag> data = InternalGroups.persistedData(player);
        if (data.isEmpty()) {
            return false;
        }
        CompoundTag tag = data.get();
        boolean existed = tag.contains(KEY_PREFIX);
        tag.remove(KEY_PREFIX);
        return existed;
    }
}
