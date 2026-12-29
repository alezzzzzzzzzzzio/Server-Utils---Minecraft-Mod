# Porting di Server Utils su Fabric 1.21.11 — piano, pipeline ed esito

Obiettivo: affiancare alla versione NeoForge (0.15.0, progetto `server-welcome-mod/`) una versione **Fabric 1.21.11** della stessa mod (**Server Utils**, mod id `serverwelcome`, versione `0.15.0`), **copia spiccicata** nel comportamento di gioco: stessi comandi, permessi, messaggi IT/EN, config, GUI, suoni, dialog, economia, kit, teleportazione, negozio e Player Management.

Vincoli del porting:
- non toccare il progetto NeoForge `server-welcome-mod/` (resta la versione di riferimento);
- nuovo progetto separato `server-welcome-fabric/` (stesso mod id, stessa versione, stesso artefatto `build/libs/serverutils-0.15.0.jar`);
- niente ipotesi: ogni API Fabric/vanilla usata è stata verificata sui sorgenti/bytecode della versione esatta prima di scriverla;
- procedere per fasi, compilando e testando a ogni fase (server + client reali, RCON, chat, click GUI, screenshot) come fatto per NeoForge.

**Esito: porting completato e verificato** (29/12/2026) — `server-welcome-fabric/build/libs/serverutils-0.15.0.jar` (740.325 byte con le 3 librerie jar-in-jar incluse), 61 sorgenti Java, 11/11 moduli e 12/12 comandi Player Management; dettagli in §4 e test in `VERIFICHE_TECNICHE.md` §25.

## 0. Versioni e dipendenze (verificate il 29/12/2026)

| Componente | Versione | Note |
|---|---|---|
| Minecraft | 1.21.11 | obfuscata → Loom remap |
| Fabric Loader | 0.20.1 | stabile per 1.21.11 (meta.fabricmc.net) |
| Fabric API | 0.141.7+1.21.11 | ultima release per 1.21.11 su maven.fabricmc.net |
| Fabric Loom | `net.fabricmc.fabric-loom-remap` 1.19.7 | plugin per versioni obfuscate; richiede **Gradle ≥ 9.8** e **JVM 25** per eseguire Gradle |
| Mappings | `loom.officialMojangMappings()` | stessi nomi Mojang del codice NeoForge: i sorgenti sono rimasti quasi identici |
| Java | 21 | toolchain/`options.release` del compilato; Gradle gira su JDK 25 (`jdk-25.0.4.101-hotspot`) |
| Gradle | wrapper **9.9.4** | aggiornato dal 9.2.1 previsto: Loom 1.19.7 non parte con Gradle < 9.8 |
| NightConfig | `com.electronwill.night-config:core/toml:3.8.3` | stessa libreria già usata da GroupsConfig/KitsConfig/ModulesConfig/WarpsConfig e dallo shim `TomlConfigSpec`; inclusa nel jar (jar-in-jar) |
| fabric-permissions-api | `me.lucko:fabric-permissions-api:0.6.1` | API LuckPerms per Fabric; **0.7.x è compilata per Java 25** → usata 0.6.1; `modImplementation` + `include`, esclusa la transitiva `net.fabricmc.fabric-api` (jar intermediary non rimappato da Loom) |

Differenze ammesse (non di gioco): `fabric.mod.json` + `ModInitializer` al posto di `neoforge.mods.toml`/`@Mod`, riga della versione loader in `/utils info` (`Fabric 0.20.1` invece di `NeoForge 21.11.42`), percorso NBT dei dati persistiti (`fabric:attachments.serverwelcome:persisted` invece di `NeoForgeData.PlayerPersisted.serverwelcome:persisted`), integrazione permessi esterni (LuckPerms via `fabric-permissions-api` invece di `PermissionAPI`), hot reload della config via polling mtime ogni 20 tick invece del FileWatcher FML, `/fly` via `abilities.mayfly`/`flying` vanilla + annullamento danno da caduta invece dell'attributo `neoforge:creative_flight`, modalità prefisso `events` via 3 mixin invece degli eventi NeoForge, restrizioni via callback Fabric API.

## 1. Mappa delle API NeoForge → Fabric (stato finale)

| Area | NeoForge (0.15.0) | Fabric (implementazione effettiva) |
|---|---|---|
| Entry point | `@Mod(DEDICATED_SERVER)` + costruttore con `IEventBus`/`ModContainer` | `ServerWelcomeMod implements ModInitializer`, `onInitialize()`; `fabric.mod.json` (`environment: "server"`, entrypoint `main`, mixins `serverwelcome.mixins.json`) |
| Config principale | `ModConfigSpec` + `ModConfigEvent.Loading/Reloading` + `FMLPaths.CONFIGDIR` | `config/TomlConfigSpec` (shim NightConfig con la stessa API: `Builder`/`define*`/`comment`/`push`/`pop`/`build(file)`, `ConfigValue.get/set`, `load/reloadFromDisk/save/isLoaded`, rendering con commenti e sezioni) + `ConfigManager.onServerTick` che ogni 20 tick confronta `lastModified`/dimensione del file e ricarica (stessi effetti: validazione, log, `PrefixManager.refreshAllScheduled`, `PlayerManager.onConfigReloadScheduled`); `/utils reload` rilegge anche il common |
| Path config | `FMLPaths.CONFIGDIR` | `ServerContext.configDir()` (impostato da `FabricLoader.getInstance().getConfigDir()` in `ConfigManager.initialize()`), usato da ConfigManager, ModuleManager, WarpManager, KitManager |
| Persistenza player | `player.getPersistentData()` (`PlayerPersisted`) | Fabric API Data Attachment (1.8.49): `InternalGroups.PERSISTED = AttachmentRegistry.create(serverwelcome:persisted, b -> b.persistent(CompoundTag.CODEC).copyOnDeath())`, accesso via `((AttachmentTarget) player).getAttached/setAttached`; fallback in-memory se l'API non c'è; **registrazione forzata con `InternalGroups.register()` all'inizio di `onInitialize()`** prima del caricamento dei playerdata; lettura offline del playtime da `fabric:attachments.serverwelcome:persisted` |
| Permessi | `PermissionNode`, `PermissionTypes`, `PermissionGatherEvent`, `PermissionAPI` | classe locale `com.serverwelcome.perms.PermissionNode<T>` (stessi nodi `serverwelcome.*` e 20 `serverutils.*`); `PermissionManager.queryPermissionApi` → `me.lucko.fabric.api.permissions.v0.Permissions.check(player, node)` (senza LuckPerms/providers → false, valgono gruppi interni/OP); `PermissionNodes.logAvailable()` |
| Comandi | `RegisterCommandsEvent` | `CommandRegistrationCallback.EVENT.register(ServerWelcomeCommands::register)` |
| Login/logout | `PlayerEvent.PlayerLoggedInEvent/PlayerLoggedOutEvent` | `ServerPlayConnectionEvents.JOIN/DISCONNECT` (`handler.player`): stessa sequenza (join: scheduler + PlayerManager; disconnect: scheduler, prefisso, TeleportService, TpaManager, PlayerManager) |
| Tick server | `ServerTickEvent.Post` | `ServerTickEvents.END_SERVER_TICK` → ConfigManager, JoinScheduler, EconomyManager, TeleportService, TpaManager, PlayerManager |
| Morte entità (economia) | `LivingDeathEvent` | `ServerLivingEntityEvents.AFTER_DEATH` → `EconomyManager.onLivingDeath(victim, source)` |
| Danno in arrivo (god, caduta) | `LivingIncomingDamageEvent` cancellabile | `ServerLivingEntityEvents.ALLOW_DAMAGE` → `PlayerManager.allowDamage(living, source, amount)` (return false = nessun danno; copre `/kill`/vuoto); annulla anche `DamageTypeTags.IS_FALL` per chi ha `/fly` attivo |
| Server lifecycle | `ServerLifecycleHooks.getCurrentServer()` | `ServerContext.setCurrent/clear` su `SERVER_STARTING/STARTED/STOPPED`; `KitManager.onServerStarted(server)` su `SERVER_STARTED` |
| Info versione | `ModList.get().getModContainerById(...)` | `ServerContext.modVersion()` (`FabricLoader.getModContainer("serverwelcome")`) e `fabricLoaderVersion()` |
| Restrizioni interazione | `PlayerInteractEvent`, `EntityInteract`, `BreakEvent`, `AttackEntityEvent` | `InteractionManager.register()`: `UseBlockCallback` (HEAD `ServerPlayerGameMode.useItemOn`), `UseEntityCallback` (mixin `ServerGamePacketListenerImpl$1.onInteraction`), `PlayerBlockBreakEvents.BEFORE`, `AttackEntityCallback` (in `Player.attack`); stessi `InteractionResult.FAIL`/`false`, messaggio solo mano principale, bypass |
| Prefisso `events` | `TabListNameFormat`, `NameFormat`, `ServerChatEvent`, `refreshTabListName()/refreshDisplayName()` | 3 mixin (`com.serverwelcome.mixin`): `PlayerDisplayNameMixin` (`Player.getDisplayName` RETURN → `PrefixManager.applyNameFormat`), `ServerPlayerTabListMixin` (`ServerPlayer.getTabListDisplayName` RETURN → `applyTabListFormat`; vanilla ritorna null), `ServerGamePacketListenerImplChatMixin` (`@ModifyVariable` HEAD argsOnly su `broadcastChatMessage(PlayerChatMessage)` → `withUnsignedContent(prefix + decoratedContent())` via `applyChatFormat`); refresh tab list con `server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(UPDATE_DISPLAY_NAME, player))` |
| Volo survival | attributo `neoforge:creative_flight` | `abilities.mayfly = true` + `abilities.flying = true` + `onUpdateAbilities()`; `ensureFlyAbilities` ogni 10 tick per chi è in `FLYING` (respawn/cambio dimensione); danno da caduta annullato per chi ha `FLYING` |
| Dialog benvenuto | classi vanilla 1.21.11 (`ClientboundShowDialogPacket`, `NoticeDialog`) | invariate (vanilla) |
| Lingua client | `ServerPlayer.getLanguage()` (NeoForge) | `player.clientInformation().language()` |

## 2. Pipeline operativa del porting (eseguita)

### Fase P0 — Ricognizione e decisioni
- [x] Verifica versioni (Fabric Loader 0.20.1, Fabric API 0.141.7+1.21.11, Loom `fabric-loom-remap` 1.19.7 + Gradle ≥ 9.8/JVM 25, mappings Mojang, NightConfig 3.8.3, fabric-permissions-api 0.6.1).
- [x] Nessuna modifica a `server-welcome-mod/`; piano scritto in questo file.

### Fase P1 — Scaffold Fabric e ambiente di sviluppo
- [x] `server-welcome-fabric/` creato: `settings.gradle`, `build.gradle`, `gradle.properties`, wrapper 9.9.4, `.gitignore`, `fabric.mod.json`, entrypoint.
- [x] `gradlew build` pulito → `build/libs/serverutils-0.15.0.jar`; server (`run/`, eula, `server.properties` con RCON 25576, `online-mode=false`) e client (`run-client/`, `--username Dev --quickPlayMultiplayer 127.0.0.1:25565`) avviati e connessi.
- [x] Script di avvio/test in `%TEMP%\opencode` riusati (server, client, RCON, screenshot, click, hover, keys, chat).

### Fase P2 — Strato di portabilità (shim)
- [x] `TomlConfigSpec` (NightConfig) + watcher hot reload + `ConfigManager.reloadFromCommand`.
- [x] Persistenza player via Fabric Data Attachment dietro `InternalGroups` + lettura offline del playtime.
- [x] `PermissionNode` locale + integrazione LuckPerms/fabric-permissions-api.
- [x] `ServerContext`, eventi Fabric, 3 mixin prefisso in `serverwelcome.mixins.json`.
- [x] Verifica con `javap`/sorgenti Loom di ogni API usata.

### Fase P3 — Porting dei moduli (stesso ordine di dipendenze)
- [x] Sorgenti NeoForge copiati e adattati solo nei punti loader-specifici (61 `.java` totali, di cui 6 nuovi: `compat/ServerContext`, `config/TomlConfigSpec`, `perms/PermissionNode`, 3 mixin).
- [x] Core, permessi/gruppi, prefisso, welcome, interaction, economy, kits, teleportation (Homes/Warps/TPA) + Shop, sounds, Player Management.
- [x] Compilazione a ogni blocco; nessun metodo vuoto o stub; rimossi tutti gli import `net.neoforged`.

### Fase P4 — Test di parità (stessa matrice NeoForge)
- [x] Avvio server+client Fabric, nessun WARN/ERROR della mod, `/utils info` (11/11 moduli, 12/12 comandi, `Fabric 0.20.1`), `/utils help`.
- [x] Welcome dialog al join (primo ingresso), prefisso scoreboard ed `events` con mixin (display name, tab list, chat, override, refresh, ritorno a scoreboard), gruppi/permessi (`[Admin] [VIP]`, deop + gruppo `member` → comandi nascosti, `PermissionAPI -> false`), economia (playtime/kill/comandi), kit (claim/buy/shop GUI), case/warp, negozio (`shop buy homes_slot`), suoni (`debug=true` → log `Suono:`), hot reload config e `/utils reload`.
- [x] Player Management: feed/heal/fly/god/hat/repair/ping/playtime/invsee/trash/enderchest/workbench, persistenza relog/restart, stato NBT `fabric:attachments`.
- [x] Confronto messaggi/comportamenti con la versione NeoForge; corretta la registrazione dell'allegato persistente (vedi §4).
- [x] Ripristino stato utente/ambiente e `debug=false`.
- [ ] Restrizioni interazione (barili/letti/item frame): codice portato e compilato sui callback Fabric, **test live rimandato all'utente**.

### Fase P5 — Documentazione, git e consegna
- [x] `server-welcome-fabric/README.md` + `CHANGELOG.md` [0.15.0] (port Fabric).
- [x] Root: `README.md`, `PORTING_FABRIC.md` (questo esito), `PIANO_E_PIPELINE.md` (Fase 19), `ARCHITETTURA_TECNICA.md` (§20 note portabilità), `CONFIGURAZIONE.md` (note Fabric), `VERIFICHE_TECNICHE.md` (§25), `RISCHI_E_TEST.md`.
- [x] Git del progetto Fabric: branch `feat/porting-fabric`, commit Conventional Commits, merge fast-forward su `main`.

## 3. Rischi e verifiche preventive (esito)

- **Loom/Gradle**: confermato che Loom 1.19.7 richiede Gradle ≥ 9.8 e JVM 25 → wrapper aggiornato a Gradle 9.9.4 e Gradle lanciato con JDK 25; il compilato resta Java 21 (`options.release = 21`).
- **Data Attachment**: verificata l'API 1.8.49 di Fabric API; emerso e risolto un problema reale di ordine di inizializzazione (sotto).
- **Eventi danno/chat/prefisso**: verificati `ServerLivingEntityEvents.ALLOW_DAMAGE/AFTER_DEATH` e i 3 mixin con client reale.
- **LuckPerms**: `fabric-permissions-api` 0.6.1 resta opzionale; senza provider il comportamento è identico a NeoForge senza PermissionAPI (gruppi interni → OP → `Permissions.check` = false).
- **Config**: tutte le chiavi di `serverwelcome-common.toml` hanno stessi nomi/default/validazioni/commenti; i file generati coincidono con quelli NeoForge (copiati e riletti senza migrazioni); hot reload e `/utils reload` verificati.
- **Parità**: testi, messaggi, GUI e suoni verificati sul client reale; le uniche differenze sono quelle elencate in §0.

## 4. Esito del porting

### 4.1 Problemi incontrati e risolti
1. **Loom/Gradle/JVM**: Loom 1.19.7 non parte con Gradle 9.2.1 né con JVM 21 → wrapper 9.9.4 + JDK 25 per eseguire Gradle (toolchain 21 per il compilato).
2. **fabric-permissions-api**: 0.7.x è compilata per Java 25 → usata 0.6.1; la sua dipendenza transitiva `net.fabricmc.fabric-api` tirava `fabric-api-bom`/`fabric-api-base` intermediary non rimappato (`ClassNotFoundException: net.minecraft.class_2960`) → `modImplementation` + `include` con `exclude group: 'net.fabricmc.fabric-api'`.
3. **Data Attachment non riconosciuto al relog**: al primo riavvio Fabric loggava `Skipping invalid attachments: Found unknown attachment type serverwelcome:persisted` (dati droppati, gruppo riassegnato a `member`) perché l'allegato veniva creato solo al primo accesso, dopo il caricamento del playerdata. Risolto forzando la registrazione in `ServerWelcomeMod.onInitialize()` tramite `InternalGroups.register()`. Dopo la correzione: nessun warning, dati ripristinati al relog (saldo, playtime, gruppo, gruppi aggiuntivi, slot case).
4. **API rimosse/assenti su Fabric**: `ItemStack#canEquip` → `LivingEntity#isEquippableInSlot(stack, slot)` in `InvseeMenu`; `ServerPlayer#getLanguage` → `clientInformation().language()`; `player.refreshDisplayName()/refreshTabListName()` → broadcast `ClientboundPlayerInfoUpdatePacket(UPDATE_DISPLAY_NAME)`; `getTabListDisplayName()` vanilla ritorna `null` → gestito dal mixin; niente attributo `creative_flight` → `abilities.mayfly/flying` + `ensureFlyAbilities` + annullamento danno da caduta; conflitto nome `Permissions` (Minecraft vs fabric-permissions-api) → chiamata qualificata.

### 4.2 Verifiche superate (server Fabric 0.15.0 + client Fabric reale, `dev` run, RCON 25576)
- **Avvio**: 44 mod (Fabric API 0.141.7+1.21.11, fabric-permissions-api 0.6.1, serverwelcome 0.15.0), 11/11 moduli, 3 gruppi, 1 warp, 24 PermissionNode, 5 file config in `run/config`, 4 kit; nessun ERROR/Exception della mod.
- **`/utils info`**: `Server Utils v0.15.0 — mod server-side per Minecraft 1.21.11 (Fabric 0.20.1)`, stato caricata (mod/config/kit sì), `player=on (12/12 comandi)`, 11/11 moduli; help e alias ok.
- **Config**: `[player]` generato in `serverwelcome-common.toml` con lo stesso formato a tabulazioni/commenti; hot reload su modifica file (≤ 3 s, log `Configurazione ricaricata (file modificato)` + `[debug]` + `Suono:`); `/utils reload` ok.
- **Join**: pipeline a 20 tick, gruppo `admin` mantenuto, prefisso `[Admin] [VIP]`, dialog solo al primo ingresso.
- **Prefisso**: `scoreboard` → team `sw_<uuid>`, chat `<[Admin] [VIP] Dev>`, morte `[Admin] [VIP] Dev was slain by Husk`; `events` → nessun team, chat `<[Admin] [VIP] Dev> ciao events mode` (mixin `getDisplayName`), tab list `[Admin] [VIP] Dev` (mixin `getTabListDisplayName`), `applyToChat=true` + `applyToDisplayName=false` → `<Dev> [Admin] [VIP] corpo...`, override `/utils prefix set/clear` aggiornato subito in chat e in tab list (`[Test] [VIP] Dev` via `UPDATE_DISPLAY_NAME`); ritorno a `scoreboard` con team ripristinato.
- **Gruppi/permessi**: Dev deoppato + gruppo `member` → `/feed`, `/fly`, `/ping`, `/utils reload`, `/utils group list` nascosti/non eseguibili; `/utils info` e `/balance` disponibili; log `Permesso serverwelcome.admin per Dev: PermissionAPI -> false` (LuckPerms assente); ripristinati `admin` + `vip` e OP 4.
- **Economia/negozio**: ricompensa playtime +$10 ogni 104 s, kill mob +$2 (notifica), `shop buy homes_slot` -$50 con slot bonus; persistenza dopo restart (saldo 482, slot 1, playtime 550→560 s, gruppo, aggiuntivi).
- **Kit**: `list` (4 kit), `claim starter` (6 oggetti), `buy boom` ripetibile (-$10 ×2), GUI `/serverkits shop` con saldo e click reale (offerta non acquistabile → messaggio saldo insufficiente).
- **Teleportazione**: `/sethome`, `/home` (3 s di attesa + teletrasporto), `/homes`, `/delhome`, `/warp cappella` (3 s + teletrasporto), `/warps`; `/tpa Notch` e `/tpaccept` senza richieste → messaggi corretti.
- **Player Management**: feed/heal (fame/saturazione 20; vita 15→20, poison/slowness rimossi), fly (`mayfly: 1b`, doppio salto reale con `flying: 1b` e Y 73→81.9, off `mayfly: 0b`, cambio dimensione Nether↔Overworld con `mayfly: 1b`, caduta da y=95 senza danno), god (`/damage` generic/fall/explosion/magic/out_of_world e `/kill` bloccati, caduta reale y=95 senza danno, off → danno 20→17), hat (indossato, rimosso in mano, scambio, stick come cappello), repair (piccone `damage=100`→0, stick non danneggiabile con suono errore, `repair all` 4 oggetti), ping 0 ms, playtime, invsee (sola lettura), enderchest, workbench, trash; GUI con click mouse reale verificato; suoni loggati con `debug=true`.
- **Persistenza NBT**: `data get entity Dev fabric:attachments` → `{"serverwelcome:persisted": {...}}`; file `run/world/playerdata/<uuid>.dat` contiene `fabric:attachments`, `serverwelcome:persisted`, `serverwelcome:balance/group/playtime/...`; sopravvive a restart e relog.
- **Stato finale Fabric**: Dev `[Admin] [VIP]`, OP 4, Creativa, posizione base (-89.5, 73, -49.5), inventario vuoto, vita/fame 20, difficulty `Easy`, fly/god spenti, playtime 560 s, saldo $482, `debug=false`, 11/11 moduli; server e client Fabric attivi.

### 4.3 Non testato / da provare
- **Restrizioni interazione** (barili, letti, item frame, rottura/attacco): callback Fabric portati e compilati, test live rimandato all'utente (vedi richiesta in sessione).
- **TPA completo con due giocatori** (richiesta → notifica → `/tpaccept`/`/tpdeny` → delay/cancellazione/cooldown) e comandi con argomento su un altro giocatore reale: verificati solo rami "nessuna richiesta"/"giocatore non trovato".
- **LuckPerms installato**: verificato solo il percorso senza provider (`Permissions.check` → false); con LuckPerms i nodi `serverwelcome.*` e `serverutils.*` passano da `PermissionCheckEvent`.
- **`/invsee` modificabile e su altri giocatori** (`invseeEditable=true`), `/enderchest <altro>`, chiusura automatica di `/invsee` all'uscita del target: stesso codice NeoForge, non ritestati su Fabric.
- Resa audio dei suoni (verificata solo la chiamata/log), crafting completo nella crafting table virtuale, spegnimento fuoco di `/heal`.
- Compatibilità con client privi della mod su un server Fabric reale (usato il client dev Fabric con Fabric API; la mod non registra payload lato client).

## 5. Aggiornamento 0.16.0 — Messaggi automatici (stessa feature su NeoForge e Fabric)

La versione 0.16.0 aggiunge il modulo `broadcast` (messaggi automatici periodici) a **entrambi** i progetti, con parità di gioco:
- **Condivisi e identici**: `broadcast/BroadcastsConfig.java` (file `config/serverwelcome-broadcasts.toml`: `intervalSeconds`, `worlds`, `messages`), `command/BroadcastCommands.java` (`/utils broadcast list|add|set|remove|interval|worlds all|add|remove|send [indice]`, `IdentifierArgument` per le dimensioni), `Messages` (chiavi `broadcast.*`, `module.name.broadcast`, `utils.help.admin.broadcast`, `utils.info.features` con `broadcast=%s (%s messaggi, %ss)`), `ModuleId.BROADCAST`, `ModuleManager`, `ModulesConfig`, `ServerWelcomeConfig` (`[broadcast] enabled`), `ModuleCommands` (`resetTimer`).
- **Differenze solo loader**: in `BroadcastManager` la cartella config è `FMLPaths.CONFIGDIR` su NeoForge e `ServerContext.configDir()` su Fabric; il timer è agganciato a `ServerTickEvent.Post` (`onServerTickEvent`) su NeoForge e a `ServerTickEvents.END_SERVER_TICK` (`BroadcastManager.onServerTick(server)`) su Fabric; `ConfigManager` chiama `BroadcastManager.initialize()` all'avvio, `resetTimer()` su reload/hot reload e `reloadFromDisk()` da `/utils reload` in entrambi.
- **Test Fabric 0.16.0**: stessi comandi/messaggi, file generato identico byte per byte a NeoForge, filtro mondi (Overworld/Nether), modulo e flag `broadcast.enabled` via polling, `/utils reload` valido/rotto/fuori regola, persistenza dopo restart; dettagli in `VERIFICHE_TECNICHE.md` §26.5 e `server-welcome-fabric/CHANGELOG.md` [0.16.0]. Jar Fabric `build/libs/serverutils-0.16.0.jar` (770.318 byte, 64 sorgenti).

### 5.1 Aggiornamento 0.17.0 — Suono di notifica dei messaggi automatici

- **Condivisi e identici**: `broadcast/BroadcastsConfig.java` (chiavi `soundEnabled`, `soundId`, `soundVolume`, `soundPitch` in `serverwelcome-broadcasts.toml`), `sound/SoundService.java` (nuovo `notification(player, soundId, volume, pitch)` con `ClientboundSoundPacket` + `player.connection.send` al singolo destinatario), `command/BroadcastCommands.java` (`/utils broadcast sound [on|off|set <suono>|volume <v>|pitch <v>]`, suggerimenti dai suoni del registro, riga suono in `list`), `Messages` (chiavi `broadcast.sound.*`, `broadcast.err.invalidSound/Volume/Pitch`, help aggiornato), `ModulesConfig`.
- **Differenze solo loader**: `BroadcastManager` (sound fields/getter/`setSound*`/`soundSummary` e invio del suono in `broadcastAt`) usa `FMLPaths.CONFIGDIR` su NeoForge e `ServerContext.configDir()` su Fabric; timer come sopra (`ServerTickEvent.Post` vs `ServerTickEvents.END_SERVER_TICK`). `ServerWelcomeMod`, `ConfigManager`, `ModuleCommands`, `ServerWelcomeConfig` non cambiano.
- **Test Fabric 0.17.0**: stessi comandi/messaggi/log di NeoForge (`Suono: Dev -> minecraft:block.note_block.pling (vol=0.90, pitch=1.4)`), `sound off/on`, cambio suono valido/inesistente, volume/pitch e range, `[sounds] enabled=false` via polling, filtro mondi, automatico 5 s, `/utils reload` con 4 valori sound non validi → 4 avvisi e default, persistenza dopo restart; file `serverwelcome-broadcasts.toml` di default identico byte per byte a NeoForge. Dettagli in `VERIFICHE_TECNICHE.md` §27.5 e `server-welcome-fabric/CHANGELOG.md` [0.17.0]; jar Fabric `build/libs/serverutils-0.17.0.jar` (776.844 byte, 64 sorgenti).

### 5.2 Aggiornamento 0.18.0 — Hardening sicurezza: identità reale del chiamante dei comandi

- **Condivisi e identici**: `com.serverwelcome.mixin.CommandSourceStackAccessor` (`@Accessor("source")` su `CommandSourceStack`), `PermissionManager.callerPlayer`/`resolveCaller` (lettura del `source` originale + match per identità con `ServerPlayer#commandSource()`; sorgenti non-player → `null`; errori → fail-closed), uso in `ServerWelcomeCommands.canAdmin`, `PlayerPermissions.has`, `WarpsCommands.canManageFromSource`; log debug `Chiamante comando: player=... (entity=...)` / `sorgente non-player (entity=...)`.
- **Differenze solo loader**: su Fabric l'accessor è nel `serverwelcome.mixins.json` esistente (4 mixin; valore rimappato a `field_9819` nel jar di produzione); su NeoForge è il primo mixin della mod (`src/main/resources/serverwelcome.mixins.json` + `[[mixins]] config = "serverwelcome.mixins.json"` in `neoforge.mods.toml`, runtime Mojang-named). `PlayerCommands`, `WarpsCommands`, `ServerWelcomeCommands` restano identici salvo gli import Fabric già esistenti.
- **Test Fabric 0.18.0**: Dev deoppato + `member` OP 0 da chat → comandi admin/player negati con log `Chiamante comando: player=Dev (entity=Dev)` + `PermissionAPI -> false`; RCON `execute as Dev run utils help` con Dev member → sezione admin presente e log `sorgente non-player (entity=Rcon)`; admin interno OP 0 da chat → `/utils broadcast list`, `/setwarp`/`/delwarp` ok; `serverutils.feed` su `member` OP 0 → `/feed` ok poi negato; ripristino `admin`+`vip`, OP 4, `debug=false`. Dettagli in `VERIFICHE_TECNICHE.md` §28.4 e `server-welcome-fabric/CHANGELOG.md` [0.18.0]; jar Fabric `build/libs/serverutils-0.18.0.jar` (778.281 byte, 65 sorgenti); jar NeoForge `serverutils-0.18.0.jar` (366.407 byte, 59 sorgenti).

### 5.3 Aggiornamento 0.19.0 — Messaggi automatici per-broadcast (testo, intervallo, suono)

- **Condivisi e identici**: `broadcast/BroadcastsConfig.java` (formato 0.19 `[[broadcasts]]` con `Entry(text, intervalSeconds, soundEnabled, soundId, soundVolume, soundPitch)` per voce, `worlds` globale, migrazione automatica da `messages` + chiavi globali, validazione per voce con avvisi), `command/BroadcastCommands.java` (`interval <indice> <secondi>`, `sound <indice> [on|off|set <suono>|volume <v>|pitch <v>]`, `list` per voce, `add` default 300 s/ding), `text/Messages.java` (chiavi aggiornate con `#indice`, `utils.info.features` `broadcast=%s (%s messaggi)`), `ConfigManager` (log `broadcast=N`), `ServerWelcomeCommands` (`info` con numero broadcast).
- **Differenze solo loader**: `BroadcastManager` usa `FMLPaths.CONFIGDIR` su NeoForge e `ServerContext.configDir()` su Fabric; timer in `ServerTickEvent.Post` (`onServerTickEvent`) su NeoForge e `ServerTickEvents.END_SERVER_TICK` su Fabric; il resto del timer per-voce (`ticksRemaining` = intervallo del prossimo broadcast, `intervalTicks`, `broadcastAt` su `Entry`, `setBroadcast*`) è identico.
- **Test Fabric 0.19.0**: migrazione all'avvio da file 0.18 personalizzato (3 broadcast, 1000 s, ding, testi preservati); configurazione per-voce 5/8/6 s con experience_orb 0.60/1.2, sound off, note_block.bell; `send 1/2/3` con suoni corretti; automatico con attese pari all'intervallo del broadcast inviato (6 s, 5 s, 5 s); errori/range; configurazione di prova riportata allo stato scelto dall'utente (intervallo 5 s, pling 0.90/1.40), `debug=false`. Dettagli in `VERIFICHE_TECNICHE.md` §29.4 e `server-welcome-fabric/CHANGELOG.md` [0.19.0]; jar Fabric `build/libs/serverutils-0.19.0.jar` (782.499 byte, 65 sorgenti); jar NeoForge `serverutils-0.19.0.jar` (370.575 byte, 59 sorgenti).

### 5.4 Aggiornamento 0.20.0 - Cooldown dei kit (stessa feature su NeoForge e Fabric)

- **Condivisi e identici**: `kit/Kit.java` (record con `cooldownSeconds` e `hasCooldown()`), `config/KitsConfig.java` (`DEFAULT_COOLDOWN_SECONDS=0`, `MAX_COOLDOWN_SECONDS=604800`, lettura tollerante del campo mancante/invalido con avvisi, scrittura `cooldownSeconds = N` dopo `price`), `command/KitCommands.java` (`/utils kit cooldown <id> <secondi>`, `cooldown: <Xs|nessuno>` nelle liste, `(disponibile tra N s)` per il player, errori `kit.err.invalidCooldown`), `shop/ShopCatalog.java` (lore `Cooldown: N s` / `Disponibile tra: N s`), `text/Messages.java` (chiavi `kit.cooldown*`, `kit.icon.cooldown*`, `kit.admin.cooldown.set`, righe elenco e help aggiornate; unica differenza titolo `Fabric %s`).
- **Logica cooldown in `KitManager`**: identica su entrambi i loader (`KEY_KIT_COOLDOWNS="serverwelcome:kit_cooldowns"`, `cooldownRemainingSeconds`, `blockedByCooldown`, `markCooldown`, controllo in `useKit`/`claimKit`, `markCooldown` dopo ogni consegna, `setCooldown` + `AdminStatus.INVALID_COOLDOWN`); differiscono solo `FMLPaths.CONFIGDIR` vs `ServerContext.configDir()` e la firma `onServerStarted`. Su Fabric le scadenze stanno nello stesso compound `PlayerPersisted` esposto dal Data Attachment (`fabric:attachments` → `serverwelcome:persisted` → `serverwelcome:kit_cooldowns`), quindi stessa persistenza di `serverwelcome:kits`/`serverwelcome:balance`.
- **Test Fabric 0.20.0**: file 0.19 senza `cooldownSeconds` → 4 kit con `cooldown: nessuno`; `utils kit cooldown starter 8` → file canonico; claim/buy immediati bloccati con tempo rimanente e log `Dev in cooldown per 'starter'`; `give` admin durante il cooldown ok e senza impostarlo; `set`/`displayname` mantengono il cooldown; `boom` singolo e `ctest` permanente di prova con addebito solo quando l'operazione va a buon fine e saldo invariato quando bloccata; file manomesso (`starter=120`, `vip=-5`, `boom="abc"`, `succhia=12.5`) → 3 avvisi e 0; `starter 300` + `claim` alle 21:21:18, riavvio completo del server Fabric e riconnessione del client, nuovo `claim` alle 21:25:10 → `Wait 68 more seconds...` e list `available in 67 s` (persistenza in `serverwelcome:kit_cooldowns`); ripristino cooldown 0, saldo $1112.00, file identico a NeoForge (SHA-256 `3FDB9B99014B5358D89209C6CCDE170263C13B29DA02B50F3983E66B2C7D4B1E`), `debug=false`. Dettagli in `VERIFICHE_TECNICHE.md` §30.4 e `server-welcome-fabric/CHANGELOG.md` [0.20.0]; jar Fabric `build/libs/serverutils-0.20.0.jar` (785.685 byte, 65 sorgenti); jar NeoForge `serverutils-0.20.0.jar` (373.761 byte, 59 sorgenti).
### 5.5 Aggiornamento 0.21.0 - Formati durata per cooldown e intervalli (`1s`, `1m`, `1h`, `1d`)

- **Condivisi e identici**: `util/DurationParser.java` (nuova utility: parsing di secondi interi o componenti `s`/`m`/`h`/`d` anche composte, rifiuto di decimali/negativi/unità sconosciute/overflow, `format`, `EXAMPLES`), `command/KitCommands.java` (`/utils kit cooldown <id> <durata>`), `command/BroadcastCommands.java` (`/utils broadcast interval <indice> <durata>`, range 5..604800), `config/KitsConfig.java` (`cooldownSeconds` numero o stringa durata), `broadcast/BroadcastsConfig.java` (`intervalSeconds` numero o stringa durata, `MAX_INTERVAL_SECONDS = 604800`), `command/ServerWelcomeCommands.java` + `config/ServerWelcomeConfig.java` (`economy interval <durata>`, `ECONOMY_PLAYTIME_INTERVAL_MAX_SECONDS = 604800`), `text/Messages.java` (errori/help aggiornati; unica differenza titolo `Fabric %s`).
- **Differenze loader**: nessuna logica propria; le stesse modifiche sono presenti su NeoForge e Fabric con le sole differenze strutturali già note (import/entry point/config spec).
- **Test Fabric 0.21.0**: kit `2m30s`=150 s, `1d`=86400 s, `7d`=604800 s, `8d`/`abc` errore, claim con `1m` → `Wait 60 more seconds...`; broadcast `2m`=120 s, `1d`=86400 s, `2d`=172800 s, `4s`/`abc`/`1x` errore, `5`=5 s; reload file con `"10m"` → 600 s e `"boh"` → avviso + 300 s; economy `30m`=1800 s, `1d`=86400 s, `abc` errore, ripristinato 104; kit file al riavvio `"1d"`=86400 s, `"bogus"` → avviso + 0, `"90s"`=90 s; reset e file kit canonico identico a NeoForge (SHA-256 `3815C8CC525027B63DDD98C47A93E6E445CC735D37F88195B9129BEE5AD8DA7F`); `debug=false`, 12/12 moduli, nessun errore. Dettagli in `VERIFICHE_TECNICHE.md` §31.4 e `fabric/CHANGELOG.md` [0.21.0]; jar Fabric `build/libs/serverutils-0.21.0.jar` (789.887 byte, 66 sorgenti); jar NeoForge `serverutils-0.21.0.jar` (377.925 byte, 60 sorgenti).
### 5.6 Aggiornamento 0.22.0 - Modulo ShortCommands (stessa feature su NeoForge e Fabric)

- **Condivisi e identici**: `module/ModuleId.java` (`SHORT_COMMANDS("shortcommands")`), `module/ModuleManager.java` (`isActive` → true se attivo), `config/ModulesConfig.java` (descrizione per `shortcommands`), nuova `command/ShortCommands.java` (`/day`, `/night`, `/creative`, `/survival`, `/adventure`, `/spectator [player]` con gate modulo + `ServerWelcomeCommands.canAdmin`), `command/ServerWelcomeCommands.java` (`canAdmin` pubblico, chiamata `ShortCommands.register`, help `utils.help.admin.shortcommands`), `text/Messages.java` (chiavi `short.*`, `module.name.shortcommands`, `utils.help.admin.shortcommands`; unica differenza titolo `Fabric %s`).
- **Differenze loader**: nessuna logica propria; stessi comandi, gate, messaggi e migrazione dei moduli (13/13) su entrambi i loader.
- **Test Fabric 0.22.0**: migrazione `shortcommands = true` con avviso; `/utils info` 13/13, `/utils module list`, `/utils help`; `/day` 1005 e `/night` 13005; `/creative Dev`/`/survival Dev`/`/adventure Dev`/`/spectator Dev` con `playerGameType` 1/0/2/3; `creative` da console senza argomenti → messaggio dedicato; `execute as Dev run creative` → `Game mode set to Creative.`; modulo off → `Unknown or incomplete command`, on → operativo; `debug=false`, server+client attivi, nessun errore. Dettagli in `VERIFICHE_TECNICHE.md` §32.4 e `fabric/CHANGELOG.md` [0.22.0]; jar Fabric `build/libs/serverutils-0.22.0.jar` (795.636 byte, 67 sorgenti); jar NeoForge `serverutils-0.22.0.jar` (383.700 byte, 61 sorgenti).
### 5.7 Aggiornamento 0.22.1 - README sul copyright dentro i jar

- **Condiviso e identico**: `README.txt` (2492 byte) in `src/main/resources/` per NeoForge e `fabric/src/main/resources/` per Fabric, incluso nella radice di entrambi i jar; copyright © 2026 alezzzzzzzzzzzio (Server Utils) All Rights Reserved, condizioni d'uso IT/EN, note librerie di terze parti (NeoForge MDK MIT, fabric-permissions-api 0.6.1 MIT, NightConfig 3.8.3 LGPL-3.0), marchio Minecraft, link al repository.
- **Build**: NeoForge `serverutils-0.22.1.jar` (384.900 byte, 61 sorgenti); Fabric `serverutils-0.22.1.jar` (796.852 byte, 67 sorgenti); verificata la presenza di `README.txt` nella radice dei jar e i metadati `version=0.22.1` / licenza All Rights Reserved in `neoforge.mods.toml` e `fabric.mod.json`.
- **Dettagli**: `VERIFICHE_TECNICHE.md` §33, `RISCHI_E_TEST.md` rischio 17, `CHANGELOG.md` dei due progetti [0.22.1].