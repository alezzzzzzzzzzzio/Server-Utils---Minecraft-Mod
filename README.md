# Server Utils — Mod server-side per Minecraft 1.21.11 (NeoForge + Fabric)

**Server Utils** (mod id interno `serverwelcome`, comando principale `/utils` con alias `/serverutils`, `/serverwelcome`) è una mod **solo lato server** per **Minecraft 1.21.11**: i giocatori non devono installare nulla sul client. Lo stesso comportamento di gioco è disponibile per:

- **NeoForge 21.11.42** (pensato per server ibridi/ArcLight) — progetto nella radice del repository;
- **Fabric** (Loader 0.20.1, Fabric API 0.141.7+1.21.11) — progetto nella cartella [`fabric/`](fabric/README.md).

Versione corrente: **0.28.0** — changelog: [`CHANGELOG.md`](CHANGELOG.md) (NeoForge), [`fabric/CHANGELOG.md`](fabric/CHANGELOG.md) (Fabric).

- Sito web (GitHub Pages): [alezzzzzzzzzzzio.github.io/Server-Utils---Minecraft-Mod](https://alezzzzzzzzzzzio.github.io/Server-Utils---Minecraft-Mod/)
- Release: [v0.27.0](https://github.com/alezzzzzzzzzzzio/Server-Utils---Minecraft-Mod/releases/latest)

## Funzionalità

- **Moduli attivabili/disattivabili** (`serverwelcome-modules.toml`, `/utils module list|enable|disable`): `welcome`, `prefix`, `perms`, `interaction`, `economy`, `kits`, `teleportation` (`homes`, `warps`, `tpa`), `player`, `broadcast`, `shortcommands`, `spawn`, `clearlag`, `login`, `customheads`. Disattivare un modulo non perde configurazione né dati.
- **Benvenuto**: dialog vanilla in italiano/inglese al primo ingresso (nessuna mod client), con fallback in chat.
- **Prefisso**: per gruppo e per giocatore, modalità `scoreboard` (tab list, nametag, chat) o `events`, placeholder `{player}`/`{rank}`/`{server}`, colori legacy `&`/`§`, gruppi principali e aggiuntivi (es. `[Admin] [VIP]`).
- **Gruppi e permessi interni** senza LuckPerms (su Fabric LuckPerms è supportato in modo opzionale tramite `fabric-permissions-api`; su NeoForge tramite `PermissionNode`/`PermissionAPI`), comandi `/utils group ...`.
- **Restrizioni interazione** in survival: barili, letti (`#minecraft:beds`), item frame/glow item frame, con bypass configurabile.
- **Economia**: `/balance`, guadagno per tempo giocato e per kill di mob/player, `/utils economy ...`.
- **Kit**: `/serverkits` (`shop` GUI 9x6, `list`, `claim`, `buy`), kit `free`/`permanent`/`single`, creazione da inventario, **cooldown per ogni kit** (`cooldownSeconds`, `/utils kit cooldown <id> <durata>`, persistente a logout/riavvio).
- **Teleportazione e negozio**: `/sethome`/`/home`/`/delhome`/`/homes`, `/warp`/`/warps`/`/setwarp`/`/delwarp`, `/tpa`/`/tpaccept`/`/tpdeny`/`/tpcancel`, `/shop` a schede (Kit, Case, TPA) con acquisti server-side.
- **Suoni vanilla di feedback** per teletrasporti, negozio, kit, errori e moduli (`[sounds] enabled/volume`).
- **Player Management** (12 comandi): `/feed`, `/heal`, `/fly`, `/god`, `/enderchest`, `/workbench`, `/hat`, `/ping`, `/playtime`, `/invsee`, `/trash`, `/repair`, con permessi `serverutils.*`.
- **Messaggi automatici** (`serverwelcome-broadcasts.toml`): per ogni broadcast testo, intervallo (`intervalSeconds`), suono di notifica (`soundEnabled`/`soundId`/`soundVolume`/`soundPitch`) indipendenti; `worlds` globale; migrazione automatica dei file 0.16-0.18; comandi `/utils broadcast ...`.
- **Formati durata (0.21.0)**: cooldown e intervalli accettano secondi interi oppure durate brevi con unità: `s` secondi, `m` minuti, `h` ore, `d` giorni (es. `30s`, `15m`, `2h`, `1d`, `7d`, `1h30m`, `2m30s`); valgono per `/utils kit cooldown`, `/utils broadcast interval`, `/utils economy interval` e per i campi `cooldownSeconds`/`intervalSeconds` dei file kit e broadcast.
- **ShortCommands (0.22.0)**: modulo `shortcommands` (nome **ShortCommands**, attivo di default, `/utils module disable shortcommands`) con scorciatoie admin: `/day` (1000 tick), `/night` (13000 tick), `/creative [player]`, `/survival [player]`, `/adventure [player]`, `/spectator [player]`; stessi permessi degli altri comandi admin (`serverwelcome.admin` / OP 2), nessun dato salvato.
- **Spawn del server (0.23.0)**: modulo `spawn` (nome **Spawn**, attivo di default, `/utils module disable spawn`): `/utils setspawn [player]` (admin) imposta lo spawn della world sul blocco esatto dove si trova il player (o il player indicato) e lo salva in `serverwelcome-spawn.toml`; con lo spawn impostato, ogni player che entra nel server viene portato esattamente in quel blocco (spawn al join) e anche il rispawn usa lo stesso punto; disattivando il modulo comando e spawn al join si spengono senza perdere lo spawn salvato.
- **Suggerimenti permessi (0.23.0)**: `PermissionAdvisor` rileva i plugin Bukkit/Paper e le mod più usati presenti sul server (LuckPerms, EssentialsX, WorldEdit, WorldGuard, Vault, CoreProtect, GriefPrevention, CMI, PlaceholderAPI, Dynmap, FTB Chunks, FTB Ranks) e aggiunge i loro permessi ai suggerimenti Tab (cliccabili) di `/utils group perm add|remove <gruppo> <permesso>`; all'avvio i plugin/mod rilevati vengono loggati in console.
- **ClearLag (0.24.0)**: modulo `clearlag` (nome **ClearLag**, 15° modulo, attivo di default, `/utils module disable clearlag`) che ogni `intervalSeconds` (default 300 s, 5..604800 s, anche durate `30s`/`5m`/`1h`/`1d`) rimuove i drop a terra nei mondi configurati per liberare RAM; tutto personalizzabile in `serverwelcome-clearlag.toml` e da `/utils clearlag ...`: pulizia automatica on/off (`enabled`; con `off` il comando manuale `now` resta disponibile), avviso opzionale con anticipo (`warningEnabled`, `warningSeconds` 1..3600, `warningText` con `{seconds}`/`{server}` e colori `&`/`§`), messaggio di fine pulizia opzionale (`cleanupMessageEnabled`, `cleanupMessageText` con `{count}`/`{server}`), età minima dei drop (`minAgeSeconds`), oggetti esclusi (`excludedItems`: ID, `#tag`, wildcard `*`) e mondi (`worlds`: `["*"]` = tutti o elenco di dimensioni). I messaggi vengono inviati solo ai player nei mondi puliti.
- **Aggiornamento automatico (0.25.0)**: `/utils update [check]` (admin) controlla l'ultima release GitHub, scarica l'asset adatto al loader (`-neoforge`, `-fabric` o `-fabric-loader0.19.2`), verifica dimensione, SHA-256 e metadati del jar e lo installa in `mods/`; poi **basta riavviare il server**. Su Linux il jar viene sostituito subito; su Windows, dove il jar in esecuzione è bloccato, uno script di supporto lo sostituisce automaticamente all'arresto del processo. `update check` fa solo il controllo. Dalla 0.27.0, al primo accesso di un admin in ogni avvio, un controllo automatico asincrono avvisa solo gli admin (in inglese) se esiste una nuova release. La 0.24.0 non contiene il comando: per passare alla 0.25.0 va installato una volta il jar manualmente, poi si usa `/utils update`.
- **Login (0.25.1)**: modulo `login` (nome **Login**, 16° modulo, attivo di default, `/utils module disable login`) per server offline-mode: al join il player non autenticato viene bloccato lato server (non può muoversi, interagire, raccogliere oggetti, scrivere in chat o usare comandi diversi da `/login`, `/register`, `/premium`) finché non esegue `/register <password> <conferma>` (primo accesso) o `/login <password>`; password salvate solo come hash PBKDF2-HMAC-SHA256 (210.000 iterazioni) con salt casuale in `serverwelcome-login-accounts.toml`. Timer di autenticazione (`loginTimeoutSeconds`, default 120 s), tentativi massimi (5) e blocco (60 s) configurabili in `serverwelcome-login.toml` e da `/utils login timeout|lockout <durata>`; `/utils login settings|status|reset|unpremium <player>` per gli admin (reset password, rimozione premium). Con `/premium confirm` (dopo il login) l'account viene marcato premium: al successivo accesso la mod forza l'handshake Mojang per quell'username e, se la sessione è valida, riconosce il player senza password mantenendo l'UUID offline e i dati; un client cracked con username premium viene rifiutato (`Invalid session`). `/changepassword <vecchia> <nuova>` per cambiare password. Il modulo è attivo di default dopo l'aggiornamento: i player devono registrarsi al primo accesso (l'owner può disattivarlo).
- **Login: blocco movimento e spawn di login (0.27.0)**: durante login/registrazione il player è bloccato realmente lato server (nessun movimento, rotazione libera) e, se configurato con `/utils login spawn set [player]` (`clear` per togliere), viene portato allo **spawn di login** e riportato subito dopo login/registrazione all'ultima posizione nel mondo (posizione del join dopo l'eventuale spawn del server). La posizione di ritorno è salvata nel playerdata: sopravvive a logout non autenticato, arresto del server, autosave e crash; `/utils login spawn` mostra lo stato e `/utils login` include lo spawn di login.
- **Kit e negozio (0.27.0)**: `/kit` apre direttamente il negozio sulla scheda Kit (stesso gate di `/serverkits`, che resta con `shop|list|claim|buy`); le schede del negozio (Kit, Case, TPA) usano teste personalizzate del catalogo Custom Heads (`chest`, `heart`, `star`) al posto dei pannelli di vetro, con fallback alle teste predefinite e all'icona della categoria.
- **Avviso aggiornamenti agli admin (0.27.0)**: al primo accesso di un admin in ogni avvio del server, un controllo GitHub asincrono (una sola volta) avvisa **solo gli admin** se esiste una release più nuova, con messaggio **sempre in inglese** (`New Server Utils version available: ... Use /utils update to install it, then restart the server.`); nessun messaggio se la versione è già aggiornata o il controllo fallisce.
- **Permessi comandi admin (0.27.0)**: risolto il chiamante durante l'invio dell'albero comandi al join: un admin senza OP (solo gruppo interno `admin`) vede e usa subito tutti i sottocomandi `/utils ...`, non solo `/utils info` e `/utils help`.
- **Kit personalizzabili (0.28.0)**: dopo la creazione (che resta invariata: `/utils kit create <id> [nome...]` salva l'inventario) l'admin può cambiare **nome** (`/utils kit displayname <id> <nome...>`), **descrizione** (`/utils kit description <id> <testo...>`, max 256 caratteri, colori legacy `&`/`§`, `\n` per andare a capo; `clear` per rimuoverla) e **icona** del kit nel menu/negozio (`/utils kit icon <id>` usa l'oggetto nella mano principale dell'admin, solo player, preservandone componenti e NBT; `clear` per tornare al primo oggetto del kit). Nel negozio l'icona personalizzata sostituisce il primo oggetto del kit, il nome è il titolo e la descrizione compare in cima alla lore (grigia, non corsiva, con riga vuota di separazione). I campi `description` e `icon` sono opzionali in `serverwelcome-kits.toml`; i file esistenti restano validi senza migrazione e gli altri comandi kit preservano descrizione e icona.
- **Riscatto automatico al primo join (0.28.0)**: per ogni kit l'admin può scegliere con `/utils kit firstjoin <id> on|off` (campo `firstJoin = true|false` in `serverwelcome-kits.toml`, default `false`) se il kit va riscattato automaticamente al primo join di un player. Al primo ingresso la mod riscatta una sola volta i kit scelti (oggetti aggiunti all'inventario, kit `permanent` marcati come sbloccati, suono di riscatto e messaggio IT/EN) e applica lo stesso cooldown del kit: il player non può riprenderlo finché il cooldown non è scaduto, poi può riscattarlo/acquistarlo normalmente dal negozio. I player già inizializzati non ricevono riscatti retroattivi (flag `serverwelcome:kit_first_join` in `PlayerPersisted`); nel negozio i kit interessati mostrano la riga `Riscatto automatico al primo join` e `/utils kit list` il tag `[riscatto automatico al primo join]`.
- **Custom Heads (0.26.0)**: modulo `customheads` (nome **Custom Heads**, 17° modulo, attivo di default, `/utils module disable customheads`) con menu `/customheads [categoria]` (GUI a cassa vanilla 9x6, nessuna mod client): schede delle categorie in alto, teste con texture personalizzate centrate (28 per pagina, frecce pagina e libro info), click su una testa per ricevere il `minecraft:player_head` con profilo `textures` (nessun nuovo blocco/oggetto; la testa piazzata conserva texture e nome). Accesso con permesso `serverwelcome.customheads.use` (gruppo interno, OP level 2 o PermissionAPI/LuckPerms). Catalogo in `serverwelcome-customheads.toml` (`[[categories]]` con `id`/`name`/`icon`, `[[heads]]` con `id`/`name`/`category`/`texture`; dalla 0.26.1 alla prima creazione contiene 5 categorie e **28 teste predefinite con texture abbinata al nome**: Lanterna, Vaso di fiori, Falò, Candela, Lampada / Baule, Botte, Libro, Orologio, Chiave / Gatto, Cane, Panda, Ape, Pinguino / Mela, Torta, Ciambella, Gelato, Carota, Anguria, Pizza, Biscotto / Stella, Cuore, Diamante, Corona, Faccina felice; `catalogVersion = 2`, i file 0.26.0 con le sole categorie predefinite e `heads = []` ricevono il catalogo al primo avvio); texture accettate come Base64 `textures`, URL immagine o hash Mojang (normalizzate in Base64 canonico). Gestione da comando senza toccare il codice: `/utils heads list|info|add|remove|rename|settexture|setcategory|give|reload` e `/utils heads category list|add|rename|seticon|remove|move`; `/utils reload` ricarica anche il catalogo; file malformato → catalogo precedente mantenuto con avviso.
- **Sicurezza**: tutte le funzioni admin sotto `/utils` con permessi rivalutati lato server sul chiamante reale (`serverwelcome.admin` / OP level 2), config e dati solo lato server, nessun payload di rete non-optional.

La guida completa a configurazione e comandi è in [`docs/CONFIGURAZIONE.md`](docs/CONFIGURAZIONE.md); l'architettura in [`docs/ARCHITETTURA_TECNICA.md`](docs/ARCHITETTURA_TECNICA.md).

## Struttura del repository

| Percorso | Contenuto |
|---|---|
| `src/`, `build.gradle`, `settings.gradle`, `gradle/`, `gradlew`, `gradlew.bat` | progetto **NeoForge 21.11.42** (radice) — dettagli in [`docs/NEOFORGE.md`](docs/NEOFORGE.md) |
| `fabric/` | progetto **Fabric** (stessa versione 0.28.0, storia git preservata) — dettagli in [`fabric/README.md`](fabric/README.md) |
| `docs/` | documentazione di progetto: [`README.md`](docs/README.md) (indice e stato), [`CONFIGURAZIONE.md`](docs/CONFIGURAZIONE.md), [`ARCHITETTURA_TECNICA.md`](docs/ARCHITETTURA_TECNICA.md), [`VERIFICHE_TECNICHE.md`](docs/VERIFICHE_TECNICHE.md), [`RISCHI_E_TEST.md`](docs/RISCHI_E_TEST.md), [`PIANO_E_PIPELINE.md`](docs/PIANO_E_PIPELINE.md), [`PORTING_FABRIC.md`](docs/PORTING_FABRIC.md), [`NEOFORGE.md`](docs/NEOFORGE.md) |
| `website/` | sito statico di documentazione (HTML/CSS/JS, nessuna build) |
| `.github/workflows/build.yml` | CI: build Gradle di NeoForge e Fabric su ogni push/PR |
| `CHANGELOG.md` | changelog NeoForge (stessa numerazione di versione del progetto Fabric) |

## Download e build

Le release con i jar precompilati sono nella pagina **Releases** di GitHub: `serverutils-0.28.0-neoforge.jar` (605.820 byte), `serverutils-0.28.0-fabric.jar` (1.017.594 byte, Fabric Loader ≥ 0.20.1) e `serverutils-0.28.0-fabric-loader0.19.2.jar` (1.017.592 byte, variante per Fabric Loader 0.19.2, avviata a runtime con server Fabric Loader 0.19.2); il jar va in `mods/` sul server; **non** sul client. Dalla 0.25.0 in poi gli aggiornamenti si possono installare da `/utils update` (seguito da un riavvio del server).

Compilazione dal sorgente:

```powershell
# NeoForge (radice) — richiede JDK 21
.\gradlew.bat build
# -> build/libs/serverutils-0.28.0.jar

# Fabric — Gradle gira con JDK 25, toolchain di compilazione Java 21
cd fabric
.\gradlew.bat build
# -> fabric/build/libs/serverutils-0.28.0.jar (Fabric Loader >= 0.20.1)

# Variante Fabric Loader 0.19.2
.\gradlew.bat build -Ploader_version=0.19.2 -Ploader_version_min=0.19.2 -Partifact_suffix=-fabric-loader0.19.2
# -> fabric/build/libs/serverutils-fabric-loader0.19.2-0.28.0.jar
```

Ambienti di sviluppo: `.\gradlew.bat runServer` / `runClient` per NeoForge; `.\gradlew.bat runServer` / `runClient` dentro `fabric/` per Fabric (stessi file di config e formato dati compatibili tra i due loader).

## Requisiti

- Minecraft **1.21.11**, **Java 21**
- **NeoForge 21.11.42** (allineato ad ArcLight 1.21.11) oppure **Fabric Loader ≥ 0.20.1** + **Fabric API 0.141.7+1.21.11**
- Nessuna installazione lato client: la mod è `dist = DEDICATED_SERVER` / `environment = "server"`.

## Sviluppo

- Branch principale: `main`; ogni funzionalità su branch `feat/...`/`chore/...` con commit in stile Conventional Commits e merge fast-forward su `main`.
- La CI GitHub Actions compila entrambi i progetti a ogni push; i jar sono allegati alle Release.
- Documentazione di progetto e stato delle versioni: [`docs/README.md`](docs/README.md).
