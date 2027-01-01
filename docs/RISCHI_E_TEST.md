# Rischi, Compatibilità e Test

## Rischi principali

### 1. ArcLight 1.21.11 è una branch sperimentale/legacy

- La branch `GroupOfSoldiers` usa NeoForge 21.11.42 e Bukkit 1.21-R7; è segnata come legacy/sperimentale nella wiki ArcLight.
- **Mitigazione**: bloccare versioni (Gradle + server), testare dopo ogni aggiornamento, non usare build SNAPSHOT in produzione.

### 2. `compatibility.forward-permission` di ArcLight

- Se `true`, le query a `PermissionAPI` vengono inoltrate a Bukkit; senza plugin permessi possono tornare `false` anche per nodi che ci si aspetta attivi.
- **Mitigazione**: ogni controllo della mod usa il fallback `gruppo interno || OP level 2 || PermissionAPI`; testare con `forward-permission` sia `true` sia `false` (e `reverse`).

### 3. Permessi non visibili agli altri plugin

- Il gruppo interno è visto solo dalla mod; altri plugin Bukkit non lo conoscono.
- **Mitigazione**: documentare il limite; se serve, pianificare il bridge Bukkit opzionale (`PermissionAttachment` + provider Vault) o affiancare un plugin permessi compatibile ArcLight.

### 4. Conflitti con plugin tab list/chat

- Plugin come TAB possono sovrascrivere il team scoreboard; EssentialsX Chat riscrive il formato chat.
- **Mitigazione**: una sola fonte di prefisso per canale; `prefix.mode = "events"` se lo scoreboard è occupato (accettando di perdere il prefisso nel nametag); niente doppio prefisso chat; test con stack reale.

### 5. Predizione client sulle interazioni bloccate

- La mod è solo server: il client può predire per un attimo l'apertura del barile o la rotazione del frame prima della correzione.
- **Mitigazione**: cancel + `InteractionResult.FAIL`; testare barili, letti e item frame; verificare che non resti stato desincronizzato.

### 6. Letti e item frame: identificativi sbagliati

- In 1.21.11 i letti sono 16 blocchi colorati (`white_bed` … `black_bed`), non `minecraft:bed`.
- Gli item frame sono entità, non blocchi.
- **Mitigazione**: usare `#minecraft:beds` e `blockedEntities`; test su almeno due colori di letto.

### 7. Dialog e versioni

- Le classi sono verificate su NeoForge 21.11.x, ma il pin resta obbligatorio.
- **Mitigazione**: isolare `WelcomeDialog`, try/catch con fallback chat, test su client 1.21.11.

### 8. Doppio prefisso

- In modalità `scoreboard` il prefisso del team compare già in chat davanti al nome; `NameFormat` aggiungerebbe un secondo prefisso al nome e `ServerChatEvent` mette il prefisso davanti al corpo del messaggio (non al nome): in entrambi i casi la riga di chat mostrerebbe il prefisso due volte. Lo stesso vale in `events` se si attivano insieme `applyToDisplayName` e `applyToChat`.
- **Mitigazione**: non combinare le due fonti sullo stesso canale; test chat con e senza plugin.

### 9. Client senza mod ma con loader

- Il player non deve installare *questa* mod, ma deve avere i requisiti del server ArcLight (versione/loader/mod del modpack). Un client completamente vanilla può non essere accettato a seconda della configurazione del server.
- Su NeoForge 1.21.x la compatibilità di connessione dipende dai canali payload: un payload non-optional presente sul server e assente sul client fa fallire il join. `displayTest` non è più letto da FML 10.x, quindi non va usato come mitigazione.
- **Mitigazione**: nessun payload di rete registrato (in futuro solo con `PayloadRegistrar.optional()`), `@Mod(dist = Dist.DEDICATED_SERVER)`, nessuna registrazione client; testare con un client che ha il modpack del server ma non questo jar.

### 10. Rischi specifici del port Fabric (`server-welcome-fabric/`)

- **Ordine di registrazione delle Data Attachment**: se l'allegato persistente `serverwelcome:persisted` non è registrato prima del caricamento dei playerdata, Fabric lo considera un tipo sconosciuto e scarta i dati (`Skipping invalid attachments`, verificatosi al primo relog). **Mitigazione**: `InternalGroups.register()` come prima riga di `onInitialize()`; non spostare né rendere pigro `PERSISTED`.
- **Aggiornamenti di Minecraft/Fabric API e mixin**: i 3 mixin del prefisso `events` puntano a `Player.getDisplayName`, `ServerPlayer.getTabListDisplayName` e `ServerGamePacketListenerImpl.broadcastChatMessage(PlayerChatMessage)`; un cambio di firma in una versione futura rompe l'avvio (mixin `required: true`, `defaultRequire: 1`). **Mitigazione**: versioni bloccate (`minecraft ~1.21.11`, `fabricloader >=0.20.1`, Fabric API 0.141.7+1.21.11), test di avvio e della modalità `events` a ogni aggiornamento.
- **Volo senza attributo NeoForge**: `/fly` usa `abilities.mayfly/flying` vanilla e annulla i danni `IS_FALL` in `ALLOW_DAMAGE`; `ensureFlyAbilities` riapplica il volo dopo respawn/cambio dimensione. Un futuro cambio di `Abilities` o dell'ordine di `hurtServer` richiede retest di volo, caduta, respawn e cambio dimensione.
- **Config senza FML**: `TomlConfigSpec` è uno shim NightConfig e l'hot reload è un polling ogni 20 tick (mtime/dimensione file); modifiche multiple nello stesso tick o file riscritti con dimensione identica potrebbero richiedere `/utils reload`. **Mitigazione**: `/utils reload` rilegge sempre da disco; testare dopo ogni modifica manuale.
- **Toolchain**: Loom 1.19.7 richiede Gradle ≥ 9.8 e JVM 25 per eseguire Gradle (il mod resta Java 21); `fabric-permissions-api` 0.7.x richiede Java 25. **Mitigazione**: wrapper Gradle 9.9.4, `JAVA_HOME` su JDK 25 in build; non aggiornare `fabric_permissions_api_version` senza verificarne il bytecode.
- **`fabric-permissions-api` opzionale**: senza LuckPerms `Permissions.check` restituisce `false`; valgono i gruppi interni e l'OP. **Mitigazione**: catena permessi invariata; testare con LuckPerms installato quando disponibile.
- **Differenze dati tra loader**: i dati Fabric stanno in `fabric:attachments.serverwelcome:persisted` (stesse chiavi di `PlayerPersisted`), quindi un playerdata NeoForge non è leggibile direttamente da Fabric e viceversa. **Mitigazione**: documentato in `PORTING_FABRIC.md` e `CONFIGURAZIONE.md`; i file di config TOML sono invece interscambiabili (incluso `serverwelcome-broadcasts.toml`).

### 11. Messaggi automatici (`broadcast`, 0.16.0)

- **Spam / intervallo troppo basso**: un intervallo minimo di 5 s e un massimo di 100 messaggi limitano l'abuso, ma un admin può comunque inviare messaggi molto frequenti. **Mitigazione**: range 5..604800 s (7 giorni; dalla 0.21.0), validazione anche in lettura del file, modulo disattivabile con `/utils module disable broadcast` o `[broadcast] enabled = false`, `send` per prove controllate.
- **Mondi sbagliati nel file**: con `worlds` vuoto o con sole voci non valide il caricamento ricade su `["*"]` (tutti i mondi) con un avviso in console; un refuso in una dimensione valida per sintassi (es. `minecraft:overwrold`) viene accettato e semplicemente non trova giocatori. **Mitigazione**: usare i comandi con i suggerimenti delle dimensioni del server (`/utils broadcast worlds add <dimensione>`), controllare `broadcast list` e il log `Messaggi automatici caricati ... mondi: ...`.
- **File TOML modificato a mano**: errori di sintassi su `/utils reload` mantengono i messaggi precedenti con un avviso; i comandi riscrivono il file in formato canonico (commenti del file manuale non preservati). **Mitigazione**: modificare da comando oppure usare `/utils broadcast list` per verificare; le stringhe con `"`/`\` vengono escapate in scrittura.
- **Timer dopo reload/modifiche**: ogni modifica da comando (testo, intervallo, aggiunta/rimozione, mondi), `/utils reload` e cambio di `broadcast.enabled` azzera il conto alla rovescia (il prossimo broadcast arriva dopo il proprio `intervalSeconds`); se nessun giocatore è nei mondi scelti il messaggio non viene inviato e la rotazione non avanza. Dalla 0.19.0 ogni broadcast ha il proprio `intervalSeconds` (5..86400, default 300) e il timer usa l'intervallo del prossimo broadcast; le modifiche al solo suono non azzerano il timer. **Mitigazione**: comportamento documentato; usare `send` per un invio immediato.
- **Migrazione file 0.16-0.18 (0.19.0)**: un vecchio file con chiavi globali e `messages` viene convertito automaticamente in `[[broadcasts]]` (testi, intervallo e suono globali copiati in ogni voce) e riscritto; valori fuori range → default con avviso. **Mitigazione**: backup del file prima di aggiornamenti importanti; controllare il log `File messaggi automatici in formato 0.16-0.18: convertito ...` e `broadcast list`.
- **Nessun suono/effetto dedicato nella 0.16.0**: i messaggi automatici erano solo testo in chat; dalla 0.17.0 c'è il suono di notifica opzionale (vedi rischio 12).

### 12. Suono di notifica dei messaggi automatici (`broadcast`, 0.17.0)

- **Suono troppo forte o fastidioso**: volume e pitch sono configurabili (volume 0.1..2.0, pitch 0.5..2.0) e il volume finale viene moltiplicato per `[sounds] volume`; il suono si disattiva per il solo modulo con `/utils broadcast sound off` (`soundEnabled = false`) senza toccare gli altri suoni della mod. **Mitigazione**: default moderati (0.9 / 1.4), range Brigadier, `[sounds] enabled=false` come interruttore globale.
- **Suono non udito da qualcuno**: il suono è inviato con `ClientboundSoundPacket` al singolo destinatario (`player.connection.send`), quindi non dipende dalla distanza né dalla dimensione; dipende però dal volume del client (categoria Master) e da `[sounds] enabled/volume` del server. **Mitigazione**: documentato (`CONFIGURAZIONE.md` sezione Messaggi automatici e `[sounds]`); con `integration.debug=true` ogni destinatario genera una riga `Suono: <player> -> <id>`.
- **Id suono non valido**: nel file un `soundId` con sintassi non valida ricade sul default con avviso; un id valido ma assente dal registro a runtime (es. suono di una mod rimossa) viene semplicemente saltato senza errori. Da comando `sound set` verifica `BuiltInRegistries.SOUND_EVENT.containsKey` e rifiuta gli id inesistenti; i suggerimenti usano i suoni del registro del server. **Mitigazione**: usare `sound set` con i suggerimenti e controllare `broadcast list`.
- **Doppio suono per giocatori vicini**: evitato usando il pacchetto diretto al singolo player invece di `Level.playSound` posizionale; ogni destinatario riceve un solo pacchetto per messaggio.
- **Nessun asset lato client**: il suono è un suono vanilla del registro (`minecraft:block.note_block.pling` di default), nessuna registrazione o payload obbligatorio aggiuntivo.

### 13. Escalation di permessi (sicurezza, 0.18.0)

- **Entity spoofing con `/execute as`**: i controlli basati su `CommandSourceStack#getPlayer()` leggono l'entity corrente, che `/execute as <altro>` sostituisce mantenendo i permessi del chiamante originale. In vanilla `/execute` richiede OP level 2 (già admin per progetto), ma mod/plugin che lo concedono diversamente potrebbero sfruttare il problema. **Mitigazione (0.18.0)**: `PermissionManager.callerPlayer` legge il campo `source` originale (Mixin `CommandSourceStackAccessor`) e lo abbina per identità a `ServerPlayer#commandSource()`; `canAdmin`, `PlayerPermissions.has`, `WarpsCommands.canManageFromSource` usano solo il chiamante reale; sorgenti non-player → permesso del command source; errore → fail-closed.
- **OP level 2 = amministratore**: per progetto qualsiasi player con OP level 2+ supera i controlli admin (console/command block/`execute` usano lo stesso livello). **Mitigazione**: documentato; per staff non OP usare i gruppi interni; non assegnare OP 2 a chi non deve amministrare; `deop` rimuove l'accesso se non ha `serverwelcome.admin`.
- **Provider permessi esterni**: con LuckPerms (Fabric) o un handler `PermissionAPI` (NeoForge) un nodo `serverwelcome.admin`/`serverutils.*` concesso dal provider vale come permesso della mod. **Mitigazione**: i nodi sono valutati dopo gruppo interno e OP; configurare il provider con cura; senza provider i nodi esterni valgono `false` (verificato: `PermissionAPI -> false`).
- **Comandi pubblici e argomenti**: un player senza `.others` non può usare i comandi Player Management su altri; `/balance <player>` richiede admin; `/setwarp`/`/delwarp` richiedono admin o `serverwelcome.warps.admin`; `/serverkits claim` non riscatta kit permanenti non sbloccati né kit singoli; `/shop` valida le offerte. **Mitigazione**: `requires` Brigadier rivalutati lato server a ogni parsing, ricontrollo dei permessi nei callback, test negativi con client reale (OP 0, gruppi `member`/`admin`).
- **Dati player**: gruppo e permessi vivono solo lato server (non sincronizzati al client) e sono scritti solo da comandi admin/join; id di gruppo non definiti non concedono permessi; match esatto dei nomi nodo (nessun wildcard). **Mitigazione**: nessuna superficie client; backup dei file config lato server.
- **Rischio residuo**: un admin che concede `serverutils.invsee` con `player.invseeEditable=true` dà a quel player accesso in scrittura agli inventari altrui (per progetto, non è un'escalation da permesso admin); idem per chi riceve `serverwelcome.admin` o OP 2.

### 14. Cooldown dei kit (0.20.0)

- **Cooldown troppo alto o mal configurato**: un `cooldownSeconds` sbagliato (es. 604800 su un kit gratuito) blocca di fatto i player; valori negativi, non interi o oltre 604800 vengono ignorati con avviso e portati a 0 in lettura. **Mitigazione**: range Brigadier 0..604800 in `/utils kit cooldown`, validazione anche nel file con avvisi in console, `cooldownSeconds` mancante = 0 (i kit esistenti non cambiano comportamento), `list` e lore del negozio mostrano il cooldown configurato e il tempo rimanente.
- **Cooldown azzerato da restart o relog**: le scadenze sono salvate per player in `PlayerPersisted` (`serverwelcome:kit_cooldowns`: kitId → epoch millis), non in memoria come Warp/TPA, quindi sopravvivono a logout, morte e riavvio del server. **Mitigazione**: verificato con riavvio completo e riconnessione del client (il cooldown resta attivo). Un admin può comunque aggirare con `/utils kit give` (che non controlla e non imposta cooldown) o disattivando il cooldown del kit (`/utils kit cooldown <id> 0`).
- **Cambio cooldown con timer attivi**: modificare `cooldownSeconds` non azzera le scadenze già registrate: se il kit torna ad avere un cooldown > 0, eventuali timer ancora in corso tornano validi; con cooldown 0 le scadenze residue sono ignorate e non bloccano. **Mitigazione**: comportamento documentato; usare `/utils kit cooldown <id> 0` per disattivare (effetto immediato).
- **Doppio click/acquisto rapido**: il controllo del cooldown avviene in `useKit`/`claimKit` prima di addebito e consegna e `markCooldown` scrive la nuova scadenza subito dopo la consegna, sulla stessa thread del server; due acquisti nello stesso tick vedono il primo già registrato (verificato: secondo `buy` rifiutato e saldo invariato). **Mitigazione**: nessuna azione client necessaria; il click nel negozio passa dallo stesso percorso.
- **Cooldown sui kit a pagamento**: il blocco avviene prima di `charge`, quindi nessun addebito se il kit è in cooldown; il primo acquisto di un permanente non ancora sbloccato imposta il cooldown come gli altri (dal secondo uso si attende il cooldown del kit). **Mitigazione**: verificato su kit single e permanent (acquisto + claim) con saldo ripristinato.

### 15. Formati durata (`1s`, `1m`, `1h`, `1d`) (0.21.0)

- **Input ambigui**: `m` = minuti (non mesi), `s` = secondi, `h` = ore, `d` = giorni; gli spazi tra più componenti sono accettati solo tra virgolette nei comandi (`"1h 30m"`) o nelle stringhe TOML; decimali (`1.5m`), unità sconosciute (`1x`), negativi (`-1d`) e overflow vengono rifiutati con il messaggio d'errore del comando e nessuna modifica. **Mitigazione**: parser unico `DurationParser`, suggerimenti `30s`/`5m`/`15m`/`1h`/`1d`, messaggi d'errore con esempi, test su tutti i formati e casi invalidi su NeoForge e Fabric.
- **Range e valori estremi**: il massimo comune è 604800 s = 7 giorni (`7d`); broadcast interval ed economy interval sono passati da un massimo di 1 giorno a 7 giorni (valori esistenti <= 86400 restano validi). Valori oltre il massimo o sotto il minimo (broadcast 5 s, kit 0, economy 0) → errore/avviso con default. **Mitigazione**: validazione sia nei comandi sia in lettura dei file (`KitsConfig`, `BroadcastsConfig`) con avvisi in console; i file vengono riscritti in secondi numerici.
- **Config comuni non testuali**: i campi di `serverwelcome-common.toml` (cooldown/delay teleportazione, scadenza TPA, ecc.) restano numerici in secondi perché legati a `ModConfigSpec`/`TomlConfigSpec`: scrivere `"1d"` in quei campi non è supportato. **Mitigazione**: documentato in `CONFIGURAZIONE.md` e `ARCHITETTURA_TECNICA.md` §23; i formati brevi valgono per i tre comandi (`/utils kit cooldown`, `/utils broadcast interval`, `/utils economy interval`) e per `serverwelcome-kits.toml`/`serverwelcome-broadcasts.toml`.
- **Messaggi e liste restano in secondi**: l'input breve viene convertito in secondi e salvato cosi; liste, messaggi di successo e lore mostrano i secondi (es. `(120s)`, `cooldown: 60 s`). **Mitigazione**: comportamento documentato; nessuna modifica ai dati salvati o ai formati esistenti.
- **Compatibilità comandi esistenti**: un numero intero senza unità continua a valere come secondi (`300`, `0`), quindi script e comandi precedenti restano validi. **Mitigazione**: testato su entrambi i loader; i valori limite (0, 5, 7d) sono verificati.

### 16. Modulo ShortCommands (0.22.0)

- **Conflitto con altri comandi**: `/day`, `/night`, `/creative`, `/survival`, `/adventure`, `/spectator` sono nomi brevi che altri plugin/mod potrebbero registrare; Brigadier unisce i nodi con lo stesso literal e potrebbero esserci comportamenti inattesi o duplicati. **Mitigazione**: il modulo è disattivabile con `/utils module disable shortcommands` (i comandi spariscono dall'albero, nessun dato coinvolto) e restano sempre disponibili `/time` e `/gamemode` vanilla.
- **Uso improprio dei permessi**: le scorciatoie cambiano orario e modalità di gioco, quindi sono protette dallo stesso gate admin degli altri comandi di gestione (`serverwelcome.admin` / OP 2 / `PermissionAPI`, identità reale del chiamante via `PermissionManager.callerPlayer`); con modulo disattivo non sono nell'albero. **Mitigazione**: testato off/on su entrambi i loader; niente permessi nuovi o bypass.
- **Dimensione sbagliata per `/day`/`/night`**: agiscono sulla dimensione del command source (di default quella del player o l'Overworld per console/RCON); per un'altra dimensione serve `execute in <dimensione> run day`. **Mitigazione**: documentato; è lo stesso comportamento di `/time set`.
- **Meteo non incluso**: i comandi abbreviati coprono tempo e modalità di gioco, non il meteo (`/weather` resta il comando vanilla). **Mitigazione**: documentato nei limiti di `VERIFICHE_TECNICHE.md` §32.5.
- **Migrazione moduli**: un `serverwelcome-modules.toml` esistente non contiene `shortcommands`: al primo avvio viene aggiunto con `true` e un avviso in console, senza toccare gli altri moduli. **Mitigazione**: migrazione automatica testata su NeoForge e Fabric.

### 17. Copyright, licenze e distribuzione dei jar (0.22.1)

- **Licenza del progetto**: i sorgenti e i jar di Server Utils sono distribuiti con `All Rights Reserved` (nessuna licenza open source); il file `README.txt` dentro i jar dichiara copyright, condizioni d'uso e licenze delle librerie di terze parti incluse (NeoForge MDK MIT, fabric-permissions-api MIT, NightConfig LGPL-3.0). **Mitigazione**: il file è incluso nella radice di entrambi i jar e i metadati (`license` in `neoforge.mods.toml` / `fabric.mod.json`) restano coerenti; per ridistribuzioni o modifiche pubbliche serve l'autorizzazione dell'autore.
- **Librerie di terze parti incluse**: il jar Fabric contiene NightConfig (LGPL-3.0) e fabric-permissions-api (MIT) come jar-in-jar; il jar NeoForge non include librerie di terze parti (usa NightConfig fornito da NeoForge). **Mitigazione**: attribuzione e licenze sono elencate nel `README.txt` interno; non sono stati modificati i jar inclusi.
- **Download da fonti non ufficiali**: chi scarica jar rinominati o modificati potrebbe non avere il codice originale. **Mitigazione**: usare la release GitHub `v0.22.1` (asset `serverutils-0.22.1-neoforge.jar`, `serverutils-0.22.1-fabric.jar` e, per Fabric Loader 0.19.2, `serverutils-0.22.1-fabric-loader0.19.2.jar`) e verificare il `README.txt` interno e `/utils info`.
- **Variante Fabric Loader 0.19.2**: il jar standard richiede `fabricloader >=0.20.1`; chi usa Fabric Loader 0.19.2 deve usare la variante compilata con `loader_version=0.19.2` (`fabricloader >=0.19.2`). **Mitigazione**: variante pubblicata come asset separato, testata con server + client reali su Loader 0.19.2; il build di default resta su 0.20.1.
### 18. Modulo `spawn` (0.23.0)

- **Spawn impostato in una dimensione poi non caricata**: `teleportToSpawn` risolve il livello con `server.getLevel(...)`; se la dimensione non esiste più il join non viene toccato (ritorna `false`, nessun teletrasporto). **Mitigazione**: verificare che la dimensione esista; per cambiare spawn basta `/utils setspawn` in un'altra dimensione.
- **Blocco dello spawn non più sicuro** (es. admin che esegue `/utils setspawn` in volo o sopra il vuoto/lava): il comando salva il blocco esatto dei piedi del player senza cercare un punto sicuro; al join i player vengono teletrasportati lì. **Mitigazione**: impostare lo spawn stando su un blocco solido; verificare con un secondo join.
- **Teletrasporto al join nell'evento di login**: su NeoForge `PlayerEvent.PlayerLoggedInEvent`, su Fabric `ServerPlayConnectionEvents.JOIN`; se in futuro l'ordine degli eventi cambiasse il player potrebbe essere spostato prima/dopo il salvataggio della posizione. **Mitigazione**: testato su entrambi i loader con client reale (posizione finale = centro del blocco dello spawn); il codice è isolato in `SpawnManager.onPlayerLoggedIn` con try/catch.
- **Reset del mondo**: lo spawn è salvato in `config/serverwelcome-spawn.toml` (fuori dalla world): se si sostituisce il mondo mantenendo `config/`, con `active = true` i player verranno portati alle vecchie coordinate nella nuova world. **Mitigazione**: rimuovere il file o rifare `/utils setspawn`.
- **File manuale non valido**: `SpawnConfig` tollera valori mancanti o non validi con avvisi e default (`active = false`), quindi un file rotto non attiva teletrasporti indesiderati.
- **Interazione con `/setworldspawn` vanilla o altri plugin**: lo spawn della world (respawn) è condiviso; se un altro comando/plugin cambia lo spawn della world, il join usa comunque i valori di `serverwelcome-spawn.toml` finché non si rifà `/utils setspawn`.

### 19. Suggerimenti permessi da plugin/mod (0.23.0)

- **Permessi suggeriti non aggiornati**: il catalogo è statico in `PermissionAdvisor.CATALOG`; se un plugin/mod cambia i propri nodi, i suggerimenti possono essere obsoleti (sono solo suggerimenti Tab, non vengono applicati da soli). **Mitigazione**: aggiornare il catalogo nelle versioni successive.
- **Rilevamento plugin Bukkit solo su server ibridi**: su NeoForge/Fabric puro `org.bukkit` non esiste e il controllo restituisce `false` senza errori; su ArcLight il percorso via reflection non è stato testato in questo ambiente (nessun server ibrido disponibile). **Mitigazione**: try/catch su `Throwable`; verifica manuale consigliata su ArcLight.
- **Prestazioni**: il rilevamento viene rifatto a ogni richiesta di suggerimenti (nessuna cache): pochi controlli (12 voci, lookup mod + reflection), trascurabile perché avviene solo su Tab dell'argomento `<permesso>`.
- **Mod con id uguale a nomi del catalogo**: una mod qualsiasi con id `luckperms`/`worldedit`/... verrebbe rilevata come l'omonima; nessun effetto collaterale oltre ai suggerimenti.
- **Nessun bypass dei permessi**: i suggerimenti non concedono nulla; l'aggiunta a un gruppo richiede sempre `/utils group perm add` con permesso admin.

### 20. Modulo `clearlag` (0.24.0)

- **Rimozione di drop desiderati** (oggetti rari lasciati a terra, drop di player o di redstone): ClearLag rimuove tutti i `minecraft:item` nei mondi gestiti che non siano esclusi o troppo recenti. **Mitigazione**: avviso predefinito attivo con anticipo (10 s) e messaggio configurabile, esclusioni per ID/tag/wildcard, `minAgeSeconds` per lasciare a terra i drop appena caduti, `worlds` per limitare la pulizia, `/utils clearlag now` per test manuali; la pulizia automatica si sospende con `/utils clearlag off` senza disattivare il modulo.
- **Pulizia automatica inattesa dopo il riavvio**: `enabled` e intervallo sono persistiti in `serverwelcome-clearlag.toml`; all'avvio il timer parte da un intervallo pieno. **Mitigazione**: verificare `clearlag on|off` e il log `ClearLag caricate: ...`; la pulizia manuale `now` azzera il timer.
- **Configurazione errata o TOML malformato**: valori fuori range/non validi → default con avviso `[serverwelcome-clearlag.toml] ...`; TOML non parsabile → impostazioni precedenti mantenute (all'avvio, se il file non è leggibile, default in memoria senza sovrascrivere il file); esclusioni non valide ignorate, oltre 200 ignorate con avviso; `worlds` vuoto o senza voci valide → `["*"]`. **Mitigazione**: controllare gli avvisi in console e `/utils clearlag status`.
- **Anticipo dell'avviso ≥ intervallo**: se `warningSeconds` è maggiore o uguale a `intervalSeconds`, l'avviso parte subito dopo la pulizia precedente con i secondi effettivi mancanti (una sola volta per ciclo). **Mitigazione**: comportamento documentato e loggato; verificato con i test automatici a intervalli brevi.
- **Doppia pulizia con altri plugin/mod simili**: se sul server è già attivo un altro sistema di pulizia drop, i drop vengono rimossi due volte (e gli avvisi possono sovrapporsi). **Mitigazione**: tenere attivo un solo sistema oppure disattivare `clearlag` con `/utils module disable clearlag`.
- **Dimensioni configurate ma non caricate**: `worlds` accetta qualsiasi ID valido; le dimensioni non presenti tra i livelli del server vengono semplicemente ignorate (nessun errore) finché non vengono caricate. **Mitigazione**: usare i suggerimenti Tab di `worlds add/remove` e verificare `status`.
- **Prestazioni**: la scansione visita tutte le entità dei mondi accettati solo allo scadere dell'intervallo o su `now`; con moltissime entità il singolo tick può essere più lungo. **Mitigazione**: limitare `worlds`, usare `minAgeSeconds`/esclusioni con parsimonia (ogni drop viene confrontato con i pattern), valutare intervalli non troppo brevi (minimo 5 s). Il timer è a tick sul thread server come i messaggi automatici.
- **Testo con colori/segnaposto**: `{seconds}`/`{count}`/`{server}` vengono sostituiti prima del parsing dei colori `&`/`§`; testi oltre 512 caratteri o con a capo vengono rifiutati da comando e sostituiti dal default se presenti nel file.
- **Nessun dato player nuovo**: statistiche ultima pulizia solo in memoria (si azzerano al riavvio); nessuna modifica a inventari, playerdata o payload di rete.

### 21. Aggiornamento automatico `/utils update` (0.25.0)

- **Prima installazione della 0.25.0**: la 0.24.0 non contiene `/utils update`, quindi il primo passaggio alla 0.25.0 richiede ancora la sostituzione manuale del jar; il comando funziona dagli aggiornamenti successivi (0.25.0 → 0.26.0, ...). **Mitigazione**: documentato in README, changelog, sito e FAQ.
- **Nessuna connessione a GitHub / firewall / proxy**: il comando fallisce con `Impossibile contattare GitHub: ...` senza toccare `mods/`; non esiste cache offline. **Mitigazione**: verificare accesso HTTPS a `api.github.com`, `github.com`, `objects.githubusercontent.com`; in alternativa scaricare manualmente il jar dalla pagina Releases.
- **Limite API GitHub**: senza token l'API pubblica consente 60 richieste/ora per IP (comuni se il server condivide l'IP con altri processi); il limite viene rilevato (403/429 con `X-RateLimit-Remaining: 0` o corpo "rate limit") e riportato con `Limite di richieste GitHub raggiunto: riprova più tardi.` **Mitigazione**: attendere il reset del limite o aggiornare manualmente; `/utils update` non viene chiamato automaticamente.
- **Download corrotto, interrotto o asset sbagliato**: prima di modificare `mods/` il file viene scaricato in `config/serverwelcome-update/`, controllato per dimensione (dichiarata dall'API, max 10 MiB), SHA-256 (campo `digest` dell'API, verificato con i test reali) e metadati (NeoForge `modId`/`version`; Fabric `id`/`version`/`environment`/`depends.fabricloader` compatibile col Loader in esecuzione). Un file non valido viene eliminato e il comando risponde `INVALID_JAR`/`DIGEST_MISMATCH`/`SIZE_MISMATCH`. **Mitigazione**: HTTPS verso GitHub, nessuna scrittura in `mods/` prima della verifica.
- **Jar bloccato su Windows e script di supporto**: su Windows il jar in esecuzione non può essere rinominato/sostituito (verificato: `FileSystemException`); il comando scrive `config/serverwelcome-update/pending-update.txt` e avvia `apply-update.ps1` in background, che attende la fine del PID del server e scambia i file. Se PowerShell non è disponibile, lo script termina subito (`HELPER_FAILED`, marcatore rimosso) e resta il file pronto in `config/serverwelcome-update/`; se il server viene riavviato troppo in fretta (auto-restart istantaneo), il nuovo processo può bloccare di nuovo il jar prima dello scambio: all'avvio `cleanupOnStart` logga `aggiornamento in sospeso ... non applicato ... file pronto: <percorso>` e rimuove il marcatore; basta rilanciare `/utils update` e riavviare con calma. **Mitigazione**: attendere qualche secondo tra stop e start; log in `config/serverwelcome-update/update.log` e `helper-stdio.log`; testato con jar realmente bloccato e attesa dell'uscita del processo (il jar 0.24.0 è stato sostituito correttamente).
- **Ambiente di sviluppo**: in `runServer`/`runClient` la mod è caricata dalle classi: `currentJarPath()` restituisce `null` e `/utils update` (se ci fosse una versione nuova) risponde `update.err.dev`; nessun file viene toccato. `update check` funziona comunque.
- **Sostituzione diretta su Linux con mod in esecuzione**: il jar viene rinominato in `.old`, il nuovo file prende il nome canonico `serverutils-<ver>-<suffix>.jar` e il backup viene rimosso; il processo in esecuzione continua con l'inode aperto. Il server va riavviato subito dopo l'aggiornamento per evitare di caricare classi da un jar sostituito. **Mitigazione**: messaggio esplicito `riavvia il server`; nessun'altra operazione del comando modifica lo stato runtime della mod.
- **Nessun rollback automatico**: se la nuova release non parte, il backup viene eliminato dopo lo scambio; occorre reinstallare manualmente la versione precedente dalla pagina Releases. **Mitigazione**: le release vengono compilate e testate prima della pubblicazione; il jar scaricato viene verificato crittograficamente e nei metadati; i file `*.jar.old` residui vengono ripuliti all'avvio.
- **File e script in `config/serverwelcome-update/`**: la cartella contiene solo il jar scaricato, il marcatore, gli script generati localmente (`apply-update.ps1`/`apply-update.sh`, comandi di spostamento file) e i log; può essere cancellata a server fermo per annullare un aggiornamento in sospeso. Chi può scrivere nella cartella del server può comunque già modificare `mods/` e i file di configurazione.
- **Tag/asset delle release**: il tag deve essere `vX.Y.Z` (o `X.Y.Z`) e l'asset deve chiamarsi esattamente `serverutils-<ver>-<suffix>.jar`; release con nomi diversi vengono rifiutate (`INVALID_RELEASE`/`ASSET_NOT_FOUND`). **Mitigazione**: procedura di release invariata (tre asset rinominati).
- **Sicurezza**: comando sotto `requires(canAdmin)` con identità reale del chiamante; nessun token GitHub; nessuna esecuzione di contenuto scaricato (lo script di supporto è generato dalla mod e fa solo spostamenti di file); download limitato a 10 MiB.

### 22. Modulo `login` (0.25.1)

- **Modulo attivo di default dopo l'aggiornamento**: la migrazione aggiunge `login = true`; al primo avvio i player devono registrarsi con `/register` (minimo 8 caratteri) e chi è online durante l'abilitazione viene bloccato. **Mitigazione**: messaggio di benvenuto chiaro con comando e timer; l'owner può disattivare il modulo con `/utils module disable login` (accesso libero immediato). Documentato in README, changelog, sito e FAQ.
- **Nome non registrato "rivendicato" su server offline**: in offline-mode chiunque può connettersi con un username non ancora registrato e registrare la prima password; un altro player con lo stesso nome non potrà più entrare finché l'admin non resetta. **Mitigazione**: registrare subito i propri account, usare `/premium confirm` per proteggere i nomi premium (verifica Mojang), reset admin disponibile; limite intrinseco dell'offline-mode documentato.
- **Cracked bloccato dopo `/premium confirm`**: un player non premium che conferma `/premium` viene disconnesso e al reconnect il server rifiuta il login (`Invalid session`) finché un admin non esegue `/utils login unpremium <nome>`. **Mitigazione**: `/premium` mostra un avviso esplicito prima della conferma; admin `unpremium` disponibile da console/RCON; documentato.
- **Server Mojang non raggiungibili / account premium non valido**: con un username marcato premium l'handshake online-mode fallisce (fail-closed, `authservers_down`/`unverified_username`/`Invalid session`). **Mitigazione**: attendere il ripristino dei server Mojang o rimuovere il flag premium con `unpremium` per tornare al login con password.
- **Prima verifica premium con account reale non testata**: il percorso di successo (`hasJoinedServer` → conversione UUID online→offline → auto-login) non è stato eseguito con un account Mojang reale nell'ambiente di sviluppo; è stato verificato il rifiuto del client cracked con username premium e il codice riusa il flusso vanilla online-mode. **Mitigazione**: test manuale su server reale con un account premium vero prima di diffonderlo come sostituto del login; in caso di problemi `unpremium` ripristina subito il login con password.
- **Password in chat**: `/register`, `/login`, `/changepassword` sono comandi chat; la password resta nella cronologia del client e può essere visibile sullo schermo (non viene scritta nei log del server né salvata in chiaro). **Mitigazione**: usare password dedicate e robuste, non condividere schermo durante il login; i file account contengono solo hash PBKDF2-HMAC-SHA256 con salt (210.000 iterazioni) e non vanno condivisi.
- **Brute force e lockout**: tentativi limitati (`maxLoginAttempts` default 5) con blocco nome+IP (`lockoutSeconds` default 60, configurabile da `/utils login lockout`); il lockout è in memoria (si azzera al riavvio) e chi cambia IP può riprovare; il blocco per nome+IP può essere usato per impedire temporaneamente l'accesso a un nome da un IP specifico. **Mitigazione**: password robuste (minimo configurabile 4..64, default 8), eventuale aumento di lockout/tentativi; il timer di autenticazione limita sessioni inattive.
- **Timer di autenticazione**: allo scadere di `loginTimeoutSeconds` (default 120, 10..3600, modificabile da `/utils login timeout <durata>`) il player non autenticato viene disconnesso; tempi troppo bassi possono disconnettere player lenti a scrivere. **Mitigazione**: default 120 s, messaggio con secondi residui, comando `timeout` con validazione; il timer si applica subito anche alle sessioni in attesa.
- **Blocco dei player non autenticati**: `LoginGuardMixin` annulla movimento, interazioni, inventario, chat e comandi non consentiti; `ItemEntityPickupMixin` blocca la raccolta drop; il tick congela posizione e rende invulnerabili. Possibili pacchetti non elencati (es. plugin esterni che muovono il player) sono coperti dal tick di ripristino posizione/invulnerabilità. **Mitigazione**: testato con client reale (W tenuto premuto, chat e `/utils info` bloccati); il blocco è lato server.
- **Interazioni con altri moduli**: lo spawn al join (`spawn`) avviene prima del blocco; il tick cattura la posizione al primo tick (dopo eventuali teletrasporti di join). Disattivare `login` sblocca subito e ripristina l'invulnerabilità originale. Il modulo è indipendente da `economy`/`perms`; i comandi login sono sempre disponibili agli admin con modulo attivo.
- **File account**: `serverwelcome-login-accounts.toml` contiene hash e flag premium; backup/config corrotti → reload mantiene i dati precedenti; cancellare il file fa ripartire da zero (tutti da registrare). **Mitigazione**: backup periodici della cartella `config/`, non condividere il file.
- **Variante Fabric Loader 0.19.2**: testata a runtime dopo la release (30/12/2026) su un server dedicato reale con Fabric Loader 0.19.2 + Fabric API 0.141.7+1.21.11 e client reale (jar `serverutils-fabric-loader0.19.2-0.25.1.jar` in `mods/`): avvio senza errori mixin/mod, `/utils info` `Fabric 0.19.2` 16/16, join/movimento/chat bloccati, registrazione, cambio password, login errato/corretto, `/premium confirm` + rifiuto `Invalid session` del client cracked, timer 10 s → kick, lockout 60 s → kick e join rifiutato durante il blocco, modulo off/on, reset admin, `/utils update check`; dettagli in `VERIFICHE_TECNICHE.md` §38.6. Resta consigliato un test sul proprio server con i propri player/mod.

### 23. Modulo `customheads` (0.26.0, catalogo predefinito 0.26.1)

- **Texture sbagliata o non visibile**: la texture è un URL di skin scaricato dal client (come per le teste vanilla); un URL errato, non raggiungibile o bloccato mostra la skin predefinita. **Mitigazione**: validazione stretta in `HeadTextures` (JSON `textures.SKIN.url`, URL http/https con host, niente `file:`/`data:`), normalizzazione a Base64 canonico, test per-testa su 8 teste con 4 texture reali e verifica NBT del valore `textures`; dalla 0.26.1 il catalogo predefinito di 28 teste è stato selezionato con un contact sheet delle skin candidate e verificato a schermo e via NBT (28/28 PASS su NeoForge, Fabric 1.21.11 e variante 0.19.2); usare URL stabili (es. `textures.minecraft.net`) e controllare in gioco dopo l'aggiunta.
- **Nome/colore sbagliato o testo invisibile**: un nome con colori legacy viene parsato con `TextParser.parseLegacy` e salvato in `custom_name`; un nome fatto solo di codici colore non è visibile. **Mitigazione**: validazione nomi (trim, max 64, rifiuto se il testo dopo i codici colore è vuoto → `Nome non valido`; in caricamento fallback all'id con avviso), test per-testa su testo e colore di `custom_name` + tooltip del menu abbinati alle texture; il nome del profilo (`profile.name`) è derivato dal nome senza colori (max 16) e il nome mostrato resta sempre `custom_name`.
- **Teste mescolate tra loro (nome di una, texture di un'altra)**: ogni icona/oggetto viene costruito dal singolo record `CustomHead` (`name` e `texture` insieme) e l'UUID del profilo deriva da id + texture. **Mitigazione**: test per-testa (8 teste distinte, 8/8 PASS nella 0.26.0; 28 teste predefinite 28/28 PASS nella 0.26.1 con verifica semantica texture↔nome a schermo), rename/settexture verificati via NBT, 4 teste con texture diverse nella stessa categoria verificate visivamente e nei tooltip, paginazione con 30 teste (pagina 2 → `extra29` corretto).
- **Catalogo predefinito con texture sbagliate o migrazione indesiderata (0.26.1)**: le 28 teste predefinite potrebbero non rappresentare il nome o un aggiornamento potrebbe sovrascrivere un catalogo personalizzato. **Mitigazione**: ogni testa è stata scelta da un contact sheet di candidati con corrispondenza visiva nome→skin e verificata su client reale; la migrazione 0.26.0 → 0.26.1 avviene solo per file senza `catalogVersion` con esattamente le 5 categorie predefinite (stessi id e ordine) e nessuna testa; un file 0.26.1 con `catalogVersion = 2` e `heads = []` resta vuoto e file con categorie/teste personalizzate non vengono toccati (testati entrambi i casi, anche via `/utils heads reload`); gli admin possono comunque modificare/rimuovere le teste predefinite.
- **Cache skin del client dopo cambio texture**: il client tiene in cache le skin per 5 minuti; se l'UUID del profilo restasse lo stesso potrebbe mostrare la texture vecchia. **Mitigazione**: UUID deterministico include id + texture, quindi una texture aggiornata produce un profilo nuovo (nuova cache) mentre le teste identiche restano impilabili; verificato con `settexture`.
- **Permessi**: `/customheads` richiede il nodo `serverwelcome.customheads.use` (gruppo interno, OP 2 o PermissionAPI/LuckPerms); un player con `serverwelcome.admin` ma senza nodo/OP non apre il menu. **Mitigazione**: messaggio esplicito con il nome del nodo, nodo suggerito in `/utils group perm add|remove`, `/utils heads ...` resta protetto da `adminGate(ModuleId.CUSTOMHEADS)`, permesso rivalidato a ogni click e chiusura del menu se il modulo viene disattivato.
- **Distribuzione illimitata di teste**: il menu consegna copie illimitate delle teste del catalogo a chi ha il permesso; è la funzione richiesta (menu di distribuzione decorativa), senza costi/economia. **Mitigazione**: concedere il nodo solo ai gruppi autorizzati; il catalogo è gestito solo dagli admin.
- **File manomesso/malformato**: ID/nomi/texture/icone non validi, duplicati, categorie inesistenti, limiti superati. **Mitigazione**: validazione con avvisi e fallback (categoria → prima categoria, icona → `minecraft:chest`, nome → id, testa non valida ignorata), TOML malformato → catalogo precedente mantenuto; ogni modifica da comando riscrive il file, lo rilegge e in caso di errore ripristina il backup; testati file troncato e file con 5 anomalie.
- **Modulo attivo di default dopo l'aggiornamento**: dalla 0.26.1 il file nasce con 5 categorie e 28 teste predefinite (i file 0.26.0 con le sole categorie predefinite e nessuna testa vengono migrati al primo avvio); i comandi compaiono e il menu è subito popolato. **Mitigazione**: catalogo predefinito con texture corrette verificate a schermo, messaggio `Nessuna testa in questa categoria` se un admin svuota una categoria, documentazione; l'owner può disattivare il modulo con `/utils module disable customheads` (menu aperti chiusi, dati intatti).
- **Teste piazzate e componenti**: la testa è un `minecraft:player_head` vanilla con `minecraft:profile` e `minecraft:custom_name`; il piazzamento copia i componenti nel `SkullBlockEntity` (testo e texture conservati, verificato con testa piazzata in creativa). Eventuali plugin/mod che riscrivono l'NBT delle teste possono rimuovere nome/profilo: limite esterno.
- **Menu concorrenti**: testato con un client per volta; ogni menu ha stato `currentCategoryId`/`page` per-player e rilegge il catalogo a ogni refresh, ma non è stato eseguito un test con più player simultanei su categorie/pagine diverse. **Mitigazione**: verificare con 2+ player prima di un uso intenso.

## Piano di test

### Test unitari (logica pura)

- [ ] Match blocchi: ID, tag `#minecraft:beds`, wildcard `*_bed`. (Fase 5: ID `minecraft:barrel` e tag `#minecraft:beds` verificati in gioco su client reale; wildcard accettata dai comandi (`*_door`) ma non provata con un click.)
- [ ] Match entità: `item_frame`, `glow_item_frame`, ignorare altre entità. (Fase 5: `item_frame` e `glow_item_frame` bloccati su client reale; altre entità non testate.)
- [ ] Parsing placeholder `{player}`, `{rank}`, `{server}`. (Fase 3: `{player}` e `{rank}` verificati con override e formato; `{server}` in Fase 4.)
- [x] Validazione gruppo contro config (id sconosciuto rifiutato). (Fase 2: `group set` rifiuta id inesistenti; `group get` segnala id non più definiti.)
- [x] `firstJoinOnly`: con `true`, flag `serverwelcome:initialized` assente → assegna; presente → non sovrascrive. Con `false`, `group` mancante → assegna il default; `group` presente → lascia invariato. (Fase 2: verificato su server dev con client reale e stati NBT modificati offline; dettagli in `VERIFICHE_TECNICHE.md` §11.)

### Test integrazione (server di test)

#### Join e gruppi
- [ ] Nuovo player → gruppo `member` salvato (`serverwelcome:initialized = true`); prefisso `[Novizio]`; dialog appare. (Fasi 2-4: gruppo, prefisso e dialog verificati separatamente su join consecutivi; manca la prova combinata su un player nuovo in un unico join.)
- [ ] Player già inizializzato → gruppo non sovrascritto; dialog non reinviato se `firstJoinOnly`. (Fase 2: gruppo non sovrascritto verificato; Fase 4: dialog non reinviato con `welcomed=true` e `firstJoinOnly=true` verificato.)
- [ ] `/utils group set` con gruppo valido e non valido; con gruppo valido il prefisso del player cambia subito. (Fase 2: gruppo valido/non valido verificati; refresh del prefisso in Fase 3.)
- [x] Comando admin con permesso gruppo, con OP, senza permesso → negato. (Fase 2: valutazione permessi verificata via log debug e command tree del client; esecuzione dei comandi verificata via RCON.)
- [x] Reload config senza restart e prefisso riapplicato ai player online. (Fase 3: verificato con `/utils reload` e hot reload FML; modifica di `displayName` di un gruppo riapplicata subito.) (Fase 2: reload senza restart e permessi aggiornati verificati; riapplicazione prefisso in Fase 3.)

#### Prefisso
- [x] Modalità `scoreboard`: prefisso in tab list e nametag. (Fase 3: team `sw_<uuid>`, `setPlayerPrefix` e refresh verificati lato server con `team list`, log e display name; resa visiva su tab list/nametag sul client di test.)
- [x] Modalità `scoreboard`: chat vanilla con un solo prefisso. (Fase 3: un solo prefisso nel display name lato server; nessun `NameFormat`/`ServerChatEvent` attivo in questa modalità.)
- [x] Modalità `events`: prefisso in tab list (`TabListNameFormat`) e davanti al nome in chat/messaggi (`NameFormat`), senza doppioni con `ServerChatEvent`; il nametag sopra la testa resta senza prefisso (solo `scoreboard`). (Fase 3: `NameFormat` verificato lato server, team rimosso e refresh verificati, warning `applyToDisplayName`+`applyToChat`; riga di chat con `ServerChatEvent` e resa visiva di tab list da provare a schermo.)
- [x] Override `prefix set/clear` e refresh immediato. (Fase 3: verificato anche dal player in chat; `customOverridesEnabled=false` ignora l'override; override persistente in `PlayerPersisted`.)
- [x] Logout: team rimosso e nessun residuo. (Fase 3: `team list` vuoto dopo il logout.)

#### Dialog
- [x] Dialog appare dopo `delayTicks`; si chiude con pulsante/ESC. (Fase 4: apertura dopo `delayTicks` verificata su client reale con log, flag `welcomed` e nessun errore; chiusura con pulsante/ESC da confermare a schermo.)
- [x] Nessun crash se il player esce prima dell'apertura. (Fase 1: task annullato al logout, pipeline non eseguita → nessun dialog e nessun crash.)
- [ ] Fallback chat se l'apertura fallisce. (Fase 4: implementato e loggato, non forzato nei test.)
- [x] Testo con `{player}` e `{server}`. (Fase 4: verificato via debug log: `title='Benvenuto su Server ArcLight!'`, `body='Ciao Dev, buona avventura!'`, `button='Continua'`.)

#### Interazioni
- [x] Survival: right-click barile → bloccato + messaggio (una volta, non due per le mani). (Fase 5: bloccato con `FAIL` su client reale; log `Interazione bloccata: Dev -> blocco minecraft:barrel (hand=MAIN_HAND, FAIL)`; eventi off-hand bloccati senza seconda notifica.)
- [ ] Survival: right-click letto (almeno due colori) → bloccato; non ci si addormenta. (Fase 5: letto bianco bloccato con `FAIL` (`#minecraft:beds`); secondo colore da provare.)
- [x] Survival: right-click item frame e glow item frame → bloccato; il frame non ruota e non accetta item. (Fase 5: bloccati con `FAIL` su client reale (`interactAt`/`EntityInteractSpecific`): log per `item_frame` e `glow_item_frame`; con `FAIL` la pipeline vanilla non parte.)
- [ ] Creative e spectator → nessun blocco. (Fase 5: gestito da `isAffectedGameMode`; da provare a schermo.)
- [ ] Adventure: comportamento secondo `blockAdventure`. (Fase 5: gestito da `isAffectedGameMode`; da provare.)
- [ ] Con `preventBreakingBlockedBlocks`: barile/letto non rompibili in survival. (Fase 5: implementato in `onBlockBreak`; da provare.)
- [ ] Con `preventAttackingBlockedEntities`: item frame non colpibile/rimovibile. (Fase 5: implementato in `onAttackEntity`; da provare.)
- [ ] Hopper/redstone/villager non influenzati. (Fase 5: solo eventi player; da provare.)
- [ ] Bypass con gruppo `vip` (`serverwelcome.bypass.interaction`). (Fase 5: verificato in negativo — `Dev` deoppato/gruppo `admin` → `PermissionAPI -> false` → bloccato; prova positiva con gruppo `vip` da fare.)
- [x] Reload di `blockedBlocks`/`blockedEntities` applicato. (Fase 5: i comandi `interaction ...` salvano in `serverwelcome-common.toml` e applicano subito; hot reload FML già verificato in Fase 3.)
- [x] Extra Fase 5: comandi `/utils interaction list` e `block/entity add|remove` — validazione ID/tag/wildcard contro i registri (`minecraft:bed` e tag inesistenti rifiutati), duplicati normalizzati, rimozione normalizzata (`chest` → `minecraft:chest`), persistenza in `serverwelcome-common.toml` con commenti preservati.

#### Economia (0.7.0)
- [x] `/balance` (alias `/bal`, `/money`) mostra il proprio saldo a tutti i player; testi IT/EN in base alla lingua del client (`Your balance: $0.00` / `Il tuo saldo: $0.00`); da console senza player mostra un messaggio d'aiuto; `/balance <player>` protetto da `canAdmin`.
- [x] Saldo salvato in `serverwelcome:balance` (`PlayerPersisted`), arrotondato a 2 decimali, mai sotto 0; `give`/`take`/`set` da `/utils economy` (sotto `canAdmin`); `take` oltre il saldo rifiutato.
- [x] Impostazioni da comando: `economy interval <s>`, `playreward <x>`, `mobreward <x>`, `playerreward <x>`, `list`; salvataggio in `serverwelcome-common.toml` con commenti preservati e applicazione immediata.
- [x] Guadagno per tempo giocato: accredito dopo l'intervallo configurato (test con 30 s / $5) a tutti i player online, log INFO; `interval 0` disattiva; `interval`/`playreward` azzerano il timer.
- [x] Notifica privata del guadagno (solo al player, lingua del client): `You earned +$5.00 for playtime...`, `You earned +$2.00 for killing Zombie...`, `You received $50.00...` verificati nel log del client `en_us`; con `economy.notifyEarnings=false` nessun messaggio (accredito regolare).
- [x] Guadagno per kill di mob: zombie ucciso con `player_attack by Dev` → `mobKillReward` e log; armor stand (vivente non-mob) e `/kill` senza player → nessuna ricompensa.
- [ ] Kill di un player da parte di un altro player → `playerKillReward` (più alta): percorso implementato (`victim instanceof ServerPlayer`), da provare con due player reali.
- [ ] Mob di mod esterni: coperti da `instanceof Mob`, da provare sullo stack moddato reale (Fase 7).
- [ ] `economy.enabled=false`: nessun guadagno, saldo ancora visibile con `/balance` (logica implementata; da provare a schermo).

#### Kit (0.8.0)
- [x] Creazione kit da inventario (admin): `/utils kit create <id> [nome...]` salva tutti gli oggetti dell'inventario (inventario, armatura, mano secondaria) in `serverwelcome-kits.toml` come SNBT (componenti/NBT preservati); `replace`, `delete`, `displayname`, `give` verificati; errori gestiti (id esistente, id non valido, kit inesistente, create da console).
- [x] Comandi pubblici `/serverkits` (`shop`, `list`, `claim`, `buy`) — nessun uso di `/kit`; suggerimenti kit; messaggi IT/EN.
- [x] Kit gratuito: `claim`/`buy` consegnano sempre senza costi.
- [x] Kit a sblocco permanente: addebito una sola volta, sblocco in `serverwelcome:kits` (`PlayerPersisted`), `claim`/`buy` successivi senza addebito, stato mantenuto dopo restart.
- [x] Kit a acquisto singolo: addebito e consegna a ogni acquisto; `claim` rifiutato; saldo insufficiente → nessun addebito e messaggio.
- [x] **Cooldown kit (0.20.0)**: `/utils kit cooldown <id> <secondi>` (0..604800, 0 = nessuno) salva `cooldownSeconds` in `serverwelcome-kits.toml` (tutti i kit riscritti, campo scritto dopo `price`); file 0.19 senza campo → 0 senza avvisi; valori invalidi (`-5`, `"abc"`, `12.5`) → warning e 0; `claim`/`buy` immediati rifiutati con `Attendi ancora N secondi...` per free, permanent sbloccato, acquisto permanent e acquisto single; nessun addebito quando bloccato; dopo la scadenza il kit torna disponibile; `give` admin non bloccato e non imposta cooldown; `list`/`kit list` con `cooldown: ...` e `(disponibile tra N s)`, lore GUI `Cooldown: N s` / `Disponibile tra: N s`; errori kit inesistente e range Brigadier; `cooldownSeconds` preservato da `replace`/`set`/`displayname`; scadenza persistente dopo riavvio server + riconnessione client; `debug=false` e configurazione ripristinata.
- [x] Negozio GUI: apertura (`/serverkits shop`), gestione del click su un kit (verificato con click reale su kit non acquistabile → messaggio saldo insufficiente), nessun errore server/client; blocco di ogni altro click (logica `clicked`/`quickMoveStack`).
- [ ] Acquisto positivo tramite click nel negozio e resa grafica della GUI (icone, lore, saldo): stessa logica di `/serverkits buy`, da confermare a schermo.
- [ ] Kit con oggetti di mod esterni: serializzazione SNBT con `RegistryOps` li copre, da provare sullo stack moddato reale (Fase 7).

#### Permessi multi-gruppo (0.13.0)
- [x] Backup pre-modifica: `backup-pre-permessi-20261229-1612/` (src, config, jar 0.12.0, snapshot playerdata, `RESTORE.md`) + tag git `backup/pre-permessi-0.12.0`.
- [x] Compatibilità file esistente senza `type`: caricato come `primary`; file live riscritto dai comandi con `type` espliciti (member "Frocio" primary, vip secondary, admin primary), displayName e permessi preservati.
- [x] Player principale `admin` + aggiuntivo `vip`: permessi effettivi uniti (admin + bypass interazione), prefisso `[Admin] [VIP]`; con `Dev` deoppato e riconnesso: `admin=true` concesso dal gruppo `admin`, `bypassInteraction=true` concesso dal gruppo aggiuntivo `vip`, comandi admin nel command tree; rimosso `vip` → `bypassInteraction=false` (`PermissionAPI -> false`), prefisso `[Admin]`; ripristinati `vip` e `op Dev`.
- [x] Comandi nuovi: `group list`, `create` (primary/secondary, displayName con colori, default id), `delete` (con cleanup aggiuntivo online e refresh prefisso), `add`/`remove`, `type`, `perm add`/`remove`, `displayname` su secondario (aggiorna prefisso), `get` (principale + aggiuntivi + permessi effettivi); errori: id esistente, id non valido `bad.id`, perm duplicato/mancante/invalido, `set` su secondario, `add` su principale, `delete` su predefinito e su principale in uso, `type secondary` su predefinito e principale in uso, remove mancante, gruppo inesistente.
- [x] Bug trovato e corretto durante i test: messaggi `group.set.secondary` e `group.add.primary` avevano 2 segnaposto `%s` ma ricevevano 1 argomento (`Format specifier '%s'`); corretti e ritestati.
- [x] Persistenza dopo restart: `serverwelcome:addon_groups: {tests: 1b}` e prefisso con etichetta aggiuntiva mantenuti; `delete tests` rimuove la chiave `addon_groups` da Dev.
- [ ] Con più player: aggiunta di un gruppo secondario con `serverwelcome.warps.use`/`serverwelcome.admin` a un player non OP e verifica comandi pubblici/permessi; `delete`/`type` con più giocatori online; `group displayname` concorrente su più gruppi.

#### Suoni (0.12.0)
- [x] Config `[sounds]` creata in `serverwelcome-common.toml` (`enabled = true`, `volume = 1.0`); hot reload: con `enabled=false` nessun suono viene riprodotto (log `Suono:` assente), ripristinato `enabled=true`.
- [x] Suoni di errore: `sethome` oltre il limite (2/2), `home`/`delhome` inesistenti, `tpa Dev` (self), `tpcancel` senza richieste, `utils warp setprice` warp inesistente, `shop buy` offerta inesistente → `entity.villager.no`; `module enable teleportation` già attivo → `ui.button.click`.
- [x] Suoni teletrasporto (warp temporaneo `suonotest` nella posizione del player, poi eliminato): `setwarp` → `experience_orb.pickup`; `warp` → `enderman.teleport` all'avvio e `player.teleport` dopo 3 s; annullamento con `module disable warps` → `note_block.bass`; `delwarp` → `note_block.bass`; warp utente `cappella` non toccato.
- [x] Nessun errore server/client durante la riproduzione; `debug=false` a fine test; `[sounds]` verificato con `Level.playSound` (server-side, nessun asset client).
- [ ] Da sentire a schermo: resa audio di volumi/pitch, click sulle schede del negozio e suono di acquisto riuscito (`player.levelup`), suoni TPA di invio/ricezione/accettazione/rifiuto con due player; verifica volume con `sounds.volume` diverso da 1.0.

#### Teleportazione e negozio (0.11.0)
- [x] Modulo `teleportation` con sottomoduli `homes`, `warps`, `tpa`: migrazione automatica di `serverwelcome-modules.toml` (10/10), `/utils module list` con sottomoduli indentati; `homes` off → warps/tpa restano attivi, casa preservata, teletrasporto in attesa annullato; `teleportation` off → comandi dei tre sottomoduli non disponibili, `enable homes` rifiutato ("richiede i moduli teleportation"), kit e `/shop` restano attivi; riattivazione → 10/10 con stato dei figli ripristinato.
- [x] Homes: `/sethome` (default e con nome), limite iniziale 1/1, `/homes`, `/home` con delay 3s e cooldown 5s, `/delhome`; annullamento su movimento e su danno (`cancelled: you moved/took damage`); `/utils module disable homes` durante l'attesa → `cancelled: Homes module disabled`; slot acquistati a 50/75/100/125 fino a 5/5 (massimo: `homes_slot` non più offerto, `homes_info`), `homes_unlock` con `defaultAvailable=false` (saldo insufficiente → nessun addebito; acquisto → `serverwelcome:homes:unlocked`, poi `/sethome` funziona); persistenza casa e slot dopo restart (poi dati di test ripuliti).
- [x] Warps: `/setwarp`, `/warps`, `/warp` con delay 3s e cooldown, `/delwarp` (anche da console), `/utils warp list|setprice`; file `serverwelcome-warps.toml` creato vuoto e aggiornato; prezzo 15 verificato prima e addebitato al completamento (saldo -$15, messaggio `paid`), saldo insufficiente → nessun addebito, annullamento su movimento senza addebito; `/utils reload` rilegge il file (warp inserito a mano caricato: `Warp ricaricati (1): manual`); persistenza warp dopo restart.
- [x] TPA (parte single-player): `/tpa Dev` → self error; `/tpaccept`/`/tpdeny` senza richieste → messaggio; `/tpcancel` senza richieste/teletrasporti → messaggio; `tpa_unlock` con `defaultAvailable=false` (acquisto 100 → `serverwelcome:tpa:unlocked`); potenziamenti cooldown 75/125/175 → 20/10/5s, massimo raggiunto (`tpa_info` + messaggio "already at the minimum"), dati persistiti; `/tpcancel` e comandi disponibili solo con modulo `tpa` attivo.
- [x] Negozio generico: `/shop` apre la GUI (schede Kit/Case/TPA), `/serverkits` apre la scheda Kit, `/shop buy <offerta>` stesso percorso del click (acquisti, offerte non più valide, errori saldo insufficiente/economia disattivata); con `economy` off gli acquisti (`homes_slot`, `tpa_cooldown`) sono rifiutati senza addebito; click reale in GUI dell'utente sulla scheda TPA (acquisto `tpa_cooldown` #1) riuscito; nessun errore server/client.
- [x] Hot reload config `[teleportation]` (`defaultAvailable=false/true`) e reload `/utils reload`; test non-admin (`Dev` deoppato + gruppo `member`): `warps.admin` PermissionAPI false per `/setwarp`/`/delwarp`, `admin=false`, comandi pubblici dei moduli restano disponibili.
- [ ] Flusso TPA completo con due player online: richiesta → notifica → `/tpaccept`/`/tpdeny` → delay 3s → teletrasporto nella posizione corrente del destinatario → cooldown; annullamento su movimento/danno/logout del richiedente; destinatario disconnesso prima del completamento; scadenza richiesta (60s).
- [ ] Permessi warp con player non admin: `warps.defaultAvailable=false` + `serverwelcome.warps.use` (gruppo `vip`), `/setwarp`/`/delwarp` con `serverwelcome.warps.admin` senza OP; uso warp con prezzo e permesso insieme.
- [ ] Resta da provare a schermo: icone "Economia disattivata" (barriera) con `economy` spenta; cross-dimension case (`crossDimension=true/false`). Resa grafica delle schede Kit/Case e clic sulle schede per cambiare categoria: coperti dal restyling 0.14.0 (vedi sotto).

#### Negozio: restyling visivo (0.14.0)
- [x] Screenshot prima/dopo delle tre schede (Kit, Case, TPA) con client reale (854x480, gui scale auto, `en_us`): tema scuro con cornice ciano, schede colorate per categoria, icona della categoria attiva al centro, offerte centrate, saldo tra due accenti ciano, titolo in oro.
- [x] Click reali del mouse sulle tre schede (Kit slot 0, Case slot 1, TPA slot 2): cambio categoria e GUI aggiornata; tooltip scheda attiva ("» Kits / Selected category"), scheda inattiva ("TPA / Click to open this category") e saldo ("Balance: $... / Click a category...") verificati a schermo.
- [x] Offerte centrate: 4 offerte Kit in riga (slot 20-23), 1 offerta Case e 1 offerta TPA al centro (slot 22); percorso comando invariato (`/shop buy inesistente` → messaggio rosso con elenco offerte, nessun addebito); ESC chiude la GUI.
- [x] `/utils info` → `Server Utils v0.14.0`; jar `serverutils-0.14.0.jar` con `modId="serverwelcome"`, `version="0.14.0"`, `displayName="Server Utils"`; nessun WARN/ERROR in log; stato utente invariato (Dev `[Admin] [VIP]`, 2 case, bonus 1, upgrade TPA 1, kit `vip`, saldo reale, 10/10 moduli, `debug=false`).
- [ ] Da provare a schermo: quarta categoria o 28 offerte (griglia 4x7 piena), gui scale diversa da auto, resource pack che modificano i vetri colorati.

#### Player Management (0.15.0)
- [x] Modulo `player` (11°): migrazione automatica di `serverwelcome-modules.toml` (`player = true`), sezione `[player]` aggiunta da FML in `serverwelcome-common.toml`, 20 `PermissionNode` `serverutils.*` registrati (24 totali con i 4 storici), `/utils info` `player=on (12/12 comandi)` e 11/11 moduli, `/utils help` con riga `Player Management: ...`.
- [x] `/feed [player]`: `feed Dev` da console → fame 16→20, saturazione 0→20; `execute as Dev run feed` → "Hunger restored."; console senza argomento → uso (`/feed <player>`).
- [x] `/heal [player]`: con poison/slowness/weakness/hunger e vita 14.2 → vita 20, effetti negativi rimossi, fame 20→20 e saturazione non modificata da `/heal` (calo solo per tick naturale); `execute as Dev run heal` → "Health restored."; `healExtinguishFire=true` (clearFire standard, non testato con fuoco reale).
- [x] `/fly [player]`: in Sopravvivenza `fly Dev` → attributo `neoforge:creative_flight` base 1.0; doppio salto reale sul client (`flying: 1b`, Y 79→90 con spazio tenuto); `fly Dev` off → attributo 0.0 e `flying: 0b`; in Creativa → messaggio "non disponibile" e stato invariato; cambio dimensione Overworld→Nether→Overworld → attributo 1.0 mantenuto, volo usabile nel Nether; morte+respawn → permesso mantenuto; relog con `flyPersistOnReconnect=true` → ripristinato (`flying: 1b`), con `false` → attributo 0.0, nessun volo, flag assente.
- [x] `/god [player]`: `god Dev` → flag `serverwelcome:god: 1b`; `/damage Dev 15` con generic, fall, in_fire, on_fire, explosion, magic, wither, out_of_world, starve, drown → "invulnerable", vita 20; `/kill Dev` → vita 20; caduta reale da y=110 → atterra a y=69 con vita 20; `god Dev` off → flag rimosso e `/damage 4` applicato (20→17); relog con `godPersistOnReconnect=true` → danno bloccato, con `false` → danno applicato e nessun flag.
- [x] `/hat`: mano e testa vuote → "You have nothing in your hand or head slot."; diamond_helmet in mano → indossato (testa=diamond_helmet, mano vuota); testa occupata (iron_helmet) → scambio (testa=diamond_helmet, mano=iron_helmet); stick x3 → indossato come cappello e diamond_helmet in mano; nessuna perdita/duplicazione (NBT inventario/equipaggiamento verificato).
- [x] `/repair [all]`: mano vuota, stick (senza durabilità), iron_pickaxe `damage=100` → riparato (componente rimosso), oggetto integro → messaggio; `/repair all` con pickaxe/spada/elmo/scudo danneggiati + stick x5 + diamante → "Repaired 4 items.", componenti `damage` rimossi solo dai 4 danneggiabili, stick e diamante intatti.
- [x] `/ping [player]`: console senza argomento → uso; `ping Dev` → 0 ms; `ping Nessuno` → offline; dal client `/ping` → "Your ping: 0 ms."; `/ping Dev` → self message.
- [x] `/playtime [player]`: `serverwelcome:playtime` cresce di 1 al secondo (45L…1519L nei test), in pausa a modulo spento (1076→1076 in 4 s), preservato dopo restart del server (925L) e riparte; lettura offline dopo kick (dal file playerdata, 0g 0h 18m); `playtime Nessuno` → "Giocatore Nessuno non trovato."; formato `0d 0h 2m` EN / `0g 0h 18m` IT.
- [x] `/workbench`: crafting table virtuale vanilla aperta (`Crafting` + inventario) con click reali; chiusura con ESC.
- [x] `/enderchest`: proprio ender chest vanilla 9x3 aperto e chiuso con ESC; `/enderchest <altro>` non testabile con un solo client (stesso `ReadOnlySnapshotMenu` di `/invsee` in sola lettura, snapshot 27 slot).
- [x] `/invsee <player>` in sola lettura (`invseeEditable=false`): copia 9x6 con armatura, offhand, inventario e hotbar; click reali su uno slot del target e sulla hotbar del viewer → nessun effetto, NBT invariato; riapertura dopo modifica dell'inventario mostra i dati aggiornati.
- [x] `/invsee <player>` modificabile (`invseeEditable=true`, target=viewer): menu live 9x6, area inferiore a 36 segnaposto (nessuno slot duplicato); click reali: spada hotbar.1 → inventario slot 9, elmo testa → hotbar.7, stick rifiutato sullo slot elmo e rimesso, spada sul cursore e click su segnaposto rifiutato e poi rimessa; NBT aggiornato in tempo reale, nessuna perdita/duplicazione; `/invsee <altro>` con area inferiore = inventario del viewer da provare con due giocatori.
- [x] `/trash`: GUI "Trash" 9x6; diamante spostato con click reali dalla hotbar al cestino, alla chiusura (ESC) sparito dall'inventario; riapertura → cestino vuoto.
- [x] `/utils player disable` (e `/utils module disable player`): messaggio, GUI invsee aperta chiusa automaticamente, attributo volo 0.0, flag persistiti `fly`/`god` intatti, `feed`/`fly`/`execute as Dev run ping` rifiutati dal server, `info` `player=off (0/12)` e 10/11 moduli, `help` senza riga Player Management, playtime fermo, `serverwelcome-modules.toml` `player = false`. `/utils player enable`: attributo 1.0 ripristinato, god riattivo (danno bloccato), comandi disponibili, playtime riparte, file `player = true`; secondo `enable` → "già attivo".
- [x] Disattivazione singolo comando (hot reload): `hat=false`, `ping=false`, `repair=false` → `info` `player=on (9/12 comandi)`, `help` senza `/hat`, `/ping`, `/repair`, console `ping Dev` unknown, `execute as Dev run hat/repair` rifiutati, chat client `/ping` → "Unknown or incomplete command" (albero reinviato), `/feed` ancora attivo; ripristinati i flag → 12/12 e `/ping` di nuovo funzionante.
- [x] Permessi con client reale non admin (Dev deoppato, gruppo `member` + aggiuntivo `vip`): `/ping`, `/feed`, `/hat` → "Unknown or incomplete command"; `/utils help` senza riga Player Management e senza sezione admin. Aggiunti a caldo `serverutils.feed` e `serverutils.ping` a `member` → `/ping` e `/feed` funzionano, `/ping Dev` rifiutato (manca `.others`), `/hat` e `/trash` ancora unknown; aggiunti `serverutils.ping.others` e `serverutils.feed.others` → `/ping Dev` e `/feed Dev` funzionano; `/utils help` → `Player Management: /feed [player], /ping [player]`. Ripristinati `admin` + `vip`, `op Dev`, permessi rimossi da `member`.
- [x] Stato finale: `[Admin] [VIP] Dev` online in Creativa (slot 5, posizione casa `cappella`), inventario/equipaggiamento vuoti, difficulty Easy, `debug=false`, 11/11 moduli, fly/god spenti, nessun WARN/ERROR della mod né eccezioni; java client 33000/… senza ERROR.
- [ ] Con più giocatori reali: `/feed|heal|fly|god <altro>` da chat player, `/invsee <altro>` modificabile (area inferiore = inventario del viewer), `/enderchest <altro>`, chiusura automatica di `/invsee` quando il target esce/muore, notifica al target da parte di un altro giocatore.
- [ ] A schermo: spegnimento del fuoco di `/heal` con fuoco reale, crafting completo nella crafting table virtuale (GUI aperta e funzionante), resa audio dei suoni già esistenti usati dai nuovi comandi.

#### Moduli (0.10.0)
- [x] File `serverwelcome-modules.toml` creato al primo avvio con i 6 moduli attivi; `/utils module list` IT/EN; `/utils module enable|disable <modulo>` salva subito e applica; errori (modulo inesistente, già attivo/disattivo, salvataggio).
- [x] `economy` disattivata: `/balance` e `/utils economy ...` non disponibili, nessun guadagno (kill zombie senza ricompensa), saldo salvato invariato; kit gratuiti e permanenti già sbloccati riscattabili, acquisti/sblocchi a pagamento bloccati con messaggio (`kit.pay.economyDisabled`), listino con `[economia disattivata]`, negozio aperto senza errori; riattivazione → `/balance` ok, `claim` di kit non sbloccato torna `locked`, kill di nuovo ricompensata, saldo/sblocchi intatti.
- [x] `kits` disattivato: `/serverkits` e `/utils kit ...` non disponibili; kit e sblocco `vip` intatti alla riattivazione.
- [x] `prefix` disattivato: prefisso rimosso dai player online (team `sw_*` eliminato), comandi `prefix` non disponibili; riattivazione → prefisso riapplicato (rank `Admin`).
- [x] `perms` disattivato: comandi `group` non disponibili, `{rank}` usa il gruppo predefinito (`Frocio`), gruppi salvati intatti; riattivazione → rank `Admin`; i permessi via gruppo interno restano validi (admin senza OP non bloccato, per costruzione).
- [x] `welcome` disattivato: `/utils welcome` non disponibile, join salta il dialog (`modulo welcome non attivo`); `interaction` disattivato: `/utils interaction ...` non disponibile.
- [x] `/utils help` e `/utils info` si adattano: comandi dei moduli disattivati omessi, funzioni effettive `on/off`, riga `Moduli: ... (N/6 attivi)`.
- [x] Persistenza: dopo restart con `interaction` disattivato → `Moduli caricati (5/6 attivi)`; `/utils reload` rilegge il file (chiave sconosciuta ignorata con avviso; TOML non valido → stati precedenti mantenuti e avviso).
- [x] Test non-admin (`Dev` deoppato + gruppo `member`): `admin=false`, comandi admin esclusi dal command tree, `help`/`info` pubblici; con `welcome` disattivato il join procede senza dialog; ripristinati `Dev` admin + OP 4, `debug=false`.
- [ ] Da provare a schermo: resa grafica del negozio kit con economia disattivata (barriera "Economia disattivata", lore "Non disponibile: economia disattivata") e scomparsa immediata dei comandi nel client dopo `module disable` (albero comandi reinviato dal server con `sendCommands`).
- [ ] Dipendenze obbligatorie: il codice le gestisce (`MISSING_DEPENDENCY`/`REQUIRED_BY`) ma nessun modulo attuale ne dichiara; da testare quando esisterà un modulo con dipendenza obbligatoria.
- [ ] Click su kit a pagamento nel negozio GUI con economia disattivata: stessa logica di `useKit` verificata da comando (`kit.pay.economyDisabled`), da confermare con click reale.

#### Server Utils: rebranding e comandi help/info (0.9.0)
- [x] Nome visualizzato `Server Utils` in `neoforge.mods.toml` (`displayName="Server Utils"`), artefatto `build/libs/serverutils-0.9.0.jar`, log di avvio `Server Utils caricato (...)`, prefisso messaggi `[Server Utils]`; mod id interno `serverwelcome`, file `serverwelcome-*.toml`, chiavi `serverwelcome:*` e nodi permesso invariati (config/dati esistenti caricati senza migrazioni).
- [x] `/utils` funzionante come comando principale con alias `/serverutils` e `/serverwelcome` (stesso albero; tutti i comandi admin testati via `/utils` e alias legacy).
- [x] `/utils info` (pubblico): versione `0.9.0` letta da FML, versione NeoForge `21.11.42`, stato caricamento (mod/config/kit), funzioni on/off con conteggi (3 gruppi, 3 kit); testi IT (console) ed EN (`execute as Dev`).
- [x] `/utils help` (pubblico): elenco comandi pubblici; con permesso admin anche la sezione admin; alias indicati; testi IT/EN.
- [x] Permessi: con `Dev` deoppato e gruppo `member` i sottocomandi admin sono esclusi dal command tree (`Permesso serverwelcome.admin per Dev: PermissionAPI -> false`); `help`/`info` non hanno `requires` e restano pubblici. Ripristinati `Dev` admin + OP livello 4, `debug=false`.
- [ ] Testi di `help`/`info` a schermo sul client del player (verificati via RCON/console e `execute as Dev`; la resa in chat è la stessa `sendSuccess` degli altri comandi).

#### Sicurezza e localizzazione (Fase 6)
- [x] Player senza `serverwelcome.admin` (e non OP) non può usare `/utils ...`: con `Dev` deoppato e gruppo `member` il server non inserisce il comando nel command tree (`Permesso serverwelcome.admin per Dev: PermissionAPI -> false`) e `permessi effettivi -> admin=false`; con gruppo `admin` → `concesso dal gruppo interno 'admin'`, `admin=true`.
- [x] Localizzazione IT/EN: client `en_us` → dialog di benvenuto in inglese (`lang=EN`, `title='Welcome to Server ArcLight!'`, `body='Hi Dev, have a great adventure!'`, `button='Continue'`) e risposte comandi in inglese (`execute as Dev ...`); console/RCON in italiano; log del server in italiano.
- [ ] Messaggio restrizioni in inglese a schermo (`messageEnglish`): selezione per lingua implementata, da vedere sul client inglese con un click su un blocco bloccato.
- [ ] Altre lingue oltre italiano/inglese: usano l'italiano predefinito (limite documentato).

### Test compatibilità

- [ ] ArcLight 1.21.11 + mod da sola.
- [ ] `forward-permission = true`, `false`, `reverse`.
- [ ] Con Vault installato (la mod non deve rompersi; provider solo con bridge opzionale).
- [ ] Con EssentialsX Chat (chat senza doppioni; tab/nametag ok).
- [ ] Con plugin tab list (TAB) → test modalità `scoreboard` e `events`.
- [ ] Client senza questa mod (con modpack del server) → join OK senza errori di negoziazione canali, nessun download richiesto.
- [ ] Client vanilla (se il server lo permette) → join OK.

### Test performance

- [ ] Join simultaneo di 10 player: nessun lag percepibile, dialog tutti entro 2 s.
- [ ] Nessun memory leak su join/leave ripetuti (team e attachment puliti).
- [ ] Conversione config/placeholder non ricalcolata a ogni chat se non necessario.

### Test regressione

- [ ] Dopo aggiornamento NeoForge/ArcLight: build + suite di test sopra.
- [ ] Changelog con eventuali modifiche a `forward-permission` o API.

## Checklist pre-release

- [ ] Nessun errore/warning in console su join e interazione normale.
- [ ] Dialog non blocca il gioco e si chiude correttamente.
- [ ] Prefisso senza doppioni sul canale chat.
- [ ] Gruppi idempotenti e validati.
- [ ] Restrizioni testate su tutti i letti? (almeno campione ampio) e item frame.
- [ ] `@Mod(dist = DEDICATED_SERVER)`, nessun payload non-optional e nessuna registrazione client.
- [ ] Documentazione (`README`, `CONFIGURAZIONE`, `ARCHITETTURA_TECNICA`) aggiornata.
- [ ] Versione e changelog nel jar.
- [ ] Naming coerente: display name `Server Utils`, artefatto `serverutils-<version>.jar`, comando `/utils` (alias `/serverutils`, `/serverwelcome`), prefisso `[Server Utils]`; mod id `serverwelcome` e file `serverwelcome-*.toml` invariati.
- [ ] Moduli: tutti attivi dopo l'installazione (`serverwelcome-modules.toml`); disattivando un modulo i suoi comandi spariscono, i dati restano e riattivandolo tutto torna disponibile.
- [ ] Teleportazione: Homes/Warps/TPA indipendenti, disattivando `teleportation` si spengono tutti e riattivandolo tornano; negozio generico con categorie; flusso TPA verificato con due player; permessi warp verificati con player non admin.
- [ ] Suoni: feedback audio percepibile e gradevole a schermo (teletrasporti, click negozio, acquisti, errori), disattivabili da `[sounds] enabled=false`.
- [ ] Permessi multi-gruppo: un player può avere gruppo principale e gruppi aggiuntivi (es. admin + VIP) con permessi e prefisso combinati; gruppi e permessi gestibili in gioco con `/utils group ...`; backup e procedura di ripristino disponibili.

## Checklist messaggi automatici (0.16.0, NeoForge + Fabric)

- [ ] Migrazione moduli: `broadcast = true` aggiunto in `serverwelcome-modules.toml`, 12/12 attivi; `[broadcast] enabled = true` in `serverwelcome-common.toml`; `serverwelcome-broadcasts.toml` creato con 2 messaggi/300 s/`["*"]` (file identico tra i loader).
- [ ] `/utils info` → `broadcast=on (2 messaggi, 300s)`, 12/12 moduli; `/utils help` e `/utils module list` includono `broadcast`; `/utils broadcast list` corretto.
- [ ] `add`/`set`/`remove`/`interval` aggiornano lista e file (escape di `"`/`\`); errori per indice/intervallo/testo vuoto/troppo lungo/limite 100.
- [ ] Invio automatico all'intervallo configurato con colori e `{server}`; rotazione 1/n → 2/n → 1/n; nessun invio se nessun giocatore nei mondi scelti (rotazione ferma).
- [ ] `worlds all | add | remove`: da `*` a solo una dimensione, più dimensioni, ritorno a `*` rimuovendo l'ultima; `send` senza destinatari; dimensione non valida rifiutata; suggerimenti dimensioni.
- [ ] `send [indice]`: prossimo avanza e azzera il timer; indice specifico non avanza; messaggio "nessun messaggio configurato" con lista vuota.
- [ ] Modulo off/on (`/utils module disable|enable broadcast`) e `[broadcast] enabled=false` via hot reload: timer fermo, comandi nascosti/rifiutati, dati intatti, riattivazione ok.
- [ ] `/utils reload`: file valido ricaricato (log `broadcast=N`), TOML rotto → messaggi precedenti mantenuti, valori fuori regola → avvisi e correzioni; persistenza dopo restart.
- [ ] Test con più giocatori reali in mondi diversi; verifica che nessun altro modulo/chat venga disturbato.
- [ ] **Per-broadcast (0.19.0)**: migrazione da file 0.16-0.18 (testi/intervallo/suono preservati, log `convertito a [[broadcasts]]`); `interval <indice> <secondi>` e `sound <indice> on|off|set|volume|pitch` cambiano solo la voce indicata; `send 1/2/...` con suoni e testi diversi; automatico con attese pari all'intervallo del broadcast inviato (es. 5 s, 9 s, 5 s); errori indice/range/suono inesistente; `add` crea con 300 s + ding; `list` per voce; reload con file 0.19 manomesso → avvisi e default; ripristino configurazione.
- [ ] **Suono di notifica (0.17.0)**: `sound on/off` (e già attivo/disattivo) con log `Suono:` solo quando attivo; `sound set <id>` valido/inesistente con suggerimenti; `volume`/`pitch` con range e log `(vol=..., pitch=...)`; `[sounds] enabled=false` blocca il suono ma non il messaggio; suono solo ai destinatari nei mondi selezionati; automatico con ding; file con `soundEnabled/soundId/soundVolume/soundPitch`; reload con valori non validi → avvisi e default; persistenza dopo restart; ogni destinatario riceve il suono una sola volta (pacchetto diretto).

## Checklist cooldown kit (0.20.0, NeoForge + Fabric)

- [ ] File `serverwelcome-kits.toml`: campo `cooldownSeconds` per ogni `[[kits]]` (0 = nessun cooldown, max 604800); file esistenti senza campo caricati con 0; valori non numerici/non interi/fuori range → avviso `kits['<id>'].cooldownSeconds ... uso 0`; salvataggio da comando riscrive tutti i kit in formato canonico.
- [ ] `/utils kit cooldown <id> <durata>`: messaggio `Cooldown del kit '<id>' impostato a N secondi (0 = nessun cooldown).`; errori kit inesistente (`Kit '<id>' inesistente.`) e durata non valida/fuori range (0..604800; dalla 0.21.0 anche `30s`, `15m`, `2h`, `1d`, `7d`, `1h30m`).
- [ ] `/utils kit list` e `/serverkits list`: `cooldown: <Xs|nessuno>` per ogni kit; come player in cooldown `(disponibile tra N s)`.
- [ ] Negozio GUI (`/serverkits`): lore con `Cooldown: N s` e `Disponibile tra: N s` per il kit in cooldown; click bloccato con messaggio e nessun addebito.
- [ ] Claim/buy ripetuto immediato rifiutato con `Attendi ancora N secondi prima di riscattare il kit <nome>.` per: kit gratuito, permanente già sbloccato, permanenti in acquisto, kit singolo; dopo la scadenza torna disponibile.
- [ ] `buy` bloccato non addebita né sblocca; `give` admin consegna anche durante il cooldown e non lo imposta.
- [ ] Cooldown attivo dopo logout/riavvio server e riconnessione (scadenza in `PlayerPersisted` → `serverwelcome:kit_cooldowns`).
- [ ] `replace`/`set`/`displayname` mantengono `cooldownSeconds`; `create` parte da 0; `cooldown <id> 0` disattiva subito (scadenze residue ignorate).
- [ ] Parità NeoForge/Fabric: stessi file, messaggi, lore e persistenza; stato finale pulito (`debug=false`, saldo e kit utente ripristinati).

## Checklist packaging copyright (0.22.1, NeoForge + Fabric)

- [ ] \src/main/resources/README.txt\ e \abric/src/main/resources/README.txt\ identici e presenti nella radice di entrambi i jar (apertura del jar: \README.txt\, 2492 byte).
- [ ] Contenuto: copyright © 2026 alezzzzzzzzzzzio (Server Utils), All Rights Reserved, condizioni d'uso IT/EN, note terze parti (NeoForge MDK MIT, fabric-permissions-api MIT, NightConfig LGPL-3.0), marchio Minecraft.
- [ ] Metadati: versione 0.22.1 in \
eoforge.mods.toml\/\abric.mod.json\, licenza \All Rights Reserved\/\All-Rights-Reserved\, mod id \serverwelcome\, environment server.
- [ ] Build CI verde per NeoForge e Fabric; release \0.22.1\ con i due jar aggiornati e sito Pages aggiornato.
## Checklist ShortCommands (0.22.0, NeoForge + Fabric)

- [ ] Migrazione `serverwelcome-modules.toml`: avviso `modulo 'shortcommands' mancante in [modules]: aggiunto con true`, `Moduli caricati (13/13 attivi)` con `shortcommands`, file aggiornato con `shortcommands = true`.
- [ ] `/utils module list` → `shortcommands (ShortCommands): attivo`; `/utils info` → `shortcommands=on (13/13 attivi)`; `/utils help` (admin) → riga `/day | /night | /creative | /survival | /adventure | /spectator [player]`.
- [ ] `/day` → `Orario impostato a giorno.` e `time query daytime` ≈ 1000; `/night` → `Orario impostato a notte.` e ≈ 13000; funzionano anche da console/RCON e con `execute in <dimensione>`.
- [ ] `/creative [player]`, `/survival [player]`, `/adventure [player]`, `/spectator [player]` impostano `playerGameType` 1/0/2/3; senza argomento da console → `Specifica un player...`; `execute as <player> run creative` → messaggio nella lingua del player; il destinatario di un cambio modalità da altri riceve il messaggio.
- [ ] Modulo off (`/utils module disable shortcommands`): i sei comandi non sono nell'albero e restituiscono `Unknown or incomplete command`; modulo on: tornano subito disponibili (13/13).
- [ ] Permessi: solo admin (`serverwelcome.admin`, OP 2, `PermissionAPI`) o console/RCON/command block; nessun nuovo permesso o dato salvato.
- [ ] Parità NeoForge/Fabric (file, messaggi, comportamento); stato finale pulito (`debug=false`, Dev in Sopravvivenza, server+client Fabric attivi).

## Checklist formati durata (0.21.0, NeoForge + Fabric)

- [ ] `/utils kit cooldown <id> <durata>`: `1m`=60 s, `2m30s`=150 s, `1h`=3600 s, `1d`=86400 s, `7d`=604800 s, `1d12h`=129600 s, `1h30m`=5400 s, `450`=450 s, `0s`=0; errori per `abc`, `1x`, `1.5m`, `-1d`, `8d`, `604801` con messaggio che cita `s/m/h/d`; claim con cooldown `1m` → `Attendi/Wait 60 ...`.
- [ ] `/utils broadcast interval <indice> <durata>`: `2m`=120 s, `1h`=3600 s, `1d`=86400 s, `2d`=172800 s, `7d`=604800 s, `5s`=5 s, `300`=300 s; errori per `4s`, `0`, `abc`, `1.5m`, `8d`, `1x` con messaggio `5..604800 ... s/m/h/d`; indice non valido invariato.
- [ ] `/utils economy interval <durata>`: `30m`=1800 s, `1d`=86400 s, `7d`=604800 s, `0`=0, `1h30m`=5400 s; errori `abc`/`8d` con messaggio `0..604800 ... s/m/h/d`; `economy list` aggiornato; valore originale ripristinato.
- [ ] File `serverwelcome-broadcasts.toml`: `intervalSeconds = "15m"` e `"1d 12h"` caricati da `/utils reload` (900 s, 129600 s); `"boh"` e `"8d"` → avvisi in console e default 300; scrittura da comando in secondi numerici con header 0.21.
- [ ] File `serverwelcome-kits.toml`: `cooldownSeconds = "2d"`/`"1h 30m"` caricati al riavvio (172800 s, 5400 s); `"bogus"`/`"8d"` → avvisi e 0; valori numerici invariati; file canonico 0.21 identico tra NeoForge e Fabric.
- [ ] Comandi con numero semplice (`300`, `0`) invariati; stato finale pulito (`debug=false`, config utente ripristinate), nessun ERROR/Exception; build CI e release 0.21.0.

## Checklist sicurezza permessi (0.18.0, NeoForge + Fabric)

- [ ] Mixin `CommandSourceStackAccessor` applicato all'avvio (NeoForge: log `Mixing CommandSourceStackAccessor ... into net.minecraft.commands.CommandSourceStack`; Fabric: nessun errore mixin).
- [ ] Player OP 0 con gruppo `member` da chat: comandi admin `/utils` → `Incorrect argument`/`Unknown or incomplete command`; comandi Player Management senza permesso → unknown; `/setwarp`/`/delwarp` → unknown; `/warps`, `/balance` pubblici ok; log `Chiamante comando: player=<nome> (entity=<nome>)` e `PermissionAPI -> false`.
- [ ] Console/RCON `execute as <player member> run ...`: i comandi admin funzionano per il permesso RCON e loggano `Chiamante comando: sorgente non-player (entity=<player>)`.
- [ ] Admin interno senza OP (gruppo `admin`, OP 0) da chat: `/utils broadcast list`, `/utils help` (sezione admin), `/setwarp`/`/delwarp` funzionano; log `concesso dal gruppo interno 'admin'`.
- [ ] Player OP 0 con permesso `serverutils.feed` (gruppo `member`) → `/feed` ok; rimosso il permesso → negato.
- [ ] `execute as` da player non-OP non disponibile in vanilla (OP 2 richiesto); con mod/plugin che lo concedono verificare che i permessi restino quelli del chiamante.
- [ ] Stato finale ripristinato: `admin` + `vip`, OP 4, `debug=false`, nessun errore.

## Checklist port Fabric 1.21.11 (0.15.0)

- [ ] Build: `gradlew build` con JDK 25 per Gradle → `build/libs/serverutils-0.15.0.jar` con `fabric.mod.json` (`environment: "server"`, entrypoint, mixin) e jar-in-jar (`core-3.8.3`, `toml-3.8.3`, `fabric-permissions-api-0.6.1`).
- [ ] Avvio server Fabric con Fabric API 0.141.7+1.21.11 e Loader ≥ 0.20.1: 11/11 moduli, 24 PermissionNode, nessun WARN `Skipping invalid attachments`.
- [ ] `/utils info` → `Fabric 0.20.1`, 12/12 comandi, 11/11 moduli; `/utils help`; dialog di benvenuto al primo ingresso.
- [ ] Prefisso `scoreboard` (team `sw_<uuid>`, chat, morte) e `events` (chat nome con mixin display name, tab list con mixin tab list, `applyToChat` sul corpo, override con refresh tab list, ritorno a scoreboard).
- [ ] Permessi: deop + gruppo `member` → comandi nascosti e `PermissionAPI -> false`; ripristino `admin` + `vip` + OP 4.
- [ ] Config: stessi 5 file/chiavi di NeoForge; hot reload entro ~1 s e `/utils reload`; `[player]` generato.
- [ ] Dati: `data get entity <player> fabric:attachments` e playerdata `fabric:attachments.serverwelcome:persisted`; persistenza dopo restart/relog e dopo morte (`copyOnDeath`).
- [ ] Player Management su Fabric: feed/heal/fly (doppio salto, dimensioni, caduta)/god (`/damage`, `/kill`, caduta)/hat/repair/repair all/ping/playtime/invsee/enderchest/workbench/trash/shop/kits.
- [ ] **Restrizioni interazione su Fabric** (barili, letti, item frame, `preventBreakingBlockedBlocks`, `preventAttackingBlockedEntities`, bypass `vip`/OP): da testare live.
- [ ] TPA con due giocatori reali; `/invsee` modificabile e su altri giocatori; LuckPerms installato (se disponibile).
- [ ] Stato finale: `debug=false`, 11/11 moduli, stato utente pulito, nessun ERROR/Exception della mod.


## Checklist modulo spawn e suggerimenti permessi (0.23.0, NeoForge + Fabric)

- [x] Migrazione `serverwelcome-modules.toml`: `spawn` aggiunto con `true`, 14/14 moduli attivi (NeoForge + Fabric).
- [x] `serverwelcome-spawn.toml` creato con `active = false`; `/utils setspawn` in chat salva `active = true`, blocco e rotazione del player e aggiorna `level.dat` (verificato con `save-all flush` e lettura NBT).
- [x] `/utils setspawn` da console senza argomenti → messaggio solo-player; `/utils setspawn Dev` da console → usa la posizione di Dev (NeoForge/Fabric).
- [x] Spawn al join: teletrasporto al centro del blocco dello spawn su Fabric (login a (200.5, 31.55, 200.5) → Pos `[-123.5, 83.0, -5.5]`, salute 20.0); su NeoForge verificato dall'utente con client reale.
- [x] `/utils module disable spawn` → comando non disponibile (`Incorrect argument`) e niente teletrasporto al join; `/utils module enable spawn` → tutto riattivato.
- [x] `/utils info` → `spawn=on`, 14/14; `/utils module list` → `spawn (Spawn)`; `/utils help` → riga `/utils setspawn`.
- [x] `PermissionAdvisor`: log all'avvio con mod di test (NeoForge `LuckPerms` 25 permessi; Fabric `LuckPerms, FTB Chunks` 29 permessi) e suggerimenti Tab in chat (`/utils group perm add admin luckperms.` / `ftbchunks.`) con i nodi attesi.
- [x] Build 0.23.0: NeoForge (406.125 byte), Fabric (817.974 byte), variante Loader 0.19.2 (817.974 byte, `fabricloader >=0.19.2`).
- [x] Pulizia: server/client chiusi, world spawn ripristinati (NeoForge `(0, 68, 0)`, Fabric `(-96, 66, -48)`), mod di test rimosse, `serverwelcome-spawn.toml` rimosso.
- [ ] (da fare su server reale) Rilevamento plugin Bukkit su ArcLight con un plugin del catalogo installato.

## Checklist ClearLag (0.24.0, NeoForge + Fabric)

- [x] Migrazione `serverwelcome-modules.toml`: `clearlag` aggiunto con `true`, 15/15 moduli attivi (NeoForge + Fabric); `serverwelcome-clearlag.toml` creato con i default e log `ClearLag caricate: pulizia automatica=on, intervallo=300s, avviso=on (10s), messaggio=on, eta' minima=0s, esclusioni=0, mondi=*`.
- [x] `/utils info` → `clearlag=on`, 15/15; `/utils module list` → `clearlag (ClearLag)`; `/utils help` → riga ClearLag; `/utils clearlag status` completo (modulo, pulizia automatica, intervallo, prossima pulizia, avviso, messaggio, età minima, esclusioni, ultima pulizia).
- [x] Script RCON `clearlag-tests.ps1`: 88/88 PASS su NeoForge e 88/88 PASS su Fabric (default, pulizia manuale, esclusioni ID/tag/wildcard con drop residui, errori e limiti, `minage`, `interval`, `warning`/`message` on/off/delay/text, `worlds`, modulo off/on, ricreazione file dopo cancellazione + reload).
- [x] Test TOML a mano (NeoForge): durate stringa, duplicati, `*` prevalente, valori fuori range → default + avviso, TOML malformato → impostazioni precedenti, limite 200 esclusioni, persistenza dopo riavvio.
- [x] Test con client reale: `now` e `status` in chat, avviso e messaggio colorati con `{seconds}`/`{count}`/`{server}`, messaggi sospesi fuori dai mondi gestiti, `off` senza avvisi/pulizie automatiche, `now` con solo messaggio di pulizia (screenshot NeoForge e Fabric).
- [x] Test automatico Fabric con client reale: avviso a 3 s, pulizia automatica (log `rimossi 4 drop in 3 mondi`), esclusione reale `minecraft:diamond` → `rimossi 2 drop ... esclusi 1`.
- [x] Build 0.24.0: NeoForge (447.596 byte, 164 voci), Fabric (859.340 byte, 179 voci), variante Loader 0.19.2 (859.339 byte, `fabricloader >=0.19.2`, compilata e non ritestata a runtime).
- [x] Pulizia: server/client chiusi (porte 25565/25576 libere), forceload rimosso in overworld e nether, `serverwelcome-clearlag.toml` ai default su entrambi i loader, `clearlag = true` in `serverwelcome-modules.toml`.
- [ ] (da fare) Test con più player reali in mondi diversi e verifica della resa con molti drop; variante Fabric Loader 0.19.2 da riavviare a runtime in una prossima verifica.

## Checklist aggiornamento automatico (0.25.0, NeoForge + Fabric)

- [x] `UpdateCore.perform`: check-only (0.23.0 → `CHECK_AVAILABLE` 0.24.0, asset `serverutils-0.24.0-neoforge.jar`), `ALREADY_LATEST` (0.24.0, 0.25.0), confronto versioni, errori rete (`NETWORK_ERROR`), HTTP 404 (`HTTP_ERROR`), pending (`PENDING_EXISTS`), ambiente dev (`DEV_ENV`).
- [x] `validateJar`: jar NeoForge/Fabric 0.24.0 validi; jar Fabric standard rifiutato su Loader 0.19.2 (`>=0.20.1`); versione errata rifiutata; piattaforma errata rifiutata.
- [x] Download reale da GitHub v0.24.0: `serverutils-0.24.0-fabric.jar` (859.340 byte, SHA-256 `ba1ac7f0...`), `serverutils-0.24.0-fabric-loader0.19.2.jar` (859.339 byte, SHA-256 `3a2a6620...`), `serverutils-0.24.0-neoforge.jar` (447.596 byte, SHA-256 `c494e6bf...`); dimensione/digest verificati.
- [x] Installazione diretta (Fabric standard e variante 0.19.2): nuovo jar con nome canonico, vecchio rimosso, nessun backup/temp/staging residuo.
- [x] Jar bloccato su Windows (`JarFile` aperto): `UPDATED_PENDING` con marcatore + script; dopo l'uscita del processo il jar è stato sostituito da `apply-update.ps1` (447.596 byte, `version="0.24.0"`), backup/marcatore rimossi, `update.log` con `Aggiornamento applicato`.
- [x] `cleanupOnStart`: marcatore pending > versione corrente → avviso + marcatore rimosso + file pronto mantenuto; backup `.jar.old` e `.tmp` rimossi; pending <= corrente ripulito.
- [x] Server dev NeoForge 0.25.0 + RCON: `/utils info` v0.25.0 15/15, `/utils help` con `/utils update [check]`, `/utils update check` e `/utils update` → già aggiornato (0.25.0 vs 0.24.0), log `Aggiornamento: ...`, `cleanupOnStart` senza errori.
- [x] Server dev Fabric 0.25.0 + RCON: stessi risultati con `Fabric 0.20.1`.
- [x] Build 0.25.0: NeoForge 481.566 byte (175 voci, 70 sorgenti), Fabric 893.544 byte (190 voci, 76 sorgenti), variante Loader 0.19.2 893.543 byte (`fabricloader >=0.19.2`).
- [x] Pulizia: server chiusi, porte 25565/25576 libere, nessuna modifica alle config.
- [x] Harness `UpdateCore`: 24/24 PASS.
- [x] Verifica post-release v0.25.0 (5/5 PASS): `checkOnly` 0.24.0 → 0.25.0 per asset Fabric standard e variante 0.19.2; 0.25.0 → già aggiornato; download e installazione diretta dei jar pubblicati NeoForge 0.25.0 (481.566 byte, SHA-256 `e34e9805...`) e Fabric 0.25.0 (893.544 byte, SHA-256 `19263fae...`) con digest API verificato.
- [ ] (da fare) Test end-to-end su server di produzione reale: `/utils update` da 0.25.0 a una release successiva con riavvio del server (in dev la mod è caricata dalle classi → `DEV_ENV`) e variante Fabric Loader 0.19.2 a runtime.

## Checklist modulo Login (0.25.1, NeoForge + Fabric)

- [x] Migrazione `serverwelcome-modules.toml`: `login` aggiunto con `true`, 16/16 moduli attivi; creati `serverwelcome-login.toml` e `serverwelcome-login-accounts.toml`; log `Login caricate: password 8-64 caratteri, tentativi=5, blocco=60s, timeout=120s, account=0 (premium=0)`.
- [x] `/utils info` → `login=on (16/16 attivi)`; `/utils help` → riga `/utils login settings|timeout <durata>|lockout <durata>|status|reset|unpremium <player>`.
- [x] Join bloccato su NeoForge e Fabric (client reali): posizione invariata dopo W tenuto premuto, chat e `/utils info` annullati con promemoria, drop non raccolti, invulnerabilità.
- [x] `/register`: errori password corta/mismatch; registrazione ok con hash PBKDF2 salato (210.000 iterazioni) e `lastLogin`; `/changepassword` ok; login errato (`Tentativi rimasti: N`) e corretto dopo riavvio client.
- [x] Timer: `/utils login settings`, `timeout 5m`→300s, `timeout 2m30s`→150s, `timeout 5s` rifiutato (10..3600), `lockout 2m`→120s, `lockout 0` rifiutato (1..86400), file aggiornato; timeout 10s → kick dopo 10 s; lockout 15s → 5 tentativi, kick, join rifiutato durante blocco, ripresa dopo scadenza; default 120s/60s ripristinati.
- [x] `/premium` e `/premium confirm` su NeoForge e Fabric: flag `premium=true`, kick; reconnect con client offline/cracked rifiutato (`Invalid session`, nessun join); `/utils login unpremium` → `premium=false` e login con password ok.
- [x] Admin: `status` online/offline (corretto NPE `orElse`→`orElseGet`), `reset` online (kick) e offline, `unpremium` già non premium, `notFound`.
- [x] Modulo off/on: `disable` sblocca subito i player online (15/16, `login=off`, comandi/help nascosti); `enable` ri-blocca i player online e chiede login/registrazione (16/16).
- [x] Config: valori fuori range → 4 avvisi + fallback; file malformato → impostazioni/account precedenti mantenuti; file eliminato + reload → default ricreati.
- [x] Build 0.25.1: NeoForge 527.373 byte (189 voci, 78 sorgenti), Fabric 939.167 byte (204 voci, 84 sorgenti), variante Loader 0.19.2 939.167 byte (`fabricloader >=0.19.2`); file condivisi identici tra i loader.
- [x] Pulizia: server/client chiusi, porte 25565/25576 libere, config Login ai default, file account dei test rimosso, `login = true`.
- [x] Verifica post-release v0.25.1 (5/5 PASS): `checkOnly` 0.25.0 → 0.25.1 per asset Fabric standard e variante 0.19.2; 0.25.1 già aggiornato; download e installazione diretta dei jar pubblicati NeoForge 0.25.1 (527.373 byte, SHA-256 `e8d1825d...`) e Fabric 0.25.1 (939.167 byte, SHA-256 `3707d9e7...`) con digest API verificati.
- [x] Variante Fabric Loader 0.19.2 testata a runtime (dopo la release, 30/12/2026) su server dedicato reale Fabric Loader 0.19.2 + Fabric API 0.141.7+1.21.11 e client reale: avvio `Loading Minecraft 1.21.11 with Fabric Loader 0.19.2`/`serverwelcome 0.25.1`, 16/16 moduli, nessun errore mixin/mod, `/utils info` `Fabric 0.19.2`; join e movimento bloccati (W non muove, poi sì dopo login), chat/`/utils login` annullati con promemoria; `/register` errori + registrazione, chat reale, `/changepassword`, riavvio → `/login` errato (`Attempts left: 4`) e corretto; `/premium confirm` → `premium=true` + kick, reconnect cracked rifiutato (`Failed to log in: Invalid session`), `unpremium` → login ok; `settings|timeout 2m|timeout 3s rifiutato|lockout 90s` e default; `timeout 10s` → kick; `lockout 60s` → kick, join rifiutato durante il blocco (`try again in 41 seconds.`), ripresa dopo scadenza; modulo off (`login=off`, 15/16, `Incorrect argument for command`) e on (ri-blocco online + login); `reset` → kick e `registrato=no`, `/register Password789 Password789` da chat reale; `/utils update check` → già aggiornato 0.25.1; server/client chiusi, porte libere, directory di test rimossa (dettagli `VERIFICHE_TECNICHE.md` §38.6).
- [ ] (da fare su server reale) Verifica Mojang riuscita con un account premium reale (auto-login senza password e skin mantenuta).

## Checklist modulo Custom Heads (0.26.0, NeoForge + Fabric)

- [x] Migrazione `serverwelcome-modules.toml`: `customheads = true` con avviso, 17/17 moduli attivi; creato `serverwelcome-customheads.toml` con 5 categorie predefinite e `heads = []`; log `Custom Heads caricate: 0 teste in 5 categorie (decorations, objects, animals, food, symbols)`; `PermissionNode` 25 (`serverwelcome.customheads.use`).
- [x] `/utils info` → `customheads=on (0 teste)`, `17/17 attivi`, `/customheads` in elenco comandi; `/utils help` con riga pubblica `/customheads [categoria]` e riga admin `/utils heads ...`.
- [x] Comandi admin: `list`, `info`, `add` (Base64/URL/hash normalizzati in Base64 canonico), `remove`, `rename` (colori `&`/`§`), `settexture`, `setcategory`, `give`, `reload`; `category list|add|rename|seticon|remove|move`; errori id/nome/texture/icona non validi, duplicati, categoria inesistente/non vuota/ultima, limite 9 categorie.
- [x] Menu `/customheads` su client reale NeoForge e Fabric: schede categoria (icona, nome, glint), teste centrate 28 per pagina, barriera per categoria vuota, frecce pagina 45/53, libro info 49; click su scheda/testa/freccia gestiti lato server, nessun oggetto asportabile.
- [x] Consegna: click su una testa → `minecraft:player_head` in inventario con `minecraft:profile` (proprietà `textures` = Base64 canonico) e `minecraft:custom_name` colorato; testo e texture renderizzati sul client; testa piazzata conserva texture e nome; 2 click sulla stessa testa → stack.
- [x] **Ogni testa ha nome e texture corretti**: 8 teste distinte (4 texture Notch/jeb_/Dinnerbone/Herobrine, nomi colorati) → NBT `custom_name` (testo+colore), `profile.name` e `profile.properties[textures].value` identici ai dati di ciascuna testa (8/8 PASS); 4 teste nella categoria `Oggetti` con texture distinte e tooltip `Baule Verde`/`Baule Viola`/`Baule Giallo`/`Baule Rosso` abbinati correttamente; `rename` e `settexture` verificati via NBT (2/2 PASS); teste con stessa texture ma nomi diversi non si impilano; nomi di soli codici colore rifiutati e fallback all'id in caricamento con avviso.
- [x] Paginazione: 30 teste in `objects` → pagina 1 (28) + freccia successiva, pagina 2 (2) + freccia precedente; click su pagina 2 → `extra29`; ritorno a pagina 1.
- [x] Permessi: `/customheads` senza nodo/OP → messaggio di diniego; con `/utils group perm add <gruppo> serverwelcome.customheads.use` → menu aperto; `/utils heads ...` sotto permesso admin + modulo attivo.
- [x] Modulo off/on: `disable` con menu aperto → menu chiuso, `customheads=off`, comando rimosso; `enable` → comando e menu di nuovo disponibili, catalogo intatto.
- [x] File e reload: `/utils reload` con `heads=N teste in M categorie`; `/utils heads reload`; file malformato → catalogo precedente mantenuto; file con 5 anomalie → 5 avvisi e fallback (icona, categoria, nome, texture/duplicati).
- [x] Variante Fabric Loader 0.19.2 (server dedicato reale + client reale): 17/17 moduli, menu `/customheads`, click scheda/testa → `player_head` con texture Notch in inventario, `give`, modulo off/on, reload; nessun errore mixin/mod.
- [x] Build 0.26.0: NeoForge 581.852 byte (204 voci), Fabric 993.898 byte (219 voci), variante Loader 0.19.2 993.896 byte (219 voci); file condivisi identici tra i loader.
- [x] Pulizia: server/client chiusi, porte 25565/25576 libere, config di `run/` e `fabric/run/` ripristinate dal backup, directory di test 0.19.2 rimossa.
- [x] Verifica post-release v0.26.0 (6/6 PASS): `checkOnly` 0.25.1 → 0.26.0 per asset Fabric standard e variante 0.19.2; 0.26.0 già aggiornato; download e installazione diretta dei jar pubblicati NeoForge 0.26.0 (581.852 byte, SHA-256 `dff3a07f...`), Fabric 0.26.0 (993.898 byte, SHA-256 `2eca3e9c...`) e variante 0.19.2 (993.896 byte, SHA-256 `4a474783...`, `fabricloader >=0.19.2`) con digest API verificati; release `v0.26.0` con 3 asset e GitHub Pages aggiornato.
- [ ] (da fare) Test con più player contemporaneamente su menu/categorie/pagine diverse e prova su un server reale con il catalogo/le texture scelti dall'owner.

## Checklist catalogo predefinito Custom Heads (0.26.1, NeoForge + Fabric)

- [x] Creazione default: `serverwelcome-customheads.toml` con `catalogVersion = 2`, 5 categorie e 28 `[[heads]]`; log `Custom Heads caricate: 28 teste in 5 categorie (decorations, objects, animals, food, symbols)` su NeoForge, Fabric 1.21.11 e variante Loader 0.19.2.
- [x] Migrazione file 0.26.0 (senza `catalogVersion`, 5 categorie predefinite, `heads = []`): all'avvio e con `/utils heads reload` → log `Custom Heads: aggiunto il catalogo predefinito di 28 teste (migrazione file 0.26.0)`, 28 teste, file riscritto canonico con `catalogVersion` in testa; nessuna migrazione per un file 0.26.1 con `catalogVersion = 2` e `heads = []` (resta a 0 teste).
- [x] Verifica semantica texture↔nome: 28 teste predefinite verificate a schermo sul client reale nelle 5 categorie (Decorazioni: lanterna, vaso di fiori, falò, candela, lampada; Oggetti: baule, botte, libro, orologio, chiave; Animali: gatto, cane, panda, ape, pinguino; Cibo: mela, torta, ciambella, gelato, carota, anguria, pizza, biscotto; Simboli: stella, cuore, diamante, corona, faccina felice) su NeoForge, Fabric 1.21.11 e variante 0.19.2; tooltip e click su `Carota` (`Category: Cibo`) verificati.
- [x] Verifica NBT per-testa: `clear Dev` + `/utils heads give Dev <id>` per tutte le 28 teste + lettura di ogni slot → `minecraft:player_head`, `custom_name` (testo+colore), `profile.name`, `properties[textures].value` identico al Base64 atteso: **28/28 PASS** su NeoForge, Fabric 1.21.11 e variante 0.19.2.
- [x] Build 0.26.1: NeoForge 586.342 byte (SHA-256 `0227f18f...`), Fabric 998.443 byte (SHA-256 `5d098485...`, `fabricloader >=0.20.1`), variante 0.19.2 998.443 byte (SHA-256 `8d16b003...`, `fabricloader >=0.19.2`); `CustomHeadsDefaults` presente su entrambi; file condivisi identici tra i loader salvo `CustomHeadsManager.ensurePath()`.
- [x] Pulizia: server/client chiusi, porte 25565/25576 libere, config di `run/` e `fabric/run/` ripristinate dal backup, directory del server 0.19.2 rimossa.
- [x] Verifica post-release v0.26.1 (6/6 PASS): `checkOnly` 0.26.0 → 0.26.1 per gli asset Fabric standard e variante 0.19.2; 0.26.1 già aggiornato; download e installazione diretta dei jar pubblicati NeoForge 0.26.1 (586.342 byte, SHA-256 `0227f18f...`), Fabric 0.26.1 (998.443 byte, SHA-256 `5d098485...`) e variante 0.19.2 (998.443 byte, SHA-256 `8d16b003...`, `fabricloader >=0.19.2`) con digest API verificati; release `v0.26.1` con 3 asset, `releases/latest` = v0.26.1 e GitHub Pages aggiornato a 0.26.1.

### 24. Avviso automatico di nuova versione (0.27.0)

- **Chiamata di rete non richiesta all'avvio**: `UpdateNotifier` contatta `api.github.com` una sola volta per avvio, al primo join di un admin, in un thread daemon. **Mitigazione**: nessuna chiamata se nessun admin entra, nessun dato del server inviato (solo user-agent del client HTTP di `UpdateCore`), timeout di 8/30 s, errori ignorati (nessun messaggio, nessun crash); il comando manuale `/utils update check` resta disponibile. **Rischio residuo**: in ambienti senza rete il thread termina con timeout senza bloccare il join.
- **Messaggio in inglese anche per client italiani**: scelta esplicita (requisito); chiave `update.admin.available` con testo inglese in entrambi i valori. **Mitigazione**: il messaggio è inviato solo a chi ha `canAdmin` (gruppo interno, OP o PermissionAPI) e solo quando `status == CHECK_AVAILABLE`.
- **Sicurezza del chiamante al join**: `resolveCaller` accetta l'entità del source solo se `entity.commandSource() == original` per identità; `/execute as <altro>` continua a risolvere il chiamante reale tramite la lista player. **Test**: admin deoppato con gruppo `admin` vede tutti i comandi dopo il join; le altre verifiche anti-spoof restano quelle della 0.18.0.
- **Spawn di login e movimento**: il blocco del movimento è lato server (pacchetti con posizione annullati e posizione riallineata al tick) ma il client può mostrare brevi oscillazioni visive se insiste; la rotazione resta libera per scelta. La posizione di ritorno è salvata in `PlayerPersisted` (`serverwelcome:login_return`): con `spawn` del server attivo la posizione ripristinata è quella del join dopo `SpawnManager`, non quella precedente al join. Se il teletrasporto allo spawn di login fallisce il player resta nel punto di join e viene solo bloccato.

## Checklist 0.27.0 (NeoForge + Fabric)

- [x] Fix albero comandi admin: `Dev` deoppato + gruppo `admin` → suggerimenti `/utils ` completi dopo il join (NeoForge e Fabric); `/utils reload` eseguito da admin non OP.
- [x] `/kit` apre il negozio sulla scheda Kit; schede con teste `chest`/`heart`/`star` (fallback predefiniti), click Case/TPA, icone presenti con modulo `customheads` spento; help aggiornato.
- [x] Login spawn NeoForge: A=`(-19.5,81,25.5)`, B=`(-9.5,81,25.5)`; join in A, blocco movimento (W 1,8 s → posizione invariata, rotazione libera), login → B; logout non autenticato → posizione B salvata e ricaricata al join; stop/riavvio con player bloccato → posizione B ripristinata; `/utils module disable login` → ritorno immediato in B.
- [x] Login spawn Fabric 1.21.11: A=`(-122.5,91,-8.5)` → login → B=`(-112.5,91,-8.5)`.
- [x] `/utils update check` → `ALREADY_LATEST` 0.26.1; `UpdateNotifier` controllo asincrono una sola volta per avvio (NeoForge e Fabric), nessun messaggio se aggiornato.
- [x] Variante Fabric Loader 0.19.2: build + avvio server dedicato (`Loading ... Fabric Loader 0.19.2`, `serverwelcome 0.27.0`, 17/17 moduli) + join/richiesta registrazione.
- [x] Build 0.27.0: NeoForge 599.261 byte (SHA-256 `7430f26dd9a7...`), Fabric 1.011.009 byte (SHA-256 `084a5f2f3243...`), variante 0.19.2 1.011.008 byte (SHA-256 `405b7a64c456...`).
- [x] Documentazione e sito aggiornati a 0.27.0 (refuso "abbiate" → "abbinate" corretto).
- [x] Verifica post-release v0.27.0 (6/6 PASS): `checkOnly` 0.26.1 → 0.27.0 per gli asset Fabric standard e variante 0.19.2; 0.27.0 già aggiornato; download e installazione diretta dei jar pubblicati NeoForge 0.27.0 (599.261 byte, SHA-256 `7430f26d...`), Fabric 0.27.0 (1.011.009 byte, SHA-256 `084a5f2f...`) e variante 0.19.2 (1.011.008 byte, SHA-256 `405b7a64...`, `fabricloader >=0.19.2`) con digest API verificati; release `v0.27.0` (id `506477343`) con 3 asset, `releases/latest` = v0.27.0 e GitHub Pages aggiornato a 0.27.0.

### 25. Personalizzazione dei kit (icona, nome, descrizione) e riscatto automatico al primo join (0.28.0)

- **Descrizione e nome come testo formattato**: `description` e `displayName` sono testo con colori legacy (`&`/`§`, anche `TextParser.parseLegacy` nel tooltip del negozio); nessun componente cliccabile/eseguibile, solo formattazione. **Mitigazione**: limite 256 caratteri troncato in lettura e rifiutato dai comandi; il testo viene renderizzato lato server nel `Component` della lore. **Rischio residuo**: testi molto lunghi su più righe possono allungare il tooltip.
- **Icona come oggetto SNBT**: `icon` viene decodificata con lo stesso `ItemStack.CODEC` registrato di `items` (validazione di item/componenti), forzata a quantità 1 (`copyWithCount(1)`) e salvata come copia. **Mitigazione**: SNBT non valido o non stringa ignorato con avviso e fallback al primo oggetto del kit; `/utils kit icon` richiede mano non vuota ed è solo player (da console messaggio dedicato); i componenti/NBT sono preservati ma l'oggetto non viene mai consegnato dal negozio (solo icona). **Rischio residuo**: un'icona con componenti pesanti (es. testa con profilo o libro con contenuto) aumenta la dimensione di `serverwelcome-kits.toml`, come già accade per gli oggetti in `items`.
- **Compatibilità file**: i campi `description` e `icon` sono opzionali e scritti solo se non vuoti dopo `displayName`; i file 0.27.0 restano validi senza migrazione e i kit esistenti non cambiano aspetto. Un'eventuale modifica manuale del TOML con tipi errati produce avvisi in log senza impedire il caricamento degli altri campi.
- **Permessi**: i nuovi comandi sono sotto lo stesso `adminGate(ModuleId.KITS)`/`canAdmin` degli altri comandi kit; nessuna nuova superficie di accesso. Tutti gli aggiornamenti esistenti (`replace`, `displayname`, `set`, `cooldown`) preservano descrizione e icona.
- **Riscatto automatico al primo join e cooldown**: il riscatto automatico è trattato come un riscatto normale (oggetti, sblocco `permanent`, `markCooldown`, suono) e non come un semplice `give`; il cooldown impedisce di ripremere il kit fino alla scadenza. **Mitigazione**: `markFirstJoinHandled` viene salvato prima di consegnare gli oggetti (anti-dupe, anche in caso di eccezione a metà); il flag dedicato `serverwelcome:kit_first_join` è separato da `serverwelcome:initialized`; `alreadyInitialized` viene catturato prima della fase permessi; i player già inizializzati non ricevono riscatti retroattivi e abilitare `firstJoin` dopo il primo join non riscatta nulla. **Rischio residuo**: un kit `firstJoin=true` con cooldown 0 può essere riscattato/acquistato subito dopo il primo join (comportamento coerente con il cooldown del kit); più kit `firstJoin=true` vengono tutti riscattati al primo join; il riscatto automatico non addebita prezzi (scelta esplicita dell'owner).
- **Persistenza e fallback TOML di `firstJoin`**: campo opzionale booleano (default `false`, non booleano → avviso + `false`), sempre riscritto dopo `cooldownSeconds`; i file 0.27.0 restano validi con `firstJoin=false`. Se il modulo `kits` è disattivato al primo join il flag non viene marcato e la fase viene saltata (coerente con gli altri moduli).
- **Build condivisa**: `Kit`, `KitsConfig`, `KitCommands`, `ShopCatalog`, `JoinPipeline` identici tra NeoForge e Fabric; `KitManager` e `Messages` differiscono solo per le differenze di loader note.

## Checklist 0.28.0 (NeoForge + Fabric)

- [x] NeoForge console: `utils kit icon starter` → solo-player; `description` set/clear/clear/kit inesistente; `icon clear`/inesistente/clear; 257 caratteri rifiutati con massimo 256, 256 accettati; `utils help` con `description|icon`; header TOML aggiornato.
- [x] NeoForge player `Dev`: `give minecraft:nether_star` + `/utils kit icon starter` → `icon = "{count:1,id:\"minecraft:nether_star\"}"`; `/utils kit description starter &6Un kit &7per iniziare davvero`; `/utils kit displayname starter &6Starter Kit`; `/kit` mostra icona nether star, titolo colorato, descrizione in lore e riga vuota.
- [x] NeoForge casi limite: mano vuota → errore dedicato; `diamond_sword` incantata → componenti/glint preservati; persistenza dopo riavvio; virgolette nella descrizione; `cooldown`/`set` preservano descrizione e icona; `icon clear` → primo oggetto (`item_frame`); descrizione multilinea `\n` con colori; `execute as Dev run utils kit create k28test` (2 oggetti) e `delete` ok; ripristinato `starter` (`displayName = "Capppella"`, descrizione/icona rimosse).
- [x] Fabric 1.21.11 (server dev + client reale): `/utils kit icon starter` con testa custom `player_head` "Lanterna" → `custom_name`/`profile` preservati; descrizione e displayname colorati; `/kit` con icona testa, titolo, descrizione e riga vuota; messaggi in inglese; `icon clear` → `item_frame`; `create f28test` (29 oggetti) e `delete`; `starter` ripristinato.
- [x] NeoForge riscatto automatico al primo join: player già inizializzato senza flag → nessun riscatto e flag marcato; playerdata azzerato con `starter`/`vip`/`boom` `firstJoin=true` (cooldown 60/60/0 s) e `succhia` `false` → chat EN `You automatically claimed the kit ... on your first join.` + cooldown 60 s solo per i kit con cooldown, log IT `ha riscattato automaticamente...`, `VIP Kit` `unlocked`, `boom` `single purchase`; `claim starter`/`claim vip` immediati bloccati (`Wait 45/42 more seconds...`), dopo 60 s `claim starter` riesce e il successivo è bloccato (`Wait 57 more seconds...`); tooltip `/kit` con `Automatic claim on first join` e `Available in: 53 s`; `/utils kit list` con `[riscatto automatico al primo join]`; `firstjoin boom off/on` in IT; `cooldown` preserva `firstJoin`; TOML con `firstJoin` dopo `cooldownSeconds`; `boom` abilitato dopo il primo join + riavvio → rejoin senza riscatti né duplicati.
- [x] Fabric 1.21.11 riscatto automatico al primo join: playerdata azzerato con `starter`/`vip` `firstJoin=true` cooldown 60 s e `boom`/`succhia` `false` → chat EN di riscatto automatico + cooldown, nessun kit per `boom`/`succhia`, `VIP Kit` `unlocked`; `claim starter`/`claim vip` immediati bloccati (`Wait 14/11 more seconds...`), dopo 60 s `claim starter` riesce e il successivo è bloccato (`Wait 57 more seconds...`); RCON `utils kit list` con tag, `firstjoin` in IT, TOML aggiornato; `boom` abilitato dopo il primo join + riavvio → rejoin senza riscatti; config e playerdata ripristinati.
- [x] Variante Fabric Loader 0.19.2: build avviata su server dedicato reale (`Loading Minecraft 1.21.11 with Fabric Loader 0.19.2`, `serverwelcome 0.28.0`, 17/17 moduli, `Done`); RCON: `utils kit list` con tag `[riscatto automatico al primo join]`, `utils kit firstjoin starter off/on`, `utils kit cooldown vip 30s` preserva `firstJoin = true`, `utils kit firstjoin <33 caratteri> on` → `ID kit non valido`, `utils help` → `Server Utils v0.28.0` con `firstjoin`, `utils kit icon starter`/`description` testati nella stessa release; nessun errore mixin/mod; mods e config ripristinate.
- [x] Build 0.28.0: NeoForge 605.820 byte (SHA-256 `3a1fe033...`), Fabric 1.017.594 byte (SHA-256 `77e55878...`), variante 0.19.2 1.017.592 byte (SHA-256 `1e935d1c...`).
- [x] Documentazione e sito aggiornati a 0.28.0 (kit personalizzabili + riscatto automatico al primo join).
- [x] Verifica post-release v0.28.0 (6/6 PASS): `PostRelease280` con `UpdateCore` e API GitHub reale dopo l'aggiornamento della release `v0.28.0` (id `506527167`): `checkOnly` 0.27.0 → 0.28.0 per gli asset Fabric standard e variante 0.19.2; 0.28.0 già aggiornato; download e installazione diretta dei jar pubblicati NeoForge 0.28.0 (605.820 byte, SHA-256 `3a1fe033...`), Fabric 0.28.0 (1.017.594 byte, SHA-256 `77e55878...`) e variante 0.19.2 (1.017.592 byte, SHA-256 `1e935d1c...`, `fabricloader >=0.19.2`) con digest API verificati e vecchi jar rimossi; `releases/latest` = `v0.28.0` con 3 asset, tag sul commit `30a27f7`, e GitHub Pages aggiornato a 0.28.0 (tutte le pagine verificate senza riferimenti ai jar precedenti).

