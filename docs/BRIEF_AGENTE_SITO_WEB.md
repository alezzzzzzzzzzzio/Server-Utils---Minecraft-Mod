# Server Utils — Brief completo per un agente che deve costruire/aggiornare il sito web

> **A cosa serve questo file**: è la fonte unica e autosufficiente per un agente (LLM o sviluppatore) che deve scrivere o aggiornare il **sito web** di Server Utils. Contiene identità, numeri di versione, funzionalità, configurazione, comandi, permessi, esempi di setup su un server, stato del sito attuale e regole da rispettare. I dettagli ancora più tecnici sono nei documenti collegati in fondo.
>
> **Versione di riferimento**: **0.29.2** (01/01/2027). Se il progetto è più avanti, aggiornare versione, nomi dei jar e changelog con i dati della release più recente.

---

## 1. Identità e numeri chiave

| Voce | Valore |
|---|---|
| Nome | **Server Utils** |
| Mod id interno | `serverwelcome` (storico, invariato) |
| Comando principale | `/utils` (alias `/serverutils`, `/serverwelcome`) |
| Versione corrente | **0.29.2** (01/01/2027) |
| Piattaforme | **NeoForge 21.11.42** (pensato per **ArcLight 1.21.11** e server ibridi) e **Fabric** (Loader ≥ 0.20.1, Fabric API 0.141.7+1.21.11) |
| Variante Fabric extra | `serverutils-0.29.2-fabric-loader0.19.2.jar` per **Fabric Loader 0.19.2** (`fabricloader >=0.19.2`) |
| Minecraft | **1.21.11** |
| Java | **21** (per compilare Fabric, Gradle gira con JVM 25) |
| Tipo di mod | **Solo lato server** (`dist = DEDICATED_SERVER` su NeoForge, `environment = "server"` su Fabric): i giocatori non installano nulla sul client |
| Licenza | **All Rights Reserved** (© 2026 alezzzzzzzzzzzio / Server Utils) + `README.txt` sul copyright e librerie di terze parti incluso nella radice di entrambi i jar |
| Messaggi ai player | Italiano / inglese in base alla lingua del client; log del server sempre in italiano |
| Repository GitHub | https://github.com/alezzzzzzzzzzzio/Server-Utils---Minecraft-Mod |
| Sito (GitHub Pages) | https://alezzzzzzzzzzzio.github.io/Server-Utils---Minecraft-Mod/ |
| Release | https://github.com/alezzzzzzzzzzzio/Server-Utils---Minecraft-Mod/releases/latest (tag `v0.29.2`) |
| Pagina changelog | `CHANGELOG.md` (NeoForge) e `fabric/CHANGELOG.md` (Fabric) nel repository |

### Asset della release 0.29.2

| Server | File | Dimensione | Requisiti |
|---|---|---|---|
| NeoForge / ArcLight | `serverutils-0.29.2-neoforge.jar` | 616.690 byte | Minecraft 1.21.11, NeoForge 21.11.42, Java 21 |
| Fabric | `serverutils-0.29.2-fabric.jar` | 1.030.245 byte | Minecraft 1.21.11, Fabric Loader ≥ 0.20.1, Fabric API 0.141.7+1.21.11, Java 21 |
| Fabric (Loader 0.19.2) | `serverutils-0.29.2-fabric-loader0.19.2.jar` | 1.030.242 byte | Minecraft 1.21.11, Fabric Loader 0.19.2, Fabric API 0.141.7+1.21.11, Java 21 |

Il jar va in `mods/` **sul server** (non sul client). I due jar Fabric hanno dimensione quasi identica (1.030.245 byte standard, 1.030.242 byte variante) e `fabric.mod.json` diverso (`fabricloader >=0.20.1` vs `>=0.19.2`). Dalla 0.25.0 in poi gli aggiornamenti si possono fare con `/utils update` + riavvio del server (la 0.28.0 si installa con `/utils update` da un server 0.25.0 o successivo); i moduli Login e Custom Heads sono attivi di default dopo l'aggiornamento (Login chiede la registrazione al primo accesso; dalla 0.26.1 Custom Heads nasce con 5 categorie e **28 teste predefinite con texture abbinate al nome** e i file 0.26.0 con le sole categorie predefinite vengono migrati automaticamente; l'admin può comunque aggiungere/modificare teste con `/utils heads`).

---

## 2. Installazione e primo avvio (da raccontare nella pagina Installazione)

1. Requisiti: server Minecraft **1.21.11**, **Java 21**, **NeoForge 21.11.42** (es. ArcLight) oppure **Fabric Loader ≥ 0.20.1 + Fabric API 0.141.7+1.21.11**.
2. Mettere il jar scelto nella cartella `mods/` del server.
3. Avviare il server: la mod crea al primo avvio i file di configurazione in `config/` (`serverwelcome-*.toml`); nessuna configurazione è obbligatoria per partire (tutti i moduli sono attivi di default, i kit partono vuoti).
4. In gioco (o da console/RCON) eseguire `/utils info` per verificare versione, stato e moduli attivi, e `/utils help` per l'elenco comandi.
5. Il primo admin (OP level 2 o gruppo interno `admin`) può configurare tutto da comando: gruppi e permessi, prefissi, restrizioni, economia, kit, negozio, warp/case/TPA, messaggi automatici, spawn, ClearLag, Custom Heads.

Compilazione dal sorgente (per la pagina Download/Contribuire):
- NeoForge (radice): `.\gradlew.bat build` → `build/libs/serverutils-0.29.2.jar` (JDK 21).
- Fabric (`fabric/`): `.\gradlew.bat build` → `fabric/build/libs/serverutils-0.29.2.jar` (Gradle con JDK 25, toolchain Java 21).
- Variante Fabric Loader 0.19.2: `.\gradlew.bat build -Ploader_version=0.19.2 -Ploader_version_min=0.19.2 -Partifact_suffix=-fabric-loader0.19.2` → `serverutils-fabric-loader0.19.2-0.29.2.jar`.

---

## 3. Come funziona (in breve)

- **Mod server-side**: tutti i testi, i menu (dialog vanilla, casse 9x6), i suoni (suoni vanilla di Minecraft) e le configurazioni sono lato server; nessuna registrazione lato client, nessun payload di rete non-optional. Un client vanilla o Fabric/NeoForge senza la mod si connette normalmente.
- **Configurazione**: 11 file nella cartella `config/` del server (nomi storici `serverwelcome-*`), tutti creati automaticamente al primo avvio; descrizione completa alla sezione 5. `serverwelcome-common.toml` è gestito da FML (hot reload automatico) su NeoForge e da un `TomlConfigSpec` (NightConfig con polling del file) su Fabric; `/utils reload` ricarica tutto.
- **17 moduli** attivabili/disattivabili da comando (`/utils module list|enable|disable <modulo>`), salvati in `serverwelcome-modules.toml`: disattivare un modulo non perde configurazione né dati.
- **Permessi**: gruppi interni (principale + aggiuntivi) con nodi `serverwelcome.*`, `serverutils.*` e (dalla 0.29.0) `minecraft.command.*` per i comandi vanilla, wildcard `*` inclusa; catena di valutazione **gruppo interno → OP level 2 → provider esterno** (`PermissionAPI` su NeoForge; `fabric-permissions-api`/LuckPerms su Fabric). In più `PermissionAdvisor` suggerisce con il Tab i permessi dei plugin/mod più usati rilevati sul server.
- **Dati per giocatore**: salvati nel playerdata (`PlayerPersisted` su NeoForge; Data Attachment persistente `serverwelcome:persisted` su Fabric, copiato al respawn), quindi sopravvivono a logout, morte/respawn e riavvii.
- **Sicurezza**: i comandi admin valutano il **vero chiamante** (non l'entity di `/execute as`) e falliscono in chiuso in caso di errore; nessun dato è modificabile dal client.

---

## 4. I 17 moduli

File: `config/serverwelcome-modules.toml`, tabella `[modules]`, un booleano per modulo (tutti `true` di default; un file esistente senza un modulo nuovo viene migrato automaticamente aggiungendolo con `true` e un avviso in console).

| Id | Nome | Funzione | Se disattivato |
|---|---|---|---|
| `welcome` | Benvenuto | Dialog di benvenuto al join (`/utils welcome`) | Nessun dialog; `/utils welcome` non disponibile |
| `prefix` | Prefisso | Prefisso in tab list/chat/nametag (`/utils prefix`) | Prefisso rimosso dai player online; comandi `prefix` non disponibili |
| `perms` | Gruppi e permessi | Assegnazione gruppo al join e comandi `/utils group` | Nessuna assegnazione; comandi `group` non disponibili; permessi interni e dati restano validi |
| `interaction` | Restrizioni interazione | Blocco interazioni in survival (`/utils interaction`) | Nessun blocco; liste restano in config |
| `economy` | Economia | Saldo, guadagni, `/balance`, `/utils economy` | Nessun guadagno; saldo salvato visibile; kit/case/warp/TPA a pagamento si disattivano da soli (restano gratuiti o già sbloccati) |
| `kits` | Kit | `/serverkits`, `/utils kit` | Comandi kit non disponibili; il negozio `/shop` resta per altre categorie; kit e sblocchi restano |
| `teleportation` | Teleportazione | Modulo padre di `homes`, `warps`, `tpa` | Disattiva tutti i sottomoduli (stato salvato preservato); comandi non disponibili |
| `homes` | Case | `/sethome`, `/home`, `/delhome`, `/homes` | Comandi e teletrasporti case non disponibili; dati salvati |
| `warps` | Warp | `/warp`, `/warps`, `/setwarp`, `/delwarp`, `/utils warp` | Comandi non disponibili; warp restano nel file |
| `tpa` | TPA | `/tpa`, `/tpaccept`, `/tpdeny`, `/tpcancel` | Comandi non disponibili; richieste in attesa annullate |
| `player` | Player Management | 12 comandi (`/feed` … `/repair`) e `/utils player enable\|disable` | Comandi e menu non disponibili, volo/god rimossi, playtime in pausa; dati persistiti intatti |
| `broadcast` | Messaggi automatici | `/utils broadcast ...` | Timer fermo, comandi non disponibili; broadcast restano nel file |
| `shortcommands` | ShortCommands | `/day`, `/night`, `/creative`, `/survival`, `/adventure`, `/spectator [player]` | Comandi rimossi dall'albero; nessun dato |
| `spawn` | Spawn | `/utils setspawn [player]` e spawn al join (0.23.0) | Comando non disponibile e nessun teletrasporto al join; `serverwelcome-spawn.toml` e spawn della world invariati |
| `clearlag` | ClearLag | Pulizia periodica dei drop a terra (`/utils clearlag ...`, 0.24.0) | Timer fermo (nessuna pulizia automatica né avviso), comandi `clearlag` non disponibili; `serverwelcome-clearlag.toml` invariato e riattivato al riavvio del modulo |
| `login` | Login | Autenticazione con password per server offline-mode, blocco player non autenticati, `/premium`, gestione account (`/utils login ...`, 0.25.1) | Accesso libero senza richiesta password né handshake premium; comandi `/login`/`/register`/`/premium` e `/utils login` non disponibili; player online sbloccati subito, sessioni azzerate; account e config restano nei file |
| `customheads` | Custom Heads | Menu `/customheads [categoria]` con teste di player e texture personalizzate in categorie (28 teste predefinite con texture abbinate al nome dalla 0.26.1), consegna teste vanilla, gestione teste/categorie con `/utils heads ...` (0.26.0-0.26.1) | Menu aperti chiusi subito; `/customheads` e `/utils heads` non disponibili; catalogo in `serverwelcome-customheads.toml` e teste già date restano invariati |

- **Gerarchia**: `teleportation` è il padre di `homes`, `warps`, `tpa`; un sottomodulo non può essere attivato con il padre spento; spegnere il padre spegne i figli senza perdere il loro stato.
- **Dipendenze opzionali**: `kits`, `homes`, `warps`, `tpa` dipendono da `economy` (si adattano se spenta). Nessuna dipendenza obbligatoria tra i moduli attuali.
- **Comandi modulo** (sempre disponibili per gli admin): `/utils module list`, `/utils module enable <modulo>`, `/utils module disable <modulo>`; scorciatoia `/utils player enable|disable`.

---

## 5. File di configurazione (cartella `config/`)

Tutti creati automaticamente al primo avvio.

| File | Contenuto | Modifica |
|---|---|---|
| `serverwelcome-common.toml` | Impostazioni generali: `[welcome]`, `[prefix]`, `[perms]`, `[interaction]`, `[economy]`, `[teleportation]` (con `homes`, `warps`, `tpa`), `[player]`, `[broadcast]`, `[sounds]`, `[integration]` | Hot reload automatico; molti valori modificabili da comando; `/utils reload` |
| `serverwelcome-groups.toml` | Array `[[perms.groups]]`: `id`, `displayName`, `type` (`primary`/`secondary`), `permissions` (dalla 0.29.0 anche wildcard `*` e `minecraft.command.<comando>` per i comandi vanilla) | `/utils group ...` oppure file + `/utils reload` |
| `serverwelcome-kits.toml` | Array `[[kits]]`: `id`, `displayName`, `description` (opzionale, 0.28.0, max 256 caratteri), `icon` (opzionale, 0.28.0, SNBT), `type` (`free`/`permanent`/`single`), `price`, `cooldownSeconds`, `firstJoin` (opzionale, 0.28.0, boolean, default `false`: riscatto automatico al primo join), `items` (SNBT) | `/utils kit ...` (riscritto a ogni modifica) |
| `serverwelcome-modules.toml` | Tabella `[modules]` con un booleano per modulo | `/utils module enable\|disable`, `/utils player enable\|disable`, o file + `/utils reload` |
| `serverwelcome-warps.toml` | Array `[[warps]]`: `name`, `world`, `x`, `y`, `z`, `yaw`, `pitch`, `price` | `/setwarp`, `/delwarp`, `/utils warp ...`, `/utils reload` |
| `serverwelcome-broadcasts.toml` | `worlds` globale e array `[[broadcasts]]` con `text`, `intervalSeconds`, `soundEnabled`, `soundId`, `soundVolume`, `soundPitch` | `/utils broadcast ...` o file + `/utils reload` |
| `serverwelcome-spawn.toml` | `active`, `world`, `x`, `y`, `z`, `yaw`, `pitch` (creato con `active = false`) | `/utils setspawn [player]`; `/utils reload` lo rilegge |
| `serverwelcome-clearlag.toml` | `enabled`, `intervalSeconds`, `warningEnabled`, `warningSeconds`, `warningText`, `cleanupMessageEnabled`, `cleanupMessageText`, `minAgeSeconds`, `excludedItems`, `worlds` | `/utils clearlag ...` oppure file + `/utils reload` |
| `serverwelcome-login.toml` | `minPasswordLength` 8, `maxPasswordLength` 64, `maxLoginAttempts` 5, `lockoutSeconds` 60, `loginTimeoutSeconds` 120 (timer di autenticazione) | `/utils login timeout\|lockout <durata>` oppure file + `/utils reload` |
| `serverwelcome-login-accounts.toml` | Tabelle `[[accounts]]`: `name`, `premium`, `salt`, `hash` (PBKDF2-HMAC-SHA256), `iterations`, `lastLogin` | Gestito dalla mod (`/register`, `/login`, `/changepassword`, `/premium`, `/utils login ...`); non modificare a mano se non necessario |
| `serverwelcome-customheads.toml` | `catalogVersion` (`2` dalla 0.26.1), tabelle `[[categories]]` (`id`, `name`, `icon`) e `[[heads]]` (`id`, `name`, `category`, `texture`); creato con 5 categorie e 28 teste predefinite con texture abbinate al nome (i file 0.26.0 senza teste vengono migrati al primo avvio) | `/utils heads ...` (teste e categorie, riscritto a ogni modifica) oppure file + `/utils reload`/`/utils heads reload` |

### 5.1 `serverwelcome-common.toml` — esempio completo con i default

```toml
[welcome]
enabled = true
serverName = "Server ArcLight"
title = "Benvenuto su {server}!"
body = "Ciao {player}, buona avventura!"
button = "Continua"
# titleEnglish / bodyEnglish / buttonEnglish: varianti per client inglese (vuote = usano title/body/button)
delayTicks = 20
firstJoinOnly = true
fallbackToChat = true

[prefix]
enabled = true
mode = "scoreboard"             # scoreboard | events
format = "§6[{rank}] §f"        # colori legacy § o &
applyToTabList = true           # solo mode = "events"
applyToDisplayName = true       # solo mode = "events"
applyToChat = false             # solo mode = "events" (non insieme a applyToDisplayName)
customOverridesEnabled = true
addonFormat = "§b[{addon}] §f"  # etichetta dei gruppi aggiuntivi (secondari)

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

Altre sezioni presenti nel file (generate con i default):
- `[teleportation]` → `[teleportation.homes]`, `[teleportation.warps]`, `[teleportation.tpa]`: vedi sezione 7.5.
- `[player]`: flag per ogni comando (`feed`, `heal`, `fly`, `god`, `enderchest`, `workbench`, `hat`, `ping`, `playtime`, `invsee`, `trash`, `repair`), `invseeEditable = false`, `repairAllEnabled = true`, `flyPersistOnReconnect = true`, `godPersistOnReconnect = true`, `healExtinguishFire = true`, `healEffects = [...]` (17 effetti negativi rimossi da `/heal`). Vedi sezione 7.8.
- `[broadcast]`: `enabled = true` (l'intervallo e il suono sono per-broadcast nel file `serverwelcome-broadcasts.toml`).
- `[sounds]`: `enabled = true`, `volume = 1.0` (moltiplicatore 0..2).

### 5.2 `serverwelcome-groups.toml` — default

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

### 5.3 `serverwelcome-kits.toml` — esempio

```toml
[[kits]]
id = "starter"
displayName = "Kit iniziale"
description = "&6Un kit &7per iniziare\ndavvero"   # opzionale (0.28.0)
icon = "{count:1,id:\"minecraft:nether_star\"}"    # opzionale (0.28.0)
type = "free"
price = 0.0
cooldownSeconds = "1h"   # equivalente a 3600; numero intero = secondi
firstJoin = true         # opzionale (0.28.0): riscatto automatico al primo join (default false)
items = [
    "{count:1,id:\"minecraft:diamond_sword\"}",
]
```

Dalla 0.28.0 `description` e `icon` sono opzionali e scritti solo se non vuoti; `firstJoin` è opzionale (default `false`, scritto sempre dopo `cooldownSeconds`); i file senza questi campi restano validi (nessuna descrizione, icona = primo oggetto del kit, nessun riscatto automatico al primo join).

### 5.4 `serverwelcome-broadcasts.toml` — formato 0.19

```toml
worlds = ["*"]

[[broadcasts]]
text = "&6[Server Utils] &fBenvenuto su &e{server}&f!"
intervalSeconds = 300      # 5..604800, oppure "30s", "15m", "2h", "1d", "1h 30m"
soundEnabled = true
soundId = "minecraft:block.note_block.pling"
soundVolume = 0.9
soundPitch = 1.4
```

### 5.5 `serverwelcome-spawn.toml` — esempio (dopo `/utils setspawn`)

```toml
active = true
world = "minecraft:overworld"
x = 11
y = 66
z = -5
yaw = 18.150326
pitch = -7.800027
```

### 5.6 `serverwelcome-warps.toml` — esempio

```toml
[[warps]]
name = "cappella"
world = "minecraft:overworld"
x = 120.5
y = 70.0
z = -30.5
yaw = 90.0
pitch = 0.0
price = 0.0
```

### 5.7 `serverwelcome-clearlag.toml` — default (0.24.0)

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

Limiti: `intervalSeconds` 5..604800 (anche durate `"30s"`, `"5m"`, `"1h"`, `"1d"`), `warningSeconds` 1..3600, `minAgeSeconds` 0..86400, testi max 512 caratteri senza a capo, max 200 esclusioni (ID esatto, `#tag`, wildcard `*`). Esempio con esclusioni e soli due mondi:

```toml
excludedItems = ["minecraft:diamond", "#minecraft:swords", "*_shulker_box"]
worlds = ["minecraft:overworld", "minecraft:the_nether"]
```

### 5.8 `serverwelcome-login.toml` — default (0.25.1; 12 campi con spawn di login dalla 0.27.0)

```toml
minPasswordLength = 8
maxPasswordLength = 64
maxLoginAttempts = 5
lockoutSeconds = 60
loginTimeoutSeconds = 120
```

Limiti: `minPasswordLength` 4..64, `maxPasswordLength` 8..128, `maxLoginAttempts` 1..20, `lockoutSeconds` 1..86400, `loginTimeoutSeconds` (timer di autenticazione) 10..3600; valori non validi → default con avviso, TOML malformato → impostazioni/account precedenti mantenuti. `/utils login timeout|lockout <durata>` accettano secondi o `30s`/`2m`/`1h`.

### 5.9 `serverwelcome-login-accounts.toml` — esempio (0.25.1)

```toml
[[accounts]]
name = "Dev"
premium = false
salt = "ZELPm94auQbZy/xCzMMS3Q=="
hash = "VUpCCgLCoIuj+KHomx1Wpgd+S/FQF41BWQAz+vBsouk="
iterations = 210000
lastLogin = 1798661236609
```

`premium = true` indica un account attivato con `/premium confirm` (verifica Mojang al join). Il file è gestito dalla mod e contiene solo hash PBKDF2-HMAC-SHA256 con salt: non va condiviso.

### 5.10 `serverwelcome-customheads.toml` - default + esempio (0.26.0, catalogo predefinito 0.26.1)

Alla prima creazione (5 categorie e **28 teste predefinite con texture abbinate al nome**, `catalogVersion = 2`). Il file canonico inizia con `catalogVersion = 2` (ed eventuali `categories = []`/`heads = []`) alla radice, prima delle tabelle, poi le 5 categorie:

```toml
catalogVersion = 2

[[categories]]
id = "decorations"
name = "Decorazioni"
icon = "minecraft:lantern"

[[categories]]
id = "objects"
name = "Oggetti"
icon = "minecraft:chest"

[[categories]]
id = "animals"
name = "Animali"
icon = "minecraft:bone"

[[categories]]
id = "food"
name = "Cibo"
icon = "minecraft:apple"

[[categories]]
id = "symbols"
name = "Simboli"
icon = "minecraft:nether_star"
```

Seguono 28 tabelle `[[heads]]` (`id`, `name` con colori `&`, `category`, `texture` Base64 canonico) con abbinamento nome→texture: Decorazioni `lantern` Lanterna, `flower_pot` Vaso di fiori, `campfire` Falò, `candle` Candela, `lamp` Lampada; Oggetti `chest` Baule, `barrel` Botte, `book` Libro, `clock` Orologio, `key` Chiave; Animali `cat` Gatto, `dog` Cane, `panda` Panda, `bee` Ape, `penguin` Pinguino; Cibo `apple` Mela, `cake` Torta, `donut` Ciambella, `ice_cream` Gelato, `carrot` Carota, `watermelon` Anguria, `pizza` Pizza, `cookie` Biscotto; Simboli `star` Stella, `heart` Cuore, `diamond` Diamante, `crown` Corona, `smiley` Faccina felice.

Esempio di una testa (la `texture` è il valore Base64 canonico della proprietà `textures`; in alternativa il file accetta anche l'URL `http(s)` dell'immagine o l'hash Mojang, normalizzati in memoria):

```toml
[[heads]]
id = "apple"
name = "&cMela"
category = "food"
texture = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjM0NDczOGQ1MDJlMTc3NDYxMTQ1MjY2N2QzODBlOTQ2ODIwMmIxZjc3Yjk2YzdjNGFlZmFjNjViZGMwODJlNCJ9fX0="
```

Migrazione 0.26.0 → 0.26.1: un file senza `catalogVersion` con esattamente le 5 categorie predefinite (stessi id e ordine) e nessuna testa riceve il catalogo predefinito al primo avvio o a `/utils reload`/`/utils heads reload` (log `Custom Heads: aggiunto il catalogo predefinito di 28 teste (migrazione file 0.26.0)`) e viene riscritto canonico; un file 0.26.1 con `catalogVersion = 2` e `heads = []` (catalogo svuotato dall'admin) resta vuoto; file con categorie personalizzate o teste proprie non vengono toccati.

Limiti: ID `[a-z0-9_-]{1,32}`, nomi max 64 caratteri con colori `&`/`§` (un nome senza testo visibile → fallback id con avviso; rifiutato dai comandi), max 9 categorie e 1000 teste, icona oggetto Minecraft (fallback `minecraft:chest`), categoria inesistente → prima categoria con avviso, texture non valida → testa ignorata con avviso; TOML malformato → catalogo precedente mantenuto.

---

## 6. Comandi completi

Comando principale **`/utils`** (alias `/serverutils`, `/serverwelcome`). `/utils help` e `/utils info` sono pubblici; tutti gli altri sottocomandi admin richiedono `serverwelcome.admin` (gruppo interno, OP level 2 o provider esterno). I comandi delle funzioni modulari compaiono solo con il relativo modulo attivo.

### 6.1 Pubblici (tutti i giocatori)

| Comando | Descrizione |
|---|---|
| `/utils help` | Elenco comandi pubblici; per gli admin anche i comandi admin e gli alias. IT/EN |
| `/utils info` | Versione, stato caricamento, stato funzioni (incluso `customheads=on (N teste)`), moduli attivi (es. `17/17 attivi`), comandi. IT/EN |
| `/balance` (alias `/bal`, `/money`) | Mostra il proprio saldo; `/balance <player>` (admin) quello di un altro |
| `/kit` / `/serverkits` / `/serverkits shop` | Apre il negozio sulla scheda Kit (GUI 9x6 con schede a testa) |
| `/serverkits list` | Elenca i kit con tipo, prezzo, stato e cooldown |
| `/serverkits claim <kit>` | Riscatta un kit gratuito o un permanente già sbloccato |
| `/serverkits buy <kit>` | Riscatta o acquista il kit (gratuito, permanente, singolo) |
| `/shop` / `/shop buy <offerta>` | Apre il negozio generico a schede (Kit, Case, TPA) / acquista un'offerta (`homes_slot`, `tpa_cooldown`, ...); dalla 0.27.0 le schede usano teste personalizzate |
| `/sethome [nome]`, `/home [nome]`, `/delhome [nome]`, `/homes` | Case del giocatore (modulo `homes`) |
| `/warp [nome]`, `/warps` | Warp globali (modulo `warps`) |
| `/tpa <player>`, `/tpaccept [player]`, `/tpdeny [player]`, `/tpcancel` | Richieste di teletrasporto (modulo `tpa`) |
| `/feed [player]` | Modulo `player`, `serverutils.feed` / `.others`: fame 20, saturazione 20; non tocca la salute |
| `/heal [player]` | `serverutils.heal` / `.others`: salute al massimo, rimuove effetti negativi di `healEffects`, spegne il fuoco |
| `/fly [player]` | `serverutils.fly` / `.others`: volo in Sopravvivenza/Avventura; stato mantenuto a respawn/cambio dimensione |
| `/god [player]` | `serverutils.god` / `.others`: invulnerabilità (anche `/kill`) |
| `/enderchest [player]` | `serverutils.enderchest` / `.others`: ender chest proprio; altrui in sola lettura |
| `/workbench` | `serverutils.workbench`: crafting table virtuale |
| `/hat` | `serverutils.hat`: scambia l'oggetto in mano con lo slot testa |
| `/ping [player]` | `serverutils.ping` / `.others`: latenza in ms |
| `/playtime [player]` | `serverutils.playtime` / `.others`: tempo di gioco (anche offline) |
| `/invsee <player>` | `serverutils.invsee`: inventario del giocatore (sola lettura o modificabile con `player.invseeEditable`) |
| `/trash` | `serverutils.trash`: cestino temporaneo svuotato alla chiusura |
| `/repair [all]` | `serverutils.repair`; `all` richiede `serverutils.repair.all` e `player.repairAllEnabled` |
| `/register <password> <conferma>` (alias `/reg`) | (modulo `login`) Primo accesso: crea l'account con password (PBKDF2) e autentica il player; min 8 caratteri, nessuno spazio |
| `/login <password>` (alias `/l`) | (modulo `login`) Accesso a un account registrato; dopo troppi tentativi scatta il blocco |
| `/changepassword <vecchia> <nuova>` | (modulo `login`, autenticato) Cambia password verificando la vecchia |
| `/premium [confirm]` | (modulo `login`, autenticato) `/premium` mostra l'avviso; `/premium confirm` marca l'account premium e disconnette per la verifica Mojang al reconnect |
| `/customheads [categoria]` | (modulo `customheads`, permesso `serverwelcome.customheads.use`) Apre il menu Custom Heads (schede categoria, teste 28 per pagina, libro info); click su una testa per ricevere il `minecraft:player_head` con texture e nome |

### 6.2 Admin (`/utils ...`)

| Comando | Descrizione |
|---|---|
| `/utils reload` | Ricarica gruppi, config, moduli, warp, broadcast, spawn, ClearLag, Login e Custom Heads; riapplica il prefisso ai player online e aggiorna l'albero comandi |
| `/utils update [check]` | (admin, 0.25.0) Controlla l'ultima release GitHub e, senza `check`, scarica, verifica (dimensione, SHA-256, metadati) e installa il jar adatto al loader in `mods/`; poi basta riavviare il server. `check` fa solo il controllo |
| `/utils module list` / `enable <modulo>` / `disable <modulo>` | Stato, attivazione e disattivazione dei 17 moduli |
| `/utils player enable` / `disable` | Scorciatoia per il modulo Player Management |
| `/utils welcome <player>` | Invia il dialog di benvenuto manualmente |
| `/utils prefix set <player> <testo...>` / `clear <player>` | Override prefisso per un giocatore |
| `/utils group list` / `get <player>` | Elenco gruppi / dettaglio gruppi e permessi effettivi di un player |
| `/utils group create <id> <primary\|secondary> [displayName...]` | Crea un gruppo vuoto (`id` `[a-z0-9_-]`, max 32) |
| `/utils group delete <gruppo>` | Elimina un gruppo (rifiuta il predefinito o il principale di un player online) |
| `/utils group set <player> <gruppo>` | Imposta il gruppo **principale** (solo `primary`) |
| `/utils group add <player> <gruppo>` / `remove <player> <gruppo>` | Aggiunge/rimuove un gruppo **aggiuntivo** (solo `secondary`) |
| `/utils group type <gruppo> <primary\|secondary>` | Cambia il tipo di un gruppo |
| `/utils group displayname <gruppo> <nome...>` | Cambia il nome mostrato (parola di `{rank}` o etichetta aggiuntiva) |
| `/utils group perm add\|remove <gruppo> <permesso>` | Aggiunge/rimuove un permesso (wildcard `*` inclusa: `worldedit.*`, `minecraft.command.*`, `serverwelcome.*`, `*`); suggerimenti Tab con nodi interni + permessi dei plugin/mod rilevati + `minecraft.command.*` e comandi vanilla |
| `/utils setspawn [player]` | Modulo `spawn`: imposta lo spawn del server sul blocco esatto del player (o del player indicato) |
| `/utils clearlag status\|list`, `now\|clear`, `on\|off`, `interval <durata>`, `warning [on\|off\|delay <durata>\|text <testo...>]`, `message [on\|off\|text <testo...>]`, `minage <durata>`, `exclude list\|add\|remove <pattern>`, `worlds all\|add\|remove <dimensione>` | Modulo `clearlag`: stato, pulizia manuale, pulizia automatica on/off, intervallo, avviso, messaggio di pulizia, età minima, esclusioni (ID/`#tag`/wildcard), mondi |
| `/utils login spawn` / `spawn set [player]` / `spawn clear` | (0.27.0) Stato, impostazione (blocco e rotazione del player; da console serve `<player>`) e disattivazione dello spawn di login |
| `/utils login settings\|timeout <durata>\|lockout <durata>\|spawn ...\|status\|reset\|unpremium <player>` | Modulo `login` (0.25.1, spawn 0.27.0): impostazioni (timer, blocco, tentativi, range password, spawn di login), imposta timer di autenticazione (10..3600 s, anche durate), durata blocco tentativi (1..86400 s), stato account, reset password, rimozione flag premium |
| `/utils heads list [categoria]` / `info <id>` | Modulo `customheads` (0.26.0): elenco teste (id, nome, categoria, URL texture) / dettagli con URL e Base64 |
| `/utils heads add <id> <categoria> <texture>` / `remove <id>` / `rename <id> <nome...>` | Aggiunge una testa (texture Base64/URL/hash, nome iniziale = id), la rimuove o la rinomina (colori `&`/`§`) |
| `/utils heads settexture <id> <texture>` / `setcategory <id> <categoria>` | Cambia texture (Base64/URL/hash) o categoria di una testa |
| `/utils heads give <player> <id>` / `reload` | Consegna direttamente una testa / ricarica `serverwelcome-customheads.toml` |
| `/utils heads category list\|add <id> [nome...]\|rename <id> <nome...>\|seticon <id> <oggetto>\|remove <id>\|move <id> up\|down` | Gestione categorie: elenco, creazione (max 9), rinomina, icona (id oggetto Minecraft), rimozione (solo se vuota e non ultima), ordine delle schede |
| `/utils interaction list` | Mostra flag e liste delle restrizioni |
| `/utils interaction block add\|remove <valore>` | Aggiunge/rimuove un blocco/tag/wildcard da `blockedBlocks` |
| `/utils interaction entity add\|remove <valore>` | Aggiunge/rimuove un'entità/wildcard da `blockedEntities` |
| `/utils economy list` | Mostra le impostazioni dell'economia |
| `/utils economy interval <durata>` | Intervallo ricompensa tempo giocato (0..604800 s, `0` = off; anche `30s`, `15m`, `2h`, `1d`) |
| `/utils economy playreward <importo>` / `mobreward <importo>` / `playerreward <importo>` | Importi delle ricompense |
| `/utils economy give\|take\|set <player> <importo>` | Gestione manuale del saldo |
| `/utils warp list` / `/utils warp setprice <warp> <prezzo>` | Elenco warp / prezzo di utilizzo (0 = gratuito) |
| `/utils kit create <id> [nome...]` / `replace <id>` / `delete <id>` | Crea un kit dall'inventario / sostituisce oggetti / elimina |
| `/utils kit displayname <id> <nome...>` | Nome mostrato del kit |
| `/utils kit description <id> <testo...>` / `description <id> clear` | (0.28.0) Descrizione mostrata nel negozio sotto il nome (testo libero, trim, max 256 caratteri, colori legacy `&`/`§`, `\n` per andare a capo) / la rimuove |
| `/utils kit icon <id>` / `/utils kit icon <id> clear` | (0.28.0) Imposta come icona del negozio l'oggetto nella mano principale di chi esegue (solo player, componenti/NBT preservati, quantità 1) / rimuove l'icona personalizzata (torna il primo oggetto del kit) |
| `/utils kit firstjoin <id> on\|off` | (0.28.0) Attiva/disattiva il riscatto automatico del kit al primo join del player; dopo il riscatto vale lo stesso cooldown del kit |
| `/utils kit set <id> free` / `permanent <prezzo>` / `single <prezzo>` | Tipo e prezzo (mantiene cooldown, descrizione, icona e `firstJoin`) |
| `/utils kit cooldown <id> <durata>` | Cooldown del kit (0..604800 s; `0` = nessuno; anche `30s`, `1h`, `7d`, `1h30m`; mantiene descrizione, icona e `firstJoin`) |
| `/utils kit list` / `/utils kit give <player> <id>` | Elenco kit (tag `[riscatto automatico al primo join]` per i kit con `firstJoin`) / consegna senza costi né cooldown |
| `/utils broadcast list` | Stato, mondi e per ogni broadcast `[i] (Xs) testo` + suono |
| `/utils broadcast add\|set\|remove ...` | Aggiunge / aggiorna / rimuove un broadcast (indici 1-based) |
| `/utils broadcast interval <indice> <durata>` | Intervallo prima di quel broadcast (5..604800 s o durata breve) |
| `/utils broadcast worlds all \| add <dimensione> \| remove <dimensione>` | Mondi destinatari globali (`*` = tutti) |
| `/utils broadcast send [indice]` | Invia subito un broadcast |
| `/utils broadcast sound <indice> [on\|off\|set <suono>\|volume <v>\|pitch <v>]` | Suono di notifica per broadcast (volume 0.1..2.0, pitch 0.5..2.0) |
| `/day`, `/night` | Modulo `shortcommands`: orario a giorno (1000 tick) / notte (13000 tick) nella dimensione del chiamante |
| `/creative [player]`, `/survival [player]`, `/adventure [player]`, `/spectator [player]` | Modulo `shortcommands`: modalità di gioco |
| `/setwarp <nome>`, `/delwarp <nome>` | Modulo `warps`: admin oppure `serverwelcome.warps.admin` |

---

## 7. Dettaglio per sistema

### 7.1 Benvenuto (`welcome`)

- Dialog vanilla `NoticeDialog` (titolo, corpo, pulsante di chiusura; non mette in pausa; nessuna mod client) inviato al join dopo `delayTicks` (default 20), come ultimo passo della pipeline join (gruppo → prefisso → dialog).
- `firstJoinOnly = true` (default): solo al primo ingresso (flag `serverwelcome:welcomed`); `false`: a ogni join. `fallbackToChat = true`: se l'apertura del dialog fallisce, invia i testi in chat.
- `title`/`body`/`button` usano `{player}` e `{server}` (da `welcome.serverName`), colori legacy `§`/`&`. Varianti inglesi `titleEnglish`/`bodyEnglish`/`buttonEnglish` (default `Welcome to {server}!`, `Hi {player}, have a great adventure!`, `Continue`).
- `/utils welcome <player>` invia manualmente ignorando `welcome.enabled` e `firstJoinOnly` (marca il flag).

### 7.2 Prefisso (`prefix`)

- Due modalità: `scoreboard` (default; team vanilla `sw_<uuid>`, prefisso in tab list, nametag e chat) oppure `events` (eventi/mixin granulari: `applyToTabList`, `applyToDisplayName`, `applyToChat`; senza nametag sopra la testa; non attivare `applyToDisplayName` e `applyToChat` insieme).
- `prefix.format` (default `§6[{rank}] §f`) con `{rank}` = displayName del gruppo principale e `{player}`; colori legacy `§`/`&`. Dalla 0.29.1, se `{rank}` (o `{addon}`) inizia con codici legacy ed è preceduto da una parentesi aperta (`[`, `(`, `<`, `{`), quei codici vengono copiati prima della parentesi: `&9Helper` con `§6[{rank}] §f` → `[Helper]` tutto blu, `&2SURVIVOR` → `[SURVIVOR]` verde scuro, `Admin` → `[Admin]` oro invariato.
- `prefix.addonFormat` (default `§b[{addon}] §f`) accoda le etichette dei gruppi secondari: es. Admin + VIP → `[Admin] [VIP] Dev`.
- Override per giocatore: `/utils prefix set <player> <testo...>` e `/utils prefix clear <player>` (salvato in `serverwelcome:prefix`, attivo solo con `customOverridesEnabled = true`).
- Nome visualizzato di un gruppo: `/utils group displayname <gruppo> <nome...>` oppure `displayName` in `serverwelcome-groups.toml` + `/utils reload`.

### 7.3 Gruppi e permessi (`perms`) + `PermissionAdvisor`

- **Gruppi principali (`primary`)**: uno per giocatore (`serverwelcome:group`), dà i permessi base e la parola `{rank}`. Assegnato al primo join (`perms.defaultGroup`, default `member`) o con `/utils group set <player> <gruppo>`.
- **Gruppi aggiuntivi (`secondary`)**: zero o più per giocatore (`serverwelcome:addon_groups`), si sommano al principale: permessi uniti ed etichetta nel prefisso (`/utils group add|remove <player> <gruppo>`).
- **Permessi effettivi** = unione principale + aggiuntivi. Catena di valutazione: **gruppo interno → OP level 2 → `PermissionAPI`** (su Fabric `fabric-permissions-api`: se LuckPerms è installato i nodi vengono inoltrati anche a LuckPerms). Dalla 0.29.0 la validazione accetta `*` e `InternalGroups.has` fa match esatto o glob case-sensitive con `*` (es. `serverwelcome.*`, `serverutils.*`, `minecraft.command.*`, `worldedit.*`, `*`).
- **Nodi interni**: `serverwelcome.admin` (comandi `/utils ...`), `serverwelcome.bypass.interaction` (bypass restrizioni), `serverwelcome.warps.admin` (gestione warp), `serverwelcome.warps.use` (uso warp se `teleportation.warps.defaultAvailable=false`), e i 20 nodi Player Management `serverutils.*` (sezione 7.8). Dalla 0.29.0 anche i comandi vanilla con requisito di livello si concedono dal gruppo interno con `minecraft.command.<radice>` (es. `minecraft.command.gamemode` per `/gamemode`, `minecraft.command.time` per `/time`, `minecraft.command.*` per tutti): `VanillaCommandPermissions` avvolge i requisiti `PermissionProviderCheck` all'avvio, verifica il chiamante reale (`PermissionManager.callerPlayer`) e mantiene validi OP/console/RCON; l'albero comandi viene aggiornato subito dopo le modifiche ai gruppi. Sono ammessi nodi personalizzati (es. quelli di altri plugin).
- Gruppi predefiniti: `member` (primary, “Novizio”, nessun permesso), `vip` (secondary, “VIP”, `serverwelcome.bypass.interaction`), `admin` (primary, “Admin”, `serverwelcome.admin`).
- Comandi: `/utils group list|get|create|delete|set|add|remove|type|displayname|perm add|remove ...` (vedi 6.2). Modifiche a gruppi/permessi aggiornano subito prefisso e albero comandi dei giocatori online.
- **Suggerimenti permessi (`PermissionAdvisor`, 0.23.0)**: in `/utils group perm add|remove <gruppo> <permesso>` il Tab suggerisce prima i nodi interni di Server Utils e poi i permessi dei plugin/mod del catalogo **realmente presenti sul server**:
  - plugin Bukkit/Spigot/Paper (server ibridi tipo ArcLight): **LuckPerms, EssentialsX, WorldEdit, WorldGuard, Vault** (nessun nodo proprio), **CoreProtect, GriefPrevention, CMI, PlaceholderAPI, Dynmap**;
  - mod Fabric/NeoForge: **LuckPerms**, **FTB Chunks** (`ftbchunks.max_claimed`, `ftbchunks.max_force_loaded`, `ftbchunks.chunk_load_offline`, `ftbchunks.no_wilderness`), **FTB Ranks** (`command.ftbranks`, `ftbranks.admin`).
  - Rilevamento: plugin via reflection su `org.bukkit.Bukkit`; mod via `ModList` (NeoForge) o `FabricLoader` (Fabric). All'avvio il log indica i plugin/mod rilevati (`Suggerimenti permessi: rilevati ...`); se non c'è nulla il log dice `restano nodi di Server Utils e comandi vanilla`.
  - Dalla 0.29.0 il Tab suggerisce anche `minecraft.command.*` e un nodo `minecraft.command.<radice>` per ogni comando vanilla con requisito di livello (es. `minecraft.command.gamemode`, `minecraft.command.time`, `minecraft.command.tp`); i nodi con `*` (es. `worldedit.*`) sono accettati dal comando. I suggerimenti non concedono nulla da soli.
  - Dalla 0.29.2 su Fabric `FabricPermissionBridge` espone i permessi dei gruppi interni a `fabric-permissions-api` (`PermissionCheckEvent`): WorldEdit Fabric e gli altri mod basati sull'API vedono `worldedit.*` (esatto o wildcard, normalizzazione `:` → `.`), con `DEFAULT` per LuckPerms/OP. Su NeoForge/ArcLight con plugin Bukkit resta il limite noto: `worldedit.*` non arriva a WorldEdit senza bridge/forwarding o plugin permessi esterno.
  - Dalla 0.29.2 `RespawnSync` copia esplicitamente i dati persistiti al respawn e riapplica prefisso e albero comandi, così permessi/gruppo/prefisso restano attivi dopo la morte senza relog (Fabric e NeoForge).

### 7.4 Restrizioni di interazione (`interaction`)

- Blocca l'interazione con blocchi/entità in survival: default blocchi `minecraft:barrel` e `#minecraft:beds` (tutti i 16 letti; in 1.21.11 non esiste `minecraft:bed`), entità `minecraft:item_frame` e `minecraft:glow_item_frame`.
- Voci: ID (`minecraft:chest`), tag (`#minecraft:shulker_boxes`), wildcard (`*_bed`, `minecraft:*_bed`). Modificabili da comando: `/utils interaction block|entity add|remove <valore>`, `/utils interaction list`.
- Flag: `survivalOnly` (default `true`), `blockAdventure`, `preventBreakingBlockedBlocks`, `preventAttackingBlockedEntities`.
- Messaggio d'azione: `message` (IT) / `messageEnglish` (EN), `actionBar` (default `true`).
- Bypass: permesso `serverwelcome.bypass.interaction` (o OP level 2).

### 7.5 Economia, Kit, Negozio

**Economia (`economy`)**: saldo per giocatore in `serverwelcome:balance` (sopravvive a restart/respawn, mai sotto 0, 2 decimali). Guadagni: tempo giocato (`playtimeRewardIntervalSeconds` = 300 s, `playtimeRewardAmount` = 10.0), kill di mob (`mobKillReward` = 2.0), kill di player (`playerKillReward` = 25.0); `notifyEarnings = true` manda un messaggio privato al giocatore che guadagna. `/balance`, `/utils economy list|interval|playreward|mobreward|playerreward|give|take|set`.

**Kit (`kits`)**: tipi `free` (gratis, sempre), `permanent` (si paga una volta e resta sbloccato), `single` (si paga ogni volta). Creazione da inventario con `/utils kit create <id> [nome...]`; `cooldownSeconds` per kit (0..604800, anche `"30s"`, `"15m"`, `"2h"`, `"1d"`, `"1h 30m"`), scadenza salvata per giocatore in `serverwelcome:kit_cooldowns` (sopravvive a logout/restart). Comandi pubblici `/serverkits ...` e admin `/utils kit ...` (6.2).

**Negozio (`/shop`)**: GUI vanilla 9x6 a schede (Kit, Case, TPA) con icone a testa (0.27.0: `chest`/`heart`/`star`, fallback predefinito), sfondo scuro con cornice ciano; `/kit` apre la scheda Kit; offerte: `kit:<id>` per ogni kit, `homes_unlock`/`homes_slot`/`homes_info` per le case, `tpa_unlock`/`tpa_cooldown`/`tpa_info` per il TPA. `/shop buy <offerta>` esegue lo stesso acquisto del click; tutti gli acquisti sono validati lato server (saldo, limiti, moduli attivi).

- **Novità 0.27.0**: `/kit` apre il negozio sulla scheda Kit; le schede usano teste personalizzate (`chest`, `heart`, `star`) al posto dei vetri; il resto di offerte e acquisti è invariato.
- **Permessi admin al join (0.27.0)**: l'albero comandi inviato al join risolve il chiamante reale anche prima dell'inserimento nella lista player, quindi un admin senza OP (gruppo interno) vede subito tutti i sottocomandi `/utils ...`.
- **Novità 0.28.0 — kit personalizzabili**: la creazione resta invariata (`/utils kit create <id> [nome...]`); dopo la creazione l'admin imposta nome (`/utils kit displayname <id> <nome...>`), descrizione (`/utils kit description <id> <testo...>|clear`) e icona (`/utils kit icon <id>|clear`, oggetto nella mano principale del player). Nel negozio l'icona personalizzata sostituisce il primo oggetto del kit (componenti/NBT preservati, quantità 1), il titolo è il `displayName` e la descrizione, se presente, compare in cima alla lore (righe da `\n`/`\R`, colori legacy, grigio non corsivo, riga vuota separatrice prima di tipo/prezzo/stato/cooldown/numero oggetti). Campi TOML opzionali `description` e `icon`; i file 0.27.0 restano validi senza migrazione; gli altri comandi kit preservano descrizione e icona.
- **Novità 0.28.0 — riscatto automatico al primo join**: con `/utils kit firstjoin <id> on|off` (campo `firstJoin`, default `false`) l'admin sceglie se un kit va riscattato automaticamente al primo join di ogni player. Non è un omaggio: la mod esegue un riscatto automatico una sola volta (oggetti in inventario o a terra se pieno, `permanent` marcato come sbloccato, suono di riscatto, messaggi IT/EN `Al primo join hai riscattato automaticamente il kit %s.` / `You automatically claimed the kit %s on your first join.`) e applica lo stesso cooldown del kit: il player non può riprenderlo finché il cooldown non è scaduto, poi riscatta/acquista normalmente (i `single` restano acquistabili singolarmente). Il primo join è gestito una sola volta con il flag `serverwelcome:kit_first_join` in `PlayerPersisted` (marcato anche senza kit); i player già inizializzati non ricevono riscatti retroattivi. Nel negozio i kit interessati mostrano la riga dorata `Riscatto automatico al primo join` / `Automatic claim on first join` e `/utils kit list` il tag `[riscatto automatico al primo join]`.
- **Novità 0.29.0 — permessi wildcard e comandi vanilla nei gruppi**: `/utils group perm add|remove` accetta `*` (`worldedit.*`, `minecraft.command.*`, `serverwelcome.*`, `*`) e il match interno è glob case-sensitive (`InternalGroups.permissionMatches`). I comandi vanilla con requisito di livello (`/gamemode`, `/time`, `/tp`, `/give`, ...) possono essere concessi dal gruppo interno con `minecraft.command.<radice>` (es. `minecraft.command.gamemode`, `minecraft.command.time`, `minecraft.command.*`): `VanillaCommandPermissions` avvolge i requisiti `PermissionProviderCheck` all'avvio e verifica il chiamante reale (`PermissionManager.callerPlayer`, anti `/execute as`), mantenendo OP/console/RCON; l'albero comandi viene reinviato subito dopo le modifiche ai gruppi. I suggerimenti Tab includono `minecraft.command.*` e un nodo per ogni comando vanilla con requisito di livello. I gruppi interni restano visibili solo alla mod: `worldedit.*` è accettato/salvato ma per i plugin Bukkit serve bridge/forwarding o plugin permessi esterno.
- **Novità 0.29.2 — permessi al respawn e WorldEdit Fabric**: `perms/RespawnSync` copia esplicitamente i dati persistiti al respawn (Fabric `COPY_FROM` su `serverwelcome:persisted`, NeoForge `PlayerEvent.Clone` su `PlayerPersisted`) e riapplica prefisso + albero comandi, quindi gruppo/permessi/prefisso non si perdono morendo. Su Fabric `perms/FabricPermissionBridge` registra `PermissionCheckEvent` di `fabric-permissions-api`: i mod che usano l'API (WorldEdit Fabric in primis) vedono i permessi dei gruppi interni esatti o con wildcard (`worldedit.*` → `worldedit.selection.pos`, `worldedit.region.set`, ...), con normalizzazione `:` → `.` e `DEFAULT` per LuckPerms/OP. Su NeoForge/ArcLight con WorldEdit plugin Bukkit resta il limite del bridge/forwarding.
- **Novità 0.29.1 — colore della parentesi aperta del prefisso**: se il `displayName` di un gruppo inizia con codici legacy (`&9Helper`, `&2SURVIVOR`, `&l&9Helper`), `TextParser.hoistLeadingStyle` copia quei codici prima della parentesi aperta del formato (`prefix.format` per `{rank}`, `prefix.addonFormat` per `{addon}`, override `/utils prefix set` con `{rank}`): con `§6[{rank}] §f` e `&9Helper` si ottiene `[Helper]` tutto blu (parentesi aperta compresa); con `&2SURVIVOR` `[SURVIVOR]` tutto verde scuro; `&eVIP` addon → `[VIP]` giallo; senza codici iniziali il formato resta invariato (`[Admin]` oro). Se il placeholder non è preceduto da parentesi aperta (`[`, `(`, `<`, `{`) non cambia nulla.
- **Novità 0.29.0 — aggiornamento automatico affidabile**: su Windows `launch-update.ps1` avvia il helper `apply-update.ps1` in modo distaccato (WMI `Win32_Process.Create`, fallback `Start-Process`), che sostituisce il jar all'arresto del server; se un aggiornamento resta in sospeso, `cleanupOnStart` conserva marcatore e jar pronto e `UpdateCore.resumePending` riavvia il helper all'avvio successivo; i file residui in `config/serverwelcome-update/` vengono rimossi quando non c'è pending. Da 0.27.0/0.28.0 a 0.29.0 serve una volta l'installazione manuale del nuovo jar.

### 7.6 Teleportazione (`teleportation` + `homes`, `warps`, `tpa`)

**Case (`homes`)**: `/sethome [nome]`, `/home [nome]`, `/delhome [nome]`, `/homes`. Chiavi `[teleportation.homes]`: `enabled = true`, `defaultAvailable = true`, `initialHomes = 1`, `maxHomes = 5`, `unlockCost = 100.0`, `slotUpgradeCost = 50.0`, `slotUpgradeCostStep = 25.0`, `teleportDelaySeconds = 3`, `teleportCooldownSeconds = 5`, `cancelOnMove = true`, `cancelOnDamage = true`, `cancelOnLogout = true`, `crossDimension = true`.

**Warp (`warps`)**: `/warp [nome]`, `/warps`, `/setwarp <nome>`, `/delwarp <nome>` (admin o `serverwelcome.warps.admin`), `/utils warp list|setprice`. File `serverwelcome-warps.toml`. Chiavi `[teleportation.warps]`: `enabled = true`, `defaultAvailable = true` (`false` richiede `serverwelcome.warps.use`), `teleportDelaySeconds = 3`, `teleportCooldownSeconds = 5`, `cancelOnMove/cancelOnDamage/cancelOnLogout = true`. Prezzo > 0 addebitato solo al teletrasporto riuscito (richiede `economy` attiva).

**TPA (`tpa`)**: `/tpa <player>` (una richiesta in uscita per player, no self, notifica al destinatario), `/tpaccept [player]`, `/tpdeny [player]`, `/tpcancel`. Chiavi `[teleportation.tpa]`: `enabled = true`, `defaultAvailable = true`, `unlockCost = 100.0`, `baseCooldownSeconds = 30`, `cooldownUpgradeCost = 75.0`, `cooldownUpgradeCostStep = 50.0`, `cooldownUpgradeStepSeconds = 10`, `maxCooldownUpgrades = 3`, `minCooldownSeconds = 5`, `teleportDelaySeconds = 3`, `requestExpireSeconds = 60`, `cancelOnMove/cancelOnDamage/cancelOnLogout = true`.

**Motore teletrasporti**: delay configurabile, annullamento su movimento/danno/logout, cooldown, suoni vanilla di attesa/successo/annullamento; messaggi IT/EN.

### 7.7 Suoni (`[sounds]`)

Solo suoni vanilla di Minecraft riprodotti dal server (`enabled = true`, `volume = 1.0`, range 0..2). Esempi di eventi: click scheda/negozio (`ui.button.click`), acquisto riuscito (`player.levelup`), riscatto kit (`item.pickup`), casa/warp impostato (`experience.orb.pickup`), eliminato (`note_block.bass`), errore (`villager.no`), teletrasporto in attesa (`enderman.teleport`), completato (`player.teleport`), annullato (`note_block.bass`), richiesta TPA inviata/ricevuta (`experience.orb.pickup` / `note_block.pling`), accettata (`villager.yes`), rifiutata (`note_block.bass`). Il suono di notifica dei broadcast usa `soundId`/`soundVolume`/`soundPitch` per broadcast ma rispetta `[sounds] enabled` e `volume`.

### 7.8 Player Management (`player`)

12 comandi: `/feed`, `/heal`, `/fly`, `/god`, `/enderchest`, `/workbench`, `/hat`, `/ping`, `/playtime`, `/invsee`, `/trash`, `/repair` (`[all]`).

- Flag per comando in `[player]` (`feed = true` … `repair = true`); disattivando un flag il comando sparisce dall'albero e dai suggerimenti; `fly`/`god` usano persistenza su riconnessione (`flyPersistOnReconnect`/`godPersistOnReconnect`), `playtime` è salvato in `serverwelcome:playtime`, `invseeEditable = false` (copia in sola lettura) o `true` (menu live modificabile), `repairAllEnabled = true`, `healExtinguishFire = true`, `healEffects` (17 effetti negativi rimossi da `/heal`).
- Permessi: `serverutils.feed`/`.others`, `serverutils.heal`/`.others`, `serverutils.fly`/`.others`, `serverutils.god`/`.others`, `serverutils.enderchest`/`.others`, `serverutils.workbench`, `serverutils.hat`, `serverutils.ping`/`.others`, `serverutils.playtime`/`.others`, `serverutils.invsee`, `serverutils.trash`, `serverutils.repair` + `serverutils.repair.all`.
- `/utils player enable|disable` oppure `/utils module disable|enable player`.

### 7.9 Messaggi automatici (`broadcast`)

Broadcast a rotazione con **testo, intervallo e suono indipendenti per ogni broadcast** (`worlds` globale: `["*"]` = tutti i mondi oppure elenco di dimensioni). Max 512 caratteri per testo, max 100 broadcast, colori `&`/`§`, `{server}` = `welcome.serverName`. `intervalSeconds` 5..604800. Il timer invia il prossimo broadcast nei mondi scelti; se non ci sono destinatari l'indice non avanza. Comandi `/utils broadcast list|add|set|remove|interval|worlds|send|sound ...`. I file 0.16-0.18 vengono migrati automaticamente.

### 7.10 Formati durata (0.21.0)

Dove indicato (cooldown kit, intervalli broadcast, intervallo economia, file `cooldownSeconds`/`intervalSeconds`) si può usare un numero intero di secondi oppure una durata breve: `s` secondi, `m` minuti, `h` ore, `d` giorni, anche composte (`30s`, `15m`, `2h`, `1d`, `7d`, `1h30m`, `2m30s`, `1d 12h`, con spazi tra virgolette `"1h 30m"`). Massimo 7 giorni dove previsto.

- **Spawn di login e blocco movimento (0.27.0)**: con `loginSpawnActive = true` il player non autenticato viene portato allo spawn di login configurato e bloccato lì (rotazione libera); dopo login/registrazione torna all'ultima posizione nel mondo. Posizione persistente in `PlayerPersisted` (`serverwelcome:login_return`) per logout non autenticato, stop e crash. Comandi `/utils login spawn [set [player]|clear]`. Il blocco del movimento è lato server (pacchetti con posizione annullati + riallineamento al tick).

### 7.11 ShortCommands (`shortcommands`, 0.22.0)

`/day` (1000 tick), `/night` (13000 tick), `/creative [player]`, `/survival [player]`, `/adventure [player]`, `/spectator [player]`; stessi permessi admin, gate del modulo, funzionano nella dimensione del chiamante / con `[player]` anche da console.

### 7.12 Spawn del server (`spawn`, 0.23.0)

- `/utils setspawn [player]` (admin, modulo attivo): senza argomento usa il player che esegue il comando; salva il **blocco esatto** dove si trova (`floor` di x/y/z) con `yaw`/`pitch` in `serverwelcome-spawn.toml` (`active = true`) e aggiorna lo spawn della world (`level.dat`, quindi anche il rispawn dopo la morte senza letto/ancora usa lo stesso punto). Con `<player>` usa la posizione di quel player (anche da console/RCON). Da console senza argomenti: messaggio solo-player.
- **Spawn al join**: con il modulo attivo e `active = true`, ogni player che entra viene teletrasportato al centro del blocco dello spawn (`x+0.5, y, z+0.5`) nella dimensione e con la rotazione salvate; con `active = false` (spawn mai impostato) il join resta vanilla.
- `/utils module disable spawn`: comando e spawn al join si spengono senza toccare file né spawn della world; `enable` riattiva tutto. `/utils reload` rilegge il file. `/utils info` mostra `spawn=on/off`.

### 7.13 ClearLag (`clearlag`, 0.24.0)

- **Cosa fa**: modulo `clearlag` (nome **ClearLag**, 15° modulo, attivo di default, `/utils module disable clearlag`) che ogni `intervalSeconds` secondi rimuove i drop a terra (`minecraft:item`) nei mondi configurati per liberare RAM. Config in `serverwelcome-clearlag.toml` (sezione 5.7), modificabile da `/utils clearlag ...` o a mano + `/utils reload`.
- **Pulizia automatica**: `enabled` (default `true`, comando `on|off`); con `enabled = false` il timer è fermo e non partono avvisi né pulizie automatiche, ma il modulo resta attivo e `/utils clearlag now` funziona (`/utils info` mostra `clearlag=off`). `intervalSeconds` default 300 s (5..604800, anche `30s`/`5m`/`1h`/`1d`). Allo scadere i drop vengono rimossi, il timer riparte da un intervallo pieno.
- **Avviso**: `warningEnabled` (default `true`), `warningSeconds` (default 10, 1..3600; se ≥ intervallo parte subito dopo la pulizia precedente con i secondi effettivi), `warningText` (default `&e[ClearLag] &fI drop a terra verranno rimossi tra &c{seconds} &fsecondi!`), inviato una sola volta per ciclo ai player nei mondi gestiti con `{seconds}` e `{server}` sostituiti (colori `&`/`§`). Per la pulizia manuale `now` non viene inviato l'avviso.
- **Messaggio di pulizia**: `cleanupMessageEnabled` (default `true`), `cleanupMessageText` (default `&a[ClearLag] &fRimossi &e{count} &fdrop dal terreno.`); inviato ai player nei mondi gestiti a fine pulizia automatica o manuale anche con 0 drop rimossi (`{count}` = 0).
- **Filtri**: `excludedItems` (max 200): ID esatto (`minecraft:diamond`), tag (`#minecraft:swords`), wildcard `*` (`*_sword` sul path, `minecraft:*_ore` sull'ID completo); i drop esclusi restano a terra. `minAgeSeconds` (default 0 = tutti, max 86400): i drop più recenti di N secondi restano a terra. `worlds` (default `["*"]` = tutti): elenco di dimensioni in cui pulire e a cui inviare i messaggi; `worlds all` = tutti, `worlds add` da `*` restringe a quel mondo, `worlds remove` dell'ultimo mondo riporta a `*`.
- **Comandi** (`/utils clearlag ...`, admin, modulo attivo; funzionano anche con pulizia automatica spenta): `status` (alias `list`, o nessun argomento), `now` (alias `clear`), `on|off`, `interval <durata>`, `warning [on|off|delay <durata>|text <testo...>]`, `message [on|off|text <testo...>]`, `minage <durata>`, `exclude list|add <pattern>|remove <pattern>`, `worlds all|add <dimensione>|remove <dimensione>`. `now` azzera il timer (la prossima pulizia automatica arriva dopo un intervallo pieno).
- **Log**: `ClearLag caricate|ricaricate: pulizia automatica=on|off, intervallo=Ns, avviso=on|off (Ns), messaggio=on|off, eta' minima=Ns, esclusioni=N, mondi=...`; pulizia con drop `ClearLag (automatica|manuale): rimossi N drop in M mondi (esclusi X, troppo recenti Y, player raggiunti dal messaggio Z)` (con 0 rimossi solo debug); avviso `ClearLag: avviso di pulizia inviato a N player (Xs alla pulizia)` solo se raggiunge almeno un player.
- **Test 0.24.0**: script RCON 88/88 PASS su NeoForge e Fabric; test TOML a mano (durate, duplicati, `*`, fuori range, malformato, limite 200, persistenza dopo riavvio); test client reali (avviso e messaggio colorati, filtro mondi, `off`/`now`, esclusione reale `minecraft:diamond` su Fabric).
- **Limiti**: la variante Fabric Loader 0.19.2 è compilata ma non ritestata a runtime nella 0.24.0; non c'è un test multi-player in mondi diversi.

### 7.14 Aggiornamento automatico (`/utils update`, 0.25.0; avviso admin 0.27.0)

- **Comandi** (admin, sempre disponibili come `/utils reload`; nessun modulo richiesto): `/utils update` controlla l'ultima release GitHub e, se più recente, scarica, verifica e installa il nuovo jar in `mods/`; `/utils update check` fa solo il controllo mostrando versione installata, ultima release e nome del file.
- **Fonte e asset**: API GitHub `releases/latest` del repository; il tag `vX.Y.Z` viene confrontato con la versione in esecuzione (`già aggiornato` se ≤). Asset scelto: `serverutils-<ver>-neoforge.jar` su NeoForge; su Fabric `serverutils-<ver>-fabric.jar` con Fabric Loader ≥ 0.20.1, altrimenti `serverutils-<ver>-fabric-loader0.19.2.jar` (Loader < 0.20.1). Se l'asset manca: errore con elenco dei file disponibili.
- **Verifica**: download in `config/serverwelcome-update/` (max 10 MiB) con controllo della dimensione dichiarata dall'API, SHA-256 confrontato col campo `digest` della release e metadati del jar (`META-INF/neoforge.mods.toml`: `modId="serverwelcome"` e `version`; `fabric.mod.json`: `id`, `version`, `environment: "server"`, `depends.fabricloader` compatibile col Loader in esecuzione). Nessuna modifica a `mods/` prima della verifica.
- **Installazione e riavvio**: il nuovo jar prende il nome canonico `serverutils-<ver>-<suffix>.jar`; quello vecchio viene rimosso (rinominato in `.old` e poi cancellato). Su Linux la sostituzione avviene subito; su Windows il jar in esecuzione è bloccato: la mod scrive `config/serverwelcome-update/pending-update.txt` e avvia in background `apply-update.ps1` (PowerShell) che attende la chiusura del processo del server e scambia i file all'arresto (su Unix, se serve, `apply-update.sh`). In entrambi i casi **basta riavviare il server**: al riavvio parte la nuova versione. Messaggi: `Server Utils aggiornato alla versione X (file): riavvia il server per caricare la nuova versione.` oppure `Server Utils X scaricato e verificato (file): il jar verrà sostituito automaticamente all'arresto del server. Riavvia il server per completare l'aggiornamento.`
- **Pulizia all'avvio**: `cleanupOnStart` rimuove backup `serverutils-*.jar.old`, temporanei `.serverutils-update-*.tmp` e il marcatore pending; se l'update è stato applicato logga `Aggiornamento: aggiornamento alla versione X applicato (...)`, altrimenti avvisa con il percorso del file pronto.
- **Log**: `Aggiornamento: controllo release GitHub per <NeoForge|Fabric> (versione attuale X)`, `Aggiornamento: gia' aggiornato (...)`, `Aggiornamento: nuova versione Y disponibile (...)`, `Aggiornamento: checksum SHA-256 verificato: ...`, `Aggiornamento: scaricato e verificato ...`, `Aggiornamento: jar sostituito: ...`, `Aggiornamento: script di aggiornamento avviato (PID ...)`, `Aggiornamento non riuscito (...)`. Log dello script in `config/serverwelcome-update/update.log`.
- **Limiti**: la 0.24.0 non contiene il comando → la **0.25.0 va installata una volta a mano**; dalla 0.25.0 in poi `/utils update` + riavvio. In ambiente di sviluppo (`runServer`/`runClient`) la mod è caricata dalle classi e l'installazione risponde `Aggiornamento automatico non disponibile in ambiente di sviluppo...` (`update check` funziona). Il comando è sincrono, richiede HTTPS verso GitHub (api.github.com, github.com, objects.githubusercontent.com) e senza token il limite API è 60 richieste/ora per IP. Su Windows con riavvio automatico istantaneo attendere qualche secondo tra stop e start perché lo script completi lo scambio; nessun rollback automatico (reinstallare la versione precedente dalla pagina Releases in caso di problemi).
- **Test 0.25.0**: harness `UpdateCore` 24/24 PASS con API GitHub reale e release v0.24.0 (check/already latest, validazione jar, download+installazione diretta Fabric standard e variante 0.19.2 con SHA-256, jar bloccato su Windows sostituito dallo script PowerShell dopo l'uscita del processo, pulizia all'avvio, errori rete/HTTP/pending/dev); server dev NeoForge e Fabric 0.25.0 + RCON (`/utils info` v0.25.0 15/15, `/utils help`, `/utils update check`/`update` → già aggiornato 0.25.0 vs 0.24.0, log `Aggiornamento: ...`).

### 7.15 Login (`login`, 0.25.1; spawn di login e blocco movimento 0.27.0)

- **Cosa fa**: modulo `login` (nome **Login**, 16° modulo, attivo di default, `/utils module disable login`) per **server offline-mode (cracked)**: al join il player non autenticato viene bloccato lato server finché non esegue `/register <password> <conferma>` (primo accesso, minimo 8 caratteri) o `/login <password>`. Su server online-mode tutti i player sono già verificati da Mojang e non vengono bloccati. Il modulo è attivo di default dopo l'aggiornamento: i player devono registrarsi al primo accesso, oppure l'owner può disattivarlo (`/utils module disable login`, accesso libero immediato).
- **Blocco server-side**: `LoginGuardMixin` annulla movimento (pacchetti movimento/veicolo/input), interazioni, uso oggetti, attacco, inventario, chat e tutti i comandi tranne `/login` (alias `/l`), `/register` (alias `/reg`) e `/premium`; `ItemEntityPickupMixin` blocca la raccolta drop; il tick congela la posizione al punto di join, azzera movimento/caduta, ferma i veicoli e rende invulnerabili (stato originale ripristinato dopo il login). Chat/comandi non consentiti non raggiungono gli altri player né vengono eseguiti; il player riceve un promemoria `[Login] Devi prima effettuare il login ...` (max ogni 1,5 s).
- **Timer di autenticazione**: `loginTimeoutSeconds` (default 120, 10..3600) — allo scadere il player non autenticato viene disconnesso (`Tempo scaduto per il login...`); il messaggio di benvenuto mostra i secondi (`Hai N secondi`). Configurabile da file o con `/utils login timeout <durata>` (secondi o `30s`/`2m`/`1h`), applicato subito; il file viene riscritto in formato canonico.
- **Tentativi e lockout**: password errata → `Password errata. Tentativi rimasti: N.`; raggiunti `maxLoginAttempts` (default 5) → disconnessione con `Troppi tentativi di login falliti: riprova tra N secondi.` e blocco nome+IP per `lockoutSeconds` (default 60, 1..86400; `/utils login lockout <durata>`); un join durante il blocco viene rifiutato con i secondi rimanenti; scaduto il blocco si può riprovare. Lockout in memoria (si azzera al riavvio).
- **Password**: `minPasswordLength` 8 (4..64), `maxPasswordLength` 64 (8..128), nessuno spazio, diversa dal nome utente; `/changepassword <vecchia> <nuova>` (solo autenticato, verifica la vecchia, nuova diversa). Hash PBKDF2-HMAC-SHA256 (210.000 iterazioni, chiave 256 bit, salt casuale 16 byte per account, confronto in tempo costante) in `serverwelcome-login-accounts.toml`; nessuna password in chiaro né nei log. La password resta nella cronologia del client (comando chat), non nei log del server.
- **Premium**: `/premium` (autenticato) mostra l'avviso; `/premium confirm` marca `premium = true`, salva e disconnette. Al reconnect, `ServerLoginPacketListenerImplMixin` forza l'handshake online-mode Mojang solo per quell'username: se la sessione è valida il profilo viene convertito nell'**UUID offline** dello stesso nome mantenendo le proprietà skin e il player entra già autenticato (`Accesso premium verificato: bentornato ...`) senza password; un client cracked con username premium viene rifiutato (`Failed to log in: Invalid session`). Se i server Mojang non rispondono o l'account non è premium il join viene rifiutato; `/utils login unpremium <player>` rimuove il flag (recupero) e riporta al login con password. Un account premium con password resettata continua a riconoscersi da solo: per forzare il login con password serve prima `unpremium`.
- **Admin**: `/utils login settings` (o `/utils login`) mostra `Login: timer di autenticazione=120s, blocco tentativi=60s, tentativi massimi=5, password=8-64 caratteri`; `/utils login timeout <durata>`; `/utils login lockout <durata>`; `/utils login status <player>` (`Account X: registrato=sì/no, premium=sì/no, ultimo accesso=..., blocco=nessuno/Ns`); `/utils login reset <player>` (azzera password; se online disconnette; avvisa se premium); `/utils login unpremium <player>` (rimuove premium; se online disconnette). Suggerimenti Tab con player online e nomi account.
- **Modulo off/on**: `disable` sblocca subito i player online, ripristina l'invulnerabilità, azzera le sessioni, nasconde comandi/help (`login=off`, 15/16); `enable` ri-blocca subito i player online e chiede login/registrazione (senza handshake premium finché non si riconnettono).
- **File**: `serverwelcome-login.toml` (sezione 5.8) e `serverwelcome-login-accounts.toml` (sezione 5.9). Valori non validi → default con avviso; TOML malformato → impostazioni/account precedenti mantenuti.
- **Test 0.25.1**: NeoForge e Fabric con server dev + client reali: migrazione 16/16; join bloccato (posizione invariata con W, chat/`/utils info` annullati con promemoria); `/register` con errori e successo; `/changepassword`; `/login` errato (tentativi) e corretto dopo riavvio client; lockout 15s (5 tentativi → kick, join rifiutato durante il blocco, ripresa dopo scadenza); timeout 10s → kick; `/premium confirm` + reconnect rifiutato con client cracked (`Invalid session`) su entrambi i loader; `unpremium`/`reset`/`status`; comandi `settings|timeout|lockout` con validazione; modulo off/on; config fuori range (4 avvisi + fallback) e malformata (mantiene precedenti). **Variante Fabric Loader 0.19.2** testata a runtime dopo la release su server dedicato reale (Fabric Loader 0.19.2 + Fabric API 0.141.7+1.21.11, `serverutils-fabric-loader0.19.2-0.25.1.jar` in `mods/`) + client reale: avvio `Fabric 0.19.2` 16/16 senza errori mixin/mod, join/movimento/chat bloccati, registrazione, `/changepassword`, login errato/corretto, `/premium confirm` + rifiuto `Invalid session` del client cracked, `unpremium`, timeout 10s → kick, lockout 60s con join rifiutato durante il blocco, modulo off/on, reset admin, `/utils update check`.
- **Limiti**: la verifica Mojang riuscita con un account premium reale non è stata testata (nessun account premium nell'ambiente): testato il rifiuto del client cracked; il flusso riusa l'handshake vanilla online-mode. La variante Fabric Loader 0.19.2 è stata testata a runtime dopo la release (server dedicato Loader 0.19.2 + client reale; dettagli in `VERIFICHE_TECNICHE.md` §38.6). Su server offline un nome non ancora registrato può essere registrato dal primo che lo usa (limite intrinseco dell'offline-mode): registrarsi presto e usare `/premium` per proteggere i nomi premium.

- **Avviso nuova versione agli admin (0.27.0)**: al primo join di un admin in ogni avvio, controllo GitHub asincrono una sola volta; se c'è una release più nuova, messaggio **in inglese** solo agli admin: `New Server Utils version available: <nuova> (running <attuale>). Use /utils update to install it, then restart the server.`; nessun messaggio per i player normali, se aggiornati o su errore.

### 7.16 Custom Heads (`customheads`, 0.26.0, catalogo predefinito 0.26.1)

- **Cosa fa**: modulo `customheads` (nome **Custom Heads**, 17° modulo, attivo di default, `/utils module disable customheads`) con menu `/customheads [categoria]` per distribuire **teste di player con texture personalizzate** (oggetti, decorazioni, animali, cibo, simboli, ecc.) organizzate in categorie; dalla 0.26.1 il catalogo iniziale contiene 28 teste già pronte con la texture giusta per ogni nome. Le teste sono **`minecraft:player_head` vanilla** con componente `minecraft:profile` (proprietà `textures`): nessun nuovo blocco/oggetto, nessuna mod client; la testa ricevuta conserva texture e nome anche piazzata.
- **Menu** (`CustomHeadsMenu`, cassa vanilla 9x6): riga 0 con una scheda per categoria (icona della categoria, nome oro con `» ` e glint se selezionata, grigia se inattiva; fino a 9 categorie); righe 1-4 con cornice ciano e teste centrate (4x7 = 28 per pagina), barriera con "Nessuna testa in questa categoria" se vuota; riga 5 con frecce pagina precedente/successiva (slot 45/53) e libro info (slot 49: pagina, categoria, teste nella categoria e totale, suggerimento). Click lato server: scheda → cambia categoria e azzera la pagina; testa → consegna l'oggetto (`Hai ricevuto: <nome>`, in inventario o a terra se pieno, suono); frecce → cambiano pagina; nessun oggetto della GUI può essere preso o spostato. Se il player perde il permesso o il modulo viene spento il menu si chiude.
- **Permesso**: `serverwelcome.customheads.use` (25° nodo totale: 5 storici + 20 `serverutils.*`; fallback gruppo interno → OP level 2 → PermissionAPI/LuckPerms; suggerito in `/utils group perm add|remove`). `/customheads` verifica il chiamante reale (`/execute as` non bypassa); `/utils heads ...` richiede permesso admin e modulo attivo.
- **Catalogo**: `serverwelcome-customheads.toml` (sezione 5.10), dalla 0.26.1 5 categorie predefinite e **28 teste predefinite con texture abbinate al nome** (`catalogVersion = 2`; i file 0.26.0 con le sole categorie predefinite e nessuna testa vengono migrati al primo avvio; un file 0.26.1 con `heads = []` resta vuoto); lim. 9 categorie, 1000 teste, nomi 64 caratteri con colori `&`/`§` (nomi di soli codici colore rifiutati/fallback id con avviso). Texture accettate come Base64 `textures`, URL `http(s)` dell'immagine o hash Mojang (normalizzate in Base64 canonico con validazione `textures.SKIN.url`). Ogni testa è costruita dal proprio record: nome in `minecraft:custom_name` (colori legacy), texture in `minecraft:profile` con UUID deterministico da id + texture (teste identiche si impilano, texture aggiornata non usa la cache vecchia del client); `profile.name` derivato dal nome senza colori (max 16).
- **Catalogo predefinito 0.26.1**: 28 teste in `customheads/CustomHeadsDefaults` — Decorazioni: Lanterna, Vaso di fiori, Falò, Candela, Lampada; Oggetti: Baule, Botte, Libro, Orologio, Chiave; Animali: Gatto, Cane (Shiba), Panda, Ape (bombo), Pinguino; Cibo: Mela, Torta, Ciambella, Gelato (cono), Carota, Anguria, Pizza, Biscotto; Simboli: Stella, Cuore, Diamante, Corona, Faccina felice. Ogni nome ha la texture dell'oggetto corrispondente (selezionata con un contact sheet delle skin candidate e verificata su client reale); gli admin possono rinominarle, cambiarne la texture, spostarle o rimuoverle come qualsiasi testa.
- **Comandi**: `/customheads [categoria]`; `/utils heads list|info|add|remove|rename|settexture|setcategory|give|reload` e `/utils heads category list|add|rename|seticon|remove|move` (sezione 6). Errori dedicati IT/EN (id/nome/texture/icona non validi, duplicati, limiti, categoria non vuota/ultima, salvataggio fallito); ogni modifica riscrive il file, lo rilegge e in caso di errore ripristina il backup; `/utils reload` ricarica anche il catalogo (`heads=N teste in M categorie`).
- **Test 0.26.1**: NeoForge, Fabric 1.21.11 e variante Fabric Loader 0.19.2 con server + client reali: creazione default con 28 teste (`Custom Heads caricate: 28 teste in 5 categorie`), migrazione file 0.26.0 all'avvio e con `/utils heads reload` (file canonico con `catalogVersion = 2`), file 0.26.1 con `heads = []` che resta vuoto; menu `/customheads` con le 5 categorie e texture corrette a schermo; verifica NBT di tutte le 28 teste (nome, colore, `profile.name`, `textures` Base64) → **28/28 PASS** su tutti e tre i runtime.
- **Test 0.26.0**: NeoForge e Fabric con server dev + client reali: migrazione 17/17, file e log default, `PermissionNode` 25; comandi admin (Base64/URL/hash, rename colori, settexture, setcategory, category add/rename/seticon/remove/move, errori/limiti); menu su client reale con click su scheda/testa/freccia, `player_head` con `profile`+`custom_name` corretti, tooltip, stack, categoria vuota, 30 teste → pagina 2 e `extra29`, testa piazzata; **verifica per-testa**: 8 teste con 4 texture e nomi colorati → NBT testo/colore/`profile.name`/`textures` 8/8 PASS, tooltip del menu abbinati, rename/settexture 2/2 PASS, impilamento selettivo; nomi di soli codici colore rifiutati/fallback con avviso; modulo off (menu chiuso, comando rimosso) / on; reload, file malformato e file con 5 anomalie. Variante Fabric Loader 0.19.2 su server dedicato reale + client reale: 17/17, menu, click scheda/testa → `player_head` con texture, `give`, modulo off/on, reload.
- **Limiti**: il catalogo predefinito è una selezione curata di 28 teste (l'admin può modificarlo/rimuoverlo da comando o file); i client devono raggiungere l'URL della skin (`textures.minecraft.net`); max 9 categorie e 28 teste per pagina; niente ricerca né anteprima 3D oltre al tooltip; non testato con più player simultanei su menu diversi. Dettagli in `VERIFICHE_TECNICHE.md` §39 (0.26.1 in §39.8), `CONFIGURAZIONE.md`, `RISCHI_E_TEST.md` rischio 23.

---

## 8. Dati salvati per giocatore

Chiavi nel playerdata (namespace `serverwelcome`), dentro `PlayerPersisted` su NeoForge e `fabric:attachments` → `serverwelcome:persisted` su Fabric (copiato al respawn):

- `serverwelcome:group` (gruppo principale), `serverwelcome:addon_groups` (gruppi aggiuntivi), `serverwelcome:initialized`, `serverwelcome:welcomed` (flag benvenuto), `serverwelcome:prefix` (override prefisso), `serverwelcome:balance` (saldo), `serverwelcome:kits` (kit permanenti sbloccati), `serverwelcome:kit_cooldowns` (scadenze cooldown kit), `serverwelcome:homes` / `homes:unlocked` / `homes:bonus` (case), `serverwelcome:tpa:unlocked` / `tpa:cooldown_upgrades` (TPA), `serverwelcome:playtime` (secondi), `serverwelcome:fly` e `serverwelcome:god` (flag persistenza).
- I file `config/serverwelcome-*.toml` sono interscambiabili tra NeoForge e Fabric; i dati player no (meccanismi di persistenza diversi).

---

## 9. Sito web attuale (cosa esiste già e come aggiornarlo)

- Cartella **`website/`** del repository: sito statico HTML/CSS/JS senza build, pubblicato da GitHub Pages tramite `.github/workflows/pages.yml` (deploy a ogni push su `main`).
- Pagine: `index.html` (home), `features.html` (funzionalità), `modules.html` (moduli), `commands.html` (comandi), `configuration.html` (configurazione), `download.html` (download e changelog recente), `installation.html` (installazione), `faq.html` (domande frequenti), `assets/css/style.css`, `assets/js/main.js`, `server.js`, `.nojekyll`.
- Stile: tema chiaro, `--accent: #234e70`, `--accent-hover: #1a3b55`, `--accent-soft: #f0f5f9`, `--ink: #1c2430`, sfondo `#fafbfc`, font di sistema; sidebar di navigazione con tutte le pagine, riquadro versione (`0.28.0`), footer con `Server Utils 0.28.0 — mod server-side per Minecraft 1.21.11 (mod id serverwelcome)` e `NeoForge 21.11.42 · Fabric Loader 0.20.1+ · Java 21`.
- Nella sidebar di ogni pagina va mostrata la versione corrente (0.29.2) e le voci: Panoramica, Funzionalità, Moduli, Comandi, Configurazione, Installazione, Download, FAQ.
- Link da usare: repository GitHub, release “latest” (`https://github.com/alezzzzzzzzzzzio/Server-Utils---Minecraft-Mod/releases/latest`), sito Pages (`https://alezzzzzzzzzzzio.github.io/Server-Utils---Minecraft-Mod/`).
- **Cosa aggiornare a ogni nuova release**: numero di versione in tutte le pagine (sidebar, footer, download, tabella jar, esempi di build), nomi dei jar (`serverutils-<ver>-neoforge.jar`, `serverutils-<ver>-fabric.jar`, `serverutils-<ver>-fabric-loader0.19.2.jar`), dimensioni, sezione “Novità della <ver>” in `download.html`/`features.html`, elenco moduli (oggi 17), elenco comandi, FAQ.

---

## 10. Setup tipico di un server (esempio passo-passo per la guida)

1. Installare il jar in `mods/` e avviare il server; verificare con `/utils info` (`17/17 attivi`).
2. **Gruppi e permessi** (esempio Moderator):
   - `/utils group create moderator primary Moderator`
   - `/utils group set <player> moderator`
   - `/utils group perm add moderator serverwelcome.warps.admin` (e altri nodi; il Tab suggerisce anche quelli di LuckPerms/WorldEdit/EssentialsX ecc. se installati)
   - `/utils group add <player> vip` per mantenere i vantaggi VIP → prefisso `[Moderator] [VIP]` e permessi uniti.
3. **Prefisso**: `/utils group displayname member Membro`; formato in `prefix.format` (`§6[{rank}] §f`); override con `/utils prefix set <player> ...`.
4. **Restrizioni**: `/utils interaction list`, `block add minecraft:chest`, `block remove #minecraft:beds`, `entity add minecraft:armor_stand`.
5. **Economia**: `/utils economy interval 15m`, `/utils economy playreward 5`, `/utils economy mobreward 2`, `/utils economy playerreward 50`; saldo con `/balance`.
6. **Kit**: `/utils kit create starter Kit iniziale` (dall'inventario), `/utils kit set starter free`, `/utils kit cooldown starter 1h`; aspetto nel negozio: `/utils kit displayname starter &6Kit iniziale`, `/utils kit description starter &7Tutto il necessario per partire`, `/utils kit icon starter` con l'oggetto scelto in mano (`/utils kit icon starter clear` per tornare al primo oggetto); acquisti con `/serverkits` o `/kit`.
7. **Warp e case**: `/setwarp cappella`, `/utils warp setprice cappella 0`; i giocatori usano `/sethome casa`, `/home casa`.
8. **TPA**: `/tpa <player>`, `/tpaccept`, `/tpdeny`, `/tpcancel` (delay/cooldown in `[teleportation.tpa]`).
9. **Messaggi automatici**: `/utils broadcast add &6[Server Utils] &fBenvenuto su &e{server}&f!`, `/utils broadcast interval 1 15m`, `/utils broadcast sound 1 on`.
10. **Spawn**: posizionarsi sul blocco voluto e `/utils setspawn` (oppure `/utils setspawn <player>`); da quel momento chi entra spawna lì; `/utils module disable spawn` per spegnere.
11. **ClearLag**: `/utils clearlag interval 15m`, `/utils clearlag warning delay 30s`, `/utils clearlag warning text &e[ClearLag] &fPulizia drop tra &c{seconds}s`, `/utils clearlag message text &a[Pulizia] &fRimossi &e{count} &fdrop.`, `/utils clearlag exclude add minecraft:diamond`, `/utils clearlag exclude add #minecraft:swords`, `/utils clearlag status`; pulizia immediata con `/utils clearlag now`, sospensione automatica con `/utils clearlag off`.
12. **Aggiornamenti**: `/utils update check` per vedere se c'è una nuova versione; `/utils update` per scaricarla, verificarla e installarla; poi riavviare il server (su Windows lo script di supporto completa lo scambio all'arresto). La 0.26.1 si installa con `/utils update` da un server 0.25.0 o successivo (inclusa la 0.26.0); da 0.24.0 serve una volta l'installazione manuale.
13. **Login**: con il modulo attivo (default) i player si registrano al primo join con `/register <password> <conferma>`; l'owner imposta timer e blocco con `/utils login timeout 2m`, `/utils login lockout 90s` e controlla con `/utils login settings`; i player premium dopo il login eseguono `/premium confirm` e si riconnettono; per reset password `/utils login reset <player>`, per rimuovere il premium `/utils login unpremium <player>`; per disattivare tutto `/utils module disable login`.
14. **Custom Heads**: dalla 0.26.1 il catalogo parte già con 28 teste predefinite con texture corrette (Mela, Lanterna, Baule, Gatto, Stella, ...): basta concedere il permesso `/utils group perm add member serverwelcome.customheads.use` (o OP 2/LuckPerms) e i player usano `/customheads` (o `/customheads food`) cliccando una testa per ricevere il `minecraft:player_head`. Per aggiungere altre categorie/teste: `/utils heads category add drinks Bevande`, `/utils heads category seticon drinks minecraft:cake`, `/utils heads add limonata drinks <texture Base64/URL/hash>`, poi `/utils heads rename limonata &eLimonata`; `/utils heads give <player> <id>` per consegna diretta; `/utils heads reload` dopo modifiche manuali; per spegnere tutto `/utils module disable customheads`.
15. **Backup/config**: i file sono in `config/serverwelcome-*.toml`; `/utils reload` ricarica dopo modifiche manuali.

---

## 11. Cosa NON dire / limiti noti

- Non è un plugin Bukkit/Paper: è una mod NeoForge/Fabric (su ArcLight, server ibrido, può rilevare anche i plugin Bukkit per i suggerimenti permessi).
- Il rilevamento dei plugin Bukkit via reflection non è stato provato su un ArcLight reale nell'ambiente di sviluppo (su NeoForge/Fabric puro il controllo restituisce semplicemente “assente”).
- I suggerimenti permessi sono solo suggerimenti Tab: non concedono permessi da soli.
- Su Fabric la variante per Fabric Loader 0.19.2 è compilata con `fabricloader >=0.19.2`; il jar standard richiede Loader ≥ 0.20.1. Nella 0.25.1 la variante 0.19.2 è stata testata a runtime su un server dedicato reale con Fabric Loader 0.19.2 + Fabric API 0.141.7+1.21.11 e client reale (registrazione, login, `/premium`, lockout, timeout, modulo off/on, reset admin, `/utils update check`); nella 0.26.0 è stata testata allo stesso modo con Custom Heads (17/17 moduli, menu `/customheads`, click scheda/testa → `player_head` con texture, `give`, modulo off/on, reload); nella 0.26.1 è stata ritestata con il catalogo predefinito di 28 teste (creazione default, 5 categorie verificate a schermo, 28/28 teste verificate via NBT); nella 0.28.0 è stata avviata con `serverutils-fabric-loader0.19.2-0.28.0.jar` (17/17 moduli, `Done`) e testata via RCON sui nuovi comandi `kit description`/`kit icon` e su `utils help`.
- Custom Heads: dalla 0.26.1 il file nasce con 5 categorie e **28 teste predefinite con texture abbinate al nome** (Lanterna, Vaso di fiori, Falò, Candela, Lampada / Baule, Botte, Libro, Orologio, Chiave / Gatto, Cane, Panda, Ape, Pinguino / Mela, Torta, Ciambella, Gelato, Carota, Anguria, Pizza, Biscotto / Stella, Cuore, Diamante, Corona, Faccina felice); i file 0.26.0 con le sole categorie predefinite e `heads = []` vengono migrati al primo avvio, mentre un file 0.26.1 svuotato dall'admin resta vuoto. Gli admin aggiungono/modificano/rimuovono teste con `/utils heads ...` o modificando `serverwelcome-customheads.toml`. Le teste sono `minecraft:player_head` vanilla con profilo `textures`: i client devono poter raggiungere l'URL della skin (come per le teste vanilla, es. `textures.minecraft.net`). Il menu accede con permesso `serverwelcome.customheads.use` (non concesso automaticamente a chi ha solo `serverwelcome.admin`: va aggiunto al gruppo o dato OP 2/LuckPerms). Max 9 categorie e 28 teste per pagina, niente ricerca. Ogni testa ha nome (colori `&`/`§`, rifiutati i nomi di soli codici colore) e texture validati e viene costruita dal proprio record (verificato per-testa: NBT `custom_name`/`profile.name`/`textures` e tooltip del menu); non testato con più player simultanei su menu diversi.
- Login: il modulo è attivo di default dopo l'aggiornamento (i player devono registrarsi al primo accesso; disattivabile con `/utils module disable login`). La verifica Mojang riuscita con un account premium reale non è stata testata nell'ambiente di sviluppo: è stato verificato il rifiuto di un client cracked con username premium (`Invalid session`) e il codice riusa l'handshake online-mode vanilla. Su server offline un nome non ancora registrato può essere registrato dal primo che lo usa. Le password sono comandi chat (restano nella cronologia del client, non nei log del server) e sono salvate solo come hash PBKDF2-HMAC-SHA256 salato.
- `/utils update` funziona dalla 0.25.0 in poi (la 0.24.0 non ha il comando): la 0.25.0 va installata una volta a mano. In ambiente di sviluppo l'installazione non è disponibile (`DEV_ENV`); il test end-to-end su un server di produzione con riavvio non è stato eseguito (download/verifica/installazione e sostituzione del jar bloccato su Windows sono coperti dall'harness con API GitHub reale e release v0.24.0).
- ClearLag rimuove i drop a terra (`minecraft:item`) nei mondi gestiti: non tocca blocchi, entità diverse dagli item, inventari o player. Per evitare la perdita di oggetti rari usare esclusioni/minAge/mondi e tenere attivo l'avviso; non usarlo insieme a un altro sistema di pulizia drop.
- La mod è solo lato server: non va installata sul client.
- `README.txt` sul copyright (© 2026 alezzzzzzzzzzzio / Server Utils, All Rights Reserved) è incluso in entrambi i jar; il progetto non è affiliato a Mojang/Microsoft/NeoForge/Fabric.
- Testi in italiano/inglese in base alla lingua del client; i log del server sono in italiano.

---

## 12. Documenti di dettaglio nel repository

| File | Contenuto |
|---|---|
| `README.md` | Panoramica del progetto, funzionalità, struttura, build, requisiti |
| `CHANGELOG.md` / `fabric/CHANGELOG.md` | Changelog dettagliato per versione (NeoForge / Fabric), con test eseguiti |
| `docs/CONFIGURAZIONE.md` | Guida completa a configurazione, opzioni, comandi, esempi |
| `docs/ARCHITETTURA_TECNICA.md` | Architettura e dettagli implementativi (sezioni 1-36, incluse §25 spawn, §26 PermissionAdvisor, §27 ClearLag, §28 aggiornamento automatico, §29 Login, §30 Custom Heads, §31 Login/kit/avviso admin, §32 kit personalizzabili/riscatto automatico al primo join, §33 permessi wildcard/comandi vanilla, §34 aggiornamento automatico affidabile e §35 prefisso/parentesi colorata) |
| `docs/VERIFICHE_TECNICHE.md` | Verifiche e test eseguiti (sezione §44 per 0.29.2, §43 per 0.29.1, §42 per 0.29.0, §41 per 0.28.0, §40 per 0.27.0, §39 per 0.26.0 e 0.26.1) |
| `docs/RISCHI_E_TEST.md` | Rischi (rischio 27 aggiornamento automatico, 26 permessi wildcard/comandi vanilla, 25 kit personalizzabili/riscatto automatico al primo join, 24 avviso aggiornamenti/Login, 23 Custom Heads), compatibilità, piano di test e checklist |
| `docs/PIANO_E_PIPELINE.md` | Fasi di sviluppo e pipeline operativa (Fase 38 per la 0.29.2, Fase 37 per la 0.29.1, Fase 36 per la 0.29.0, Fase 35 per la 0.28.0, Fase 34 per la 0.27.0, Fase 33-bis per la 0.26.1) |
| `docs/PORTING_FABRIC.md` | Parità NeoForge ↔ Fabric e differenze strutturali |
| `docs/NEOFORGE.md` | Note su ambiente NeoForge/ArcLight |
| `docs/README.md` | Indice della documentazione e stato per versione |
| `fabric/README.md` | Dettagli del progetto Fabric |
| `website/` | Sito statico attuale (HTML/CSS/JS) |
