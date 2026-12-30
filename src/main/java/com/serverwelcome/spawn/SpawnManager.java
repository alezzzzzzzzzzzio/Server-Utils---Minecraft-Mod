package com.serverwelcome.spawn;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Modulo {@code spawn}: spawn del server avanzato gestito da {@code config/serverwelcome-spawn.toml}.
 *
 * <p>{@code /utils setspawn [player]} salva nel file il blocco esatto dove si trova il player
 * (il chiamante del comando, oppure il player indicato) con la sua rotazione e aggiorna lo
 * spawn della world ({@link MinecraftServer#setRespawnData}) cosi' anche il rispawn dopo la
 * morte usa lo stesso punto. Dal primo {@code /utils setspawn} in poi ({@code active = true}),
 * con il modulo {@code spawn} attivo, ogni player che entra nel server viene teletrasportato
 * esattamente in quel blocco ({@link #onPlayerLoggedIn}).</p>
 *
 * <p>Disattivare il modulo ({@code /utils module disable spawn}) toglie il comando e il
 * teletrasporto al join senza modificare il file: riattivandolo il comportamento riparte
 * con lo stesso spawn. Se il file non e' ancora stato impostato ({@code active = false})
 * il join resta quello vanilla.</p>
 */
public final class SpawnManager {
    private static volatile SpawnConfig.SpawnData spawn = SpawnConfig.SpawnData.defaultData();
    private static volatile Path spawnPath;

    private SpawnManager() {}

    // ------------------------------------------------------------------
    // Inizializzazione e reload
    // ------------------------------------------------------------------

    /** Chiamato da {@code ConfigManager.initialize()}: crea/legge {@code serverwelcome-spawn.toml}. */
    public static synchronized void initialize() {
        spawnPath = FMLPaths.CONFIGDIR.get().resolve(SpawnConfig.FILE_NAME);
        try {
            SpawnConfig.LoadResult result = SpawnConfig.loadOrCreate(spawnPath);
            spawn = result.data();
            if (result.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file spawn predefinito: {}", spawnPath);
            }
            for (String warning : result.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", SpawnConfig.FILE_NAME, warning);
            }
            ServerWelcomeMod.LOGGER.info("Spawn caricato: {}", describe());
        } catch (Exception e) {
            spawn = SpawnConfig.SpawnData.defaultData();
            ServerWelcomeMod.LOGGER.error(
                    "Impossibile leggere {}: uso lo spawn predefinito non attivo (il file non viene modificato). Causa: {}",
                    spawnPath, compactMessage(e));
        }
    }

    /**
     * Rilegge il file dello spawn (usato da {@code /utils reload}). In caso di errore mantiene
     * lo spawn precedente. Restituisce gli avvisi/errori da mostrare in console.
     */
    public static synchronized List<String> reloadFromDisk() {
        if (spawnPath == null) {
            spawnPath = FMLPaths.CONFIGDIR.get().resolve(SpawnConfig.FILE_NAME);
        }
        try {
            SpawnConfig.LoadResult result = SpawnConfig.loadOrCreate(spawnPath);
            spawn = result.data();
            List<String> warnings = new ArrayList<>();
            if (result.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file spawn predefinito: {}", spawnPath);
            }
            for (String warning : result.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", SpawnConfig.FILE_NAME, warning);
                warnings.add(warning);
            }
            ServerWelcomeMod.LOGGER.info("Spawn ricaricato: {}", describe());
            return List.copyOf(warnings);
        } catch (Exception e) {
            String message = compactMessage(e);
            ServerWelcomeMod.LOGGER.error("Reload spawn fallita ({}): mantengo lo spawn precedente ({}). Causa: {}",
                    spawnPath, describe(), message);
            return List.of("spawn: " + message);
        }
    }

    // ------------------------------------------------------------------
    // Accessori
    // ------------------------------------------------------------------

    /** Dati dello spawn correnti (persistiti nel file del modulo). */
    public static SpawnConfig.SpawnData spawn() {
        return spawn;
    }

    /** {@code true} se lo spawn e' stato impostato con {@code /utils setspawn}. */
    public static boolean isSet() {
        return spawn.active();
    }

    private static String describe() {
        SpawnConfig.SpawnData data = spawn;
        return (data.active() ? "attivo" : "non impostato") + " in " + data.world() + " ("
                + data.x() + ", " + data.y() + ", " + data.z() + ") yaw=" + data.yaw() + " pitch=" + data.pitch();
    }

    // ------------------------------------------------------------------
    // /utils setspawn [player]
    // ------------------------------------------------------------------

    /**
     * Imposta lo spawn del server sul blocco esatto dove si trova il player indicato:
     * salva il file del modulo e aggiorna lo spawn della world (respawn data).
     *
     * @return {@code true} se il salvataggio e' riuscito
     */
    public static boolean setSpawn(ServerPlayer target) {
        if (target == null) {
            return false;
        }
        MinecraftServer server = target.level().getServer();
        if (server == null) {
            return false;
        }
        ServerLevel level = server.getLevel(target.level().dimension());
        if (level == null) {
            return false;
        }
        BlockPos pos = target.blockPosition();
        SpawnConfig.SpawnData data = new SpawnConfig.SpawnData(true,
                level.dimension().identifier(), pos.getX(), pos.getY(), pos.getZ(),
                target.getYRot(), target.getXRot());
        Path file = path();
        try {
            SpawnConfig.save(file, data);
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.error("Salvataggio di {} fallito: {}", file, compactMessage(e));
            return false;
        }
        spawn = data;
        applyToWorld(server, data);
        ConfigManager.debug("Spawn: impostato in {} ({}, {}, {}) yaw={} pitch={} (posizione di {})",
                data.world(), data.x(), data.y(), data.z(), data.yaw(), data.pitch(),
                target.getGameProfile().name());
        return true;
    }

    /** Aggiorna lo spawn della world (level.dat) con i dati indicati. */
    private static void applyToWorld(MinecraftServer server, SpawnConfig.SpawnData data) {
        ServerLevel level = resolveLevel(server, data.world());
        if (level == null) {
            return;
        }
        BlockPos pos = new BlockPos(data.x(), data.y(), data.z());
        LevelData.RespawnData respawnData = LevelData.RespawnData.of(level.dimension(), pos, data.yaw(), data.pitch());
        server.setRespawnData(respawnData);
    }

    // ------------------------------------------------------------------
    // Join: teletrasporto allo spawn
    // ------------------------------------------------------------------

    /**
     * Teletrasporta il player esattamente nel blocco dello spawn (centro del blocco, stessa
     * dimensione, rotazione salvata). Restituisce {@code false} se la dimensione non e'
     * caricata o il teletrasporto non riesce.
     */
    public static boolean teleportToSpawn(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return false;
        }
        SpawnConfig.SpawnData data = spawn;
        ServerLevel level = resolveLevel(server, data.world());
        if (level == null) {
            return false;
        }
        double x = data.x() + 0.5;
        double y = data.y();
        double z = data.z() + 0.5;
        boolean teleported = player.teleportTo(level, x, y, z, Set.of(), data.yaw(), data.pitch(), true);
        if (teleported) {
            ConfigManager.debug("Spawn: {} teletrasportato allo spawn in {} ({}, {}, {})",
                    player.getGameProfile().name(), data.world(), data.x(), data.y(), data.z());
        }
        return teleported;
    }

    /**
     * Al join: con il modulo {@code spawn} attivo e lo spawn impostato con {@code /utils setspawn},
     * porta il player esattamente nel blocco dello spawn.
     */
    public static void onPlayerLoggedIn(ServerPlayer player) {
        if (player == null || !ModuleManager.isActive(ModuleId.SPAWN)) {
            return;
        }
        if (!spawn.active()) {
            return;
        }
        try {
            teleportToSpawn(player);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel teletrasporto allo spawn al join di {}",
                    player.getGameProfile().name(), e);
        }
    }

    /** Listener NeoForge: {@code PlayerEvent.PlayerLoggedInEvent}. */
    public static void onPlayerLoggedInEvent(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            onPlayerLoggedIn(player);
        }
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    private static ServerLevel resolveLevel(MinecraftServer server, Identifier dimension) {
        if (server == null || dimension == null) {
            return null;
        }
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, dimension);
        return server.getLevel(key);
    }

    private static Path path() {
        if (spawnPath == null) {
            spawnPath = FMLPaths.CONFIGDIR.get().resolve(SpawnConfig.FILE_NAME);
        }
        return spawnPath;
    }

    private static String compactMessage(Throwable e) {
        String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        return message.replace('\r', ' ').replace('\n', ' ').replaceAll(" {2,}", " ").trim();
    }
}
