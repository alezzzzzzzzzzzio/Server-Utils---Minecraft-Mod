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

        // update (/utils update [check])
        put("update.alreadyLatest", "Server Utils è già aggiornato: versione %s (ultima release %s).",
                "Server Utils is already up to date: version %s (latest release %s).");
        put("update.available",
                "Nuova versione disponibile: %s (installata: %s, file: %s). Esegui /utils update per installarla: servirà un riavvio del server.",
                "New version available: %s (installed: %s, file: %s). Run /utils update to install it: a server restart will be required.");
        // Notifica automatica agli admin: volutamente inglese per entrambi i valori.
        put("update.admin.available",
                "New Server Utils version available: %s (running %s). Use /utils update to install it, then restart the server.",
                "New Server Utils version available: %s (running %s). Use /utils update to install it, then restart the server.");
        put("update.applied",
                "Server Utils aggiornato alla versione %s (%s): riavvia il server per caricare la nuova versione.",
                "Server Utils updated to version %s (%s): restart the server to load the new version.");
        put("update.pending",
                "Server Utils %s scaricato e verificato (%s): il jar verrà sostituito automaticamente all'arresto del server. Riavvia il server per completare l'aggiornamento.",
                "Server Utils %s downloaded and verified (%s): the jar will be replaced automatically when the server stops. Restart the server to complete the update.");
        put("update.pendingExists",
                "Un aggiornamento alla versione %s è già in attesa (%s): riavvia il server per applicarlo.",
                "An update to version %s is already pending (%s): restart the server to apply it.");
        put("update.err.dev",
                "Aggiornamento automatico non disponibile in ambiente di sviluppo: la mod non è caricata da un file jar.",
                "Automatic update is not available in a development environment: the mod is not loaded from a jar file.");
        put("update.err.network", "Impossibile contattare GitHub: %s", "Unable to contact GitHub: %s");
        put("update.err.rateLimit", "Limite di richieste GitHub raggiunto: riprova più tardi.",
                "GitHub API rate limit reached: try again later.");
        put("update.err.http", "GitHub ha risposto con un errore: %s", "GitHub returned an error: %s");
        put("update.err.release", "Release GitHub non valida: %s", "Invalid GitHub release: %s");
        put("update.err.asset", "Asset '%s' non trovato nella release %s (disponibili: %s).",
                "Asset '%s' not found in release %s (available: %s).");
        put("update.err.download", "Download dell'aggiornamento fallito: %s", "Update download failed: %s");
        put("update.err.tooLarge", "File scaricato troppo grande: %s", "Downloaded file is too large: %s");
        put("update.err.size", "Dimensione del file non corrispondente: %s", "File size mismatch: %s");
        put("update.err.digest", "Checksum SHA-256 non valido: %s", "Invalid SHA-256 checksum: %s");
        put("update.err.jar", "Il file scaricato non è un jar valido di Server Utils %s: %s",
                "The downloaded file is not a valid Server Utils %s jar: %s");
        put("update.err.io", "Errore di file durante l'aggiornamento: %s", "File error during update: %s");
        put("update.err.helper",
                "Impossibile sostituire il jar '%s' o avviare lo script di aggiornamento: %s",
                "Unable to replace jar '%s' or start the update helper: %s");
        put("update.err.generic", "Aggiornamento non riuscito: %s", "Update failed: %s");

        // group get
        put("group.get.none", "Gruppo principale di %s: nessuno (inizializzato: %s).",
                "Primary group of %s: none (initialized: %s).");
        put("group.get.unknown",
                "Gruppo principale di %s: %s (non definito in serverwelcome-groups.toml; nessun permesso) [inizializzato: %s].",
                "Primary group of %s: %s (not defined in serverwelcome-groups.toml; no permissions) [initialized: %s].");
        put("group.get.found", "Gruppo principale di %s: %s (%s) [inizializzato: %s].",
                "Primary group of %s: %s (%s) [initialized: %s].");
        put("group.get.addons", "Gruppi aggiuntivi (%s): %s", "Add-on groups (%s): %s");
        put("group.get.perms", "Permessi effettivi (%s): %s", "Effective permissions (%s): %s");

        // group set
        put("group.set.unknown", "Gruppo '%s' inesistente. Gruppi disponibili: %s.",
                "Group '%s' does not exist. Available groups: %s.");
        put("group.set.same", "Gruppo principale di %s era già '%s' (%s).",
                "Primary group of %s was already '%s' (%s).");
        put("group.set.changed", "Gruppo principale di %s cambiato: %s -> %s (%s).",
                "Primary group of %s changed: %s -> %s (%s).");
        put("group.set.secondary",
                "Il gruppo '%s' è secondario e non può essere impostato come principale: usa /utils group add <player> %s.",
                "Group '%s' is secondary and cannot be set as primary: use /utils group add <player> %s.");

        // group list / create / delete / add / remove / type / perm (0.13.0)
        put("group.type.primary", "principale", "primary");
        put("group.type.secondary", "secondario", "secondary");
        put("group.list.header", "Gruppi configurati (%s):", "Configured groups (%s):");
        put("group.list.entry", "- %s (%s) [%s]: %s", "- %s (%s) [%s]: %s");
        put("group.create.ok", "Gruppo '%s' (%s) creato come %s.", "Group '%s' (%s) created as %s.");
        put("group.create.exists", "Esiste già un gruppo con id '%s'.", "A group with ID '%s' already exists.");
        put("group.create.invalidId",
                "ID gruppo non valido: usa solo lettere minuscole, numeri, '_' e '-' (max 32 caratteri).",
                "Invalid group ID: use only lowercase letters, digits, '_' and '-' (max 32 characters).");
        put("group.delete.ok", "Gruppo '%s' eliminato.", "Group '%s' deleted.");
        put("group.delete.notFound", "Gruppo '%s' inesistente.", "Group '%s' does not exist.");
        put("group.delete.default", "Impossibile eliminare '%s': è il gruppo predefinito (perms.defaultGroup).",
                "Cannot delete '%s': it is the default group (perms.defaultGroup).");
        put("group.delete.inUse", "Impossibile eliminare '%s': è il gruppo principale di: %s.",
                "Cannot delete '%s': it is the primary group of: %s.");
        put("group.add.ok", "Gruppo aggiuntivo '%s' (%s) aggiunto a %s.",
                "Add-on group '%s' (%s) added to %s.");
        put("group.add.already", "%s ha già il gruppo aggiuntivo '%s'.",
                "%s already has the add-on group '%s'.");
        put("group.add.primary",
                "Il gruppo '%s' è principale e non può essere aggiunto come aggiuntivo: usa /utils group set <player> %s.",
                "Group '%s' is primary and cannot be added as an add-on: use /utils group set <player> %s.");
        put("group.remove.ok", "Gruppo aggiuntivo '%s' rimosso da %s.",
                "Add-on group '%s' removed from %s.");
        put("group.remove.missing", "%s non ha il gruppo aggiuntivo '%s'.",
                "%s does not have the add-on group '%s'.");
        put("group.type.same", "Il gruppo '%s' è già di tipo %s.", "Group '%s' is already of type %s.");
        put("group.type.ok", "Tipo del gruppo '%s' impostato: %s.", "Group '%s' type set: %s.");
        put("group.type.default", "Impossibile rendere '%s' secondario: è il gruppo predefinito.",
                "Cannot make '%s' secondary: it is the default group.");
        put("group.type.inUse", "Impossibile rendere '%s' secondario: è il gruppo principale di: %s.",
                "Cannot make '%s' secondary: it is the primary group of: %s.");
        put("group.perm.add.ok", "Permesso '%s' aggiunto al gruppo '%s'.",
                "Permission '%s' added to group '%s'.");
        put("group.perm.add.already", "Il gruppo '%s' ha già il permesso '%s'.",
                "Group '%s' already has permission '%s'.");
        put("group.perm.remove.ok", "Permesso '%s' rimosso dal gruppo '%s'.",
                "Permission '%s' removed from group '%s'.");
        put("group.perm.remove.missing", "Il gruppo '%s' non ha il permesso '%s'.",
                "Group '%s' does not have permission '%s'.");
        put("group.perm.invalid",
                "Permesso non valido: usa solo lettere, numeri, '_', '-', '.', ':', '*' (max 128 caratteri, senza spazi).",
                "Invalid permission: use only letters, digits, '_', '-', '.', ':', '*' (max 128 characters, no spaces).");
        put("group.op.failed", "Operazione sui gruppi fallita: %s.", "Group operation failed: %s.");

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
        put("economy.err.interval",
                "Intervallo non valido: usa un valore tra 0 e %s secondi (0 = disattivata) oppure s/m/h/d (es. 30s, 15m, 2h, 1d).",
                "Invalid interval: use a value between 0 and %s seconds (0 = disabled) or s/m/h/d (e.g. 30s, 15m, 2h, 1d).");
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
        put("kit.icon.cooldown", "Cooldown: %s s", "Cooldown: %s s");
        put("kit.icon.cooldownRemaining", "Disponibile tra: %s s", "Available in: %s s");
        put("kit.icon.items", "%s oggetti", "%s items");
        put("kit.icon.firstJoin", "Riscatto automatico al primo join", "Automatic claim on first join");

        // Kit: riscatto e acquisto (messaggi al player)
        put("kit.claimed", "Hai riscattato il kit %s.", "You claimed the kit %s.");
        put("kit.firstjoin.claimed", "Al primo join hai riscattato automaticamente il kit %s.",
                "You automatically claimed the kit %s on your first join.");
        put("kit.firstjoin.cooldown", "Potrai riscattarlo di nuovo tra %s secondi.",
                "You can claim it again in %s seconds.");
        put("kit.cooldown", "Attendi ancora %s secondi prima di riscattare il kit %s.",
                "Wait %s more seconds before claiming the kit %s.");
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
                "Il kit %s non è sbloccato: acquistalo dal negozio (/kit) o con /serverkits buy %s.",
                "The kit %s is locked: buy it from the shop (/kit) or with /serverkits buy %s.");
        put("kit.claim.singleOnly",
                "Il kit %s è a acquisto singolo: acquistalo dal negozio (/kit) o con /serverkits buy %s "
                        + "(ogni acquisto lo consegna una volta).",
                "The kit %s is a single-purchase kit: buy it from the shop (/kit) or with /serverkits buy %s "
                        + "(each purchase delivers it once).");

        // Kit: elenco pubblico
        put("kit.list.header", "Kit disponibili (%s):", "Available kits (%s):");
        put("kit.list.empty", "Nessun kit disponibile.", "No kits available.");
        put("kit.list.entry.free", "- %s [%s]: gratis, %s oggetti, cooldown: %s.",
                "- %s [%s]: free, %s items, cooldown: %s.");
        put("kit.list.entry.permanent", "- %s [%s]: %s, sblocco permanente (%s), %s oggetti, cooldown: %s.",
                "- %s [%s]: %s, permanent unlock (%s), %s items, cooldown: %s.");
        put("kit.list.entry.single", "- %s [%s]: %s, acquisto singolo, %s oggetti, cooldown: %s.",
                "- %s [%s]: %s, single purchase, %s items, cooldown: %s.");
        put("kit.list.status.owned", "sbloccato", "unlocked");
        put("kit.list.status.locked", "non sbloccato", "locked");
        put("kit.cooldown.none", "nessuno", "none");
        put("kit.cooldown.short", "%s s", "%s s");
        put("kit.cooldown.remaining", "disponibile tra %s s", "available in %s s");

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
        put("kit.err.invalidDescription", "La descrizione non può essere vuota (max %s caratteri).",
                "The description cannot be empty (max %s characters).");
        put("kit.err.emptyHand", "La mano principale è vuota: tieni in mano l'oggetto da usare come icona del kit.",
                "Your main hand is empty: hold the item to use as the kit icon.");
        put("kit.err.iconPlayerOnly",
                "Solo un player può cambiare l'icona di un kit (l'oggetto viene preso dalla mano).",
                "Only a player can change a kit icon (the item is taken from the main hand).");
        put("kit.err.invalidCooldown",
                "Cooldown non valido: usa un valore tra 0 e %s secondi (0 = nessun cooldown) oppure s/m/h/d (es. 30s, 15m, 2h, 1d, 7d).",
                "Invalid cooldown: use a value between 0 and %s seconds (0 = no cooldown) or s/m/h/d (e.g. 30s, 15m, 2h, 1d, 7d).");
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
        put("kit.admin.description.set", "Descrizione del kit '%s' impostata: %s.", "Description of kit '%s' set: %s.");
        put("kit.admin.description.cleared", "Descrizione del kit '%s' rimossa.", "Description of kit '%s' cleared.");
        put("kit.admin.icon.set", "Icona del kit '%s' impostata: %s.", "Icon of kit '%s' set: %s.");
        put("kit.admin.icon.cleared",
                "Icona personalizzata del kit '%s' rimossa: nel negozio torna il primo oggetto del kit.",
                "Custom icon of kit '%s' cleared: the shop will use the kit's first item again.");
        put("kit.admin.firstjoin.on",
                "Kit '%s': riscatto automatico al primo join attivato (dopo il riscatto vale il cooldown del kit).",
                "Kit '%s': automatic first-join claim enabled (the kit cooldown applies after claiming).");
        put("kit.admin.firstjoin.off",
                "Kit '%s': riscatto automatico al primo join disattivato.",
                "Kit '%s': automatic first-join claim disabled.");
        put("kit.admin.set.free", "Kit '%s' ora è gratuito.", "Kit '%s' is now free.");
        put("kit.admin.set.permanent", "Kit '%s' ora è a sblocco permanente, prezzo %s.",
                "Kit '%s' is now a permanent unlock kit, price %s.");
        put("kit.admin.set.single", "Kit '%s' ora è a acquisto singolo, prezzo %s.",
                "Kit '%s' is now a single-purchase kit, price %s.");
        put("kit.admin.cooldown.set", "Cooldown del kit '%s' impostato a %s secondi (0 = nessun cooldown).",
                "Kit '%s' cooldown set to %s seconds (0 = no cooldown).");
        put("kit.admin.list.header", "Kit configurati (%s):", "Configured kits (%s):");
        put("kit.admin.list.entry.free", "- %s [%s]: %s, %s oggetti, cooldown: %s",
                "- %s [%s]: %s, %s items, cooldown: %s");
        put("kit.admin.list.entry", "- %s [%s]: %s, %s, %s oggetti, cooldown: %s",
                "- %s [%s]: %s, %s, %s items, cooldown: %s");
        put("kit.admin.list.firstjoinTag", "[riscatto automatico al primo join]", "[auto claim on first join]");
        put("kit.admin.give.source", "Kit '%s' consegnato a %s.", "Kit '%s' given to %s.");
        put("kit.admin.give.target", "Hai ricevuto il kit %s.", "You received the kit %s.");

        // Server Utils: /utils help e /utils info
        put("utils.help.header", "Server Utils v%s — comandi:", "Server Utils v%s — commands:");
        put("utils.help.public.header", "Comandi per tutti i player:", "Commands for all players:");
        put("utils.help.public.balance", "/balance [player] — mostra il tuo saldo (di un altro player: solo admin)",
                "/balance [player] — show your balance (another player's balance: admin only)");
        put("utils.help.public.kits", "/kit | /serverkits [shop|list|claim <kit>|buy <kit>] — negozio e riscatto kit",
                "/kit | /serverkits [shop|list|claim <kit>|buy <kit>] — kit shop and redemption");
        put("utils.help.admin.header", "Comandi admin (permesso serverwelcome.admin o OP level 2):",
                "Admin commands (serverwelcome.admin permission or OP level 2):");
        put("utils.help.admin.help", "/utils help — questo aiuto", "/utils help — this help");
        put("utils.help.admin.info", "/utils info — versione e stato della mod",
                "/utils info — mod version and status");
        put("utils.help.admin.reload", "/utils reload - ricarica gruppi e configurazione",
                "/utils reload - reload groups and configuration");
        put("utils.help.admin.update",
                "/utils update [check] - controlla e installa l'ultima versione (serve un riavvio del server)",
                "/utils update [check] - check and install the latest version (server restart required)");
        put("utils.help.admin.welcome", "/utils welcome <player> - invia il dialog di benvenuto",
                "/utils welcome <player> — send the welcome dialog");
        put("utils.help.admin.prefix", "/utils prefix set <player> <testo...> | clear <player> — prefisso personalizzato",
                "/utils prefix set <player> <text...> | clear <player> — custom prefix");
        put("utils.help.admin.group",
                "/utils group list|get|set|add|remove|create|delete|type|displayname|perm add|remove ... — gruppi principali/aggiuntivi e permessi",
                "/utils group list|get|set|add|remove|create|delete|type|displayname|perm add|remove ... — primary/add-on groups and permissions");
        put("utils.help.admin.interaction",
                "/utils interaction list | block|entity add|remove <valore> — blocchi/entità bloccati",
                "/utils interaction list | block|entity add|remove <value> — blocked blocks/entities");
        put("utils.help.admin.economy",
                "/utils economy list|interval|playreward|mobreward|playerreward|give|take|set ... — economia",
                "/utils economy list|interval|playreward|mobreward|playerreward|give|take|set ... — economy");
        put("utils.help.admin.kit",
                "/utils kit create|replace|delete|displayname|description|icon|firstjoin|set|cooldown|list|give ... — kit",
                "/utils kit create|replace|delete|displayname|description|icon|firstjoin|set|cooldown|list|give ... — kits");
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

        // ShortCommands (0.22.0): /day, /night, /creative, /survival, /adventure, /spectator [player]
        put("short.day.ok", "Orario impostato a giorno.", "Time set to day.");
        put("short.night.ok", "Orario impostato a notte.", "Time set to night.");
        put("short.err.playerOnly",
                "Specifica un player: questo comando senza argomenti richiede un player.",
                "Specify a player: this command without arguments requires a player.");
        put("short.gamemode.self", "Modalità di gioco impostata su %s.", "Game mode set to %s.");
        put("short.gamemode.other", "Modalità di gioco di %s impostata su %s.", "%s's game mode set to %s.");
        put("short.gamemode.target", "La tua modalità di gioco è stata impostata su %s.",
                "Your game mode has been set to %s.");
        put("short.gamemode.creative", "Creativa", "Creative");
        put("short.gamemode.survival", "Sopravvivenza", "Survival");
        put("short.gamemode.adventure", "Avventura", "Adventure");
        put("short.gamemode.spectator", "Spettatore", "Spectator");

        // Spawn del server (0.23.0): modulo spawn, /utils setspawn [player]
        put("spawn.set.ok", "Spawn del server impostato su (%s, %s, %s) in %s (posizione di %s).",
                "Server spawn set to (%s, %s, %s) in %s (position of %s).");
        put("spawn.err.playerOnly",
                "Solo un player può eseguire /utils setspawn senza argomenti: indica un player con /utils setspawn <player>.",
                "Only a player can run /utils setspawn without arguments: specify a player with /utils setspawn <player>.");
        put("spawn.err.failed", "Impossibile impostare lo spawn del server (dettagli in console).",
                "Unable to set the server spawn (details in console).");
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
        put("module.list.parentOff", "(bloccato dal modulo principale %s)",
                "(blocked by parent module %s)");
        put("module.list.submodules", "(sottomoduli: %s)", "(submodules: %s)");
        put("module.name.teleportation", "Teleportazione", "Teleportation");
        put("module.name.homes", "Case", "Homes");
        put("module.name.warps", "Warp", "Warps");
        put("module.name.tpa", "TPA", "TPA");
        put("module.name.player", "Player Management", "Player Management");
        put("module.name.broadcast", "Messaggi automatici", "Automatic broadcasts");
        put("module.name.shortcommands", "ShortCommands", "ShortCommands");
        put("module.name.spawn", "Spawn", "Spawn");
        put("module.name.clearlag", "ClearLag", "ClearLag");
        put("module.name.login", "Login", "Login");
        put("module.name.customheads", "Custom Heads", "Custom Heads");

        // Comuni e help/info aggiornati (teleportazione e negozio)
        put("common.playerOnly", "Solo un player può usare questo comando.",
                "Only a player can use this command.");
        put("common.moduleDisabled", "Questa funzione è disattivata.", "This feature is disabled.");
        put("utils.help.public.homes", "/sethome [nome] | /home [nome] | /delhome [nome] | /homes — case",
                "/sethome [name] | /home [name] | /delhome [name] | /homes — homes");
        put("utils.help.public.warps",
                "/warp [nome] | /warps — warp globali (/setwarp e /delwarp per chi è autorizzato)",
                "/warp [name] | /warps — global warps (/setwarp and /delwarp for authorized players)");
        put("utils.help.public.tpa",
                "/tpa <player> | /tpaccept [player] | /tpdeny [player] | /tpcancel — richieste di teletrasporto",
                "/tpa <player> | /tpaccept [player] | /tpdeny [player] | /tpcancel — teleport requests");
        put("utils.help.public.shop", "/shop [buy <offerta>] — negozio (kit, case, TPA)",
                "/shop [buy <offer>] — shop (kits, homes, TPA)");
        put("utils.help.public.customheads",
                "/customheads [categoria] — menu Custom Heads (teste con texture personalizzate)",
                "/customheads [category] — Custom Heads menu (custom-textured heads)");
        put("utils.help.admin.warp", "/utils warp list | setprice <warp> <prezzo> — gestione warp",
                "/utils warp list | setprice <warp> <price> — warp management");
        put("utils.help.admin.broadcast",
                "/utils broadcast list | add <testo...> | set <indice> <testo...> | remove <indice> | interval <indice> <durata> (es. 30s, 5m, 1h, 1d) | worlds all|add|remove <dimensione> | send [indice] | sound <indice> [on|off|set <suono>|volume <v>|pitch <v>] — messaggi automatici",
                "/utils broadcast list | add <text...> | set <index> <text...> | remove <index> | interval <index> <duration> (e.g. 30s, 5m, 1h, 1d) | worlds all|add|remove <dimension> | send [index] | sound <index> [on|off|set <sound>|volume <v>|pitch <v>] — automatic broadcasts");
        put("utils.help.admin.shortcommands",
                "/day | /night | /creative | /survival | /adventure | /spectator [player] — scorciatoie admin (modulo shortcommands)",
                "/day | /night | /creative | /survival | /adventure | /spectator [player] — admin shortcuts (shortcommands module)");
        put("utils.help.admin.setspawn",
                "/utils setspawn [player] — imposta lo spawn del server dove si trova il player (o il player indicato)",
                "/utils setspawn [player] — sets the server spawn where the player stands (or the given player)");
        put("utils.help.admin.clearlag",
                "/utils clearlag status|now|on|off|interval <durata>|warning on|off|delay <durata>|text <testo...>|message on|off|text <testo...>|minage <durata>|exclude list|add|remove <oggetto>|worlds all|add|remove <dimensione> — pulizia periodica dei drop a terra",
                "/utils clearlag status|now|on|off|interval <duration>|warning on|off|delay <duration>|text <text...>|message on|off|text <text...>|minage <duration>|exclude list|add|remove <item>|worlds all|add|remove <dimension> - periodic ground drop cleanup");
        put("utils.help.admin.login",
                "/utils login settings|timeout <durata>|lockout <durata>|spawn [set [player]|clear]|status|reset|unpremium <player> - gestisce il modulo Login (timer, blocco, spawn di login, account, reset password, premium)",
                "/utils login settings|timeout <duration>|lockout <duration>|spawn [set [player]|clear]|status|reset|unpremium <player> - manages the Login module (timer, lockout, login spawn, accounts, password reset, premium)");
        put("utils.help.admin.heads",
                "/utils heads list|info|add|remove|rename|settexture|setcategory|give|reload | category list|add|rename|seticon|remove|move - gestione Custom Heads",
                "/utils heads list|info|add|remove|rename|settexture|setcategory|give|reload | category list|add|rename|seticon|remove|move - Custom Heads management");
        put("utils.info.features",
                "Funzioni: benvenuto=%s, prefisso=%s (%s), gruppi=%s (%s gruppi), restrizioni=%s, economia=%s, kit=%s (%s kit), teleportazione=%s (case=%s, warp=%s, tpa=%s), player=%s (%s/12 comandi), broadcast=%s (%s messaggi), spawn=%s, clearlag=%s, customheads=%s (%s teste)",
                "Features: welcome=%s, prefix=%s (%s), groups=%s (%s groups), restrictions=%s, economy=%s, kits=%s (%s kits), teleportation=%s (homes=%s, warps=%s, tpa=%s), player=%s (%s/12 commands), broadcast=%s (%s messages), spawn=%s, clearlag=%s, customheads=%s (%s heads)");
        put("utils.info.commands",
                "Comandi: /utils help, /utils info | player: /balance, /kit, /serverkits, /shop, /customheads, /home, /warp, /tpa, /feed, /heal, /fly, /god, /enderchest, /workbench, /hat, /ping, /playtime, /invsee, /trash, /repair",
                "Commands: /utils help, /utils info | players: /balance, /kit, /serverkits, /shop, /customheads, /home, /warp, /tpa, /feed, /heal, /fly, /god, /enderchest, /workbench, /hat, /ping, /playtime, /invsee, /trash, /repair");

        // Negozio generico (categorie, offerte, acquisti)
        put("shop.title", "Negozio Server Utils", "Server Utils Shop");
        put("shop.balance", "Saldo: %s", "Balance: %s");
        put("shop.balanceHint", "Clicca una categoria in alto per cambiare reparto; clicca un'offerta per acquistarla o riscattarla.",
                "Click a category at the top to switch section; click an offer to buy or claim it.");
        put("shop.economyDisabled", "Economia disattivata", "Economy disabled");
        put("shop.economyDisabledHint", "Le funzioni a pagamento non sono disponibili.",
                "Paid features are unavailable.");
        put("shop.tab.selected", "Categoria selezionata", "Selected category");
        put("shop.tab.click", "Clicca per aprire questa categoria", "Click to open this category");
        put("shop.category.kits", "Kit", "Kits");
        put("shop.category.homes", "Case", "Homes");
        put("shop.category.tpa", "TPA", "TPA");
        put("shop.icon.unavailable", "Non disponibile: economia disattivata", "Unavailable: economy disabled");
        put("shop.icon.price", "Prezzo: %s", "Price: %s");
        put("shop.icon.free", "Gratis", "Free");
        put("shop.icon.clickBuy", "Clicca per acquistare", "Click to buy");
        put("shop.homes.unlock.name", "Sblocca Case", "Unlock Homes");
        put("shop.homes.unlock.lore", "Sblocca il sistema delle case (%s case iniziali).",
                "Unlocks the homes system (%s initial homes).");
        put("shop.homes.slot.name", "Slot casa aggiuntivo", "Extra home slot");
        put("shop.homes.slot.lore", "Case attuali: %s/%s", "Current homes: %s/%s");
        put("shop.homes.slot.next", "Dopo l'acquisto: %s/%s", "After purchase: %s/%s");
        put("shop.homes.max.name", "Case", "Homes");
        put("shop.homes.max.lore", "Numero massimo di case raggiunto (%s/%s).",
                "Maximum number of homes reached (%s/%s).");
        put("shop.homes.maxInfo", "Numero massimo di case raggiunto (%s/%s).",
                "Maximum number of homes reached (%s/%s).");
        put("shop.tpa.unlock.name", "Sblocca TPA", "Unlock TPA");
        put("shop.tpa.unlock.lore", "Sblocca le richieste di teletrasporto (/tpa).",
                "Unlocks teleport requests (/tpa).");
        put("shop.tpa.cooldown.name", "Riduci cooldown TPA", "Reduce TPA cooldown");
        put("shop.tpa.cooldown.lore", "Cooldown attuale: %s secondi", "Current cooldown: %s seconds");
        put("shop.tpa.cooldown.next", "Dopo l'acquisto: %s secondi", "After purchase: %s seconds");
        put("shop.tpa.min.name", "TPA", "TPA");
        put("shop.tpa.maxed.lore", "Cooldown minimo raggiunto (%s secondi).",
                "Minimum cooldown reached (%s seconds).");
        put("shop.tpa.minInfo", "Cooldown TPA già al minimo (%s secondi).",
                "TPA cooldown is already at the minimum (%s seconds).");
        put("shop.buy.homes.unlocked", "Hai sbloccato le Case per %s. Saldo: %s.",
                "You unlocked Homes for %s. Balance: %s.");
        put("shop.buy.homes.slot", "Hai acquistato uno slot casa (%s/%s) per %s. Saldo: %s.",
                "You bought an extra home slot (%s/%s) for %s. Balance: %s.");
        put("shop.buy.tpa.unlocked", "Hai sbloccato il TPA per %s. Saldo: %s.",
                "You unlocked TPA for %s. Balance: %s.");
        put("shop.buy.tpa.cooldown", "Cooldown TPA ridotto a %s secondi per %s. Saldo: %s.",
                "TPA cooldown reduced to %s seconds for %s. Balance: %s.");
        put("shop.err.alreadyOwned", "Hai già sbloccato questa funzione.",
                "You already own this feature.");
        put("shop.err.noAccess", "Devi prima sbloccare questa funzione.",
                "You need to unlock this feature first.");
        put("shop.err.maxReached", "Hai già raggiunto il livello massimo.",
                "You have already reached the maximum level.");
        put("shop.err.economyDisabled",
                "Il modulo Economia è disattivato: gli acquisti non sono disponibili.",
                "The Economy module is disabled: purchases are unavailable.");
        put("shop.err.insufficient", "Saldo insufficiente: costa %s, hai %s.",
                "Insufficient balance: it costs %s, you have %s.");
        put("shop.err.moduleDisabled", "Questa funzione è disattivata.", "This feature is disabled.");
        put("shop.err.saveFailed", "Salvataggio dei dati fallito (dettagli in console).",
                "Saving data failed (details in console).");
        put("shop.err.unknownOffer", "Offerta '%s' non disponibile. Offerte: %s.",
                "Offer '%s' is not available. Offers: %s.");
        put("shop.err.unavailable", "Il negozio non è disponibile (nessuna categoria attiva).",
                "The shop is unavailable (no active category).");

        // Homes
        put("homes.err.invalidName", "Nome casa non valido: usa solo lettere minuscole, numeri, '_' e '-' (max 32 caratteri).",
                "Invalid home name: use only lowercase letters, digits, '_' and '-' (max 32 characters).");
        put("homes.err.noAccess", "Non hai accesso alle case: sbloccalo dal negozio (/shop).",
                "You don't have access to homes: unlock it in the shop (/shop).");
        put("homes.err.noSlots", "Non hai slot casa disponibili: acquistane uno dal negozio (/shop).",
                "You have no home slots available: buy one in the shop (/shop).");
        put("homes.err.limit", "Limite case raggiunto (%s/%s): acquista uno slot dal negozio (/shop) o elimina una casa con /delhome.",
                "Home limit reached (%s/%s): buy a slot in the shop (/shop) or delete a home with /delhome.");
        put("homes.err.notFound", "Casa '%s' inesistente. Usa /homes per l'elenco.",
                "Home '%s' does not exist. Use /homes for the list.");
        put("homes.set.ok", "Casa '%s' impostata.", "Home '%s' set.");
        put("homes.set.updated", "Casa '%s' aggiornata.", "Home '%s' updated.");
        put("homes.del.ok", "Casa '%s' eliminata.", "Home '%s' deleted.");
        put("homes.list.header", "Le tue case (%s/%s):", "Your homes (%s/%s):");
        put("homes.list.empty", "Non hai case salvate: usa /sethome [nome].", "No saved homes: use /sethome [name].");
        put("homes.list.entry", "- %s: %s (%s, %s, %s)", "- %s: %s (%s, %s, %s)");
        put("homes.tp.started", "Teletrasporto a casa '%s' tra %s secondi...",
                "Teleporting to home '%s' in %s seconds...");
        put("homes.tp.success", "Teletrasporto a casa '%s' completato.", "Teleported to home '%s'.");
        put("homes.tp.cooldown", "Attendi ancora %s secondi prima di usare /home.",
                "Wait %s more seconds before using /home.");
        put("homes.tp.crossDimension", "Non puoi teletrasportarti in un'altra dimensione (crossDimension=false).",
                "You cannot teleport to another dimension (crossDimension=false).");
        put("homes.tp.destinationUnavailable", "Destinazione non disponibile (mondo della casa non caricato).",
                "Destination unavailable (home world not loaded).");
        put("homes.tp.cancel.move", "Teletrasporto annullato: ti sei mosso.",
                "Teleport cancelled: you moved.");
        put("homes.tp.cancel.damage", "Teletrasporto annullato: hai subito danno.",
                "Teleport cancelled: you took damage.");
        put("homes.tp.cancel.module", "Teletrasporto annullato: modulo Case disattivato.",
                "Teleport cancelled: Homes module disabled.");
        put("homes.tp.cancel.cancelled", "Teletrasporto annullato.", "Teleport cancelled.");

        // Warps
        put("warps.err.invalidName", "Nome warp non valido: usa solo lettere minuscole, numeri, '_' e '-' (max 32 caratteri).",
                "Invalid warp name: use only lowercase letters, digits, '_' and '-' (max 32 characters).");
        put("warps.err.notFound", "Warp '%s' inesistente. Usa /warps per l'elenco.",
                "Warp '%s' does not exist. Use /warps for the list.");
        put("warps.err.noPermission", "Non hai il permesso di usare i warp.",
                "You don't have permission to use warps.");
        put("warps.err.invalidPrice", "Prezzo non valido.", "Invalid price.");
        put("warps.err.save", "Salvataggio di serverwelcome-warps.toml fallito (dettagli in console).",
                "Saving serverwelcome-warps.toml failed (details in console).");
        put("warps.err.generic", "Operazione sul warp non riuscita.", "Warp operation failed.");
        put("warps.set.created", "Warp '%s' creato.", "Warp '%s' created.");
        put("warps.set.updated", "Warp '%s' aggiornato.", "Warp '%s' updated.");
        put("warps.del.ok", "Warp '%s' eliminato.", "Warp '%s' deleted.");
        put("warps.list.header", "Warp disponibili (%s):", "Available warps (%s):");
        put("warps.list.empty", "Nessun warp configurato.", "No warps configured.");
        put("warps.list.entry", "- %s: %s (%s, %s, %s)%s", "- %s: %s (%s, %s, %s)%s");
        put("warps.list.price", "— prezzo: %s", "— price: %s");
        put("warps.admin.list.header", "Warp configurati (%s):", "Configured warps (%s):");
        put("warps.admin.list.entry", "- %s: %s (%s, %s, %s), prezzo %s",
                "- %s: %s (%s, %s, %s), price %s");
        put("warps.admin.setprice.ok", "Prezzo del warp '%s' impostato: %s.",
                "Warp '%s' price set: %s.");
        put("warps.tp.started", "Teletrasporto al warp '%s' tra %s secondi...",
                "Teleporting to warp '%s' in %s seconds...");
        put("warps.tp.success", "Teletrasporto al warp '%s' completato.", "Teleported to warp '%s'.");
        put("warps.tp.successPaid", "Teletrasporto al warp '%s' completato (pagato %s, saldo %s).",
                "Teleported to warp '%s' (paid %s, balance %s).");
        put("warps.tp.cooldown", "Attendi ancora %s secondi prima di usare un warp.",
                "Wait %s more seconds before using a warp.");
        put("warps.tp.economyDisabled",
                "Il modulo Economia è disattivato: questo warp a pagamento non è disponibile.",
                "The Economy module is disabled: this paid warp is unavailable.");
        put("warps.tp.insufficient", "Saldo insufficiente: il warp %s costa %s, hai %s.",
                "Insufficient balance: the warp %s costs %s, you have %s.");
        put("warps.tp.destinationUnavailable", "Destinazione del warp non disponibile.",
                "Warp destination unavailable.");
        put("warps.tp.cancel.move", "Teletrasporto annullato: ti sei mosso.",
                "Teleport cancelled: you moved.");
        put("warps.tp.cancel.damage", "Teletrasporto annullato: hai subito danno.",
                "Teleport cancelled: you took damage.");
        put("warps.tp.cancel.module", "Teletrasporto annullato: modulo Warp disattivato.",
                "Teleport cancelled: Warps module disabled.");
        put("warps.tp.cancel.cancelled", "Teletrasporto annullato.", "Teleport cancelled.");

        // TPA
        put("tpa.err.self", "Non puoi inviare una richiesta TPA a te stesso.",
                "You cannot send a TPA request to yourself.");
        put("tpa.err.locked", "Non hai accesso al TPA: sbloccalo dal negozio (/shop).",
                "You don't have access to TPA: unlock it in the shop (/shop).");
        put("tpa.err.cooldown", "Sei in cooldown: potrai inviare un'altra richiesta tra %s secondi.",
                "You are on cooldown: you can send another request in %s seconds.");
        put("tpa.err.alreadyOutgoing", "Hai già una richiesta in sospeso verso %s: usa /tpcancel per annullarla.",
                "You already have a pending request to %s: use /tpcancel to cancel it.");
        put("tpa.err.noIncoming", "Non hai richieste TPA in arrivo.", "You have no incoming TPA requests.");
        put("tpa.err.noIncomingFrom", "Non hai richieste TPA in arrivo da %s.",
                "You have no incoming TPA requests from %s.");
        put("tpa.err.senderOffline", "Il player %s non è più online.", "Player %s is no longer online.");
        put("tpa.err.senderLocked", "Il player %s non ha più accesso al TPA.",
                "Player %s no longer has access to TPA.");
        put("tpa.err.senderCooldown", "Il player %s è in cooldown (%s secondi).",
                "Player %s is on cooldown (%s seconds).");
        put("tpa.err.nothingToCancel", "Non hai richieste in uscita o teletrasporti in corso da annullare.",
                "You have no outgoing requests or ongoing teleports to cancel.");
        put("tpa.request.sent", "Richiesta TPA inviata a %s (scade tra %s secondi).",
                "TPA request sent to %s (expires in %s seconds).");
        put("tpa.request.received", "%s vuole teletrasportarsi da te. Usa /tpaccept per accettare o /tpdeny per rifiutare (scade tra %s secondi).",
                "%s wants to teleport to you. Use /tpaccept to accept or /tpdeny to deny (expires in %s seconds).");
        put("tpa.request.expired", "La tua richiesta TPA a %s è scaduta.",
                "Your TPA request to %s has expired.");
        put("tpa.request.cancelledOffline", "La richiesta TPA con %s è stata annullata (player disconnesso).",
                "The TPA request with %s was cancelled (player disconnected).");
        put("tpa.denied.target", "Hai rifiutato la richiesta TPA di %s.",
                "You denied the TPA request from %s.");
        put("tpa.denied.sender", "%s ha rifiutato la tua richiesta TPA.",
                "%s denied your TPA request.");
        put("tpa.cancel.request", "Richiesta TPA verso %s annullata.", "TPA request to %s cancelled.");
        put("tpa.cancel.teleport", "Teletrasporto TPA annullato.", "TPA teleport cancelled.");
        put("tpa.teleport.delayed", "Teletrasporto da %s tra %s secondi...",
                "Teleporting to %s in %s seconds...");
        put("tpa.teleport.acceptTarget", "%s ha accettato: verrà teletrasportato qui tra %s secondi.",
                "%s accepted: they will teleport here in %s seconds.");
        put("tpa.teleport.success", "Teletrasporto completato da %s. Cooldown TPA: %s secondi.",
                "Teleported to %s. TPA cooldown: %s seconds.");
        put("tpa.teleport.successTarget", "%s è stato teletrasportato da te.",
                "%s has been teleported to you.");
        put("tpa.teleport.cancel.move", "Teletrasporto TPA annullato: ti sei mosso.",
                "TPA teleport cancelled: you moved.");
        put("tpa.teleport.cancel.damage", "Teletrasporto TPA annullato: hai subito danno.",
                "TPA teleport cancelled: you took damage.");
        put("tpa.teleport.cancel.targetOffline", "Teletrasporto TPA annullato: %s non è più online.",
                "TPA teleport cancelled: %s is no longer online.");
        put("tpa.teleport.cancel.module", "Teletrasporto TPA annullato: modulo TPA disattivato.",
                "TPA teleport cancelled: TPA module disabled.");
        put("tpa.teleport.cancelledTarget", "Il teletrasporto TPA di %s è stato annullato.",
                "The TPA teleport of %s was cancelled.");

        // Player Management (0.15.0)
        put("utils.help.public.player", "Player Management: %s", "Player Management: %s");
        put("utils.help.admin.player",
                "/utils player enable|disable — attiva/disattiva il modulo Player Management",
                "/utils player enable|disable — enable/disable the Player Management module");
        put("player.consoleUsage", "Dalla console specifica un giocatore: /%s <player>.",
                "From the console, specify a player: /%s <player>.");
        put("player.offline", "Il player %s non è online.", "Player %s is not online.");
        put("player.notFound", "Giocatore %s non trovato.", "Player %s not found.");
        put("player.noPermission", "Non hai il permesso %s.", "You don't have permission %s.");
        put("player.feed.self", "Fame ripristinata.", "Hunger restored.");
        put("player.feed.other", "Fame di %s ripristinata.", "%s's hunger restored.");
        put("player.feed.target", "%s ha ripristinato la tua fame.", "%s restored your hunger.");
        put("player.heal.self", "Salute ripristinata.", "Health restored.");
        put("player.heal.other", "Salute di %s ripristinata.", "%s's health restored.");
        put("player.heal.target", "%s ha ripristinato la tua salute.", "%s restored your health.");
        put("player.fly.self.on", "Volo attivato.", "Flight enabled.");
        put("player.fly.self.off", "Volo disattivato.", "Flight disabled.");
        put("player.fly.other.on", "Volo attivato per %s.", "Flight enabled for %s.");
        put("player.fly.other.off", "Volo disattivato per %s.", "Flight disabled for %s.");
        put("player.fly.target.on", "%s ha attivato il tuo volo.", "%s enabled your flight.");
        put("player.fly.target.off", "%s ha disattivato il tuo volo.", "%s disabled your flight.");
        put("player.fly.notApplicable", "Il volo è disponibile solo in Sopravvivenza o Avventura.",
                "Flight is only available in Survival or Adventure.");
        put("player.fly.notApplicableOther", "Il volo non è disponibile per %s (solo Sopravvivenza o Avventura).",
                "Flight is not available for %s (Survival or Adventure only).");
        put("player.god.self.on", "Modalità god attivata.", "God mode enabled.");
        put("player.god.self.off", "Modalità god disattivata.", "God mode disabled.");
        put("player.god.other.on", "Modalità god attivata per %s.", "God mode enabled for %s.");
        put("player.god.other.off", "Modalità god disattivata per %s.", "God mode disabled for %s.");
        put("player.god.target.on", "%s ha attivato la tua modalità god.", "%s enabled your god mode.");
        put("player.god.target.off", "%s ha disattivato la tua modalità god.", "%s disabled your god mode.");
        put("player.enderchest.otherTitle", "Ender Chest di %s", "%s's Ender Chest");
        put("player.enderchest.viewing", "Stai guardando l'ender chest di %s (sola lettura).",
                "Viewing %s's ender chest (read-only).");
        put("player.hat.empty", "Non hai nulla in mano né nello slot testa.",
                "You have nothing in your hand or head slot.");
        put("player.hat.removed", "Cappello rimosso e restituito alla mano.",
                "Hat removed and returned to your hand.");
        put("player.hat.worn", "Hai indossato %s.", "You put on %s.");
        put("player.ping.self", "Il tuo ping: %s ms.", "Your ping: %s ms.");
        put("player.ping.other", "Ping di %s: %s ms.", "%s's ping: %s ms.");
        put("player.playtime.self", "Tempo di gioco: %s.", "Playtime: %s.");
        put("player.playtime.other", "Tempo di gioco di %s: %s.", "%s's playtime: %s.");
        put("player.playtime.format", "%sg %sh %sm", "%sd %sh %sm");
        put("player.invsee.title", "Inventario di %s", "%s's Inventory");
        put("player.invsee.openedReadOnly", "Inventario di %s (sola lettura).", "%s's inventory (read-only).");
        put("player.invsee.openedEditable", "Inventario di %s (modificabile).", "%s's inventory (editable).");
        put("player.trash.title", "Cestino", "Trash");
        put("player.repair.noItem", "Non hai nulla in mano.", "You have nothing in your hand.");
        put("player.repair.notDamageable", "L'oggetto in mano non ha durabilità.",
                "The item in your hand has no durability.");
        put("player.repair.alreadyFull", "L'oggetto in mano è già integro.",
                "The item in your hand is already at full durability.");
        put("player.repair.repaired", "Oggetto riparato: %s.", "Repaired: %s.");
        put("player.repair.allDone", "Riparati %s oggetti.", "Repaired %s items.");
        put("player.repair.allNone", "Nessun oggetto da riparare nell'inventario.",
                "No damaged items to repair in your inventory.");
        put("player.repair.allDisabled", "La riparazione completa (/repair all) è disattivata.",
                "Full repair (/repair all) is disabled.");

        // Messaggi automatici (modulo broadcast)
        put("broadcast.list.header", "Messaggi automatici: %s, mondi: %s, broadcast: %s",
                "Automatic broadcasts: %s, worlds: %s, broadcasts: %s");
        put("broadcast.list.empty", "Nessun messaggio configurato: aggiungine uno con /utils broadcast add <testo>.",
                "No messages configured: add one with /utils broadcast add <text>.");
        put("broadcast.list.entry", "[%s] (%ss) %s", "[%s] (%ss) %s");
        put("broadcast.list.worldsAll", "tutti i mondi", "all worlds");
        put("broadcast.add.ok", "Messaggio automatico #%s aggiunto (totale: %s).",
                "Auto message #%s added (total: %s).");
        put("broadcast.set.ok", "Messaggio automatico #%s aggiornato.", "Auto message #%s updated.");
        put("broadcast.remove.ok", "Messaggio automatico #%s rimosso (totale: %s).",
                "Auto message #%s removed (total: %s).");
        put("broadcast.interval.ok", "Intervallo del broadcast #%s impostato a %s secondi.",
                "Broadcast #%s interval set to %s seconds.");
        put("broadcast.worlds.all.ok", "I messaggi automatici verranno inviati in tutti i mondi.",
                "Automatic messages will be sent in all worlds.");
        put("broadcast.worlds.alreadyAll", "I messaggi automatici sono già inviati in tutti i mondi.",
                "Automatic messages are already sent in all worlds.");
        put("broadcast.worlds.add.ok", "Mondo '%s' aggiunto ai destinatari dei messaggi automatici. Mondi: %s.",
                "World '%s' added to automatic message recipients. Worlds: %s.");
        put("broadcast.worlds.add.already", "Il mondo '%s' è già tra i destinatari (mondi: %s).",
                "World '%s' is already a recipient (worlds: %s).");
        put("broadcast.worlds.remove.ok", "Mondo '%s' rimosso dai destinatari dei messaggi automatici. Mondi: %s.",
                "World '%s' removed from automatic message recipients. Worlds: %s.");
        put("broadcast.worlds.remove.allWorlds",
                "I messaggi automatici sono già inviati in tutti i mondi: usa /utils broadcast worlds add <dimensione> per limitarli.",
                "Automatic messages are already sent in all worlds: use /utils broadcast worlds add <dimension> to restrict them.");
        put("broadcast.worlds.remove.notFound", "Il mondo '%s' non è tra i destinatari (mondi: %s).",
                "World '%s' is not a recipient (worlds: %s).");
        put("broadcast.send.ok", "Messaggio automatico #%s/%s inviato a %s player (mondi: %s).",
                "Auto message #%s/%s sent to %s player(s) (worlds: %s).");
        put("broadcast.send.noRecipients",
                "Nessun player nei mondi selezionati (%s): messaggio automatico #%s non inviato.",
                "No players in the selected worlds (%s): auto message #%s not sent.");
        put("broadcast.send.noMessages",
                "Nessun messaggio automatico configurato: aggiungine uno con /utils broadcast add <testo>.",
                "No automatic messages configured: add one with /utils broadcast add <text>.");
        put("broadcast.err.emptyText", "Il testo del messaggio non può essere vuoto.",
                "Message text cannot be empty.");
        put("broadcast.err.multiline", "Il testo del messaggio non può contenere a capo.",
                "Message text cannot contain line breaks.");
        put("broadcast.err.tooLong", "Messaggio troppo lungo (massimo %s caratteri).",
                "Message too long (maximum %s characters).");
        put("broadcast.err.maxMessages",
                "Numero massimo di messaggi raggiunto (%s): rimuovine uno prima di aggiungerne altri.",
                "Maximum number of messages reached (%s): remove one before adding more.");
        put("broadcast.err.index", "Indice non valido: %s (messaggi configurati: %s).",
                "Invalid index: %s (configured messages: %s).");
        put("broadcast.err.interval", "Intervallo non valido: usa un valore tra %s e %s secondi oppure s/m/h/d (es. 30s, 15m, 2h, 1d).",
                "Invalid interval: use a value between %s and %s seconds or s/m/h/d (e.g. 30s, 15m, 2h, 1d).");
        put("broadcast.err.invalidWorld", "Dimensione non valida: '%s' (esempio: minecraft:overworld).",
                "Invalid dimension: '%s' (example: minecraft:overworld).");
        put("broadcast.err.save", "Salvataggio di serverwelcome-broadcasts.toml fallito (dettagli in console).",
                "Saving serverwelcome-broadcasts.toml failed (details in console).");

        // Messaggi automatici: suono di notifica
        put("broadcast.list.sound", "Suono di notifica: %s (suono %s, volume %s, pitch %s)",
                "Notification sound: %s (sound %s, volume %s, pitch %s)");
        put("broadcast.sound.show", "Suono di notifica del broadcast #%s: %s (suono %s, volume %s, pitch %s)",
                "Notification sound of broadcast #%s: %s (sound %s, volume %s, pitch %s)");
        put("broadcast.sound.on.ok", "Suono di notifica del broadcast #%s attivato (suono %s, volume %s, pitch %s).",
                "Broadcast #%s notification sound enabled (sound %s, volume %s, pitch %s).");
        put("broadcast.sound.off.ok", "Suono di notifica del broadcast #%s disattivato.",
                "Broadcast #%s notification sound disabled.");
        put("broadcast.sound.alreadyOn", "Il suono di notifica del broadcast #%s è già attivo.",
                "Broadcast #%s notification sound is already enabled.");
        put("broadcast.sound.alreadyOff", "Il suono di notifica del broadcast #%s è già disattivato.",
                "Broadcast #%s notification sound is already disabled.");
        put("broadcast.sound.set.ok", "Suono di notifica del broadcast #%s impostato su '%s'.",
                "Broadcast #%s notification sound set to '%s'.");
        put("broadcast.sound.volume.ok", "Volume del suono del broadcast #%s impostato a %s.",
                "Broadcast #%s notification sound volume set to %s.");
        put("broadcast.sound.pitch.ok", "Pitch del suono del broadcast #%s impostato a %s.",
                "Broadcast #%s notification sound pitch set to %s.");
        put("broadcast.err.invalidSound",
                "Suono non valido: '%s' (esempio: minecraft:block.note_block.pling).",
                "Invalid sound: '%s' (example: minecraft:block.note_block.pling).");
        put("broadcast.err.invalidVolume", "Volume non valido: usa un valore tra %s e %s.",
                "Invalid volume: use a value between %s and %s.");
        put("broadcast.err.invalidPitch", "Pitch non valido: usa un valore tra %s e %s.",
                "Invalid pitch: use a value between %s and %s.");

        // ClearLag (modulo clearlag): pulizia periodica dei drop a terra
        put("clearlag.status.header",
                "ClearLag: modulo %s, pulizia automatica %s, intervallo %ss, prossima pulizia tra %ss, mondi: %s",
                "ClearLag: module %s, automatic cleanup %s, interval %ss, next cleanup in %ss, worlds: %s");
        put("clearlag.state.on", "attiva", "enabled");
        put("clearlag.state.off", "disattivata", "disabled");
        put("clearlag.feature.on", "attivo", "enabled");
        put("clearlag.feature.off", "disattivato", "disabled");
        put("clearlag.status.warning", "Avviso: %s, anticipo %ss, testo: %s",
                "Warning: %s, lead time %ss, text: %s");
        put("clearlag.status.message", "Messaggio di pulizia: %s, testo: %s",
                "Cleanup message: %s, text: %s");
        put("clearlag.status.minage", "Età minima dei drop: %ss", "Minimum drop age: %ss");
        put("clearlag.status.excluded", "Oggetti esclusi (%s): %s", "Excluded items (%s): %s");
        put("clearlag.status.last", "Ultima pulizia: %s", "Last cleanup: %s");
        put("clearlag.last.none", "nessuna pulizia ancora eseguita", "no cleanup performed yet");
        put("clearlag.last.value", "rimossi %s drop (esclusi %s, troppo recenti %s)",
                "removed %s drops (excluded %s, too recent %s)");
        put("clearlag.now.ok",
                "Pulizia eseguita: rimossi %s drop, esclusi %s, troppo recenti %s, mondi puliti: %s; %s. Prossima pulizia automatica tra %ss.",
                "Cleanup performed: removed %s drops, excluded %s, too recent %s, worlds cleaned: %s; %s. Next automatic cleanup in %ss.");
        put("clearlag.now.messageOn", "messaggio inviato a %s player", "message sent to %s players");
        put("clearlag.now.messageOff", "messaggio di pulizia disattivato", "cleanup message disabled");
        put("clearlag.alreadyOn", "La pulizia automatica di ClearLag è già attiva.",
                "ClearLag automatic cleanup is already enabled.");
        put("clearlag.alreadyOff", "La pulizia automatica di ClearLag è già disattivata.",
                "ClearLag automatic cleanup is already disabled.");
        put("clearlag.on.ok", "Pulizia automatica di ClearLag attivata (intervallo: %ss).",
                "ClearLag automatic cleanup enabled (interval: %ss).");
        put("clearlag.off.ok",
                "Pulizia automatica di ClearLag disattivata (il comando /utils clearlag now resta disponibile).",
                "ClearLag automatic cleanup disabled (/utils clearlag now is still available).");
        put("clearlag.interval.ok", "Intervallo di ClearLag impostato a %s secondi.",
                "ClearLag interval set to %s seconds.");
        put("clearlag.warning.alreadyOn", "L'avviso di ClearLag è già attivo.",
                "ClearLag warning is already enabled.");
        put("clearlag.warning.alreadyOff", "L'avviso di ClearLag è già disattivato.",
                "ClearLag warning is already disabled.");
        put("clearlag.warning.on.ok", "Avviso di ClearLag attivato (anticipo: %ss).",
                "ClearLag warning enabled (lead time: %ss).");
        put("clearlag.warning.off.ok", "Avviso di ClearLag disattivato.",
                "ClearLag warning disabled.");
        put("clearlag.warning.delay.ok", "Anticipo dell'avviso di ClearLag impostato a %s secondi.",
                "ClearLag warning lead time set to %s seconds.");
        put("clearlag.warning.text.ok", "Testo dell'avviso di ClearLag aggiornato.",
                "ClearLag warning text updated.");
        put("clearlag.message.alreadyOn", "Il messaggio di pulizia di ClearLag è già attivo.",
                "ClearLag cleanup message is already enabled.");
        put("clearlag.message.alreadyOff", "Il messaggio di pulizia di ClearLag è già disattivato.",
                "ClearLag cleanup message is already disabled.");
        put("clearlag.message.on.ok", "Messaggio di pulizia di ClearLag attivato.",
                "ClearLag cleanup message enabled.");
        put("clearlag.message.off.ok", "Messaggio di pulizia di ClearLag disattivato.",
                "ClearLag cleanup message disabled.");
        put("clearlag.message.text.ok", "Testo del messaggio di pulizia di ClearLag aggiornato.",
                "ClearLag cleanup message text updated.");
        put("clearlag.minage.ok", "Età minima dei drop da rimuovere impostata a %s secondi.",
                "Minimum drop age set to %s seconds.");
        put("clearlag.err.interval",
                "Intervallo non valido: usa un valore tra %s e %s secondi oppure s/m/h/d (es. 30s, 5m, 1h, 1d).",
                "Invalid interval: use a value between %s and %s seconds or s/m/h/d (e.g. 30s, 5m, 1h, 1d).");
        put("clearlag.err.warning",
                "Anticipo dell'avviso non valido: usa un valore tra %s e %s secondi oppure s/m/h/d (es. 10s, 30s, 1m, 5m).",
                "Invalid warning lead time: use a value between %s and %s seconds or s/m/h/d (e.g. 10s, 30s, 1m, 5m).");
        put("clearlag.err.minage",
                "Età minima non valida: usa un valore tra %s e %s secondi oppure s/m/h/d (0 = tutti).",
                "Invalid minimum age: use a value between %s and %s seconds or s/m/h/d (0 = all).");
        put("clearlag.exclude.list.header", "Oggetti esclusi da ClearLag (%s):",
                "ClearLag excluded items (%s):");
        put("clearlag.exclude.list.empty", "Nessun oggetto escluso: tutti i drop vengono rimossi.",
                "No excluded items: all drops are removed.");
        put("clearlag.exclude.list.entry", "- %s", "- %s");
        put("clearlag.exclude.add.already", "L'oggetto '%s' è già escluso dalla pulizia.",
                "Item '%s' is already excluded from cleanup.");
        put("clearlag.exclude.add.ok", "Oggetto '%s' aggiunto alle esclusioni (totale: %s).",
                "Item '%s' added to exclusions (total: %s).");
        put("clearlag.exclude.remove.ok", "Oggetto '%s' rimosso dalle esclusioni (rimasti: %s).",
                "Item '%s' removed from exclusions (remaining: %s).");
        put("clearlag.exclude.remove.notFound", "L'oggetto '%s' non è tra le esclusioni.",
                "Item '%s' is not in the exclusions.");
        put("clearlag.worlds.alreadyAll", "ClearLag pulisce già in tutti i mondi.",
                "ClearLag already cleans all worlds.");
        put("clearlag.worlds.all.ok", "ClearLag pulirà in tutti i mondi.",
                "ClearLag will clean all worlds.");
        put("clearlag.worlds.add.already", "Il mondo '%s' è già incluso (mondi: %s).",
                "World '%s' is already included (worlds: %s).");
        put("clearlag.worlds.add.ok", "Mondo '%s' aggiunto ai mondi di ClearLag. Mondi: %s.",
                "World '%s' added to ClearLag worlds. Worlds: %s.");
        put("clearlag.worlds.remove.allWorlds",
                "ClearLag pulisce in tutti i mondi ('*'): per limitarlo usa prima /utils clearlag worlds add <dimensione>.",
                "ClearLag cleans all worlds ('*'): to restrict it, first use /utils clearlag worlds add <dimension>.");
        put("clearlag.worlds.remove.notFound", "Il mondo '%s' non è tra i mondi di ClearLag (mondi: %s).",
                "World '%s' is not among ClearLag worlds (worlds: %s).");
        put("clearlag.worlds.remove.ok", "Mondo '%s' rimosso dai mondi di ClearLag. Mondi: %s.",
                "World '%s' removed from ClearLag worlds. Worlds: %s.");
        put("clearlag.list.worldsAll", "tutti i mondi", "all worlds");
        put("clearlag.err.emptyText", "Il testo non può essere vuoto.", "Text cannot be empty.");
        put("clearlag.err.multiline", "Il testo non può contenere a capo.", "Text cannot contain line breaks.");
        put("clearlag.err.tooLong", "Testo troppo lungo (massimo %s caratteri).",
                "Text too long (maximum %s characters).");
        put("clearlag.err.pattern",
                "Pattern non valido: '%s' (usa un ID come minecraft:diamond, un tag come #minecraft:swords o una wildcard come *_sword).",
                "Invalid pattern: '%s' (use an ID like minecraft:diamond, a tag like #minecraft:swords or a wildcard like *_sword).");
        put("clearlag.err.unknownItem",
                "Oggetto o tag sconosciuto: '%s' (controlla l'ID; le wildcard sono sempre accettate).",
                "Unknown item or tag: '%s' (check the ID; wildcards are always accepted).");
        put("clearlag.err.maxExcluded",
                "Raggiunto il limite di %s oggetti esclusi: rimuovine uno prima di aggiungerne altri.",
                "Reached the limit of %s excluded items: remove one before adding more.");
        put("clearlag.err.invalidWorld", "Dimensione non valida: '%s' (esempio: minecraft:overworld).",
                "Invalid dimension: '%s' (example: minecraft:overworld).");
        put("clearlag.err.save", "Salvataggio di serverwelcome-clearlag.toml fallito (dettagli in console).",
                "Saving serverwelcome-clearlag.toml failed (details in console).");

        // Login (modulo login): autenticazione password, premium Mojang, gestione admin
        put("login.join.premiumOk", "Accesso premium verificato: bentornato %s!",
                "Premium login verified: welcome back %s!");
        put("login.join.login", "Benvenuto %s! Effettua il login con /login <password> per giocare. Hai %s secondi.",
                "Welcome %s! Log in with /login <password> to play. You have %s seconds.");
        put("login.join.loginPremium",
                "Benvenuto %s! Verifica premium non riuscita su questa connessione: effettua il login con /login <password>. Hai %s secondi.",
                "Welcome %s! Premium verification failed on this connection: log in with /login <password>. You have %s seconds.");
        put("login.join.register",
                "Benvenuto %s! Registra una password con /register <password> <conferma> per giocare (minimo %s caratteri). Hai %s secondi.",
                "Welcome %s! Register a password with /register <password> <confirm> to play (minimum %s characters). You have %s seconds.");
        put("login.needPlayer", "Questo comando può essere eseguito solo da un player.",
                "This command can only be run by a player.");
        put("login.alreadyAuthenticated", "Sei già autenticato.", "You are already logged in.");
        put("login.registered", "Registrazione completata: ora sei autenticato. Buon gioco!",
                "Registration complete: you are now logged in. Have fun!");
        put("login.loggedIn", "Login effettuato con successo. Buon gioco!", "Login successful. Have fun!");
        put("login.changed", "Password cambiata con successo.", "Password changed successfully.");
        put("login.err.exists", "Questo account è già registrato: usa /login <password>.",
                "This account is already registered: use /login <password>.");
        put("login.err.notRegistered", "Nessun account registrato: usa /register <password> <conferma>.",
                "No registered account: use /register <password> <confirm>.");
        put("login.err.passwordMismatch", "Le due password non coincidono.", "The two passwords do not match.");
        put("login.err.passwordLength", "La password deve avere tra %s e %s caratteri.",
                "Password must be between %s and %s characters long.");
        put("login.err.passwordUsername", "La password non può essere uguale al nome utente.",
                "The password cannot be the same as the username.");
        put("login.err.samePassword", "La nuova password deve essere diversa da quella attuale.",
                "The new password must be different from the current one.");
        put("login.err.wrongOldPassword", "Password attuale errata.", "Current password is wrong.");
        put("login.err.wrongPassword", "Password errata. Tentativi rimasti: %s.",
                "Wrong password. Attempts left: %s.");
        put("login.err.lockout", "Troppi tentativi falliti: riprova tra %s secondi.",
                "Too many failed attempts: try again in %s seconds.");
        put("login.lockout.kick", "Troppi tentativi di login falliti: riprova tra %s secondi.",
                "Too many failed login attempts: try again in %s seconds.");
        put("login.timeout.kick", "Tempo scaduto per il login: riconnettiti e usa /login o /register.",
                "Login timed out: reconnect and use /login or /register.");
        put("login.reminder",
                "Devi prima effettuare il login con /login <password> (oppure registrarti con /register <password> <conferma>).",
                "You must log in first with /login <password> (or register with /register <password> <confirm>).");
        put("login.err.mustLogin", "Devi prima effettuare il login.", "You must log in first.");
        put("login.err.save", "Salvataggio degli account Login fallito (dettagli in console).",
                "Saving Login accounts failed (details in console).");
        put("login.err.saveConfig", "Salvataggio di serverwelcome-login.toml fallito (dettagli in console).",
                "Saving serverwelcome-login.toml failed (details in console).");
        put("login.premium.info",
                "Per attivare l'accesso premium (verifica Mojang al prossimo accesso) esegui /premium confirm. Se l'account non è premium originale non farlo: rimarresti bloccato finché un admin non esegue /utils login unpremium <nome>.",
                "To enable premium login (Mojang verification on next join) run /premium confirm. Do not do it if the account is not originally premium: you would be locked out until an admin runs /utils login unpremium <name>.");
        put("login.premium.already", "L'account è già configurato come premium.",
                "The account is already set as premium.");
        put("login.premium.activated", "Account premium attivato: riconnettiti per la verifica Mojang.",
                "Premium account enabled: reconnect for Mojang verification.");
        put("login.premium.kick", "Account premium attivato: riconnettiti per la verifica Mojang.",
                "Premium account enabled: reconnect for Mojang verification.");
        put("login.premium.err.locked", "Devi prima effettuare il login.", "You must log in first.");
        put("login.premium.err.noAccount", "Prima registra una password con /register <password> <conferma>.",
                "First register a password with /register <password> <confirm>.");
        put("login.premium.onlineMode", "Il server è in online-mode: tutti gli account sono già verificati da Mojang.",
                "The server is in online-mode: all accounts are already verified by Mojang.");
        put("login.admin.settings",
                "Login: timer di autenticazione=%ss, blocco tentativi=%ss, tentativi massimi=%s, password=%s-%s caratteri",
                "Login: authentication timer=%ss, failed-attempt lockout=%ss, max attempts=%s, password=%s-%s characters");
        put("login.admin.timeout.ok",
                "Timer di login impostato a %s secondi: i player non autenticati verranno disconnessi allo scadere.",
                "Login timer set to %s seconds: unauthenticated players will be disconnected when it expires.");
        put("login.admin.lockoutSetting.ok", "Durata del blocco tentativi impostata a %s secondi.",
                "Failed-attempt lockout set to %s seconds.");
        put("login.admin.spawn.status",
                "Spawn di login: attivo in %s (%s, %s, %s) yaw=%s pitch=%s",
                "Login spawn: active in %s (%s, %s, %s) yaw=%s pitch=%s");
        put("login.admin.spawn.notSet",
                "Spawn di login: non impostato (i player non autenticati restano nel punto di join).",
                "Login spawn: not set (unauthenticated players stay at their join position).");
        put("login.admin.spawn.ok",
                "Spawn di login impostato in %s (%s, %s, %s) yaw=%s pitch=%s: i player non autenticati verranno portati qui e riportati alla loro posizione dopo login/registrazione.",
                "Login spawn set to %s (%s, %s, %s) yaw=%s pitch=%s: unauthenticated players will be brought here and returned to their position after login/registration.");
        put("login.admin.spawn.cleared",
                "Spawn di login disattivato: i player non autenticati restano nel punto di join.",
                "Login spawn disabled: unauthenticated players stay at their join position.");
        put("login.admin.spawn.err.playerOnly",
                "Per impostare lo spawn di login da console indica un player: /utils login spawn set <player>.",
                "To set the login spawn from the console specify a player: /utils login spawn set <player>.");
        put("login.err.timeout",
                "Timer di login non valido: usa un valore tra %s e %s secondi oppure s/m/h/d (es. 30s, 2m, 5m).",
                "Invalid login timer: use a value between %s and %s seconds or s/m/h/d (e.g. 30s, 2m, 5m).");
        put("login.err.lockoutSetting",
                "Durata del blocco non valida: usa un valore tra %s e %s secondi oppure s/m/h/d.",
                "Invalid lockout duration: use a value between %s and %s seconds or s/m/h/d.");
        put("login.admin.status", "Account %s: registrato=%s, premium=%s, ultimo accesso=%s, blocco=%s",
                "Account %s: registered=%s, premium=%s, last login=%s, lockout=%s");
        put("login.admin.lockout", "%s secondi", "%s seconds");
        put("login.admin.lastNever", "mai", "never");
        put("login.admin.reset.ok", "Password di %s resettata: dovrà registrare una nuova password al prossimo accesso.",
                "Password of %s reset: a new password will be required on next login.");
        put("login.admin.reset.premiumNote",
                "Attenzione: l'account è configurato come premium e si riconoscerà da solo al join; per forzare il login con password usa /utils login unpremium %s.",
                "Warning: the account is set as premium and will log in automatically on join; to force password login use /utils login unpremium %s.");
        put("login.admin.unpremium.ok", "Verifica premium rimossa per %s: al prossimo accesso servirà la password.",
                "Premium verification removed for %s: password required on next login.");
        put("login.admin.unpremium.already", "L'account %s non è configurato come premium.",
                "Account %s is not set as premium.");
        put("login.admin.notFound", "Account '%s' non trovato.", "Account '%s' not found.");
        put("login.admin.kickedReset",
                "La tua password è stata resettata da un amministratore: riconnettiti e registra una nuova password.",
                "Your password was reset by an administrator: reconnect and register a new password.");
        put("login.admin.kickedUnpremium",
                "La verifica premium è stata rimossa da un amministratore: riconnettiti e accedi con la password.",
                "Premium verification was removed by an administrator: reconnect and log in with your password.");

        // Custom Heads (modulo customheads, 0.26.0): menu teste vanilla con texture personalizzate
        put("customheads.title", "Custom Heads", "Custom Heads");
        put("customheads.tab.selected", "Categoria selezionata", "Selected category");
        put("customheads.tab.click", "Clicca per aprire questa categoria", "Click to open this category");
        put("customheads.head.loreCategory", "Categoria: %s", "Category: %s");
        put("customheads.head.loreClick", "Clicca per ottenere questa testa", "Click to get this head");
        put("customheads.page", "Pagina %s/%s", "Page %s/%s");
        put("customheads.page.prev", "Pagina precedente", "Previous page");
        put("customheads.page.next", "Pagina successiva", "Next page");
        put("customheads.info.category", "Categoria: %s", "Category: %s");
        put("customheads.info.count", "Teste in questa categoria: %s (totale: %s)",
                "Heads in this category: %s (total: %s)");
        put("customheads.info.hint", "Clicca una testa per riceverla; clicca le schede in alto per cambiare categoria.",
                "Click a head to get it; click the tabs above to switch category.");
        put("customheads.empty.title", "Nessuna testa in questa categoria", "No heads in this category");
        put("customheads.empty.lore", "Un admin può aggiungerne con /utils heads add",
                "An admin can add some with /utils heads add");
        put("customheads.given", "Hai ricevuto: %s", "You received: %s");
        put("customheads.giveDropped", "Inventario pieno: la testa è stata lasciata a terra.",
                "Inventory full: the head was dropped on the ground.");
        put("customheads.err.noPermission", "Non hai il permesso per usare Custom Heads (serverwelcome.customheads.use).",
                "You don't have permission to use Custom Heads (serverwelcome.customheads.use).");
        put("customheads.err.noCategories", "Nessuna categoria Custom Heads configurata.",
                "No Custom Heads categories configured.");
        put("customheads.err.disabled", "Il modulo Custom Heads è disattivato.",
                "The Custom Heads module is disabled.");
        put("customheads.err.unknownCategory", "Categoria '%s' inesistente. Disponibili: %s.",
                "Category '%s' does not exist. Available: %s.");
        put("customheads.err.categoryNotFound", "Categoria '%s' inesistente. Disponibili: %s.",
                "Category '%s' does not exist. Available: %s.");
        put("customheads.err.headNotFound", "Testa '%s' inesistente. Disponibili: %s.",
                "Head '%s' does not exist. Available: %s.");
        put("customheads.err.headExists", "Esiste già una testa con id '%s'.",
                "A head with ID '%s' already exists.");
        put("customheads.err.categoryExists", "Esiste già una categoria con id '%s'.",
                "A category with ID '%s' already exists.");
        put("customheads.err.invalidId", "Id non valido '%s': usa [a-z0-9_-], massimo 32 caratteri.",
                "Invalid ID '%s': use [a-z0-9_-], max 32 characters.");
        put("customheads.err.invalidName", "Nome non valido: vuoto o più di %s caratteri.",
                "Invalid name: empty or longer than %s characters.");
        put("customheads.err.invalidTexture",
                "Texture non valida: usa il valore Base64 della proprietà textures, un URL http(s) dell'immagine o l'hash della texture Mojang.",
                "Invalid texture: use the Base64 value of the textures property, an http(s) image URL or the Mojang texture hash.");
        put("customheads.err.invalidIcon", "Oggetto icona non valido '%s' (es. minecraft:apple, minecraft:chest).",
                "Invalid icon item '%s' (e.g. minecraft:apple, minecraft:chest).");
        put("customheads.err.categoryNotEmpty",
                "Impossibile rimuovere la categoria: contiene %s teste (spostale o rimuovile prima).",
                "Cannot remove the category: it contains %s heads (move or remove them first).");
        put("customheads.err.lastCategory", "Impossibile rimuovere l'ultima categoria: deve restarne almeno una.",
                "Cannot remove the last category: at least one must remain.");
        put("customheads.err.categoryLimit",
                "Limite di %s categorie raggiunto (le schede del menu stanno in una riga).",
                "Limit of %s categories reached (menu tabs fit in one row).");
        put("customheads.err.headLimit", "Limite di %s teste raggiunto.",
                "Limit of %s heads reached.");
        put("customheads.err.saveFailed",
                "Salvataggio di serverwelcome-customheads.toml fallito: %s (dati precedenti mantenuti, dettagli in console).",
                "Saving serverwelcome-customheads.toml failed: %s (previous data kept, details in console).");
        put("customheads.err.playerNotFound", "Player non trovato o non online.",
                "Player not found or not online.");
        put("customheads.err.generic", "Operazione Custom Heads non riuscita.", "Custom Heads operation failed.");
        put("customheads.admin.added", "Testa '%s' (%s) aggiunta alla categoria '%s'.",
                "Head '%s' (%s) added to category '%s'.");
        put("customheads.admin.removed", "Testa '%s' rimossa.", "Head '%s' removed.");
        put("customheads.admin.renamed", "Testa '%s' rinominata: %s.", "Head '%s' renamed: %s.");
        put("customheads.admin.textureSet", "Texture della testa '%s' aggiornata.",
                "Texture of head '%s' updated.");
        put("customheads.admin.categorySet", "Testa '%s' spostata nella categoria '%s'.",
                "Head '%s' moved to category '%s'.");
        put("customheads.admin.given", "Testa '%s' data a %s.", "Head '%s' given to %s.");
        put("customheads.admin.listHeader", "Teste custom (%s) in %s categorie:",
                "Custom heads (%s) in %s categories:");
        put("customheads.admin.listEmpty",
                "Nessuna testa configurata. Aggiungine una con /utils heads add <id> <categoria> <texture> (poi /utils heads rename <id> <nome...>).",
                "No heads configured. Add one with /utils heads add <id> <category> <texture> (then /utils heads rename <id> <name...>).");
        put("customheads.admin.listEmptyCategory", "Nessuna testa nella categoria '%s'.",
                "No heads in category '%s'.");
        put("customheads.admin.listEntry", "- %s | %s | categoria=%s | texture=%s",
                "- %s | %s | category=%s | texture=%s");
        put("customheads.admin.infoTitle", "Testa '%s':", "Head '%s':");
        put("customheads.admin.infoEntry", "  %s = %s", "  %s = %s");
        put("customheads.field.id", "id", "id");
        put("customheads.field.name", "nome", "name");
        put("customheads.field.category", "categoria", "category");
        put("customheads.field.texture", "texture (URL)", "texture (URL)");
        put("customheads.field.textureValue", "texture (Base64)", "texture (Base64)");
        put("customheads.admin.categoryListHeader", "Categorie Custom Heads (%s):",
                "Custom Heads categories (%s):");
        put("customheads.admin.categoryEntry", "- %s | %s | icona=%s | teste=%s",
                "- %s | %s | icon=%s | heads=%s");
        put("customheads.admin.categoryAdded", "Categoria '%s' (%s) aggiunta.",
                "Category '%s' (%s) added.");
        put("customheads.admin.categoryRenamed", "Categoria '%s' rinominata: %s.",
                "Category '%s' renamed: %s.");
        put("customheads.admin.categoryIconSet", "Icona della categoria '%s' impostata su %s.",
                "Icon of category '%s' set to %s.");
        put("customheads.admin.categoryRemoved", "Categoria '%s' rimossa.", "Category '%s' removed.");
        put("customheads.admin.categoryMoved", "Categoria '%s' spostata in posizione %s.",
                "Category '%s' moved to position %s.");
        put("customheads.admin.reloaded", "Custom Heads ricaricate: %s teste in %s categorie.",
                "Custom Heads reloaded: %s heads in %s categories.");
        put("customheads.admin.reloadFailed", "Reload Custom Heads fallita: %s (mantengo i dati precedenti).",
                "Custom Heads reload failed: %s (previous data kept).");
    }
}
