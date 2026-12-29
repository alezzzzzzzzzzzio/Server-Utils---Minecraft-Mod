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
 * <p><b>Dipendenze</b>:</p>
 * <ul>
 *   <li><b>obbligatorie</b> ({@link #hardDependencies()}): il modulo può essere attivato
 *       solo se sono attive; non può essere disattivato un modulo richiesto da un altro
 *       modulo attivo. Tra i moduli attuali non ce ne sono: ognuno resta indipendente.</li>
 *   <li><b>opzionali</b> ({@link #softDependencies()}): il modulo funziona anche se la
 *       dipendenza è disattivata, ma adatta le proprie funzioni. {@code kits} dipende in
 *       modo opzionale da {@code economy}: senza economia restano disponibili i kit
 *       gratuiti e i permanenti già sbloccati, mentre acquisti e prezzi si disattivano
 *       automaticamente e si riattivano quando l'economia torna attiva.</li>
 * </ul>
 */
public enum ModuleId {
    WELCOME("welcome"),
    PREFIX("prefix"),
    PERMS("perms"),
    INTERACTION("interaction"),
    ECONOMY("economy"),
    KITS("kits");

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
            case KITS -> List.of(ECONOMY);
            default -> List.of();
        };
    }
}
