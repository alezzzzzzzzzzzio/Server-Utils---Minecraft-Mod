package com.serverwelcome.perms;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.command.ModuleCommands;
import com.serverwelcome.prefix.PrefixManager;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ripristina al respawn i dati persistiti della mod (gruppo interno, permessi, saldo,
 * kit, ecc.), il prefisso e l'albero comandi del player.
 *
 * <p>Fabric Data Attachment copia gia' l'allegato {@code serverwelcome:persisted} con
 * {@code copyOnDeath()}, ma questo listener esplicito su {@code COPY_FROM} garantisce la
 * copia anche in presenza di altri mod/eventi che sostituiscono il player, e
 * {@code AFTER_RESPAWN} riapplica prefisso e albero comandi al nuovo player (evitando che
 * gruppo, prefisso o comandi concessi dai gruppi sembrino persi fino al relog).</p>
 */
public final class RespawnSync {
    private RespawnSync() {}

    public static void register() {
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            try {
                InternalGroups.persistedData(oldPlayer).ifPresent(tag ->
                        ((AttachmentTarget) newPlayer).setAttached(InternalGroups.PERSISTED, tag.copy()));
            } catch (RuntimeException e) {
                ServerWelcomeMod.LOGGER.error("Errore nella copia dei dati Server Utils al respawn", e);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            try {
                PrefixManager.refresh(newPlayer);
                ModuleCommands.refreshCommandTrees(newPlayer.level().getServer());
                ServerWelcomeMod.LOGGER.info(
                        "Respawn di {}: dati gruppo ripristinati, prefisso e albero comandi riapplicati",
                        newPlayer.getGameProfile().name());
            } catch (RuntimeException e) {
                ServerWelcomeMod.LOGGER.error("Errore nel ripristino di prefisso/comandi al respawn", e);
            }
        });
    }
}
