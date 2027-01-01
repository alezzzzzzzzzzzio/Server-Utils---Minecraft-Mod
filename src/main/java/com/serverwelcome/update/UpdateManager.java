package com.serverwelcome.update;

import com.serverwelcome.ServerWelcomeMod;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.locating.IModFile;

/**
 * Aggiornamento automatico di Server Utils (lato NeoForge): rileva versione e jar
 * corrente e delega la logica condivisa a {@link UpdateCore} (API GitHub, scelta
 * dell'asset {@code -neoforge}, download, verifica SHA-256/metadati e installazione
 * con script di supporto su Windows).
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
                platformName(),
                FMLPaths.CONFIGDIR.get(),
                checkOnly,
                message -> ServerWelcomeMod.LOGGER.info("Aggiornamento: {}", message)));
        logResult(result);
        return result;
    }

    /** Chiamato all'avvio: ripulisce backup/temporanei e logga l'esito di un update pendente. */
    public static void cleanupOnStart() {
        try {
            UpdateCore.CleanupReport report = UpdateCore.cleanupOnStart(
                    currentJarPath(), FMLPaths.CONFIGDIR.get(), currentVersion());
            for (String line : report.info()) {
                ServerWelcomeMod.LOGGER.info("Aggiornamento: {}", line);
            }
            for (String line : report.warnings()) {
                ServerWelcomeMod.LOGGER.warn("Aggiornamento: {}", line);
            }
            UpdateCore.Result resumed = UpdateCore.resumePending(
                    currentJarPath(), FMLPaths.CONFIGDIR.get(), currentVersion(),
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
        return "NeoForge";
    }

    private static String assetSuffix() {
        return "neoforge";
    }

    private static String currentVersion() {
        return ModList.get().getModContainerById(ServerWelcomeMod.MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("?");
    }

    private static Path currentJarPath() {
        try {
            // In ambiente di sviluppo la mod e' caricata dalle classi, non da un jar in mods/.
            if (!FMLEnvironment.isProduction()) {
                return null;
            }
            var fileInfo = ModList.get().getModFileById(ServerWelcomeMod.MOD_ID);
            if (fileInfo == null) {
                return null;
            }
            IModFile file = fileInfo.getFile();
            if (file == null || file.getFilePath() == null) {
                return null;
            }
            Path path = file.getFilePath().toAbsolutePath().normalize();
            String name = path.getFileName() == null ? "" : path.getFileName().toString();
            if (!Files.isRegularFile(path) || !name.toLowerCase(Locale.ROOT).endsWith(".jar")) {
                return null;
            }
            return path;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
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
