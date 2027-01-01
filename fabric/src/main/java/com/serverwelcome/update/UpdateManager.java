package com.serverwelcome.update;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.compat.ServerContext;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;

/**
 * Aggiornamento automatico di Server Utils (lato Fabric): rileva versione, jar corrente
 * e versione di Fabric Loader e delega la logica condivisa a {@link UpdateCore} (API
 * GitHub, scelta dell'asset {@code -fabric} oppure {@code -fabric-loader0.19.2} quando il
 * Loader e' &lt; 0.20.1, download, verifica SHA-256/metadati e installazione con script di
 * supporto su Windows).
 *
 * <p>Comando: {@code /utils update} (installa l'ultima release) e
 * {@code /utils update check} (solo controllo). Dopo l'aggiornamento basta riavviare
 * il server: il jar viene sostituito subito se non e' bloccato (Linux) oppure
 * all'arresto del processo tramite lo script di supporto (Windows).</p>
 */
public final class UpdateManager {
    private UpdateManager() {}

    /** Esegue controllo (e, se {@code checkOnly} e' falso, download + installazione). */
    public static UpdateCore.Result update(boolean checkOnly) {
        String current = currentVersion();
        UpdateCore.Result result = UpdateCore.perform(new UpdateCore.Request(
                UpdateCore.DEFAULT_API_URL,
                currentJarPath(),
                current,
                platformName(),
                assetSuffix(),
                loaderVersion(),
                ServerContext.configDir(),
                checkOnly,
                message -> ServerWelcomeMod.LOGGER.info("Aggiornamento: {}", message)));
        logResult(result);
        return result;
    }

    /** Chiamato all'avvio: ripulisce backup/temporanei e logga l'esito di un update pendente. */
    public static void cleanupOnStart() {
        try {
            UpdateCore.CleanupReport report = UpdateCore.cleanupOnStart(
                    currentJarPath(), ServerContext.configDir(), currentVersion());
            for (String line : report.info()) {
                ServerWelcomeMod.LOGGER.info("Aggiornamento: {}", line);
            }
            for (String line : report.warnings()) {
                ServerWelcomeMod.LOGGER.warn("Aggiornamento: {}", line);
            }
            UpdateCore.Result resumed = UpdateCore.resumePending(
                    currentJarPath(), ServerContext.configDir(), currentVersion(),
                    message -> ServerWelcomeMod.LOGGER.info("Aggiornamento: {}", message));
            if (resumed != null) {
                if (resumed.status() == UpdateCore.Status.UPDATED_PENDING) {
                    ServerWelcomeMod.LOGGER.info(
                            "Aggiornamento: ripreso l'aggiornamento in sospeso alla versione {} ({})",
                            resumed.latestVersion(), resumed.detail());
                } else {
                    ServerWelcomeMod.LOGGER.warn("Aggiornamento: ripresa non riuscita ({}): {}",
                            resumed.status(), resumed.detail());
                }
            }
        } catch (RuntimeException | LinkageError e) {
            ServerWelcomeMod.LOGGER.warn("Aggiornamento: pulizia all'avvio non riuscita: {}", e.toString());
        }
    }

    private static String platformName() {
        return "Fabric";
    }

    private static String assetSuffix() {
        String loader = loaderVersion();
        // La variante -fabric-loader0.19.2 e' per Fabric Loader < 0.20.1 (es. 0.19.2);
        // da 0.20.1 in su si usa il jar Fabric standard.
        return UpdateCore.isVersionOlderThan(loader, 0, 20, 1) ? "fabric-loader0.19.2" : "fabric";
    }

    private static String loaderVersion() {
        return ServerContext.fabricLoaderVersion();
    }

    private static String currentVersion() {
        return ServerContext.modVersion();
    }

    private static Path currentJarPath() {
        try {
            // In ambiente di sviluppo la mod e' caricata dalle classi, non da un jar in mods/.
            if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
                return null;
            }
            return FabricLoader.getInstance().getModContainer(ServerWelcomeMod.MOD_ID)
                    .map(UpdateManager::originJar)
                    .orElse(null);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static Path originJar(ModContainer container) {
        ModOrigin origin = container.getOrigin();
        if (origin == null) {
            return null;
        }
        for (Path raw : origin.getPaths()) {
            if (raw == null) {
                continue;
            }
            Path path = raw.toAbsolutePath().normalize();
            String name = path.getFileName() == null ? "" : path.getFileName().toString();
            if (Files.isRegularFile(path) && name.toLowerCase(Locale.ROOT).endsWith(".jar")) {
                return path;
            }
        }
        return null;
    }

    private static void logResult(UpdateCore.Result result) {
        switch (result.status()) {
            case UPDATED_APPLIED -> ServerWelcomeMod.LOGGER.info(
                    "Aggiornamento: installata la versione {} ({}); riavviare il server per caricarla",
                    result.latestVersion(), result.assetName());
            case UPDATED_PENDING -> ServerWelcomeMod.LOGGER.info(
                    "Aggiornamento: versione {} pronta ({}), verra' applicata all'arresto del server ({}); riavviare il server per completarla",
                    result.latestVersion(), result.assetName(), result.detail());
            case ALREADY_LATEST -> ServerWelcomeMod.LOGGER.info(
                    "Aggiornamento: gia' aggiornato (versione {}, ultima release {})",
                    result.currentVersion(), result.latestVersion());
            case CHECK_AVAILABLE -> ServerWelcomeMod.LOGGER.info(
                    "Aggiornamento: nuova versione {} disponibile (installata {}, asset {})",
                    result.latestVersion(), result.currentVersion(), result.assetName());
            default -> ServerWelcomeMod.LOGGER.warn(
                    "Aggiornamento non riuscito ({}): versione attuale {}, ultima release {}, asset {}, dettaglio: {}",
                    result.status(), result.currentVersion(), result.latestVersion(), result.assetName(),
                    result.detail());
        }
    }
}
