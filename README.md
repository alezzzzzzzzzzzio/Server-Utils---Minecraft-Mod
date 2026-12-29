# Server Utils — mod NeoForge server-side per ArcLight 1.21.11

Progetto Gradle (ModDevGradle) per la mod **Server Utils** (mod id interno `serverwelcome`), versione **0.9.0** (release candidata, vedi `CHANGELOG.md`).
La documentazione di progetto è nella cartella superiore: `../README.md`, `../ARCHITETTURA_TECNICA.md`, `../CONFIGURAZIONE.md`, `../PIANO_E_PIPELINE.md`, `../RISCHI_E_TEST.md`, `../VERIFICHE_TECNICHE.md`.

## Ambiente

- Java 21 (toolchain Gradle)
- Gradle wrapper 9.2.1, ModDevGradle 2.0.152
- Minecraft 1.21.11
- NeoForge 21.11.42 (pin allineato ad ArcLight 1.21.11, branch `GroupOfSoldiers`)
- Parchment 1.21.11 / 2025.12.20

## Comandi

```powershell
.\gradlew.bat build        # compila e crea build/libs/serverutils-<version>.jar
.\gradlew.bat runServer    # server di sviluppo NeoForge in run/ (richiede run/eula.txt)
.\gradlew.bat runClient    # client di sviluppo in run-client/, si connette da solo a 127.0.0.1:25565
```

- `runServer` usa la cartella `run/` (`eula.txt`, `server.properties` con porta `25565`, `online-mode=false`, `enable-rcon=true`, `rcon.port=25576`). I config generati sono in `run/config/serverwelcome-common.toml`, `run/config/serverwelcome-groups.toml` e `run/config/serverwelcome-kits.toml`.
- `runClient` usa la cartella separata `run-client/` (così client e server possono restare aperti insieme) e passa `--quickPlayMultiplayer 127.0.0.1:25565`: all'avvio si connette direttamente al server dev locale. Se il server non è attivo il client resta aperto e si può tornare al menu.
- La mod è solo server-side: il client dev non la carica (`@Mod(dist = DEDICATED_SERVER)`), non registra nulla lato client e non registra payload di rete non-optional.
- Comando principale **`/utils`** (alias `/serverutils` e legacy `/serverwelcome`), prefisso messaggi `[Server Utils]`; versione 0.9.0. `help` e `info` sono pubblici: `/utils info` mostra nome, versione (letta da FML), versione NeoForge, stato di caricamento (mod/config/kit) e stato delle funzioni; `/utils help` elenca i comandi pubblici e, per gli admin, anche quelli admin.
- Comandi admin (console/RCON o player OP / con `serverwelcome.admin`): `reload`, `welcome <player>`, `group get/set/displayname`, `prefix set/clear`, `interaction list` e `interaction block|entity add|remove <valore>`, `economy ...`, `kit ...`. In chat usare `&` per i colori (es. `/utils prefix set Dev &6[Capo] &f` o `/utils group displayname member &6Membro`); nei file di configurazione funziona anche `§`.
- Restrizioni interazione: barili, letti (`#minecraft:beds`), item frame/glow item frame sono bloccati in survival (cancel + `InteractionResult.FAIL`, messaggio in action bar). I blocchi/entità bloccati si modificano da comando (`/utils interaction block add minecraft:chest`, `... remove #minecraft:beds`, `... entity add minecraft:armor_stand`, `... list`) oppure in `run/config/serverwelcome-common.toml` (`[interaction]`). Il bypass richiede `serverwelcome.bypass.interaction` (gruppo `vip`) o OP; per usare i comandi senza bypassare le restrizioni usare un gruppo con solo `serverwelcome.admin`.
- **Economia (0.7.0)**: `/balance` (alias `/bal`, `/money`) mostra il proprio saldo; `/balance <player>` e `/utils economy list|interval <s>|playreward <x>|mobreward <x>|playerreward <x>|give|take|set <player> <importo>` sono i comandi admin. I soldi si guadagnano ogni `playtimeRewardIntervalSeconds` secondi di gioco (`playtimeRewardAmount`) e per kill: qualsiasi mob (`mobKillReward`, vanilla e moddati), player (`playerKillReward`, più alta). Quando un player guadagna riceve un messaggio privato solo suo con importo e saldo (`economy.notifyEarnings`, default `true`). Config in `[economy]` di `run/config/serverwelcome-common.toml`; saldo in `serverwelcome:balance` (`PlayerPersisted`).
- **Kit (0.8.0)**: comandi pubblici `/serverkits` (`shop` = negozio GUI, `list`, `claim <kit>`, `buy <kit>`) — `/kit` non è usato per evitare conflitti con altri mod. Admin (sotto `/utils kit ...`): `create <id> [nome...]` (salva l'inventario di chi esegue), `replace`, `delete`, `displayname`, `set <id> free|permanent <prezzo>|single <prezzo>`, `list`, `give <player> <id>`. Tipi: `free` (sempre), `permanent` (si paga una volta, sblocco salvato, riscattabile sempre), `single` (si paga ogni volta). Il negozio GUI (cassa 9x6) mostra i kit con icona/prezzo/stato e il saldo; click = riscatto/acquisto con l'economia. File `run/config/serverwelcome-kits.toml` (oggetti in SNBT).
- **Lingua dei testi**: i testi mostrati ai player sono in inglese se il client è impostato in inglese (`en`, `en_us`, ...), altrimenti in italiano: dialog (`titleEnglish`, `bodyEnglish`, `buttonEnglish`), messaggio restrizioni (`messageEnglish`), `/balance`, kit e risposte dei comandi. Console e log del server restano in italiano.
- **Permessi**: `help` e `info` sono pubblici; tutti gli altri sottocomandi `/utils ...` richiedono `serverwelcome.admin` sul proprio nodo (o OP level 2; console/command block dal permesso del command source); i gruppi predefiniti `member`/`vip` non ce l'hanno. In chat i sottocomandi admin sono disponibili solo per chi è autorizzato (non compaiono nel command tree degli altri).

## Convenzioni Git

- Branch principale: `main`; per le fasi usare branch `feat/fase-N-...` e unire su `main` a fase verificata.
- Commit in stile Conventional Commits: `feat:`, `fix:`, `docs:`, `test:`, `chore:` (es. `feat(perms): assegnazione gruppo default al join`).

## Stato

- Fase 0 completata: scheletro del progetto, entry point `@Mod(value = "serverwelcome", dist = Dist.DEDICATED_SERVER)`, build funzionante.
- Fase 1 completata: config (`ServerWelcomeConfig`, `GroupsConfig`, `ConfigManager`), `/utils reload` + scheletro sottocomandi (`ServerWelcomeCommands`), join con task ritardato (`JoinScheduler`, `JoinPipeline`).
- Fase 2 completata: gruppi interni e permessi (`InternalGroups`, `PermissionManager`, `PermissionNodes`), assegnazione del gruppo al join (`serverwelcome:group`, `serverwelcome:initialized`), comandi `group get/set`, controllo admin gruppo interno → OP level 2 → `PermissionAPI`.
- Fase 3 completata: prefisso (`prefix/PrefixManager`, `prefix/TextParser`) in modalità `scoreboard` o `events`, placeholder `{player}`/`{rank}`, colori legacy `§`/`&`, override per player (`/utils prefix set/clear`), refresh su join, comandi, reload e hot reload.
- Fase 4 completata: dialog di benvenuto (`dialog/WelcomeDialog`: `NoticeDialog`, flag `serverwelcome:welcomed`, fallback chat, comando `/utils welcome`), comando `/utils group displayname <group> <nome...>` per cambiare la parola del prefisso standard (scrive `serverwelcome-groups.toml` e riapplica il prefisso).
- Fase 5 completata: restrizioni interazione (`interaction/InteractionManager`, `interaction/InteractionRules`) per barili/letti/item frame configurabili, con comandi `/utils interaction list`, `block add|remove`, `entity add|remove` (salvataggio in `serverwelcome-common.toml`).
- Fase 6 completata: localizzazione IT/EN dei testi ai player (`text/Lang`, `text/Messages`, chiavi `...English` in config), audit sicurezza comandi (tutto sotto `canAdmin`), guardie/gestione errori nei listener, `CHANGELOG.md`.
- Estensione 0.7.0: economia (`economy/EconomyManager`): `/balance`, guadagno per tempo giocato e per kill di mob/player, comandi `/utils economy ...` per configurare intervallo e importi e gestire i saldi.
- Estensione 0.8.0: kit system (`kit/KitManager`, `kit/KitShopMenu`, `kit/Kit`, `kit/KitType`, `config/KitsConfig`, `command/KitCommands`): creazione kit da inventario, riscatto da comando `/serverkits`, negozio GUI con kit gratuiti, sblocco permanente e acquisto singolo.
- Versione 0.9.0: rebranding **Server Utils** (display name, prefisso `[Server Utils]`, artefatto `serverutils-<version>.jar`), comando `/utils` (alias `/serverutils`, `/serverwelcome`), `/utils info` e `/utils help` pubblici; `canAdmin` richiesto su ogni singolo sottocomando admin.
- Le fasi successive sono in `../PIANO_E_PIPELINE.md`.
