package com.serverwelcome.teleport;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Destinazione di un teletrasporto: dimensione (id), coordinate e rotazione.
 * Usata da case, warp e richieste TPA.
 */
public record TeleportDestination(Identifier dimension, double x, double y, double z, float yaw, float pitch) {
    /** Cattura posizione e rotazione attuali del player. */
    public static TeleportDestination of(ServerPlayer player) {
        return new TeleportDestination(
                player.level().dimension().identifier(),
                player.getX(), player.getY(), player.getZ(),
                player.getYRot(), player.getXRot());
    }

    /** Risolve il {@link ServerLevel} della dimensione; {@code null} se il mondo non è caricato. */
    public ServerLevel resolveLevel(MinecraftServer server) {
        if (server == null || dimension == null) {
            return null;
        }
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
    }

    /** Dimensione come stringa leggibile (es. {@code minecraft:overworld}). */
    public String dimensionString() {
        return dimension == null ? "?" : dimension.toString();
    }

    /** {@code true} se il player si trova già nella dimensione di destinazione. */
    public boolean isSameDimension(ServerPlayer player) {
        return dimension != null && dimension.equals(player.level().dimension().identifier());
    }

    /** Chiave di dimensione del mondo del player (utility). */
    public static ResourceKey<Level> dimensionKey(ServerPlayer player) {
        return player.level().dimension();
    }
}
