# Piano e Pipeline di Lavoro

Stime indicative per **1 sviluppatore**, ambiente di test locale incluso. Il test su server ArcLight reale è una fase separata.

## Obiettivo finale (MVP)

Mod NeoForge **server-only** per ArcLight 1.21.11 che gestisce:

1. Dialog di benvenuto (UI vanilla).
2. Prefisso personalizzabile (tab list, nametag, chat).
3. Gruppo interno per i nuovi player + permessi della mod (senza LuckPerms).
4. Restrizione interazione in survival con barili, letti, item frame.

## Fasi

### Fase 0 — Preparazione ambiente (1 giorno)

- [x] Confermare build ArcLight 1.21.11 (`GroupOfSoldiers`) e NeoForge 21.11.42.
- [x] Java 21 + Gradle; progetto NeoForge (ModDevGradle) con `mod_id = serverwelcome`.
- [x] `neoforge.mods.toml` standard, **senza `displayTest`** (in NeoForge 1.21.11/FML 10.x non viene letto).
- [x] Classe principale con `@Mod(value = "serverwelcome", dist = Dist.DEDICATED_SERVER)`; nessun payload di rete non-optional.
- [x] Repository Git locale + convenzioni commit/branch.
- [ ] Leggere `config/arclight.conf` del server di test e annotare `compatibility.forward-permission` (server di test non ancora disponibile nel workspace).

**Deliverable**: `gradlew build` produce un jar che carica su server di test senza errori.
(Verificato in locale: build OK e `gradlew runServer` su NeoForge 21.11.42 carica `serverwelcome 0.1.0`.)

### Fase 1 — Scheletro mod, config, comandi base (1-2 giorni)

- [x] Config completa: `serverwelcome-common.toml` (`ModConfigSpec` COMMON: welcome, prefix, perms, interaction, integration) + `serverwelcome-groups.toml` (NightConfig, `[[perms.groups]]`; `ModConfigSpec` non supporta gli array di tabelle).
- [x] Logger e flag debug (`integration.debug`, log di dettaglio via `ConfigManager.debug`).
- [x] Comando `/utils reload` + scheletro degli altri sottocomandi (`welcome`, `prefix set/clear`, `group get/set`).
- [x] Listener `PlayerLoggedInEvent` con log e task ritardato (`JoinScheduler` su `ServerTickEvent.Post`, cancellazione al logout, `JoinPipeline` scheletro).

**Deliverable**: mod carica, config generata, reload funziona.
(Verificato: `gradlew build` OK; `gradlew runServer` genera `serverwelcome-common.toml` e `serverwelcome-groups.toml`; `/utils reload` via RCON ricarica i gruppi, gestisce TOML non valido mantenendo i gruppi precedenti e segnala gli avvisi; hot reload di `serverwelcome-common.toml` e validazione `defaultGroup` verificati; join di un client dev reale → pipeline eseguita dopo `delayTicks` e task annullato se il player esce prima.)

### Fase 2 — Gruppi e permessi senza LuckPerms (2-3 giorni)

- [x] `InternalGroups`: lookup permessi sui gruppi caricati da `serverwelcome-groups.toml` (parsing/validazione già in `GroupsConfig`, Fase 1; lettura di `serverwelcome:group` da `player.getPersistentData()`).
- [x] Assegnazione `defaultGroup` (`PermissionManager.applyOnJoin`): con `firstJoinOnly=true` solo se `serverwelcome:initialized` non è `true`; con `false` solo se manca `serverwelcome:group`; idempotente, mai sovrascrittura di un gruppo esistente.
- [x] `PermissionNode` NeoForge (`serverwelcome.admin`, `serverwelcome.bypass.interaction`) + `PermissionGatherEvent.Nodes` (game bus; resolver di default: gruppo interno → OP level 2).
- [x] Helper autorizzazione con fallback: gruppo interno → OP level 2 → `PermissionAPI` (`PermissionManager`; comandi: `canAdmin(CommandSourceStack)`).
- [x] Comandi `group get/set` (gruppo validato contro config; aggiorna `serverwelcome:group` e `serverwelcome:initialized`; hook per il refresh del prefisso in Fase 3).
- [x] Test: nuovo player → gruppo `member`; player già inizializzato → gruppo non sovrascritto; `firstJoinOnly=false` con gruppo mancante → default; fallback `PermissionAPI` verificato sul default handler NeoForge (`forward-permission` true/false su ArcLight rinviato alla Fase 7: server ArcLight non disponibile nel workspace).

**Deliverable**: gruppo e permessi funzionanti sulla mod; documentato il limite verso i plugin esterni (bridge opzionale, Fase 9).
(Verificato su server dev + client dev reale: primo join di `Dev` → `member` salvato con `initialized=true`; rejoin → gruppo mantenuto; `initialized` rimosso con gruppo esistente → gruppo mantenuto e flag rimarcato; `initialized=true` senza gruppo con `firstJoinOnly=true` → nessuna assegnazione; `firstJoinOnly=false` senza gruppo → `member`; id `ghost` salvato → mantenuto con avviso; `defaultGroup` inesistente → avviso, nessuna assegnazione e flag non marcato. Autorizzazione: con OP → concesso da OP level 2; senza OP e gruppo `member` → `PermissionAPI -> false` e `/utils` escluso dal command tree del client; senza OP e gruppo `vip` con `serverwelcome.admin` → concesso dal gruppo interno (anche `bypass.interaction`). Persistenza in `world/playerdata/<uuid>.dat` (`NeoForgeData.PlayerPersisted`) e sopravvivenza al restart e al respawn (morte) verificate; trovato e corretto durante i test un bug per cui le chiavi alla radice di `getPersistentData()` andavano perse al respawn: ora sono salvate nel sotto-compound `PlayerPersisted`.)

### Fase 3 — Prefisso (2-3 giorni)

- [x] `PrefixManager` con modalità `scoreboard`: team `sw_<uuid>`, `PlayerTeam#setPlayerPrefix(Component)`, cleanup al logout e al cambio modalità/disable, reset delle cache `refreshDisplayName()`/`refreshTabListName()`.
- [x] Modalità `events`: `TabListNameFormat` (tab list) e `NameFormat` (nome in chat/messaggi server) + refresh; `ServerChatEvent` opzionale solo per decorare il corpo del messaggio (non il nome), non insieme a `NameFormat`. Il nametag resta alla modalità `scoreboard`.
- [x] Placeholder `{player}`, `{rank}` (`TextParser.applyPlaceholders`); override per player via `/utils prefix set/clear` (salvato in `serverwelcome:prefix` dentro `PlayerPersisted`, rispettando `prefix.customOverridesEnabled`); colori legacy `§` o `&` (`TextParser.parseLegacy`).
- [x] Refresh del prefisso dopo `reload`, hot reload FML (schedulato sul thread server), `group set`, `prefix set`/`prefix clear`.
- [ ] Test doppio prefisso con chat plugin; documentare la scelta di una sola fonte. (Scelta documentata in `CONFIGURAZIONE.md`/`ARCHITETTURA_TECNICA.md`; test con plugin chat rinviato alla Fase 7, stack plugin non disponibile nel workspace.)
- [x] Test in tab list e nametag (`scoreboard`); in `events` verificare tab list/chat e che il nametag non cambi (comportamento documentato). (Fase 3: verificati lato server team/prefix, `NameFormat`, cleanup e cambio modalità; la resa visiva di tab list/nametag/chat e la chat via `ServerChatEvent` restano da provare a schermo sul client di test.)

**Deliverable**: prefisso visibile in tab list e nametag (e chat vanilla in modalità `scoreboard`); in modalità `events` in tab list e davanti al nome in chat/messaggi.
(Verificato in Fase 3 su server dev + client reale con `integration.debug=true`: join di `Dev` → team `sw_380df991-...` con prefisso `§6[VIP] §f` (log escapato `&6[VIP] &f`), `team list` conferma il team; `prefix clear` → formato predefinito; `group set` member/vip → testo `§6[Novizio] §f` / `§6[VIP] §f`; `prefix set Dev &d[{rank}] &7{player} &f` → `§d[Novizio] §7Dev §f` poi `§d[VIP] §7Dev §f`, salvato in `serverwelcome:prefix` (`PlayerPersisted`) e riapplicato al rejoin; `customOverridesEnabled=false` → override ignorato dal refresh e comando rifiutato; `mode="events"` → team rimosso, `NameFormat` attivo sul display name server (risposta `/data get` con prefisso) e warning `applyToDisplayName`+`applyToChat`; ritorno a `scoreboard` senza doppio prefisso; `prefix.enabled=false` → team/prefisso rimossi; `/utils reload` con `displayName` di `vip` modificato → prefisso aggiornato a `§d[Very Important] §7Dev §f`; logout → team rimosso. Comando `prefix set` provato anche dal player in chat. La chat `ServerChatEvent` e la resa visiva di tab list/nametag/chat restano da provare a schermo sul client; test con plugin chat (EssentialsX) rinviato alla Fase 7.)

### Fase 4 — Dialog di benvenuto (2-3 giorni)

- [x] `WelcomeDialog` con `NoticeDialog`, `CommonDialogData`, `PlainMessage`, `ActionButton`, `CommonButtonData` (`pause=false`, `afterAction=CLOSE`, pulsante senza azione server; testi da `[welcome]` con `{player}`/`{server}` e colori `§`/`&`).
- [x] Invio con `player.openDialog(Holder.<Dialog>direct(dialog))` dopo `delayTicks` (ultimo passo di `JoinPipeline` nel task ritardato di `JoinScheduler`).
- [x] Flag `serverwelcome:welcomed` per `firstJoinOnly` (in `PlayerPersisted`; marcato quando il dialog è consegnato; `/utils welcome` manuale lo marca).
- [x] Fallback chat su eccezione (titolo, corpo e `[pulsante]` in chat se `welcome.fallbackToChat=true`).
- [x] Comando `/utils welcome <player>` (invio manuale, ignora `welcome.enabled`/`firstJoinOnly`).
- [x] Test: dialog appare, si chiude, non blocca il gioco, nessun crash. (Fase 4: apertura verificata su join reale — log, flag `welcomed=1b`, nessun errore lato server né client; chiusura con pulsante/ESC e non blocco da confermare a schermo sul client; fallback implementato ma non forzato nei test.)

**Deliverable**: dialog funzionante al join.
(Verificato in Fase 4 su server dev + client reale con `integration.debug=true`: primo join di `Dev` → log `[debug] Dialog di benvenuto per Dev: title='Benvenuto su Server ArcLight!', body='Ciao Dev, buona avventura!', button='Continua'` + `Join di Dev: dialog di benvenuto inviato (primo ingresso)`, flag `serverwelcome:welcomed=1b` in `PlayerPersisted`, nessun errore nel log client; `/utils welcome Dev` → invio manuale; `welcome.firstJoinOnly=false` (hot reload) + rejoin → `dialog di benvenuto inviato (firstJoinOnly=false)`; `welcome.enabled=false` (hot reload) + rejoin → `welcome.enabled=false, dialog non inviato`; ripristino `enabled=true`, `firstJoinOnly=true`, `debug=false` + rejoin → `dialog di benvenuto non inviato (già accolto, firstJoinOnly=true)`. Inoltre, richiesta extra dell'utente: aggiunto `/utils group displayname <group> <nome...>` per cambiare da comando la parola del prefisso standard (`displayName` di `{rank}`, es. `Novizio` → `Membro`): verificato con rinomina e ripristino, gruppo inesistente, nome invariato, nome troppo lungo, aggiornamento immediato del prefisso dei player online e file `serverwelcome-groups.toml` aggiornato preservando i commenti; provato anche dal player in chat.)

### Fase 5 — Restrizioni interazione (2-3 giorni)

- [x] `InteractionManager` con match blocchi (ID, tag `#minecraft:beds`, wildcard `*_bed`) ed entità (`item_frame`, `glow_item_frame`) in `InteractionRules` (match blocchi/entità, normalizzazione, esistenza nei registri, filtro modalità).
- [x] Eventi `RightClickBlock`, `EntityInteract`, `EntityInteractSpecific`; solo server; messaggio una volta sola (main hand).
- [x] Cancel + `InteractionResult.FAIL`; check survival/creative/spectator; bypass permesso (`serverwelcome.bypass.interaction` via gruppo → OP → PermissionAPI).
- [x] Opzioni `preventBreakingBlockedBlocks` (`BlockEvent.BreakEvent`) e `preventAttackingBlockedEntities` (`AttackEntityEvent`).
- [x] Test: barile, tutti i colori dei letti, item frame, glow item frame; creative non bloccato; messaggio action bar/chat. (Fase 5: blocco al click destro verificato su client reale con `Dev` non OP e senza bypass: barile, letto bianco (`#minecraft:beds`), item frame e glow item frame bloccati con `InteractionResult.FAIL` (log `Interazione bloccata: Dev -> ...`), mano secondaria filtrata; restano da provare a schermo creative/spectator, adventure, colori diversi di letto, bypass `vip`, opzioni `preventBreakingBlockedBlocks`/`preventAttackingBlockedEntities` e messaggio in chat con `actionBar=false`.)
- [x] Extra (richiesta utente): comandi `/utils interaction list`, `block add|remove <id|#tag|wildcard>`, `entity add|remove <id|wildcard>` per modificare blocchi ed entità bloccati senza aprire i file (salvataggio in `serverwelcome-common.toml`, validazione contro i registri, effetto immediato).

**Deliverable**: restrizioni funzionanti e configurabili.
(Verificato in Fase 5 su server dev: `interaction list`; `block add minecraft:chest` (aggiunto e scritto in `serverwelcome-common.toml` con commenti preservati), `block add chest` (duplicato normalizzato), `block add minecraft:bed` → rifiutato "Blocco/tag sconosciuto", `block add #minecraft:shulker_boxes` e `*_door` (aggiunti), `block add not@valid` → "Valore non valido", `block add #minecraft:not_a_tag` → rifiutato; `block remove chest` (rimuove `minecraft:chest`), `block remove` inesistente → errore con lista; stessi test per `entity` (`minecraft:armor_stand`, duplicato, `minecraft:notreal`, `#minecraft:beds` rifiutato, `*_frame`, remove); liste riportate ai valori predefiniti `["minecraft:barrel", "#minecraft:beds"]` e `["minecraft:item_frame", "minecraft:glow_item_frame"]`. Verificato inoltre: con `Dev` deoppato e gruppo `admin` (`serverwelcome.admin`), log `permessi effettivi -> admin=true, bypassInteraction=false` → i comandi funzionano ma il bypass resta disattivo. Item di test forniti a `Dev` (barrel, chest, white_bed, item_frame, glow_item_frame): dal client reale sono arrivati i log `Interazione bloccata: Dev -> blocco minecraft:white_bed (hand=MAIN_HAND, FAIL)`, `... -> entità minecraft:item_frame ...` (main e off hand, con notifica solo main hand), `... -> entità minecraft:glow_item_frame ...`, `... -> blocco minecraft:barrel ...`, con `Permesso serverwelcome.bypass.interaction per Dev: PermissionAPI -> false`.)

### Fase 6 — Integrazione, polish, documentazione (1-2 giorni)

- [x] Ordine join: gruppo → prefisso → dialog (`JoinPipeline`: `PermissionManager.applyOnJoin` → `PrefixManager.applyOnJoin` → `WelcomeDialog.sendOnJoin`).
- [x] Gestione errori, log, reload sicuro (guardie `SPEC.isLoaded()` e `try/catch RuntimeException` nei listener prefisso/interazione; rollback del file gruppi su errore; refresh prefisso schedulato sul thread server; log di debug completi).
- [x] Documentazione utente allineata (`CONFIGURAZIONE.md`, `ARCHITETTURA_TECNICA.md`, README, changelog).
- [x] Build release con versione e changelog (`mod_version=0.6.0`, `build/libs/serverwelcome-0.6.0.jar`, `server-welcome-mod/CHANGELOG.md`).
- [x] Extra (richiesta utente): **localizzazione IT/EN** dei testi ai player in base alla lingua del client (`titleEnglish`/`bodyEnglish`/`buttonEnglish`, `messageEnglish`, risposte comandi via `text/Lang` + `text/Messages`; console e log in italiano).
- [x] Extra (richiesta utente): **audit sicurezza comandi** — tutti i sottocomandi sotto il `requires(canAdmin)` del nodo radice; verificato che un player deoppato senza `serverwelcome.admin` non riceve il comando nel command tree e non può modificare configurazione/gruppi/prefissi/restrizioni.

**Deliverable**: jar candidato per test ArcLight.
(Verificato in Fase 6 su server dev + client reale: ordine join `gruppo → prefisso → dialog` nei log; client di `Dev` in `en_us` → `serverwelcome welcome Dev` logga `Dialog di benvenuto per Dev (lang=EN): title='Welcome to Server ArcLight!', body='Hi Dev, have a great adventure!', button='Continue'`, `execute as Dev run serverwelcome interaction list` e `group get Dev` rispondono in inglese mentre console/RCON rispondono in italiano; nuove chiavi `titleEnglish`/`bodyEnglish`/`buttonEnglish`/`messageEnglish` aggiunte automaticamente a `run/config/serverwelcome-common.toml`; audit sicurezza: `Dev` deoppato con gruppo `member` → al login log `Permesso serverwelcome.admin per Dev: PermissionAPI -> false` (comando escluso dal command tree) e `permessi effettivi -> admin=false, bypassInteraction=false`; ripristinato gruppo `admin` → `concesso dal gruppo interno 'admin'`, `admin=true, bypassInteraction=false`; build `serverwelcome-0.6.0.jar`; documentazione aggiornata.)

### Fase 7 — Test su ArcLight (2-3 giorni)

- [ ] Deploy su ArcLight 1.21.11 di test.
- [ ] Client senza questa mod (con loader/modpack del server): join senza errori di negoziazione canali, dialog, prefisso, restrizioni.
- [ ] Test con client vanilla se il server lo consente, altrimenti dichiarare il requisito loader.
- [ ] Test `forward-permission` true/false.
- [ ] Test con EssentialsX Chat / plugin tab list se presenti sullo stack reale.
- [ ] Test multi-player (10 join) e assenza leak.
- [ ] Test regressione dopo update NeoForge.

**Deliverable**: report test + fix.

### Fase 8 — Hardening e release v1.0 (1 giorno)

- [ ] Revisione sicurezza comandi e validazione input.
- [ ] Rate limit comandi.
- [ ] Log audit.
- [ ] Versioning, changelog, tag Git.
- [ ] Release jar + docs.

**Deliverable**: release v1.0.

### Fase 9 — Estensione opzionale: bridge Bukkit (1-2 giorni, solo se richiesto)

- [ ] Plugin Bukkit `serverwelcome-bridge` (Java, Bukkit API 1.21-R7) compatibile ArcLight.
- [ ] Lettura stato gruppi dalla mod (file JSON) e `PermissionAttachment` per player.
- [ ] Provider Vault `Permission` e `Chat` se Vault è presente.
- [ ] Test con EssentialsX Chat e plugin che usano Vault.

**Deliverable**: permessi del gruppo visibili ai plugin; prefisso esposto a Vault.

### Fase 10 — Economia (estensione richiesta dall'utente, versione 0.7.0)

- [x] `economy/EconomyManager`: saldo per player in `PlayerPersisted` (`serverwelcome:balance`, 2 decimali, mai sotto 0), saldo iniziale al primo join (`startingBalance`), simbolo configurabile (`currencySymbol`).
- [x] Guadagno per tempo giocato: ogni `playtimeRewardIntervalSeconds` secondi (default 300, 0 = disattivata) accredita `playtimeRewardAmount` (default 10) a tutti i player online (`ServerTickEvent.Post`, log INFO di riepilogo).
- [x] Guadagno per kill (`LivingDeathEvent`): qualsiasi mob (`Mob`, vanilla o moddato) ucciso da un player → `mobKillReward` (default 2); player ucciso da un altro player → `playerKillReward` (default 25); nessuna ricompensa per entità viventi non-mob, auto-kill o kill senza player causante; funziona anche con proiettili (`DamageSource.getEntity()` = shooter).
- [x] Comando `/balance` (alias `/bal`, `/money`) per tutti; `/balance <player>` con permesso admin.
- [x] Comandi admin `/utils economy list|interval|playreward|mobreward|playerreward|give|take|set` (sotto `canAdmin`), salvataggio immediato in `serverwelcome-common.toml` (commenti preservati) e applicazione immediata.
- [x] Localizzazione IT/EN di `/balance` e dei comandi economia; guardie `SPEC.isLoaded()` + `try/catch` nei listener.
- [x] Notifica privata del guadagno (solo al player che guadagna, nella sua lingua): tempo giocato, kill di mob (`+$2.00 per aver ucciso Zombie`), kill di player, accredito admin `economy give`; disattivabile con `economy.notifyEarnings=false`.
- [x] Test: `/balance` (EN via `execute as Dev`, IT da console), `give`/`take`/`set` (incluso saldo insufficiente), setter config (`interval 30`, `playreward 5`, `mobreward 3.5`, `playerreward 50`) persistiti su file, accredito tempo giocato dopo 30 s (+$5 → saldo), kill mob con `/damage <zombie> 200 minecraft:player_attack by Dev` (+$3.50, log `Economia: Dev ha ucciso il mob Zombie (minecraft:zombie)`), armor stand (nessuna ricompensa), maiale ucciso con `/kill` senza player (nessuna ricompensa); ripristino default (300/10/2/25) e saldo `$0.00`.

**Deliverable**: economia funzionante, configurabile da comando e localizzata IT/EN.
(Verificata anche la notifica privata: con client `en_us` di `Dev` il log client riceve `[CHAT] You earned +$5.00 for playtime. Balance: $5.00.`, `[CHAT] You earned +$2.00 for killing Zombie. Balance: $12.00.`, `[CHAT] You received $50.00. Balance: $62.00.`; con `notifyEarnings=false` nessun messaggio `You received` (saldo comunque accreditato `$63.00`); log server `[debug] Notifica guadagno a Dev: ...`. Da provare con due player reali: kill di un player → `playerKillReward` e log INFO; il percorso è coperto dal codice `victim instanceof ServerPlayer` ma non testato a runtime con un solo client. I mob di mod esterni non sono presenti nel workspace: il controllo `victim instanceof Mob` copre tutti i mob che estendono `Mob`.)

### Fase 11 — Kit system (estensione richiesta dall'utente, versione 0.8.0)

- [x] Creazione kit da inventario (admin): `/utils kit create <id> [nome...]` salva tutti gli oggetti dell'inventario di chi esegue (inventario, armatura, mano secondaria); `replace`, `delete`, `displayname`, `set <id> free|permanent <prezzo>|single <prezzo>`, `list`, `give <player>` — tutti sotto `canAdmin`.
- [x] Persistenza kit in `config/serverwelcome-kits.toml` (`[[kits]]` con `items` in SNBT tramite `ItemStack.CODEC` + `RegistryOps`): componenti/NBT/item moddati preservati.
- [x] Comandi pubblici `/serverkits` (nome distinto da `/kit` per evitare conflitti): `shop` (GUI), `list`, `claim <kit>`, `buy <kit>`.
- [x] Negozio GUI (`KitShopMenu`, cassa vanilla 9x6): kit con icona/nome/prezzo/stato, saldo in basso, click = riscatto/acquisto, nessun item prendibile/spostabile.
- [x] Tipi: `free` (sempre riscattabile), `permanent` (si paga una volta, sblocco salvato in `serverwelcome:kits`, riscattabile sempre), `single` (si paga ogni volta, una consegna per acquisto); integrazione con `serverwelcome:balance` (addebito, saldo insufficiente, messaggi IT/EN).
- [x] Test (server dev + client reale `en_us`): 3 kit creati (`starter` free 6 oggetti, `vip` permanent $50 6 oggetti, `boom` single $10 5 oggetti) con SNBT (es. `{components:{"minecraft:damage":5},count:1,id:"minecraft:netherite_sword"}`); `/serverkits list` IT/EN; `claim starter` ok; `claim vip` non sbloccato; `buy vip` con saldo sufficiente → sblocco + addebito $50 + consegna, `serverwelcome:kits: {vip: 1b}` persistito (ricaricato dopo restart: `Kit caricati (3)`), `claim vip`/`buy vip` successivi senza addebito; `claim boom` rifiutato (single), `buy boom` ripetuto con doppio addebito e consegna; saldo insufficiente (`Insufficient balance: the kit Kit Esplosivo costs $10.00, you have $2.00.`); negozio aperto (`/serverkits shop` → `negozio aperto (3 kit)`, nessun errore client) e click su un kit gestito (messaggio di saldo insufficiente dal click reale); `replace`/`displayname`/`give`/`delete` ed errori (id esistente, id non valido, kit inesistente, comando create da console).
- [ ] Da provare a schermo: acquisto positivo con click nel negozio (stessa logica di `buy`, già testata da comando) e resa grafica della GUI (icone/lore/saldo).

**Deliverable**: kit creabili da inventario, riscattabili da comando e acquistabili dal negozio GUI con saldo permanente o singolo.

### Fase 12 — Rebranding Server Utils, `/utils help` e `/utils info` (richiesta utente, versione 0.9.0)

- [x] Nome visualizzato **Server Utils**: `mod_name=Server Utils` in `gradle.properties` (→ `displayName` in `neoforge.mods.toml`), descrizione aggiornata, artefatto Gradle `serverutils-<version>.jar` (`archivesName = 'serverutils'`). Restano invariati per compatibilità mod id `serverwelcome`, package `com.serverwelcome`, file `serverwelcome-*.toml`, chiavi `serverwelcome:*` e nodi permesso `serverwelcome.*`.
- [x] Comando principale **`/utils`** (corto) con alias `/serverutils` e `/serverwelcome`: `ServerWelcomeCommands.buildRoot(literal)` registrato per i tre literal; prefisso messaggi `[Server Utils]`; log di avvio `Server Utils caricato (...)`; riferimenti nei messaggi e nei commenti dei config aggiornati a `/utils`.
- [x] **`/utils help`** (pubblico): elenco comandi pubblici (`/balance`, `/serverkits`) + sezione admin solo per chi ha `canAdmin` + alias; testi IT/EN (`utils.help.*`).
- [x] **`/utils info`** (pubblico): nome, versione letta da FML (`ModList` + `IModInfo#getVersion`), versione NeoForge, stato di caricamento (mod caricata, config, kit inizializzati), stato delle funzioni (benvenuto, prefisso e modalità, gruppi, restrizioni, economia, kit con numero), comandi principali; testi IT/EN (`utils.info.*`).
- [x] Permessi: `help` e `info` senza `requires`; ogni altro sottocomando (`reload`, `welcome`, `prefix`, `group`, `interaction`, `economy`, `kit`) con `requires(canAdmin)` sul proprio nodo (non più solo sul nodo radice).
- [x] Test (server 0.9.0 + client reale `en_us`): `/utils info` e `/utils help` in italiano da console e in inglese via `execute as Dev run ...` (`Server Utils v0.9.0`, `NeoForge 21.11.42`, `loaded correctly`, `3 groups`, `3 kits`); alias `/serverutils help` e `/serverwelcome info`; comandi admin via `/utils` (`reload`, `kit list`, `economy list`, `group get`, `interaction list`) e alias legacy `/serverwelcome kit list`; `/serverkits list` e `/balance` invariati; test non-admin (`Dev` deoppato + gruppo `member`): `help`/`info` rispondono, i sottocomandi admin sono esclusi dal command tree e non eseguibili; ripristinati `Dev` admin + OP livello 4, `debug=false`; nessun errore registrato.

**Deliverable**: mod presentata come Server Utils con comando corto `/utils`, aiuto e informazioni di stato/versione accessibili a tutti.

### Fase 13 — Sistema modulare (richiesta utente, versione 0.10.0)

- [x] `module/ModuleId`: enum dei sei moduli indipendenti (`welcome`, `prefix`, `perms`, `interaction`, `economy`, `kits`), con dipendenze obbligatorie (`hardDependencies()`, nessuna per i moduli attuali) e opzionali (`softDependencies()`, `kits → economy`).
- [x] `module/ModuleManager` + `config/ModulesConfig` + `config/serverwelcome-modules.toml`: stato on/off per modulo (default tutti attivi), `isEnabled` (stato modulo) e `isActive` (modulo && flag `enabled` di config), `enable`/`disable` con controllo dipendenze e scrittura persistente, `reloadFromDisk` (file non valido → stati precedenti mantenuti; chiavi sconosciute/moduli mancanti → avvisi).
- [x] Comandi admin sempre disponibili: `/utils module list`, `/utils module enable <modulo>`, `/utils module disable <modulo>` (alias `/serverutils`, `/serverwelcome`), suggerimenti, messaggi IT/EN; effetti immediati: refresh prefisso, reset timer economia, `Commands.sendCommands` per aggiornare l'albero comandi dei player online.
- [x] Gating comandi: `adminGate(module)` = `canAdmin && isEnabled` in un'unica lambda (Brigadier 1.3.10 `requires` sostituisce, non combina) su `welcome`, `prefix`, `group`, `interaction`, `economy`, `kit`; `moduleGate` su `/balance` e `/serverkits`; `module`, `reload`, `help`, `info` sempre disponibili; `/utils reload` ricarica anche i moduli.
- [x] Adattamento di tutti i sistemi: `JoinPipeline` (fasi per modulo), `PrefixManager` (rimozione/riapplicazione prefisso, `{rank}` fallback al gruppo predefinito senza `perms`), `InteractionManager`, `EconomyManager` (nessun guadagno, saldo intatto), `KitManager`/`KitShopMenu`/`KitCommands.list` (senza `economy`: kit gratuiti e permanenti già sbloccati attivi, acquisti a pagamento bloccati con messaggio, saldo sostituito da "Economia disattivata", nota in lista; guardia modulo `kits` in `useKit`/`claimKit`), `/utils help` e `/utils info` filtrati con riga `Moduli: ... (N/6 attivi)`.
- [x] Test (server 0.10.0 + client reale): file moduli creato (6/6); lista IT/EN; disattivazione/riattivazione di `economy`, `kits`, `prefix`, `perms`, `welcome`, `interaction`; con `economy` off: `/balance` e `/utils economy ...` non disponibili, `serverkits buy boom`/`claim modtest` bloccati ("The Economy module is disabled..."), `claim vip` (sbloccato) ok, shop aperto (5 kit), kill zombie senza ricompensa, saldo `$252.00` invariato, dati persistiti; con `economy` on: `/balance` ok, `claim modtest` locked, kill zombie +$2 poi saldo ripristinato a `$252.00`; `kits` off: `/serverkits` e `/utils kit` non disponibili, kit e sblocco `vip` intatti; `prefix` off: team `sw_*` rimosso (`team list` vuoto) e ripristinato; `perms` off: rank `Frocio` (gruppo predefinito) e comando `group` non disponibile, poi rank `Admin` ripristinato; `welcome` off: `welcome` non disponibile e dialogo saltato al join (`modulo welcome non attivo`); `interaction` off: comando non disponibile; `/utils reload` rilegge modifiche manuali (chiave sconosciuta ignorata con avviso) e file non valido (stati precedenti mantenuti); persistenza dopo restart (`Moduli caricati (5/6 attivi)` con `interaction` off); test non-admin (`Dev` deoppato + gruppo `member`): `admin=false`, comandi admin esclusi, `welcome`/`info` pubblici; ripristinati 6/6, `Dev` admin + OP 4, `debug=false`, kit `modtest` eliminato.
- [ ] Da provare a schermo: resa grafica del negozio con economia disattivata (barriera "Economia disattivata", lore "Non disponibile") e scomparsa immediata dei comandi dal client dopo `module disable` (albero comandi reinviato dal server).

**Deliverable**: mod completamente modulare, con moduli attivabili/disattivabili da comando, dipendenze gestite, persistenza e dati/config intatti.

### Fase 14 — Teleportazione (Homes, Warps, TPA) e negozio generico (richiesta utente, versione 0.11.0)

- [x] **Modulo `teleportation` con sottomoduli**: `ModuleId` con `TELEPORTATION` padre di `HOMES`, `WARPS`, `TPA` (`parent()`, `isSubmodule()`, `submodules()`); `ModuleManager.isStoredEnabled`/`isEnabled` (padre incluso)/`isActive` (padre + config `teleportation.enabled` + `homes/warps/tpa.enabled`); `enable` figlio con padre spento → `MISSING_DEPENDENCY`; `disable` padre consente e preserva lo stato dei figli; `ModulesConfig` migra automaticamente il file aggiungendo i nuovi moduli con `true`; `softDependencies` di `homes`/`warps`/`tpa` → `ECONOMY`; `/utils module list` con sottomoduli indentati e nota `(bloccato dal modulo principale ...)`.
- [x] **Config `[teleportation]`**: `enabled` + `[teleportation.homes]` (`enabled`, `defaultAvailable`, `initialHomes`, `maxHomes`, `unlockCost`, `slotUpgradeCost`, `slotUpgradeCostStep`, `teleportDelaySeconds`, `teleportCooldownSeconds`, `cancelOnMove`, `cancelOnDamage`, `cancelOnLogout`, `crossDimension`); `[teleportation.warps]` (`enabled`, `defaultAvailable`, `teleportDelaySeconds`, `teleportCooldownSeconds`, cancellazioni); `[teleportation.tpa]` (`enabled`, `defaultAvailable`, `unlockCost`, `baseCooldownSeconds`, `cooldownUpgradeCost`, `cooldownUpgradeCostStep`, `cooldownUpgradeStepSeconds`, `maxCooldownUpgrades`, `minCooldownSeconds`, `teleportDelaySeconds`, `requestExpireSeconds`, cancellazioni); validazioni in `ServerWelcomeConfig.validate`.
- [x] **Motore condiviso** `teleport/TeleportService` + `TeleportDestination`: delay via `ServerTickEvent.Post`, annullamento su movimento/danno/logout/disattivazione modulo, cross-dimension, `beforeTeleport` (addebito warp), `onSuccess(ServerPlayer)`/`onCancel(reason)`, un pending per player, `onPlayerLoggedOut`, `onModuleStateChanged`.
- [x] **Homes**: `Home`/`HomeManager`/`HomesCommands`; `/sethome [nome]`, `/home [nome]`, `/delhome [nome]`, `/homes`; case/sblocco/slot in `PlayerPersisted`; acquisti `homes_unlock`/`homes_slot` con costi crescenti e `PurchaseResult`.
- [x] **Warps**: `Warp`/`WarpsConfig`/`WarpManager`/`WarpsCommands`; `/warp [nome]`, `/warps`, `/setwarp <nome>`, `/delwarp <nome>`, `/utils warp list|setprice`; file `serverwelcome-warps.toml` (creato vuoto, ricaricato da `/utils reload`); PermissionNode `serverwelcome.warps.admin`/`serverwelcome.warps.use`; prezzo individuale con addebito solo a teletrasporto riuscito.
- [x] **TPA**: `TpaManager`/`TpaCommands`; `/tpa <player>`, `/tpaccept [player]`, `/tpdeny [player]`, `/tpcancel`; richieste con scadenza, una sola in uscita, notifiche, rifiuto/scadenza/logout, teletrasporto del richiedente verso la posizione corrente del destinatario dopo delay con cancellazioni, cooldown post-successo, sblocco e potenziamenti cooldown persistenti.
- [x] **Negozio generico**: `shop/ShopCategory`, `ShopOffer`, `ShopCatalog`, `ShopMenu`, `ShopCommands`; schede Kit/Case/TPA, offerte `kit:<id>`, `homes_unlock`, `homes_slot`, `homes_info`, `tpa_unlock`, `tpa_cooldown`, `tpa_info`; `/shop`, `/shop buy <offerta>`, `/serverkits` → scheda Kit; rimosso `KitShopMenu`; acquisti validati server-side; icone "Economia disattivata".
- [x] **Integrazione**: `ServerWelcomeMod` listener `TeleportService`/`TpaManager`; `ConfigManager.initialize` → `WarpManager.initialize`; `reloadFromCommand` ricarica moduli e warp; `ServerWelcomeCommands` registra comandi pubblici e nodo admin `warp`, help/info aggiornati; `Messages` con chiavi IT/EN per negozio/case/warp/TPA; versione 0.11.0.
- [x] **Test (server 0.11.0 + client reale)**: migrazione moduli 10/10; `module list` IT/EN; Homes (set/limit/list/del, delay 3s, cooldown, cancel move/damage, slot 50/75/100/125 fino a 5/5, `homes_unlock` con `defaultAvailable=false`: saldo insufficiente bloccato poi ok, dati persistiti); TPA (cooldown upgrade 75/125/175 → 20/10/5s, max raggiunto, `tpa_unlock`, comandi senza richieste, self request, `/tpcancel`); Warps (creazione/lista/teleport 3s/cooldown, prezzo 15 addebitato al completamento, saldo insufficiente, cancel move, delwarp, reload con warp manuale, delwarp da console); economia off (acquisti rifiutati senza addebito, GUI aperta); moduli (homes off → warps/tpa ok, casa preservata, teletrasporto annullato; teleportation off → figli bloccati, enable homes rifiutato, kit/shop ok; riattivazione 10/10); reload config hot per `defaultAvailable`; persistenza dopo restart (moduli, casa, warp, saldo, upgrade); test non-admin (`warps.admin` PermissionAPI false, admin false); click reale dell'utente nel negozio (scheda TPA, acquisto `tpa_cooldown` #1) e `/tpa Dev`; ripristinati 10/10, `Dev` admin + OP 4, `debug=false`.
- [ ] Da provare con due player: flusso TPA completo (richiesta → notifica → `/tpaccept`/`/tpdeny` → delay/cancellazione → cooldown); permessi warp con player non admin (`warps.defaultAvailable=false`, nodo `serverwelcome.warps.use`, `/setwarp` con `serverwelcome.warps.admin`); resa grafica delle schede Kit/Case e delle icone "Economia disattivata"; cross-dimension case.

**Deliverable**: Homes, Warps e TPA come sottomoduli indipendenti del modulo Teleportazione, con negozio generico a categorie integrato con l'economia.

### Fase 15 — Suoni vanilla di feedback (richiesta utente, versione 0.12.0)

- [x] `sound/SoundService`: suoni solo vanilla (`SoundEvents`) riprodotti dal server con `Level.playSound` alla posizione del player; overload per `SoundEvent` e per `Holder.Reference<SoundEvent>` (`UI_BUTTON_CLICK`, `NOTE_BLOCK_BASS`, `NOTE_BLOCK_PLING`); API semantiche `click`, `success`, `claim`, `set`, `delete`, `error`, `teleportStart`, `teleportSuccess`, `teleportCancel`, `requestSent`, `requestReceived`, `accepted`, `denied`, `cancel`; log debug `Suono: <player> -> <id>`.
- [x] Config `[sounds]` in `serverwelcome-common.toml`: `enabled = true`, `volume = 1.0` (0..2, hot reload).
- [x] Aggancio suoni: `TeleportService` (start/success/cancel/errore, condiviso da Homes/Warps/TPA); `ShopMenu` click scheda; `ShopCatalog` acquisti/errori/info; `KitManager` riscatto/acquisto/errori; `HomeManager` set/delete/errori; `WarpManager` errori e `WarpsCommands` set/delete/errori; `TpaManager` invio/ricezione/accettazione/rifiuto/annullamento/scadenza/errori; `ModuleCommands` enable/disable/errori.
- [x] Test (server 0.12.0 + client reale, `debug=true`): errori (`sethome` limite 2/2, `home`/`delhome` inesistenti, `tpa Dev`, `tpcancel`, `utils warp setprice` inesistente, `shop buy` inesistente) → 7× `Suono: Dev -> minecraft:entity.villager.no`; `module enable teleportation` già attivo → `minecraft:ui.button.click`; warp temporaneo `suonotest`: `setwarp` → `entity.experience_orb.pickup`, `warp` → `entity.enderman.teleport` in avvio e dopo 3 s `entity.player.teleport` + `Teleported to warp`, seconda attesa annullata con `module disable warps` → `block.note_block.bass` + `Teleport cancelled: Warps module disabled`, `delwarp` → `block.note_block.bass`; warp temporaneo eliminato (warp utente `cappella` intatto); `[sounds] enabled=false` via hot reload → nessuna nuova riga `Suono:`; ripristinati `enabled=true`, `debug=false`; nessun errore server/client.
- [ ] Da sentire a schermo: resa audio/volumi/pitch, click sulle schede e suoni di acquisto riuscito (stessi metodi verificati via comando), suoni TPA di accettazione/rifiuto con due player.

**Deliverable**: feedback sonoro completo con suoni vanilla, disattivabile e regolabile da config.

### Fase 16 — Permessi multi-gruppo: principali e aggiuntivi, gestione da comando (richiesta utente, versione 0.13.0)

- [x] **Backup prima delle modifiche**: `backup-pre-permessi-20261229-1612/` nella root (sorgenti `src/main`, config `serverwelcome-*.toml`, jar 0.12.0, snapshot playerdata Dev, `RESTORE.md`) + tag git `backup/pre-permessi-0.12.0` sul commit `830b6a6`.
- [x] **Modello**: `GroupsConfig.GroupType` (`primary`/`secondary`), campo `type` opzionale (default `primary` per compatibilità), `Group` con `type`, `GroupsConfig.save` (header + `[[perms.groups]]`), default file `member` primary / `vip` secondary / `admin` primary.
- [x] **Dati player**: gruppo principale invariato (`serverwelcome:group`); gruppi aggiuntivi in `PlayerPersisted` → `serverwelcome:addon_groups` (compound `id → 1b`); `InternalGroups.storedAddonIds/storedAddonGroups/hasAddon/addAddon/removeAddon`, `has` = unione principale + aggiuntivi, `grantingGroupId`, `effectivePermissions`; `PermissionManager.addAddonGroup/removeAddonGroup`, `applyOnJoin` accetta solo `defaultGroup` primary, `validate` avvisa se defaultGroup secondario/inesistente.
- [x] **Prefisso**: `prefix.addonFormat` (default `§b[{addon}] §f`) + `PrefixManager.buildAddonPrefixText` accodato a `buildPrefixText`; `resolveRank` resta il principale; etichette aggiuntive soppresse con modulo `perms` inattivo.
- [x] **Comandi**: `/utils group list`, `create <id> <primary|secondary> [displayName...]`, `delete`, `set` (solo primary), `add`/`remove` (solo secondary), `type`, `perm add|remove`, `displayname` (aggiorna etichette), `get` (principale + aggiuntivi + permessi effettivi); `ConfigManager` con `writeGroupsAndReload` (backup/ripristino/validazione), refresh albero comandi e prefisso; messaggi IT/EN.
- [x] **Test (server 0.13.0 + client reale)**: migrazione live `group set Dev admin` → `group type vip secondary` → `group add Dev vip` (file riscritto con `type`, `member` displayName "Frocio" preservato, `vip` secondario, `admin` principale); `group get Dev` → principale admin, aggiuntivi vip, permessi effettivi admin+bypass; prefisso `[Admin] [VIP]`. Con `deop Dev` e riconnessione: `admin=true` concesso dal gruppo `admin`, `bypassInteraction=true` concesso dal gruppo aggiuntivo `vip`, comandi admin presenti; rimosso `vip` (senza OP) → `bypassInteraction=false` (`PermissionAPI -> false`), prefisso `[Admin]`; ripristinato tutto. Gruppi temporanei `testp`/`tests`: create (primary/secondary con colori), id non valido `bad.id`, id esistente, perm add/duplicato/invalido/remove-mancante, add/duplicato, `set` su secondario e `add` su principale rifiutati (bug messaggi `%s` trovato e corretto), `displayname` su secondario → prefisso `[Admin] [TestX]`, `type primary/secondary`, `add Dev tests` → prefisso con etichetta, persistenza dopo restart (`addon_groups: {tests: 1b}`, prefisso mantenuto), `delete tests` con cleanup automatico dell'aggiuntivo su Dev e prefisso `[Admin]`, `delete testp`, errori delete/type su predefinito e principale in uso, remove mancante; ripristinati `admin` + `vip`, `op Dev`, `debug=false`.
- [ ] Da provare con più player: assegnazione aggiuntivi a un player non OP con comandi pubblici/permessi warp (admin+warp.use), comportamento di `delete`/`type` con più giocatori online.

**Deliverable**: un player può essere principale `admin` e aggiuntivo `vip` (o qualsiasi altro gruppo), gruppi e permessi gestibili in gioco con comandi, dati e prefisso coerenti.

### Fase 17 — Negozio: restyling visivo (richiesta utente, versione 0.14.0)

- [x] **Screenshot dello stato precedente** con il client reale (finestra 854x480, gui scale auto): schede Kit, Case, TPA (`shot.ps1` + `click.ps1` in `%TEMP%\opencode\`). Analisi: riempimento grigio uniforme, icone delle categorie in alto a sinistra, offerte allineate in alto a sinistra (con 1-4 offerte la GUI risultava quasi vuota e "storta"), titolo senza stile.
- [x] **Prima iterazione**: icone delle categorie cliccabili in alto a sinistra (glint sulla selezionata), stella al centro della riga superiore, offerte centrate, sfondo scuro, cornice ciano, saldo con accenti; screenshot di controllo → le icone minuscole delle schede erano poco leggibili e la stella non comunicava la categoria.
- [x] **Seconda iterazione (finale)**: schede come vetro colorato distintivo per categoria (`ShopCategory.activePane()`: azzurro Kit, lime Case, magenta TPA; grigio se inattive) con nome/lore ("Categoria selezionata" / "Clicca per aprire questa categoria"), icona della categoria attiva al centro (slot 4, non cliccabile), separatore e cornice ciano, offerte centrate con `layoutSlots(count)`, titolo in oro; commenti/javadoc allineati.
- [x] **Test (server 0.14.0 + client reale)**: screenshot dopo per Kit/Case/TPA, click reali del mouse sulle tre schede (cambio categoria e GUI aggiornata), tooltip di scheda attiva/inattiva, icona centrale e saldo, `/shop buy inesistente` → errore localizzato (percorso comando invariato), `/utils info` → `Server Utils v0.14.0`, nessun WARN/ERROR in log, `debug=false`, stato utente invariato (`[Admin] [VIP] Dev`, saldo, case, warp, kit, 10/10 moduli).
- [ ] Da provare: quarta categoria o 28 offerte (griglia piena), resource pack che modificano i vetri colorati, gui scale diversa da auto.

**Deliverable**: negozio più leggibile a colpo d'occhio (tema scuro con cornice ciano, schede colorate per categoria, icona della categoria attiva, offerte centrate), stessa logica di acquisto e stessi comandi.

### Fase 18 — Player Management: comandi giocatore/amministrativi, permessi, modulo `player` (richiesta utente, versione 0.15.0)

- [x] **Ricognizione e decisioni**: il progetto reale è NeoForge 21.11.42 (non Fabric) e usa gruppi interni + `PermissionAPI` (niente LuckPerms su NeoForge, già escluso nella Fase 1): implementazione su NeoForge senza riscrivere il core; nodi permesso `serverutils.*` come da specifica (i nodi storici restano `serverwelcome.*`); configurazione in `[player]` di `serverwelcome-common.toml` (TOML + hot reload FML invece del JSON di esempio) con 12 flag indipendenti + opzioni; backup `backup-pre-player-20261229-1725/` (55 file, 819 KB: `src/main`, config, playerdata, jar 0.14.0, `RESTORE.md`) e tag `backup/pre-player-0.14.0`.
- [x] **API verificate su 1.21.11 (sorgenti in `build/moddev/artifacts/neoforge-21.11.42-sources.jar`)**: `Abilities.mayfly` deprecato → attributo `NeoForgeMod.CREATIVE_FLIGHT` + `Player#mayFly()` (client e server); `LivingIncomingDamageEvent` in `LivingEntity.hurtServer` (prima delle riduzioni, cancellabile); `FoodData.setFoodLevel/setSaturation`; `ServerPlayer.connection.latency()`; `Inventory` 1.21.11 (0..35 oggetti, 36..39 armatura, 40 offhand, `EntityEquipment`); `AbstractContainerMenu.addStandardInventorySlots` protected, `removed` restituisce il cursore, `doClick` indicizza `slots` (servono 90 slot per GENERIC_9x6); `ArmorSlot` è package-private → `TargetArmorSlot` interno; `PlayerList.loadPlayerData(NameAndId)` + `NameAndId.fromJson/createOffline` per il playtime offline; `PlayerLoggedOutEvent` arriva prima del salvataggio del playerdata.
- [x] **Modulo e comandi**: `ModuleId.PLAYER`; `PlayerCommands.adminNode()` (`/utils player enable|disable`) via `ModuleCommands.toggleModule`; `applyEffects` caso `PLAYER`; `PlayerCommand`, `PlayerConfig`, `PlayerPermissions` (20 nodi), `PlayerManager` (stato, feed/heal/fly/god/hat/repair/ping/playtime, eventi login/logout/tick/danno, reload config), `PlayerMenus`, `InvseeMenu`, `ReadOnlySnapshotMenu`, `TrashMenu`, `PlayerModuleMenu`, `PlayerCommands` (12 comandi pubblici, gate modulo+flag+permesso, `.others` indipendente, messaggi IT/EN, notifiche al target); `Messages` aggiornati (`utils.help.public.player`, `utils.help.admin.player`, `utils.info.features`, `module.name.player`, `player.*`); `ServerWelcomeCommands` (help dinamico, info, suggerimenti `group perm` con i 20 nodi); `ConfigManager.onConfigReloading` → `PlayerManager.onConfigReloadScheduled()`.
- [x] **Iterazione dopo i test**: `/invsee` modificabile su se stessi creava slot duplicati (hotbar target e viewer sulla stessa `Inventory`) → in `InvseeMenu`, se `target == viewer`, l'area inferiore (slot 54-89) diventa 36 segnaposto; rimosso il divieto di `/invsee` su se stessi. In `PlayerManager` il volo è passato da `Abilities.mayfly` (deprecato, warning di compilazione) all'attributo `neoforge:creative_flight` con pulizia dell'attributo a logout/modulo spento.
- [x] **Test runtime (server 0.15.0 + client reale, `debug=false`)**: feed/heal (fame 16→20, saturazione 0→20; heal 14.2→20 con poison/slowness rimossi e fame/saturazione non toccate; messaggi EN sul client e IT su console); fly (attributo 1.0, doppio salto reale con `flying: 1b` e Y 79→90, off azzera attributo/flying, Creativa non applicabile, dimensione Overworld→Nether→Overworld con attributo preservato e volo usabile, respawn dopo morte per zombie con permesso mantenuto, relog con persist true → ripristinato, persist false → nessun volo/flag); god (flag `serverwelcome:god: 1b`, `/damage` su 10 tipi e `/kill` bloccati, caduta reale da y=110 senza danno, off → danno applicato, relog persist true/false); hat (mano vuota+testa vuota, indossato, scambio con testa occupata, stick come cappello, NBT invariato per perdite/duplicazioni); repair (`/repair`: mano vuota, non danneggiabile, piccone `damage=100` riparato, integro; `/repair all`: 4 oggetti riparati tra hotbar/armatura/offhand, stick e diamante intatti); ping/playtime (0 ms, offline, uso da console; `serverwelcome:playtime` 1/s con pausa a modulo spento, 925s dopo restart, lettura offline dopo kick); GUI con click reali (workbench, enderchest proprio, invsee sola lettura con click bloccati, invsee modificabile live con spostamenti reali e rifiuto di stick sullo slot elmo, trash con diamante eliminato alla chiusura e riapertura vuota); modulo `/utils player disable|enable` e `/utils module disable|enable player` (chiusura GUI, attributo 0.0, flag persistiti intatti, `feed`/`fly`/`execute as Dev run ping` bloccati, info `player=off (0/12)` 10/11, help senza riga, playtime fermo 1076→1076; enable → attributo 1.0, god ripristinato, playtime riparte); flag singoli `hat/ping/repair=false` (9/12, help/info aggiornati, blocco ovunque, chat client "Unknown or incomplete command", ripristino 12/12); permessi con Dev deoppato + gruppo `member` + `vip` (comandi unknown, help senza riga Player Management; aggiunti `serverutils.feed`/`ping` a caldo → funzionano ma `/ping Dev` rifiutato; aggiunti `.others` → `/ping Dev` e `/feed Dev` ok; help `Player Management: /feed [player], /ping [player]`); altro test con chat reale via `chat.ps1` (WScript.Shell SendKeys sul client Dev); pulizia e ripristino stato utente (creativa, slot 5, posizione casa, inventario vuoto, difficulty Easy, admin+vip, OP 4, fly/god off, `debug=false`).
- [ ] Da provare con più giocatori: `/feed|heal|fly|god <altro>`, `/invsee <altro>` con `invseeEditable=true` (area inferiore = inventario del viewer), `/enderchest <altro>`, chiusura automatica di `/invsee` se il target esce, notifiche al target da un altro giocatore (ramo "altro" e notifiche verificati da console); non testati a schermo spegnimento del fuoco da `/heal` e crafting completo nella crafting table virtuale.

**Deliverable**: modulo Player Management completo (12 comandi + `/utils player enable|disable`), permessi indipendenti `serverutils.*` integrati con gruppi interni/OP/PermissionAPI, flag per singolo comando e modulo, persistenza playtime/fly/god, menu sicuri; 11 moduli attivi, build `serverutils-0.15.0.jar`.

### Fase 19 — Porting Fabric 1.21.11 di Server Utils 0.15.0 (richiesta utente, nuovo progetto `server-welcome-fabric/`)

- [x] **Piano e ricognizione (P0)**: piano in `PORTING_FABRIC.md` (fuori `server-welcome-mod/`, non toccato); versioni verificate su meta/maven Fabric: Minecraft 1.21.11, Fabric Loader 0.20.1, Fabric API 0.141.7+1.21.11, Loom `net.fabricmc.fabric-loom-remap` 1.19.7 (richiede Gradle ≥ 9.8 e JVM 25), mappings Mojang, NightConfig 3.8.3, fabric-permissions-api 0.6.1 (0.7.x è Java 25); API Fabric/vanilla verificate su sorgenti e bytecode (Data Attachment, callback eventi, mixin, `clientInformation().language()`, `isEquippableInSlot`, `NameAndId`/`loadPlayerData`, ecc.).
- [x] **Scaffold (P1)**: `server-welcome-fabric/` con `build.gradle` (Loom remap, `modImplementation`+`include` per fabric-permissions-api con esclusione della transitiva Fabric API, `include` NightConfig), wrapper Gradle 9.9.4, `fabric.mod.json` (`id serverwelcome`, `version ${version}`, `environment: "server"`, entrypoint `com.serverwelcome.ServerWelcomeMod`, mixin), client/server dev (`run/`, `run-client/`, RCON 25576).
- [x] **Shim di portabilità (P2)**: `config/TomlConfigSpec` (NightConfig, stessa API del `ModConfigSpec` usato da `ServerWelcomeConfig`, hot reload con polling mtime ogni 20 tick + `/utils reload`); `InternalGroups` su Data Attachment persistente `serverwelcome:persisted` (`copyOnDeath`), registrazione forzata in `onInitialize()` e lettura offline del playtime da `fabric:attachments`; `perms/PermissionNode` locale + `PermissionManager` via `Permissions.check`; `compat/ServerContext`; 3 mixin prefisso (`PlayerDisplayNameMixin`, `ServerPlayerTabListMixin`, `ServerGamePacketListenerImplChatMixin`) al posto di `NameFormat`/`TabListNameFormat`/`ServerChatEvent`; `/fly` con `abilities.mayfly/flying` + `ensureFlyAbilities` + annullamento danno da caduta in `ALLOW_DAMAGE`.
- [x] **Porting moduli (P3)**: 55 sorgenti NeoForge copiati + 6 nuovi (61 `.java`), stessi package/classi/messaggi/config/GUI/suoni; `ServerWelcomeMod` riscritto come `ModInitializer` con listener Fabric (CommandRegistration, lifecycle, join/disconnect, tick, AFTER_DEATH, ALLOW_DAMAGE, callback interazione); nessun import `net.neoforged`.
- [x] **Test parità (P4, server Fabric 0.15.0 + client Fabric reale)**: `/utils info` (`Fabric 0.20.1`, 11/11 moduli, 12/12 comandi), help, join + dialog primo ingresso, prefisso `scoreboard` e `events` (display name, tab list, chat, `applyToChat`, override, refresh tab list, ritorno a scoreboard), gruppi `[Admin] [VIP]`, deop + `member` → comandi nascosti e `PermissionAPI -> false`, economia (playtime +$10/104 s, kill +$2, `shop buy homes_slot`), kit (`claim starter`, `buy boom` ×2, GUI shop con click reale), case/warp (delay 3 s), TPA messaggi senza richieste, suoni (`debug=true` → `Suono:`), hot reload config e `/utils reload`; Player Management: feed/heal/fly (doppio salto, dimensioni, caduta y=95)/god (`/damage` 5 tipi, `/kill`, caduta y=95, off)/hat/repair/repair all/ping/playtime/invsee/enderchest/workbench/trash; persistenza Data Attachment verificata in NBT (`fabric:attachments`) e dopo restart; stato finale ripristinato (`debug=false`, 11/11, Dev `[Admin] [VIP]` OP 4 creativa inventario vuoto).
- [x] **Bug trovato e corretto**: al relog Fabric scartava `serverwelcome:persisted` (`Found unknown attachment type`) perché l'allegato veniva inizializzato tardi → `InternalGroups.register()` in testa a `onInitialize()`; verificato ripristino di saldo/playtime/gruppo/aggiuntivi/slot case dopo restart.
- [x] **Docs e git (P5)**: `server-welcome-fabric/README.md` + `CHANGELOG.md` [0.15.0]; aggiornati `README.md`, `PORTING_FABRIC.md` (esito), `ARCHITETTURA_TECNICA.md` §20, `CONFIGURAZIONE.md`, `VERIFICHE_TECNICHE.md` §25, `RISCHI_E_TEST.md`; repo git del progetto Fabric (branch `feat/porting-fabric`, merge `--ff-only` su `main`).
- [ ] Test live restrizioni interazione (barili/letti/item frame): rimandato all'utente; non testati LuckPerms installato, TPA completo con due player, `/invsee` modificabile e su altri giocatori.

**Deliverable**: `server-welcome-fabric/build/libs/serverutils-0.15.0.jar` (740.325 byte, 3 jar-in-jar inclusi: NightConfig core/toml 3.8.3 e fabric-permissions-api 0.6.1) con parità di gioco rispetto a NeoForge 0.15.0; differenze solo strutturali (`fabric.mod.json`/entrypoint, riga `Fabric 0.20.1` in `/utils info`, path NBT `fabric:attachments.serverwelcome:persisted`, LuckPerms via fabric-permissions-api, hot reload via polling, mixin `events`, callback interazione).

### Fase 20 — Messaggi automatici: modulo `broadcast`, messaggi/intervallo/mondi da comando (richiesta utente, versione 0.16.0 su NeoForge e Fabric)

- [x] **Decisioni e formato**: nuovo modulo `broadcast` (12° modulo) con file dedicato `config/serverwelcome-broadcasts.toml` (`intervalSeconds` 5..86400 default 300, `worlds` `["*"]` = tutti i mondi o elenco di dimensioni, `messages` in rotazione, 2 messaggi predefiniti, colori `&`/`§`, `{server}` = `welcome.serverName`); flag `[broadcast] enabled` in `serverwelcome-common.toml`; nessun suono dedicato.
- [x] **NeoForge (0.16.0)**: `broadcast/BroadcastsConfig` (lettura/scrittura TOML con escape, validazione e avvisi), `broadcast/BroadcastManager` (timer a tick, rotazione, filtro per `player.level().dimension().identifier()`, invio automatico/manuale, CRUD persistente con stato ripristinato su errore), `command/BroadcastCommands` (`/utils broadcast list|add|set|remove|interval|worlds all|add|remove|send [indice]`, `IdentifierArgument` per le dimensioni, suggerimenti indici/mondi); integrazione in `ModuleId`, `ModuleManager`, `ModulesConfig`, `ServerWelcomeConfig`, `ConfigManager` (init/reload/log), `ServerWelcomeMod` (`ServerTickEvent.Post`), `ModuleCommands` (`resetTimer`), `ServerWelcomeCommands` (nodo admin, help, info con `broadcast=%s (%s messaggi, %ss)`), `Messages` IT/EN.
- [x] **Test NeoForge (server 0.16.0 + client reale)**: migrazione 12/12 e `[broadcast]` aggiunto in common; file creato; `/utils info` `broadcast=on (2 messaggi, 300s)`; `add/set/remove/interval` con file e lista aggiornati; errori indice/intervallo; invio automatico 5s con `{server}` e colori in chat; filtro mondi (the_nether vs overworld, più mondi, ritorno a `*`, `worlds all`, dimensione non valida, `send` senza destinatari); modulo off/on e `broadcast.enabled=false` via hot reload FML; `/utils reload` con file valido/rotto/fuori regola; ripristino default.
- [x] **Port Fabric (0.16.0)**: `BroadcastsConfig` e `BroadcastCommands` identici a NeoForge; `BroadcastManager` adattato solo per `ServerContext.configDir()` e senza il listener NeoForge; tick in `ServerTickEvents.END_SERVER_TICK`; stesse modifiche a config/moduli/help/info/messaggi; hot reload via polling e `/utils reload`.
- [x] **Test Fabric (server 0.16.0 + client reale)**: stessi comandi e messaggi; `serverwelcome-broadcasts.toml` identico byte per byte a NeoForge; invio automatico e filtro mondi (Overworld/Nether); modulo off/on e flag via polling; `/utils reload` valido/rotto/fuori regola; persistenza dopo restart (3 messaggi, 7s, `the_end`) e ripristino default; stato finale pulito, `debug=false`, 12/12.
- [x] **Docs e git**: CHANGELOG/README dei due progetti, `README.md`, `ARCHITETTURA_TECNICA.md` §21, `CONFIGURAZIONE.md`, `VERIFICHE_TECNICHE.md` §26, `RISCHI_E_TEST.md`, `PORTING_FABRIC.md` §5; commit su branch `feat/broadcast` e merge fast-forward su `main` in entrambi i repo.
- [ ] Da provare con più client reali in mondi diversi (filtro verificato con un client spostato tra Overworld e Nether).

**Deliverable**: modulo Messaggi automatici completo su NeoForge e Fabric (`serverutils-0.16.0.jar`: NeoForge 357.855 byte, Fabric 770.318 byte), messaggi/intervallo/mondi modificabili da `/utils broadcast ...` e a mano nel file, invio periodico in tutti i mondi o solo in quelli scelti.

### Fase 21 — Suono di notifica dei messaggi automatici, attivabile da comando, udito da ogni player (richiesta utente, versione 0.17.0 su NeoForge e Fabric)

- [x] **Decisioni e API**: suono vanilla del registro con default `minecraft:block.note_block.pling` ("ding"), chiavi `soundEnabled` (default true), `soundId`, `soundVolume` (0.1..2.0, default 0.9), `soundPitch` (0.5..2.0, default 1.4) in `serverwelcome-broadcasts.toml`; invio con `ClientboundSoundPacket` + `player.connection.send(...)` (verificati con `javap`: in 1.21.11 `ServerPlayer` non ha `playNotifySound`; costruttore pacchetto con `Holder<SoundEvent>`, `SoundSource.MASTER`, coordinate, volume, pitch, seed; `BuiltInRegistries.SOUND_EVENT.get/containsKey/keySet`) per far sentire il suono una volta sola a ogni destinatario a qualsiasi distanza; rispetto di `[sounds] enabled/volume`.
- [x] **NeoForge (0.17.0)**: `BroadcastsConfig` (`Data` con 4 campi sound, parsing tollerante con avvisi, scrittura chiavi), `SoundService.notification`, `BroadcastManager` (getter, `soundSummary()`, `setSoundEnabled/Id/Volume/Pitch`, invio per destinatario in `broadcastAt`, log con `suono: ...`), `BroadcastCommands` (`/utils broadcast sound [on|off|set <suono>|volume <v>|pitch <v>]`, suggerimenti dai suoni del registro, riga suono in `list`, errori dedicati), `Messages` IT/EN, `ModulesConfig`.
- [x] **Test NeoForge (server 0.17.0 + client reale, `debug=true` poi `debug=false`)**: default su file 0.16 senza avvisi; `sound on/off` con log `Suono:` presente/assente; `set experience_orb.pickup` e rifiuto `non_esiste`; `volume 0.5`/`pitch 0.8` con log `(vol=0.50, pitch=0.8)` e range rifiutati; `[sounds] enabled=false` via hot reload → nessun suono; filtro mondi + suono; automatico 5 s con ding; persistenza dopo restart e ripristino default.
- [x] **Port Fabric (0.17.0)**: `BroadcastsConfig`, `SoundService`, `BroadcastCommands`, `Messages`, `ModulesConfig` identici a NeoForge; `BroadcastManager` adattato solo per `ServerContext.configDir()`; file `serverwelcome-broadcasts.toml` di default identico byte per byte a NeoForge.
- [x] **Test Fabric (server 0.17.0 + client Fabric reale)**: stessi comandi/messaggi/log; `sound off` senza suono e `on` con suono; cambio suono; volume/pitch e range; `[sounds] enabled=false` via polling; filtro mondi; automatico 5 s; `/utils reload` con 4 valori sound non validi → 4 avvisi e default; persistenza dopo restart; stato finale pulito, `debug=false`, 12/12.
- [x] **Docs e git**: CHANGELOG/README dei due progetti, `README.md`, `ARCHITETTURA_TECNICA.md` §21, `CONFIGURAZIONE.md`, `VERIFICHE_TECNICHE.md` §27, `RISCHI_E_TEST.md`, `PORTING_FABRIC.md` §5; commit su branch `feat/broadcast-sound` e merge fast-forward su `main` in entrambi i repo.
- [ ] Da sentire a schermo: resa audio reale del ding (l'ambiente di test non ha uscita audio; verificati pacchetto e log); invio con più client reali in mondi diversi.

**Deliverable**: suono di notifica (ding) per i messaggi automatici su NeoForge e Fabric (`serverutils-0.17.0.jar`: NeoForge 364.490 byte, Fabric 776.844 byte), attivabile/disattivabile e configurabile da `/utils broadcast sound ...`, udito da ogni destinatario del messaggio.

### Fase 22 — Hardening sicurezza dei permessi: identità reale del chiamante e audit anti-escalation (richiesta utente, versione 0.18.0 su NeoForge e Fabric)

- [x] **Audit completo**: albero `/utils` (`requires(canAdmin)`/`adminGate` su tutti i nodi admin, `module`/`player enable|disable` sempre per admin), comandi pubblici (`/balance <player>` admin, `/serverkits` claim/buy sicuri, `/shop` offerte validate, homes/warps/tpa player-only e richieste validate, `/setwarp`/`/delwarp` con `canManageFromSource`), Player Management (`.others`, `repair.all`, modulo+flag+permesso), gruppi/permessi (regex, match esatto, nessun wildcard), dati player solo server-side.
- [x] **Vulnerabilità trovata e corretta**: `source.getPlayer()` legge l'entity corrente di `CommandSourceStack`, sostituibile con `/execute as <altro>` (in vanilla `/execute` richiede OP 2; difesa in profondità per mod/plugin che lo concedono). API verificate con `javap`: `withEntity` conserva `source`/`permissions`; `ServerPlayer#commandSource()` pubblico, usato da `createCommandSourceStack()`; `ServerPlayer` non implementa `CommandSource` (istanza interna `ServerPlayer$3`).
- [x] **Fix**: `PermissionManager.callerPlayer` legge il campo `source` originale (Mixin `CommandSourceStackAccessor`, `@Accessor("source")`) e risale al player per identità con `player.commandSource()`; sorgenti non-player → `null` → permesso del command source (OP 2+); errore → `null` (fail-closed); debug log `Chiamante comando`. Applicato a `ServerWelcomeCommands.canAdmin`, `PlayerPermissions.has`, `WarpsCommands.canManageFromSource`.
- [x] **Mixin NeoForge**: `serverwelcome.mixins.json` + `[[mixins]] config = "serverwelcome.mixins.json"` in `neoforge.mods.toml`, `com.serverwelcome.mixin.CommandSourceStackAccessor`; **Fabric**: accessor aggiunto a `serverwelcome.mixins.json` (rimappato a `field_9819`).
- [x] **Test NeoForge 0.18.0 + client reale**: mixin applicato nei log; member OP 0 da chat → tutti i comandi admin/player negati (`player=Dev`, `PermissionAPI -> false`), suono non modificato; RCON `execute as Dev run ...` con Dev member → consentito con `sorgente non-player (entity=Dev)`; admin interno OP 0 da chat → consentito (`gruppo interno 'admin'`), `/setwarp`/`/delwarp` ok; `serverutils.feed` su `member` OP 0 → `/feed` ok poi negato; ripristino.
- [x] **Test Fabric 0.18.0 + client Fabric reale**: stessi risultati (member negato da chat con `player=Dev`; RCON `execute as Dev` ok; admin interno OP 0 ok con `/setwarp`/`/delwarp`; `serverutils.feed` OP 0 ok/negato); stato finale pulito, `debug=false`.
- [x] **Docs e git**: CHANGELOG/README dei due progetti, `README.md`, `ARCHITETTURA_TECNICA.md` §22, `CONFIGURAZIONE.md`, `VERIFICHE_TECNICHE.md` §28, `RISCHI_E_TEST.md` rischio 13 + checklist, `PORTING_FABRIC.md` §5.2; commit su branch `feat/security-hardening` e merge fast-forward su `main` in entrambi i repo.
- [ ] Da verificare con mod/plugin esterni che concedono `/execute` a player non-OP e con LuckPerms installato (provider esterno configurato dall'admin).

**Deliverable**: sistema di permessi con valutazione sul chiamante reale su NeoForge e Fabric (`serverutils-0.18.0.jar`: NeoForge 366.407 byte / 59 sorgenti, Fabric 778.281 byte / 65 sorgenti), audit documentato e test negativi con client reale.

### Fase 23 — Messaggi automatici per-broadcast: intervallo, suono e testo indipendenti (richiesta utente, versione 0.19.0 su NeoForge e Fabric)

- [x] **Formato 0.19**: `serverwelcome-broadcasts.toml` con `worlds` globale e `[[broadcasts]]` (per voce `text`, `intervalSeconds` 5..86400 default 300 = attesa prima di quel broadcast, `soundEnabled`, `soundId`, `soundVolume` 0.1..2.0, `soundPitch` 0.5..2.0); default 2 broadcast 300 s + ding 0.9/1.4; validazione per voce con avvisi; max 100 broadcast.
- [x] **Migrazione automatica 0.16-0.18**: `messages` + chiavi globali → un `[[broadcasts]]` per messaggio con gli stessi valori, log `File messaggi automatici in formato 0.16-0.18: convertito a [[broadcasts]] (N broadcast)` e file riscritto (all'avvio e a `/utils reload`).
- [x] **Timer per voce**: `BroadcastManager` usa `Entry` e l'intervallo del prossimo broadcast (`resetTimer`/`onServerTick`); senza destinatari indice fermo e riprova dopo lo stesso intervallo; `sendNext` avanza e ricarica, `sendIndex` no; modifiche a testo/intervallo/struttura azzerano il timer, quelle del suono no; log `intervalli: ...` e debug `(intervallo=Xs, suono=...)`.
- [x] **Comandi**: `add` (default 300 s/ding), `set <indice> <testo...>`, `remove <indice>`, `interval <indice> <secondi>`, `sound <indice> [on|off|set <suono>|volume <v>|pitch <v>]`, `worlds`, `send [indice]`, `list` (`[i] (Xs) testo` + riga suono); help aggiornato; `/utils info` → `broadcast=on (N messaggi)`; messaggi IT/EN aggiornati.
- [x] **Test NeoForge 0.19.0**: migrazione da file 0.18 (2×300 s); configurazione 5 s/9 s + experience_orb 0.60/1.2 + sound off su #2; `send 1/2`; automatico 2/2→1/2 (+5 s)→2/2 (+9 s)→1/2 (+5 s) con suoni per voce; errori; add/set/interval/sound/remove; reload con 7 avvisi e default; ripristino default 300 s/ding.
- [x] **Test Fabric 0.19.0**: migrazione da file 0.18 personalizzato (3×1000 s, testi preservati); configurazione 5 s/8 s/6 s con experience_orb/bell/off; `send 1/2/3` con suoni corretti; automatico 6 s/5 s/5 s; errori/range; configurazione riportata allo stato scelto dall'utente, `debug=false`.
- [x] **Docs e git**: CHANGELOG/README dei due progetti, `README.md`, `ARCHITETTURA_TECNICA.md` §21.5, `CONFIGURAZIONE.md`, `VERIFICHE_TECNICHE.md` §29, `RISCHI_E_TEST.md`, `PORTING_FABRIC.md` §5.3; commit su branch `feat/per-broadcast-settings` e merge fast-forward su `main` in entrambi i repo.

**Deliverable**: broadcast con testo, intervallo e suono indipendenti su NeoForge e Fabric (`serverutils-0.19.0.jar`: NeoForge 370.575 byte, Fabric 782.499 byte), migrazione automatica dei file esistenti e comandi `/utils broadcast ...` per-voce.

### Fase 24 — Cooldown dei kit (richiesta utente, versione 0.20.0 su NeoForge e Fabric)

- [x] **Dati kit**: `Kit` record con `cooldownSeconds` (0 = nessun cooldown; clamp a 0); `KitsConfig` con `DEFAULT_COOLDOWN_SECONDS=0`, `MAX_COOLDOWN_SECONDS=604800`, lettura tollerante (`cooldownSeconds` mancante = 0 senza avviso; non numerico/non intero/fuori range = 0 con avviso) e scrittura `cooldownSeconds = N` dopo `price`; header aggiornato.
- [x] **Persistenza cooldown**: `KitManager.KEY_KIT_COOLDOWNS = "serverwelcome:kit_cooldowns"` in `PlayerPersisted` (kitId → epoch millis); `cooldownRemainingSeconds(player, kit)` (0 se kit senza cooldown; ceil dei secondi), `blockedByCooldown` (messaggio `kit.cooldown` + suono errore + debug), `markCooldown` (solo kit con cooldown > 0).
- [x] **Applicazione**: controllo in `useKit` (tutti i tipi, prima di addebito/sblocco/consegna) e in `claimKit` (free e permanent sbloccato); `markCooldown` dopo ogni consegna riuscita; `give` admin bypassa e non imposta cooldown; `replaceItems`/`setDisplayName`/`setTypePrice` mantengono il cooldown; `create` parte da 0.
- [x] **Admin e visualizzazione**: `KitManager.setCooldown` + `AdminStatus.INVALID_COOLDOWN`; comando `/utils kit cooldown <id> <secondi>` (Brigadier 0..604800); `kit.admin.cooldown.set`, `kit.err.invalidCooldown`; righe di `list`/`kit list` con `cooldown: <Xs|nessuno>` e `(disponibile tra N s)` per il player; lore negozio `Cooldown: N s` / `Disponibile tra: N s`; help aggiornato.
- [x] **Test NeoForge 0.20.0** (server + client reali): file 0.19 senza campo → 4 kit con cooldown nessuno; `/utils kit cooldown starter 8` → file riscritto con `cooldownSeconds` per tutti; claim + claim/buy immediati rifiutati con tempo rimanente; superato il cooldown claim riuscito; `give` admin durante cooldown ok e senza impostarlo; `vip` permanente sbloccato; `boom` singolo con addebito solo al primo acquisto; kit permanente di prova creato/sbloccato/riscattato/eliminato; saldo ripristinato; avvisi su file manomesso (`-5`, `"abc"`, `12.5`); cooldown 120 s persistente dopo riavvio server + riconnessione client; cooldown riportati a 0 e file canonico.
- [x] **Test Fabric 0.20.0** (server + client reali): stessi controlli (file kit 0.19 senza campo → cooldown nessuno, impostazione cooldown, claim/buy bloccati e poi riusciti, visualizzazione list e lore GUI, file invalido con avvisi, persistenza dopo riavvio/relog, ripristino configurazione e `debug=false`).
- [x] **Docs e git**: CHANGELOG/README dei due progetti, `README.md`, `CONFIGURAZIONE.md`, `ARCHITETTURA_TECNICA.md` §12.1, `VERIFICHE_TECNICHE.md` §30, `RISCHI_E_TEST.md` rischio 14 + checklist, `PORTING_FABRIC.md` §5.4; commit su branch `feat/kit-cooldowns` e merge fast-forward su `main` in entrambi i repo.

**Deliverable**: cooldown configurabile per ogni kit su NeoForge e Fabric (`serverutils-0.20.0.jar`: NeoForge 373.761 byte / 59 sorgenti, Fabric 785.685 byte / 65 sorgenti), comando `/utils kit cooldown <id> <secondi>`, persistenza in `PlayerPersisted` e visualizzazione in liste/negozio.

## Ordine di priorità (se il tempo è limitato)

1. Gruppi/permessi interni (valore alto, rischio basso).
2. Restrizioni interazione (valore alto, rischio basso).
3. Prefisso (valore alto, rischio medio per conflitti).
4. Dialog (valore medio, rischio basso dopo verifica classi 1.21.11).
5. Bridge Bukkit/Vault (solo se necessario per plugin esterni).

## Rischi principali

- **ArcLight 1.21.11 è una branch sperimentale/legacy** → bloccare versione, testare, non aggiornare senza regressione.
- **`forward-permission`** può cambiare l'esito di `PermissionAPI` → fallback interno/OP obbligatorio.
- **Conflitti plugin tab list/chat** → una sola fonte per il prefisso; test con stack reale.
- **Predizione client sulle interazioni** → testare barili, letti, item frame per desync; usare `InteractionResult.FAIL`.
- **Letti = 16 ID distinti** → usare tag `#minecraft:beds`, mai `minecraft:bed`.
- **Dialog** → classi verificate su 21.11.x, ma pin versione e fallback chat.
- **Permessi verso plugin esterni** → senza bridge o permission plugin non sono visibili: comunicarlo chiaramente.

## Metriche di successo (MVP)

- Il client senza questa mod entra e gioca (nei limiti dei requisiti del server).
- Dialog appare entro `delayTicks` + 1 s dal join.
- Prefisso visibile in tab list e nametag (modalità `scoreboard`); in modalità `events` in tab list e chat/messaggi.
- Nuovo player riceve il gruppo `member`; nessuna sovrascrittura di gruppi esistenti.
- Barili, letti (tutti i colori) e item frame non sono interagibili in survival; creative sì.
- Nessun errore in console su join/interazione normale.
- Reload config applica le modifiche senza restart.

---

## Pipeline operativa per le estensioni (aggiunte)

Procedura seguita per le estensioni richieste dall'utente — economia 0.7.0, kit system 0.8.0, rebranding Server Utils + help/info 0.9.0 — e affinata con le lezioni apprese strada facendo. Vale per ogni nuova funzione che tocchi comandi, config, persistenza, GUI o naming. Ordine consigliato: **capire → verificare le API → scrivere → compilare → provare sul server reale → documentare → chiudere il branch**.

### Fase A — Ricognizione e requisiti (prima di scrivere codice)

- Rileggere i file coinvolti (`ServerWelcomeCommands`, `Messages`, `ConfigManager`, `PermissionManager`, `EconomyManager`, `KitManager`, `PlayerPersisted`, template `neoforge.mods.toml`) e allinearsi ai pattern già usati.
- Elencare i punti di contatto dell'aggiunta: config, persistenza, manager, comandi, messaggi IT/EN, permessi, GUI, documentazione.
- Scegliere i nomi verificando i conflitti con comandi vanilla o di altre mod (es. `/kit` → `/serverkits`). Se si rinomina qualcosa, **tenere stabili gli identificativi interni** (mod id, package, file `serverwelcome-*.toml`, chiavi `serverwelcome:*`, nodi permesso) e cambiare solo display name, artefatto, prefisso messaggi e comando, aggiungendo eventuali alias legacy.
- Fissare default e limiti come costanti (max id 32, prezzi ≥ 0, intervalli, ecc.) e decidere i casi limite (saldo insufficiente, inventario pieno, console senza player, id duplicato).
- Se un requisito è ambiguo, scegliere l'opzione più semplice e coerente con l'esistente e dichiararla nel riepilogo finale.

### Fase B — Verifica API sulla versione esatta (prima di usarle)

- Per ogni classe/method nuovo: `javap -cp <jar in ~/.gradle/caches/modules-2/files-2.1/...> -p <classe>` (se la classe non si trova in un jar, cercarla con `System.IO.Compression.ZipFile` tra i jar della cache).
- API già verificate e relative trappole (dettagli in `VERIFICHE_TECNICHE.md`):
  - 1.21.11: `Identifier` (non `ResourceLocation`), `CompoundTag.getString/getBoolean/getCompound/getDouble` restituiscono `Optional` (`getBooleanOr`/`getDoubleOr`/`getStringOr`), `ServerPlayer#getLanguage()`, `PlayerTeam#setPlayerPrefix`, `player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)`.
  - Brigadier: `word()`/`string()` rifiutano `:` non quotato → `greedyString()` per ID/tag/nomi composti; `DoubleArgumentType.doubleArg(min, max)` per importi.
  - Oggetti: `DataComponents.CUSTOM_NAME`/`LORE` (`new ItemLore(...)`); `ItemStack.CODEC` + `RegistryOps.create(NbtOps.INSTANCE, server.registryAccess())` richiede i registri del server → caricare in `ServerStartedEvent`, non nel costruttore della mod; `TagParser.parseCompoundFully` per lo SNBT.
  - GUI: `ChestMenu(MenuType.GENERIC_9x6, id, inv, container, 6)`, `SimpleContainer`, `SimpleMenuProvider` + `player.openMenu`; `broadcastChanges()` è sicuro anche senza `synchronizer`.
  - Metadati: `ModList.get().getModContainerById(id)` → `getModInfo().getVersion()` (`IModInfo`), `ModList.get().isLoaded(id)`.
  - Eventi: `ServerTickEvent.Post` (coda join, tempo giocato), `LivingDeathEvent` con `DamageSource.getEntity()`.
  - Comandi: **Brigadier 1.3.10 `ArgumentBuilder.requires(...)` SOSTITUISCE la condizione precedente** (non la combina: verificato con `javap -c`): per sommare più condizioni (es. admin + modulo) usare un'unica lambda. `MinecraftServer#getCommands()` → `Commands.sendCommands(ServerPlayer)` (presente in 1.21.11) per reinviare l'albero comandi a un player dopo cambi di permessi/moduli.
  - NightConfig 3.8.2: `UnmodifiableConfig.valueMap()` è `@Deprecated` → usare `entrySet()` (`Entry#getKey()`).
- Se un'API non è quella attesa, adattare il design **prima** di scrivere il codice.

### Fase C — Branch e versionamento

- `git checkout -b feat/<nome>` da `main` pulito; `mod_version` in `gradle.properties` (minor +1: 0.7.0 → 0.8.0 → 0.9.0) e voce `[versione]` in cima a `CHANGELOG.md`.
- Ricordare: il repo git è **solo** `server-welcome-mod/`; i 6 `.md` della root non sono tracciati da git (restano modifiche locali da controllare a mano) e `run/`/`run-client/` sono ignorati.

### Fase D — Implementazione

- Package dedicato per la funzione (es. `economy/`, `kit/`, `config/KitsConfig`), classi piccole con responsabilità chiara.
- Riusare l'infrastruttura esistente: `TextParser` (placeholder/colori), `Messages` + `Lang` (IT/EN in base alla lingua del sorgente), `ConfigManager.debug`, `PermissionManager.canAdmin`, persistenza in `PlayerPersisted` con chiavi `serverwelcome:*`.
- Nuove chiavi messaggio **sempre in coppia IT/EN**; log del server sempre in italiano; per i log usare `TextParser.toLogText` (`§` → `&`) perché FML rimuove `§` dai log.
- Comandi: sottocomandi admin sotto l'albero `/utils` con `requires(canAdmin)` sul proprio nodo; comandi pubblici registrati a parte (vedi `/balance`, `/serverkits`).
- Config: file nuovi con NightConfig (come gruppi/kit) perché `ModConfigSpec` non supporta array di tabelle; valori in `serverwelcome-common.toml` modificabili da comando con `ConfigValue.set(...)` + `ServerWelcomeConfig.SPEC.save()` (preserva i commenti e invia `Reloading`; il watcher FML può fare un secondo reload, innocuo).
- GUI: solo classi vanilla, nessuna classe client; bloccare ogni click che non sia un'azione prevista (`clicked` senza `super`, `quickMoveStack` → `EMPTY`).
- Se cambia il comando o il nome: aggiornare anche i riferimenti nei messaggi (`prefix.set.empty`, `kit.admin.created`, ...) e nei commenti dei file di config generati (`GroupsConfig`, `KitsConfig`).

### Fase E — Compilazione e build

- `.\gradlew.bat compileJava --console=plain 2>&1 | Where-Object { $_ -match "Note:|warning|error|BUILD|FAILED|\.java:|symbol|location" } | Select-Object -Last 20`: output filtrato, si vedono solo errori/note.
- A codice pronto: fermare il server con RCON `stop`, attendere qualche secondo, `.\gradlew.bat build`, controllare `build/libs/`. Se l'artefatto è stato rinominato (`archivesName`), rimuovere il jar della versione precedente rimasto in `build/libs/`.
- Estrarre e controllare `META-INF/neoforge.mods.toml` dal jar (modId, version, displayName) quando si tocca il naming.
- Avviare il server con lo script dedicato **senza pipe** (vedi Fase F).

### Fase F — Test runtime (server dev + client reale)

- **Avvio**: `start-server.ps1` in una chiamata shell dedicata, senza `|` né reindirizzamenti (`| Out-Null`, `| Select-Object` tengono appeso il processo e possono bloccare/killare server o client). Attesa dei log chiave (`Server Utils caricato (...)`, `Kit caricati (...)`, `Done`), controllo WARN/ERROR.
- **Stato utente**: l'utente può essere in gioco e testare in tempo reale → non cancellare item/dati senza motivo; se un test modifica saldo, gruppo, OP o flag, salvare lo stato iniziale e ripristinarlo (incluso `debug=false`).
- **RCON** (`rcon.ps1 -Command "..."`, senza `/` iniziale):
  - console/RCON = italiano e permessi pieni;
  - `execute as Dev run ...` = lingua ed entità di Dev (es. inglese) ma **permessi del command source (console)** → va bene per testare i testi EN e leggere l'inventario di Dev, **non** è un test di permessi.
- **Cosa testare**: percorso felice, errori e validazioni, casi limite (saldo insufficiente, id duplicato/troppo lungo, kit inesistente, `create` da console), persistenza dopo restart (`stop` + start), stato salvato in `PlayerPersisted` (`data get entity Dev NeoForgeData.PlayerPersisted`).
- **GUI**: apertura via `execute as Dev run <comando> shop` e verifica log (`negozio aperto (N kit)`, nessun errore client); il click reale non è automatizzabile da RCON → la logica del click richiama lo stesso metodo dei comandi (verificabile con `/serverkits buy`), il click positivo e la resa grafica vanno confermati a schermo (dall'utente o guardando il client). Un click su kit non acquistabile produce il messaggio d'errore nei log e conferma la gestione del click.
- **Permessi**: per provare un player non admin serve il client reale: `utils group set Dev member`, `deop Dev`, `kick Dev ...`, riconnessione con `start-client.ps1 -KillExisting`; con `debug=true` verificare `Permesso serverwelcome.admin per Dev: PermissionAPI -> false` e l'assenza dei sottocomandi admin; ripristinare `utils group set Dev admin`, `op Dev`, `debug=false`, riconnettere. Un cambio gruppo senza deop/relog può non aggiornare il command tree del client → riconnettere sempre.
- **Test kill** (economia): `/summon minecraft:zombie -30 80 30 {NoAI:1b}` + `/damage @e[type=minecraft:zombie,x=-30,y=80,z=30,distance=..5,limit=1] 200 minecraft:player_attack by Dev`; armor stand e `/kill` senza player non danno ricompensa; player-vs-player richiede due client (non testato).
- **Debug**: attivare `debug=true` nel file di config (hot reload FML) e rimetterlo `false` a fine test.
- **Client**: `start-client.ps1 -KillExisting` in chiamata dedicata; verificare processo `Minecraft NeoForge*` con finestra e log client senza ERROR/Exception.
- **Limiti noti**: `run/` e `run-client/` sono separati; la mod è `DEDICATED_SERVER`, il client non la carica; niente test automatici (verifica = build + run + RCON + log).

### Fase G — Documentazione (mappa dei file)

| File | Cosa aggiornare |
|---|---|
| `README.md` (root) | Stato: bullet della nuova versione (fatto / verificato / da provare), struttura e jar corrente, titolo se cambia il naming |
| `CONFIGURAZIONE.md` | File di config, opzioni, tabella comandi, stato di implementazione |
| `ARCHITETTURA_TECNICA.md` | Nuova sezione numerata (classi, API, flussi) + tabella comandi aggiornata; nessuna sezione vecchia stravolta |
| `PIANO_E_PIPELINE.md` | Nuova Fase numerata con checkbox `[x]` e note di verifica |
| `RISCHI_E_TEST.md` | Sezione `#### <funzione> (<versione>)` con `[x]` verificato e `[ ]` da provare a schermo |
| `VERIFICHE_TECNICHE.md` | Nuova sezione `## N. <funzione> — implementazione e test (<versione>)`: API, test runtime, limiti |
| `server-welcome-mod/CHANGELOG.md` | Voce `[versione]` in cima (Aggiunto / Modificato / Corretto) |
| `server-welcome-mod/README.md` | Versione, comandi, stato |

- **UTF-8**: controllo stretto di tutti i `.md` e `.java` modificati (`[Text.UTF8Encoding]::new($false, $true)` su `ReadAllBytes`). PowerShell 5 può mostrare gli accenti corrotti in output: il file resta corretto.
- **Documenti storici vs attivi**: in `CHANGELOG.md` e nelle sezioni già chiuse di `VERIFICHE_TECNICHE.md` i comandi dell'epoca restano quelli (sono log storici); tabelle, architettura e configurazione usano il naming attuale.
- **Rename di comando o nome — trappola del replace globale**: sostituire `/vecchio` con `/nuovo` in modo cieco rovina i percorsi che contengono la stessa sequenza (`config/vecchio-common.toml`, `build/libs/vecchio-0.8.0.jar`, `com/vecchio/`, `vecchio-groups.toml`). Sostituire solo `/vecchio ` (con spazio) e `` `/vecchio` `` e poi fare grep di controllo per pattern rotti (`com/utils`, `utils-common.toml`, `utils-groups.toml`, `utils-kits.toml`, `build/libs/utils-`).
- Dopo un rename controllare anche i nomi dei file di config: **non** vanno rinominati (compatibilità); il nome del jar sì, se cambia `archivesName`.

### Fase H — Commit, merge e verifica finale

- `git status` → `git add -A` → commit Conventional Commits sul branch (`feat(<ambito>): ... (<versione>)`) → `git checkout main` → `git merge --ff-only feat/<nome>` → `git log --oneline -3` e `git status` pulito.
- Controllo ambiente finale: `list` (client connesso), `<comando> info` (versione, stato, funzioni), `debug=false` in `serverwelcome-common.toml`, `ops.json` con il livello atteso, nessun WARN/ERROR nel log server, processo client con finestra Minecraft.
- **Lasciare server e client aperti** e riepilogare all'utente in italiano: comandi nuovi e come si usano, cosa è stato verificato, cosa resta da provare a schermo, ambiente lasciato attivo, prossimi passi.

### Checklist rapida (da copiare per ogni estensione)

- [ ] Requisiti e nomi decisi (conflitti comando controllati, identificativi interni stabili)
- [ ] API nuove verificate con `javap` sulla versione esatta
- [ ] Branch `feat/...` + versione + CHANGELOG
- [ ] Implementazione con messaggi IT/EN, log in italiano, persistenza `serverwelcome:*`
- [ ] `compileJava` pulito → server fermato → `build` → jar controllato
- [ ] Test runtime: felice, errori, casi limite, persistenza dopo restart, EN via `execute as Dev`
- [ ] Test permessi con client reale non admin (deop + gruppo + relog) e ripristino
- [ ] Testo/GUI a schermo segnato come "da provare" se non automatizzabile
- [ ] `debug=false`, saldo/gruppi/OP ripristinati, kit demo intatti
- [ ] 6 `.md` root + `CHANGELOG.md` + `README.md` modulo aggiornati, UTF-8 verificato, nessun replace globale cieco
- [ ] Commit sul branch, merge `--ff-only` su `main`, working tree pulito
- [ ] Controllo finale ambiente (server attivo con la versione corrente, client connesso) e riepilogo in italiano

### Insidie scoperte (lezioni apprese)

1. **`execute as <player> run ...` non testa i permessi del player**: il command source resta quello di chi invia (console/RCON) e conserva i suoi permessi. Per i permessi serve un client reale non admin riconnesso.
2. **Il command tree del client** viene ricostruito dal server quando cambiano i permessi (deop) o al relog; un cambio gruppo interno da solo può non bastare → riconnettere.
3. **`requires` per singolo sottocomando**: dopo il rebranding `help`/`info` sono pubblici e gli altri nodi hanno `requires(canAdmin)` individuale (anche `KitCommands.adminNode()`); il `requires` sul nodo radice non c'è più.
4. **Mai pipe sugli script di avvio** (`start-server.ps1`, `start-client.ps1`): il processo resta appeso; invocarli da soli in una chiamata dedicata.
5. **`ItemStack.CODEC` + `RegistryOps`** richiede i registri del server: caricare i kit su `ServerStartedEvent`; nel costruttore della mod i registri non esistono ancora.
6. **`CompoundTag` in 1.21.11** restituisce `Optional` per i getter; usare i metodi `*Or`.
7. **FML e `§`**: i log rimuovono il simbolo; usare `toLogText` (`§` → `&`) nei log e lasciare `§`/`&` nei `Component` destinati al client.
8. **File di config e nomi**: il rebranding cambia display name, artefatto e comando, non i nomi dei file `serverwelcome-*.toml` né le chiavi dati; i jar vecchi restano in `build/libs/` finché non si cancellano a mano.
9. **Doc root fuori git**: le modifiche ai 6 `.md` non compaiono in `git status`; verificarle a parte (UTF-8 + grep dei pattern obsoleti).
10. **Stato utente**: l'utente gioca mentre si testa; chiedere/rispettare i suoi cambiamenti (kit rinominati, intervallo economia, saldo) e ripristinare solo ciò che è stato toccato dai test. Attenzione: il saldo può aumentare da solo per la ricompensa tempo giocato durante i test (controllare il log prima di ripristinare un valore vecchio).
11. **Brigadier `requires` sostituisce**: `.requires(a).requires(b)` tiene solo `b` (verificato in Brigadier 1.3.10 con `javap -c`); combinare sempre in una singola lambda (`source -> canAdmin(source) && ModuleManager.isEnabled(module)`).
12. **Albero comandi del client**: dopo aver cambiato le condizioni `requires` (permessi o moduli) chiamare `server.getCommands().sendCommands(player)` per ogni player online; senza questo il client continua a mostrare i vecchi comandi finché non si riconnette.
13. **NightConfig `valueMap()` deprecato**: per iterare le chiavi di una tabella usare `entrySet()`/`Entry#getKey()`; il compilatore segnala la deprecazione con una nota.
14. **Test di stato senza side effect**: per verificare un ramo (es. "kit a pagamento bloccato") senza spendere saldo o consegnare oggetti, creare un kit temporaneo (`execute as Dev run utils kit create modtest ...`, `kit set modtest permanent 10`), testarlo e poi eliminarlo; ripristinare il saldo esatto con `economy set` solo dopo aver verificato nel log eventuali accrediti automatici.
15. **`/data modify entity <player>` non funziona sui player** (`Unable to modify player data`): per pulire dati di test in `PlayerPersisted` (bonus, upgrade, flag di sblocco) fermare il server e modificare offline `run/world/playerdata/<uuid>.dat` (NBT gzip; c'è `nbt_edit.py` nella cartella temp). Attenzione: **non annullare mai acquisti/interazioni fatti dall'utente reale** in gioco (può cliccare nel negozio mentre si testa: controllare il log prima di ripristinare; nel test 0.11.0 l'utente ha comprato `tpa_cooldown` #1 e il saldo è rimasto quello reale).
16. **API 1.21.11 per i teletrasporti**: `ResourceKey#identifier()` (non `location()`); `ServerPlayer#teleportTo(ServerLevel, double, double, double, Set<Relative>, float, float, boolean)` (8 argomenti, ritorna boolean; usare `Set.of()`); `MinecraftServer#getLevel(ResourceKey<Level>)`; `Identifier.tryParse`; `Component#copy().withStyle(...)` (su `Component` non c'è `withStyle`, serve copiare in `MutableComponent`); `CompoundTag#putInt/getIntOr/getFloatOr`.
17. **Verificare sempre le firme con `javap` prima di scrivere**: in 0.11.0 il primo compile ha trovato subito `ResourceKey.location()` inesistente e `Component.withStyle` non disponibile; meglio controllare prima le classi nuove (metodo della Fase B della pipeline).
18. **Test con più player**: con un solo client i flussi che richiedono due giocatori online (es. `/tpa` + `/tpaccept`) non sono testabili da RCON (`execute as` non crea un secondo player e conserva i permessi della console); testare tutto il resto (validazioni, self request, scadenze, economia, persistenza) e segnare esplicitamente il flusso multi-player come "da provare con due player".
19. **`SoundEvents` in 1.21.11**: i campi non hanno il prefisso `ENTITY_`/`BLOCK_` (`ENDERMAN_TELEPORT`, `PLAYER_TELEPORT`, `EXPERIENCE_ORB_PICKUP`, `ITEM_PICKUP`, `PLAYER_LEVELUP`, `VILLAGER_NO`, `VILLAGER_YES`) e alcuni sono `Holder.Reference<SoundEvent>` (`UI_BUTTON_CLICK`, `NOTE_BLOCK_BASS`, `NOTE_BLOCK_PLING`): verificare sempre il tipo con `javap` e usare l'overload giusto di `Level.playSound(Entity, double, double, double, SoundEvent|Holder<SoundEvent>, SoundSource, float, float)`. `ServerPlayer#playNotifySound` non esiste in questa versione: per un suono "personale" usare `Level.playSound` alla posizione del player con volume basso, oppure il pacchetto `ClientboundSoundPacket` (richiede `Holder<SoundEvent>` registrato).
20. **Verifica dei suoni senza audio**: con `integration.debug = true` `SoundService` logga ogni riproduzione (`Suono: <player> -> <id> (vol=..., pitch=...)`), così si può verificare da RCON che ogni azione attivi il suono giusto; la resa audio effettiva va poi confermata a schermo dall'utente. Utile anche testare i suoni di teletrasporto con un warp temporaneo creato nella posizione attuale del player (nessuno spostamento) e annullamento tramite `module disable`.
21. **Backup prima di toccare sistemi esistenti**: creare una copia completa (sorgenti, config, jar funzionante, snapshot playerdata) in una cartella fuori dal repo (es. `backup-pre-<feature>-<data>/` con `RESTORE.md`) e un tag git (es. `backup/pre-<feature>-<versione>`) sul commit corrente; permette ripristino immediato senza dipendere dal working tree. Verificare che la copia contenga i config live (`run/config/serverwelcome-groups.toml` ecc., ignorati da git).
22. **Compatibilità config esistente**: quando si aggiunge un campo a un file TOML esistente (es. `type` nei gruppi), il parser deve avere un default sensato per file vecchi (qui `primary`) e i comandi di scrittura devono riscrivere il file in formato canonico preservando i dati (displayName, permessi, tipo). Attenzione ai placeholder `%s` nei messaggi `Messages.tr(...)`: un numero di argomenti inferiore ai segnaposto lancia `Format specifier '%s'` a runtime ("An unexpected error occurred trying to execute that command") — testare sempre i nuovi messaggi via RCON/chat.
23. **`/utils group ...` e albero comandi**: quando un comando cambia i permessi di un player online (aggiunta/rimozione permessi a un gruppo, cambio gruppo principale, aggiunta/rimozione aggiuntivi, eliminazione gruppo) chiamare `ModuleCommands.refreshCommandTrees(server)`; quando cambia il prefisso (set/add/remove/displayname/tipo) chiamare `PrefixManager.refresh(player)` o `refreshAll(server)`. Con `debug=true` i log `Permesso ... concesso dal gruppo interno 'X'` mostrano quale gruppo (principale o aggiuntivo) concede il permesso.
24. **Screenshot e click reali sulla GUI da script** (`shot.ps1` e `click.ps1` in `%TEMP%\opencode\`): `shot.ps1` copia il rettangolo client della finestra `Minecraft ...` con `CopyFromScreen` dopo `SetForegroundWindow`/`BringWindowToTop` (trucco `keybd_event` ALT per il foreground) e `-NoFocus` per non rubare il focus; `click.ps1` usa `SetCursorPos` + `mouse_event` con coordinate **assolute** dello schermo = origine client (`ClientToScreen`) + coordinate locali. Nella finestra 854x480 con gui scale auto, la cassa 9x6 ha i centri degli slot a circa `x = 284 + 35.6*col`, `y = 70 + 35.6*row` in coordinate locali (slot 0 in alto a sinistra ≈ 284,70; verificare sempre sullo screenshot). Dopo il click riportare il cursore lontano dalla GUI (`-ParkX/-ParkY`) per evitare tooltip nello screenshot; per fotografare un tooltip, invece, lasciare il cursore sopra lo slot e attendere ~1 s. Chiudere la GUI con ESC (`keybd_event` 0x1B) prima di riavviare server/client. La mod è server-only: ogni modifica visiva va verificata con screenshot reali, perché la GUI è vanilla (nessun controllo lato client). **Attenzione al focus**: senza `-NoFocus` lo screenshot può catturare una finestra sovrapposta (es. browser) nella stessa area; portare la finestra Minecraft in primo piano prima di catturare e non usare `-NoFocus` se il client non è davanti.
25. **`Abilities.mayfly` è deprecato in NeoForge 1.21.11**: per concedere il volo in Sopravvivenza/Avventura usare l'attributo `NeoForgeMod.CREATIVE_FLIGHT` (`neoforge:creative_flight`, syncabile, già sugli attributi di `Player`, base value 1.0/0.0) con `Player#mayFly()` (legge `abilities.mayfly || attributo > 0`, lato server e lato client in `LocalPlayer`), non `abilities.mayfly` (genera warning di deprecazione e `GameType.updatePlayerAbilities` lo azzera al cambio modalità). L'attributo è salvato nel playerdata: azzerarlo esplicitamente a logout/modulo spento quando la persistenza è spenta, altrimenti sopravvive al logout; `PlayerLoggedOutEvent` arriva prima del salvataggio del player (utile per pulire). In client il doppio salto funziona dopo che l'attributo è sincronizzato (verificato con doppio Invio spazio reale: `flying: 1b`, Y 79→90).
26. **Menu custom e `AbstractContainerMenu.doClick`**: il server deve avere esattamente gli stessi slot del menu client (`GENERIC_9x6` = 54 contenitore + 36 inventario = 90; `GENERIC_9x3` = 63); se il numero è inferiore, un click su uno slot del client fa `IndexOutOfBounds` in `doClick` (crash report "Container click"). Gli slot della parte bassa vanno aggiunti con `addStandardInventorySlots(playerInventory, 8, 139)` (index 54..89). Se il target di un menu modificabile può coincidere con il viewer, non aggiungere due volte gli stessi slot dello stesso contenitore (slot duplicati = duplicazione oggetti): nel caso self riempire l'area inferiore con segnaposto non prendibili. `Slot`/`ArmorSlot` di armatura: `ArmorSlot` è package-private, replicarne il comportamento in uno slot interno (`mayPlace = stack.canEquip(slot, owner)`, `setByPlayer → owner.onEquipItem`, `mayPickup` con `PREVENT_ARMOR_CHANGE`). `removed()` di default restituisce il cursore al giocatore (`dropOrPlaceInInventory`), utile per i menu con cursore.
27. **Testare i comandi come player reale via chat**: `WScript.Shell.SendKeys` sulla finestra del client (`chat.ps1`: `t`, testo, `{ENTER}`) permette di inviare comandi come `/ping` o `/feed` dal client reale e leggere le risposte nel log client (`[minecraft/ChatComponent]: [CHAT] ...`); serve per verificare l'albero comandi lato client (dopo disattivazione modulo/flag o cambio permessi: "Unknown or incomplete command") e i permessi reali senza dipendere da `execute as` (che conserva i permessi della console). Dopo ogni modifica di flag/modulo controllare anche i comandi da console: `requires` rivalutato dal server blocca anche il command source della console.
28. **Secondo client per test multi-player**: tentato di avviare un secondo client con `--username Guest --gameDir run-client2` riusando la command line di DevLaunch: i processi restano bloccati nell'avvio (early display/log) e vanno terminati; per i test con più giocatori reali serve un secondo account/client vero (o una macchina separata). Le funzioni che richiedono due giocatori online restano quindi da provare, mentre il ramo "altro" e le notifiche al target si possono verificare da console.
