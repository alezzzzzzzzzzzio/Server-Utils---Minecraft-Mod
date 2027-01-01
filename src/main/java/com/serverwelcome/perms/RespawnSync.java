package com.serverwelcome.perms;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.command.ModuleCommands;
import com.serverwelcome.prefix.PrefixManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Ripristina al respawn il prefisso e l'albero comandi del player; su NeoForge
 * {@code PlayerPersisted} viene gia' copiato da {@code ServerPlayer.restoreFrom}, ma il
 * listener su {@code PlayerEvent.Clone} copia comunque il compound della mod se assente
 * (difesa aggiuntiva) e {@code PlayerRespawnEvent} riapplica prefisso e comandi.
 */
public final class RespawnSync {
    private RespawnSync() {}

    public static void onPlayerClone(PlayerEvent.Clone event) {
        try {
            if (event.getOriginal() instanceof ServerPlayer oldPlayer
                    && event.getEntity() instanceof ServerPlayer newPlayer) {
                InternalGroups.persistedData(oldPlayer).ifPresent(tag -> {
                    if (InternalGroups.persistedData(newPlayer).isEmpty()) {
                        newPlayer.getPersistentData().put(Player.PERSISTED_NBT_TAG, tag.copy());
                    }
                });
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella copia dei dati Server Utils al respawn", e);
        }
    }

    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        try {
            if (event.getEntity() instanceof ServerPlayer player) {
                PrefixManager.refresh(player);
                ModuleCommands.refreshCommandTrees(player.level().getServer());
                ServerWelcomeMod.LOGGER.info(
                        "Respawn di {}: dati gruppo ripristinati, prefisso e albero comandi riapplicati",
                        player.getGameProfile().name());
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel ripristino di prefisso/comandi al respawn", e);
        }
    }
}
