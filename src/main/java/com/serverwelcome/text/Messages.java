package com.serverwelcome.text;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Messaggi integrati della mod (risposte dei comandi) in italiano e inglese.
 *
 * <p>{@link #tr(Lang, String, Object...)} sceglie la traduzione in base alla lingua del
 * destinatario e applica i segnaposto {@code %s} con {@link String#format}. I log del
 * server non passano da qui e restano in italiano.</p>
 */
public final class Messages {
    private static final Map<String, String[]> TABLE = new HashMap<>();

    private Messages() {}

    /** Traduce {@code key} nella lingua richiesta e applica gli argomenti ({@code %s}). */
    public static String tr(Lang lang, String key, Object... args) {
        String[] pair = TABLE.get(key);
        String template = pair == null ? key : pair[lang == Lang.EN ? 1 : 0];
        if (args == null || args.length == 0) {
            return template;
        }
        return String.format(lang == Lang.EN ? Locale.ROOT : Locale.ITALIAN, template, args);
    }

    private static void put(String key, String it, String en) {
        TABLE.put(key, new String[] {it, en});
    }

    static {
        // Comuni
        put("common.yes", "sì", "yes");
        put("common.none", "nessuno", "none");
        put("warnings.inConsole", "%s avvisi in console.", "%s warning(s) in console.");

        // reload
        put("reload.failed", "Reload fallita: %s (gruppi precedenti mantenuti, dettagli in console).",
                "Reload failed: %s (previous groups kept, details in console).");
        put("reload.ok.group", "Configurazione ricaricata: 1 gruppo (%s); debug=%s.",
                "Configuration reloaded: 1 group (%s); debug=%s.");
        put("reload.ok.groups", "Configurazione ricaricata: %s gruppi (%s); debug=%s.",
                "Configuration reloaded: %s groups (%s); debug=%s.");

        // group get
        put("group.get.none", "Gruppo interno di %s: nessuno (inizializzato: %s).",
                "Internal group of %s: none (initialized: %s).");
        put("group.get.unknown",
                "Gruppo interno di %s: %s (non definito in serverwelcome-groups.toml; nessun permesso) [inizializzato: %s].",
                "Internal group of %s: %s (not defined in serverwelcome-groups.toml; no permissions) [initialized: %s].");
        put("group.get.found", "Gruppo interno di %s: %s (%s) [inizializzato: %s].",
                "Internal group of %s: %s (%s) [initialized: %s].");
        put("group.get.perms", "Permessi (%s): %s", "Permissions (%s): %s");

        // group set
        put("group.set.unknown", "Gruppo '%s' inesistente. Gruppi disponibili: %s.",
                "Group '%s' does not exist. Available groups: %s.");
        put("group.set.same", "Gruppo interno di %s era già '%s' (%s).",
                "Internal group of %s was already '%s' (%s).");
        put("group.set.changed", "Gruppo interno di %s cambiato: %s -> %s (%s).",
                "Internal group of %s changed: %s -> %s (%s).");

        // group displayname
        put("group.displayname.empty", "Il nome visualizzato non può essere vuoto.",
                "The display name cannot be empty.");
        put("group.displayname.toolong", "Il nome visualizzato è troppo lungo (massimo %s caratteri).",
                "The display name is too long (maximum %s characters).");
        put("group.displayname.failed", "Modifica del nome visualizzato fallita: %s.",
                "Display name change failed: %s.");
        put("group.displayname.same", "Il gruppo '%s' ha già nome visualizzato '%s'.",
                "Group '%s' already has display name '%s'.");
        put("group.displayname.changed",
                "Nome visualizzato del gruppo '%s' cambiato: '%s' -> '%s'. Prefisso aggiornato per i player online.",
                "Display name of group '%s' changed: '%s' -> '%s'. Prefix updated for online players.");

        // welcome
        put("welcome.sent", "Dialog di benvenuto inviato a %s.", "Welcome dialog sent to %s.");
        put("welcome.sent.manual", "Dialog di benvenuto inviato a %s (welcome.enabled=false: invio manuale).",
                "Welcome dialog sent to %s (welcome.enabled=false: manual send).");
        put("welcome.failed",
                "Invio del dialog di benvenuto a %s fallito (dettagli in console; welcome.fallbackToChat=false).",
                "Sending the welcome dialog to %s failed (details in console; welcome.fallbackToChat=false).");

        // prefix set / clear
        put("prefix.set.disabled", "Gli override del prefisso sono disabilitati (prefix.customOverridesEnabled=false).",
                "Prefix overrides are disabled (prefix.customOverridesEnabled=false).");
        put("prefix.set.empty",
                "Il prefisso non può essere vuoto: usa /serverwelcome prefix clear %s per rimuovere l'override.",
                "The prefix cannot be empty: use /serverwelcome prefix clear %s to remove the override.");
        put("prefix.set.ok", "Prefisso personalizzato di %s impostato: ", "Custom prefix of %s set: ");
        put("prefix.set.source", " (testo: '%s')", " (text: '%s')");
        put("prefix.set.notApplied", " [prefix.enabled=false: non applicato]", " [prefix.enabled=false: not applied]");
        put("prefix.clear.none", "%s non aveva un prefisso personalizzato.", "%s had no custom prefix.");
        put("prefix.clear.ok", "Prefisso personale di %s rimosso; formato predefinito: ",
                "Custom prefix of %s removed; default format: ");

        // interaction list
        put("interaction.list.header",
                "Restrizioni interazione: enabled=%s, survivalOnly=%s, blockAdventure=%s, "
                        + "preventBreakingBlockedBlocks=%s, preventAttackingBlockedEntities=%s.",
                "Interaction restrictions: enabled=%s, survivalOnly=%s, blockAdventure=%s, "
                        + "preventBreakingBlockedBlocks=%s, preventAttackingBlockedEntities=%s.");
        put("interaction.list.blocks", "Blocchi bloccati (%s): %s", "Blocked blocks (%s): %s");
        put("interaction.list.entities", "Entità bloccate (%s): %s", "Blocked entities (%s): %s");
        put("interaction.list.message", "Messaggio: '%s' (actionBar=%s).", "Message: '%s' (actionBar=%s).");

        // interaction add
        put("interaction.add.invalid.block",
                "Valore non valido: usa un ID (es. minecraft:barrel), un tag (#minecraft:beds) o una wildcard (*_bed).",
                "Invalid value: use an ID (e.g. minecraft:barrel), a tag (#minecraft:beds) or a wildcard (*_bed).");
        put("interaction.add.invalid.entity",
                "Valore non valido: usa un ID (es. minecraft:item_frame) o una wildcard (*_frame).",
                "Invalid value: use an ID (e.g. minecraft:item_frame) or a wildcard (*_frame).");
        put("interaction.add.unknown.block", "Blocco/tag sconosciuto: '%s' (non presente nei registri del server).",
                "Unknown block/tag: '%s' (not present in the server registries).");
        put("interaction.add.unknown.entity", "Entità sconosciuta: '%s' (non presente nei registri del server).",
                "Unknown entity: '%s' (not present in the server registries).");
        put("interaction.add.already.block", "Blocco già bloccato: '%s'.", "Block already blocked: '%s'.");
        put("interaction.add.already.entity", "Entità già bloccata: '%s'.", "Entity already blocked: '%s'.");
        put("interaction.add.ok.block", "Blocco bloccato aggiunto: '%s'. Lista (%s): %s.",
                "Block added to blocked blocks: '%s'. List (%s): %s.");
        put("interaction.add.ok.entity", "Entità bloccata aggiunta: '%s'. Lista (%s): %s.",
                "Entity added to blocked entities: '%s'. List (%s): %s.");

        // interaction remove
        put("interaction.remove.missing.block", "Blocco non presente tra quelli bloccati: '%s'. Lista (%s): %s.",
                "Block not in the blocked list: '%s'. List (%s): %s.");
        put("interaction.remove.missing.entity",
                "Entità non presente tra quelle bloccate: '%s'. Lista (%s): %s.",
                "Entity not in the blocked list: '%s'. List (%s): %s.");
        put("interaction.remove.ok.block", "Blocco rimosso dai bloccati: '%s'. Lista (%s): %s.",
                "Block removed from blocked blocks: '%s'. List (%s): %s.");
        put("interaction.remove.ok.entity", "Entità rimossa dalle bloccate: '%s'. Lista (%s): %s.",
                "Entity removed from blocked entities: '%s'. List (%s): %s.");

        // balance (/balance)
        put("balance.self", "Il tuo saldo: %s", "Your balance: %s");
        put("balance.other", "Saldo di %s: %s", "Balance of %s: %s");
        put("balance.console",
                "Solo un player può usare /balance senza argomenti (per un altro player: /balance <player>).",
                "Only a player can use /balance without arguments (for another player: /balance <player>).");

        // economy (admin)
        put("economy.list.header",
                "Economia: enabled=%s, simbolo='%s', saldo iniziale=%s, intervallo gioco=%ss, "
                        + "ricompensa gioco=%s, kill mob=%s, kill player=%s.",
                "Economy: enabled=%s, symbol='%s', starting balance=%s, playtime interval=%ss, "
                        + "playtime reward=%s, mob kill=%s, player kill=%s.");
        put("economy.set.interval",
                "Intervallo della ricompensa per il tempo giocato impostato: %s secondi (0 = disattivata).",
                "Playtime reward interval set: %s seconds (0 = disabled).");
        put("economy.set.playreward", "Ricompensa per il tempo giocato impostata: %s ogni %s secondi.",
                "Playtime reward set: %s every %s seconds.");
        put("economy.set.mobreward", "Ricompensa per kill di mob impostata: %s.", "Mob kill reward set: %s.");
        put("economy.set.playerreward", "Ricompensa per kill di player impostata: %s.",
                "Player kill reward set: %s.");
        put("economy.give", "Accreditati %s a %s (nuovo saldo: %s).", "Gave %s to %s (new balance: %s).");
        put("economy.take", "Rimossi %s a %s (nuovo saldo: %s).", "Took %s from %s (new balance: %s).");
        put("economy.take.insufficient", "Saldo insufficiente: %s ha %s, non può essere ridotto di %s.",
                "Insufficient balance: %s has %s, cannot take %s.");
        put("economy.set", "Saldo di %s impostato: %s (prima: %s).", "Balance of %s set: %s (was %s).");

        // Notifiche private dei guadagni (solo al player che guadagna)
        put("economy.notify.playtime", "Hai guadagnato +%s per il tempo giocato. Saldo: %s.",
                "You earned +%s for playtime. Balance: %s.");
        put("economy.notify.mob", "Hai guadagnato +%s per aver ucciso %s. Saldo: %s.",
                "You earned +%s for killing %s. Balance: %s.");
        put("economy.notify.player", "Hai guadagnato +%s per aver ucciso il player %s. Saldo: %s.",
                "You earned +%s for killing player %s. Balance: %s.");
        put("economy.notify.give", "Hai ricevuto %s. Saldo: %s.", "You received %s. Balance: %s.");
    }
}
