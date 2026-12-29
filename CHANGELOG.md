# Changelog — Server Utils (Fabric)

Mod Fabric server-only per Minecraft 1.21.11 (Fabric Loader 0.20.1, Fabric API 0.141.7+1.21.11, Java 21).
Versione in `gradle.properties` (`mod_version`); artefatto in `build/libs/serverutils-<version>.jar`.
Port della versione NeoForge (`../server-welcome-mod/`): stesso mod id `serverwelcome`, stessa versione, stessi comandi/messaggi/config/GUI/suoni/dati.

## [0.15.0] — 2026-12-29 — Port Fabric 1.21.11 di Server Utils 0.15.0

### Aggiunto
- **Progetto Fabric** `server-welcome-fabric/`: Gradle wrapper 9.9.4, Loom `net.fabricmc.fabric-loom-remap` 1.19.7, Minecraft 1.21.11, mappings `loom.officialMojangMappings()`, Fabric Loader 0.20.1, Fabric API 0.141.7+1.21.11, Java 21 (`options.release = 21`); `fabric.mod.json` (`id serverwelcome`, `version ${version}`, `environment: "server"`, entrypoint `main` `com.serverwelcome.ServerWelcomeMod`, mixin `serverwelcome.mixins.json`); `include` di NightConfig `core/toml 3.8.3` e `me.lucko:fabric-permissions-api:0.6.1` (con `exclude group: 'net.fabricmc.fabric-api'`).
- **Entrypoint** `ServerWelcomeMod implements ModInitializer`: `InternalGroups.register()` (registrazione forzata della Data Attachment prima del caricamento playerdata), `ConfigManager.initialize()`, `PermissionNodes.logAvailable()`; listener Fabric: `ServerLifecycleEvents.SERVER_STARTING/STARTED/STOPPED`, `CommandRegistrationCallback`, `ServerPlayConnectionEvents.JOIN/DISCONNECT`, `ServerTickEvents.END_SERVER_TICK`, `ServerLivingEntityEvents.AFTER_DEATH` (economia), `ServerLivingEntityEvents.ALLOW_DAMAGE` (god + caduta con `/fly`), `InteractionManager.register()`.
- **Shim di portabilità**:
  - `config/TomlConfigSpec`: spec TOML su NightConfig con la stessa API di `ModConfigSpec` (Builder `comment/push/pop/define/defineInRange/defineInList/defineListAllowEmpty/build(fileName)`, `BooleanValue/IntValue/DoubleValue`, `get/set`, `load/reloadFromDisk/save/isLoaded`, rendering con commenti/sezioni); `ConfigManager` carica all'avvio, controlla mtime/dimensione di `serverwelcome-common.toml` ogni 20 tick per l'hot reload (stessi effetti del reload FML) e `/utils reload` rilegge anche il common.
  - `compat/ServerContext`: server corrente, `configDir()`, `modVersion()`, `fabricLoaderVersion()`.
  - `perms/PermissionNode<T>` locale (stessi nodi `serverwelcome.*` e 20 `serverutils.*`); `PermissionManager` usa `me.lucko.fabric.api.permissions.v0.Permissions.check(player, node)` (LuckPerms; senza provider → false).
  - **Data Attachment** `InternalGroups.PERSISTED` (`serverwelcome:persisted`, `CompoundTag`, persistente, `copyOnDeath`): stesso contenuto di `PlayerPersisted` sotto `fabric:attachments.serverwelcome:persisted`; lettura offline del playtime dallo stesso path.
  - **Mixin prefisso `events`**: `PlayerDisplayNameMixin` (`Player.getDisplayName` RETURN), `ServerPlayerTabListMixin` (`ServerPlayer.getTabListDisplayName` RETURN), `ServerGamePacketListenerImplChatMixin` (`@ModifyVariable` HEAD argsOnly su `broadcastChatMessage(PlayerChatMessage)` → `withUnsignedContent`); refresh tab list con `ClientboundPlayerInfoUpdatePacket(Action.UPDATE_DISPLAY_NAME, player)`.
  - **Adattamenti API**: `Lang` → `clientInformation().language()`; `InvseeMenu` → `owner.isEquippableInSlot(stack, slot)`; `InteractionManager` → `UseBlockCallback`, `UseEntityCallback`, `PlayerBlockBreakEvents.BEFORE`, `AttackEntityCallback`; `ServerWelcomeCommands` → callback Fabric e `ServerContext`; `/fly` → `abilities.mayfly/flying` + `onUpdateAbilities()` + `ensureFlyAbilities` + annullamento `DamageTypeTags.IS_FALL`; `/god` → `ALLOW_DAMAGE`.
- **Parità di gioco con NeoForge 0.15.0**: tutti i moduli (welcome, prefix, perms, interaction, economy, kits, teleportation con homes/warps/tpa, player), `/utils` e alias, comandi giocatore, config `[player]` e 5 file in `config/`, messaggi IT/EN, GUI, suoni, dialog, dati player.
- **Documentazione**: `server-welcome-fabric/README.md`, aggiornati `../README.md`, `../PORTING_FABRIC.md`, `../PIANO_E_PIPELINE.md` (Fase 19), `../ARCHITETTURA_TECNICA.md` (§20), `../CONFIGURAZIONE.md`, `../VERIFICHE_TECNICHE.md` (§25), `../RISCHI_E_TEST.md`.

### Corretto
- **Data Attachment scartato al relog**: Fabric loggava `Skipping invalid attachments: Found unknown attachment type serverwelcome:persisted` e azzerava i dati (gruppo riassegnato a `member`) perché l'allegato veniva registrato solo al primo accesso, dopo il caricamento del playerdata. Aggiunto `InternalGroups.register()` in testa a `onInitialize()`; verificato che saldo, playtime, gruppo, gruppi aggiuntivi e slot case sopravvivono a relog/restart senza warning.
- **Conflitto nome `Permissions`** (vanilla vs fabric-permissions-api) → chiamata qualificata; `ItemStack#canEquip` assente su Fabric → `isEquippableInSlot`.

### Test (server Fabric 0.15.0 + client Fabric reale, `debug=true` durante i test poi `debug=false`)
- Build `BUILD SUCCESSFUL`: `build/libs/serverutils-0.15.0.jar` (740.325 byte; 61 sorgenti; 3 jar-in-jar); avvio 44 mod, 11/11 moduli, 3 gruppi, 1 warp, 24 PermissionNode, 4 kit, 5 file config generati; `/utils info` → `Server Utils v0.15.0 — mod server-side per Minecraft 1.21.11 (Fabric 0.20.1)`, `player=on (12/12 comandi)`.
- Join: pipeline 20 tick, gruppo `member` al primo ingresso, prefisso `[Admin] [VIP]`, dialog di benvenuto al primo ingresso.
- Prefisso: `scoreboard` (team `sw_<uuid>`, chat `<[Admin] [VIP] Dev>`); `events` (nessun team, chat `<[Admin] [VIP] Dev> ...` via mixin display name, tab list `[Admin] [VIP] Dev` via mixin tab list, `applyToChat=true` + `applyToDisplayName=false` → `<Dev> [Admin] [VIP] ...`, `/utils prefix set/clear` con refresh immediato della tab list, ritorno a `scoreboard` con team ripristinato).
- Permessi: `deop Dev` + gruppo `member` → `/feed`, `/fly`, `/ping` unknown; `/utils reload`, `/utils group list` rifiutati; `/utils info`, `/balance` ok; log `Permesso serverwelcome.admin per Dev: PermissionAPI -> false`; ripristinati `admin` + `vip` + OP 4.
- Economia/shop/kit: +$10 playtime ogni 104 s, +$2 kill maiale con notifica, `shop buy homes_slot` -$50 (`homes:bonus 1`); kit: `list`, `claim starter` (6 oggetti), `buy boom` ×2 (-$10), GUI shop con click reale (offerta non acquistabile → messaggio saldo insufficiente).
- Case/warp/TPA: `/sethome`, `/home` (3 s + teletrasporto), `/homes`, `/delhome`, `/warp cappella` (3 s + teletrasporto), `/warps`; `/tpa Notch` e `/tpaccept` senza richieste → messaggi corretti.
- Player Management: feed/heal/heal con effetti; fly (`mayfly: 1b`, doppio salto `flying: 1b` Y 73→81.9, off `mayfly: 0b`, Nether↔Overworld con `mayfly: 1b`, caduta y=95 senza danno); god (`/damage` generic/fall/explosion/magic/out_of_world e `/kill` bloccati, caduta y=95 senza danno, off → 20→17); hat (indossato/rimosso/scambio/stick); repair e `repair all` (4 oggetti); ping 0 ms; playtime; GUI invsee (sola lettura), enderchest, workbench, trash; click mouse in GUI verificato; suoni (`Suono: ...` con `debug=true`).
- Persistenza: `data get entity Dev fabric:attachments` → `{"serverwelcome:persisted": {...}}`; playerdata `fabric:attachments` + `serverwelcome:persisted`; dopo restart/relog saldo 482, `homes:bonus 1`, playtime 550→560, gruppo `admin`, `vip`, nessun warning; dati mantenuti dopo morte/respawn (`copyOnDeath`).
- Hot reload: modifica `debug`/`mode`/`applyTo*` in `serverwelcome-common.toml` rilevata entro 3 s; `/utils reload` ok.
- Stato finale: `debug=false`, 11/11 moduli, 5 file config NeoForge copiati e riletti invariati, Dev `[Admin] [VIP]` OP 4 Creativa, posizione base, inventario vuoto, vita/fame 20, difficulty Easy, fly/god spenti; nessun ERROR/Exception della mod.

### Da provare
- Restrizioni interazione live su Fabric (barili, letti, item frame, rottura/attacco): callback portati e compilati, test rimandato all'utente.
- TPA completo con due giocatori reali, comandi con argomento su un altro giocatore reale, `/invsee` con `invseeEditable=true` e su altri giocatori, LuckPerms installato (verificato solo il ramo senza provider).
- Resa audio dei suoni, crafting completo nella crafting table virtuale, spegnimento fuoco di `/heal`.
