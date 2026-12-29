# Changelog — Server Utils

Mod NeoForge server-only per ArcLight 1.21.11 (Minecraft 1.21.11, NeoForge 21.11.42, Java 21).
Versione in `gradle.properties` (`mod_version`); artefatto in `build/libs/serverutils-<version>.jar`.

## [0.14.0] — 2026-12-29 — Negozio: restyling visivo (tema scuro, schede colorate, offerte centrate)

### Modificato
- **`ShopMenu`** (stessa logica di click/acquisto, solo presentazione):
  - sfondo scuro (vetro nero) al posto del riempimento grigio; cornice ciano nelle colonne 0 e 8 dell'area offerte (righe 1-4) e due accenti ciano affiancati allo slot del saldo (48 e 50); titolo del negozio in oro;
  - riga superiore: schede delle categorie attive a sinistra come **vetro colorato distintivo** (`ShopCategory.activePane()`: azzurro per Kit, verde lime per Case, magenta per TPA) se selezionate, vetro grigio se inattive; nome oro in grassetto con prefisso "» " e lore "Categoria selezionata" per quella attiva, nome grigio e lore "Clicca per aprire questa categoria" per le altre (niente più glint); separatore ciano dopo l'ultima scheda, icona della categoria attiva al centro (slot 4, non cliccabile: chest/letto/perla) e cornice ciano nell'ultimo slot;
  - offerte **centrate** nell'area contenuti (righe 1-4, colonne 1-7) con `layoutSlots(count)`: 1 offerta al centro, 2-7 in una riga centrata, fino a 28 nella griglia 4x7; prima erano allineate in alto a sinistra.
- **`ShopCategory`**: nuovo campo `activePane` (vetro colorato della scheda attiva) con getter `activePane()`; nessun cambiamento a offerte, acquisti, comandi o dati salvati.

### Test (server 0.14.0 + client reale, finestra 854x480, gui scale auto)
- Screenshot prima/dopo delle tre schede (Kit, Case, TPA) con click reali del mouse sulle schede; nessun errore server/client; `/utils info` riporta `Server Utils v0.14.0`; stato utente invariato (Dev `[Admin] [VIP]`, saldo, case, warp, kit, moduli 10/10, `debug=false`).

## [0.13.0] — 2026-12-29 — Permessi multi-gruppo: gruppi principali e aggiuntivi gestibili da comando

### Aggiunto
- **Gruppi principali e gruppi aggiuntivi** (`GroupsConfig.GroupType`: `primary` | `secondary`; `type` opzionale in `serverwelcome-groups.toml`, default `primary` per compatibilità con i file esistenti):
  - ogni player ha **un gruppo principale** (`serverwelcome:group`, come prima: dà i comandi/permessi base e la parola `{rank}` del prefisso) e **più gruppi aggiuntivi** (`serverwelcome:addon_groups`, compound `id → 1b` dentro `PlayerPersisted`), che si sommano al principale: i permessi effettivi sono l'unione di principale + aggiuntivi (`InternalGroups.has`, `effectivePermissions`, `grantingGroupId`) e le etichette dei gruppi aggiuntivi vengono accodate al prefisso.
  - Un player può quindi essere ad esempio principale `admin` e aggiuntivo `vip`: mantiene tutti i comandi admin e ottiene i permessi/etichetta del gruppo `vip`.
- **Prefisso aggiuntivo**: nuova chiave `prefix.addonFormat` in `serverwelcome-common.toml` (default `§b[{addon}] §f`, placeholder `{addon}` = displayName del gruppo secondario, `{player}`; vuoto = nessuna etichetta). `PrefixManager.buildPrefixText` = prefisso principale + etichette dei gruppi aggiuntivi in ordine di config; funziona con override, modalità `scoreboard`/`events`; disattivando il modulo `perms` le etichette aggiuntive non vengono mostrate (come già per `{rank}`).
- **Nuovi comandi admin** (sotto `/utils group ...`, modulo `perms` attivo, `canAdmin`):
  - `/utils group list` — elenco gruppi con tipo (principale/secondario), displayName e permessi;
  - `/utils group create <id> <primary|secondary> [displayName...]` — crea un gruppo vuoto (id `[a-z0-9_-]`, max 32; displayName default = id);
  - `/utils group delete <gruppo>` — elimina un gruppo (rifiuta gruppo predefinito o usato come principale da player online; rimuove il gruppo dagli aggiuntivi dei player online e aggiorna il prefisso);
  - `/utils group add <player> <gruppo>` / `/utils group remove <player> <gruppo>` — aggiunge/rimuove un gruppo secondario (rifiuta gruppi principali con `add`; messaggi per già presente/assente);
  - `/utils group type <gruppo> <primary|secondary>` — cambia tipo (non rende secondario il gruppo predefinito o il principale di player online);
  - `/utils group perm add|remove <gruppo> <permesso>` — aggiunge/rimuove un permesso (validazione `[A-Za-z0-9_.:-]{1,128}`; suggerimenti `serverwelcome.admin`, `serverwelcome.bypass.interaction`, `serverwelcome.warps.admin`, `serverwelcome.warps.use`; refresh dell'albero comandi dei player online per i nodi che sbloccano comandi);
  - `/utils group set <player> <gruppo>` ora accetta solo gruppi principali; `/utils group get <player>` mostra gruppo principale, gruppi aggiuntivi ed elenco dei permessi effettivi.
- **Persistenza e file**: `GroupsConfig.save` riscrive `serverwelcome-groups.toml` in formato standard (header + `[[perms.groups]]` con `id`, `displayName`, `type`, `permissions`), con backup/ripristino automatico in caso di errore in `ConfigManager.writeGroupsAndReload`; i comandi di modifica gruppi aggiornano la memoria e l'albero comandi; default file aggiornato con `member` primary, `vip` secondary, `admin` primary.
- **Validazioni**: `perms.defaultGroup` deve essere un gruppo principale (avviso in `ServerWelcomeConfig.validate` e nessuna assegnazione al join se secondario/inesistente); `PermissionManager.hasPermission` logga il gruppo (principale o aggiuntivo) che concede il permesso; `PermissionNodes` e tutti i controlli esistenti (`canAdmin`, `canBypassInteraction`, warps) usano automaticamente l'unione dei gruppi.
- **Backup**: creato `backup-pre-permessi-20261229-1612/` nella root del progetto (sorgenti, config, jar 0.12.0, snapshot playerdata, `RESTORE.md`) e tag git `backup/pre-permessi-0.12.0` sul commit `830b6a6`.

### Test (server 0.13.0 + client reale)
- Migrazione live: `group set Dev admin`, `group type vip secondary`, `group add Dev vip` → Dev principale `admin` + aggiuntivo `vip`, prefisso `[Admin] [VIP]`; con `deop Dev` e riconnessione: `admin=true` concesso dal gruppo `admin`, `bypassInteraction=true` concesso dal gruppo aggiuntivo `vip`, comandi admin presenti; rimosso `vip` → `bypassInteraction=false`; ripristinato `vip` e `op Dev`.
- Gruppi temporanei: `create` primary/secondary (con displayName e colori), `perm add/remove` (duplicati/mancanti/invalidi), `type` primary/secondary, `displayname` su secondario (aggiorna prefisso), `add/remove`, `delete` con cleanup automatico dell'aggiuntivo online; errori: id esistente/invalido (`bad.id`), `set` su secondario, `add` su principale, `remove` mancante, `delete` su predefinito o principale in uso, `type secondary` su predefinito o principale in uso; `group list`/`group get` verificati.
- Bug trovato e corretto durante i test: `group.set.secondary` e `group.add.primary` avevano 2 segnaposto `%s` ma 1 argomento (`Format specifier '%s'`), corretti e ritestati.
- Persistenza dopo restart: aggiuntivo `tests` (`serverwelcome:addon_groups: {tests: 1b}`) e prefisso con etichetta mantenuti; `group delete tests` rimuove l'aggiuntivo da Dev e la chiave `addon_groups`; configurazione finale ripristinata: Dev principale `admin` + aggiuntivo `vip`, prefisso `[Admin] [VIP]`, OP livello 4, `debug=false`.

## [0.12.0] — 2026-12-29 — Suoni vanilla di feedback

### Aggiunto
- **`sound/SoundService`**: suoni di feedback solo con suoni **vanilla** di Minecraft (nessun asset o registrazione lato client), riprodotti dal server con `Level.playSound` alla posizione del player; gestisce sia `SoundEvent` sia `Holder.Reference<SoundEvent>` (in 1.21.11 `UI_BUTTON_CLICK`, `NOTE_BLOCK_BASS`, `NOTE_BLOCK_PLING` sono Holder).
- **Config `[sounds]`** in `serverwelcome-common.toml`: `enabled = true` (attiva/disattiva tutti i suoni della mod) e `volume = 1.0` (moltiplicatore 0..2; 0 = muto). Hot reload FML.
- **Suoni applicati**:
  - teletrasporti (Homes, Warps, TPA): avvio attesa `enderman.teleport` (pitch alto), completato `player.teleport`, annullato `note_block.bass` (pitch basso); errore prima del teletrasporto (es. saldo warp insufficiente al completamento) `villager.no`;
  - negozio: click sulle schede `ui.button.click`, acquisto riuscito `player.levelup`, errore/offerta non disponibile `villager.no`; kit: riscatto `item.pickup`, acquisto `player.levelup`, errori `villager.no`;
  - case: impostata/aggiornata `experience.orb.pickup`, eliminata `note_block.bass`, errori `villager.no`;
  - warp (comandi admin): creato/aggiornato/prezzo `experience.orb.pickup`, eliminato `note_block.bass`, errori `villager.no`; uso warp: errori `villager.no`, teletrasporto gestito dal motore;
  - TPA: richiesta inviata `experience.orb.pickup`, ricevuta `note_block.pling`, accettata (destinatario) `villager.yes`, rifiutata `note_block.bass`, annullata/scaduta `note_block.bass`, errori `villager.no`;
  - moduli: enable/disable riuscito `player.levelup`, già nello stato `ui.button.click`, errori `villager.no`.
- **Debug**: con `integration.debug=true` ogni suono viene loggato (`Suono: <player> -> <sound id> (vol=..., pitch=...)`) per verifica.

## [0.11.0] — 2026-12-29 — Teleportazione (Homes, Warps, TPA) e negozio generico

### Aggiunto
- **Modulo `teleportation`** con tre sottomoduli indipendenti: `homes`, `warps`, `tpa` (`module/ModuleId` con gerarchia padre/sottomodulo, `ModuleManager` con stato salvato vs effettivo, `ModulesConfig` con migrazione automatica delle nuove chiavi, `/utils module list` con sottomoduli indentati). Disattivare `teleportation` disattiva tutti i sottomoduli preservandone lo stato; disattivare un sottomodulo non tocca gli altri; un sottomodulo non si attiva col padre spento; `homes`/`warps`/`tpa` hanno dipendenza opzionale da `economy`.
- **Motore teletrasporti** (`teleport/TeleportService`, `TeleportDestination`): delay via `ServerTickEvent.Post`, annullamento su movimento/danno/logout/disattivazione modulo secondo config, cross-dimension, pagamento warp solo al completamento (`beforeTeleport`), un solo teletrasporto in attesa per player.
- **Homes** (`teleport/homes/HomeManager`, `Home`, `command/HomesCommands`): `/sethome [nome]`, `/home [nome]`, `/delhome [nome]`, `/homes`; case multiple per player in `PlayerPersisted` (`serverwelcome:homes`), sblocco permanente (`serverwelcome:homes:unlocked`) e slot extra (`serverwelcome:homes:bonus`), config `teleportation.homes.*` (defaultAvailable, initialHomes, maxHomes, unlockCost, slotUpgradeCost/Step, delay, cooldown, cancelOnMove/Damage/Logout, crossDimension).
- **Warps** (`teleport/warps/WarpManager`, `Warp`, `config/WarpsConfig`, `command/WarpsCommands`): `/warp [nome]`, `/warps`, `/setwarp <nome>`, `/delwarp <nome>`, admin `/utils warp list|setprice <warp> <prezzo>`; warp globali in `config/serverwelcome-warps.toml` (dimensione, coordinate, prezzo individuale); permessi `serverwelcome.warps.admin` (gestione, oltre a `serverwelcome.admin`) e `serverwelcome.warps.use` (uso quando `defaultAvailable=false`); prezzi con `EconomyManager` (addebito solo a teletrasporto riuscito); config `teleportation.warps.*` (defaultAvailable, delay, cooldown, cancelOnMove/Damage/Logout); `/utils reload` ricarica anche i warp.
- **TPA** (`teleport/tpa/TpaManager`, `command/TpaCommands`): `/tpa <player>`, `/tpaccept [player]`, `/tpdeny [player]`, `/tpcancel`; richieste con scadenza (`requestExpireSeconds`), una sola richiesta in uscita per player, notifiche IT/EN, rifiuto/scadenza/annullamento, teletrasporto del richiedente nella posizione corrente del destinatario dopo il delay (annullabile su movimento/danno/logout/disconnessione destinatario/modulo spento), cooldown dopo il successo; sblocco permanente (`serverwelcome:tpa:unlocked`) e potenziamenti cooldown (`serverwelcome:tpa:cooldown_upgrades`); config `teleportation.tpa.*` (defaultAvailable, unlockCost, baseCooldownSeconds, cooldownUpgradeCost/Step, cooldownUpgradeStepSeconds, maxCooldownUpgrades, minCooldownSeconds, teleportDelaySeconds, requestExpireSeconds, cancelOnMove/Damage/Logout).
- **Negozio generico** (`shop/ShopCategory`, `ShopOffer`, `ShopCatalog`, `ShopMenu`, `command/ShopCommands`): sostituisce il negozio solo-kit con categorie a schede (`kits`, `homes`, `tpa`, estensibile con nuove costanti) e offerte (`kit:<id>`, `homes_unlock`, `homes_slot`, `tpa_unlock`, `tpa_cooldown`); `/shop` apre la GUI, `/shop buy <offerta>` usa lo stesso percorso d'acquisto del click; `/serverkits` apre la scheda Kit; acquisti validati server-side dai gestori (`PurchaseResult`: già posseduto, slot/livello massimo, saldo insufficiente, economia o modulo disattivato), integrazione con `EconomyManager`; icone/lore con stato, prezzi crescenti e "Economia disattivata" quando il modulo è spento.
- **Permessi**: nuovi `PermissionNode` `serverwelcome.warps.admin` e `serverwelcome.warps.use` registrati in `PermissionGatherEvent.Nodes`.
- **Messaggi IT/EN** per negozio, case, warp, TPA, moduli; `/utils help` e `/utils info` aggiornati (nuovi comandi, stato teleportazione/case/warp/tpa).

### Modificato
- `ConfigManager.initialize` inizializza anche i warp; `reloadFromCommand` ricarica moduli e warp; `ServerWelcomeMod` registra i listener di `TeleportService` e `TpaManager`; `ServerWelcomeCommands` registra i comandi pubblici di case/warp/TPA/negozio e il nodo admin `/utils warp`.
- Rimosso `kit/KitShopMenu` (sostituito da `shop/ShopMenu`).

## [0.10.0] — 2026-12-29 — Sistema modulare (moduli attivabili/disattivabili)

### Aggiunto
- **Moduli** (`module/ModuleId`, `module/ModuleManager`, `config/ModulesConfig`, file `config/serverwelcome-modules.toml`): ogni funzione principale di Server Utils è un modulo indipendente — `welcome` (dialog di benvenuto), `prefix` (prefisso), `perms` (gruppi interni e permessi), `interaction` (restrizioni interazione), `economy` (economia), `kits` (kit) — attivo di default.
- **Comandi admin** (sempre disponibili, anche con tutti i moduli disattivati): `/utils module list`, `/utils module enable <modulo>`, `/utils module disable <modulo>` (alias `/serverutils`, `/serverwelcome`); suggerimenti dei moduli; messaggi IT/EN. Ogni modifica è salvata subito in `serverwelcome-modules.toml` e applicata in tempo reale (prefisso riapplicato/rimosso, timer economia azzerato, albero comandi dei player online aggiornato con `Commands.sendCommands`).
- **Dipendenze**: supporto a dipendenze obbligatorie (attivazione bloccata se mancano; disattivazione bloccata se un modulo attivo le richiede) e opzionali (il modulo si adatta). I moduli attuali non hanno dipendenze obbligatorie; `kits` dipende in modo opzionale da `economy`.
- **Adattamento dei kit senza economia**: con `economy` disattivata restano disponibili i kit gratuiti e i permanenti già sbloccati; acquisto/sblocco dei kit a pagamento rifiutati con messaggio dedicato, listino con nota "[economia disattivata]", negozio GUI con icona "Economia disattivata" al posto del saldo e lore "Non disponibile: economia disattivata" sui kit a pagamento non sbloccati. Saldi, sblocchi permanenti e configurazione restano intatti e tornano operativi riattivando `economy`.
- **Adattamento di tutti i sistemi**: con un modulo disattivato i suoi comandi escono dall'albero dei comandi (gating `requires` su ogni nodo), i listener non fanno nulla, il join salta la fase relativa, `/utils help` mostra solo i comandi dei moduli attivi, `/utils info` mostra funzioni effettive e riga `Moduli: ... (N/6 attivi)`. Disattivare `perms` non toglie i permessi via gruppo interno (un admin senza OP non resta bloccato) e non cancella i gruppi salvati; disattivare `prefix` rimuove il prefisso dai player online e lo ripristina alla riattivazione.
- **Persistenza**: gli stati dei moduli sono salvati in `serverwelcome-modules.toml` e ricaricati all'avvio e con `/utils reload` (in caso di errore di lettura vengono mantenuti gli stati precedenti); nessun dato o configurazione viene modificato dalla disattivazione.

## [0.9.0] — 2026-12-29 — Rebranding Server Utils, comando /utils, help e info

### Modificato
- **Nome della mod**: display name "Server Utils" (`mod_name` in `gradle.properties`, descrizione e artefatto `serverutils-<version>.jar`); prefisso dei messaggi `[Server Utils]`; log di avvio "Server Utils caricato..." (il mod id interno `serverwelcome`, i file `serverwelcome-*.toml`, le chiavi dati `serverwelcome:*`, i nodi permesso `serverwelcome.admin`/`serverwelcome.bypass.interaction` e il package restano invariati per compatibilità con i dati/config esistenti).
- **Comando amministrativo rinominato**: il comando principale è ora **`/utils`** (corto); alias `/serverutils` e `/serverwelcome` (legacy, stessa albero di comandi). I riferimenti nei messaggi (`/utils prefix clear ...`, `/utils kit set ...`) e nei commenti dei file generati sono aggiornati.
- **Permessi**: `help` e `info` sono pubblici; tutti gli altri sottocomandi (`reload`, `welcome`, `prefix`, `group`, `interaction`, `economy`, `kit`) richiedono `canAdmin` sul rispettivo nodo (gruppo `serverwelcome.admin` → OP level 2 → `PermissionAPI`).

### Aggiunto
- `/utils info` (alias `/serverutils info`, `/serverwelcome info`): nome "Server Utils", versione (letta da FML), versione NeoForge, stato di caricamento (mod/config/kit), stato delle funzioni (benvenuto, prefisso e modalità, gruppi, restrizioni, economia, kit) ed elenco comandi principali. Testi IT/EN.
- `/utils help` (alias `/serverutils help`, `/serverwelcome help`): elenco dei comandi pubblici (`/balance`, `/serverkits`) e, solo per chi ha il permesso admin, l'elenco dei comandi admin; alias indicati. Testi IT/EN.

## [0.8.0] — 2026-12-29 — Kit system

### Aggiunto
- **Kit** (`kit/KitManager`, `kit/Kit`, `kit/KitType`, `config/KitsConfig`, file `config/serverwelcome-kits.toml`):
  - **Creazione da inventario** (admin): `/serverwelcome kit create <id> [nome...]` salva tutti gli oggetti non vuoti dell'inventario di chi esegue il comando (inventario, armatura, mano secondaria) come kit gratuito; `/serverwelcome kit replace <id>` aggiorna gli oggetti; `/serverwelcome kit delete <id>`; `/serverwelcome kit displayname <id> <nome...>`; `/serverwelcome kit set <id> free|permanent <prezzo>|single <prezzo>`; `/serverwelcome kit list`; `/serverwelcome kit give <player> <id>`.
  - Gli oggetti sono salvati come SNBT (`ItemStack.CODEC` con `RegistryOps`/`NbtOps`) in `serverwelcome-kits.toml`: componenti, incantesimi, nomi, NBT e item moddati vengono preservati.
  - **Riscatto da comando** (nessun conflitto con `/kit` di altri mod): `/serverkits` (o `/serverkits shop`) apre il negozio GUI; `/serverkits list` elenca i kit con tipo/prezzo/stato; `/serverkits claim <kit>` riscatta kit gratuiti e permanenti sbloccati; `/serverkits buy <kit>` fa la stessa cosa del click nel negozio (riscatta o acquista).
  - **Negozio GUI** (`kit/KitShopMenu`, cassa vanilla 9x6 senza mod client): fino a 28 kit con icona (primo oggetto del kit), nome e lore con tipo/prezzo/stato; slot centrale con il saldo; click su un kit = riscatto/acquisto; ogni altro click è bloccato (nessun item può essere preso o spostato).
  - **Tipi di acquisto** con l'economia esistente (`serverwelcome:balance`):
    - `free`: gratuito, riscattabile sempre;
    - `permanent`: si paga una volta (prezzo > 0), resta sbloccato per sempre (stato in `PlayerPersisted` → `serverwelcome:kits`), riscattabile quando si vuole da comando o GUI;
    - `single`: si paga ogni volta (prezzo > 0), ogni acquisto consegna il kit una volta; per riceverlo di nuovo bisogna riacquistarlo.
    - Primo acquisto di un `permanent` e ogni acquisto `single` consegnano subito gli oggetti; saldo insufficiente → nessun addebito e messaggio; oggetti in eccesso fatti cadere ai piedi se l'inventario è pieno.
  - Messaggi IT/EN (lingua del client) per negozio, riscatto, acquisto ed errori; log del server in italiano; suggerimenti dei kit esistenti nei comandi.

## [0.7.0] — 2026-12-29 — Economia (estensione richiesta)

### Aggiunto
- **Economia** (`economy/EconomyManager`, sezione `[economy]` di `serverwelcome-common.toml`):
  - saldo per player salvato in `PlayerPersisted` (`serverwelcome:balance`), arrotondato a 2 decimali, mai sotto 0; simbolo configurabile (`currencySymbol`, default `$`); saldo iniziale al primo join (`startingBalance`, default `0`).
  - **Guadagno per tempo giocato**: ogni `playtimeRewardIntervalSeconds` secondi (default 300, `0` = disattivato) accredita `playtimeRewardAmount` (default `10.0`) a tutti i player online.
  - **Guadagno per kill**: `LivingDeathEvent`; qualsiasi mob (`Mob`, vanilla o moddato) ucciso da un player dà `mobKillReward` (default `2.0`); un player ucciso da un altro player dà `playerKillReward` (default `25.0`); le entità viventi non-mob (es. armor stand) e l'auto-kill non danno nulla; funziona anche con proiettili/frecce (entità causante = shooter).
- **Comando `/balance`** (alias `/bal`, `/money`) per tutti: mostra il proprio saldo; `/balance <player>` (permesso admin) mostra quello di un altro player. Testi in italiano/inglese in base alla lingua del client.
- **Comandi admin** sotto `/serverwelcome economy` (permesso `serverwelcome.admin`):
  - `list` — mostra le impostazioni correnti;
  - `interval <secondi>` — ogni quanto dare la ricompensa per il tempo giocato (0–86400, 0 = disattivata);
  - `playreward <importo>` — quanto dare per ogni intervallo di gioco;
  - `mobreward <importo>` — ricompensa per kill di mob;
  - `playerreward <importo>` — ricompensa per kill di player;
  - `give|take|set <player> <importo>` — gestione manuale del saldo (con controllo saldo sufficiente per `take`).
  - Le modifiche vengono salvate subito in `serverwelcome-common.toml` (commenti preservati) e applicate immediatamente.
- **Notifica privata del guadagno** (`economy.notifyEarnings`, default `true`): quando un player guadagna (tempo giocato, kill di mob o player, accredito admin `economy give`) riceve un messaggio di chat **solo a lui** nella sua lingua, es. `You earned +$2.00 for killing Zombie. Balance: $12.00.` / `Hai guadagnato +$2.00 per aver ucciso Zombie. Saldo: $12.00.`; con `notifyEarnings=false` nessun messaggio privato.
- Localizzazione IT/EN anche per `/balance` e per le risposte dei comandi economia.

## [0.6.0] — 2026-12-29 — Release candidata per test ArcLight (Fase 6)

### Aggiunto
- **Configurazione** in due file generati al primo avvio:
  - `config/serverwelcome-common.toml` (`ModConfigSpec` COMMON): `[welcome]`, `[prefix]`, `[perms]`, `[interaction]`, `[integration]`, con validazione e avvisi;
  - `config/serverwelcome-groups.toml` (`[[perms.groups]]`: `id`, `displayName`, `permissions`), con fallback sui gruppi precedenti in caso di TOML non valido.
- **Gruppi e permessi interni** (senza LuckPerms): assegnazione del gruppo di default al join (`firstJoinOnly` / ensure group), `serverwelcome:group` e `serverwelcome:initialized` in `PlayerPersisted`, nodi NeoForge `serverwelcome.admin` e `serverwelcome.bypass.interaction`, fallback gruppo interno → OP level 2 → `PermissionAPI`.
- **Prefisso** davanti al nome: modalità `scoreboard` (team `sw_<uuid>`, tab list + nametag + chat vanilla) o `events` (`TabListNameFormat`, `NameFormat`, `ServerChatEvent` opzionale per il corpo del messaggio); placeholder `{player}`, `{rank}`, colori legacy `§`/`&`; override per player; refresh su join, comandi, reload e hot reload.
- **Dialog di benvenuto** vanilla (`NoticeDialog`) dopo `delayTicks`: testi con `{player}`/`{server}`, `firstJoinOnly` con flag `serverwelcome:welcomed`, fallback in chat su errore, comando `/serverwelcome welcome <player>`.
- **Restrizioni di interazione in survival**: blocchi (ID, tag `#minecraft:beds`, wildcard `*_bed`) ed entità (`item_frame`, `glow_item_frame`, wildcard); cancel + `InteractionResult.FAIL`; bypass `serverwelcome.bypass.interaction`; opzioni `preventBreakingBlockedBlocks`/`preventAttackingBlockedEntities`; messaggio in action bar o chat.
- **Comandi admin** (tutti sotto `/serverwelcome`, protetti da `serverwelcome.admin` / OP level 2):
  - `reload`, `welcome <player>`;
  - `group get <player>`, `group set <player> <group>`, `group displayname <group> <nome...>` (rinomina la parola di `{rank}`, es. `[Novizio]`);
  - `prefix set <player> <testo...>`, `prefix clear <player>`;
  - `interaction list`, `interaction block add|remove <id|#tag|wildcard>`, `interaction entity add|remove <id|wildcard>` (salvataggio immediato in `serverwelcome-common.toml`, validazione contro i registri).
- **Localizzazione IT/EN dei testi ai player** in base alla lingua del client (`it_*` → italiano, `en`, `en_*` → inglese; altre lingue → italiano):
  - dialog di benvenuto: `titleEnglish`, `bodyEnglish`, `buttonEnglish` (vuoti → usano `title`/`body`/`button`);
  - messaggio restrizioni: `messageEnglish` (vuoto → usa `message`);
  - risposte dei comandi integrate (italiano/inglese); console e command block usano l'italiano; i log del server restano in italiano.
- **Debug**: `integration.debug = true` logga le decisioni (join, permessi effettivi, prefisso, dialog, interazioni, reload).

### Corretto
- Dati del player salvati dentro `PlayerPersisted` (`NeoForgeData.PlayerPersisted`): sopravvivono a morte/respawn e uscita dall'End (prima le chiavi alla radice andavano perse al respawn).
- `defineInList` con `List.of(...)`: evitato il `NullPointerException` all'avvio quando la chiave manca nel file.
- API Minecraft 1.21.11: `Permissions.COMMANDS_GAMEMASTER` al posto di `hasPermission(int)`, `player.level().getServer()`, `PlayerTeam#setPlayerPrefix`, gamerule namespacizzati.
- Prefisso: nessun doppio prefisso passando tra `scoreboard` ed `events` o disabilitando il prefisso (cache `displayName`/tab list ricalcolate e team `sw_<uuid>` rimosso).
- Hot reload di `serverwelcome-common.toml` (thread del FileWatcher): il refresh del prefisso viene schedulato sul thread server.

### Sicurezza
- Tutti i sottocomandi `/serverwelcome ...` richiedono il permesso admin (nodo radice `requires(canAdmin)`): gruppo interno `serverwelcome.admin` → OP level 2 → `PermissionAPI`; console/command block passano dal permesso del command source. Un player senza permesso non vede il comando e non può modificare configurazione, gruppi, prefissi o restrizioni.
- I gruppi di default (`member`, `vip`) non hanno `serverwelcome.admin`; `vip` ha solo il bypass delle restrizioni.
- Validazione di tutti gli input dei comandi (gruppi esistenti, lunghezza nome visualizzato, pattern blocchi/entità validati contro i registri, rollback del file gruppi in caso di errore).

### Limiti noti / da verificare
- Test sul server ArcLight 1.21.11 reale e `compatibility.forward-permission` (`true`/`false`/`reverse`): Fase 7.
- Resa visiva di tab list/nametag e chat in modalità `events` (`ServerChatEvent`), fallback chat del dialog e opzioni `preventBreakingBlockedBlocks`/`preventAttackingBlockedEntities`: da provare a schermo.
- Il gruppo interno non è visibile ai plugin Bukkit: serve il bridge opzionale (Fase 9).
- L'inglese è la seconda lingua integrata: eventuali altre lingue usano i testi predefiniti (italiano).

## [0.1.0] — Fase 0-1
- Scheletro del progetto NeoForge 1.21.11 server-only (`@Mod(dist = DEDICATED_SERVER)`, nessun payload di rete, nessun `displayTest`), configurazione di base, `/serverwelcome reload`, coda dei join con task ritardato.
