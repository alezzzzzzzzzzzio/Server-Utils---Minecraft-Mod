package com.serverwelcome.compat;

import com.serverwelcome.ServerWelcomeMod;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;

/**
 * Contesto di runtime per la versione Fabric: server corrente (equivalente a
 * {@code ServerLifecycleHooks.getCurrentServer()} di NeoForge), cartella di
 * configurazione ({@code config/}) e versione della mod/loader.
 */
public final class ServerContext {
    private static volatile MinecraftServer currentServer;

    private ServerContext() {}

    public static void setCurrent(MinecraftServer server) {
        currentServer = server;
    }

    public static void clear(MinecraftServer server) {
        if (currentServer == server) {
            currentServer = null;
        }
    }

    public static MinecraftServer getCurrentServer() {
        return currentServer;
    }

    /** Cartella {@code config/} dell'istanza (equivalente a {@code FMLPaths.CONFIGDIR}). */
    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    /** Versione della mod da {@code fabric.mod.json} (es. {@code 0.15.0}); {@code "?"} se non disponibile. */
    public static String modVersion() {
        return FabricLoader.getInstance().getModContainer(ServerWelcomeMod.MOD_ID)
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("?");
    }

    /** Versione di Fabric Loader (mostrata da {@code /utils info}). */
    public static String fabricLoaderVersion() {
        return FabricLoader.getInstance().getModContainer("fabricloader")
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("?");
    }
}
