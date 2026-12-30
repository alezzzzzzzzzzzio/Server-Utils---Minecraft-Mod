package com.serverwelcome.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.serverwelcome.module.ModuleId;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * File dei moduli ({@code config/serverwelcome-modules.toml}).
 *
 * <p>Schema: tabella {@code [modules]} con una chiave booleana per ogni
 * {@link ModuleId} ({@code welcome}, {@code prefix}, {@code perms},
 * {@code interaction}, {@code economy}, {@code kits}). Il file viene creato con tutti
 * i moduli attivi se assente e riscritto da {@link com.serverwelcome.module.ModuleManager}
 * a ogni modifica da comando (gli stati restano persistenti dopo i riavvii).</p>
 *
 * <p>Un modulo mancante o con valore non booleano viene trattato come attivo con un
 * avviso; una chiave sconosciuta viene ignorata con un avviso. In caso di errore di
 * lettura il file non viene modificato e il gestore mantiene lo stato precedente.</p>
 */
public final class ModulesConfig {
    public static final String FILE_NAME = "serverwelcome-modules.toml";
    private static final String TABLE = "modules";

    private static final String HEADER = """
            # Moduli di Server Utils.
            # Ogni modulo attiva o disattiva una funzione completa senza perdere configurazione o dati salvati.
            # Modificabili da comando: /utils module list | enable <modulo> | disable <modulo>
            # I valori in serverwelcome-common.toml restano invariati quando un modulo viene disattivato:
            # riattivando il modulo la funzione riparte con le stesse impostazioni.
            # Se un modulo dipende da un altro (es. kits dipende da economy per i kit a pagamento),
            # disattivare la dipendenza non causa errori: le funzioni collegate si disattivano da sole
            # e si riattivano quando la dipendenza torna attiva.
            """;

    private static final Map<ModuleId, String> DESCRIPTIONS = new EnumMap<>(ModuleId.class);

    static {
        DESCRIPTIONS.put(ModuleId.WELCOME, "Dialog di benvenuto al join (/utils welcome).");
        DESCRIPTIONS.put(ModuleId.PREFIX, "Prefisso del player in tab list/chat/nametag (/utils prefix).");
        DESCRIPTIONS.put(ModuleId.PERMS, "Assegnazione del gruppo interno al join e comandi gruppi (/utils group).");
        DESCRIPTIONS.put(ModuleId.INTERACTION, "Restrizioni di interazione in survival (/utils interaction).");
        DESCRIPTIONS.put(ModuleId.ECONOMY,
                "Economia: saldo, guadagni, /balance, /utils economy. Se disattivata, i kit a pagamento non sono acquistabili.");
        DESCRIPTIONS.put(ModuleId.KITS,
                "Kit: /serverkits e /utils kit. Senza economia restano attivi solo i kit gratuiti e i permanenti gia' sbloccati.");
        DESCRIPTIONS.put(ModuleId.TELEPORTATION,
                "Teleportazione: modulo principale con i sottomoduli homes, warps e tpa (disattivandolo si disattivano tutti).");
        DESCRIPTIONS.put(ModuleId.HOMES,
                "Case (/sethome, /home, /delhome, /homes). Sottomodulo di teleportation.");
        DESCRIPTIONS.put(ModuleId.WARPS,
                "Warp globali (/warp, /warps, /setwarp, /delwarp). Sottomodulo di teleportation.");
        DESCRIPTIONS.put(ModuleId.TPA,
                "Richieste di teletrasporto (/tpa, /tpaccept, /tpdeny, /tpcancel). Sottomodulo di teleportation.");
        DESCRIPTIONS.put(ModuleId.PLAYER,
                "Player Management: /feed, /heal, /fly, /god, /enderchest, /workbench, /hat, /ping, /playtime, /invsee, /trash, /repair e /utils player enable|disable.");
        DESCRIPTIONS.put(ModuleId.BROADCAST,
                "Messaggi automatici: messaggi a rotazione ogni intervallo in tutti i mondi o in quelli scelti, con suono di notifica opzionale (/utils broadcast).");
        DESCRIPTIONS.put(ModuleId.SHORT_COMMANDS,
                "ShortCommands: scorciatoie /day, /night, /creative, /survival, /adventure, /spectator [player] per i comandi admin piu' usati.");
        DESCRIPTIONS.put(ModuleId.SPAWN,
                "Spawn del server: /utils setspawn imposta lo spawn della world; con lo spawn impostato i player che entrano vengono portati li'.");
        DESCRIPTIONS.put(ModuleId.CLEARLAG,
                "ClearLag: pulizia periodica dei drop a terra per liberare RAM, con intervallo, avviso e messaggio personalizzabili ed esclusioni (/utils clearlag).");
        DESCRIPTIONS.put(ModuleId.LOGIN,
                "Login: autenticazione con password per server offline-mode (cracked), verifica premium con /premium e reset password da admin (/utils login).");
        DESCRIPTIONS.put(ModuleId.CUSTOMHEADS,
                "Custom Heads: menu /customheads con teste di player e texture personalizzate organizzate in categorie; gestione di teste e categorie con /utils heads.");
    }

    private ModulesConfig() {}

    public record LoadResult(Map<ModuleId, Boolean> states, boolean created, List<String> warnings) {}

    /** Stati predefiniti: tutti i moduli attivi. */
    public static Map<ModuleId, Boolean> defaults() {
        Map<ModuleId, Boolean> states = new EnumMap<>(ModuleId.class);
        for (ModuleId module : ModuleId.values()) {
            states.put(module, true);
        }
        return states;
    }

    /**
     * Carica gli stati dei moduli dal file, creandolo con tutti i moduli attivi se non esiste.
     *
     * @throws IOException se il file non è leggibile/scrivibile
     * @throws com.electronwill.nightconfig.core.io.ParsingException se il TOML non è valido
     */
    public static LoadResult loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            Map<ModuleId, Boolean> defaults = defaults();
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.writeString(file, render(defaults), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            return new LoadResult(defaults, true, List.of());
        }

        CommentedConfig root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = new TomlParser().parse(reader);
        }

        List<String> warnings = new ArrayList<>();
        Map<ModuleId, Boolean> states = defaults();
        Object rawModules = root == null ? null : root.get(TABLE);
        if (rawModules == null) {
            warnings.add("sezione [modules] mancante: tutti i moduli restano attivi");
            return new LoadResult(states, false, List.copyOf(warnings));
        }
        if (!(rawModules instanceof UnmodifiableConfig table)) {
            warnings.add("[modules] non e' una tabella: tutti i moduli restano attivi");
            return new LoadResult(states, false, List.copyOf(warnings));
        }

        boolean missingKeys = false;
        for (ModuleId module : ModuleId.values()) {
            Object raw = table.get(module.id());
            if (raw == null) {
                warnings.add("modulo '" + module.id() + "' mancante in [modules]: aggiunto con true");
                missingKeys = true;
            } else if (raw instanceof Boolean value) {
                states.put(module, value);
            } else {
                warnings.add("modulo '" + module.id() + "': atteso true/false, uso true");
                missingKeys = true;
            }
        }
        for (UnmodifiableConfig.Entry entry : table.entrySet()) {
            String key = entry.getKey();
            if (ModuleId.byId(key).isEmpty()) {
                warnings.add("chiave sconosciuta in [modules]: '" + key + "' ignorata");
            }
        }
        if (missingKeys) {
            // Migrazione automatica: aggiunge al file i moduli nuovi (es. teleportation/homes/warps/tpa)
            // e corregge i valori non booleani, preservando gli stati gia' configurati.
            try {
                Files.writeString(file, render(states), StandardCharsets.UTF_8);
            } catch (IOException e) {
                warnings.add("impossibile aggiornare il file con i nuovi moduli: " + e.getMessage());
            }
        }
        return new LoadResult(states, false, List.copyOf(warnings));
    }

    /** Riscrive il file dei moduli con gli stati indicati (commenti per ogni modulo). */
    public static void save(Path file, Map<ModuleId, Boolean> states) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, render(states), StandardCharsets.UTF_8);
    }

    private static String render(Map<ModuleId, Boolean> states) {
        StringBuilder sb = new StringBuilder(HEADER).append('\n').append('[').append(TABLE).append("]\n");
        for (ModuleId module : ModuleId.values()) {
            sb.append("    # ").append(DESCRIPTIONS.get(module)).append('\n');
            sb.append("    ").append(module.id()).append(" = ")
                    .append(Boolean.TRUE.equals(states.get(module))).append('\n');
        }
        return sb.toString();
    }
}
