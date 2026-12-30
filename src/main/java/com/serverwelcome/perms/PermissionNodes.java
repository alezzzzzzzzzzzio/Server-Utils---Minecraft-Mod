package com.serverwelcome.perms;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.player.PlayerPermissions;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

/**
 * Nodi permesso NeoForge registrati dalla mod.
 *
 * <p>I nodi vanno registrati in {@link PermissionGatherEvent.Nodes} (game bus)
 * prima di essere interrogati con {@code PermissionAPI.getPermission(player, node)},
 * altrimenti viene lanciata {@code UnregisteredPermissionException}.</p>
 *
 * <p>Il resolver di default (usato quando nessun handler esterno risponde, ad es.
 * NeoForge senza ArcLight) replica i fallback interni: gruppo interno -> OP level 2.
 * Non chiama {@code PermissionAPI} per evitare ricorsione. Con ArcLight,
 * {@code compatibility.forward-permission} può inoltrare la query a Bukkit: per
 * questo i controlli della mod passano da {@link PermissionManager}, che interroga
 * prima gruppo interno e OP e solo dopo {@code PermissionAPI}.</p>
 */
public final class PermissionNodes {
    /** Comandi admin di ServerWelcome ({@code serverwelcome.admin}). */
    public static final PermissionNode<Boolean> ADMIN = create("admin", "Comandi admin ServerWelcome");

    /** Bypass delle restrizioni di interazione ({@code serverwelcome.bypass.interaction}). */
    public static final PermissionNode<Boolean> BYPASS_INTERACTION =
            create("bypass.interaction", "Bypass restrizioni di interazione");

    /** Gestione warp: crea/elimina/modifica warp ({@code serverwelcome.warps.admin}). */
    public static final PermissionNode<Boolean> WARPS_ADMIN =
            create("warps.admin", "Gestione warp (setwarp, delwarp, prezzo)");

    /** Uso dei warp quando non sono disponibili a tutti ({@code serverwelcome.warps.use}). */
    public static final PermissionNode<Boolean> WARPS_USE =
            create("warps.use", "Uso dei warp non disponibili a tutti");

    /** Accesso al menu Custom Heads ({@code serverwelcome.customheads.use}). */
    public static final PermissionNode<Boolean> CUSTOMHEADS_USE =
            create("customheads.use", "Accesso al menu Custom Heads (/customheads)");

    private PermissionNodes() {}

    // Il costruttore di PermissionNode ha varargs generici (PermissionDynamicContextKey...):
    // la chiamata senza contesti dinamici genera un warning "unchecked" innocuo.
    @SuppressWarnings("unchecked")
    private static PermissionNode<Boolean> create(String path, String description) {
        String nodeName = ServerWelcomeMod.MOD_ID + "." + path;
        PermissionNode<Boolean> node = new PermissionNode<>(
                ServerWelcomeMod.MOD_ID,
                path,
                PermissionTypes.BOOLEAN,
                (player, playerUuid, context) -> player != null
                        && (InternalGroups.has(player, nodeName) || PermissionManager.isOpLevel2(player)));
        return node.setInformation(Component.literal(nodeName), Component.literal(description));
    }

    public static void onGatherNodes(PermissionGatherEvent.Nodes event) {
        event.addNodes(ADMIN, BYPASS_INTERACTION, WARPS_ADMIN, WARPS_USE, CUSTOMHEADS_USE);
        PlayerPermissions.onGatherNodes(event);
        ServerWelcomeMod.LOGGER.info("PermissionNode registrati ({}): {}, {}, {}, {}, {} + {} nodi Player Management (serverutils.*)",
                5 + PlayerPermissions.all().size(),
                ADMIN.getNodeName(), BYPASS_INTERACTION.getNodeName(),
                WARPS_ADMIN.getNodeName(), WARPS_USE.getNodeName(), CUSTOMHEADS_USE.getNodeName(),
                PlayerPermissions.all().size());
    }
}
