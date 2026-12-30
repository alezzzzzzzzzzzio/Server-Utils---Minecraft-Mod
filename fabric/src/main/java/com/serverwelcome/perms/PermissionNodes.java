package com.serverwelcome.perms;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.player.PlayerPermissions;

/**
 * Nodi permesso storici della mod (versione Fabric).
 *
 * <p>Su NeoForge i nodi sono {@code PermissionNode} registrati in
 * {@code PermissionGatherEvent.Nodes}; su Fabric non esiste un PermissionAPI
 * equivalente: i nodi sono oggetti locali con lo stesso nome ({@code serverwelcome.admin},
 * {@code serverwelcome.bypass.interaction}, {@code serverwelcome.warps.admin},
 * {@code serverwelcome.warps.use}) e i controlli passano da {@link PermissionManager}:
 * gruppo interno → OP level 2 → LuckPerms/fabric-permissions-api ({@code Permissions.check}).
 * I nodi del modulo Player Management ({@code serverutils.*}) sono in
 * {@link PlayerPermissions}.</p>
 */
public final class PermissionNodes {
    /** Comandi admin di Server Utils ({@code serverwelcome.admin}). */
    public static final PermissionNode<Boolean> ADMIN = create("admin", "Comandi admin Server Utils");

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

    private static PermissionNode<Boolean> create(String path, String description) {
        return new PermissionNode<>(ServerWelcomeMod.MOD_ID + "." + path, description);
    }

    /** Log dei nodi disponibili (chiamato all'avvio, come il log di registrazione NeoForge). */
    public static void logAvailable() {
        ServerWelcomeMod.LOGGER.info("PermissionNode disponibili ({}): {}, {}, {}, {}, {} + {} nodi Player Management (serverutils.*)",
                5 + PlayerPermissions.all().size(),
                ADMIN.getNodeName(), BYPASS_INTERACTION.getNodeName(),
                WARPS_ADMIN.getNodeName(), WARPS_USE.getNodeName(), CUSTOMHEADS_USE.getNodeName(),
                PlayerPermissions.all().size());
    }
}
