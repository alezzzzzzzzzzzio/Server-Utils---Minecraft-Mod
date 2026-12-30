# Server Utils — mod Fabric server-side per Minecraft 1.21.11

Progetto Gradle (Fabric Loom) per la mod **Server Utils** (mod id interno `serverwelcome`), versione **0.24.0** — port della versione NeoForge 0.24.0 (progetto nella radice del repository, `../`), con lo stesso comportamento di gioco (stessi comandi, permessi, messaggi IT/EN, config, GUI, suoni, dialog, economia, kit con cooldown, teleportazione, negozio, Player Management, messaggi automatici con intervallo/suono per broadcast, modulo spawn, suggerimenti permessi da plugin/mod rilevati, modulo ClearLag).
La documentazione di progetto è nella cartella `docs/` del repository: `../docs/README.md`, `../docs/PORTING_FABRIC.md` (piano, mappa API ed esito del port), `../docs/ARCHITETTURA_TECNICA.md` (§27), `../docs/CONFIGURAZIONE.md`, `../docs/PIANO_E_PIPELINE.md` (Fase 30), `../docs/RISCHI_E_TEST.md`, `../docs/VERIFICHE_TECNICHE.md` (§36).

## Ambiente

- Java 21 (toolchain/`options.release` del compilato)
- Gradle wrapper 9.9.4 — **Loom 1.19.7 richiede Gradle ≥ 9.8 e JVM 25 per eseguire Gradle** (es. `JAVA_HOME` su `jdk-25.0.4.101-hotspot`)
- Fabric Loom `net.fabricmc.fabric-loom-remap` 1.19.7, mappings `loom.officialMojangMappings()`
- Minecraft 1.21.11
- Fabric Loader 0.20.1 (dipendenza `fabricloader >=0.20.1`, `minecraft ~1.21.11`, `java >=21`, `fabric-api *`)
- Variante compatibile con **Fabric Loader 0.19.2** (dipendenza `fabricloader >=0.19.2`): si compila con `-Ploader_version=0.19.2 -Ploader_version_min=0.19.2 -Partifact_suffix=-fabric-loader0.19.2` (vedi sotto); testata con Loader 0.19.2 e Fabric API 0.141.7+1.21.11
- Fabric API 0.141.7+1.21.11
- Librerie incluse nel jar (jar-in-jar): NightConfig `core`/`toml` 3.8.3, `me.lucko:fabric-permissions-api:0.6.1` (LuckPerms; 0.7.x richiede Java 25)

## Comandi

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot"
.\gradlew.bat build        # compila e crea build/libs/serverutils-<version>.jar (Loader >=0.20.1)
.\gradlew.bat build -Ploader_version=0.19.2 -Ploader_version_min=0.19.2 -Partifact_suffix=-fabric-loader0.19.2
                           # variante Fabric Loader 0.19.2: build/libs/serverutils-fabric-loader0.19.2-<version>.jar
.\gradlew.bat runServer    # server di sviluppo Fabric in run/ (richiede run/eula.txt)
.\gradlew.bat runClient    # client di sviluppo in run-client/, si connette da solo a 127.0.0.1:25565 come Dev
```

- **Variante Fabric Loader 0.19.2**: `loader_version` in `gradle.properties` è la versione del Loader usata per compilare/eseguire (default `0.20.1`), `loader_version_min` è il requisito minimo scritto in `fabric.mod.json` (`fabricloader >=<loader_version_min>`); `artifact_suffix` aggiunge un suffisso al nome dell'artefatto. La variante 0.19.2 è stata testata con server + client reali su Fabric Loader 0.19.2 (Fabric API 0.141.7+1.21.11) nella 0.22.1 (`/utils info` → `Fabric 0.19.2`, 13/13 moduli, comandi e mixin funzionanti); nella 0.24.0 è stata ricompilata con lo stesso codice (`fabricloader >=0.19.2`, 15/15 moduli) ma non ritestata a runtime. Il jar standard resta per Loader ≥ 0.20.1.

- `runServer` usa la cartella `run/` (`eula.txt`, `server.properties` con porta `25565`, `online-mode=false`, `enable-rcon=true`, `rcon.port=25576`). I config generati sono in `run/config/serverwelcome-common.toml`, `run/config/serverwelcome-groups.toml`, `run/config/serverwelcome-kits.toml`, `run/config/serverwelcome-modules.toml`, `run/config/serverwelcome-warps.toml`, `run/config/serverwelcome-broadcasts.toml`, `run/config/serverwelcome-spawn.toml` e `run/config/serverwelcome-clearlag.toml` (stessi file e chiavi di NeoForge).
- `runClient` usa la cartella separata `run-client/` e passa `--username Dev --quickPlayMultiplayer 127.0.0.1:25565`.
- La mod è solo server-side: `fabric.mod.json` (`"environment": "server"`, entrypoint `main` `com.serverwelcome.ServerWelcomeMod`, mixin `serverwelcome.mixins.json`), nessuna registrazione lato client e nessun payload di rete: un client Fabric senza questa mod può connettersi.
- **Dipendenze runtime**: Fabric Loader ≥ 0.20.1, Fabric API per 1.21.11, Java 21. NightConfig e `fabric-permissions-api` sono già dentro il jar.

## Funzionalità (parità con NeoForge 0.24.0)

- **Comando principale `/utils`** (alias `/serverutils`, `/serverwelcome`), prefisso messaggi `[Server Utils]`; `help` e `info` pubblici (`/utils info` mostra `Fabric <loader>`); comandi admin sotto `serverwelcome.admin` (gruppo interno → OP level 2 → LuckPerms via fabric-permissions-api).
- **Moduli** (15, in `serverwelcome-modules.toml`, tutti attivi): `welcome`, `prefix`, `perms`, `interaction`, `economy`, `kits`, `teleportation` (`homes`, `warps`, `tpa`), `player`, `broadcast`, `shortcommands`, `spawn`, `clearlag`; `/utils module list|enable|disable`, `/utils player enable|disable`.
- **Benvenuto**: dialog vanilla al primo join (`firstJoinOnly`), fallback chat, `/utils welcome <player>`.
- **Prefisso**: `scoreboard` (team `sw_<uuid>`, predefinito: tab list, nametag, chat) o `events` (mixin su `Player.getDisplayName`, `ServerPlayer.getTabListDisplayName`, `ServerGamePacketListenerImpl.broadcastChatMessage`: display name, tab list, corpo chat, senza nametag), `prefix.format`, `prefix.addonFormat` per i gruppi aggiuntivi, override `/utils prefix set|clear`, colori legacy `&`/`§`.
- **Gruppi/permessi**: gruppi principali e aggiuntivi in `serverwelcome-groups.toml` (default `member`, `vip`, `admin`), `/utils group list|get|create|delete|set|add|remove|type|perm|displayname`, 4 nodi `serverwelcome.*` + 20 nodi `serverutils.*` del modulo Player Management; senza LuckPerms valgono gruppi interni e OP level 2; con LuckPerms i nodi passano da `fabric-permissions-api`.
- **Restrizioni interazione**: barili, letti (`#minecraft:beds`), item frame/glow item frame bloccati in survival (Fabric API `UseBlockCallback`, `UseEntityCallback`, `PlayerBlockBreakEvents.BEFORE`, `AttackEntityCallback`), bypass `serverwelcome.bypass.interaction`, `/utils interaction ...`.
- **Economia**: `/balance [player]`, ricompensa per tempo giocato e per kill, `/utils economy ...`, saldo in `serverwelcome:balance`; `/utils economy interval <durata>` (0..604800; dalla 0.21.0 anche `30s`, `15m`, `2h`, `1d`).
- **Kit**: `/serverkits [shop|list|claim|buy]`, `/utils kit create|replace|delete|displayname|set|cooldown|list|give ...`, file `serverwelcome-kits.toml` con `cooldownSeconds` per kit (0..604800, default 0 = nessuno; dalla 0.21.0 anche stringa durata `"30s"`/`"15m"`/`"2h"`/`"1d"`/`"1h 30m"`; campo mancante = 0 nei file esistenti; valori invalidi → 0 con avviso). `/utils kit cooldown <id> <durata>` accetta secondi interi oppure `30s`, `15m`, `2h`, `1d`, `7d`, `1h30m`. Cooldown applicato dopo ogni riscatto/acquisto riuscito e salvato per player in `fabric:attachments` → `serverwelcome:persisted` → `serverwelcome:kit_cooldowns` (sopravvive a logout/restart; `give` admin non lo applica né lo imposta); `list`/lore negozio mostrano cooldown e tempo rimanente.
- **Formati durata (0.21.0)**: `s` secondi, `m` minuti, `h` ore, `d` giorni (anche composti `2m30s`, `1h30m`, `1d 12h`); numero intero = secondi; massimo 7 giorni (`7d`); valgono per `/utils kit cooldown`, `/utils broadcast interval`, `/utils economy interval` e per `cooldownSeconds`/`intervalSeconds` nei file kit e broadcast.
- **ShortCommands (0.22.0)**: modulo `shortcommands` (nome `ShortCommands`, 13° modulo, attivo di default, `/utils module disable shortcommands`) con `/day` (1000 tick), `/night` (13000 tick), `/creative [player]`, `/survival [player]`, `/adventure [player]`, `/spectator [player]` (`ServerPlayer.setGameMode`); gate modulo + `ServerWelcomeCommands.canAdmin` (identità reale, fail-closed); messaggi IT/EN `short.*`; help aggiornato.
- **Spawn del server (0.23.0)**: modulo `spawn` (nome `Spawn`, 14° modulo, attivo di default, `/utils module disable spawn`), file `serverwelcome-spawn.toml` (`active`, `world`, `x`, `y`, `z`, `yaw`, `pitch`), `/utils setspawn [player]` (admin; salva il blocco esatto del player e aggiorna lo spawn della world con `server.setRespawnData(LevelData.RespawnData.of(...))`), spawn al join con `ServerPlayConnectionEvents.JOIN` → `SpawnManager.onPlayerLoggedIn` (teletrasporto al centro del blocco dello spawn quando il modulo è attivo e `active = true`), messaggi IT/EN `spawn.*`, help `utils.help.admin.setspawn`, `/utils info` con `spawn=%s`.
- **Suggerimenti permessi (0.23.0)**: `PermissionAdvisor` rileva i plugin/mod del catalogo presenti (plugin Bukkit via reflection su `org.bukkit.Bukkit`, mod via `FabricLoader.getInstance().isModLoaded`) e accoda i loro permessi ai suggerimenti Tab di `/utils group perm add|remove <gruppo> <permesso>`; log all'avvio `Suggerimenti permessi: rilevati ...`.
- **ClearLag (0.24.0)**: modulo `clearlag` (nome `ClearLag`, 15° modulo, attivo di default, `/utils module disable clearlag`) con file `serverwelcome-clearlag.toml` (`enabled`, `intervalSeconds` 5..604800 default 300 anche durate, `warningEnabled`/`warningSeconds` 1..3600/`warningText`, `cleanupMessageEnabled`/`cleanupMessageText`, `minAgeSeconds` 0..86400, `excludedItems` ID/`#tag`/wildcard max 200, `worlds` default `["*"]`); timer a tick in `ServerTickEvents.END_SERVER_TICK` → `ClearLagManager.onServerTick` (avviso una sola volta per ciclo quando mancano ≤ `warningSeconds` secondi, pulizia automatica con filtri mondi/esclusioni/età minima, messaggio di pulizia anche con 0 drop rimossi ai player nei mondi puliti); comandi `/utils clearlag status|list|now|clear|on|off|interval <durata>|warning [on|off|delay <durata>|text <testo...>]|message [on|off|text <testo...>]|minage <durata>|exclude list|add|remove <pattern>|worlds all|add|remove <dimensione>`; con `enabled = false` (o `off`) la pulizia automatica è sospesa ma `now` resta disponibile (`/utils info` mostra `clearlag=off`); messaggi IT/EN `clearlag.*`, help `utils.help.admin.clearlag`.
- **Teleportazione e negozio**: `/sethome`, `/home`, `/delhome`, `/homes`, `/warp`, `/warps`, `/setwarp`, `/delwarp`, `/tpa`, `/tpaccept`, `/tpdeny`, `/tpcancel`, `/shop` (GUI a schede Kit/Case/TPA) e `/shop buy <offerta>`.
- **Suoni**: suoni vanilla di feedback (`[sounds] enabled/volume`), log debug `Suono: <player> -> <id>`.
- **Player Management** (modulo `player`): `/feed [player]`, `/heal [player]`, `/fly [player]`, `/god [player]`, `/enderchest [player]`, `/workbench`, `/hat`, `/ping [player]`, `/playtime [player]`, `/invsee <player>`, `/trash`, `/repair [all]`; permessi `serverutils.<comando>[.others]`; config `[player]`.
  - Su Fabric `/fly` usa `abilities.mayfly` + `abilities.flying` vanilla e annulla i danni da caduta mentre si è in volo (nessun attributo `neoforge:creative_flight`); `/god` annulla i danni via `ServerLivingEntityEvents.ALLOW_DAMAGE`.
- **Messaggi automatici** (modulo `broadcast`, `[broadcast] enabled` in `serverwelcome-common.toml`, file `serverwelcome-broadcasts.toml`, formato 0.19 con `[[broadcasts]]`): per ogni broadcast `text` (colori `&`/`§`, `{server}` = `welcome.serverName`), `intervalSeconds` (5..604800 = 7 giorni, default 300; dalla 0.21.0 anche stringa durata `"15m"`/`"1d"`/`"1h 30m"`: attesa prima di quel broadcast), `soundEnabled`/`soundId`/`soundVolume`/`soundPitch` (default `true`, `minecraft:block.note_block.pling`, 0.9, 1.4); `worlds` globale (`["*"]` = tutti i mondi o elenco di dimensioni). I file 0.16-0.18 vengono migrati automaticamente. Comandi: `/utils broadcast list | add <testo...> | set <indice> <testo...> | remove <indice> | interval <indice> <durata> (es. 30s, 5m, 1h, 1d) | worlds all|add|remove <dimensione> | send [indice] | sound <indice> [on|off|set <suono>|volume <v>|pitch <v>]`. L'invio automatico parte da `ServerTickEvents.END_SERVER_TICK`, aspetta l'intervallo del prossimo broadcast e raggiunge solo i player nei mondi scelti (senza destinatari l'indice non avanza); il suono di ogni broadcast è inviato con `ClientboundSoundPacket` al singolo destinatario e rispetta `[sounds] enabled/volume`.

## Differenze strutturali rispetto a NeoForge

| Area | NeoForge | Fabric |
|---|---|---|
| Metadati/entrypoint | `neoforge.mods.toml`, `@Mod` | `fabric.mod.json`, `ModInitializer` |
| Versione in `/utils info` | `NeoForge 21.11.42` | `Fabric 0.20.1` |
| Config | `ModConfigSpec` + FileWatcher FML | `config/TomlConfigSpec` (NightConfig) + polling mtime ogni 20 tick; stessi file/chiavi |
| Dati player | `NeoForgeData.PlayerPersisted.serverwelcome:*` | `fabric:attachments.serverwelcome:persisted.serverwelcome:*` (Data Attachment persistente `copyOnDeath`; `InternalGroups.register()` in `onInitialize()`) |
| Permessi esterni | `PermissionAPI` | `fabric-permissions-api` (`Permissions.check`) |
| Prefisso `events` | eventi `NameFormat`/`TabListNameFormat`/`ServerChatEvent` | 3 mixin + `ClientboundPlayerInfoUpdatePacket(UPDATE_DISPLAY_NAME)` |
| Restrizioni | eventi NeoForge | callback Fabric API |
| Volo | attributo `neoforge:creative_flight` | `abilities.mayfly/flying` + `ensureFlyAbilities` + annullamento `IS_FALL` |

## Convenzioni Git

- Branch principale: `main`; sviluppo del port su branch `feat/porting-fabric`, merge `--ff-only` su `main`.
- Commit in stile Conventional Commits (`feat(fabric): ...`, `fix(fabric): ...`, `docs(fabric): ...`).

## Stato

- **P0–P5 completate** (dettagli ed esito in `../docs/PORTING_FABRIC.md` e `../docs/VERIFICHE_TECNICHE.md` §25).
- Build: `build/libs/serverutils-0.24.0.jar` (859.340 byte; 74 sorgenti `.java`; 179 voci; `META-INF/jars/core-3.8.3.jar`, `toml-3.8.3.jar`, `fabric-permissions-api-0.6.1.jar`) e variante `serverutils-fabric-loader0.19.2-0.24.0.jar` (859.339 byte; 179 voci; `fabricloader >=0.19.2`).
- Verificato su server Fabric 0.24.0 + client Fabric reale: avvio, `/utils info` (`Fabric 0.20.1`, 15/15 moduli, `clearlag=on`), join/dialog, prefisso `scoreboard` ed `events` (mixin, override, refresh), gruppi/permessi (deop + `member` → comandi nascosti, `PermissionAPI -> false`), economia/shop/kit, case/warp, TPA (messaggi), suoni, hot reload e `/utils reload`, Player Management completo, persistenza `fabric:attachments` dopo restart e morte, messaggi automatici per-broadcast, cooldown kit, formati durata, **ShortCommands 0.22.0**, **modulo spawn 0.23.0** (migrazione 14/14, `/utils setspawn` in chat, spawn in `serverwelcome-spawn.toml` e `level.dat`, spawn al join dopo riavvio client, modulo off/on, `setspawn <player>` da console), **suggerimenti permessi 0.23.0** (mod di test `luckperms` + `ftbchunks`: log `rilevati 2 plugin/mod` e suggerimenti Tab `ftbchunks.*`, `luckperms.*`) e **ClearLag 0.24.0** (migrazione 15/15, log `ClearLag caricate: ...` con i default, script RCON `clearlag-tests.ps1` 88/88 PASS, avviso automatico a 3 s con testo personalizzato, pulizia automatica `rimossi 4 drop in 3 mondi`, esclusione reale `minecraft:diamond` → `rimossi 2 drop ... esclusi 1`, messaggi colorati in chat; `debug=false`).
- Da provare: restrizioni interazione live (barili/letti/item frame), TPA completo con due giocatori, LuckPerms installato, `/invsee` modificabile e su altri giocatori, eventuale variante Fabric Loader 0.19.2 a runtime (ricompilata ma non ritestata nella 0.24.0).
- Sicurezza permessi (0.18.0): `PermissionManager.callerPlayer` con Mixin `CommandSourceStackAccessor` (`@Accessor("source")` rimappato a `field_9819`); i comandi valutano i permessi sul vero chiamante, non sull'entity di `execute as`; fail-closed.
- Vedi `CHANGELOG.md` [0.24.0] (modulo ClearLag), [0.23.0] (modulo spawn e suggerimenti permessi), [0.22.0] (ShortCommands), [0.21.0] (formati durata), [0.20.0] (cooldown kit), [0.19.0] (broadcast per-voce), [0.18.0] (hardening sicurezza), [0.17.0] (suono di notifica), [0.16.0] (messaggi automatici) e [0.15.0] (port Fabric).
