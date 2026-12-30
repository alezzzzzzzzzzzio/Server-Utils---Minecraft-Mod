package com.serverwelcome.module;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Identificativi dei moduli di Server Utils.
 *
 * <p>Ogni funzione principale della mod è un modulo indipendente, attivabile e
 * disattivabile da comando ({@code /utils module enable|disable <id>}) e salvato in
 * {@code config/serverwelcome-modules.toml}. Per aggiungere un nuovo modulo basta
 * aggiungere una costante qui (con eventuali dipendenze) e usare
 * {@link ModuleManager#isEnabled(ModuleId)} / {@link ModuleManager#isActive(ModuleId)}
 * nei punti della funzione: il file di configurazione, i comandi e {@code /utils info}
 * lo includono automaticamente.</p>
 *
 * <p><b>Gerarchia</b> ({@link #parent()}): {@code teleportation} è il modulo principale
 * che contiene i sottomoduli indipendenti {@code homes}, {@code warps} e {@code tpa}.
 * Disattivare {@code teleportation} disattiva tutti i sottomoduli (senza perdere il loro
 * stato, che torna attivo riattivandolo); disattivare un sottomodulo non tocca gli altri.
 * Un sottomodulo non può essere attivato mentre il modulo principale è disattivato.</p>
 *
 * <p><b>Dipendenze</b>:</p>
 * <ul>
 *   <li><b>obbligatorie</b> ({@link #hardDependencies()}): il modulo può essere attivato
 *       solo se sono attive; non può essere disattivato un modulo richiesto da un altro
 *       modulo attivo. Tra i moduli attuali non ce ne sono: ognuno resta indipendente
 *       (la gerarchia padre/sottomodulo è gestita a parte).</li>
 *   <li><b>opzionali</b> ({@link #softDependencies()}): il modulo funziona anche se la
 *       dipendenza è disattivata, ma adatta le proprie funzioni. {@code kits},
 *       {@code homes}, {@code warps} e {@code tpa} dipendono in modo opzionale da
 *       {@code economy}: senza economia restano attive le funzioni gratuite o già
 *       sbloccate, mentre acquisti e costi a pagamento si disattivano automaticamente
 *       e si riattivano quando l'economia torna attiva.</li>
 * </ul>
 */
public enum ModuleId {
    WELCOME("welcome"),
    PREFIX("prefix"),
    PERMS("perms"),
    INTERACTION("interaction"),
    ECONOMY("economy"),
    KITS("kits"),
    TELEPORTATION("teleportation"),
    HOMES("homes"),
    WARPS("warps"),
    TPA("tpa"),
    PLAYER("player"),
    BROADCAST("broadcast"),
    SHORT_COMMANDS("shortcommands"),
    SPAWN("spawn"),
    CLEARLAG("clearlag"),
    LOGIN("login"),
    CUSTOMHEADS("customheads");

    private final String id;

    ModuleId(String id) {
        this.id = id;
    }

    /** Identificativo usato in config, comandi e messaggi (es. {@code economy}). */
    public String id() {
        return id;
    }

    /** Converte un id testuale (case-insensitive) nel modulo corrispondente. */
    public static Optional<ModuleId> byId(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (ModuleId module : values()) {
            if (module.id.equals(normalized)) {
                return Optional.of(module);
            }
        }
        return Optional.empty();
    }

    /**
     * Modulo principale di questo modulo (es. {@code homes} → {@code teleportation}),
     * {@code null} per i moduli di primo livello.
     */
    public ModuleId parent() {
        return switch (this) {
            case HOMES, WARPS, TPA -> TELEPORTATION;
            default -> null;
        };
    }

    /** {@code true} se questo modulo è un sottomodulo di un altro modulo. */
    public boolean isSubmodule() {
        return parent() != null;
    }

    /** Sottomoduli diretti di questo modulo (vuoto se non ne ha). */
    public List<ModuleId> submodules() {
        List<ModuleId> children = new java.util.ArrayList<>();
        for (ModuleId module : values()) {
            if (module.parent() == this) {
                children.add(module);
            }
        }
        return List.copyOf(children);
    }

    /**
     * Dipendenze obbligatorie: il modulo può essere attivato solo se tutti questi moduli
     * sono attivi e nessuno di essi può essere disattivato mentre questo modulo è attivo.
     */
    public List<ModuleId> hardDependencies() {
        return List.of();
    }

    /**
     * Dipendenze opzionali: il modulo si adatta quando la dipendenza è disattivata,
     * senza errori e senza perdere dati.
     */
    public List<ModuleId> softDependencies() {
        return switch (this) {
            case KITS, HOMES, WARPS, TPA -> List.of(ECONOMY);
            default -> List.of();
        };
    }
}
