package com.serverwelcome.perms;

import com.serverwelcome.config.ConfigManager;
import me.lucko.fabric.api.permissions.v0.PermissionCheckEvent;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ponte tra i gruppi interni di Server Utils e {@code fabric-permissions-api} (v0) su Fabric.
 *
 * <p>WorldEdit (Fabric) e altri mod che usano {@code Permissions.getPermissionValue(...)}
 * / {@code Permissions.check(...)} ricevono {@code TRUE} quando il player ha il permesso
 * (esatto o con wildcard, anche {@code worldedit.*}) nel gruppo interno principale o in un
 * gruppo aggiuntivo. Se il gruppo interno non contiene il permesso viene restituito
 * {@code DEFAULT}, lasciando decidere agli altri listener (LuckPerms) o al fallback
 * vanilla (OP/console). Il controllo usa il chiamante reale ({@link PermissionManager#callerPlayer}),
 * quindi non si possono usare i permessi di un altro player con {@code /execute as}.</p>
 */
public final class FabricPermissionBridge {
    private FabricPermissionBridge() {}

    /** Registra il listener globale di {@code fabric-permissions-api}. */
    public static void register() {
        PermissionCheckEvent.EVENT.register(FabricPermissionBridge::onPermissionCheck);
    }

    private static TriState onPermissionCheck(SharedSuggestionProvider source, String permission) {
        try {
            if (permission == null || permission.isBlank()) {
                return TriState.DEFAULT;
            }
            ServerPlayer player = resolvePlayer(source);
            if (player == null) {
                return TriState.DEFAULT;
            }
            if (InternalGroups.has(player, permission)) {
                ConfigManager.debug("Permesso {} per {}: concesso dal gruppo interno '{}' (bridge Fabric)",
                        permission, player.getGameProfile().name(),
                        InternalGroups.grantingGroupId(player, permission).orElse("?"));
                return TriState.TRUE;
            }
            if (permission.indexOf(':') >= 0) {
                String dotted = permission.replace(':', '.');
                if (InternalGroups.has(player, dotted)) {
                    ConfigManager.debug("Permesso {} (normalizzato {}) per {}: concesso dal gruppo interno '{}' (bridge Fabric)",
                            permission, dotted, player.getGameProfile().name(),
                            InternalGroups.grantingGroupId(player, dotted).orElse("?"));
                    return TriState.TRUE;
                }
            }
            return TriState.DEFAULT;
        } catch (RuntimeException e) {
            return TriState.DEFAULT;
        }
    }

    private static ServerPlayer resolvePlayer(SharedSuggestionProvider source) {
        if (source instanceof ServerPlayer player) {
            return player;
        }
        if (source instanceof CommandSourceStack commandSource) {
            return PermissionManager.callerPlayer(commandSource);
        }
        return null;
    }
}
