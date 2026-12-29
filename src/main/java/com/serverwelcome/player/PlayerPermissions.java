package com.serverwelcome.player;

import com.serverwelcome.perms.InternalGroups;
import com.serverwelcome.perms.PermissionManager;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

/**
 * Permessi del modulo Player Management ({@code serverutils.<comando>} e
 * {@code serverutils.<comando>.others}), registrati come {@link PermissionNode} NeoForge.
 *
 * <p>Ogni nodo ha un resolver di default che replica i fallback interni (gruppo interno
 * → OP level 2); i controlli dei comandi passano da {@link #has(CommandSourceStack, PermissionNode)},
 * che usa la stessa catena di {@link PermissionManager} (gruppo interno → OP level 2 →
 * {@code PermissionAPI}, dove disponibile un handler esterno). Su NeoForge non esiste
 * LuckPerms: i nodi sono compatibili con qualunque handler registrato tramite
 * {@code PermissionAPI} (es. inoltro ai permessi Bukkit di ArcLight) e con i gruppi
 * interni in {@code serverwelcome-groups.toml}.</p>
 *
 * <p>I nodi storici della mod restano {@code serverwelcome.*} (admin, bypass, warps);
 * i nodi di questo modulo usano il prefisso {@code serverutils.} come da specifica.</p>
 */
public final class PlayerPermissions {
    /** Prefisso (namespace del nodo) dei permessi del modulo Player Management. */
    public static final String PREFIX = "serverutils";

    public static final PermissionNode<Boolean> FEED = create("feed", "Uso di /feed");
    public static final PermissionNode<Boolean> FEED_OTHERS = create("feed.others", "Uso di /feed su un altro giocatore");

    public static final PermissionNode<Boolean> HEAL = create("heal", "Uso di /heal");
    public static final PermissionNode<Boolean> HEAL_OTHERS = create("heal.others", "Uso di /heal su un altro giocatore");

    public static final PermissionNode<Boolean> FLY = create("fly", "Uso di /fly");
    public static final PermissionNode<Boolean> FLY_OTHERS = create("fly.others", "Uso di /fly su un altro giocatore");

    public static final PermissionNode<Boolean> GOD = create("god", "Uso di /god");
    public static final PermissionNode<Boolean> GOD_OTHERS = create("god.others", "Uso di /god su un altro giocatore");

    public static final PermissionNode<Boolean> ENDERCHEST = create("enderchest", "Uso di /enderchest");
    public static final PermissionNode<Boolean> ENDERCHEST_OTHERS =
            create("enderchest.others", "Uso di /enderchest su un altro giocatore (sola lettura)");

    public static final PermissionNode<Boolean> WORKBENCH = create("workbench", "Uso di /workbench");
    public static final PermissionNode<Boolean> HAT = create("hat", "Uso di /hat");

    public static final PermissionNode<Boolean> PING = create("ping", "Uso di /ping");
    public static final PermissionNode<Boolean> PING_OTHERS = create("ping.others", "Uso di /ping su un altro giocatore");

    public static final PermissionNode<Boolean> PLAYTIME = create("playtime", "Uso di /playtime");
    public static final PermissionNode<Boolean> PLAYTIME_OTHERS =
            create("playtime.others", "Uso di /playtime su un altro giocatore");

    public static final PermissionNode<Boolean> INVSEE = create("invsee", "Uso di /invsee");
    public static final PermissionNode<Boolean> TRASH = create("trash", "Uso di /trash");

    public static final PermissionNode<Boolean> REPAIR = create("repair", "Uso di /repair");
    public static final PermissionNode<Boolean> REPAIR_ALL = create("repair.all", "Uso di /repair all");

    private static final Map<PlayerCommand, PermissionNode<Boolean>> BASE = new EnumMap<>(PlayerCommand.class);
    private static final Map<PlayerCommand, PermissionNode<Boolean>> OTHERS = new EnumMap<>(PlayerCommand.class);
    private static final List<PermissionNode<Boolean>> ALL = List.of(
            FEED, FEED_OTHERS,
            HEAL, HEAL_OTHERS,
            FLY, FLY_OTHERS,
            GOD, GOD_OTHERS,
            ENDERCHEST, ENDERCHEST_OTHERS,
            WORKBENCH, HAT,
            PING, PING_OTHERS,
            PLAYTIME, PLAYTIME_OTHERS,
            INVSEE, TRASH,
            REPAIR, REPAIR_ALL);

    static {
        BASE.put(PlayerCommand.FEED, FEED);
        BASE.put(PlayerCommand.HEAL, HEAL);
        BASE.put(PlayerCommand.FLY, FLY);
        BASE.put(PlayerCommand.GOD, GOD);
        BASE.put(PlayerCommand.ENDERCHEST, ENDERCHEST);
        BASE.put(PlayerCommand.WORKBENCH, WORKBENCH);
        BASE.put(PlayerCommand.HAT, HAT);
        BASE.put(PlayerCommand.PING, PING);
        BASE.put(PlayerCommand.PLAYTIME, PLAYTIME);
        BASE.put(PlayerCommand.INVSEE, INVSEE);
        BASE.put(PlayerCommand.TRASH, TRASH);
        BASE.put(PlayerCommand.REPAIR, REPAIR);

        OTHERS.put(PlayerCommand.FEED, FEED_OTHERS);
        OTHERS.put(PlayerCommand.HEAL, HEAL_OTHERS);
        OTHERS.put(PlayerCommand.FLY, FLY_OTHERS);
        OTHERS.put(PlayerCommand.GOD, GOD_OTHERS);
        OTHERS.put(PlayerCommand.ENDERCHEST, ENDERCHEST_OTHERS);
        OTHERS.put(PlayerCommand.PING, PING_OTHERS);
        OTHERS.put(PlayerCommand.PLAYTIME, PLAYTIME_OTHERS);
    }

    private PlayerPermissions() {}

    // Il costruttore di PermissionNode ha varargs generici (PermissionDynamicContextKey...):
    // la chiamata senza contesti dinamici genera un warning "unchecked" innocuo.
    @SuppressWarnings("unchecked")
    private static PermissionNode<Boolean> create(String path, String description) {
        String nodeName = PREFIX + "." + path;
        PermissionNode<Boolean> node = new PermissionNode<>(
                PREFIX,
                path,
                PermissionTypes.BOOLEAN,
                (player, playerUuid, context) -> player != null
                        && (InternalGroups.has(player, nodeName) || PermissionManager.isOpLevel2(player)));
        return node.setInformation(Component.literal(nodeName), Component.literal(description));
    }

    /** Registra tutti i nodi del modulo (chiamato da {@code PermissionNodes.onGatherNodes}). */
    public static void onGatherNodes(PermissionGatherEvent.Nodes event) {
        for (PermissionNode<Boolean> node : ALL) {
            event.addNodes(node);
        }
    }

    /** Nodo base del comando (es. {@code serverutils.feed}). */
    public static PermissionNode<Boolean> base(PlayerCommand command) {
        return BASE.get(command);
    }

    /** Nodo {@code .others} del comando, oppure {@code null} se il comando non accetta un giocatore. */
    public static PermissionNode<Boolean> others(PlayerCommand command) {
        return OTHERS.get(command);
    }

    /** Tutti i nodi del modulo, nell'ordine di dichiarazione. */
    public static List<PermissionNode<Boolean>> all() {
        return ALL;
    }

    /** Nomi di tutti i nodi del modulo (per i suggerimenti di {@code /utils group perm}). */
    public static List<String> nodeNames() {
        List<String> names = new ArrayList<>(ALL.size());
        for (PermissionNode<Boolean> node : ALL) {
            names.add(node.getNodeName());
        }
        return List.copyOf(names);
    }

    /**
     * Controllo permesso per un comando, con la stessa catena di {@link PermissionManager}:
     * console/command block/OP level 2 del command source, altrimenti gruppo interno del
     * player → OP level 2 → {@code PermissionAPI}.
     */
    public static boolean has(CommandSourceStack source, PermissionNode<Boolean> node) {
        if (source == null || node == null) {
            return false;
        }
        // Permessi valutati sul chiamante reale (non sull'entity, che /execute as può cambiare).
        ServerPlayer caller = PermissionManager.callerPlayer(source);
        if (caller != null) {
            return PermissionManager.hasPermission(caller, node);
        }
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }
}
