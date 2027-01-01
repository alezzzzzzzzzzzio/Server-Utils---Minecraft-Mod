# Configurazione e Comandi

## File di configurazione

Le opzioni sono divise in undici file nella cartella `config/` (nome storico `serverwelcome-*`, invariato anche dopo il rebranding in Server Utils):

- **`config/serverwelcome-common.toml`** (file principale, gestito da NeoForge `ModConfigSpec` di tipo `COMMON`; su Fabric da `TomlConfigSpec`). Contiene `[welcome]`, `[prefix]`, `[perms]` (solo `enabled`, `defaultGroup`, `firstJoinOnly`), `[interaction]`, `[economy]`, `[teleportation]` (con `[teleportation.homes]`, `[teleportation.warps]`, `[teleportation.tpa]`), `[player]`, `[broadcast]`, `[sounds]`, `[integration]`. Viene creato con i valori predefiniti al primo avvio e ricaricato automaticamente quando il file cambia.
- **`config/serverwelcome-groups.toml`** (gruppi interni, letto/scritto con NightConfig). Contiene gli array di tabelle `[[perms.groups]]`. File separato perché `ModConfigSpec` non supporta gli array di tabelle: il file viene creato con i gruppi predefiniti (`member`, `vip`) al primo avvio.
- **`config/serverwelcome-kits.toml`** (kit, letto/scritto con NightConfig). Contiene gli array di tabelle `[[kits]]` con `id`, `displayName`, `type`, `price`, `cooldownSeconds` (0.20.0; 0 = nessun cooldown) e gli oggetti in SNBT; dalla 0.28.0 anche i campi opzionali `description` (testo del negozio, max 256 caratteri), `icon` (oggetto icona in SNBT) e `firstJoin` (boolean, default `false`: riscatto automatico al primo join); viene creato vuoto (`kits = []`) al primo avvio e si gestisce da comando (vedi sezione Kit). I file senza `cooldownSeconds`, `description`, `icon` o `firstJoin` restano validi (rispettivamente 0, nessuna descrizione, primo oggetto del kit, nessun riscatto automatico al primo join).
- **`config/serverwelcome-modules.toml`** (stati on/off dei moduli, letto/scritto con NightConfig). Contiene la tabella `[modules]` con una chiave booleana per ogni modulo (`welcome`, `prefix`, `perms`, `interaction`, `economy`, `kits`, `teleportation`, `homes`, `warps`, `tpa`, `player`, `broadcast`, `shortcommands`, `spawn`, `clearlag`, `login`, `customheads`); viene creato con tutti i moduli attivi al primo avvio e si gestisce da comando (vedi sezione Moduli).
- **`config/serverwelcome-warps.toml`** (warp globali, letto/scritto con NightConfig). Contiene gli array di tabelle `[[warps]]` (`name`, `world`, `x`, `y`, `z`, `yaw`, `pitch`, `price`); viene creato vuoto (`warps = []`) al primo avvio e si gestisce da comando (vedi sezione Warp).
- **`config/serverwelcome-broadcasts.toml`** (messaggi automatici, 0.16.0; per-broadcast 0.19.0; letto/scritto con NightConfig, stesso formato su NeoForge e Fabric). Contiene `worlds` (globale) e le tabelle `[[broadcasts]]` con `text`, `intervalSeconds` (secondi oppure, dalla 0.21.0, durata breve `"15m"`/`"1d"`), `soundEnabled`, `soundId`, `soundVolume`, `soundPitch` per ogni broadcast; viene creato con 2 broadcast predefiniti (300 s, suono ding attivo) e `["*"]` al primo avvio, si gestisce da comando (vedi sezione Messaggi automatici) e migra automaticamente i file 0.16-0.18.
- **`config/serverwelcome-spawn.toml`** (spawn del server, 0.23.0; letto/scritto con NightConfig, stesso formato su NeoForge e Fabric). Contiene `active` (`true` dopo il primo `/utils setspawn`), `world` (dimensione, es. `"minecraft:overworld"`), `x`, `y`, `z` (blocco intero) e `yaw`, `pitch` (rotazione); viene creato con `active = false` al primo avvio e aggiornato da `/utils setspawn [player]` (vedi sezione Spawn).
- **`config/serverwelcome-clearlag.toml`** (ClearLag, 0.24.0; letto/scritto con NightConfig, stesso formato su NeoForge e Fabric). Contiene `enabled`, `intervalSeconds`, `warningEnabled`, `warningSeconds`, `warningText`, `cleanupMessageEnabled`, `cleanupMessageText`, `minAgeSeconds`, `excludedItems` e `worlds`; viene creato con i valori predefiniti al primo avvio, si modifica da `/utils clearlag ...` (riscritto in formato canonico) oppure a mano + `/utils reload` (vedi sezione ClearLag).
- **`config/serverwelcome-login.toml`** (Login, 0.25.1; letto/scritto con NightConfig, stesso formato su NeoForge e Fabric). Contiene `minPasswordLength`, `maxPasswordLength`, `maxLoginAttempts`, `lockoutSeconds` e `loginTimeoutSeconds` (timer di autenticazione); creato con i default al primo avvio, modificabile a mano + `/utils reload` oppure da `/utils login timeout|lockout <durata>` (riscritto in formato canonico).
- **`config/serverwelcome-login-accounts.toml`** (account Login, 0.25.1; letto/scritto con NightConfig). Contiene le tabelle `[[accounts]]` con `name`, `premium`, `salt`, `hash` (PBKDF2-HMAC-SHA256), `iterations` e `lastLogin`; creato vuoto al primo avvio e gestito dalla mod (`/register`, `/login`, `/changepassword`, `/premium`, `/utils login ...`). Non condividere il file: contiene gli hash delle password (non in chiaro).
- **`config/serverwelcome-customheads.toml`** (Custom Heads, 0.26.0-0.26.1; letto/scritto con NightConfig, stesso formato su NeoForge e Fabric). Contiene `catalogVersion` (`2` dalla 0.26.1), `[[categories]]` (`id`, `name`, `icon` id oggetto Minecraft) e `[[heads]]` (`id`, `name`, `category`, `texture`); creato al primo avvio con 5 categorie predefinite (`decorations` Decorazioni, `objects` Oggetti, `animals` Animali, `food` Cibo, `symbols` Simboli) e, dalla 0.26.1, 28 teste predefinite con texture abbinata al nome (`CustomHeadsDefaults`: Lanterna, Vaso di fiori, Falò, Candela, Lampada / Baule, Botte, Libro, Orologio, Chiave / Gatto, Cane, Panda, Ape, Pinguino / Mela, Torta, Ciambella, Gelato, Carota, Anguria, Pizza, Biscotto / Stella, Cuore, Diamante, Corona, Faccina felice); i file creati dalla 0.26.0 (senza `catalogVersion`, 5 categorie predefinite, `heads = []`) ricevono il catalogo al primo avvio con log `Custom Heads: aggiunto il catalogo predefinito di 28 teste (migrazione file 0.26.0)`. Si gestisce da `/utils heads ...` (riscritto in formato canonico) oppure a mano + `/utils reload`/`/utils heads reload` (vedi sezione Custom Heads).

Tutti i file sono creati automaticamente al primo avvio.

### `config/serverwelcome-common.toml` — esempio completo

```toml
[welcome]
enabled = true
serverName = "Server ArcLight"
title = "Benvenuto su {server}!"
body = "Ciao {player}, buona avventura!"
button = "Continua"
delayTicks = 20
firstJoinOnly = true
fallbackToChat = true

[prefix]
enabled = true
mode = "scoreboard"             # scoreboard | events
format = "§6[{rank}] §f"        # colori legacy § (MiniMessage non nativo)
applyToTabList = true           # solo mode = "events": PlayerEvent.TabListNameFormat
applyToDisplayName = true       # solo mode = "events": PlayerEvent.NameFormat (nome in chat, join, morti)
applyToChat = false             # solo mode = "events": ServerChatEvent (decora il corpo del messaggio, non il nome)
customOverridesEnabled = true

[perms]
enabled = true
defaultGroup = "member"
firstJoinOnly = true

[interaction]
enabled = true
survivalOnly = true
blockAdventure = false
blockedBlocks = ["minecraft:barrel", "#minecraft:beds"]
blockedEntities = ["minecraft:item_frame", "minecraft:glow_item_frame"]
preventBreakingBlockedBlocks = false
preventAttackingBlockedEntities = false
message = "Non puoi interagire con questo."
messageEnglish = "You can't interact with this."
actionBar = true

[economy]
enabled = true
currencySymbol = "$"
startingBalance = 0.0
playtimeRewardIntervalSeconds = 300
playtimeRewardAmount = 10.0
mobKillReward = 2.0
playerKillReward = 25.0
notifyEarnings = true

[integration]
debug = false
```

### `config/serverwelcome-groups.toml` — esempio completo

```toml
[[perms.groups]]
id = "member"
displayName = "Novizio"
type = "primary"
permissions = []

[[perms.groups]]
id = "vip"
displayName = "VIP"
type = "secondary"
permissions = ["serverwelcome.bypass.interaction"]

[[perms.groups]]
id = "admin"
displayName = "Admin"
type = "primary"
permissions = ["serverwelcome.admin"]
```

Dopo una modifica manuale a `serverwelcome-groups.toml` eseguire `/utils reload` (o riavviare il server). I comandi `/utils group ...` riscrivono il file in questo formato standard (header + una tabella `[[perms.groups]]` per gruppo) con backup/ripristino automatico in caso di errore. I file esistenti senza `type` vengono letti come `type = "primary"` (compatibilità).

## Significato delle opzioni

### `[welcome]`

| Chiave | Descrizione |
|---|---|
| `enabled` | Attiva il dialog di benvenuto |
| `serverName` | Valore per `{server}` |
| `title`, `body`, `button` | Testi del dialog (`{player}`, `{server}`); colori legacy `§` oppure `&` |
| `titleEnglish`, `bodyEnglish`, `buttonEnglish` | Varianti in inglese usate se la lingua del client del player è inglese (`en`, `en_us`, ...); vuote = usano `title`/`body`/`button`. Stessi placeholder e colori |
| `delayTicks` | Tick di attesa dopo il join prima di eseguire la sequenza gruppo → prefisso → dialog (`0` = prossimo tick utile) |
| `firstJoinOnly` | `true` = dialog solo al primo ingresso (flag `serverwelcome:welcomed` non `true`); `false` = a ogni join |
| `fallbackToChat` | Se l'apertura del dialog fallisce, invia titolo, corpo e `[pulsante]` in chat (stessi testi/colori) |

Comportamento del dialog (Fase 4):

- Il dialog è un `NoticeDialog` vanilla: titolo, corpo, pulsante di chiusura (`button`), non mette in pausa il gioco e si chiude con ESC o con il pulsante.
- Al join viene inviato dopo `delayTicks` (ultimo passo della pipeline, dopo gruppo e prefisso). Se `firstJoinOnly=true` e il player ha già `serverwelcome:welcomed=true`, non viene inviato; se `firstJoinOnly=false` viene inviato a ogni join. Il flag `serverwelcome:welcomed` viene salvato quando il dialog è consegnato.
- `/utils welcome <player>` invia il dialog manualmente (ignora `welcome.enabled` e `firstJoinOnly`) e marca il flag; è utile per provare i testi senza rientrare.
- Se l'apertura fallisce, l'errore va in console e (con `fallbackToChat=true`) i testi vengono inviati in chat.

### `[prefix]`

| Chiave | Descrizione |
|---|---|
| `enabled` | Attiva il prefisso |
| `mode` | `scoreboard` = team prefix vanilla (tab list + nametag + chat vanilla); `events` = eventi NeoForge granulari (senza nametag) |
| `format` | Formato con `{rank}` (displayName del gruppo) e `{player}`. Colori legacy con `§` (file config) oppure `&` (comodo in chat/comandi) |
| `applyToTabList` | Solo `mode = "events"`: prefisso in tab list (`PlayerEvent.TabListNameFormat`) |
| `applyToDisplayName` | Solo `mode = "events"`: display name lato server (`PlayerEvent.NameFormat`) → nome mittente in chat (`<[Novizio] Steve> ciao`), join, messaggi di morte, comandi; **non** copre il nametag sopra la testa |
| `applyToChat` | Solo `mode = "events"`: `ServerChatEvent` decora il **corpo** del messaggio (`<Steve> [Novizio] ciao`), non il nome. Non attivare insieme a `applyToDisplayName`: il prefisso comparirebbe due volte nella riga di chat |
| `customOverridesEnabled` | Abilita gli override per player via comando: se `false` gli override salvati vengono ignorati (si usa `prefix.format`) e `/utils prefix set` viene rifiutato |
| `addonFormat` | Formato delle etichette dei **gruppi aggiuntivi** (secondari) accodate dopo il prefisso principale (default `"§b[{addon}] §f"`). Placeholder: `{addon}` = `displayName` del gruppo secondario, `{player}`; vuoto = nessuna etichetta aggiuntiva. Colori legacy `§`/`&`. Esempio: Admin principale + VIP secondario → `§6[Admin] §f§b[VIP] §f` |

### `[perms]` (in `serverwelcome-common.toml`) e `[[perms.groups]]` (in `serverwelcome-groups.toml`)

| Chiave | Descrizione |
|---|---|
| `enabled` | Attiva l'assegnazione del gruppo al join |
| `defaultGroup` | Gruppo **principale** assegnato ai nuovi player; deve esistere in `serverwelcome-groups.toml` ed essere `type = "primary"` (altrimenti avviso nel log/reload e nessuna assegnazione) |
| `firstJoinOnly` | `true` = assegna il default solo se `serverwelcome:initialized` non è `true` (vero primo ingresso); `false` = assegna il default a ogni join in cui manca `serverwelcome:group` |
| `groups[].id` | Identificativo gruppo (obbligatorio; gruppi con `id` mancante o duplicato vengono ignorati con avviso) |
| `groups[].displayName` | Gruppo principale: parola mostrata in `{rank}`; gruppo secondario: etichetta inserita in `prefix.addonFormat` (opzionale; se assente o vuoto si usa l'`id`) |
| `groups[].type` | `"primary"` (gruppo principale: dà i comandi/permessi base e `{rank}`) oppure `"secondary"` (gruppo aggiuntivo: si somma al principale aggiungendo permessi ed etichetta di prefisso). Opzionale, default `"primary"` per compatibilità con i file esistenti |
| `groups[].permissions` | Permessi interni / nodi NeoForge del gruppo; voci non stringa vengono ignorate con avviso. Nodi usati dalla mod: `serverwelcome.admin` (comandi `/utils ...`), `serverwelcome.bypass.interaction` (bypass restrizioni interazione), `serverwelcome.warps.admin` (gestione warp), `serverwelcome.warps.use` (uso warp se `defaultAvailable=false`); sono ammessi anche altri nodi personalizzati |

**Gruppi principali e gruppi aggiuntivi (dalla 0.13.0)**

- Ogni player ha **un solo gruppo principale** (`serverwelcome:group`): fornisce i permessi base e la parola `{rank}` del prefisso. È impostato al primo join (`perms.defaultGroup`) o con `/utils group set <player> <gruppo>` (accetta solo gruppi `primary`).
- Un player può avere **più gruppi aggiuntivi** (`serverwelcome:addon_groups`, compound `id → 1b`): si aggiungono con `/utils group add <player> <gruppo>` e si tolgono con `/utils group remove <player> <gruppo>` (solo gruppi `secondary`).
- **Permessi effettivi** = unione dei permessi del gruppo principale e di tutti i gruppi aggiuntivi (`InternalGroups.has` / `effectivePermissions`). Un player con principale `admin` e aggiuntivo `vip` ha quindi sia `serverwelcome.admin` sia `serverwelcome.bypass.interaction` (e i comandi admin restano disponibili).
- **Prefisso**: dopo il prefisso principale (formato `prefix.format`, `{rank}` = displayName del gruppo principale) vengono accodate le etichette dei gruppi aggiuntivi in ordine di config, ciascuna formattata con `prefix.addonFormat` (`{addon}` = displayName del gruppo secondario). Esempio con i default: `[Admin] [VIP] Dev`. Disattivando il modulo `perms` le etichette aggiuntive non vengono mostrate (come già per `{rank}`), mentre i permessi via gruppo restano validi.
- Per i gruppi secondari conviene usare un `displayName` semplice (es. `VIP`, eventualmente con colori) senza parentesi, perché parentesi e colori sono già in `prefix.addonFormat`.
- **Colore della parentesi aperta (0.29.1)**: se il `displayName` del gruppo inizia con codici legacy (es. `&9Helper`, `&2SURVIVOR`, `&l&9Helper`), `prefix/TextParser.hoistLeadingStyle` copia quei codici prima della parentesi aperta del formato (`prefix.format` per `{rank}`, `prefix.addonFormat` per `{addon}`, anche negli override `/utils prefix set` con `{rank}`). Con `format = "§6[{rank}] §f"` e `displayName = "&9Helper"` il prefisso effettivo è `§6§9[&9Helper] §f`: `[Helper]` è tutto blu, parentesi aperta compresa (prima restava oro dal formato). Con `displayName = "Admin"` (nessun codice iniziale) il formato resta `§6[Admin] §f` (oro). Se il placeholder non è preceduto da una parentesi aperta (`[`, `(`, `<`, `{`) o il nome non inizia con codici legacy, il template non cambia.
- **Gestione da comando** (sotto `/utils group ...`, modulo `perms` attivo, permesso admin):
  - `list` — elenco gruppi con tipo, displayName e permessi;
  - `create <id> <primary|secondary> [displayName...]` — crea un gruppo vuoto (id `[a-z0-9_-]{1,32}`, normalizzato minuscolo; displayName default = id);
  - `delete <gruppo>` — elimina un gruppo (rifiuta il gruppo predefinito o un gruppo usato come principale da player online; rimuove il gruppo dagli aggiuntivi dei player online aggiornando il prefisso);
  - `set <player> <gruppo>` — imposta il gruppo principale (solo `primary`);
  - `add <player> <gruppo>` / `remove <player> <gruppo>` — aggiunge/rimuove un gruppo aggiuntivo (solo `secondary`);
  - `type <gruppo> <primary|secondary>` — cambia tipo (non rende secondario il gruppo predefinito né il principale di un player online);
  - `perm add <gruppo> <permesso>` / `perm remove <gruppo> <permesso>` — aggiunge/rimuove un permesso (validazione `[A-Za-z0-9_.:*-]{1,128}`, quindi dalla 0.29.0 accetta anche wildcard `*` come `worldedit.*`, `minecraft.command.*`, `serverwelcome.*`, `*`; suggerimenti Tab con i nodi noti di Server Utils, i permessi dei plugin/mod del catalogo rilevati sul server e, dalla 0.29.0, `minecraft.command.*` e i nodi dei comandi vanilla disponibili — vedi sezioni Suggerimenti permessi e Permessi dei comandi vanilla; aggiorna l'albero comandi dei player online);
  - `displayname <gruppo> <nome...>` — cambia displayName (per un secondario aggiorna l'etichetta del prefisso);
  - `get <player>` — mostra gruppo principale, gruppi aggiuntivi ed elenco dei permessi effettivi.
- I comandi che cambiano permessi o gruppi di un player online reinviano l'albero comandi (`Commands.sendCommands`) così i comandi admin/warp si aggiornano subito.

Permessi: ogni controllo della mod usa il fallback **gruppi interni (principale + aggiuntivi) → OP level 2 → `PermissionAPI`** (con ArcLight può inoltrare a Bukkit). Quindi un player con `serverwelcome.admin` nel proprio gruppo (o in un gruppo aggiuntivo) può usare i comandi anche senza OP; un OP level 2 passa comunque. Dalla 0.29.0 `InternalGroups.has` confronta il permesso esatto oppure un glob con `*` (case-sensitive: `serverwelcome.*` copre i nodi interni, `serverutils.*` i comandi Player Management, `worldedit.*` i nodi WorldEdit, `*` tutto). I permessi dei gruppi sono visibili solo alla mod (per i plugin Bukkit serve il bridge opzionale, Fase 9); i comandi vanilla con requisito di livello (`/gamemode`, `/time`, ...) possono invece essere concessi dal gruppo interno con `minecraft.command.<comando>` (vedi sezione Permessi dei comandi vanilla). Dopo una modifica manuale a `permissions` in `serverwelcome-groups.toml` eseguire `/utils reload`.

Regole di caricamento di `serverwelcome-groups.toml`:

- File assente → creato con i gruppi predefiniti `member` (primary), `vip` (secondary, bypass interazione), `admin` (primary, `serverwelcome.admin`).
- TOML non valido → il file **non** viene sovrascritto; restano attivi i gruppi precedenti (in memoria, o i predefiniti al primo avvio) e l'errore viene mostrato nel log e nella risposta di `/utils reload`.
- Voci non valide (id mancante/duplicato, displayName non stringa, permessi non validi) → la voce viene ignorata e viene registrato un avviso; `type` mancante → `primary`; `type` non valido → avviso e `primary`.
- Lista gruppi vuota → avviso; il prefisso userà il fallback del placeholder `{rank}` descritto sotto.

### Ricarica e validazione

- `serverwelcome-common.toml` è gestito da FML: le modifiche al file vengono rilevate automaticamente (eventi `ModConfigEvent.Loading`/`Reloading`) e i valori sono subito attivi; alla ricarica il prefisso viene riapplicato a tutti i player online (il lavoro viene schedulato sul thread server). Eventuali incoerenze (es. `perms.defaultGroup` inesistente, `prefix.format` vuoto, `prefix.applyToDisplayName` e `applyToChat` entrambi `true` con `mode = "events"`) vengono segnalate come avvisi nel log.
- `serverwelcome-groups.toml` viene riletto da `/utils reload` (che rivalida anche la config principale, aggiorna il flag `integration.debug` e riapplica il prefisso ai player online), oltre che all'avvio del server.

### `[interaction]`

| Chiave | Descrizione |
|---|---|
| `enabled` | Attiva il blocco interazioni |
| `survivalOnly` | `true` (default) = blocca solo i player in survival; creative/spectator esclusi; con `false` blocca tutte le modalità |
| `blockAdventure` | Con `survivalOnly=true`, se `true` include anche la modalità adventure tra quelle bloccate |
| `blockedBlocks` | Blocchi bloccati: ID (`minecraft:barrel`), tag (`#minecraft:beds`) o wildcard (`*_bed` sul path, `minecraft:*_bed` sull'ID completo). Modificabili anche da comando (vedi sotto) |
| `blockedEntities` | Entità bloccate: ID (`minecraft:item_frame`, `minecraft:glow_item_frame`) o wildcard (`*_frame`). Modificabili anche da comando |
| `preventBreakingBlockedBlocks` | Opzionale: impedisce anche di rompere i blocchi bloccati (`BlockEvent.BreakEvent`) |
| `preventAttackingBlockedEntities` | Opzionale: impedisce anche di colpire/rompere gli item frame (`AttackEntityEvent`) |
| `message` | Messaggio mostrato quando l'interazione è negata (colori `§`/`&`; vuoto = nessun messaggio) |
| `messageEnglish` | Variante in inglese del messaggio, usata se la lingua del client del player è inglese (vuoto = usa `message`) |
| `actionBar` | `true` = action bar; `false` = chat |

**Letti**: in 1.21.11 non esiste `minecraft:bed`; usare `#minecraft:beds` (tutti i 16 letti colorati) oppure `*_bed`. Elencare `white_bed`, `red_bed`, … funziona ma è fragile. Il comando `interaction block add minecraft:bed` viene rifiutato (blocco/tag inesistente) e suggerisce di usare `#minecraft:beds`.

**Bypass**: chi ha `serverwelcome.bypass.interaction` (gruppo interno, oppure OP level 2, oppure via `PermissionAPI`) non viene bloccato. Un player OP quindi non subisce le restrizioni: per testarle serve un player non OP e senza il permesso di bypass (es. gruppo `member` o un gruppo `admin` con solo `serverwelcome.admin`).

### Modificare blocchi ed entità bloccati da comando (Fase 5)

Senza aprire i file:

- `/utils interaction list` — mostra flag, blocchi bloccati, entità bloccate e messaggio.
- `/utils interaction block add <valore>` — aggiunge un blocco/tag/wildcard: `minecraft:chest`, `chest` (namespace `minecraft` implicito), `#minecraft:shulker_boxes`, `#minecraft:doors`, `*_bed`. Per ID e tag verifica che esistano davvero nei registri del server (errore per `minecraft:bed`, `#minecraft:tag_inesistente`, ecc.); le wildcard (`*_door`) sono accettate se la sintassi è valida. I duplicati (anche scritti in modo diverso, es. `chest` dopo `minecraft:chest`) vengono segnalati come già presenti.
- `/utils interaction block remove <valore>` — rimuove una voce (confronto normalizzato: `chest` rimuove `minecraft:chest`; errore con la lista attuale se non presente).
- `/utils interaction entity add <valore>` / `entity remove <valore>` — come sopra per le entità (`minecraft:armor_stand`, `minecraft:painting`, `*_frame`, …; i tag `#...` non sono supportati per le entità).
- Ogni modifica viene salvata subito in `config/serverwelcome-common.toml` (il file viene riscritto da FML mantenendo commenti e altre chiavi), attiva immediatamente le nuove regole e viene registrata nel log. Le voci non valide eventualmente presenti nel file vengono ignorate con avviso.
- Esempi: bloccare anche casse e shulker box → `/utils interaction block add minecraft:chest` e `/utils interaction block add #minecraft:shulker_boxes`; togliere i letti → `/utils interaction block remove #minecraft:beds`; bloccare gli armor stand → `/utils interaction entity add minecraft:armor_stand`.

### `[economy]` — soldi (simile a EssentialsX)

| Chiave | Descrizione |
|---|---|
| `enabled` | Attiva l'economia (guadagni automatici e saldo iniziale). Con `false` non si guadagna nulla; il saldo salvato resta visibile con `/balance` |
| `currencySymbol` | Simbolo mostrato prima degli importi (default `$`) |
| `startingBalance` | Saldo iniziale assegnato al primo join (default `0.0`) |
| `playtimeRewardIntervalSeconds` | Ogni quanti secondi accreditare la ricompensa per il tempo giocato (default `300`; `0` = disattivata; max `604800` = 7 giorni; da comando accetta anche `30s`, `15m`, `2h`, `1d`) |
| `playtimeRewardAmount` | Quanto accreditare a ogni player online per ogni intervallo (default `10.0`) |
| `mobKillReward` | Ricompensa per ogni mob ucciso da un player — qualsiasi mob, vanilla o moddato (default `2.0`) |
| `playerKillReward` | Ricompensa per ogni player ucciso da un altro player (default `25.0`) |
| `notifyEarnings` | `true` (default) = al player che guadagna arriva un messaggio privato (solo a lui, nella sua lingua) con il guadagno e il nuovo saldo; `false` = nessun messaggio |

Come funziona:

- Il saldo di ogni player è salvato in `serverwelcome:balance` (dentro `PlayerPersisted`, come gruppo e flag): sopravvive a restart e respawn; arrotondato a 2 decimali, mai sotto 0.
- **Tempo giocato**: ogni `playtimeRewardIntervalSeconds` secondi tutti i player online ricevono `playtimeRewardAmount` (log `Economia: ricompensa gioco di $X accreditata a N player`). Se non c'è nessuno online l'intervallo passa senza accrediti.
- **Kill di mob**: qualsiasi mob ucciso da un player (mischia o proiettili/frecce) dà `mobKillReward`; vale per tutti i mob, anche quelli di mod esterni (il controllo è sulla classe `Mob`). Le entità viventi non-mob (es. armor stand) non danno nulla.
- **Kill di player**: un player ucciso da un altro player dà `playerKillReward` (l'auto-kill no). Le kill senza un player come causa (comandi `/kill`, cadute, fuoco, mob contro mob) non danno nulla.
- **Messaggio privato al giocatore**: quando un player guadagna (tempo giocato, kill di un mob/player, oppure accredito di un admin con `economy give`) riceve un messaggio di chat **solo lui** (nessun broadcast) con importo, motivo e nuovo saldo, nella lingua del suo client: es. `Hai guadagnato +$2.00 per aver ucciso Zombie. Saldo: $12.00.` / `You earned +$2.00 for killing Zombie. Balance: $12.00.`, `Hai guadagnato +$10.00 per il tempo giocato. Saldo: $10.00.` / `You earned +$10.00 for playtime. Balance: $10.00.`, `Hai ricevuto $50.00. Saldo: $50.00.` / `You received $50.00. Balance: $50.00.`. Disattivabile con `economy.notifyEarnings = false`.
- Importi a 0 = ricompensa disattivata per quella voce.

#### Modificare l'economia da comando

- `/balance` (alias `/bal`, `/money`) — mostra il proprio saldo (`Il tuo saldo: $10.00`). `/balance <player>` mostra quello di un altro player (richiede il permesso admin).
- `/utils economy list` — mostra `enabled`, simbolo, saldo iniziale, intervallo e importi correnti.
- `/utils economy interval <durata>` — ogni quanto dare la ricompensa per il tempo giocato (`0`–`604800` secondi, `0` = disattivata; dalla 0.21.0 accetta anche durate brevi: `30s`, `15m`, `2h`, `1d`, `7d`, oppure `1h30m`).
- `/utils economy playreward <importo>` — quanto dare a ogni intervallo di gioco.
- `/utils economy mobreward <importo>` — ricompensa per kill di mob.
- `/utils economy playerreward <importo>` — ricompensa per kill di player.
- `/utils economy give <player> <importo>` / `take` / `set` — gestione manuale del saldo (`take` rifiuta se il saldo non basta).
- Tutte le modifiche vengono salvate subito in `config/serverwelcome-common.toml` (commenti preservati) e applicate immediatamente; `interval`/`playreward` azzerano il contatore dell'intervallo in corso.
- Esempio: `/utils economy interval 2m` (oppure `120`), `/utils economy playreward 5`, `/utils economy mobreward 3`, `/utils economy playerreward 50`.

### Kit (`config/serverwelcome-kits.toml`)

I kit hanno un file dedicato (creato vuoto al primo avvio): ogni kit è una tabella `[[kits]]` con `id`, `displayName`, `type` (`free` | `permanent` | `single`), `price`, `cooldownSeconds` (0..604800, default 0 = nessun cooldown; dalla 0.20.0; dalla 0.21.0 anche come stringa `"30s"`, `"15m"`, `"2h"`, `"1d"`, `"1h 30m"`), `items` (oggetti in formato SNBT, generati da `/utils kit create`) e, dalla 0.28.0, i campi opzionali `description` (testo mostrato nel negozio sotto il nome, max 256 caratteri, colori legacy `&`/`§`, `\n` per andare a capo), `icon` (oggetto mostrato come icona nel negozio, in SNBT come gli elementi di `items`) e `firstJoin` (boolean, default `false`: riscatto automatico al primo join). Si gestiscono da comando; il file viene riscritto a ogni modifica (con `cooldownSeconds` numerico in secondi, `description`/`icon` scritti solo se non vuoti dopo `displayName` e prima di `type`, e `firstJoin = true|false` sempre dopo `cooldownSeconds`).

```toml
# serverwelcome-kits.toml — esempio
[[kits]]
id = "starter"
displayName = "Kit iniziale"
description = "&6Un kit &7per iniziare\ndavvero"   # opzionale (0.28.0)
icon = "{count:1,id:\"minecraft:nether_star\"}"    # opzionale (0.28.0)
type = "free"
price = 0.0
cooldownSeconds = "1h"   # equivalente a 3600 (secondi)
firstJoin = true         # opzionale (0.28.0): riscatto automatico al primo join (default false)
items = [
    "{count:1,id:\"minecraft:diamond_sword\"}",
]
```

**Tipi di kit**

- `free` — gratuito: riscattabile sempre (`/serverkits claim <kit>`, `/serverkits buy <kit>` o click nel negozio), nel rispetto del cooldown.
- `permanent` — sblocco permanente: si paga una volta (prezzo > 0) e resta sbloccato per sempre per quel player (stato salvato in `serverwelcome:kits` nel playerdata); dopo l'acquisto si riscatta quando si vuole senza pagare (nel rispetto del cooldown). Il primo acquisto consegna subito gli oggetti.
- `single` — acquisto singolo: si paga ogni volta (prezzo > 0); ogni acquisto consegna il kit una volta e non resta sbloccato: per riaverlo bisogna riacquistarlo (nel rispetto del cooldown). Non è riscattabile con `claim`.

**Personalizzazione di icona, nome e descrizione nel negozio (0.28.0)**

- La creazione resta quella di sempre: `/utils kit create <id> [nome...]` salva tutti gli oggetti dell'inventario. Dopo la creazione l'admin può cambiare:
  - **nome**: `/utils kit displayname <id> <nome...>` (colori legacy `&`/`§`; è il titolo dell'offerta nel negozio);
  - **descrizione**: `/utils kit description <id> <testo...>` (testo libero, trim, max **256** caratteri, colori legacy `&`/`§`, `\n` per andare a capo) e `/utils kit description <id> clear` per rimuoverla; nel negozio compare **in cima alla lore** sotto il nome, in grigio non corsivo, seguita da una riga vuota prima delle righe informative (tipo, prezzo/stato, cooldown, numero oggetti);
  - **icona**: `/utils kit icon <id>` usa l'oggetto nella **mano principale** di chi esegue il comando (solo player: da console/RCON risponde `Solo un player può cambiare l'icona di un kit (l'oggetto viene preso dalla mano).`; con mano vuota → errore dedicato). L'oggetto viene salvato come copia con quantità 1 in `icon` (SNBT) **preservando componenti, incantesimi, nomi e NBT** (es. spada incantata con glint, testa con profilo); `/utils kit icon <id> clear` rimuove l'icona personalizzata e il negozio torna a usare il primo oggetto del kit.
- Senza icona personalizzata il negozio mostra il primo oggetto del kit (comportamento invariato); senza descrizione la lore resta quella di prima. I comandi esistenti (`replace`, `displayname`, `set`, `cooldown`) preservano descrizione, icona e `firstJoin`. Nel file i campi sono opzionali: i file 0.27.0 restano validi senza migrazione; descrizioni oltre 256 caratteri vengono troncate con avviso in caricamento, `description` non stringa viene ignorata, `icon` non valida o non stringa viene ignorata con fallback al primo oggetto del kit, `firstJoin` non booleano → `false` con avviso.

**Riscatto automatico al primo join (0.28.0)**

- Ogni kit può essere scelto dall'owner con `/utils kit firstjoin <id> on|off` (campo `firstJoin = true` in `serverwelcome-kits.toml`): al **primo join** di un player la mod riscatta automaticamente una sola volta tutti i kit con `firstJoin = true`, come un normale riscatto (oggetti aggiunti all'inventario o fatti cadere se pieno, kit `permanent` marcato come sbloccato, cooldown del kit applicato, suono di riscatto, messaggi IT/EN `Al primo join hai riscattato automaticamente il kit <nome>.` / `You automatically claimed the kit <name> on your first join.` e, se il kit ha cooldown, `Potrai riscattarlo di nuovo tra N secondi.` / `You can claim it again in N seconds.`).
- Dopo il riscatto automatico vale lo stesso **cooldown** del kit: il player non può riprenderlo (riscatto o acquisto) finché il cooldown non è scaduto; i kit `permanent` risultano sbloccati e riscattabili di nuovo dopo il cooldown, i kit `single` restano acquistabili singolarmente dopo il cooldown. Il riscatto automatico non addebita prezzi.
- Il primo join viene riconosciuto tramite `serverwelcome:initialized` (rilevato prima della fase permessi della pipeline) e gestito una sola volta con il flag `serverwelcome:kit_first_join` in `PlayerPersisted` (salvato anche quando non ci sono kit da riscattare, così abilitarne uno in seguito non lo fa riscattare retroattivamente). I player già inizializzati prima dell'aggiornamento non ricevono kit automatici.
- Nel negozio i kit con `firstJoin = true` mostrano nella lore la riga dorata `Riscatto automatico al primo join` / `Automatic claim on first join`; `/utils kit list` aggiunge `[riscatto automatico al primo join]`. La funzione segue il modulo `kits`: se è disattivato al join, il riscatto automatico non viene eseguito.

**Cooldown (0.20.0)**

- Ogni kit può avere un `cooldownSeconds` proprio (0 = nessun cooldown; max 604800 = 7 giorni): è l'attesa tra un riscatto/acquisto riuscito e il successivo dello stesso kit. **Formati durata (0.21.0)**: numero intero di secondi (`3600`) oppure stringa con unità `s` = secondi, `m` = minuti, `h` = ore, `d` = giorni, anche composte (`"30s"`, `"15m"`, `"2h"`, `"1d"`, `"1d 12h"`, `"1h30m"`).
- Il cooldown vale per tutti i tipi di kit (free, permanent, single) e parte dopo ogni consegna riuscita (riscatto o acquisto); `give` admin non applica né imposta cooldown. Se il kit è in cooldown, riscatto e acquisto vengono rifiutati con `Attendi ancora N secondi prima di riscattare il kit <nome>.` / `Wait N more seconds...`, senza addebiti.
- La scadenza è salvata per player in `PlayerPersisted` (`serverwelcome:kit_cooldowns`: id kit → epoch millis), quindi sopravvive a logout, morte/respawn e riavvii del server. I kit con cooldown 0 non scrivono nulla; cambiare `cooldownSeconds` non azzera i timer già attivi (scadono naturalmente).
- `list` (`/serverkits list`, `/utils kit list`) mostra `cooldown: <Xs|nessuno>` e, per il player, anche `(disponibile tra N s)` se attivo; il negozio GUI aggiunge alla lore `Cooldown: N s` e `Disponibile tra: N s`. Nei file esistenti senza `cooldownSeconds` vale 0; valori non interi/fuori range o stringhe durata non valide → 0 con avviso in console.

**Comandi pubblici (nessun permesso; `/kit` non viene usato per evitare conflitti con altri mod)**

| Comando | Descrizione |
|---|---|
| `/serverkits` oppure `/serverkits shop` | Apre il **negozio GUI**: fino a 28 kit con icona (icona personalizzata dalla 0.28.0 se impostata, altrimenti primo oggetto del kit), nome, descrizione (se impostata), prezzo, stato e cooldown; in basso il saldo corrente. Click su un kit = riscatta/acquista (stessa logica di `/serverkits buy`). Nella GUI non si possono prendere o spostare oggetti. |
| `/serverkits list` | Elenca i kit con tipo, prezzo, stato (sbloccato/non sbloccato per i permanenti) e cooldown (con tempo rimanente del player se attivo); per un player appena entrato riflette l'eventuale riscatto automatico del primo join e il relativo cooldown. |
| `/serverkits claim <kit>` | Riscatta un kit gratuito o un permanente già sbloccato (se il kit non è in cooldown). Per i permanenti non sbloccati e per i kit singoli indica di acquistarli dal negozio o con `buy`. |
| `/serverkits buy <kit>` | Riscatta o acquista (se il kit non è in cooldown): kit gratuito/permanente già sbloccato → consegna; permanente non sbloccato → addebita il prezzo, sblocca per sempre e consegna; singolo → addebita il prezzo e consegna (ogni volta). Saldo insufficiente → nessun addebito e messaggio. |

**Comandi admin (sotto `/utils`, permesso `serverwelcome.admin`)**

| Comando | Descrizione |
|---|---|
| `/utils kit create <id> [nome...]` | Crea un kit gratuito con **tutti gli oggetti dell'inventario** di chi esegue il comando (inventario, armatura, mano secondaria). `id`: `[a-z0-9_-]`, max 32 caratteri. Senza nome usa l'id. Cooldown iniziale 0. |
| `/utils kit replace <id>` | Sostituisce gli oggetti del kit con quelli dell'inventario corrente (mantiene nome, tipo, prezzo, cooldown, descrizione, icona e `firstJoin`). |
| `/utils kit set <id> free` | Rende il kit gratuito (mantiene cooldown, descrizione, icona e `firstJoin`). |
| `/utils kit set <id> permanent <prezzo>` | Kit a sblocco permanente con il prezzo indicato (`> 0`, mantiene cooldown, descrizione, icona e `firstJoin`). |
| `/utils kit set <id> single <prezzo>` | Kit ad acquisto singolo con il prezzo indicato (`> 0`, mantiene cooldown, descrizione, icona e `firstJoin`). |
| `/utils kit cooldown <id> <durata>` | Imposta il cooldown del kit (0..604800 secondi; `0` = nessun cooldown); accetta secondi (`3600`) oppure durate brevi `30s`, `15m`, `2h`, `1d`, `7d`, `1h30m` (stringhe con spazi tra virgolette: `"1h 30m"`); salvato in `serverwelcome-kits.toml` come secondi; mantiene descrizione, icona e `firstJoin`. |
| `/utils kit displayname <id> <nome...>` | Cambia il nome mostrato (colori legacy `&`/`§` supportati). |
| `/utils kit description <id> <testo...>` | (0.28.0) Imposta la descrizione mostrata nel negozio sotto il nome (testo libero, trim, max 256 caratteri; colori legacy `&`/`§`; `\n` per andare a capo). |
| `/utils kit description <id> clear` | (0.28.0) Rimuove la descrizione del kit. |
| `/utils kit icon <id>` | (0.28.0) Imposta come icona del negozio l'oggetto nella mano principale di chi esegue (solo player; componenti/NBT preservati, quantità 1). |
| `/utils kit icon <id> clear` | (0.28.0) Rimuove l'icona personalizzata: nel negozio torna il primo oggetto del kit. |
| `/utils kit firstjoin <id> on\|off` | (0.28.0) Attiva/disattiva il riscatto automatico del kit al primo join del player; dopo il riscatto vale lo stesso cooldown del kit. Salvato come `firstJoin` in `serverwelcome-kits.toml`; mantiene tutti gli altri campi. |
| `/utils kit delete <id>` | Elimina il kit. |
| `/utils kit list` | Elenca i kit configurati con tipo, prezzo, numero oggetti e cooldown; i kit con `firstJoin = true` hanno il tag `[riscatto automatico al primo join]`. |
| `/utils kit give <player> <id>` | Consegna gli oggetti del kit a un player senza costi, sblocchi o cooldown (per test/omaggi; non imposta il cooldown). |

- Gli oggetti sono salvati come SNBT (`ItemStack.CODEC` con i registri del server): componenti, incantesimi, nomi, NBT e item moddati vengono preservati.
- I kit usano il saldo dell'economia (`serverwelcome:balance`); se l'inventario è pieno gli oggetti in eccesso cadono ai piedi del player. Funzionano anche con `economy.enabled=false` (usano il saldo esistente; semplicemente non si guadagna).
- **Modulo `economy` disattivato** (`/utils module disable economy`): i kit gratuiti e i permanenti già sbloccati restano riscattabili; l'acquisto/sblocco dei kit a pagamento viene rifiutato con un messaggio dedicato, `/serverkits list` aggiunge `[economia disattivata]` ai kit a pagamento, il negozio GUI mostra "Economia disattivata" al posto del saldo e "Non disponibile: economia disattivata" sui kit a pagamento non sbloccati. Sblocchi e saldi restano salvati e tornano operativi riattivando `economy`.
- **Modulo `kits` disattivato**: `/serverkits ...` e `/utils kit ...` non sono disponibili; i kit configurati restano nel file e gli sblocchi dei player restano salvati.
- Messaggi di negozio, riscatto, acquisto ed errori in italiano/inglese in base alla lingua del client; suggerimenti automatici dei kit esistenti nei comandi.

### Moduli (`config/serverwelcome-modules.toml`)

Ogni funzione principale di Server Utils è un **modulo** indipendente, attivo di default e disattivabile/riattivabile da comando senza toccare file e senza perdere configurazione o dati:

| Modulo | Funzione | Cosa succede quando è disattivato |
|---|---|---|
| `welcome` | Dialog di benvenuto (`/utils welcome`) | Nessun dialog al join; `/utils welcome` non disponibile |
| `prefix` | Prefisso del player (`/utils prefix`) | Prefisso rimosso dai player online (nessun team `sw_*`); eventi prefisso ignorati; comandi `prefix` non disponibili |
| `perms` | Gruppi interni e permessi (`/utils group`) | Nessuna assegnazione del gruppo al join; comandi `group` non disponibili; `{rank}` nel prefisso usa il gruppo predefinito; gruppi e permessi salvati restano intatti e i permessi via gruppo interno restano validi (un admin senza OP non resta bloccato) |
| `interaction` | Restrizioni di interazione (`/utils interaction`) | Nessun blocco delle interazioni; comandi `interaction` non disponibili |
| `economy` | Economia, `/balance`, `/utils economy` | Nessun guadagno (tempo giocato/kill), saldo iniziale non assegnato, `/balance` e comandi `economy` non disponibili; saldo salvato intatto; kit, case, warp e TPA a pagamento si disattivano da soli (restano attive le funzioni gratuite o già sbloccate) |
| `kits` | Kit e negozio (`/serverkits`, `/utils kit`) | `/serverkits` e comandi `kit` non disponibili (il negozio `/shop` resta se ci sono altre categorie attive); kit e sblocchi salvati restano intatti |
| `teleportation` | Modulo principale Teleportazione | Disattiva tutti i sottomoduli `homes`, `warps`, `tpa` (il loro stato salvato resta e torna attivo riattivandolo); i relativi comandi non sono disponibili |
| `homes` | Case (`/sethome`, `/home`, `/delhome`, `/homes`) | Comandi e teletrasporti verso case non disponibili; case, sblocco e slot salvati restano intatti |
| `warps` | Warp globali (`/warp`, `/warps`, `/setwarp`, `/delwarp`) | Comandi warp non disponibili; `/utils warp ...` non disponibile; i warp restano in `serverwelcome-warps.toml` |
| `tpa` | Richieste TPA (`/tpa`, `/tpaccept`, `/tpdeny`, `/tpcancel`) | Comandi TPA non disponibili; richieste e teletrasporti in attesa annullati; sblocco e potenziamenti salvati restano intatti |
| `player` | Player Management (`/feed`, `/heal`, `/fly`, `/god`, `/enderchest`, `/workbench`, `/hat`, `/ping`, `/playtime`, `/invsee`, `/trash`, `/repair`, `/utils player enable\|disable`) | Comandi e suggerimenti non disponibili (nemmeno da console/`execute`), menu del modulo (cestino, invsee, ender chest, crafting) chiusi, volo/god rimossi dai player online, playtime in pausa; `serverwelcome:playtime`, `serverwelcome:fly`, `serverwelcome:god` restano intatti e tornano alla riattivazione |
| `broadcast` | Messaggi automatici (`/utils broadcast ...`) | Timer fermo (nessun invio automatico), `/utils broadcast ...` non disponibile, `send` rifiutato; messaggi, intervallo e mondi restano in `serverwelcome-broadcasts.toml` e tornano alla riattivazione |
| `shortcommands` | ShortCommands: scorciatoie `/day`, `/night`, `/creative`, `/survival`, `/adventure`, `/spectator [player]` | I comandi abbreviati spariscono dall'albero e non sono eseguibili (nemmeno da console/`execute`); nessun dato da salvare, alla riattivazione tornano disponibili subito |
| `spawn` | Spawn del server: `/utils setspawn [player]` e spawn al join | `/utils setspawn` non disponibile e nessun teletrasporto al join; `serverwelcome-spawn.toml` e lo spawn della world restano invariati e tornano attivi alla riattivazione |
| `clearlag` | ClearLag: pulizia periodica dei drop a terra (`/utils clearlag ...`) | Timer fermo (nessuna pulizia automatica né avviso), comandi `clearlag` non disponibili; `serverwelcome-clearlag.toml` resta invariato e torna operativo alla riattivazione (lo stato `enabled` del file è preservato) |
| `login` | Login: autenticazione con password per server offline-mode, `/premium`, gestione account (`/utils login ...`) | Accesso libero senza richiesta di password (nessun blocco, nessun handshake premium), comandi `/login`/`/register`/`/premium` e `/utils login` non disponibili; i player online vengono sbloccati subito e le sessioni azzerate; account e impostazioni restano nei file e tornano operativi alla riattivazione (i player online vengono subito bloccati e invitati a login/registrazione) |

- **File**: `[modules]` con `welcome`, `prefix`, `perms`, `interaction`, `economy`, `kits`, `teleportation`, `homes`, `warps`, `tpa`, `player`, `broadcast`, `shortcommands`, `spawn`, `clearlag`, `login` (tutti `true` di default). Il file viene creato al primo avvio e riscritto a ogni `/utils module enable|disable` (commenti per ogni modulo). **Migrazione automatica**: se il file esistente non contiene i moduli nuovi (es. `teleportation`/`homes`/`warps`/`tpa` dopo un aggiornamento, `player`, `broadcast`, `shortcommands`, `spawn`, `clearlag` o `login`) vengono aggiunti con `true` e il file viene aggiornato. Modifiche manuali al file vengono lette con `/utils reload`; una chiave sconosciuta viene ignorata con un avviso, un file non valido viene ignorato mantenendo gli stati precedenti.
- **Gerarchia**: `teleportation` è il modulo padre di `homes`, `warps`, `tpa`. Disattivare il padre disattiva i sottomoduli senza perdere il loro stato; un sottomodulo non può essere attivato mentre il padre è disattivato (`Impossibile attivare 'homes': richiede i moduli teleportation`). Disattivare un sottomodulo non tocca gli altri. `/utils module list` mostra i sottomoduli indentati e la nota `(bloccato dal modulo principale teleportation)` quando il padre è spento.
- **Doppio interruttore**: il modulo è l'interruttore principale; restano validi anche i flag `enabled` delle sezioni di `serverwelcome-common.toml` (es. `economy.enabled`, `teleportation.enabled`, `teleportation.homes.enabled`). Una funzione è operativa solo se il modulo (e il padre) è attivo **e** il flag di config è `true`; disattivare un modulo non modifica il file `serverwelcome-common.toml` (riattivandolo riparte con le stesse impostazioni). `/utils module list` segnala `[config: enabled=false]` se il modulo è attivo ma il flag di config lo tiene spento. Per `clearlag` il flag equivalente è `enabled` in `serverwelcome-clearlag.toml`: con `enabled = false` il modulo resta attivo (comandi disponibili, `clearlag` conteggiato tra i moduli attivi) ma la pulizia automatica è sospesa; `/utils info` mostra `clearlag=off` nella riga Funzioni e `/utils clearlag now` continua a funzionare.
- **Dipendenze**: i moduli possono dichiarare dipendenze obbligatorie (attivazione bloccata se mancano; disattivazione bloccata se un modulo attivo le richiede) e opzionali (il modulo si adatta). I moduli attuali non hanno dipendenze obbligatorie; `kits`, `homes`, `warps` e `tpa` dipendono in modo opzionale da `economy`.
- **Comandi**: `/utils module list`, `/utils module enable <modulo>`, `/utils module disable <modulo>` (sempre disponibili per gli admin, anche con tutti i moduli disattivati). Per il modulo `player` esiste anche la scorciatoia `/utils player enable` e `/utils player disable` (stessa logica). Le modifiche sono applicate subito: prefisso rimosso/riapplicato, timer economia azzerato, stati di volo/god e menu del modulo Player Management gestiti, albero comandi dei player online aggiornato (`Commands.sendCommands`).
- **Aggiungere un nuovo modulo** (per sviluppatori): aggiungere una costante in `module/ModuleId` (con eventuali dipendenze), usare `ModuleManager.isEnabled`/`isActive` nel punto della funzione e aggiungere le chiavi nome/messaggi in `text/Messages`; file di config, comando `module`, `/utils help` e `/utils info` lo includono automaticamente (per i comandi usare `adminGate`/`moduleGate` in `ServerWelcomeCommands`).

### ShortCommands (`shortcommands`, 0.22.0)

Modulo `shortcommands` (nome **ShortCommands**, attivo di default, disattivabile con `/utils module disable shortcommands`): scorciatoie per i comandi admin più usati. Tutti i comandi compaiono solo con il modulo attivo e richiedono lo stesso permesso admin degli altri comandi di gestione (`serverwelcome.admin`, OP level 2, `PermissionAPI`, oppure permesso del command source per console/RCON/command block; il controllo usa il chiamante reale, non l'entity di `/execute as`).

| Comando | Effetto | Note |
|---|---|---|
| `/day` | Porta l'orario a giorno (1000 tick) nella dimensione del chiamante | Come `/time set day`; funziona anche da console/RCON e con `execute in <dimensione>` |
| `/night` | Porta l'orario a notte (13000 tick) nella dimensione del chiamante | Come `/time set night` |
| `/creative [player]` | Imposta la modalità di gioco Creativa (sé stessi o il player indicato) | Come `/gamemode creative [player]` |
| `/survival [player]` | Imposta la modalità Sopravvivenza | Come `/gamemode survival [player]` |
| `/adventure [player]` | Imposta la modalità Avventura | Come `/gamemode adventure [player]` |
| `/spectator [player]` | Imposta la modalità Spettatore | Come `/gamemode spectator [player]` |

- Senza `[player]` i comandi di modalità richiedono un player (da console: `Specifica un player: questo comando senza argomenti richiede un player.`); con `[player]` funzionano anche da console/RCON e il destinatario riceve un messaggio nella propria lingua.
- Messaggi IT/EN (`short.day.ok`, `short.night.ok`, `short.gamemode.*`, `short.err.playerOnly`); `/utils help` aggiunge la riga delle scorciatoie quando il modulo è attivo.
- Disattivando il modulo i sei comandi spariscono dall'albero dei comandi (aggiornato subito per i player online) e non sono più eseguibili; non ci sono dati o file dedicati da preservare.

### Spawn del server (`spawn`, 0.23.0)

Modulo `spawn` (nome **Spawn**, 14° modulo, attivo di default, disattivabile con `/utils module disable spawn`): spawn avanzato del server salvato in `config/serverwelcome-spawn.toml`.

- **`/utils setspawn [player]`** (solo admin: `serverwelcome.admin` / OP level 2, modulo `spawn` attivo):
  - senza argomento usa il **player che esegue il comando**: salva il blocco esatto dove si trova (`BlockPos` del player: `floor` di x/y/z) con la sua rotazione (`yaw`/`pitch`) e aggiorna lo spawn della world (`server.setRespawnData(LevelData.RespawnData.of(dimensione, pos, yaw, pitch))` → scritto in `level.dat`, quindi anche il rispawn dopo la morte senza letto/ancora usa la stessa posizione);
  - con `<player>` usa la posizione di quel player (funziona anche da console/RCON);
  - da console/RCON senza argomento: `Solo un player può eseguire /utils setspawn senza argomenti: indica un player con /utils setspawn <player>.`;
  - messaggio di conferma: `Spawn del server impostato su (x, y, z) in minecraft:overworld (posizione di Dev).`; log console `Comando setspawn di Dev: spawn impostato su (x, y, z) in ... (posizione di Dev)`.
- **Spawn al join**: dal primo `/utils setspawn` (`active = true` nel file), con il modulo `spawn` attivo, ogni player che entra nel server viene teletrasportato **esattamente nel blocco dello spawn** (centro del blocco: `x + 0.5`, `y`, `z + 0.5`, nella dimensione salvata, con la rotazione salvata): su NeoForge all'evento `PlayerEvent.PlayerLoggedInEvent`, su Fabric a `ServerPlayConnectionEvents.JOIN`. Con `active = false` (spawn mai impostato con il comando) il join resta quello vanilla.
- **Disattivazione**: `/utils module disable spawn` toglie il comando e il teletrasporto al join senza modificare `serverwelcome-spawn.toml` né lo spawn della world; `/utils module enable spawn` riattiva subito comando e spawn al join con lo stesso spawn. `/utils reload` rilegge il file (in caso di errore mantiene lo spawn precedente). `/utils info` mostra `spawn=on/off` nella riga Funzioni.
- **File** `serverwelcome-spawn.toml`: `active`, `world`, `x`, `y`, `z`, `yaw`, `pitch`; il file viene riscritto da `/utils setspawn` (non serve modificarlo a mano).

### ClearLag (`clearlag`, 0.24.0)

Modulo `clearlag` (nome **ClearLag**, 15° modulo, attivo di default, disattivabile con `/utils module disable clearlag`): ogni `intervalSeconds` secondi rimuove tutti i drop a terra (`ItemEntity`) nei mondi configurati per liberare RAM. Tutto è personalizzabile da `/utils clearlag ...` oppure modificando `config/serverwelcome-clearlag.toml` e usando `/utils reload` (in caso di TOML malformato mantiene le impostazioni precedenti; i valori non validi usano il default con un avviso `[serverwelcome-clearlag.toml] ...` in console).

File predefinito `serverwelcome-clearlag.toml`:

```toml
enabled = true
intervalSeconds = 300
warningEnabled = true
warningSeconds = 10
warningText = "&e[ClearLag] &fI drop a terra verranno rimossi tra &c{seconds} &fsecondi!"
cleanupMessageEnabled = true
cleanupMessageText = "&a[ClearLag] &fRimossi &e{count} &fdrop dal terreno."
minAgeSeconds = 0
excludedItems = []
worlds = ["*"]
```

| Campo | Default | Descrizione |
|---|---|---|
| `enabled` | `true` | Abilita la **pulizia automatica**. Con `false` (comando `on|off`) il timer è fermo e non parte né avviso né pulizia automatica, ma il modulo resta attivo e `/utils clearlag now` funziona; `/utils info` mostra `clearlag=off` |
| `intervalSeconds` | `300` | Secondi tra due pulizie: 5..604800 (7 giorni). Accetta anche durate stringa (`"30s"`, `"5m"`, `"1h"`, `"1d"`) |
| `warningEnabled` | `true` | Invia un messaggio di **avvertenza** prima della pulizia automatica (per la pulizia manuale `now` no) |
| `warningSeconds` | `10` | Secondi di anticipo dell'avvertenza: 1..3600 (anche durata). Se è ≥ `intervalSeconds`, l'avviso parte subito dopo la pulizia precedente con i secondi effettivi mancanti |
| `warningText` | `&e[ClearLag] &fI drop a terra verranno rimossi tra &c{seconds} &fsecondi!` | Testo dell'avvertenza: max 512 caratteri, senza a capo; `{seconds}` = secondi mancanti, `{server}` = `welcome.serverName`; colori legacy `&`/`§` |
| `cleanupMessageEnabled` | `true` | Invia un messaggio ai player a fine pulizia (automatica o manuale), anche con 0 drop rimossi (`{count}` = 0) |
| `cleanupMessageText` | `&a[ClearLag] &fRimossi &e{count} &fdrop dal terreno.` | Testo del messaggio di pulizia: max 512 caratteri, senza a capo; `{count}` = drop rimossi, `{server}`; colori `&`/`§` |
| `minAgeSeconds` | `0` | Età minima dei drop da rimuovere: 0 = tutti (0..86400 = 24 ore; anche durata). I drop più recenti (`item.getAge() < minAgeSeconds * 20` tick) restano a terra e vengono contati come "troppo recenti" |
| `excludedItems` | `[]` | Oggetti esclusi dalla pulizia (max 200): ID esatto (`minecraft:diamond`), tag (`#minecraft:swords`), wildcard (`*_sword`, `minecraft:*_ore`). Lista vuota = nessuna esclusione |
| `worlds` | `["*"]` | Mondi in cui pulire: `["*"]` = tutti i mondi, oppure elenco di dimensioni (es. `["minecraft:overworld", "minecraft:the_nether"]`) |

**Comportamento**

- **Timer e avviso**: il timer è a tick sul thread server (come i messaggi automatici). Quando mancano al massimo `warningSeconds` secondi l'avviso viene inviato **una sola volta per ciclo** ai player che si trovano nei mondi puliti; allo scadere del tempo i drop vengono rimossi, il timer riparte da `intervalSeconds` e l'avviso può ripartire nel ciclo successivo. Se il modulo o `enabled` sono disattivati il timer resta fermo a fine intervallo (alla riattivazione riparte un intervallo pieno).
- **Cosa viene rimosso**: solo entità `minecraft:item` non vuote nei mondi accettati; gli oggetti esclusi e i drop troppo recenti restano a terra. `worlds` vale sia per la pulizia sia per i destinatari dei messaggi: avviso e messaggio raggiungono solo i player nei mondi gestiti.
- **Messaggio di pulizia**: se `cleanupMessageEnabled` è attivo viene inviato anche quando non viene rimosso nulla (`{count}` = 0). `/utils clearlag now` esegue subito una pulizia con gli stessi filtri e lo stesso messaggio, e **azzera il timer** (la prossima pulizia automatica arriva dopo un intervallo pieno); funziona anche con `enabled = false`.
- **Esclusioni**: un pattern viene normalizzato in minuscolo; senza namespace si intende `minecraft:` (es. `diamond` = `minecraft:diamond`). Tipi: **ID esatto** (`minecraft:diamond`), **tag** (`#minecraft:swords`, tutti gli oggetti del tag), **wildcard** `*` (qualsiasi sequenza di caratteri): `*_sword` è confrontato con il **path** dell'ID (`iron_sword`, `diamond_sword`, ...), `minecraft:*_ore` (con namespace) è confrontato con l'**ID completo** (`minecraft:iron_ore`, ...). Da comando vengono rifiutati ID/tag inesistenti (`Oggetto o tag sconosciuto: ...`) mentre le wildcard sono sempre accettate; il limite è 200 esclusioni.
- **Mondi**: `worlds all` imposta `["*"]`; `worlds add <dimensione>` aggiunge una dimensione e, se l'elenco era `["*"]`, lo restringe a quella sola dimensione; `worlds remove <dimensione>` toglie la dimensione e, rimuovendo l'ultima, riporta a `["*"]`; con `["*"]` `worlds remove` spiega come restringere prima (`worlds add <dimensione>`). Le dimensioni sono validate come ID (`minecraft:overworld`).
- **Modulo e flag**: `/utils module disable clearlag` spegne timer, avvisi, pulizia automatica e comandi `clearlag` (in `/utils info` `clearlag=off`, 14/15 attivi) senza toccare `serverwelcome-clearlag.toml`; `/utils module enable clearlag` riattiva subito. `enabled` nel file (o `/utils clearlag on|off`) agisce solo sulla pulizia automatica. I due interruttori sono entrambi richiesti per la pulizia automatica.
- **Log**: all'avvio/ricarica `ClearLag caricate|ricaricate: pulizia automatica=on|off, intervallo=Ns, avviso=on|off (Ns), messaggio=on|off, eta' minima=Ns, esclusioni=N, mondi=...`; pulizia con drop rimossi `ClearLag (automatica|manuale): rimossi N drop in M mondi (esclusi X, troppo recenti Y, player raggiunti dal messaggio Z)` (con 0 rimossi il log compare solo con `debug=true`); avviso `ClearLag: avviso di pulizia inviato a N player (Xs alla pulizia)` solo se almeno un player viene raggiunto. Ogni modifica da comando viene salvata nel file e loggata.

**Comandi** (`/utils clearlag ...`, admin, modulo attivo; funzionano anche con pulizia automatica disattivata):

| Comando | Descrizione |
|---|---|
| `/utils clearlag status` (alias `list`, o nessun argomento) | Stato completo: modulo, pulizia automatica, intervallo, prossima pulizia, avviso (attivo/anticipo/testo), messaggio di pulizia (attivo/testo), età minima, esclusioni, ultima pulizia |
| `/utils clearlag now` (alias `clear`) | Esegue subito una pulizia e riporta `rimossi N drop, esclusi X, troppo recenti Y, mondi puliti: M`, esito del messaggio e prossima pulizia automatica |
| `/utils clearlag on` / `off` | Attiva/disattiva la pulizia automatica (`enabled`); `off` non disabilita `now` |
| `/utils clearlag interval <durata>` | Intervallo tra due pulizie: 5..604800 secondi (anche `30s`, `5m`, `1h`, `1d`); azzera il timer |
| `/utils clearlag warning` | Mostra le impostazioni dell'avviso |
| `/utils clearlag warning on\|off` | Attiva/disattiva l'avviso prima della pulizia |
| `/utils clearlag warning delay <durata>` | Anticipo dell'avviso: 1..3600 secondi (anche `10s`, `30s`, `1m`) |
| `/utils clearlag warning text <testo...>` | Imposta il testo dell'avviso (`{seconds}`, `{server}`, colori `&`/`§`; max 512 caratteri) |
| `/utils clearlag message` | Mostra le impostazioni del messaggio di pulizia |
| `/utils clearlag message on\|off` | Attiva/disattiva il messaggio di fine pulizia |
| `/utils clearlag message text <testo...>` | Imposta il testo del messaggio di pulizia (`{count}`, `{server}`, colori `&`/`§`; max 512 caratteri) |
| `/utils clearlag minage <durata>` | Età minima dei drop da rimuovere: 0 = tutti, max 86400 secondi (anche `5s`, `1m`, `1h`) |
| `/utils clearlag exclude list` | Elenca le esclusioni |
| `/utils clearlag exclude add <pattern>` | Aggiunge un'esclusione (ID, `#tag` o wildcard; suggerimenti Tab; rifiuta duplicati, oggetti/tag sconosciuti, pattern non validi e il 201° elemento) |
| `/utils clearlag exclude remove <pattern>` | Rimuove un'esclusione (suggerimenti tra quelle presenti) |
| `/utils clearlag worlds all` | Pulisce in tutti i mondi (`["*"]`) |
| `/utils clearlag worlds add <dimensione>` | Aggiunge un mondo (da `*` restringe a quel mondo); suggerimenti con le dimensioni del server |
| `/utils clearlag worlds remove <dimensione>` | Rimuove un mondo (l'ultimo rimosso riporta a tutti i mondi) |

**Messaggi IT/EN**: chiavi `clearlag.*` (`clearlag.status.*`, `clearlag.now.ok` con `clearlag.now.messageOn/off`, `clearlag.on/off/alreadyOn/alreadyOff`, `warning.*`, `message.*`, `minage.ok`, `err.*`, `exclude.*`, `worlds.*`, `last.*`); help `/utils help` con la riga `utils.help.admin.clearlag`; `/utils info` con `clearlag=on/off` in Funzioni e Moduli.

### Login (`login`, 0.25.1, spawn di login e blocco movimento 0.27.0)

Modulo `login` (nome **Login**, 16° modulo, attivo di default, disattivabile con `/utils module disable login`): autenticazione sicura per **server offline-mode (cracked)** e riconoscimento **premium** tramite verifica Mojang. Poiché il modulo è attivo di default dopo l'aggiornamento, al primo avvio (e per ogni nuovo player) serve registrarsi con `/register`; l'owner può disattivarlo con `/utils module disable login` (accesso libero senza richiesta di password). Su server online-mode tutti i player sono già verificati da Mojang e non vengono bloccati.

**Cosa succede al join**

- Con modulo attivo e server offline-mode, il player non autenticato viene **bloccato lato server** finché non esegue `/register <password> <conferma>` (se non ha un account registrato) oppure `/login <password>` (se registrato). Il messaggio di benvenuto indica comando e secondi disponibili (`Hai N secondi`).
- Durante il blocco il player **non può muoversi** (pacchetti di movimento/veicolo annullati e posizione riportata al punto di join ogni tick, delta movement/fall distance azzerati, eventuale veicolo abbandonato), **non può scrivere in chat** o usare comandi diversi da `/login` (alias `/l`), `/register` (alias `/reg`) e `/premium` (`LoginGuardMixin` annulla chat, comandi, movimento, input, animazioni, uso oggetti/blocchi, attacco/interazione entità, click inventario, creativa, libri, cartelli, trade, ecc.; `ItemEntityPickupMixin` impedisce di raccogliere drop); è reso invulnerabile (lo stato originale viene ripristinato dopo il login). Chat e comandi non consentiti non raggiungono gli altri player né vengono eseguiti; il player riceve un promemoria `[Login] Devi prima effettuare il login ...` (con throttling di 1,5 s).
- **Spawn di login (0.27.0)**: se `loginSpawnActive = true` (default `false`), al join il player non ancora autenticato viene portato al centro del blocco configurato (`loginSpawnWorld`, `loginSpawnX/Y/Z`, orientamento `loginSpawnYaw/Pitch`) e bloccato lì; dopo login o registrazione riusciti torna **subito all'ultima posizione nel mondo** (la posizione del join dopo l'eventuale spawn del server). La posizione di ritorno è salvata anche nel playerdata (`serverwelcome:login_return` in `PlayerPersisted`): se il player esce senza autenticarsi, il server si arresta o va in crash, al join successivo la posizione reale viene ripristinata e poi riapplicato lo spawn di login. Disattivando il modulo `login` con un player bloccato, il player torna subito alla sua posizione. Si configura con `/utils login spawn set [player]` / `clear` oppure dal file.
- **Timer di autenticazione**: se il player non completa registrazione/login entro `loginTimeoutSeconds` (default 120 s) viene disconnesso con `Tempo scaduto per il login: riconnettiti e usa /login o /register.`. Il timer è configurabile da file o con `/utils login timeout <durata>` (10..3600 s, anche `30s`, `2m`, `5m`, `1h`) e viene applicato subito anche alle sessioni in attesa.
- **Tentativi falliti**: ogni password errata risponde `Password errata. Tentativi rimasti: N.`; raggiunto `maxLoginAttempts` (default 5) il player viene disconnesso con `Troppi tentativi di login falliti: riprova tra N secondi.` e bloccato per `lockoutSeconds` (default 60 s; chiave nome+IP in memoria). Un nuovo join durante il blocco viene rifiutato con lo stesso messaggio e i secondi rimanenti; scaduto il blocco si può riprovare. Anche il blocco è configurabile con `/utils login lockout <durata>` (1..86400 s, anche durate).

**Account e password**

- File `config/serverwelcome-login.toml` (impostazioni):

```toml
minPasswordLength = 8
maxPasswordLength = 64
maxLoginAttempts = 5
lockoutSeconds = 60
loginTimeoutSeconds = 120
loginSpawnActive = false
loginSpawnWorld = "minecraft:overworld"
loginSpawnX = 0
loginSpawnY = 64
loginSpawnZ = 0
loginSpawnYaw = 0.0
loginSpawnPitch = 0.0
```

- File `config/serverwelcome-login-accounts.toml` (account, gestito dalla mod): una tabella `[[accounts]]` per player con `name`, `premium` (`true`/`false`), `salt` e `hash` (PBKDF2-HMAC-SHA256, chiave 256 bit, 210.000 iterazioni, salt casuale di 16 byte per account), `iterations` e `lastLogin` (epoch millis; 0 = mai). Le password **non** sono mai salvate in chiaro né scritte nei log; il confronto è in tempo costante. Un account senza `hash`/`salt` è "non registrato": al join verrà chiesto `/register`. Il file contiene dati sensibili (hash): non condividerlo e non modificarlo a mano se non necessario.
- Validazione password: lunghezza tra `minPasswordLength` e `maxPasswordLength` (default 8..64), conferma uguale in `/register`, password diversa dal nome utente; in `/changepassword` la vecchia password deve essere corretta e la nuova diversa dalla vecchia. Valori non validi in `serverwelcome-login.toml` → default con avviso `[serverwelcome-login.toml] ...`; TOML malformato → impostazioni e account precedenti mantenuti (log `Reload Login fallita ...`).
- La password viene digitata in chat come argomento del comando (resta nella cronologia del client, non nei log del server): usare una password robusta e non riutilizzata; nessuno spazio (argomento `word`).

**Comandi player** (registrati solo con modulo attivo):

| Comando | Descrizione |
|---|---|
| `/register <password> <conferma>` (alias `/reg`) | Primo accesso: crea l'account con password (hash PBKDF2) e autentica subito il player. Rifiutato se l'account esiste già o il player è già autenticato |
| `/login <password>` (alias `/l`) | Autentica un account registrato; errori per account non registrato, password errata (tentativi rimasti) o blocco attivo |
| `/changepassword <vecchia> <nuova>` | (solo autenticato) Verifica la vecchia password e salva la nuova con nuovo salt/hash |
| `/premium` | Mostra l'avviso: per attivare l'accesso premium (verifica Mojang al prossimo accesso) eseguire `/premium confirm`; se l'account non è premium originale non farlo (si resterebbe bloccati finché un admin non esegue `/utils login unpremium <nome>`) |
| `/premium confirm` | (solo autenticato, server offline-mode) Marca l'account `premium = true`, salva e disconnette il player con `Account premium attivato: riconnettiti per la verifica Mojang.` |

**Come funziona il premium**

- Al reconnect di un username con `premium = true` su server offline-mode, `ServerLoginPacketListenerImplMixin` forza l'handshake online-mode di Mojang solo per quell'username (come se il server fosse online-mode per quel login): il client deve dimostrare la sessione Mojang valida.
- Se la verifica riesce (`hasJoinedServer`), il profilo Mojang (UUID online, proprietà skin) viene convertito nell'**UUID offline dello stesso nome** mantenendo le proprietà skin e la verifica viene registrata in attesa del join: il player entra già autenticato (`Accesso premium verificato: bentornato <nome>!`), senza password, e conserva playerdata/inventario (stesso UUID offline). Ogni accesso successivo ripete la verifica Mojang.
- Se il client non è un account premium valido (es. client cracked che usa un username premium) il flusso vanilla rifiuta il join (`Failed to log in: Invalid session`); se i server Mojang non sono raggiungibili il join viene rifiutato (fail-closed). In questi casi l'admin può rimuovere il flag con `/utils login unpremium <player>` per far tornare il player al login con password. Un account `premium = true` con password resettata continua a riconoscersi da solo: per forzare il login con password usare prima `unpremium`.
- `/premium` e il blocco sono pensati per server offline-mode; su server online-mode tutti i player sono già verificati e i comandi rispondono che non è necessario.

**Comandi admin** (`/utils login ...`, modulo attivo, permesso admin):

| Comando | Descrizione |
|---|---|
| `/utils login` oppure `/utils login settings` | Mostra: timer di autenticazione, durata blocco tentativi, tentativi massimi, lunghezza password (es. `Login: timer di autenticazione=120s, blocco tentativi=60s, tentativi massimi=5, password=8-64 caratteri`) |
| `/utils login spawn` | Mostra lo stato dello spawn di login (attivo con mondo/coordinate/yaw/pitch oppure non impostato) |
| `/utils login spawn set [player]` | Imposta lo spawn di login sul blocco esatto e con la rotazione del player indicato (o di chi esegue il comando; da console serve `<player>`) e lo salva in `serverwelcome-login.toml` |
| `/utils login spawn clear` | Disattiva lo spawn di login (`loginSpawnActive = false`): i player non autenticati restano nel punto di join |
| `/utils login timeout <durata>` | Imposta il timer di autenticazione (`loginTimeoutSeconds`, 10..3600 s; anche `30s`, `2m`, `5m`, `1h`), salva `serverwelcome-login.toml` e applica subito |
| `/utils login lockout <durata>` | Imposta la durata del blocco dopo troppi tentativi (`lockoutSeconds`, 1..86400 s; anche durate), salva e applica subito |
| `/utils login status <player>` | Stato account: registrato sì/no, premium sì/no, ultimo accesso (data/ora o `mai`), blocco attivo (secondi se il player è online) |
| `/utils login reset <player>` | Azzera la password dell'account (dovrà registrarsi di nuovo al prossimo accesso); se il player è online lo disconnette; se l'account è premium avvisa che si riconoscerà da solo (usare `unpremium` per forzare il login con password) |
| `/utils login unpremium <player>` | Rimuove il flag premium (al prossimo accesso servirà la password); se il player è online lo disconnette per fargli rifare il login |

- **Modulo disattivato/riattivato a runtime**: `/utils module disable login` sblocca subito i player online, ripristina l'invulnerabilità originale, azzera le sessioni e nasconde comandi pubblici/admin e riga di help; `/utils module enable login` blocca subito i player online e li invita a `/login` o `/register` (senza handshake premium finché non si riconnettono). I file di config/account restano invariati.
- **Sicurezza e limiti**: il blocco è interamente lato server (nessun affidamento sul client); password con hash PBKDF2-HMAC-SHA256 salato (210.000 iterazioni) e confronto in tempo costante; tentativi limitati con lockout nome+IP (in memoria: si azzera al riavvio); timer di autenticazione; nessun log di password. Su server offline-mode un username non ancora registrato può essere "rivendicato" dal primo che si registra con quel nome: registrare i propri account appena possibile e usare `/premium` per proteggere i nomi premium; un admin può sempre resettare password o rimuovere il premium. La verifica premium riuscita richiede un account Mojang valido e accesso ai server Mojang; il primo passaggio alla 0.25.1 da un server con modulo nuovo attivo richiede ai player di registrarsi (o disattivare il modulo).

### Custom Heads (`customheads`, 0.26.0, catalogo predefinito 0.26.1)

Modulo `customheads` (nome **Custom Heads**, 17° modulo, attivo di default, disattivabile con `/utils module disable customheads`): menu di teste di player con **texture personalizzate** (oggetti, decorazioni, animali, cibo, simboli, ecc.) organizzate in categorie; dalla 0.26.1 il catalogo iniziale contiene 28 teste già pronte, ognuna con la texture che corrisponde al proprio nome. Le teste sono **`minecraft:player_head` vanilla** con il componente `minecraft:profile` (proprietà `textures`): nessun nuovo blocco o oggetto e nessuna mod lato client. La testa ricevuta dal menu (o data da un admin) può essere piazzata, conserva texture e nome personalizzato e si impila con le teste identiche.

**Menu `/customheads [categoria]`** (permesso `serverwelcome.customheads.use`, modulo attivo):

- GUI a cassa vanilla 9x6: in alto una scheda per categoria (icona della categoria, nome oro con `» ` e glint se selezionata; fino a 9 categorie); al centro le teste della categoria selezionata, centrate, 28 per pagina (griglia 4x7); in basso frecce pagina precedente/successiva (slot 45/53) e libro informativo (slot 49: pagina, categoria, teste nella categoria e totale). Categoria vuota → icona "Nessuna testa in questa categoria".
- Click su una scheda → cambia categoria e torna a pagina 1; click su una testa → ricevi l'oggetto (`Hai ricevuto: <nome>`, in inventario o a terra se pieno); frecce → cambiano pagina; ogni altro click è ignorato e nessun oggetto della GUI può essere preso o spostato.
- Il permesso `serverwelcome.customheads.use` segue il sistema permessi della mod (gruppo interno → OP level 2 → PermissionAPI/LuckPerms; suggerito in `/utils group perm add <gruppo> serverwelcome.customheads.use`). `/customheads <categoria>` apre direttamente una categoria (errore con elenco se inesistente). Con `/execute as <player> run customheads` viene verificato il permesso del chiamante reale. Se il modulo viene disattivato o il player perde il permesso, il menu aperto viene chiuso.

**File `config/serverwelcome-customheads.toml`** (esempio):

```toml
# Chiavi semplici (catalogVersion, categories/heads vuoti) PRIMA delle tabelle.
catalogVersion = 2

[[categories]]
id = "decorations"
name = "Decorazioni"
icon = "minecraft:lantern"

[[categories]]
id = "food"
name = "Cibo"
icon = "minecraft:apple"

[[heads]]
id = "lantern"
name = "&6Lanterna"
category = "decorations"
texture = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYWQ4ZDFlNWFjYzNmM2NjMzUyNjY4NTMzNDJlYTQ2NGMyZGZkOWYxNjE2MjM3ZjBlZGI4MGE0MTRjNWQ4M2U2In19fQ=="

[[heads]]
id = "apple"
name = "&cMela"
category = "food"
texture = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjM0NDczOGQ1MDJlMTc3NDYxMTQ1MjY2N2QzODBlOTQ2ODIwMmIxZjc3Yjk2YzdjNGFlZmFjNjViZGMwODJlNCJ9fX0="
```

- **Catalogo predefinito e migrazione (0.26.1)**: alla prima creazione il file contiene `catalogVersion = 2`, le 5 categorie e 28 teste predefinite (`customheads/CustomHeadsDefaults`, Base64 canonici di skin su `textures.minecraft.net`): `decorations` — `lantern` Lanterna, `flower_pot` Vaso di fiori, `campfire` Falò, `candle` Candela, `lamp` Lampada; `objects` — `chest` Baule, `barrel` Botte, `book` Libro, `clock` Orologio, `key` Chiave; `animals` — `cat` Gatto, `dog` Cane, `panda` Panda, `bee` Ape, `penguin` Pinguino; `food` — `apple` Mela, `cake` Torta, `donut` Ciambella, `ice_cream` Gelato, `carrot` Carota, `watermelon` Anguria, `pizza` Pizza, `cookie` Biscotto; `symbols` — `star` Stella, `heart` Cuore, `diamond` Diamante, `crown` Corona, `smiley` Faccina felice. All'avvio o a `/utils reload`/`/utils heads reload`, un file senza `catalogVersion` (o con valore < 2) che ha esattamente le 5 categorie predefinite e nessuna testa viene aggiornato con il catalogo e riscritto in formato canonico (log `Custom Heads: aggiunto il catalogo predefinito di 28 teste (migrazione file 0.26.0)`); un file 0.26.1 con `catalogVersion = 2` e `heads = []` resta vuoto (catalogo svuotato dall'admin); file con categorie personalizzate o teste proprie non vengono modificati. `save` scrive `catalogVersion` e gli eventuali `categories = []`/`heads = []` alla radice prima delle tabelle `[[categories]]`/`[[heads]]` (in TOML una chiave dopo un'intestazione appartiene a quella tabella).

- **ID**: minuscoli `[a-z0-9_-]`, max 32 caratteri, univoci (teste e categorie hanno namespace separati). **Nomi**: fino a 64 caratteri, colori legacy `&`/`§`; un nome fatto solo di codici colore è rifiutato (`Nome non valido`) e in caricamento usa l'id con avviso. **Categoria**: deve esistere (in caricamento, categoria inesistente → prima categoria con avviso). **Icona**: id oggetto Minecraft (default `minecraft:chest`; icona non valida in caricamento → `minecraft:chest` con avviso; `seticon` rifiuta oggetti inesistenti/aria).
- **Texture**: si può indicare il valore Base64 della proprietà `textures` (es. `ewogICJ0ZXh0dXJlcyI6...`), un URL `http(s)` dell'immagine della skin oppure l'hash della texture Mojang (`<hash>` → `http://textures.minecraft.net/texture/<hash>`). Il valore viene validato (JSON con `textures.SKIN.url` http/https) e normalizzato nel **Base64 canonico** salvato nel file; `texture` non valida → testa ignorata in caricamento / errore `Texture non valida` nei comandi. Le texture vengono scaricate dai client dall'URL della skin, come per le teste vanilla.
- **Limiti**: 9 categorie (una riga di schede), 1000 teste, nomi 64 caratteri. Voci non valide ignorate con avviso in console; TOML malformato → `Reload Custom Heads fallita ...` e catalogo precedente mantenuto. Ogni modifica da comando riscrive il file in formato canonico, lo rilegge e in caso di errore ripristina il backup.
- **Permesso e modulo**: `/utils heads ...` richiede permesso admin e modulo attivo; disattivando il modulo (`/utils module disable customheads`) i menu aperti vengono chiusi, `/customheads` e `/utils heads` spariscono e i dati restano invariati; `/utils reload` ricarica anche il catalogo (`heads=N teste in M categorie` nel log).

**Comandi admin** (`/utils heads ...`, modulo attivo, permesso admin):

| Comando | Descrizione |
|---|---|
| `/utils heads list [categoria]` | Elenca le teste (id, nome, categoria, URL texture); con una categoria filtra |
| `/utils heads info <id>` | Dettagli: id, nome, categoria, URL e valore Base64 della texture |
| `/utils heads add <id> <categoria> <texture>` | Aggiunge una testa (nome iniziale = id; `<texture>` accetta Base64, URL o hash senza virgolette) |
| `/utils heads remove <id>` | Rimuove una testa |
| `/utils heads rename <id> <nome...>` | Cambia il nome visualizzato (colori `&`/`§`) |
| `/utils heads settexture <id> <texture>` | Cambia la texture (Base64, URL o hash) |
| `/utils heads setcategory <id> <categoria>` | Sposta la testa in un'altra categoria |
| `/utils heads give <player> <id>` | Dà direttamente la testa al player indicato |
| `/utils heads reload` | Ricarica `serverwelcome-customheads.toml` da disco (warning in console) |
| `/utils heads category list` | Elenca le categorie (id, nome, icona, numero teste) |
| `/utils heads category add <id> [nome...]` | Crea una categoria (icona iniziale `minecraft:chest`; max 9 categorie) |
| `/utils heads category rename <id> <nome...>` | Cambia il nome della categoria |
| `/utils heads category seticon <id> <oggetto>` | Imposta l'icona della scheda (es. `minecraft:cake`) |
| `/utils heads category remove <id>` | Elimina una categoria (rifiutata se contiene teste o se è l'ultima) |
| `/utils heads category move <id> up\|down` | Sposta la scheda di una posizione |

**Comando pubblico**: `/customheads [categoria]` — apre il menu (permesso `serverwelcome.customheads.use`).

### Aggiornamento automatico (`/utils update`, 0.25.0)

Comando admin sempre disponibile (stesso permesso di `/utils reload`: `serverwelcome.admin`, OP level 2, `PermissionAPI`/provider esterno o console/RCON; controllo sul chiamante reale) che aggiorna Server Utils senza rimuovere/rimettere a mano il jar:

| Comando | Descrizione |
|---|---|
| `/utils update` | Controlla l'ultima release GitHub; se è più recente scarica l'asset adatto al loader, lo verifica e lo installa in `mods/`. Poi basta **riavviare il server** |
| `/utils update check` | Solo controllo: mostra versione installata, ultima release e nome del file da scaricare, senza scaricare nulla |

**Come funziona**

- **Fonte**: API GitHub `https://api.github.com/repos/alezzzzzzzzzzzio/Server-Utils---Minecraft-Mod/releases/latest` (richiede accesso HTTPS a `api.github.com` e `github.com`/`objects.githubusercontent.com`); il tag `vX.Y.Z` viene confrontato con la versione della mod in esecuzione. Se la release è uguale o più vecchia risponde `Server Utils è già aggiornato: versione X (ultima release Y).`
- **Asset scelto**: `serverutils-<ver>-neoforge.jar` su NeoForge; su Fabric `serverutils-<ver>-fabric.jar` se il Fabric Loader in esecuzione è ≥ 0.20.1, altrimenti `serverutils-<ver>-fabric-loader0.19.2.jar` (Loader < 0.20.1, es. 0.19.2).
- **Download e verifica**: il file viene scaricato in `config/serverwelcome-update/` (max 10 MiB) e controllato **prima** di toccare `mods/`:
  - dimensione dichiarata dall'API e SHA-256 confrontato con il campo `digest` (`sha256:...`) della release (se il digest non è fornito dall'API si controllano dimensione e metadati);
  - metadati del jar: su NeoForge `META-INF/neoforge.mods.toml` con `modId="serverwelcome"` e `version="<attesa>"`; su Fabric `fabric.mod.json` con `id="serverwelcome"`, `version="<attesa>"`, `environment="server"` e vincolo `depends.fabricloader` soddisfatto dal Loader in esecuzione (il jar standard che richiede `>=0.20.1` viene rifiutato su Loader 0.19.2).
- **Installazione**:
  - **Linux / jar non bloccato**: il jar corrente viene rinominato in `<nome>.old`, il nuovo file verificato viene spostato in `mods/` con il nome canonico `serverutils-<ver>-<suffix>.jar` e il backup viene eliminato. Il server in esecuzione continua con le classi già caricate; al riavvio parte la nuova versione. Messaggio: `Server Utils aggiornato alla versione X (file): riavvia il server per caricare la nuova versione.`
  - **Windows / jar bloccato** (la mod in esecuzione tiene aperto il jar): dalla 0.29.0 viene scritto `config/serverwelcome-update/pending-update.txt` e generato `launch-update.ps1`, che avvia `apply-update.ps1` **fuori dall'albero del processo del server** con WMI `Win32_Process.Create` (fallback `Start-Process -WindowStyle Hidden -PassThru`) e restituisce il PID del helper (`WMI <pid>`/`START <pid>`); il helper attende la chiusura del server, ritenta per 60 s e sostituisce il jar all'arresto (sposta il vecchio in `.old`, mette il nuovo con il nome canonico, elimina backup e marcatore). Messaggio: `Server Utils X scaricato e verificato (file): il jar verrà sostituito automaticamente all'arresto del server. Riavvia il server per completare l'aggiornamento.` Su Unix, se la sostituzione diretta fallisce, viene usato lo stesso meccanismo con `apply-update.sh` (`/bin/sh`).
  - Dopo l'arresto, **riavviare il server** (dalla 0.29.0 il helper sopravvive alla chiusura della console e all'uccisione dell'albero di processi del server). Log dello script in `config/serverwelcome-update/update.log` (più `helper-stdio.log`).
- **Pulizia e ripresa all'avvio** (`UpdateManager.cleanupOnStart()` in `ConfigManager.initialize()`; 0.29.0): se il marcatore pending è di una versione ≤ a quella in esecuzione logga `Aggiornamento: aggiornamento alla versione X applicato (...)` e rimuove marcatore/file pronti/backup; se il pending è ancora da applicare (versione > corrente) **conserva marcatore e jar pronto**, logga `aggiornamento in sospeso ... non applicato ... e verra' ritentato all'arresto del server` e `UpdateCore.resumePending(...)` riavvia il helper distaccato; se non c'è un pending da mantenere rimuove i file residui in `config/serverwelcome-update/` (`serverutils-*.jar`, `*.jar.part`, script). Rimuove inoltre backup `serverutils-*.jar.old` e temporanei `.serverutils-update-*.tmp` rimasti in `mods/`.
- **Prima installazione / passaggio a 0.29.0**: la **0.24.0 non contiene il comando**, quindi per passare alla 0.25.0 va ancora sostituito una volta il jar a mano; da **0.27.0/0.28.0 a 0.29.0** serve una volta l'installazione manuale del nuovo jar (il vecchio helper in esecuzione può morire con la console e lasciare il pending); dalla **0.29.0 in poi** `/utils update` usa il nuovo helper distaccato e la ripresa all'avvio.
- **Ambiente di sviluppo**: in `runServer`/`runClient` la mod è caricata dalle classi (non da un jar) e l'installazione risponde `Aggiornamento automatico non disponibile in ambiente di sviluppo: la mod non è caricata da un file jar.`; `update check` funziona comunque.
- **Errori e limiti**: messaggi dedicati IT/EN (`update.err.*`) per rete assente, errore HTTP GitHub, limite API GitHub (60 richieste/ora per IP senza token; `Limite di richieste GitHub raggiunto: riprova più tardi.`), release/asset mancante, download fallito, file troppo grande, dimensione/SHA-256 non validi, jar/metadati non validi, errore di scrittura, script di supporto non avviato, aggiornamento già in attesa. Il comando è **sincrono** (può bloccare brevemente il thread server durante il download, tipicamente meno di qualche secondo). Nessun file in `mods/` viene modificato se download o verifica falliscono. Non sono richiesti token GitHub né configurazione aggiuntiva; non viene toccato `serverwelcome-common.toml` né alcun dato player.
- **Avviso automatico agli admin (0.27.0)**: al primo accesso di un admin in ogni avvio del server, `UpdateNotifier` esegue un controllo GitHub asincrono (una sola volta, thread `ServerUtils-UpdateNotify`); se esiste una release più nuova invia a tutti gli admin online, sul thread server, il messaggio **sempre in inglese** `New Server Utils version available: <nuova> (running <attuale>). Use /utils update to install it, then restart the server.`. Gli admin che entrano dopo ricevono lo stesso avviso dalla cache; nessun messaggio se già aggiornati o se il controllo fallisce. I player non admin non ricevono nulla.
- **Log console**: `Aggiornamento: controllo release GitHub per <piattaforma> (versione attuale X)`, `Aggiornamento: gia' aggiornato (...)`, `Aggiornamento: nuova versione Y disponibile (...)`, `Aggiornamento: checksum SHA-256 verificato: ...`, `Aggiornamento: scaricato e verificato ...`, `Aggiornamento: jar sostituito: ... (riavvio necessario ...)`, `Aggiornamento: script di aggiornamento avviato (PID ...)` / `avviato in modo distaccato (PID ...)`, `Aggiornamento: ripreso l'aggiornamento in sospeso alla versione ...`, `Aggiornamento: installata la versione ...`, `Aggiornamento non riuscito (...)`. Il comando logga con `ConfigManager.debug` (`Comando update (check=...) di ...`).

### Suggerimenti permessi da plugin/mod (`PermissionAdvisor`, 0.23.0)

`perms/PermissionAdvisor` (NeoForge + Fabric) facilita l'uso di `/utils group perm add|remove <gruppo> <permesso>`: mentre si scrive il comando, i **suggerimenti Tab** (cliccabili in chat) includono, dopo i nodi interni di Server Utils (`serverwelcome.*`, `serverutils.*`), anche i permessi dei plugin/mod più usati **effettivamente presenti sul server**.

- **Catalogo** (permessi principali per ciascuno):
  - plugin Bukkit/Spigot/Paper (server ibridi tipo ArcLight): **LuckPerms**, **EssentialsX**, **WorldEdit**, **WorldGuard**, **Vault** (nessun nodo proprio), **CoreProtect**, **GriefPrevention**, **CMI**, **PlaceholderAPI**, **Dynmap**;
  - mod Fabric/NeoForge: **LuckPerms**, **FTB Chunks** (`ftbchunks.max_claimed`, `ftbchunks.max_force_loaded`, `ftbchunks.chunk_load_offline`, `ftbchunks.no_wilderness`), **FTB Ranks** (`command.ftbranks`, `ftbranks.admin`).
- **Rilevamento**: plugin Bukkit tramite reflection su `org.bukkit.Bukkit` (`getServer().getPluginManager().getPlugin(nome)` + `isPluginEnabled`; su NeoForge/Fabric puro `org.bukkit` non esiste e il controllo restituisce `false` senza errori); mod tramite `ModList.get().isLoaded(id)` (NeoForge) o `FabricLoader.getInstance().isModLoaded(id)` (Fabric). Il rilevamento viene rifatto a ogni richiesta di suggerimenti.
- **Log all'avvio**: `Suggerimenti permessi: rilevati N plugin/mod del catalogo: LuckPerms, WorldEdit (M permessi suggeriti in /utils group perm add|remove)`; se non c'è nulla: `Suggerimenti permessi: nessun plugin/mod del catalogo rilevato (restano nodi di Server Utils e comandi vanilla)`.
- Se un plugin/mod non è installato (o è disabilitato), i suoi permessi non compaiono tra i suggerimenti. Per aggiungere voci al catalogo si modifica `CATALOG` in `perms/PermissionAdvisor`.
- Dalla 0.29.0 i suggerimenti includono anche `minecraft.command.*` e un nodo `minecraft.command.<radice>` per ogni comando vanilla con requisito di livello (vedi sotto); i nodi con `*` (es. `worldedit.*`) sono ora accettati dal comando e salvati.

### Permessi dei comandi vanilla (`minecraft.command.*`, 0.29.0)

`perms/VanillaCommandPermissions` collega i comandi vanilla con requisito di livello ai gruppi interni:

- **Sintassi**: nel gruppo si aggiunge `minecraft.command.<radice>` (es. `minecraft.command.gamemode` per `/gamemode`, `minecraft.command.time` per `/time`, `minecraft.command.tp` per `/tp`, `minecraft.command.give` per `/give`, `minecraft.command.weather`, `minecraft.command.gamerule`, ...), oppure `minecraft.command.*` per tutti i comandi vanilla con requisito di livello, oppure `*` per tutto.
- **Esempio** per un gruppo `helper` che può usare `/gamemode creative` e `/time set day` senza OP:
  ```
  /utils group perm add helper minecraft.command.gamemode
  /utils group perm add helper minecraft.command.time
  ```
  (in `serverwelcome-groups.toml` compaiono in `permissions = [...]`; in alternativa `/utils group set <player> helper` assegna il gruppo principale).
- **Cosa fa**: all'avvio (NeoForge `ServerStartedEvent`, Fabric `SERVER_STARTED`) i predicate `PermissionProviderCheck` dei comandi vanilla (quelli creati da `Commands.hasPermission(...)`) vengono avvolti: il comando resta consentito dal permesso vanilla (OP level 2/console/RCON) e in più dal permesso interno `minecraft.command.<radice>` del chiamante reale (`PermissionManager.callerPlayer`, quindi `/execute as <altro>` non usa i permessi di un altro player). I sotto-nodi con lo stesso requisito ereditano il permesso della radice; i comandi di Server Utils e quelli con requisiti custom non vengono toccati.
- **Aggiornamento immediato**: `/utils group perm add|remove`, `/utils group set|add|remove` reinviano l'albero comandi ai player online, quindi il comando concesso compare subito (e sparisce subito dopo `perm remove`). Senza permesso il comando resta nascosto/`Unknown or incomplete command`; non viene mostrato un messaggio di permesso dedicato (come per i comandi vanilla).
- **Limiti**: sono coperti i comandi con requisito di livello vanilla (non i comandi senza requisito, es. `/trigger`, che restano gestiti da vanilla); il permesso interno non viene inoltrato ai plugin Bukkit (per `worldedit.*` serve bridge/forwarding o un plugin permessi esterno); i comandi abbreviati di Server Utils (`/creative`, `/day`, ...) restano sotto `serverwelcome.admin` (modulo `shortcommands`).
- **WorldEdit su Fabric (0.29.2)**: su Fabric il bridge `perms/FabricPermissionBridge` registra `PermissionCheckEvent` di `fabric-permissions-api`: i permessi dei gruppi interni (es. `worldedit.*`) vengono restituiti come `TRUE` a WorldEdit Fabric e agli altri mod che usano quell'API (match esatto o wildcard; `worldedit:region.set` viene normalizzato in `worldedit.region.set`); se il gruppo interno non ha il nodo risponde `DEFAULT` e valgono LuckPerms/OP. Su NeoForge/ArcLight con WorldEdit come plugin Bukkit il bridge non si applica: serve bridge/forwarding o plugin permessi esterno.
- **Morte/respawn (0.29.2)**: `perms/RespawnSync` copia esplicitamente i dati persistiti al respawn (Fabric `COPY_FROM`; NeoForge `Clone` se assente) e riapplica prefisso e albero comandi: gruppo interno, permessi (inclusi `minecraft.command.*` e, su Fabric, quelli visti dal bridge), prefisso e saldo/kit non si perdono morendo; non serve uscire e rientrare.

### Teleportazione (`[teleportation]` in `serverwelcome-common.toml`)

Sezione `[teleportation]` con `enabled` (interruttore principale) e tre sottosezioni `[teleportation.homes]`, `[teleportation.warps]`, `[teleportation.tpa]`. Tutti i valori sono ricaricati a caldo da FML; delay/cooldown/cancellazioni sono usati dal motore condiviso `TeleportService`.

**`[teleportation.homes]`**

| Chiave | Default | Descrizione |
|---|---|---|
| `enabled` | `true` | Attiva il sottomodulo Homes |
| `defaultAvailable` | `true` | `true` = tutti hanno accesso alle case; `false` = serve l'acquisto di `homes_unlock` nel negozio |
| `initialHomes` | `1` | Case disponibili all'inizio (per chi ha accesso; 0 = nessuna) |
| `maxHomes` | `5` | Numero massimo di case ottenibili (iniziali + slot acquistati) |
| `unlockCost` | `100.0` | Costo per sbloccare il sistema Case (se `defaultAvailable=false`) |
| `slotUpgradeCost` | `50.0` | Costo del primo slot casa aggiuntivo |
| `slotUpgradeCostStep` | `25.0` | Incremento del costo per ogni slot già acquistato (0 = costo fisso) |
| `teleportDelaySeconds` | `3` | Attesa prima del teletrasporto a una casa (0 = immediato) |
| `teleportCooldownSeconds` | `5` | Cooldown dopo un teletrasporto a una casa (0 = nessuno) |
| `cancelOnMove` / `cancelOnDamage` / `cancelOnLogout` | `true` | Annulla il teletrasporto se il player si muove / subisce danno / si disconnette durante l'attesa |
| `crossDimension` | `true` | `false` = `/home` funziona solo verso case nella stessa dimensione |

**`[teleportation.warps]`**

| Chiave | Default | Descrizione |
|---|---|---|
| `enabled` | `true` | Attiva il sottomodulo Warps |
| `defaultAvailable` | `true` | `true` = tutti possono usare i warp; `false` = serve il permesso `serverwelcome.warps.use` (o un permesso di gestione) |
| `teleportDelaySeconds` | `3` | Attesa prima del teletrasporto (0 = immediato) |
| `teleportCooldownSeconds` | `5` | Cooldown dopo un teletrasporto a un warp |
| `cancelOnMove` / `cancelOnDamage` / `cancelOnLogout` | `true` | Annulla il teletrasporto durante l'attesa |

**`[teleportation.tpa]`**

| Chiave | Default | Descrizione |
|---|---|---|
| `enabled` | `true` | Attiva il sottomodulo TPA |
| `defaultAvailable` | `true` | `true` = tutti hanno accesso al TPA; `false` = serve l'acquisto di `tpa_unlock` nel negozio |
| `unlockCost` | `100.0` | Costo per sbloccare il TPA (se `defaultAvailable=false`) |
| `baseCooldownSeconds` | `30` | Cooldown base dopo un teletrasporto TPA riuscito |
| `cooldownUpgradeCost` | `75.0` | Costo del primo potenziamento del cooldown |
| `cooldownUpgradeCostStep` | `50.0` | Incremento del costo per ogni potenziamento già acquistato (0 = costo fisso) |
| `cooldownUpgradeStepSeconds` | `10` | Secondi tolti dal cooldown per ogni potenziamento (0 = potenziamenti disattivati) |
| `maxCooldownUpgrades` | `3` | Numero massimo di potenziamenti acquistabili |
| `minCooldownSeconds` | `5` | Cooldown minimo raggiungibile |
| `teleportDelaySeconds` | `3` | Attesa, dopo l'accettazione, prima del teletrasporto del richiedente |
| `requestExpireSeconds` | `60` | Scadenza di una richiesta TPA non accettata (min 5) |
| `cancelOnMove` / `cancelOnDamage` / `cancelOnLogout` | `true` | Annulla il teletrasporto del richiedente durante l'attesa (se il destinatario si disconnette il teletrasporto viene annullato alla scadenza dell'attesa) |

- **Dati salvati per player** (`PlayerPersisted`): `serverwelcome:homes` (compound nome → `{world, x, y, z, yaw, pitch}`), `serverwelcome:homes:unlocked` (sblocco Case), `serverwelcome:homes:bonus` (slot extra), `serverwelcome:tpa:unlocked` (sblocco TPA), `serverwelcome:tpa:cooldown_upgrades` (potenziamenti cooldown). Cooldown e richieste TPA in corso sono in memoria (transitori).
- **Comandi Homes**: `/sethome [nome]` (default `home`; nomi `[a-z0-9_-]`, max 32), `/home [nome]` (teletrasporto con delay/cooldown; se il nome non esiste errore con invito a `/homes`), `/delhome [nome]`, `/homes` (elenco con coordinate e conteggio `usate/disponibili`). Limite raggiunto → messaggio con invito a `/shop`; con `defaultAvailable=false` e non sbloccato → invito a sbloccare.
- **Comandi Warps**: `/warp [nome]` (senza argomento mostra l'elenco), `/warps` (elenco con coordinate e prezzo), `/setwarp <nome>` (crea o aggiorna nella posizione attuale; richiede admin o `serverwelcome.warps.admin`), `/delwarp <nome>` (stesso permesso), `/utils warp list` e `/utils warp setprice <warp> <prezzo>` (admin, modulo `warps` attivo). Con prezzo > 0 il costo è verificato prima di partire e addebitato solo al momento del teletrasporto (se annullato non si paga); richiede il modulo `economy` attivo.
- **Comandi TPA**: `/tpa <player>` (una sola richiesta in uscita per player; no self; controllo accesso e cooldown; notifica al destinatario), `/tpaccept [player]` (accetta la richiesta indicata o l'ultima ricevuta; avvia il teletrasporto del richiedente verso la posizione corrente del destinatario dopo il delay), `/tpdeny [player]` (rifiuta), `/tpcancel` (annulla la richiesta in uscita o il teletrasporto in corso). Le richieste scadono dopo `requestExpireSeconds`; al logout le richieste che coinvolgono il player vengono annullate. Al successo parte il cooldown del richiedente ridotto dai potenziamenti.
- **Permessi**: `serverwelcome.warps.admin` (gestione warp, oltre a `serverwelcome.admin`), `serverwelcome.warps.use` (uso warp quando `defaultAvailable=false`). Entrambi sono PermissionNode NeoForge registrati e possono essere assegnati ai gruppi in `serverwelcome-groups.toml`.
- **Warp (`config/serverwelcome-warps.toml`)**: ogni voce `[[warps]]` ha `name` (`[a-z0-9_-]`, max 32), `world` (dimensione, es. `minecraft:overworld`), `x`, `y`, `z`, `yaw`, `pitch`, `price` (0 = gratuito). Creato vuoto al primo avvio; modificabile da comando; `/utils reload` lo rilegge (voci non valide ignorate con avviso, TOML non valido → warp precedenti mantenuti).

### Negozio generico (`/shop`)

Il negozio (`shop/ShopMenu`, cassa 9x6) è organizzato in **categorie a schede** (riga in alto) e offerte centrate nell'area contenuti (griglia massima 4x7, 28 offerte):

| Categoria | Modulo | Offerte |
|---|---|---|
| Kit (`kits`) | `kits` | un'offerta `kit:<id>` per ogni kit (stesso comportamento del vecchio negozio: riscatta gratuiti/sbloccati, acquista permanenti e singoli); dalla 0.28.0 icona personalizzata con `/utils kit icon <id>` (altrimenti primo oggetto del kit), descrizione in cima alla lore con `/utils kit description <id> <testo...>` e, se `firstJoin = true`, riga dorata `Riscatto automatico al primo join` |
| Case (`homes`) | `homes` | `homes_unlock` (se `defaultAvailable=false` e non sbloccato), `homes_slot` (slot extra, costo crescente), `homes_info` (quando il numero massimo è raggiunto) |
| TPA (`tpa`) | `tpa` | `tpa_unlock` (se `defaultAvailable=false` e non sbloccato), `tpa_cooldown` (potenziamento cooldown, costo crescente), `tpa_info` (cooldown minimo raggiunto) |

- `/shop` apre la GUI (prima categoria attiva); `/kit` (alias `/serverkits` o `/serverkits shop`, tutti gated sul modulo `kits`) apre il negozio sulla scheda Kit; `/shop buy <offerta>` esegue lo stesso percorso d'acquisto del click (utile anche da console: `execute as <player> run shop buy homes_slot`).
- Tutti gli acquisti sono validati lato server dai gestori (`HomeManager`, `TpaManager`): stato già posseduto, slot/livello massimo, saldo insufficiente, modulo `economy` o modulo della funzione disattivato → nessun addebito e messaggio localizzato. Con `economy` disattivato lo slot del saldo mostra "Economia disattivata" e le offerte a pagamento non sono acquistabili (le funzioni gratuite o già sbloccate restano utilizzabili).
- Il titolo del negozio è "Negozio Server Utils" (in oro) ed è una GUI vanilla senza mod lato client; le schede sono Kit, Case, TPA. Aggiungere una categoria = nuova costante in `shop/ShopCategory` (icona + `activePane`) + offerte in `shop/ShopCatalog` + chiavi `shop.category.<id>`.
- **Aspetto (0.14.0)**:
  - sfondo scuro (vetro nero) con cornice ciano nelle colonne laterali dell'area offerte e due accenti ciano accanto al saldo (slot 49: lingotto d'oro con saldo, oppure barriera "Economia disattivata");
  - riga superiore: a sinistra le **schede** delle categorie attive, dalla 0.27.0 come **teste personalizzate** del catalogo Custom Heads (`chest` per Kit, `heart` per Case, `star` per TPA; se una testa manca si usa quella predefinita, altrimenti l'icona della categoria). La scheda attiva ha glint, nome oro in grassetto con prefisso `» ` e lore "Categoria selezionata"; le altre nome grigio e lore "Clicca per aprire questa categoria". Dopo l'ultima scheda c'è un separatore ciano; al centro (slot 4) l'icona della categoria attiva (non cliccabile); cornice ciano nell'ultimo slot;
  - le **offerte** sono centrate nell'area contenuti: 1 offerta al centro, 2-7 in una riga centrata, fino a 28 nella griglia 4x7 (prima erano allineate in alto a sinistra);
  - il click su una scheda cambia categoria e aggiorna la GUI; il click su un'offerta esegue lo stesso acquisto/riscatto di `/shop buy <offerta>`.
  - **Offerte kit (0.28.0)**: icona = `icon` personalizzata del kit (componenti/NBT preservati, quantità 1) oppure primo oggetto del kit; titolo = `displayName`; lore = `description` (se presente, righe da `\n`/`\R`, colori legacy, grigio non corsivo, riga vuota separatrice) e, se `firstJoin = true`, riga dorata `Riscatto automatico al primo join` / `Automatic claim on first join`, seguite dalle righe informative di tipo/prezzo/stato/cooldown/numero oggetti.

### Player Management (`[player]` in `serverwelcome-common.toml`, 0.15.0)

Sezione `[player]` aggiunta automaticamente da FML ai file esistenti. Tutti i valori sono ricaricati a caldo; a ogni reload FML (`ConfigManager.onConfigReloading` → `PlayerManager.onConfigReloadScheduled`) gli stati temporanei vengono riallineati ai flag, i menu dei comandi disattivati chiusi e l'albero comandi dei player online reinviato (`/utils reload` fa lo stesso).

| Chiave | Default | Descrizione |
|---|---|---|
| `player.enabled` | `true` | Interruttore di config del modulo `player` (oltre allo stato in `serverwelcome-modules.toml` e a `/utils player enable\|disable`). |
| `player.feed` | `true` | Abilita `/feed [player]` (fame 20, saturazione 20.0; non tocca la salute). |
| `player.heal` | `true` | Abilita `/heal [player]` (salute al massimo, effetti di `healEffects`, spegne il fuoco se `healExtinguishFire`; non tocca fame/saturazione). |
| `player.fly` | `true` | Abilita `/fly [player]` (Sopravvivenza/Avventura via attributo `neoforge:creative_flight`; non cambia la modalità; non applicabile in Creativa/Spettatore). |
| `player.god` | `true` | Abilita `/god [player]` (annulla ogni danno in arrivo, inclusi `/kill` e vuoto; movimento e oggetti normali). |
| `player.enderchest` | `true` | Abilita `/enderchest [player]` (proprio ender chest vanilla; di un altro giocatore in sola lettura). |
| `player.workbench` | `true` | Abilita `/workbench` (crafting table virtuale, ricette vanilla). |
| `player.hat` | `true` | Abilita `/hat` (scambia l'oggetto in mano principale con lo slot testa, qualunque oggetto). |
| `player.ping` | `true` | Abilita `/ping [player]` (latenza in ms; l'argomento richiede un giocatore online). |
| `player.playtime` | `true` | Abilita `/playtime [player]` (giorni/ore/minuti; l'argomento funziona anche offline leggendo il playerdata). |
| `player.invsee` | `true` | Abilita `/invsee <player>` (armatura, offhand, inventario, hotbar). |
| `player.trash` | `true` | Abilita `/trash` (cestino temporaneo 9x6 svuotato alla chiusura). |
| `player.repair` | `true` | Abilita `/repair [all]` (mano principale; `all` con `repairAllEnabled` e permesso `serverutils.repair.all`). |
| `player.invseeEditable` | `false` | `false` = `/invsee` apre una copia in sola lettura (nessun click possibile); `true` = menu live modificabile collegato all'inventario reale del target (`InvseeMenu`, 90 slot: area inferiore = inventario del viewer, o segnaposto se il target è il viewer). |
| `player.repairAllEnabled` | `true` | Abilita `/repair all`. |
| `player.flyPersistOnReconnect` | `true` | `true` = lo stato di `/fly` è salvato in `serverwelcome:fly` e ripristinato al login; `false` = si azzera al logout (attributo e flag rimossi). |
| `player.godPersistOnReconnect` | `true` | `true` = lo stato di `/god` è salvato in `serverwelcome:god` e ripristinato al login; `false` = si azzera al logout. |
| `player.healExtinguishFire` | `true` | `/heal` spegne anche il fuoco addosso. |
| `player.healEffects` | 17 effetti negativi vanilla | Lista di ID registro rimossi da `/heal` (default: `slowness`, `mining_fatigue`, `nausea`, `blindness`, `hunger`, `weakness`, `poison`, `wither`, `unluck`, `levitation`, `bad_omen`, `trial_omen`, `darkness`, `wind_charged`, `weaving`, `oozing`, `infested`). Vuota = nessun effetto rimosso; voci non valide ignorate con avviso. |

- **Disattivare un singolo comando**: impostare a `false` il flag corrispondente (es. `player.hat = false`). Il comando sparisce dall'albero e dai suggerimenti, non è eseguibile nemmeno da console/`execute`, `/utils help` e `/utils info` si aggiornano (`N/12 comandi`); gli altri comandi restano attivi. Se un menu del comando disattivato è aperto viene chiuso; per `fly`/`god` gli stati attivi vengono rimossi (i flag persistiti restano e tornano se il flag viene riattivato).
- **Disattivare il modulo**: `/utils player disable` (o `/utils module disable player`): tutti i 12 comandi spariscono e diventano non eseguibili ovunque, i menu aperti vengono chiusi, volo/god tolti ai giocatori online, playtime in pausa; `serverwelcome:playtime`, `serverwelcome:fly`, `serverwelcome:god` restano intatti. `/utils player enable` riattiva comandi e stati persistiti. Lo stato del modulo è in `serverwelcome-modules.toml` (`player = true|false`) e sopravvive ai riavvii.
- **Playtime**: `serverwelcome:playtime` (long, secondi) cresce di 1 al secondo per ogni giocatore online mentre il modulo è attivo (anche se il comando `/playtime` è disattivato); salvato nel playerdata con il resto di `PlayerPersisted` (logout, autosave, stop) e mai azzerato dai riavvii. Per i giocatori offline `/playtime <player>` legge `usercache.json`/UUID offline e il file playerdata senza caricarli nel mondo.
- **Stato di volo e god**: `serverwelcome:fly` e `serverwelcome:god` vengono scritti solo se la persistenza è attiva; al login vengono ripristinati solo con persistenza attiva, comando attivo e modulo attivo, altrimenti l'eventuale attributo di volo salvato viene azzerato. `fly` usa l'attributo NeoForge `neoforge:creative_flight` (in 1.21.11 `Abilities.mayfly` è deprecato): client e server leggono `Player#mayFly()`, quindi doppio salto e volo funzionano anche se `abilities.mayfly` resta `false` in Sopravvivenza; l'attributo sopravvive a morte/respawn e cambio dimensione. `god` annulla `LivingIncomingDamageEvent` (nessun danno, nessuna durabilità consumata, nessun knockback), incluso `/kill`: per uccidere un giocatore in god va prima disattivato `/god`.
- **Permessi** (`serverutils.*`, 20 nodi `PermissionNode`): `feed`/`feed.others`, `heal`/`heal.others`, `fly`/`fly.others`, `god`/`god.others`, `enderchest`/`enderchest.others`, `workbench`, `hat`, `ping`/`ping.others`, `playtime`/`playtime.others`, `invsee`, `trash`, `repair`/`repair.all`. I nodi `.others` sono indipendenti: chi ha solo `.others` vede il comando ma può usarlo solo con un giocatore come argomento; chi ha solo il nodo base usa solo la forma senza argomento. I permessi si assegnano ai gruppi (es. `/utils group perm add vip serverutils.feed`) oppure tramite un handler `PermissionAPI`. Su NeoForge non esiste LuckPerms: non è richiesta alcuna dipendenza.
- **Menu**: tutti i menu del modulo implementano `PlayerModuleMenu` e vengono chiusi in sicurezza alla disattivazione del modulo o del comando; il cursore viene restituito al giocatore da `AbstractContainerMenu.removed`. `/invsee` in sola lettura e `/enderchest <player>` usano `ReadOnlySnapshotMenu` (copia, click e shift-click ignorati); `/invsee` modificabile usa `InvseeMenu` (slot reali del target, armatura con `canEquip` e `PREVENT_ARMOR_CHANGE`, offhand con `onEquipItem`, `stillValid` falso se il target esce o muore); `/trash` usa `TrashMenu` (contenuto azzerato in `removed`).

### Messaggi automatici (`[broadcast]` in `serverwelcome-common.toml`, `config/serverwelcome-broadcasts.toml`, 0.16.0; suono 0.17.0; per-broadcast 0.19.0)

Modulo `broadcast`: invia i broadcast a rotazione ai giocatori, in tutti i mondi o solo in quelli scelti. **Ogni broadcast ha testo, intervallo e suono di notifica indipendenti** (formato 0.19).

```toml
# serverwelcome-common.toml
[broadcast]
enabled = true

# serverwelcome-broadcasts.toml (formato 0.19)
worlds = ["*"]

[[broadcasts]]
text = "&6[Server Utils] &fBenvenuto su &e{server}&f!"
intervalSeconds = 300
soundEnabled = true
soundId = "minecraft:block.note_block.pling"
soundVolume = 0.9
soundPitch = 1.4

[[broadcasts]]
text = "&6[Server Utils] &fUsa &e/utils help &fper vedere i comandi disponibili."
intervalSeconds = "5m"   # 300 s: dalla 0.21.0 anche "30s", "15m", "2h", "1d"
soundEnabled = true
soundId = "minecraft:block.note_block.pling"
soundVolume = 0.9
soundPitch = 1.4
```

| Chiave / campo | Default | Descrizione |
|---|---|---|
| `broadcast.enabled` (common) | `true` | Interruttore di config del modulo (insieme allo stato in `serverwelcome-modules.toml`: `/utils module enable\|disable broadcast`). Con `false` il timer si ferma e `send` risponde "Questa funzione è disattivata"; i broadcast restano modificabili e il file intatto |
| `worlds` (globale) | `["*"]` | Mondi destinatari per tutti i broadcast: `["*"]` = tutti i mondi (anche dimensioni moddate); altrimenti elenco di dimensioni (es. `["minecraft:overworld", "minecraft:the_nether"]`). Con `*` presente vale solo `*`; voci non valide ignorate con avviso; rimuovendo l'ultima dimensione da comando si torna a `*` |
| `[[broadcasts]].text` | 2 testi predefiniti | Testo del broadcast (max 512 caratteri, niente a capo). Colori legacy `§`/`&`; `{server}` sostituito con `welcome.serverName`. Broadcast senza text / vuoto / troppo lungo / con a capo → ignorato con avviso |
| `[[broadcasts]].intervalSeconds` | `300` | Attesa **prima** di questo broadcast (5..604800 secondi = 7 giorni; dalla 0.21.0 anche stringa durata `"30s"`, `"15m"`, `"2h"`, `"1d"`, `"1h 30m"`): dopo il broadcast precedente (o dall'avvio) si aspetta questo valore prima di inviarlo; fuori range/non valido → default 300 con avviso (`/utils broadcast interval <indice> <durata>`) |
| `[[broadcasts]].soundEnabled` | `true` | Attiva/disattiva il suono di notifica per questo broadcast (`/utils broadcast sound <indice> on\|off`) |
| `[[broadcasts]].soundId` | `"minecraft:block.note_block.pling"` | Suono di notifica di questo broadcast: qualsiasi suono vanilla del registro (`BuiltInRegistries.SOUND_EVENT`, es. `minecraft:entity.experience_orb.pickup`, `minecraft:block.note_block.bell`); `/utils broadcast sound <indice> set <suono>`; id non valido nel file → default con avviso |
| `[[broadcasts]].soundVolume` | `0.9` | Volume del suono (0.1..2.0; moltiplicato per `[sounds] volume`; fuori range → default con avviso; `/utils broadcast sound <indice> volume <v>`) |
| `[[broadcasts]].soundPitch` | `1.4` | Pitch del suono (0.5..2.0; fuori range → default con avviso; `/utils broadcast sound <indice> pitch <v>`) |

- **Migrazione automatica** dal formato 0.16-0.18 (`intervalSeconds`/`soundEnabled`/`soundId`/`soundVolume`/`soundPitch` globali + `messages` come lista di stringhe): all'avvio o a `/utils reload` ogni vecchio messaggio diventa un `[[broadcasts]]` con l'intervallo e il suono globali del file; log `File messaggi automatici in formato 0.16-0.18: convertito a [[broadcasts]] (N broadcast)` e file riscritto nel nuovo formato. Max 100 broadcast; lista vuota = `broadcasts = []`.
- **Timer**: a ogni tick del server viene scalato il conto alla rovescia; allo scadere dell'intervallo del prossimo broadcast lo invia ai soli giocatori nei mondi selezionati, passa al successivo e ricarica il timer con l'intervallo di quel broadcast. All'avvio, dopo modifiche a testo/intervallo/struttura, reload o riattivazione si riparte con l'intervallo del prossimo broadcast (quello puntato dalla rotazione). Se non c'è nessun giocatore nei mondi scelti il broadcast non viene inviato, l'indice non avanza e si riprova dopo l'intervallo dello stesso broadcast. Le modifiche al solo suono non azzerano il timer. Log: `Messaggi automatici: inviato messaggio i/n a k player (mondi: ...)`; debug `Broadcast: testo inviato: '...' (intervallo=Xs, suono=...)`.
- **Suono di notifica** (0.17.0, per broadcast dalla 0.19.0): quando attivo per quel broadcast, per ogni destinatario (player nei mondi selezionati) il server invia un `ClientboundSoundPacket` con `player.connection.send(...)`: ogni giocatore lo sente una volta sola, alla propria posizione, indipendentemente dalla distanza dagli altri o dalla dimensione; i player fuori dai mondi scelti non ricevono né messaggio né suono. Usa `SoundSource.MASTER` e rispetta `[sounds] enabled` e `[sounds] volume` come gli altri suoni della mod; con `integration.debug = true` logga `[debug] Suono: <player> -> <id> (vol=..., pitch=...)` per ogni destinatario.
- **Comandi admin** (sotto `/utils`, modulo attivo): `/utils broadcast list` (per ogni broadcast `[i] (Xs) testo` e riga `Suono di notifica: attivo/disattivo (suono <id>, volume <v>, pitch <p>)`), `add <testo...>` (nuovo broadcast con intervallo 300 s e suono ding), `set <indice> <testo...>`, `remove <indice>` (indici 1-based), `interval <indice> <durata>` (secondi oppure `30s`, `5m`, `1h`, `1d`), `worlds all | add <dimensione> | remove <dimensione>` (dimensione con identificatore vanilla, es. `minecraft:the_nether`; `worlds add` da `*` passa a solo quella dimensione; suggerimenti dalle dimensioni del server), `send [indice]` (invia subito il prossimo broadcast della rotazione e azzera il timer, oppure quello indicato senza avanzare la rotazione), `sound <indice> [on|off|set <suono>|volume <v>|pitch <v>]` (stato del suono di quel broadcast, attivazione/disattivazione, scelta del suono con suggerimenti dai suoni del registro, volume, pitch).
- **File**: ogni modifica da comando riscrive `serverwelcome-broadcasts.toml` nel formato 0.19 (stringhe con escape di `"`/`\`); `/utils reload` rilegge anche i broadcast (`broadcast=N` nel log; log `Messaggi automatici caricati/ricaricati (N messaggi, intervalli: ..., mondi: ...)`) e in caso di TOML non valido mantiene i dati precedenti con un avviso. Il file è interscambiabile tra NeoForge e Fabric.

### `[sounds]` - suoni vanilla di feedback

| Chiave | Default | Descrizione |
|---|---|---|
| `enabled` | `true` | Attiva i suoni della mod (solo suoni vanilla di Minecraft, nessun asset lato client) |
| `volume` | `1.0` | Moltiplicatore del volume di tutti i suoni (`0` = muto, `1` = default, max `2`; range 0..2) |

Suoni usati (`sound/SoundService`, riprodotti dal server con `Level.playSound` alla posizione del player; in 1.21.11 i suoni UI/note block sono `Holder.Reference<SoundEvent>`). Il suono di notifica dei messaggi automatici (0.17.0) usa invece `ClientboundSoundPacket` al singolo destinatario ed è configurato in `serverwelcome-broadcasts.toml` (`soundEnabled`, `soundId`, `soundVolume`, `soundPitch`), ma rispetta comunque `[sounds] enabled` e il moltiplicatore `[sounds] volume`:

| Evento | Suono vanilla | Volume / pitch base |
|---|---|---|
| Click su scheda del negozio / modulo già nello stato | `ui.button.click` | 0.35 / 1.1 |
| Acquisto riuscito (negozio, kit a pagamento) / modulo attivato-disattivato | `player.levelup` | 0.5 / 1.4 |
| Riscatto kit | `item.pickup` | 0.55 / 1.2 |
| Casa o warp impostato/aggiornato, prezzo warp | `experience.orb.pickup` | 0.55 / 1.25 |
| Casa o warp eliminato | `note_block.bass` | 0.6 / 0.8 |
| Errore (permesso, saldo, limite, nome non valido, offerta non disponibile, ecc.) | `villager.no` | 0.5 / 1.05 |
| Teletrasporto in attesa (delay avviato) | `enderman.teleport` | 0.55 / 1.35 |
| Teletrasporto completato | `player.teleport` | 0.8 / 1.0 |
| Teletrasporto annullato (movimento/danno/modulo/annullamento) | `note_block.bass` | 0.7 / 0.7 |
| Richiesta TPA inviata | `experience.orb.pickup` | 0.5 / 1.5 |
| Richiesta TPA ricevuta | `note_block.pling` | 0.9 / 1.4 |
| Richiesta TPA accettata (destinatario) | `villager.yes` | 0.5 / 1.15 |
| Richiesta TPA rifiutata / annullata / scaduta | `note_block.bass` | 0.6 / 0.85–0.9 |

Con `integration.debug = true` ogni suono viene loggato (`[debug] Suono: <player> -> <id> (vol=..., pitch=...)`).

### `[integration]`

| Chiave | Descrizione |
|---|---|
| `debug` | Log dettagliato delle decisioni (join, prefisso, interazioni, economia, kit, teleportazione, negozio, suoni, reload) |

## Placeholder

- Nei testi `[welcome]`: `{player}` = username, `{server}` = `welcome.serverName`.
- In `prefix.format` e negli override `prefix set`: `{player}` = username, `{rank}` = `displayName` del gruppo **principale** (fallback: id gruppo; se il player non ha gruppo o `perms.enabled=false`, `displayName` di `perms.defaultGroup`).
- In `prefix.addonFormat`: `{addon}` = `displayName` del gruppo secondario, `{player}` = username; le etichette dei gruppi aggiuntivi vengono accodate al prefisso principale.

## Lingua dei testi (italiano / inglese)

La mod sceglie la lingua dei testi mostrati a ciascun player in base alla **lingua del suo client** (`en`, `en_us`, `en_gb`, ... → inglese; qualsiasi altra lingua, inclusi `it_it` e le lingue non tradotte → italiano predefinito). Non serve scaricare nulla sul client.

- **Dialog di benvenuto**: con client inglese usa `titleEnglish`, `bodyEnglish`, `buttonEnglish` (se una voce è vuota usa la corrispondente `title`/`body`/`button`). Default: `Welcome to {server}!`, `Hi {player}, have a great adventure!`, `Continue`.
- **Messaggio restrizioni**: con client inglese usa `messageEnglish` (default `You can't interact with this.`), altrimenti `message`.
- **Risposte dei comandi `/utils ...`, `/serverkits`, `/shop`, `/balance` e comandi Player Management (`/feed`, `/heal`, `/fly`, `/god`, `/hat`, `/repair`, `/ping`, `/playtime`, `/invsee`, `/enderchest`, `/trash`)**: tradotte automaticamente (italiano/inglese) in base alla lingua di chi esegue il comando (es. `Your balance: $10.00` con client inglese, `Il tuo saldo: $10.00` con client italiano). Console e command block ricevono l'italiano; `execute as <player> run utils ...` usa la lingua del player.
- **Log del server**: sempre in italiano (console/file di log), indipendentemente dalla lingua del client.
- Per personalizzare i testi inglesi basta modificare le chiavi `...English` in `serverwelcome-common.toml` (hot reload FML) o `messageEnglish`; nessuna ricompilazione.
- Il prefisso (`prefix.format`, `displayName` dei gruppi) e i nomi dei gruppi non sono tradotti automaticamente: sono testi unici scelti dall'admin (si possono cambiare con `/utils group displayname` o `prefix set`).

## Sicurezza dei comandi

Il comando principale è **`/utils`** (corto), con gli alias `/serverutils` e `/serverwelcome` (stesso albero di comandi; dalla 0.9.0 il nome della mod è **Server Utils**, ma mod id `serverwelcome`, file `serverwelcome-*.toml`, chiavi dati `serverwelcome:*` e nodi permesso `serverwelcome.*` restano invariati per compatibilità). **`/utils help` e `/utils info` sono pubblici**: chiunque può vedere l'elenco comandi (senza la sezione admin) e lo stato/versione della mod. Tutti i sottocomandi admin (`reload`, `module`, `player`, `welcome`, `prefix`, `group`, `interaction`, `economy`, `warp`, `kit`, `broadcast` — modifica di configurazione, moduli, gruppi, prefissi, dialogo, restrizioni, economia, warp, kit, messaggi automatici) richiedono il permesso admin sul rispettivo nodo (`requires(canAdmin)`): **gruppo interno `serverwelcome.admin` → OP level 2 → `PermissionAPI`** (console e command block passano dal permesso del command source). Inoltre i sottocomandi delle funzioni modulari (`welcome`, `prefix`, `group`, `interaction`, `economy`, `warp`, `kit`, `broadcast`) e i comandi pubblici `/balance`, `/serverkits`, `/shop`, `/sethome`, `/home`, `/delhome`, `/homes`, `/warp`, `/warps`, `/tpa`, `/tpaccept`, `/tpdeny`, `/tpcancel` sono disponibili solo se il relativo modulo (e per i sottomoduli il padre `teleportation`) è attivo; `help`, `info`, `reload`, `module` e `player` restano sempre disponibili. **Player Management (0.15.0)**: i comandi `/feed`, `/heal`, `/fly`, `/god`, `/enderchest`, `/workbench`, `/hat`, `/ping`, `/playtime`, `/invsee`, `/trash`, `/repair` compaiono per un player solo se il modulo `player` è attivo, il flag `[player]` del comando è `true` e il player ha il permesso `serverutils.<comando>` (oppure `serverutils.<comando>.others` per usare l'argomento `<player>`; per `/repair all` serve `serverutils.repair` + `serverutils.repair.all`). Stessa catena di fallback (gruppo interno → OP level 2 → `PermissionAPI`); console e command block usano il permesso del command source (OP level 2). I nodi sono `serverutils.*` (i nodi storici restano `serverwelcome.*`). `/setwarp` e `/delwarp` richiedono il modulo `warps` attivo e, per un player, il permesso admin oppure `serverwelcome.warps.admin` (console/command block dal permesso del command source). L'uso dei warp con `warps.defaultAvailable=false` richiede `serverwelcome.warps.use` o un permesso di gestione. Un player senza permesso non vede i sottocomandi admin nel command tree e non può modificare nulla; i gruppi predefiniti `member` e `vip` non hanno `serverwelcome.admin` (`vip` ha solo il bypass delle restrizioni), quindi un player normale o `vip` può usare solo i comandi pubblici dei moduli attivi. Per uno staff non OP che deve usare i comandi ma subire le restrizioni, usare un gruppo con solo `serverwelcome.admin` (vedi esempio `admin` sotto); i permessi via gruppo interno restano validi anche con il modulo `perms` disattivato.

**Hardening 0.18.0 (identità del chiamante)**: tutti i controlli di permesso sui comandi (`canAdmin` per `/utils`, `PlayerPermissions.has` per i comandi Player Management, `/setwarp`/`/delwarp`) valutano il **vero chiamante** del comando, ricavato dal campo `source` originale di `CommandSourceStack` (Mixin `CommandSourceStackAccessor`) e abbinato per identità al `ServerPlayer#commandSource()`: `/execute as <altro>` cambia l'entity su cui agisce il comando ma **non** i permessi valutati, che restano quelli di chi ha digitato il comando (se un player non-admin riuscisse a usare `/execute`, non otterrebbe i permessi dell'entity sostituita). Console, RCON, command block e funzioni non hanno un chiamante player e usano il permesso del command source (OP level 2+). In caso di errore nel recupero del chiamante si applica il fail-closed (nessun permesso da gruppo interno per i player). Con `integration.debug = true` il log mostra `Chiamante comando: player=<x> (entity=<y>)` oppure `sorgente non-player (entity=<y>)`. In vanilla `/execute` richiede già OP level 2; OP level 2+ resta amministratore per progetto. I dati di gruppo/permesso vivono solo lato server (Data Attachment/`PlayerPersisted`) e non sono modificabili dal client; i nodi sono confrontati per nome esatto (nessun wildcard).

## Cambiare il prefisso (parola, formato, override)

- **Parola del prefisso standard per gruppo, da comando** (es. `[Novizio]` → `[Membro]`): `/utils group displayname member Membro`. Il comando aggiorna `displayName` in `config/serverwelcome-groups.toml` (preservando commenti e altri gruppi), ricarica i gruppi e riapplica subito il prefisso ai player online. Gruppo inesistente o nome vuoto/troppo lungo (max 64) → errore. Il nome può contenere colori legacy (`&` in chat, `§` in console): vengono interpretati nel prefisso (es. `&6Membro`); le parentesi e gli altri colori restano nel template.
- **Parola del prefisso per gruppo, da file**: in alternativa modificare `displayName` in `config/serverwelcome-groups.toml` e eseguire `/utils reload` (o riavviare).
- **Formato globale** (colori, parentesi, posizione): `prefix.format` in `serverwelcome-common.toml`, ad esempio `"§6[{rank}] §f"` oppure `"&7[&6{rank}&7] &f"`; il hot reload FML lo applica subito ai player online. Dalla 0.29.1 se `{rank}` inizia con codici colore legacy, la parentesi aperta prende lo stesso colore del `displayName` (es. `&9Helper` → `[Helper]` tutto blu).
- **Override per singolo player** (parola o testo completamente personalizzato):
  - `/utils prefix set <player> &6[Capo] &f` imposta l'override (accetta anche testo semplice, es. `cappella` → `cappella Dev`); i placeholder `{player}` e `{rank}` funzionano anche qui (es. `&d[{rank}] &7{player} &f`);
  - `/utils prefix clear <player>` rimuove l'override e torna a `prefix.format`;
  - l'override è salvato in `serverwelcome:prefix` (dentro `PlayerPersisted`), sopravvive a restart e respawn; è attivo solo con `prefix.customOverridesEnabled = true` (altrimenti viene ignorato e `prefix set` è rifiutato);
  - il prefisso del player viene aggiornato immediatamente (nessun reload necessario).
- **Colori**: codici legacy `§` (nei file) oppure `&` (utile in chat, dove `§` non è digitabile): `0-9`/`a-f` colori, `k-o` stili, `r` reset. Un codice non valido resta testo letterale.
- **Limite**: il prefisso del team (modalità `scoreboard`) compare in tab list, nametag e chat vanilla; nella chat gestita da plugin (es. EssentialsX Chat) può non comparire o comparire due volte se sommati — scegliere una sola fonte.

## Comandi

Comando principale **`/utils`** (alias `/serverutils` e `/serverwelcome`). `/utils help` e `/utils info` sono pubblici; tutti gli altri richiedono `serverwelcome.admin` (gruppo interno, PermissionNode o OP level 2).

| Comando | Descrizione |
|---|---|
| `/utils help` | (pubblico) Elenco comandi pubblici; per gli admin anche i comandi admin e gli alias. IT/EN |
| `/utils info` | (pubblico) Nome Server Utils, versione (da FML), versione NeoForge, stato di caricamento (mod/config/kit), stato delle funzioni, comandi principali. IT/EN |
| `/utils reload` | Ricarica la config (inclusi gruppi, `serverwelcome-modules.toml`, `serverwelcome-warps.toml`, `serverwelcome-broadcasts.toml`, `serverwelcome-spawn.toml`, `serverwelcome-clearlag.toml`, i file Login e `serverwelcome-customheads.toml`), riapplica il prefisso ai player online e aggiorna l'albero comandi |
| `/utils update [check]` | (admin, 0.25.0) Controlla l'ultima release GitHub e, senza `check`, scarica, verifica (dimensione, SHA-256, metadati) e installa il jar adatto al loader in `mods/`; poi basta riavviare il server. `check` fa solo il controllo. Vedi sezione Aggiornamento automatico |
| `/utils module list` | Elenca i 17 moduli con stato (attivo/disattivo), gerarchia (sottomoduli di `teleportation`), dipendenze e nota se il flag `enabled` di config li tiene spenti |
| `/utils module enable <modulo>` | Attiva un modulo (verifica dipendenze obbligatorie e modulo padre), salva `serverwelcome-modules.toml` e applica subito gli effetti |
| `/utils module disable <modulo>` | Disattiva un modulo (rifiuta se richiesto da un altro modulo attivo; il padre disattiva i sottomoduli preservandone lo stato), salva e applica subito gli effetti |
| `/utils player enable` / `/utils player disable` | Scorciatoia per attivare/disattivare il modulo Player Management (equivale a `/utils module enable\|disable player`; sempre disponibile per gli admin) |
| `/utils welcome <player>` | Invia il dialog manualmente |
| `/utils prefix set <player> <testo...>` | Imposta override prefisso (aggiorna il player se online) |
| `/utils prefix clear <player>` | Rimuove override (aggiorna il player se online) |
| `/utils group list` | Elenca i gruppi con tipo (`principale`/`secondario`), `displayName` e permessi |
| `/utils group get <player>` | Mostra gruppo principale, gruppi aggiuntivi ed elenco dei permessi effettivi (unione principale + aggiuntivi) |
| `/utils group create <id> <primary\|secondary> [displayName...]` | Crea un nuovo gruppo vuoto (id `[a-z0-9_-]`, max 32; displayName default = id); salvato in `serverwelcome-groups.toml` |
| `/utils group delete <gruppo>` | Elimina un gruppo (rifiuta gruppo predefinito o usato come principale da player online; rimuove il gruppo dagli aggiuntivi dei player online) |
| `/utils group set <player> <group>` | Imposta il gruppo **principale** (solo gruppi `primary`) e aggiorna prefisso e albero comandi |
| `/utils group add <player> <group>` | Aggiunge un gruppo **aggiuntivo** (`secondary`) al player e aggiorna prefisso e albero comandi |
| `/utils group remove <player> <group>` | Rimuove un gruppo aggiuntivo dal player e aggiorna prefisso e albero comandi |
| `/utils group type <group> <primary\|secondary>` | Cambia il tipo di un gruppo (vincoli: non secondario se gruppo predefinito o principale di un player online) |
| `/utils group perm add\|remove <group> <permesso>` | Aggiunge/rimuove un permesso dal gruppo (validazione `[A-Za-z0-9_.:*-]{1,128}`, wildcard `*` inclusa; suggerimenti Tab con nodi interni, plugin/mod del catalogo rilevati e `minecraft.command.*`/comandi vanilla; aggiorna l'albero comandi) |
| `/utils setspawn [player]` | (modulo `spawn`, admin) Imposta lo spawn del server sul blocco esatto dove si trova il player (o il player indicato) e lo salva in `serverwelcome-spawn.toml`; da quel momento chi entra spawna lì (vedi sezione Spawn) |
| `/utils clearlag status\|list`, `now\|clear`, `on\|off`, `interval <durata>`, `warning [on\|off\|delay <durata>\|text <testo...>]`, `message [on\|off\|text <testo...>]`, `minage <durata>`, `exclude list\|add\|remove <pattern>`, `worlds all\|add\|remove <dimensione>` | (modulo `clearlag`, admin) Stato, pulizia manuale, pulizia automatica on/off, intervallo, avviso (on/off, anticipo, testo), messaggio di pulizia (on/off, testo), età minima dei drop, esclusioni e mondi; tutto salvato in `serverwelcome-clearlag.toml` (vedi sezione ClearLag) |
| `/utils login settings\|timeout <durata>\|lockout <durata>\|status\|reset\|unpremium <player>` | (modulo `login`, admin, 0.25.1) Impostazioni Login, timer di autenticazione, durata blocco tentativi, stato account, reset password, rimozione flag premium (vedi sezione Login) |
| `/register <password> <conferma>` (alias `/reg`), `/login <password>` (alias `/l`), `/changepassword <vecchia> <nuova>`, `/premium [confirm]` | (pubblici, modulo `login` attivo) Registrazione, accesso, cambio password e attivazione della verifica premium Mojang (vedi sezione Login) |
| `/customheads [categoria]` | (pubblico, modulo `customheads` attivo, permesso `serverwelcome.customheads.use`) Apre il menu Custom Heads, sulla categoria indicata o sulla prima (vedi sezione Custom Heads) |
| `/utils heads list\|info\|add\|remove\|rename\|settexture\|setcategory\|give\|reload` e `/utils heads category list\|add\|rename\|seticon\|remove\|move` | (modulo `customheads`, admin, 0.26.0-0.26.1) Gestione teste e categorie Custom Heads: elenco/dettagli, aggiunta (Base64/URL/hash), rimozione, rinomina, texture, categoria, consegna diretta, ricarica; categorie (max 9) con icona e ordine (vedi sezione Custom Heads) |
| `/utils group displayname <group> <nome...>` | Cambia il nome visualizzato del gruppo (parola di `{rank}` per i principali, etichetta in `prefix.addonFormat` per i secondari), lo salva e aggiorna subito il prefisso dei player online |
| `/utils interaction list` | Mostra flag e liste correnti delle restrizioni di interazione |
| `/utils interaction block add\|remove <valore>` | Aggiunge/rimuove un blocco, tag o wildcard da `interaction.blockedBlocks` (salvato in `serverwelcome-common.toml`, attivo subito) |
| `/utils interaction entity add\|remove <valore>` | Aggiunge/rimuove un'entità o wildcard da `interaction.blockedEntities` (salvato in `serverwelcome-common.toml`, attivo subito) |
| `/balance` (alias `/bal`, `/money`) | Mostra il proprio saldo a tutti i player; `/balance <player>` (permesso admin) mostra quello di un altro player |
| `/utils economy list` | Mostra le impostazioni dell'economia |
| `/utils economy interval <durata>` | Ogni quanto dare la ricompensa per il tempo giocato (`0`–`604800` secondi, `0` = disattivata; accetta anche `30s`, `15m`, `2h`, `1d`) |
| `/utils economy playreward <importo>` | Importo della ricompensa per il tempo giocato |
| `/utils economy mobreward <importo>` | Importo della ricompensa per kill di mob |
| `/utils economy playerreward <importo>` | Importo della ricompensa per kill di player |
| `/utils economy give\|take\|set <player> <importo>` | Gestisce manualmente il saldo di un player |
| `/utils warp list` | Elenca i warp configurati con coordinate e prezzo (admin, modulo `warps` attivo) |
| `/utils warp setprice <warp> <prezzo>` | Imposta il prezzo di utilizzo di un warp (0 = gratuito), salvato in `serverwelcome-warps.toml` |
| `/utils kit create\|replace\|delete\|displayname\|description\|icon\|firstjoin\|set\|cooldown\|list\|give ...` | Gestione kit: cooldown per kit (`/utils kit cooldown <id> <durata>`, 0 = nessuno, es. `30m`, `1d`), nome (`displayname`), descrizione, icona e riscatto automatico al primo join dalla 0.28.0 (`description <id> <testo...>\|clear`, `icon <id>\|clear`, `firstjoin <id> on\|off`; vedi sezione Kit) |
| `/utils broadcast list` | (modulo `broadcast`) Mostra stato, mondi e per ogni broadcast `[i] (Xs) testo` + riga del suono di notifica |
| `/utils broadcast add <testo...>` / `set <indice> <testo...>` / `remove <indice>` | Aggiunge un broadcast (default intervallo 300 s e suono ding), ne aggiorna il testo o lo rimuove (indici 1-based); salva `serverwelcome-broadcasts.toml` |
| `/utils broadcast interval <indice> <durata>` | Imposta l'intervallo di attesa prima di quel broadcast (5..604800 secondi; secondi oppure `30s`, `5m`, `1h`, `1d`, `1h30m`) |
| `/utils broadcast worlds all \| add <dimensione> \| remove <dimensione>` | Sceglie i mondi destinatari (globali): `all` = tutti (`*`), `add` aggiunge una dimensione (da `*` passa a solo quella), `remove` la toglie (l'ultima rimossa riporta a tutti i mondi) |
| `/utils broadcast send [indice]` | Invia subito il prossimo broadcast (o quello indicato, 1-based) ai giocatori nei mondi selezionati |
| `/utils broadcast sound <indice>` | Mostra il suono di notifica di quel broadcast (attivo/disattivo, id, volume, pitch) |
| `/utils broadcast sound <indice> on\|off \| set <suono> \| volume <v> \| pitch <v>` | Attiva/disattiva il suono di quel broadcast o ne imposta id (registro, es. `minecraft:block.note_block.pling`), volume (0.1..2.0) e pitch (0.5..2.0) |
| `/day`, `/night` | (modulo `shortcommands`; admin) Portano l'orario a giorno (1000 tick) o notte (13000 tick) nella dimensione del chiamante |
| `/creative [player]`, `/survival [player]`, `/adventure [player]`, `/spectator [player]` | (modulo `shortcommands`; admin) Impostano la modalità di gioco del chiamante o del player indicato (come `/gamemode <modo> [player]`) |
| `/serverkits` (`shop`, `list`, `claim <kit>`, `buy <kit>`) | Comandi pubblici dei kit; `shop` apre il negozio sulla scheda Kit |
| `/shop` / `/shop buy <offerta>` | (pubblico) Apre il negozio generico (schede Kit, Case, TPA) / acquista un'offerta (`homes_slot`, `tpa_cooldown`, ...) con lo stesso percorso del click |
| `/sethome [nome]`, `/home [nome]`, `/delhome [nome]`, `/homes` | (pubblici, modulo `homes`) Gestione e teletrasporto alle case del player |
| `/warp [nome]`, `/warps` | (pubblici, modulo `warps`) Teletrasporto e elenco dei warp globali |
| `/setwarp <nome>`, `/delwarp <nome>` | (modulo `warps`; admin o `serverwelcome.warps.admin`) Crea/aggiorna o elimina un warp nella posizione attuale |
| `/tpa <player>`, `/tpaccept [player]`, `/tpdeny [player]`, `/tpcancel` | (pubblici, modulo `tpa`) Richieste di teletrasporto tra player |
| `/feed [player]` | (modulo `player`, `serverutils.feed` / `serverutils.feed.others`) Fame al massimo e saturazione piena; non tocca la salute. Dalla console serve il giocatore |
| `/heal [player]` | (modulo `player`, `serverutils.heal` / `.others`) Salute al massimo, rimuove gli effetti negativi di `player.healEffects`, spegne il fuoco; non tocca fame/saturazione |
| `/fly [player]` | (modulo `player`, `serverutils.fly` / `.others`) Attiva/disattiva il volo in Sopravvivenza/Avventura (non in Creativa/Spettatore); stato mantenuto a respawn/cambio dimensione |
| `/god [player]` | (modulo `player`, `serverutils.god` / `.others`) Attiva/disattiva l'invulnerabilità (incluso `/kill`); movimento e oggetti normali |
| `/enderchest [player]` | (modulo `player`, `serverutils.enderchest` / `.others`) Apre il proprio ender chest; quello di un altro giocatore in sola lettura |
| `/workbench` | (modulo `player`, `serverutils.workbench`) Apre una crafting table virtuale |
| `/hat` | (modulo `player`, `serverutils.hat`) Scambia l'oggetto in mano principale con lo slot testa |
| `/ping [player]` | (modulo `player`, `serverutils.ping` / `.others`) Latenza in millisecondi; giocatore offline → messaggio |
| `/playtime [player]` | (modulo `player`, `serverutils.playtime` / `.others`) Tempo di gioco totale in giorni/ore/minuti (anche offline) |
| `/invsee <player>` | (modulo `player`, `serverutils.invsee`) Inventario del giocatore (armatura, offhand, inventario, hotbar): sola lettura o modificabile con `player.invseeEditable` |
| `/trash` | (modulo `player`, `serverutils.trash`) Cestino temporaneo: gli oggetti vengono eliminati alla chiusura |
| `/repair [all]` | (modulo `player`, `serverutils.repair`; `all` richiede `serverutils.repair.all` e `player.repairAllEnabled`) Ripara l'oggetto in mano o tutto l'inventario (solo oggetti con durabilità) |

> Stato di implementazione (0.17.0): tutti i sottocomandi sono funzionanti (`help`, `info` pubblici; `reload`, `module list/enable/disable`, `welcome`, `group get/set/displayname`, `prefix set/clear`, `interaction list/block/entity add|remove`, `economy list/interval/playreward/mobreward/playerreward/give/take/set`, `warp list/setprice`, `kit create/replace/delete/displayname/set/cooldown/list/give` (cooldown dalla 0.20.0), `broadcast list/add/set/remove/interval/worlds/send/sound` admin, con intervallo e suono per indice dalla 0.19.0) più i comandi pubblici `/balance` (`/bal`, `/money`), `/serverkits`, `/shop`, `/sethome`/`/home`/`/delhome`/`/homes`, `/warp`/`/warps`, `/tpa`/`/tpaccept`/`/tpdeny`/`/tpcancel`, i comandi di gestione warp `/setwarp`/`/delwarp` e i comandi Player Management `/feed`, `/heal`, `/fly`, `/god`, `/enderchest`, `/workbench`, `/hat`, `/ping`, `/playtime`, `/invsee`, `/trash`, `/repair` (con `/utils player enable|disable`). I sottocomandi delle funzioni modulari e i comandi pubblici compaiono solo con il modulo relativo attivo (`/utils module ...`); `help` e `info` si adattano ai moduli attivi. Il comando `help` per un player senza permesso admin mostra solo la sezione pubblica; `info` mostra versione, funzioni effettive, moduli e stato a tutti. Il controllo admin usa il fallback gruppo interno `serverwelcome.admin` → OP level 2 → `PermissionAPI`; console e command block passano dal permesso del command source. In chat si può usare anche il trucco del gruppo `admin` (sotto) per usare i comandi senza OP e senza il bypass delle restrizioni.

Dettagli `group displayname` (Fase 4):

- `group displayname <group> <nome...>` valida il gruppo contro quelli caricati (suggerimenti live; gruppo sconosciuto → errore con elenco disponibili) e il nome (non vuoto dopo trim, massimo 64 caratteri).
- Scrive `displayName = "..."` nella tabella `[[perms.groups]]` del gruppo in `config/serverwelcome-groups.toml` (sostituisce la riga esistente o la inserisce dopo `id`, preservando commenti e altri gruppi); poi rilegge e valida il file. Se qualcosa non torna ripristina il file precedente e i gruppi restano quelli di prima.
- Se il nome è invariato risponde "ha già nome visualizzato ..."; altrimenti mostra il cambio e riapplica il prefisso a tutti i player online (`Prefisso riapplicato ai player online: N`).
- Se il file usa un formato diverso dallo schema `[[perms.groups]]` con una tabella per gruppo, il comando segnala che serve la modifica manuale.

Dettagli `group get/set` (Fase 2-3):

- `group get <player>` mostra il gruppo salvato in `serverwelcome:group`, il display name, se il player è `serverwelcome:initialized` e l'elenco dei permessi del gruppo. Se il gruppo salvato non esiste più in `serverwelcome-groups.toml` lo segnala come "non definito" (nessun permesso); se manca del tutto mostra "nessuno".
- `group set <player> <group>` accetta solo gruppi presenti in `serverwelcome-groups.toml` (suggerimenti live; gruppo sconosciuto → errore con elenco gruppi disponibili), aggiorna `serverwelcome:group` e marca `serverwelcome:initialized = true`; aggiorna subito il prefisso del player (il `{rank}` cambia con il gruppo).

Dettagli `prefix set/clear` (Fase 3):

- `prefix set <player> <testo...>` imposta l'override (salvato in `serverwelcome:prefix`), lo applica subito e risponde con l'anteprima renderizzata e il testo sorgente; rifiuta testo vuoto e, con `prefix.customOverridesEnabled=false`, rifiuta l'operazione.
- `prefix clear <player>` rimuove l'override (se presente) e riapplica `prefix.format`, mostrandolo.
- Il refresh del prefisso avviene anche al logout (rimozione del team `sw_<uuid>`), al reload e all'hot reload di `serverwelcome-common.toml`.

## Esempi d'uso

### Prefisso VIP manuale

```
/utils prefix set Steve &a[VIP] &f
```

(oppure `/utils prefix set Steve §a[VIP] §f` da console/file; in chat vanilla si usa `&` perché `§` non è digitabile. Per tornare al formato predefinito: `/utils prefix clear Steve`.)

### Cambiare il gruppo predefinito

```toml
[perms]
defaultGroup = "member"
```

### Gruppo `admin` senza bypass (esempio, non predefinito)

Per far usare i comandi a uno staff non OP senza esentarlo dalle restrizioni (il bypass arriva da `serverwelcome.bypass.interaction` o dall'OP level 2), puoi crearlo da comando:

```
/utils group create admin primary Admin
/utils group perm add admin serverwelcome.admin
/utils group set <player> admin
```

oppure in `serverwelcome-groups.toml`:

```toml
[[perms.groups]]
id = "admin"
displayName = "Admin"
type = "primary"
permissions = ["serverwelcome.admin"]
```

poi `/utils reload` e `/utils group set <player> admin`. Per aggiungere il prefisso VIP a un admin senza togliergli i comandi: `/utils group add <player> vip` (con `vip` di tipo `secondary`; vedi sopra).

### Vietare anche la rottura di barili e letti

```toml
[interaction]
preventBreakingBlockedBlocks = true
```

### Usare gli eventi NeoForge per il prefisso (senza scoreboard)

```toml
[prefix]
mode = "events"
applyToTabList = true
applyToDisplayName = true    # prefisso davanti al nome in chat e nei messaggi
applyToChat = false          # non sommarlo anche al corpo del messaggio
```

### Messaggi automatici: annuncio periodico solo in Overworld (intervallo e suono per broadcast)

```text
/utils broadcast add &6[Annuncio] &fServer in manutenzione stasera alle 21:00.
/utils broadcast interval 1 2m
/utils broadcast sound 1 set minecraft:block.note_block.bell
/utils broadcast add &b[Tip] &fUsa &e/warp cappella &bper teletrasportarti alla cappella.
/utils broadcast interval 2 30s
/utils broadcast sound 2 off
/utils broadcast send 2
/utils broadcast worlds add minecraft:overworld
/utils broadcast list
```

Risultato: il broadcast #1 (annuncio) viene inviato 120 s dopo il #2 e suona la campanella (`note_block.bell`); il broadcast #2 (tip) viene inviato 30 s dopo il #1 e non ha suono; entrambi vanno solo ai giocatori nell'Overworld. `send 2` invia subito il #2 per prova. Per tornare a tutti i mondi: `/utils broadcast worlds all` (oppure `/utils broadcast worlds remove minecraft:overworld`).

### Kit: cooldown per kit (dalla 0.20.0) e durate brevi (0.21.0)

```text
/utils kit cooldown starter 1h
/utils kit cooldown vip 10m
/utils kit cooldown boom 30s
/utils kit list
```

Risultato: il kit `starter` (anche gratuito) potrà essere riscattato al massimo una volta all'ora (3600 s); `vip` (permanente) una volta ogni 10 minuti (600 s); `boom` (acquisto singolo) una volta ogni 30 secondi. Un secondo tentativo immediato viene rifiutato con il tempo restante (`Attendi ancora N secondi...`), senza addebiti; `serverkits list` e la lore del negozio mostrano il cooldown e il tempo rimanente. Per disattivare il cooldown di un kit: `/utils kit cooldown <id> 0`. **Formati durata (0.21.0)**: valgono per kit, broadcast ed economia: numero intero = secondi (`3600`), altrimenti `s` secondi, `m` minuti, `h` ore, `d` giorni, anche composti (`2m30s`, `1h30m`, `1d12h`; con spazi tra virgolette: `"1h 30m"`); massimo 604800 secondi = `7d`.

### ClearLag: pulizia ogni 15 minuti con avviso e diamanti esclusi

```text
/utils clearlag interval 15m
/utils clearlag warning on
/utils clearlag warning delay 30s
/utils clearlag warning text &e[ClearLag] &fPulizia drop tra &c{seconds}s &7({server})
/utils clearlag message text &a[Pulizia] &fRimossi &e{count} &fdrop.
/utils clearlag exclude add minecraft:diamond
/utils clearlag exclude add #minecraft:swords
/utils clearlag worlds add minecraft:overworld
/utils clearlag status
```

Risultato: pulizia automatica dei drop solo nell'Overworld ogni 900 s; avviso colorato 30 s prima con i secondi effettivi e il nome del server; messaggio di fine pulizia con il numero di drop rimossi anche se 0; diamanti e spade restano a terra. Per una pulizia immediata: `/utils clearlag now` (azzera il timer). Per sospendere solo la pulizia automatica: `/utils clearlag off`; per spegnere tutto il modulo: `/utils module disable clearlag`.

### Login: timer, registrazione e premium

```text
# Admin: imposta timer di autenticazione a 2 minuti e blocco tentativi a 90 secondi
/utils login timeout 2m
/utils login lockout 90s
/utils login settings

# Player al primo join (bloccato finché non si registra)
/register Password123 Password123
/changepassword Password123 NewPassword456

# Player premium (dopo il login): attiva la verifica Mojang e riconnettiti
/premium confirm

# Admin: stato account, reset password, rimozione premium
/utils login status Dev
/utils login reset Dev
/utils login unpremium Dev
```

Risultato: il player non autenticato non può muoversi, interagire, scrivere in chat o usare comandi (tranne `/login`, `/register`, `/premium`); allo scadere del timer viene disconnesso. Dopo `/premium confirm` e riconnessione, l'account premium viene verificato con Mojang e il player entra senza password mantenendo i dati; un client cracked con lo stesso nome viene rifiutato. Per sospendere tutto senza perdere account/config: `/utils module disable login`.

### Custom Heads: usare le teste predefinite, aggiungere teste, categorie e permessi

```text
# Dalla 0.26.1 il file creato all'avvio contiene già 5 categorie e 28 teste predefinite
# con texture abbinate al nome (Mela, Lanterna, Baule, Gatto, Stella, ...): si aprono con /customheads.
# Per aggiungere altre teste o modificare quelle predefinite:

# Admin: crea una nuova categoria e aggiunge teste (Base64, URL o hash; il nome iniziale è l'id)
/utils heads category add drinks Bevande
/utils heads category seticon drinks minecraft:cake
/utils heads add apple food ewogICJ0ZXh0dXJlcyI6...
/utils heads add lantern decorations http://textures.minecraft.net/texture/7fd9ba42...
/utils heads add bone animals 50c410fad8d9d8825ad56b0e443e2777a6b46bfa20dacd1d2f55edc71fbeb06d

# Rinomina con colori e sposta di categoria
/utils heads rename apple Mela &cRossa
/utils heads rename lantern &6Lanterna d'oro
/utils heads setcategory lantern objects

# Consegna diretta e verifica
/utils heads give Dev apple
/utils heads info apple
/utils heads list food

# Permesso ai player (gruppo interno; in alternativa OP level 2 o LuckPerms/PermissionAPI)
/utils group perm add admin serverwelcome.customheads.use
/utils group perm add member serverwelcome.customheads.use

# Player: apre il menu (o direttamente una categoria)
/customheads
/customheads food

# Modifica manuale del file + ricarica
/utils heads reload
/utils reload
```

Risultato: ogni testa è un `minecraft:player_head` con la texture e il nome configurati per quell'id (non quelli di altre teste); il menu mostra le schede delle categorie, le teste giuste con il proprio nome/colore e i tooltip corrispondenti, e il click consegna l'oggetto. Le 28 teste predefinite della 0.26.1 hanno ciascuna la texture che rappresenta il proprio nome (es. `apple` Mela → texture di mela, `chest` Baule → baule, `penguin` Pinguino → pinguino, `ice_cream` Gelato → cono gelato) e si possono rinominare, cambiare di texture, spostare o rimuovere come qualsiasi altra testa. Le teste con la stessa texture ma nome diverso restano separate; solo le teste identiche si impilano. Per disattivare tutto senza perdere il catalogo: `/utils module disable customheads`.

## Note operative su ArcLight

- **Nessuna dipendenza da LuckPerms**: il gruppo è interno alla mod. Gruppo e flag (`serverwelcome:group`, `serverwelcome:initialized`, ...) sono salvati nel persistent data del player sotto `PlayerPersisted` (`NeoForgeData.PlayerPersisted` nel playerdata): sopravvivono a restart, morti e respawn.
- **Permessi verso altri plugin**: il gruppo interno non è visibile ai plugin Bukkit (anche `worldedit.*`, pur accettato e salvato dalla 0.29.0, non arriva a WorldEdit Bukkit senza bridge/forwarding). Su Fabric dalla 0.29.2 il bridge `FabricPermissionBridge` espone i permessi dei gruppi interni via `fabric-permissions-api`, quindi WorldEdit Fabric e gli altri mod dell'API li vedono. Serve un bridge Bukkit opzionale o un plugin permessi compatibile con ArcLight. Per i controlli della mod funzionano gruppo interno (anche con wildcard `*`) + OP + PermissionNode; per i comandi vanilla con requisito di livello vale `minecraft.command.<radice>` del gruppo interno (0.29.0).
- **`arclight.conf`**: verificare `compatibility.forward-permission` (`true`: query permessi delle mod → Bukkit; `reverse`: query Bukkit → sistema permessi mod; `false`: disattivato). La mod ha fallback interni (gruppo + OP), ma l'esito dei `PermissionNode` può dipendere da questa opzione.
- **Client senza la mod**: la mod non registra payload di rete e non usa `displayTest` (in NeoForge 1.21.11 la compatibilità è negoziata sui canali payload); nessun canale non-optional = il client senza mod entra.
- **EssentialsX Chat**: se gestisce la chat, non sommare il prefisso della mod alla chat; usare la mod per tab list/nametag oppure disabilitare il formato chat di EssentialsX.
- **Plugin tab list**: se sovrascrive lo scoreboard, usare `prefix.mode = "events"` per tab list e chat/messaggi (senza nametag) o disabilitare il prefisso mod.
- **`prefix.mode = "events"`**: il nametag sopra la testa non è coperto (è reso dal client con il team prefix dello scoreboard). `applyToDisplayName` (`NameFormat`) mette il prefisso davanti al nome in chat/messaggi; `applyToChat` (`ServerChatEvent`) lo mette davanti al solo testo del messaggio: non attivarli insieme.
- Dopo modifiche a `serverwelcome-common.toml` i nuovi valori sono applicati automaticamente da FML (senza reload) e il prefisso viene riapplicato ai player online; dopo modifiche a `serverwelcome-groups.toml` usare `/utils reload` (riapplica anche il prefisso ai player online). I gruppi già assegnati restano quelli salvati in `serverwelcome:group`; `/utils group set` modifica il gruppo del player, `prefix set/clear` gestisce l'override del prefisso; entrambi aggiornano subito il prefisso del player online. I permessi modificati in `serverwelcome-groups.toml` hanno effetto immediato dopo `/utils reload` (verificato in Fase 2: gruppo `vip` con `serverwelcome.admin` abilita i comandi anche senza OP).
- I colori con `§` richiedono l'helper legacy; per MiniMessage serve la libreria Adventure (non inclusa di default).

## Note operative su Fabric

La versione Fabric 1.21.11 (`fabric/`) usa **gli stessi file e le stesse chiavi** della versione NeoForge: `config/serverwelcome-common.toml`, `serverwelcome-groups.toml`, `serverwelcome-kits.toml`, `serverwelcome-modules.toml`, `serverwelcome-warps.toml`, `serverwelcome-broadcasts.toml`, `serverwelcome-spawn.toml`, `serverwelcome-clearlag.toml`, `serverwelcome-login.toml` e `serverwelcome-login-accounts.toml` (cartella config di Fabric Loader). I file generati da NeoForge possono essere copiati così come sono.

- **Hot reload**: `serverwelcome-common.toml` viene controllato ogni 20 tick (circa 1 s) tramite data/dimensione del file; alla modifica vengono applicati gli stessi effetti del reload FML (validazione, log, riapplicazione prefisso, `PlayerManager.onConfigReloadScheduled`) e, con `debug=true`, il log riporta `Configurazione ricaricata (file modificato)`. `/utils reload` funziona allo stesso modo e rilegge anche il common da disco.
- **`prefix.mode = "events"`**: su Fabric non esistono `NameFormat`/`TabListNameFormat`/`ServerChatEvent`; il prefisso arriva da 3 mixin (`Player.getDisplayName`, `ServerPlayer.getTabListDisplayName`, `ServerGamePacketListenerImpl.broadcastChatMessage`). Stesso comportamento e stessi limiti: il nametag resta scoperto, `applyToDisplayName` mette il prefisso davanti al nome in chat/messaggi, `applyToChat` davanti al solo corpo del messaggio (non attivarli insieme). Il cambio prefisso aggiorna subito la tab list con `ClientboundPlayerInfoUpdatePacket(UPDATE_DISPLAY_NAME)`.
- **Dati player**: stesso contenuto di `PlayerPersisted` ma sotto Data Attachment Fabric: nel playerdata `fabric:attachments` → `serverwelcome:persisted` → chiavi `serverwelcome:*`. Si ispezionano in gioco con `/data get entity <player> fabric:attachments` (incluso `serverwelcome:playtime`, `serverwelcome:balance`, `serverwelcome:group`, `serverwelcome:addon_groups`, `serverwelcome:kits`, `serverwelcome:kit_cooldowns`, `serverwelcome:fly`, `serverwelcome:god`, ecc.). Il playtime offline viene letto dallo stesso percorso.
- **Cooldown kit e durate brevi**: stesso file e stessi dati (`cooldownSeconds` in `serverwelcome-kits.toml`, scadenze in `PlayerPersisted` → `serverwelcome:kit_cooldowns`, `intervalSeconds` in `serverwelcome-broadcasts.toml`), stessi comandi (`/utils kit cooldown <id> <durata>`, `/utils broadcast interval <indice> <durata>`, `/utils economy interval <durata>`) con gli stessi formati durata (`30s`, `15m`, `2h`, `1d`), stessi messaggi e lore nel negozio; nessuna differenza tra i due loader.
- **Permessi**: catena invariata (console/OP level 2 del source → gruppo interno → OP level 2 → provider esterno); su Fabric il provider esterno è LuckPerms tramite `fabric-permissions-api` (`Permissions.check` sui nodi `serverwelcome.*` e `serverutils.*`). Senza LuckPerms il controllo restituisce `false` e valgono gruppi interni/OP, esattamente come su NeoForge senza handler `PermissionAPI`.
- **`/fly`**: su Fabric il permesso di volo usa `abilities.mayfly` + `abilities.flying` vanilla (visibili in `/data get entity <player> abilities`) e il danno da caduta viene annullato mentre il player è in volo; nessun attributo `neoforge:creative_flight`.
- **Interazione**: stessi blocchi/entità predefiniti e stesse chiavi `[interaction]`; i callback sono quelli di Fabric API (`UseBlockCallback`, `UseEntityCallback`, `PlayerBlockBreakEvents.BEFORE`, `AttackEntityCallback`).
- **Messaggi automatici**: stesso file `serverwelcome-broadcasts.toml` (formato 0.19 con `[[broadcasts]]`, default identici, interscambiabile con NeoForge, migrazione automatica dei file 0.16-0.18) nella cartella config di Fabric; il timer gira in `ServerTickEvents.END_SERVER_TICK` e usa l'intervallo del prossimo broadcast; `/utils reload` e la modifica di `[broadcast] enabled` in `serverwelcome-common.toml` (hot reload) aggiornano timer e broadcast come su NeoForge. Il suono di ogni broadcast (`soundEnabled`, `soundId`, `soundVolume`, `soundPitch`) viene inviato con `ClientboundSoundPacket` al singolo destinatario, identico a NeoForge.
- **Dipendenze incluse**: `fabric-permissions-api 0.6.1` e NightConfig 3.8.3 sono inclusi nel jar (jar-in-jar); il server deve avere Fabric API 0.141.7+1.21.11 e Fabric Loader ≥ 0.20.1.
