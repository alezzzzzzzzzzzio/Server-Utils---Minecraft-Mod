package com.serverwelcome.module;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.clearlag.ClearLagManager;
import com.serverwelcome.compat.ServerContext;
import com.serverwelcome.config.ModulesConfig;
import com.serverwelcome.config.ServerWelcomeConfig;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Gestore dei moduli di Server Utils: stato attivo/disattivo per ogni {@link ModuleId},
 * persistito in {@code config/serverwelcome-modules.toml}.
 *
 * <p>Lo stato di un modulo è indipendente dai valori di {@code serverwelcome-common.toml}:
 * disattivare un modulo non modifica né azzera la configurazione né i dati salvati
 * (saldi, kit sbloccati, gruppi, prefissi, flag di benvenuto). Riattivandolo tutto torna
 * come prima. Le funzioni controllano {@link #isActive(ModuleId)}, che combina lo stato
 * del modulo con il flag {@code enabled} della propria sezione di config (es.
 * {@code economy.enabled}); i comandi usano {@link #isEnabled(ModuleId)} per comparire o
 * meno nell'albero dei comandi.</p>
 *
 * <p>Le dipendenze sono dichiarate in {@link ModuleId}: nessun modulo attuale ha
 * dipendenze obbligatorie; {@code kits} ha una dipendenza opzionale da {@code economy}
 * e si adatta quando l'economia è disattivata.</p>
 */
public final class ModuleManager {
    private static final Map<ModuleId, Boolean> enabled = new EnumMap<>(ModuleId.class);
    private static volatile Path modulesPath;

    static {
        for (ModuleId module : ModuleId.values()) {
            enabled.put(module, Boolean.TRUE);
        }
    }

    private ModuleManager() {}

    // ------------------------------------------------------------------
    // Inizializzazione e reload
    // ------------------------------------------------------------------

    /**
     * Da chiamare una sola volta all'avvio (dentro {@code ConfigManager.initialize()}):
     * crea/legge {@code serverwelcome-modules.toml}. In caso di errore di lettura usa
     * tutti i moduli attivi in memoria senza modificare il file.
     */
    public static synchronized void initialize() {
        ensurePath();
        DiskLoad load = loadFromDisk();
        if (!load.ok()) {
            ServerWelcomeMod.LOGGER.error(
                    "Impossibile leggere {}: uso tutti i moduli attivi in memoria (il file non viene modificato). Causa: {}",
                    modulesPath, load.error());
            return;
        }
        applyLoad(load, "caricati");
    }

    /**
     * Rilegge il file dei moduli (usato da {@code /utils reload}). In caso di errore
     * mantiene gli stati precedenti. Restituisce gli avvisi/errori da mostrare in console.
     */
    public static synchronized List<String> reloadFromDisk() {
        ensurePath();
        DiskLoad load = loadFromDisk();
        if (!load.ok()) {
            ServerWelcomeMod.LOGGER.error("Reload moduli fallita ({}): mantengo i moduli precedenti ({}/{} attivi). Causa: {}",
                    modulesPath, countEnabled(), ModuleId.values().length, load.error());
            return List.of("moduli: " + load.error());
        }
        applyLoad(load, "ricaricati");
        return load.warnings();
    }

    private static void ensurePath() {
        if (modulesPath == null) {
            modulesPath = ServerContext.configDir().resolve(ModulesConfig.FILE_NAME);
        }
    }

    private static void applyLoad(DiskLoad load, String action) {
        enabled.putAll(load.states());
        if (load.created()) {
            ServerWelcomeMod.LOGGER.info("Creato file moduli predefinito: {}", modulesPath);
        }
        for (String warning : load.warnings()) {
            ServerWelcomeMod.LOGGER.warn("[{}] {}", ModulesConfig.FILE_NAME, warning);
        }
        ServerWelcomeMod.LOGGER.info("Moduli {} ({}/{} attivi): {}", action, countEnabled(),
                ModuleId.values().length, enabledList());
    }

    private record DiskLoad(Map<ModuleId, Boolean> states, boolean created, List<String> warnings, String error) {
        boolean ok() {
            return error == null;
        }
    }

    private static DiskLoad loadFromDisk() {
        try {
            ModulesConfig.LoadResult result = ModulesConfig.loadOrCreate(modulesPath);
            return new DiskLoad(result.states(), result.created(), result.warnings(), null);
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.debug("Dettaglio errore lettura {}: {}", modulesPath, e.toString());
            return new DiskLoad(Map.of(), false, List.of(), compactMessage(e));
        }
    }

    // ------------------------------------------------------------------
    // Stato dei moduli
    // ------------------------------------------------------------------

    /**
     * {@code true} se il modulo è attivo nello stato salvato (senza considerare il
     * modulo principale né la config legacy). Per i sottomoduli usare {@link #isEnabled}.
     */
    public static boolean isStoredEnabled(ModuleId module) {
        return module != null && Boolean.TRUE.equals(enabled.get(module));
    }

    /**
     * {@code true} se il modulo è attivo: stato salvato attivo e, per un sottomodulo,
     * anche il modulo principale attivo. Base per l'albero comandi.
     */
    public static boolean isEnabled(ModuleId module) {
        if (!isStoredEnabled(module)) {
            return false;
        }
        ModuleId parent = module.parent();
        return parent == null || isEnabled(parent);
    }

    /**
     * {@code true} se la funzione del modulo è operativa: modulo attivo e, per i moduli
     * che hanno un flag {@code enabled} in {@code serverwelcome-common.toml}, anche quel
     * flag attivo. {@code KITS} non ha un flag legacy: dipende solo dal modulo.
     * {@code CLEARLAG} usa {@code enabled} del proprio file
     * {@code serverwelcome-clearlag.toml} (pulizia automatica on/off).
     * {@code TELEPORTATION} usa {@code teleportation.enabled}; i sottomoduli sommano
     * anche il proprio {@code enabled} (es. {@code teleportation.homes.enabled}).
     */
    public static boolean isActive(ModuleId module) {
        if (!isEnabled(module)) {
            return false;
        }
        if (module == ModuleId.CLEARLAG) {
            return ClearLagManager.isEnabled();
        }
        if (module == ModuleId.KITS || module == ModuleId.SHORT_COMMANDS || module == ModuleId.SPAWN
                || module == ModuleId.LOGIN || module == ModuleId.CUSTOMHEADS) {
            return true;
        }
        if (!ServerWelcomeConfig.SPEC.isLoaded()) {
            return false;
        }
        return switch (module) {
            case WELCOME -> ServerWelcomeConfig.WELCOME_ENABLED.get();
            case PREFIX -> ServerWelcomeConfig.PREFIX_ENABLED.get();
            case PERMS -> ServerWelcomeConfig.PERMS_ENABLED.get();
            case INTERACTION -> ServerWelcomeConfig.INTERACTION_ENABLED.get();
            case ECONOMY -> ServerWelcomeConfig.ECONOMY_ENABLED.get();
            case KITS -> true;
            case TELEPORTATION -> ServerWelcomeConfig.TELEPORTATION_ENABLED.get();
            case HOMES -> ServerWelcomeConfig.TELEPORTATION_ENABLED.get()
                    && ServerWelcomeConfig.HOMES_ENABLED.get();
            case WARPS -> ServerWelcomeConfig.TELEPORTATION_ENABLED.get()
                    && ServerWelcomeConfig.WARPS_ENABLED.get();
            case TPA -> ServerWelcomeConfig.TELEPORTATION_ENABLED.get()
                    && ServerWelcomeConfig.TPA_ENABLED.get();
            case PLAYER -> ServerWelcomeConfig.PLAYER_ENABLED.get();
            case BROADCAST -> ServerWelcomeConfig.BROADCAST_ENABLED.get();
            case SHORT_COMMANDS -> true;
            case SPAWN -> true;
            case CLEARLAG -> true;
            case LOGIN -> true;
            case CUSTOMHEADS -> true;
        };
    }

    public static int countEnabled() {
        int count = 0;
        for (ModuleId module : ModuleId.values()) {
            if (isEnabled(module)) {
                count++;
            }
        }
        return count;
    }

    public static List<ModuleId> enabledIds() {
        List<ModuleId> ids = new ArrayList<>();
        for (ModuleId module : ModuleId.values()) {
            if (isEnabled(module)) {
                ids.add(module);
            }
        }
        return List.copyOf(ids);
    }

    private static String enabledList() {
        List<ModuleId> ids = enabledIds();
        if (ids.isEmpty()) {
            return "nessuno";
        }
        return String.join(", ", ids.stream().map(ModuleId::id).toList());
    }

    /** {@code true} se il file dei moduli è stato inizializzato. */
    public static boolean isInitialized() {
        return modulesPath != null;
    }

    // ------------------------------------------------------------------
    // Attivazione / disattivazione (persistita)
    // ------------------------------------------------------------------

    public enum ToggleStatus {
        OK,
        ALREADY,
        MISSING_DEPENDENCY,
        REQUIRED_BY,
        SAVE_FAILED
    }

    public record ToggleResult(ToggleStatus status, ModuleId module, List<ModuleId> related) {
        public boolean changed() {
            return status == ToggleStatus.OK;
        }
    }

    /** Attiva il modulo (controlla le dipendenze obbligatorie) e salva il file. */
    public static synchronized ToggleResult enable(ModuleId module) {
        if (module == null) {
            return new ToggleResult(ToggleStatus.SAVE_FAILED, null, List.of());
        }
        if (isEnabled(module)) {
            return new ToggleResult(ToggleStatus.ALREADY, module, List.of());
        }
        List<ModuleId> missing = new ArrayList<>();
        ModuleId parent = module.parent();
        if (parent != null && !isEnabled(parent)) {
            missing.add(parent);
        }
        for (ModuleId dependency : module.hardDependencies()) {
            if (!isEnabled(dependency)) {
                missing.add(dependency);
            }
        }
        if (!missing.isEmpty()) {
            return new ToggleResult(ToggleStatus.MISSING_DEPENDENCY, module, List.copyOf(missing));
        }
        Map<ModuleId, Boolean> next = snapshot();
        next.put(module, true);
        if (!write(next)) {
            return new ToggleResult(ToggleStatus.SAVE_FAILED, module, List.of());
        }
        enabled.put(module, true);
        ServerWelcomeMod.LOGGER.info("Modulo '{}' attivato ({}/{} attivi)", module.id(), countEnabled(),
                ModuleId.values().length);
        return new ToggleResult(ToggleStatus.OK, module, List.of());
    }

    /** Disattiva il modulo (rifiuta se un altro modulo attivo lo richiede) e salva il file. */
    public static synchronized ToggleResult disable(ModuleId module) {
        if (module == null) {
            return new ToggleResult(ToggleStatus.SAVE_FAILED, null, List.of());
        }
        // Per i sottomoduli guardo lo stato salvato: posso disattivarli anche se il modulo
        // principale è già spento (lo stato resterà off alla riattivazione del padre).
        if (!isStoredEnabled(module)) {
            return new ToggleResult(ToggleStatus.ALREADY, module, List.of());
        }
        List<ModuleId> dependents = new ArrayList<>();
        for (ModuleId other : ModuleId.values()) {
            if (other != module && isEnabled(other) && other.hardDependencies().contains(module)) {
                dependents.add(other);
            }
        }
        if (!dependents.isEmpty()) {
            return new ToggleResult(ToggleStatus.REQUIRED_BY, module, List.copyOf(dependents));
        }
        Map<ModuleId, Boolean> next = snapshot();
        next.put(module, false);
        if (!write(next)) {
            return new ToggleResult(ToggleStatus.SAVE_FAILED, module, List.of());
        }
        enabled.put(module, false);
        ServerWelcomeMod.LOGGER.info("Modulo '{}' disattivato ({}/{} attivi)", module.id(), countEnabled(),
                ModuleId.values().length);
        return new ToggleResult(ToggleStatus.OK, module, List.of());
    }

    private static Map<ModuleId, Boolean> snapshot() {
        Map<ModuleId, Boolean> copy = new EnumMap<>(ModuleId.class);
        copy.putAll(enabled);
        return copy;
    }

    private static boolean write(Map<ModuleId, Boolean> states) {
        if (modulesPath == null) {
            // Percorso non ancora inizializzato (es. chiamata prima dell'avvio): lo imposto ora.
            ensurePath();
        }
        try {
            ModulesConfig.save(modulesPath, states);
            return true;
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.error("Salvataggio di {} fallito: {}", modulesPath, compactMessage(e));
            return false;
        }
    }

    private static String compactMessage(Throwable e) {
        String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        return message.replace('\r', ' ').replace('\n', ' ').replaceAll(" {2,}", " ").trim();
    }
}
