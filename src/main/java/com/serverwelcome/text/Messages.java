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
                "Il prefisso non può essere vuoto: usa /utils prefix clear %s per rimuovere l'override.",
                "The prefix cannot be empty: use /utils prefix clear %s to remove the override.");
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

        // Kit: negozio GUI
        put("kit.shop.title", "Negozio Kit", "Kit Shop");
        put("kit.shop.balance", "Saldo: %s", "Balance: %s");
        put("kit.shop.hint", "Clicca un kit per acquistarlo o riscattarlo", "Click a kit to buy or claim it");
        put("kit.icon.free", "Gratis", "Free");
        put("kit.icon.price", "Prezzo: %s", "Price: %s");
        put("kit.icon.unlocked", "Sbloccato", "Unlocked");
        put("kit.icon.locked", "Non sbloccato", "Locked");
        put("kit.icon.single", "Acquisto singolo: ricevi il kit 1 volta", "Single purchase: get the kit once");
        put("kit.icon.clickClaim", "Clicca per riscattare", "Click to claim");
        put("kit.icon.clickBuyPermanent", "Clicca per sbloccarlo per sempre", "Click to unlock permanently");
        put("kit.icon.clickBuySingle", "Clicca per acquistare (1 volta)", "Click to buy (once)");
        put("kit.icon.items", "%s oggetti", "%s items");

        // Kit: riscatto e acquisto (messaggi al player)
        put("kit.claimed", "Hai riscattato il kit %s.", "You claimed the kit %s.");
        put("kit.insufficient", "Saldo insufficiente: il kit %s costa %s, hai %s.",
                "Insufficient balance: the kit %s costs %s, you have %s.");
        put("kit.purchased.permanent",
                "Hai sbloccato il kit %s per %s e ricevuto gli oggetti. Saldo: %s.",
                "You unlocked the kit %s for %s and received the items. Balance: %s.");
        put("kit.purchased.single",
                "Hai acquistato il kit %s per %s e ricevuto gli oggetti. Saldo: %s. "
                        + "Per riceverlo di nuovo, acquistalo di nuovo.",
                "You bought the kit %s for %s and received the items. Balance: %s. "
                        + "To get it again, buy it again.");
        put("kit.claim.locked",
                "Il kit %s non è sbloccato: acquistalo dal negozio (/serverkits) o con /serverkits buy %s.",
                "The kit %s is locked: buy it from the shop (/serverkits) or with /serverkits buy %s.");
        put("kit.claim.singleOnly",
                "Il kit %s è a acquisto singolo: acquistalo dal negozio (/serverkits) o con /serverkits buy %s "
                        + "(ogni acquisto lo consegna una volta).",
                "The kit %s is a single-purchase kit: buy it from the shop (/serverkits) or with /serverkits buy %s "
                        + "(each purchase delivers it once).");

        // Kit: elenco pubblico
        put("kit.list.header", "Kit disponibili (%s):", "Available kits (%s):");
        put("kit.list.empty", "Nessun kit disponibile.", "No kits available.");
        put("kit.list.entry.free", "- %s [%s]: gratis, %s oggetti.", "- %s [%s]: free, %s items.");
        put("kit.list.entry.permanent", "- %s [%s]: %s, sblocco permanente (%s), %s oggetti.",
                "- %s [%s]: %s, permanent unlock (%s), %s items.");
        put("kit.list.entry.single", "- %s [%s]: %s, acquisto singolo, %s oggetti.",
                "- %s [%s]: %s, single purchase, %s items.");
        put("kit.list.status.owned", "sbloccato", "unlocked");
        put("kit.list.status.locked", "non sbloccato", "locked");

        // Kit: tipi ed errori
        put("kit.type.free", "gratis", "free");
        put("kit.type.permanent", "sblocco permanente", "permanent unlock");
        put("kit.type.single", "acquisto singolo", "single purchase");
        put("kit.err.notFound", "Kit '%s' inesistente.", "Kit '%s' does not exist.");
        put("kit.err.invalidId",
                "ID kit non valido: usa solo lettere minuscole, numeri, '_' e '-' (max 32 caratteri).",
                "Invalid kit ID: use only lowercase letters, digits, '_' and '-' (max 32 characters).");
        put("kit.err.alreadyExists", "Esiste già un kit con ID '%s'.", "A kit with ID '%s' already exists.");
        put("kit.err.emptyInventory", "La tua inventario è vuoto: nessun oggetto da salvare nel kit.",
                "Your inventory is empty: no items to save in the kit.");
        put("kit.err.invalidPrice", "Prezzo non valido: per i kit a pagamento deve essere maggiore di 0.",
                "Invalid price: paid kits must have a price greater than 0.");
        put("kit.err.invalidName", "Il nome visualizzato non può essere vuoto (max 64 caratteri).",
                "The display name cannot be empty (max 64 characters).");
        put("kit.err.save", "Salvataggio di serverwelcome-kits.toml fallito (dettagli in console).",
                "Saving serverwelcome-kits.toml failed (details in console).");
        put("kit.err.playerOnly",
                "Questo comando richiede un player (gli oggetti del kit vengono letti dalla tua inventario).",
                "This command requires a player (the kit items are read from your inventory).");
        put("kit.actions.playerOnly", "Solo un player può usare questo comando.",
                "Only a player can use this command.");
        put("kit.moduleDisabled", "Il modulo Kit è disattivato.",
                "The Kits module is disabled.");
        put("kit.pay.economyDisabled",
                "Il modulo Economia è disattivato: i kit a pagamento non sono disponibili al momento.",
                "The Economy module is disabled: paid kits are currently unavailable.");
        put("kit.shop.economyDisabled", "Economia disattivata", "Economy disabled");
        put("kit.shop.economyDisabledHint", "I kit a pagamento non sono disponibili.",
                "Paid kits are unavailable.");
        put("kit.icon.unavailable", "Non disponibile: economia disattivata",
                "Unavailable: economy disabled");
        put("kit.list.note.economyOff", "[economia disattivata]", "[economy disabled]");

        // Kit: comandi admin
        put("kit.admin.created",
                "Kit '%s' creato con %s oggetti (gratis). Per metterlo a pagamento: "
                        + "/utils kit set %s permanent|single <prezzo>.",
                "Kit '%s' created with %s items (free). To make it paid: "
                        + "/utils kit set %s permanent|single <price>.");
        put("kit.admin.replaced", "Kit '%s': oggetti aggiornati dalla tua inventario (%s oggetti).",
                "Kit '%s': items updated from your inventory (%s items).");
        put("kit.admin.deleted", "Kit '%s' eliminato.", "Kit '%s' deleted.");
        put("kit.admin.renamed", "Nome del kit '%s' impostato: '%s'.", "Kit '%s' display name set: '%s'.");
        put("kit.admin.set.free", "Kit '%s' ora è gratuito.", "Kit '%s' is now free.");
        put("kit.admin.set.permanent", "Kit '%s' ora è a sblocco permanente, prezzo %s.",
                "Kit '%s' is now a permanent unlock kit, price %s.");
        put("kit.admin.set.single", "Kit '%s' ora è a acquisto singolo, prezzo %s.",
                "Kit '%s' is now a single-purchase kit, price %s.");
        put("kit.admin.list.header", "Kit configurati (%s):", "Configured kits (%s):");
        put("kit.admin.list.entry.free", "- %s [%s]: %s, %s oggetti", "- %s [%s]: %s, %s items");
        put("kit.admin.list.entry", "- %s [%s]: %s, %s, %s oggetti", "- %s [%s]: %s, %s, %s items");
        put("kit.admin.give.source", "Kit '%s' consegnato a %s.", "Kit '%s' given to %s.");
        put("kit.admin.give.target", "Hai ricevuto il kit %s.", "You received the kit %s.");

        // Server Utils: /utils help e /utils info
        put("utils.help.header", "Server Utils v%s — comandi:", "Server Utils v%s — commands:");
        put("utils.help.public.header", "Comandi per tutti i player:", "Commands for all players:");
        put("utils.help.public.balance", "/balance [player] — mostra il tuo saldo (di un altro player: solo admin)",
                "/balance [player] — show your balance (another player's balance: admin only)");
        put("utils.help.public.kits", "/serverkits [shop|list|claim <kit>|buy <kit>] — negozio e riscatto kit",
                "/serverkits [shop|list|claim <kit>|buy <kit>] — kit shop and redemption");
        put("utils.help.admin.header", "Comandi admin (permesso serverwelcome.admin o OP level 2):",
                "Admin commands (serverwelcome.admin permission or OP level 2):");
        put("utils.help.admin.help", "/utils help — questo aiuto", "/utils help — this help");
        put("utils.help.admin.info", "/utils info — versione e stato della mod",
                "/utils info — mod version and status");
        put("utils.help.admin.reload", "/utils reload — ricarica gruppi e configurazione",
                "/utils reload — reload groups and configuration");
        put("utils.help.admin.welcome", "/utils welcome <player> — invia il dialog di benvenuto",
                "/utils welcome <player> — send the welcome dialog");
        put("utils.help.admin.prefix", "/utils prefix set <player> <testo...> | clear <player> — prefisso personalizzato",
                "/utils prefix set <player> <text...> | clear <player> — custom prefix");
        put("utils.help.admin.group",
                "/utils group get|set <player> ... | displayname <gruppo> <nome...> — gruppi e parola del prefisso",
                "/utils group get|set <player> ... | displayname <group> <name...> — groups and prefix word");
        put("utils.help.admin.interaction",
                "/utils interaction list | block|entity add|remove <valore> — blocchi/entità bloccati",
                "/utils interaction list | block|entity add|remove <value> — blocked blocks/entities");
        put("utils.help.admin.economy",
                "/utils economy list|interval|playreward|mobreward|playerreward|give|take|set ... — economia",
                "/utils economy list|interval|playreward|mobreward|playerreward|give|take|set ... — economy");
        put("utils.help.admin.kit", "/utils kit create|replace|delete|displayname|set|list|give ... — kit",
                "/utils kit create|replace|delete|displayname|set|list|give ... — kits");
        put("utils.help.admin.module", "/utils module list | enable|disable <modulo> — attiva/disattiva i moduli",
                "/utils module list | enable|disable <module> — enable/disable modules");
        put("utils.help.nonAdmin", "I comandi admin sono disponibili solo per gli amministratori.",
                "Admin commands are available to administrators only.");
        put("utils.help.aliases", "Alias del comando: /serverutils, /serverwelcome.",
                "Command aliases: /serverutils, /serverwelcome.");
        put("utils.info.title", "Server Utils v%s — mod server-side per Minecraft 1.21.11 (NeoForge %s)",
                "Server Utils v%s — server-side mod for Minecraft 1.21.11 (NeoForge %s)");
        put("utils.info.status", "Stato: %s (mod caricata: %s, config: %s, kit: %s)",
                "Status: %s (mod loaded: %s, config: %s, kits: %s)");
        put("utils.info.status.ok", "caricata correttamente", "loaded correctly");
        put("utils.info.status.problem", "attenzione: configurazione non caricata",
                "warning: configuration not loaded");
        put("utils.info.features",
                "Funzioni: benvenuto=%s, prefisso=%s (%s), gruppi=%s (%s gruppi), restrizioni=%s, economia=%s, kit=%s (%s kit)",
                "Features: welcome=%s, prefix=%s (%s), groups=%s (%s groups), restrictions=%s, economy=%s, kits=%s (%s kits)");
        put("utils.info.commands", "Comandi: /utils help, /utils info | player: /balance, /serverkits",
                "Commands: /utils help, /utils info | players: /balance, /serverkits");
        put("utils.info.modules", "Moduli: %s (%s/%s attivi)",
                "Modules: %s (%s/%s enabled)");

        // Moduli: /utils module list|enable|disable
        put("module.list.header", "Moduli di Server Utils (%s/%s attivi):",
                "Server Utils modules (%s/%s enabled):");
        put("module.list.entry", "- %s (%s): %s%s", "- %s (%s): %s%s");
        put("module.list.configOff", "[config: enabled=false]", "[config: enabled=false]");
        put("module.list.dep.hard", "(richiede: %s)", "(requires: %s)");
        put("module.list.dep.soft", "(dipende da: %s, opzionale)", "(depends on: %s, optional)");
        put("module.state.on", "attivo", "enabled");
        put("module.state.off", "disattivo", "disabled");
        put("module.name.welcome", "Benvenuto", "Welcome");
        put("module.name.prefix", "Prefisso", "Prefix");
        put("module.name.perms", "Gruppi e permessi", "Groups & permissions");
        put("module.name.interaction", "Restrizioni interazione", "Interaction restrictions");
        put("module.name.economy", "Economia", "Economy");
        put("module.name.kits", "Kit", "Kits");
        put("module.enabled", "Modulo '%s' (%s) attivato.", "Module '%s' (%s) enabled.");
        put("module.disabled", "Modulo '%s' (%s) disattivato.", "Module '%s' (%s) disabled.");
        put("module.alreadyOn", "Il modulo '%s' è già attivo.", "Module '%s' is already enabled.");
        put("module.alreadyOff", "Il modulo '%s' è già disattivo.", "Module '%s' is already disabled.");
        put("module.err.unknown", "Modulo '%s' inesistente. Moduli disponibili: %s.",
                "Module '%s' does not exist. Available modules: %s.");
        put("module.err.missingDep", "Impossibile attivare '%s': richiede i moduli %s.",
                "Cannot enable '%s': it requires modules %s.");
        put("module.err.requiredBy", "Impossibile disattivare '%s': richiesto dai moduli attivi %s.",
                "Cannot disable '%s': required by enabled modules %s.");
        put("module.err.save", "Salvataggio di serverwelcome-modules.toml fallito (dettagli in console).",
                "Saving serverwelcome-modules.toml failed (details in console).");
    }
}
