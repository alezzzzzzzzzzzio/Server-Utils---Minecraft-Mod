# Verifiche Tecniche e Correzioni

Controllo approfondito eseguito il 29 dicembre 2026 su documentazione NeoForge 1.21.11, javadoc NeoForge 21.11.x, wiki ArcLight e Minecraft Wiki. Obiettivo: eliminare errori che avrebbero portato a codice o configurazioni non funzionanti.

## 1. Ambiente ArcLight 1.21.11

**Verificato** (wiki ArcLight "Versions and its supporting status" + release GitHub):

| Voce | Valore |
|---|---|
| Branch ArcLight | `GroupOfSoldiers` |
| Minecraft | 1.21.11 |
| Bukkit API | 1.21-R7 |
| NeoForge | 21.11.42 |
| Fabric | 0.19.2 / 0.141.4 |
| Forge | **non supportato** su questa branch |
| Stato | legacy/sperimentale (❗ nella wiki) |

**Correzione applicata**: eliminata l'ambiguità "Forge/NeoForge" e l'ipotesi "se ArcLight è basato su Forge legacy". Per 1.21.11 il target è **solo NeoForge 21.11.x**, con versione allineata ad ArcLight (21.11.42).

Fonte: https://wiki.izzel.io/s/arclight-docs/doc/versions-and-its-supporting-status-NCKYxXI3mt

## 2. Dialog (Minecraft 1.21.11)

**Verificato** (javadoc NeoForge 1.21.11-21.11.48 e mappings.dev 1.21.11):

- `ClientboundShowDialogPacket` è in `net.minecraft.network.protocol.common` (non `network.protocol.game`) ed è un record `ClientboundShowDialogPacket(Holder<Dialog> dialog)`.
- `Dialog` è un'interfaccia in `net.minecraft.server.dialog.Dialog`, non una classe istanziabile con `new Dialog(...)`.
- Implementazione semplice: `NoticeDialog(CommonDialogData common, ActionButton action)`.
- `CommonDialogData(Component title, Optional<Component> externalTitle, boolean canCloseWithEscape, boolean pause, DialogAction afterAction, List<DialogBody> body, List<Input> inputs)`.
- Corpo testo: `net.minecraft.server.dialog.body.PlainMessage(Component contents, int width)`; `PlainMessage.DEFAULT_WIDTH` (int) esiste.
- Pulsante: `ActionButton(CommonButtonData button, Optional<Action> action)`, con `CommonButtonData(Component label, int width)` (oppure `(label, tooltip, width)`); `CommonButtonData.DEFAULT_WIDTH` (int) esiste.
- `NoticeDialog.DEFAULT_ACTION` esiste ed è un `ActionButton` (pulsante OK di default), utile come fallback se `Optional.empty()` non chiudesse il dialog.
- `DialogAction` è un enum: `CLOSE`, `NONE`, `WAIT_FOR_RESPONSE`.
- Apertura lato server: `ServerPlayer.openDialog(Holder<Dialog>)` (`net.minecraft.server.level.ServerPlayer`).
- `Holder.direct(dialog)` crea l'holder inline; il packet in fase di gioco può anche riferire un dialog registrato, ma per la mod l'holder diretto è la via più semplice.

**Correzioni applicate**:
- sostituito lo pseudo-codice errato `new Dialog(...)`, `DialogBody`, `ActionButton(Component, Optional, int)`;
- sostituito l'invio manuale del packet con `ServerPlayer.openDialog(Holder.direct(dialog))`;
- aggiornati package e nomi reali.

Fonti:
- https://aldak0.ru/javadoc/1.21.11-21.11.x/net/minecraft/network/protocol/common/ClientboundShowDialogPacket.html
- https://aldak0.ru/javadoc/1.21.11-21.11.x/net/minecraft/server/dialog/NoticeDialog.html
- https://aldak0.ru/javadoc/1.21.11-21.11.x/net/minecraft/server/dialog/CommonDialogData.html
- https://aldak0.ru/javadoc/1.21.11-21.11.x/net/minecraft/server/dialog/body/PlainMessage.html
- https://aldak0.ru/javadoc/1.21.11-21.11.x/net/minecraft/server/level/ServerPlayer.html
- https://mappings.dev/1.21.11/net/minecraft/server/dialog/NoticeDialog.html
- https://mappings.dev/1.21.11/net/minecraft/server/dialog/CommonButtonData.html
- https://mappings.dev/1.21.11/net/minecraft/server/dialog/body/PlainMessage.html

## 3. Eventi NeoForge 1.21.11

**Verificati**:

| Evento | Package | Note |
|---|---|---|
| `PlayerEvent.PlayerLoggedInEvent` | `net.neoforged.neoforge.event.entity.player` | non cancellabile, game bus |
| `PlayerEvent.PlayerLoggedOutEvent` | idem | non cancellabile |
| `PlayerEvent.TabListNameFormat` | idem | `setDisplayName(Component)` |
| `PlayerEvent.NameFormat` | idem | `setDisplayname(Component)` |
| `PlayerInteractEvent.RightClickBlock` | idem | cancellabile, entrambi i lati |
| `PlayerInteractEvent.EntityInteract` | idem | cancellabile, entrambi i lati |
| `PlayerInteractEvent.EntityInteractSpecific` | idem | cancellabile, entrambi i lati |
| `AttackEntityEvent` | idem | cancellabile |
| `BlockEvent.BreakEvent` | `net.neoforged.neoforge.event.level` | server-only, cancellabile |
| `ServerChatEvent` | `net.neoforged.neoforge.event` | server-only, cancellabile, `setMessage(Component)`; `getMessage()` è il corpo decorato (senza nome mittente) |
| `PermissionGatherEvent.Nodes` | `net.neoforged.neoforge.server.permission.events` | registrazione nodi |

**Correzioni applicate**:
- sostituito il generico "`ServerChatEvents` / chat component modification" con `ServerChatEvent` e i due eventi `TabListNameFormat`/`NameFormat`;
- aggiunti gli eventi corretti per le entità (`EntityInteractSpecific` oltre a `EntityInteract`) e per le opzioni break/attack;
- precisato che gli eventi interazione scattano su entrambi i lati e vanno filtrati con `isClientSide()`.

Fonti:
- https://aldak0.ru/javadoc/1.21.11-21.11.x/net/neoforged/neoforge/event/entity/player/package-summary.html
- https://aldak0.ru/javadoc/1.21.11-21.11.x/net/neoforged/neoforge/event/ServerChatEvent.html
- https://aldak0.ru/javadoc/1.21.11-21.11.x/net/neoforged/neoforge/event/level/BlockEvent.BreakEvent.html
- https://docs.neoforged.net/docs/1.21.11/concepts/events/

## 4. Letti e item frame (Minecraft 1.21.11)

**Verificato** (Minecraft Wiki + mappings 1.21.11):

- In Java Edition 1.21.11 i letti sono 16 blocchi distinti: `white_bed`, `orange_bed`, `magenta_bed`, `light_blue_bed`, `yellow_bed`, `lime_bed`, `pink_bed`, `gray_bed`, `light_gray_bed`, `cyan_bed`, `purple_bed`, `blue_bed`, `brown_bed`, `green_bed`, `red_bed`, `black_bed`.
- Il block tag `minecraft:beds` esiste e li comprende tutti.
- `minecraft:bed` non esiste in Java 1.21.11.
- Gli item frame sono entità: `minecraft:item_frame` e `minecraft:glow_item_frame` (registro `BuiltInRegistries.ENTITY_TYPE`), non blocchi.

**Correzioni applicate**:
- config di default: `blockedBlocks = ["minecraft:barrel", "#minecraft:beds"]`, `blockedEntities = ["minecraft:item_frame", "minecraft:glow_item_frame"]`;
- documentato il supporto a tag (`#...`) e wildcard (`*_bed`);
- eliminato `minecraft:bed` come ID valido.

Fonti:
- https://minecraft.wiki/w/Bed
- https://minecraft.wiki/w/Java_Edition_data_values/Blocks

## 5. Permessi: rimossi LuckPerms e bridge Bukkit non realistico

**Verificato**:

- NeoForge 21.11 ha `PermissionAPI`, `PermissionNode`, `PermissionHandler` e l'evento `PermissionGatherEvent.Nodes` (`net.neoforged.neoforge.server.permission.*`).
- Un `PermissionNode<Boolean>` si costruisce con `new PermissionNode<>(modId, nodeName, PermissionTypes.BOOLEAN, resolver)` e va registrato in `PermissionGatherEvent.Nodes`; si interroga con `PermissionAPI.getPermission(player, node)`.
- ArcLight integra i permessi NeoForge con Bukkit (`PermissionAPIMixin`) e configura il forwarding con `compatibility.forward-permission` in `config/arclight.conf` (`true`: mod → Bukkit; `reverse`: Bukkit → mod; `false`: disabilitato).
- `PermissionAttachment` Bukkit richiede un'istanza di `Plugin` Bukkit: una mod NeoForge non ne ha una. Va quindi in un eventuale plugin Bukkit bridge, non nella mod.

**Correzioni applicate**:
- rimosse tutte le dipendenze e l'integrazione LuckPerms (resta solo la dicitura "senza LuckPerms" come formulazione del requisito);
- introdotti gruppo interno + `PermissionNode` + fallback OP;
- esplicitato il limite: senza bridge/plugin permessi, il gruppo interno non è visibile agli altri plugin;
- spostato Vault/Bukkit bridge in estensione opzionale (Fase 9).

Fonti:
- https://aldak0.ru/javadoc/1.21.11-21.11.x/net/neoforged/neoforge/server/permission/PermissionAPI.html
- https://aldak0.ru/javadoc/1.21.11-21.11.x/net/neoforged/neoforge/server/permission/nodes/PermissionNode.html
- https://deepwiki.com/IzzelAliz/Arclight/8-configuration
- https://wiki.izzel.io/s/arclight-docs/doc/faq-ApcZ25PXVT

## 6. Metadati, lato server e connessione client (NeoForge 1.21.11)

**Verificato** (docs NeoForge 1.21.11, sorgenti NeoForge 1.21.11, FancyModLoader 10.x):

- Il file è `src/main/resources/META-INF/neoforge.mods.toml` (non `mods.toml`). Il MDK 1.21.11 e la pagina "Mod Files" 1.21.11 **non** documentano `displayTest` tra le proprietà di `[[mods]]`.
- NeoForge 1.21.11 usa FancyModLoader 10.x (`fancy_mod_loader_version=10.0.36`): in FML 10.x `displayTest`/`DisplayTest` non è più letto né esiste un `DisplayTest` in `IExtensionPoint`. È un residuo di Forge e delle vecchie versioni NeoForge: scriverlo in `neoforge.mods.toml` non ha effetto.
- In NeoForge 1.20.4+ la compatibilità di connessione è negoziata tramite i **canali payload** (`RegisterPayloadHandlersEvent` / `PayloadRegistrar`): "If any non-optional payloads are missing during a connection attempt, the connection will fail". Una mod server-only che non registra payload (o li registra con `optional()`) è quindi accettata da client che non la installano.
- `@Mod(value = "serverwelcome", dist = Dist.DEDICATED_SERVER)` è documentato in 1.21.11: la classe mod viene caricata solo sul server dedicato. `dist` non è un permesso di connessione: va comunque evitata qualsiasi registrazione client.

**Correzioni applicate**:
- rimossi tutti i riferimenti a `displayTest="IGNORE_SERVER_VERSION"` da README, architettura, piano, configurazione, rischi e checklist;
- documentato il vero meccanismo (nessun payload non-optional + `@Mod(dist = DEDICATED_SERVER)`);
- struttura aggiornata a `META-INF/neoforge.mods.toml`.

Fonti:
- https://docs.neoforged.net/docs/1.21.11/gettingstarted/modfiles/
- https://docs.neoforged.net/docs/1.21.11/networking/payload
- https://github.com/neoforged/NeoForge/blob/1.21.11/gradle.properties (FML 10.0.36)
- https://github.com/neoforged/FancyModLoader/tree/10.x (`JarModsDotTomlModFileReader`, `ModFileParser`, `IExtensionPoint`)
- https://github.com/neoforged/NeoForge/blob/1.21.11/src/main/java/net/neoforged/neoforge/network/registration/PayloadRegistrar.java

## 7. Prefisso, Vault ed EssentialsX Chat

**Verificato** (sorgenti Minecraft 1.21.11, patch NeoForge 1.21.11, javadoc NeoForge 21.11.x):

- Scoreboard `PlayerTeam#setPrefix(Component)` è il meccanismo vanilla compatibile con i plugin; in vanilla influenza tab list, nametag e chat. Non permette di separare i canali.
- `PlayerEvent.TabListNameFormat` (`setDisplayName(Component)`) e `PlayerEvent.NameFormat` (`setDisplayname(Component)` — nota la `n` minuscola) non sono cancellabili e sono sul game bus. `NameFormat` alimenta il `displayname` del `Player` lato server (`EventHooks.getPlayerDisplayName`); `Player#getDisplayName()` lo avvolge col formato del team e `ChatType.bind(ChatType.CHAT, player)` (chiamato dal server in `ServerGamePacketListenerImpl.broadcastChatMessage`) lo usa come nome del mittente nella chat. Quindi `NameFormat` mette il prefisso davanti al nome in chat, nei messaggi join/morti e nei comandi. `refreshDisplayName()` / `refreshTabListName()` ricalcolano i valori.
- `ServerChatEvent` (server-only, cancellabile) riceve in `getMessage()` solo il contenuto decorato del messaggio (`PlayerChatMessage.decoratedContent()`, il corpo), **non** il nome del mittente: `setMessage(prefix.append(...))` prefissa il testo (`<Steve> [Novizio] ciao`), non il nome. Il nome nella riga di chat arriva dal `ChatType.Bound` costruito dal server con `player.getDisplayName()`.
- Nametag sopra la testa: è reso dal client (`EntityRenderer.getNameTag` → `entity.getDisplayName()` → `Player#getDisplayName()` lato client, con il prefisso del team dello scoreboard sincronizzato dal server). Gli eventi server-side (`NameFormat`, `TabListNameFormat`, `ServerChatEvent`) non lo cambiano: per il nametag serve `mode = "scoreboard"` (o un plugin/pacchetto dedicato).
- Vault ed EssentialsX Chat sono plugin Bukkit: una mod NeoForge non può registrare direttamente un provider Vault (`Chat`/`Permission`) perché Vault richiede un plugin Bukkit registrato nel `ServicesManager`. Serve un plugin bridge opzionale.
- Doppioni: in `events`, `NameFormat` + `ServerChatEvent` insieme mostrano il prefisso due volte nella riga di chat (davanti al nome e davanti al corpo); in `scoreboard`, aggiungere `NameFormat` o `ServerChatEvent` duplica allo stesso modo il prefisso del team.

**Correzioni applicate**:
- rimosso `prefix.source = "scoreboard|luckperms|both"`;
- introdotto `prefix.mode = "scoreboard" | "events"` con avvertenza sui doppioni;
- rinominata l'opzione `applyToNametag` in `applyToDisplayName`: in `events` non esiste un evento per il nametag, mentre `NameFormat` agisce sul display name lato server (nome in chat, join, morti);
- corretto il ruolo di `ServerChatEvent`: decora il corpo del messaggio, non il nome (l'affermazione precedente "il messaggio contiene già il display name" era errata);
- chiarita la compatibilità Vault/EssentialsX (nessuna registrazione diretta; bridge opzionale; scelta di una sola fonte chat).

Fonti:
- https://github.com/neoforged/NeoForge/blob/1.21.11/src/main/java/net/neoforged/neoforge/event/entity/player/PlayerEvent.java
- https://github.com/neoforged/NeoForge/blob/1.21.11/src/main/java/net/neoforged/neoforge/event/ServerChatEvent.java
- https://github.com/neoforged/NeoForge/blob/1.21.11/patches/net/minecraft/world/entity/player/Player.java.patch
- https://github.com/neoforged/NeoForge/blob/1.21.11/patches/net/minecraft/server/network/ServerGamePacketListenerImpl.java.patch
- https://github.com/H1lkaaaGD/Minecraft_1.21.11_Source (`ChatType.java`, `PlayerChatMessage.java`, `EntityRenderer.java`, `PlayerTeam`/`Player.getDisplayName`)

## 8. Riordino e incoerenze della bozza

- Sezione "Comandi admin" e "Persistenza" avevano entrambe numero 7 → rinumerate.
- `integration.luckperms` in architettura vs config senza → rimosso.
- Deliverable Fase 2 e test Fase 6 citavano ancora LuckPerms → corretti.
- "Player vanilla entra" semplificato → precisato che il client non deve avere *questa* mod ma deve rispettare i requisiti del server.
- Aggiunta la sezione `interaction` mancante nella lista config di architettura.
- Aggiunta la struttura `interaction/InteractionManager` nel repository (più `prefix/TextParser` in README).
- Chiarita la semantica di `perms.firstJoinOnly`: `true` usa il flag `serverwelcome:initialized` (vero primo ingresso), `false` fa "ensure group" su `serverwelcome:group` mancante. Prima le due opzioni erano descritte in modo quasi identico.
- Chiarito che `welcome.delayTicks` ritarda l'intera sequenza join (gruppo → prefisso → dialog) e che il task va annullato se il player esce prima.
- Definito il comportamento di `reload` (riapplica il prefisso ai player online) e di `group set` / `prefix set|clear` (refresh immediato del player).
- Esplicitato il fallback di `{rank}` quando il player non ha gruppo o `perms.enabled=false` (`defaultGroup`).
- Aggiunta la sezione "Mod solo server" con la negoziazione dei canali payload e la rimozione di `displayTest`.
- Chiarito che il nametag sopra la testa è coperto solo da `prefix.mode = "scoreboard"`; la modalità `events` copre tab list (`TabListNameFormat`) e nome/corpo in chat e messaggi server (`NameFormat`; `ServerChatEvent` solo per il corpo).
- Corretto il ruolo di `ServerChatEvent` e `NameFormat` alla luce dei sorgenti 1.21.11 (il nome mittente della chat viene da `ChatType.bind(..., player.getDisplayName())`, non dal contenuto di `ServerChatEvent`).
- Aggiunta in `ARCHITETTURA_TECNICA.md` §5.1 la precisazione su `serverwelcome:initialized` quando il gruppo esiste già al primo join.

## 9. Punti che restano da verificare in fase di implementazione

- Comportamento esatto di `ActionButton` con `Optional.empty()` (chiusura del dialog): confermare a runtime; fallback `NoticeDialog.DEFAULT_ACTION`.
- Effettiva necessità di `refreshDisplayName()` / `refreshTabListName()` dopo il cambio prefisso in modalità `events`.
- Presenza e versione di Vault / EssentialsX Chat compatibili con ArcLight 1.21.11 sullo stack reale.
- Eventuale desync residuo lato client sulle interazioni cancellate solo lato server.
- Valore reale di `compatibility.forward-permission` sul server di produzione.
- Join di un client senza questa mod dopo l'integrazione con ArcLight: atteso OK perché non viene registrato alcun payload (da confermare in Fase 7).
- ~~Che `ModConfigSpec` di NeoForge 21.11 gestisca o meno `[[perms.groups]]` come array di tabelle~~ → **risolto in Fase 1**: `ModConfigSpec` 21.11.42 non supporta gli array di tabelle; i gruppi sono nel file separato `config/serverwelcome-groups.toml` letto con NightConfig 3.8.3 (dettagli §10).
- Resa effettiva della chat in modalità `events` su ArcLight (con e senza plugin chat): il nome mittente dovrebbe arrivare da `NameFormat` via `ChatType.bind`, il corpo da `ServerChatEvent`; verificare che `NameFormat` non venga sovrascritto lato client o da plugin.
- Nametag in modalità `scoreboard` su client 1.21.11 reale: confermare che il team prefix compaia sopra la testa come previsto.

## 10. Verifiche di implementazione — Fase 1 (29 dicembre 2026)

Ambiente: NeoForge 21.11.42 / Minecraft 1.21.11 / FML 10.0.36 / NightConfig 3.8.3 / Java 21.0.13.1.

### 10.1 `ModConfigSpec` e gruppi

- **Nessun supporto agli array di tabelle**: `ModConfigSpec.Builder` offre `define`, `defineList`/`defineListAllowEmpty` (solo liste semplici), `defineEnum`, `defineInList`, `defineInRange`. I gruppi (`[[perms.groups]]`) sono quindi in `config/serverwelcome-groups.toml`, letto/scritto con NightConfig 3.8.3 (`TomlParser`, già nel classpath NeoForge). File separato confermato la scelta corretta.
- **Bug/trappola `defineInList` + `List.of`**: in NeoForge 21.11.42 `Builder.defineInList(path, default, collection)` valida con `collection::contains`. Alla creazione del file (o quando la chiave manca) il valore letto è `null` e `correct()` chiama `test(null)`: con una lista immutabile di `List.of(...)` questo lancia `NullPointerException` (`ImmutableCollections$List12.indexOf(null)` → `Objects.requireNonNull`) e fa fallire l'avvio del server (`Failed to wait for future Config loading`, NPE in `ModConfigSpec$ValueSpec.test`). Soluzione adottata: passare a `defineInList` una lista che tollera `contains(null)` (qui `Collections.unmodifiableList(Arrays.asList("scoreboard", "events"))`). Vale per qualunque `defineInList` con `List.of`.
- **Reload di FML**: `serverwelcome-common.toml` viene ricaricato automaticamente dal watcher di FML alla modifica del file; `ModConfigEvent.Loading`/`Reloading` arrivano sul mod bus. **`Reloading` viene inviato dal thread `FileWatcher-1-thread-1`, non dal thread server**: in Fase 3 il refresh del prefisso dovrà essere schedulato sul thread server. `ModConfig` non espone un reload pubblico per singola config; `/serverwelcome reload` rilegge solo `serverwelcome-groups.toml` e rivalida.
- **Validazione e fallback**: TOML non valido → il file non viene sovrascritto, i gruppi precedenti restano attivi, errore restituito in chat/console; id mancanti/duplicati, displayName non validi e permessi non stringa vengono ignorati con avviso; `perms.defaultGroup` inesistente segnalato come warning (sia al caricamento sia al reload e all'hot reload).
- **`ConfigValue.get()` prima del load**: lancia eccezione; `ConfigManager` non legge valori nel costruttore della mod ma solo negli eventi `ModConfigEvent` o a server avviato.

### 10.2 API Minecraft 1.21.11 cambiate rispetto alle versioni precedenti

- `CommandSourceStack.hasPermission(int)` non esiste più: usare `source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)` (oppure `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` come `requires` di Brigadier).
- `ServerPlayer.getServer()` non esiste (sul `ServerPlayer`): usare `player.level().getServer()`.
- `ResourceKey.location()` è stato rinominato `identifier()`.
- `ServerTickEvent.Post` ha `getServer()`; usato per la coda dei join pendenti (`JoinScheduler`).

### 10.3 Test runtime Fase 1 (server dev + client dev)

- `gradlew build` OK → `build/libs/serverwelcome-0.1.0.jar`.
- `gradlew runServer` con `run/server.properties` (`server-port=25565`, `online-mode=false`, `enable-rcon=true`, `rcon.port=25576`): generati `run/config/serverwelcome-common.toml` e `run/config/serverwelcome-groups.toml`; log: `Gruppi caricati (2): member, vip`, `Configurazione caricata: ...`, `Done (...)!`.
- `/serverwelcome reload` via RCON:
  - file gruppi valido → `Configurazione ricaricata: 2 gruppi (member, vip); debug=off.`;
  - file gruppi con TOML non valido → `Reload fallita: ... (gruppi precedenti mantenuti...)`, file non modificato, gruppi precedenti attivi;
  - file gruppi con id duplicato, permesso non stringa e gruppo senza id → 4 gruppi caricati (member, vip, builder, helper) e 3 avvisi in console;
  - sottocomandi scheletro (`welcome`, `group get/set`, `prefix set/clear`) → messaggio "non ancora implementato (Fase N)".
- Hot reload `serverwelcome-common.toml`: modifica di `integration.debug=false→true` e `perms.defaultGroup="member"→"ghost"` → `Configurazione ricaricata: ... debug=true` e warning `Config: perms.defaultGroup='ghost' non esiste in serverwelcome-groups.toml`; ripristino → `debug=false`.
- Join con client dev reale (`gradlew runClient`, username `Dev`, connessione automatica con `--quickPlayMultiplayer 127.0.0.1:25565`, cartella `run-client/` separata da `run/`): log server `Join di Dev: pipeline schedulata tra 20 tick (delayTicks=20)` e, dopo 1 s, `Pipeline join eseguita per Dev (attesa 20 tick, richiesti 20)`. Con `delayTicks=200`, kick prima della scadenza → `Dev è uscito prima della pipeline join: task annullato` e nessuna esecuzione della pipeline.
- Il client dev non carica la mod (`@Mod(dist = DEDICATED_SERVER)`): conferma che un client senza la mod si connette senza errori di negoziazione canali.

## 11. Verifiche di implementazione — Fase 2 (29 dicembre 2026)

Ambiente: NeoForge 21.11.42 / Minecraft 1.21.11 / Java 21.0.13.1.

### 11.1 API verificate

- **Permessi vanilla 1.21.11**: `Player.hasPermissions(int)` non esiste più; il controllo OP level 2 è `player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)` (`PermissionLevel.GAMEMASTERS`, id 2). `CommandSourceStack.permissions()` espone il `PermissionSet` del source (console = tutti, player = `server.getProfilePermissions(...)`).
- **PermissionAPI / PermissionNode**: `PermissionAPI.initializePermissionAPI()` (chiamata da `ServerLifecycleHooks` all'avvio del server, subito dopo `Done`) invia `PermissionGatherEvent.Handler` e `PermissionGatherEvent.Nodes` su `NeoForge.EVENT_BUS` (game bus). Il costruttore `new PermissionNode<>(modId, nodeName, ...)` antepone `modId + "."`; il costruttore ha varargs generici (`PermissionDynamicContextKey...`), quindi la chiamata senza contesti genera un warning "unchecked" soppresso in `PermissionNodes.create`. `PermissionAPI.getPermission` lancia NPE se `activeHandler == null` e `UnregisteredPermissionException` se il nodo non è registrato: `PermissionManager.queryPermissionApi` verifica `getActivePermissionHandler() != null` e cattura `RuntimeException` con warning e risultato `false`.
- **Persistent data 1.21.11 e respawn**: `CompoundTag.getString`/`getBoolean` restituiscono `Optional`; usati `getString`, `getBooleanOr`, `putString`, `putBoolean`. Il tag è salvato nel playerdata come `NeoForgeData` (verificato leggendo `world/playerdata/<uuid>.dat`, gzip NBT, con un editor NBT di test e via `/data get entity <player> NeoForgeData`). **Scoperta**: `ServerPlayer.restoreFrom` (chiamato da `PlayerList.respawn` su morte e uscita dall'End) copia al nuovo `ServerPlayer` solo il sotto-compound `PlayerPersisted` (`Player.PERSISTED_NBT_TAG`) di `getPersistentData()`, non le chiavi alla radice. Con la prima implementazione (chiavi `serverwelcome:*` alla radice) un respawn durante i test ha perso i dati: il file `.dat` risultava con `NeoForgeData: {}` e al join successivo il gruppo era mancante. **Correzione**: tutte le chiavi della mod sono salvate dentro `getPersistentData().getCompound("PlayerPersisted")` (`InternalGroups.persistedDataOrCreate`); verificato con morte + respawn che gruppo e flag sopravvivono. Nota 1.21.11: i gamerule sono namespacizzati (`gamerule minecraft:immediate_respawn true`; `doImmediateRespawn` non è più accettato). Il comando vanilla `/data` **non** può modificare i dati dei player ("Unable to modify player data"): per simulare `initialized`/`group` mancanti nei test il file `.dat` è stato modificato offline a player disconnesso.
- **Command tree del client**: il server valuta `requires(...)` sul `CommandSourceStack` del player quando invia il command tree. Con `Dev` deop + gruppo `member` il log debug mostra `Permesso serverwelcome.admin per Dev: PermissionAPI -> false` prima della schedulazione della pipeline e `/serverwelcome` non compare tra i comandi del player; con OP o gruppo con `serverwelcome.admin` il comando passa.
- **Registrazione nodi**: log di avvio `PermissionNode registrati: serverwelcome.admin, serverwelcome.bypass.interaction`; nessuna eccezione su join/comandi.

### 11.2 Test runtime Fase 2 (server dev + client dev reale)

> I test sotto sono stati eseguiti con le chiavi alla radice di `NeoForgeData`; dopo la correzione per il respawn descritta in §11.1 le chiavi sono in `NeoForgeData.PlayerPersisted` e join, salvataggio e respawn sono stati riverificati (ultimo punto).

- `gradlew build` OK. Primo join di `Dev` (nessun dato persistente) → log `Join di Dev: assegnato gruppo interno 'member' (Novizio) [primo ingresso]`; `/data get entity Dev NeoForgeData` → `{"serverwelcome:initialized": 1b, "serverwelcome:group": "member"}` (ora in `NeoForgeData.PlayerPersisted`).
- `/serverwelcome group set Dev vip` → `member -> vip (VIP)`, dati aggiornati; secondo `group set Dev vip` → "era già 'vip'". `group get Dev` → `vip (VIP) [inizializzato: sì]` + `Permessi (1): serverwelcome.bypass.interaction`; gruppo `nonexistent` → errore con elenco `member, vip`.
- Rejoin di un player già inizializzato (gruppo `vip`) → `gruppo interno 'vip' mantenuto (player già inizializzato)`; dati invariati.
- `initialized` rimosso dal `.dat` (gruppo `vip` presente) → rejoin: `gruppo interno 'vip' mantenuto (primo ingresso, gruppo già presente)` e flag `initialized` rimarcato `1b` (gruppo non sovrascritto).
- `group` rimosso dal `.dat` (`initialized=1b`) con `firstJoinOnly=true` → rejoin: `nessun gruppo interno (player già inizializzato)`, dati ancora `{"serverwelcome:initialized": 1b}`.
- `perms.firstJoinOnly=false` (hot reload FML) con gruppo mancante → rejoin: `assegnato gruppo interno 'member' (Novizio) [ensure group]`; ripristinato `firstJoinOnly=true`.
- Gruppo salvato `ghost` (non definito) → rejoin: warning `gruppo interno 'ghost' mantenuto ma non definito in serverwelcome-groups.toml (player già inizializzato)`, nessun permesso; `group get` lo segnala; `group set Dev member` lo riporta a un gruppo valido.
- `perms.defaultGroup="ghost"` (hot reload + warning `Config: perms.defaultGroup='ghost' non esiste...`), dati player assenti → rejoin: warning `gruppo mancante ma perms.defaultGroup='ghost' non esiste...: nessun gruppo assegnato`, dati ancora `{}` (`initialized` non marcato); ripristinato `defaultGroup="member"` → rejoin: `assegnato gruppo interno 'member' (Novizio) [primo ingresso]`.
- Autorizzazione (con `integration.debug=true`, log `[debug] Permesso ...`):
  - `Dev` OP level 4 (gruppo `member`) → `concesso da OP level 2` → `admin=true, bypassInteraction=true`;
  - `deop Dev` (gruppo `member`) → `PermissionAPI -> false` per entrambi i nodi → `admin=false, bypassInteraction=false` e `/serverwelcome` escluso dal command tree del client;
  - `vip` con `permissions = ["serverwelcome.bypass.interaction", "serverwelcome.admin"]` + `/serverwelcome reload` + `group set Dev vip` (ancora deopped) → `concesso dal gruppo interno 'vip'` → `admin=true, bypassInteraction=true`.
- Persistenza: dati in `NeoForgeData` nel file playerdata, sopravvissuti al restart del server (nuovo avvio con `gradlew runServer`: gruppo `member` mantenuto al rejoin).
- **Respawn (morte), dopo la correzione `PlayerPersisted`**: `gamerule minecraft:immediate_respawn true` + `kill Dev` → il client reinvia la respawn, il server crea un nuovo `ServerPlayer`; `data get entity Dev NeoForgeData` → `{PlayerPersisted: {"serverwelcome:initialized": 1b, "serverwelcome:group": "vip"}}` (solo `PlayerPersisted`) e `group get Dev` → `vip (VIP) [inizializzato: sì]`; ripetuto con `kill` mentre online (health 20.0 dopo il respawn) → gruppo `vip` ancora presente. Dopo `save-all flush` il file `.dat` contiene `NeoForgeData: Compound(PlayerPersisted=Compound(serverwelcome:initialized=Byte(1), serverwelcome:group=String('member')))`. Gamerule riportato a `false`.
- Ripristino stato dev: `vip` senza `serverwelcome.admin`, `Dev` di nuovo OP e gruppo `member`, `debug=false`, config ai valori predefiniti, gamerule `minecraft:immediate_respawn=false`.
- **`forward-permission`**: non verificabile nel workspace (server ArcLight non disponibile). Il ramo `PermissionAPI` è stato esercitato sul `neoforge:default_handler`; i test con `forward-permission` `true`/`false`/`reverse` restano in Fase 7 (`RISCHI_E_TEST.md`).

## 12. Verifiche di implementazione — Fase 3 (29 dicembre 2026)

Ambiente: NeoForge 21.11.42 / Minecraft 1.21.11 / Java 21.0.13.1.

### 12.1 API e comportamenti verificati

- **Scoreboard / team**: `MinecraftServer.getScoreboard()` restituisce `ServerScoreboard`; il metodo del team è `PlayerTeam#setPlayerPrefix(Component)` (non `setPrefix`). `Scoreboard.addPlayerTeam(name)` restituisce il team esistente con un warning se già presente: controllare prima `getPlayerTeam(name)`. `addPlayerToTeam` rimuove automaticamente il player dall'eventuale team precedente; `removePlayerFromTeam(player, team)` richiede che il player sia in quel team. `ServerScoreboard` trasmette i pacchetti (`ClientboundSetPlayerTeamPacket`) su creazione/modifica/aggiunta/rimozione. Il nome team `sw_<uuid>` (39 caratteri) è accettato.
- **`Player.getDisplayName()` e cache**: il nome lato server è cacheato in `Player.displayname` (calcolato via `PlayerEvent.NameFormat`, default = `player.getName()` = username) e avvolto da `PlayerTeam.formatNameForTeam(team, displayname)`: in modalità `scoreboard` il prefisso del team appare nel display name lato server (verificato: risposta di `/data get entity Dev ...` → `[VIP] Dev has ...`) e quindi in chat/join/morti. `Player.refreshDisplayName()` ricalcola la cache.
- **Tab list**: `ServerPlayer.getTabListDisplayName()` è cacheato (`hasTabListName`); `PlayerEvent.TabListNameFormat` parte con `displayName == null` (default vanilla); `ServerPlayer.refreshTabListName()` rifà l'evento e trasmette `ClientboundPlayerInfoUpdatePacket(UPDATE_DISPLAY_NAME)` se cambiato. In `scoreboard` il client applica il prefisso del team al nome in tab list.
- **`ServerChatEvent`**: `getMessage()` restituisce un `Component` (corpo decorato, senza nome mittente); `setMessage(Component)`. Registrato sul game bus; usato solo con `mode = "events"` e `applyToChat = true`.
- **Cambio modalità e doppi prefissi**: passando da `events` a `scoreboard` le cache `displayname`/`tabListDisplayName` vanno ricalcolate (`refreshDisplayName()`/`refreshTabListName()`), altrimenti il vecchio prefisso da evento resta sommato a quello del team; `PrefixManager.applyScoreboard`/`applyEvents`/`removePrefix` lo fanno e puliscono il team `sw_<uuid>` quando si esce dalla modalità scoreboard.
- **Thread (hot reload)**: `ModConfigEvent.Reloading` arriva da `FileWatcher-1-thread-1`; `PrefixManager.refreshAllScheduled()` usa `ServerLifecycleHooks.getCurrentServer()` e `server.execute(...)` se non è già sul thread server. Verificato: log `[Server thread] ... Prefisso riapplicato ai player online: N`.
- **Logger e `§`**: il logger (Log4j/FML) rimuove i codici sezione `§` dal messaggio: `LOGGER.info("... '{}'", "§6[VIP] §f")` scrive `'[VIP] '`. Per log leggibili `TextParser.toLogText` sostituisce `§` con `&` (`testo='&6[VIP] &f'`). I dati persistiti e i `Component` restano con i colori corretti.
- **Chat e `§`**: la chat vanilla non accetta `§` digitabile; `TextParser.parseLegacy` accetta sia `§` sia `&` (codici `0-9`, `a-f`, `k-o`, `r`, anche maiuscoli; codici non validi restano letterali). Verificato con override `§6[Test] §f` (via RCON) e `&6[Capo] &f` (via RCON/chat).
- **Placeholder**: `TextParser.applyPlaceholders` sostituisce `{player}`/`{rank}` in un solo passaggio (`Matcher.appendReplacement` con `quoteReplacement`), applicato a `prefix.format` e anche agli override.

### 12.2 Test runtime Fase 3 (server dev + client reale, `integration.debug=true`)

- Join di `Dev` (gruppo `vip`, override `§6[Test] §f` rimasto da test precedenti) → log `Join di Dev: prefisso applicato (mode=scoreboard, rank=VIP, testo='&6[Test] &f')`, team `sw_380df991-f603-344c-a090-369bad2a924a` in `team list`; risposta `/data get` con prefisso `[Test] Dev has ...`.
- `/serverwelcome prefix clear Dev` → override rimosso, testo `&6[VIP] &f`; secondo `clear` → "non aveva un prefisso personalizzato".
- `/serverwelcome group set Dev member` → refresh immediato, testo `&6[Novizio] &f`; `/serverwelcome prefix set Dev &d[{rank}] &7{player} &f` → testo `&d[Novizio] &7Dev &f`; `/serverwelcome group set Dev vip` → testo `&d[VIP] &7Dev &f` (l'override conserva `{rank}`).
- Comando `prefix set` eseguito dal player in chat (`/serverwelcome prefix set Dev cappella`) → log `Comando prefix set di Dev: override prefisso di Dev impostato ('cappella', ...)`, prefisso aggiornato.
- Persistenza override: dopo kick e nuovo join, log `prefisso applicato ... testo='&d[VIP] &7Dev &f'`; `/data get entity Dev NeoForgeData.PlayerPersisted` → `{"serverwelcome:initialized": 1b, "serverwelcome:prefix": "...", "serverwelcome:group": "vip"}`.
- `prefix.customOverridesEnabled=false` (hot reload) → `Prefisso riapplicato ai player online: 1`, testo `&6[VIP] &f` (override ignorato) e `prefix set` → `Gli override del prefisso sono disabilitati...`; ripristino `true` → override riapplicato.
- `prefix.mode = "events"` + `applyToChat = true` (hot reload) → log su `[Server thread]` `mode=events ... (tabList=true, displayName=true, chat=true, override=...)`, warning `Config: prefix.applyToDisplayName e prefix.applyToChat sono entrambi true...`, `team list` → `There are no teams`, risposta `/data get` ancora `[VIP] Dev has ...` (prefisso via `NameFormat`, senza team). Ripristino `applyToChat = false` (nessun warning).
- Ritorno `mode = "scoreboard"` → team ricreato, refresh `mode=scoreboard`, risposta `/data get` con un solo prefisso (`[VIP] Dev has ...`).
- `prefix.enabled=false` (hot reload) → `Prefisso Dev: rimosso (prefix.enabled=false)`, `team list` vuoto, risposta `/data get` senza prefisso; ripristino `true` → team ricreato.
- `/serverwelcome reload` con `displayName = "Very Important"` per `vip` → log `Prefisso Dev: ... rank='Very Important' ... testo='&d[Very Important] &7Dev &f'` + `Prefisso riapplicato ai player online: 1`; ripristino `VIP` + reload → `&d[VIP] &7Dev &f`.
- Logout (`kick Dev`) → `team list` → `There are no teams` (team rimosso dal cleanup).
- Stato finale: `Dev` gruppo `member`, nessun override, prefisso `[Novizio]` (team `sw_380df991-...`), `debug=false`, config e gruppi ai valori predefiniti; file `.dat` con `NeoForgeData: Compound(PlayerPersisted=Compound(serverwelcome:initialized=Byte(1), serverwelcome:group=String('member')))`.
- Non verificati automaticamente (da provare sul client a schermo): resa visiva di tab list/nametag/chat, riga di chat con `ServerChatEvent` (`applyToChat = true`), doppio prefisso con plugin chat/scoreboard (Fase 7).

## 13. Verifiche di implementazione — Fase 4 (29 dicembre 2026)

Ambiente: NeoForge 21.11.42 / Minecraft 1.21.11 / Java 21.0.13.1.

### 13.1 API dialog verificate

- `NoticeDialog` è un record `(CommonDialogData common, ActionButton action)`; `NoticeDialog.DEFAULT_ACTION` usa `new ActionButton(new CommonButtonData(CommonComponents.GUI_OK, 150), Optional.empty())`: `Optional.empty()` come azione del pulsante è lo schema vanilla (nessuna azione server).
- `ActionButton` è un record `(CommonButtonData button, Optional<Action> action)`; `CommonButtonData` è `(Component label, Optional<Component> tooltip, int width)` con costruttore comodo `(Component, int)` e `DEFAULT_WIDTH = 150`; `PlainMessage` è `(Component contents, int width)` con `DEFAULT_WIDTH = 200`; `CommonDialogData` è `(Component title, Optional<Component> externalTitle, boolean canCloseWithEscape, boolean pause, DialogAction afterAction, List<DialogBody> body, List<Input> inputs)`.
- `DialogAction`: `CLOSE`, `NONE`, `WAIT_FOR_RESPONSE`; `CommonDialogData` valida che con `pause=true` `afterAction` riattivi il gioco; usati `pause=false` e `afterAction=CLOSE`.
- `ServerPlayer.openDialog(Holder<Dialog>)` invia `ClientboundShowDialogPacket`; `Dialog.STREAM_CODEC` (`ByteBufCodecs.holder`) supporta gli holder diretti (`DIRECT_HOLDER_ID = 0`): `Holder.<Dialog>direct(new NoticeDialog(...))` funziona (nessun errore lato client).
- I testi del dialog sono `Component` con colori legacy (`TextParser.parseLegacy`) e placeholder `{player}`, `{server}` (`TextParser.applyPlaceholders(template, Map)`); i placeholder senza valore restano letterali.
- Debug log: `Component.getString()` restituisce il testo senza stili → usato per loggare title/body/button risolti.

### 13.2 Comando `group displayname` (modifica file TOML)

- Il comando modifica `config/serverwelcome-groups.toml` con un edit riga per riga delle tabelle `[[perms.groups]]` (individua il blocco con `id` uguale, sostituisce la riga `displayName = ...` o la inserisce dopo `id`), preservando commenti, ordine e altri gruppi; supporta `id` tra doppi apici o apici singoli e fa l'escape TOML del nuovo `displayName` (`\`, `"`, newline, caratteri di controllo).
- Dopo la scrittura il file viene riletto con `GroupsConfig.loadOrCreate`; se la rilettura fallisce viene ripristinato il backup byte-per-byte e restano attivi i gruppi precedenti. Formati diversi dallo schema `[[perms.groups]]` per gruppo → errore con richiesta di modifica manuale.
- Il nuovo `displayName` viene usato subito da `PrefixManager.refreshAll(server)` (log `[debug] Prefisso Dev: ... rank='Membro' ... testo='&d[Membro] &7Dev &f'`, `Prefisso riapplicato ai player online: 1`).

### 13.3 Test runtime Fase 4 (server dev + client reale)

- Primo join con `welcome.firstJoinOnly=true` e nessun flag `welcomed` → `[debug] Dialog di benvenuto per Dev: title='Benvenuto su Server ArcLight!', body='Ciao Dev, buona avventura!', button='Continua'` + `Join di Dev: dialog di benvenuto inviato (primo ingresso)`; `data get entity Dev NeoForgeData.PlayerPersisted` → `serverwelcome:welcomed: 1b`; nessun errore nel log client.
- `/serverwelcome welcome Dev` (RCON) → `Dialog di benvenuto inviato a Dev.` + log `Dialog di benvenuto inviato manualmente a Dev`.
- `/serverwelcome group displayname member Membro` → `Nome visualizzato del gruppo 'member' cambiato: 'Novizio' -> 'Membro'. Prefisso aggiornato per i player online.`; file aggiornato (`displayName = "Membro"`, commenti intatti); `group get Dev` → `member (Membro)`; debug prefisso `rank='Membro'`, `testo='&d[Membro] &7Dev &f'`. Ripristino `Novizio` → `rank='Novizio'`.
- Errori: gruppo `ghost` → `gruppo 'ghost' inesistente (disponibili: member, vip)`; stesso nome → `ha già nome visualizzato`; 65 caratteri → `troppo lungo (massimo 64 caratteri)`.
- Comando `group displayname` provato dal player in chat (`Comando group displayname di Dev: gruppo 'member' rinominato da 'Novizio' a 'Frocio'`) → prefisso aggiornato a `&d[Frocio] &7Dev &f`.
- `welcome.firstJoinOnly=false` (hot reload) + kick/rejoin → `dialog di benvenuto inviato (firstJoinOnly=false)`; `welcome.enabled=false` (hot reload) + kick/rejoin → `[debug] Join Dev: welcome.enabled=false, dialog non inviato` (nessun invio); ripristino `enabled=true`, `firstJoinOnly=true`, `debug=false` + rejoin → `dialog di benvenuto non inviato (già accolto, firstJoinOnly=true)`.
- Stato finale: `Dev` online come `[Frocio] Dev` (displayName `Frocio` impostato dal player in chat, gruppo `member`, nessun override, `welcomed=1b`, `initialized=1b`), `debug=false`, resto della config ai valori predefiniti.
- Non verificati automaticamente: chiusura del dialog con pulsante/ESC e assenza di blocco del gioco (da confermare a schermo), fallback chat (implementato, non forzato).

## 14. Verifiche di implementazione — Fase 5 (29 dicembre 2026)

Ambiente: NeoForge 21.11.42 / Minecraft 1.21.11 / Java 21.0.13.1.

### 14.1 API e comportamenti verificati

- **Eventi**: `PlayerInteractEvent.RightClickBlock` (`getLevel()`, `getPos()`, `getHand()`, `setCanceled`, `setCancellationResult(InteractionResult)`), `EntityInteract`/`EntityInteractSpecific` (`getTarget()`, `getHand()`, `setCancellationResult`; il metodo non è sulla classe base ma sui sottotipi). `BlockEvent.BreakEvent` (`getPlayer()`, `getState()`, `getLevel()`, `getPos()`, server-only), `AttackEntityEvent` (`getTarget()`, `getEntity()`). Tutti sul game bus via `NeoForge.EVENT_BUS.addListener`.
- **Entità: quale evento scatta**: sul server `ServerGamePacketListenerImpl.handleInteract` invoca `EntityInteractSpecific` quando `ServerboundInteractPacket` porta la posizione locale (es. item frame), altrimenti `Player.interactOn` → `CommonHooks.onInteractEntity` → `EntityInteract`: un solo evento per click (nessun doppione da questi due eventi); entrambi sono gestiti.
- **`InteractionResult.FAIL`** (`InteractionResult.Fail`): `setCancellationResult(FAIL)` ferma la pipeline (nessuna interazione vanilla: il letto non si usa, il frame non ruota) e la predizione del client.
- **Registri 1.21.11**: `Identifier.tryParse(String)` (namespace `minecraft` implicito se manca `:`); `BuiltInRegistries.BLOCK`/`ENTITY_TYPE` (`getKey(T)` → `Identifier`, `containsKey(Identifier)`); tag: `BuiltInRegistries.BLOCK.getTags()` → stream di `HolderSet.Named<Block>` con `key().location()`, match con `TagKey.create(Registries.BLOCK, id)` e `BlockState.is(TagKey<Block>)`; `EntityType` di un'entità: `target.getType()`; `GameType`: `ServerPlayer.gameMode()`.
- **Brigadier e `:`**: `StringArgumentType.word()` e `string()` non accettano `:` in un valore non virgolettato (`Expected whitespace to end one argument, but found trailing data` su `minecraft:chest`); con `string()` servirebbero le virgolette. Per accettare `minecraft:chest`, `#minecraft:beds`, `*_door` senza virgolette si usa `StringArgumentType.greedyString()` come ultimo argomento (le stringhe con spazi vengono poi rifiutate dalla validazione).
- **Config da comando (`serverwelcome-common.toml`)**: `ModConfigSpec.ConfigValue.set(value)` aggiorna il `CommentedConfig` caricato e la cache; `ModConfigSpec.save()` → `LoadedConfig.save()` scrive il file con `ConfigTracker.writeConfig` (commenti e altre chiavi preservati: verificato sul file) e invia `ModConfigEvent.Reloading` sul thread chiamante; il watcher FML emette poi un secondo `Reloading` (innocuo: seconda riga di log e refresh prefisso). Da qui l'effetto immediato delle nuove regole.
- **Generici**: `INTERACTION_BLOCKED_BLOCKS.get()` è `List<? extends String>`: `InteractionRules.matchesBlock/matchesEntity` accettano `Collection<? extends String>`.

### 14.2 Test runtime Fase 5 (server dev, `integration.debug=true`)

- Comandi (da RCON): `interaction list` → flag + `Blocchi bloccati (2): minecraft:barrel, #minecraft:beds` + `Entità bloccate (2): minecraft:item_frame, minecraft:glow_item_frame` + messaggio.
- `interaction block add minecraft:chest` → aggiunto e scritto in `serverwelcome-common.toml` (`blockedBlocks = ["minecraft:barrel", "#minecraft:beds", "minecraft:chest"]`, commenti/altre chiavi intatti); `block add chest` → `già bloccato: 'minecraft:chest'`; `block add minecraft:bed` → `Blocco/tag sconosciuto: 'minecraft:bed'`; `block add #minecraft:shulker_boxes` e `*_door` → aggiunti; `block add not@valid` → `Valore non valido...`; `block add #minecraft:not_a_tag` → `Blocco/tag sconosciuto: '#minecraft:not_a_tag'`; `block remove chest` → rimuove `minecraft:chest`; `block remove minecraft:nonexistent` → errore con lista attuale; rimosse le voci di prova (`#minecraft:shulker_boxes`, `*_door`) → lista ai valori predefiniti.
- Entità: `entity add minecraft:armor_stand` → aggiunto; `entity add armor_stand` → già bloccato; `entity add minecraft:notreal` → `Entità sconosciuta: 'minecraft:notreal'`; `entity add #minecraft:beds` → `Valore non valido...`; `entity add *_frame` → aggiunto; `entity remove armor_stand` / `*_frame` → rimossi; `entity remove minecraft:nonexistent` → errore con lista. File e liste riportati ai valori predefiniti.
- Permessi/bypass: `Dev` deoppato (`ops.json` → `[]`) e spostato nel gruppo `admin` (`serverwelcome.admin`, aggiunto solo nel file dev): al deop log `Permesso serverwelcome.admin per Dev: concesso dal gruppo interno 'admin'` (comando ancora nel command tree); al join `[debug] Join Dev: permessi effettivi -> admin=true, bypassInteraction=false`.
- **Click reali dal client di test** (item forniti con `/give`: barrel, chest, white_bed, item_frame, glow_item_frame), tutti con `Dev` sopravvivenza, non OP, senza bypass:
  - letto bianco → `Interazione bloccata: Dev -> blocco minecraft:white_bed (hand=MAIN_HAND, FAIL)`;
  - item frame → `Interazione bloccata: Dev -> entità minecraft:item_frame (hand=MAIN_HAND, FAIL)` e off-hand bloccata con `FAIL` (nessuna seconda notifica, il messaggio parte solo da `MAIN_HAND`);
  - glow item frame → `Interazione bloccata: Dev -> entità minecraft:glow_item_frame (hand=MAIN_HAND, FAIL)`;
  - barile → `Interazione bloccata: Dev -> blocco minecraft:barrel (hand=MAIN_HAND, FAIL)`;
  - per ogni blocco il log mostra `Permesso serverwelcome.bypass.interaction per Dev: PermissionAPI -> false`.
- Non verificati automaticamente: creative/spectator/adventure, secondo colore di letto, match wildcard con click, `preventBreakingBlockedBlocks`/`preventAttackingBlockedEntities`, bypass positivo con gruppo `vip`, messaggio in chat con `actionBar=false`, hopper/redstone/villager.

## 15. Verifiche di implementazione — Fase 6 (29 dicembre 2026)

Ambiente: NeoForge 21.11.42 (FML 10.0.36) / Minecraft 1.21.11 / Java 21.0.13.1. Versione mod 0.6.0.

### 15.1 Localizzazione IT/EN

- **Lingua del client lato server**: `ServerPlayer#getLanguage()` restituisce il codice inviato dal client (`ClientInformation.language()`, salvato da `updateOptions`; default `en_us`); `run-client/options.txt` aveva `lang:en_us` → client di test in inglese.
- **Selezione**: `text/Lang.of(code)` → `EN` per `en`, `en_*`, `en-*`; altrimenti `IT`. `Lang.forPlayer(player)` per dialog e messaggi; `Lang.forSource(source)` per i comandi (console/command block → `IT`; `execute as <player>` usa la lingua del player perché `source.getPlayer()` è il player).
- **Configurabili**: `[welcome] titleEnglish/bodyEnglish/buttonEnglish` e `[interaction] messageEnglish` (se vuoti → varianti base). FML ha aggiunto automaticamente le nuove chiavi al file esistente al primo avvio.
- **Messaggi comandi**: `text/Messages.tr(lang, key, args...)` con tabella IT/EN e `String.format` (`Locale.ROOT` per EN, `Locale.ITALIAN` per IT). I log del server restano in italiano.
- **Nessuna chiave `translatable`/resource pack**: il client non ha la mod, i testi arrivano già risolti nella lingua scelta.

### 15.2 Audit sicurezza comandi

- Tutti i sottocomandi sono registrati come figli di `Commands.literal("serverwelcome").requires(ServerWelcomeCommands::canAdmin)`: Brigadier valuta il `requires` del nodo radice per ogni comando completo e per il command tree inviato al client.
- `canAdmin(source)`: `source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)` (console = tutti, command block/OP level 2) oppure `player != null && PermissionManager.canAdmin(player)` (gruppo interno `serverwelcome.admin` → OP level 2 → `PermissionAPI`).
- Unico punto di modifica in gioco di config/gruppi/prefissi/restrizioni: i comandi sopra (i file `serverwelcome-common.toml`/`serverwelcome-groups.toml` sono su disco, non modificabili dal client). `/data` non può modificare dati dei player.
- Test: `Dev` deoppato (`ops.json` `[]`) con gruppo `member` (nessun `serverwelcome.admin`): al login il server valuta `canAdmin` per il command tree → log `[debug] Permesso serverwelcome.admin per Dev: PermissionAPI -> false` prima di `Dev joined the game`, e `permessi effettivi -> admin=false, bypassInteraction=false`; con gruppo `admin` → log `Permesso serverwelcome.admin per Dev: concesso dal gruppo interno 'admin'` e `admin=true, bypassInteraction=false`. I gruppi predefiniti `member`/`vip` non hanno `serverwelcome.admin`.

### 15.3 Polish e release

- Guardie e gestione errori: `ServerWelcomeConfig.SPEC.isLoaded()` + `try/catch RuntimeException` con log in `PrefixManager` (`onTabListNameFormat`, `onNameFormat`, `onServerChat`, `onPlayerLoggedOut`) e `InteractionManager` (tutti i listener); il debug log di `notifyBlocked` riporta `lang`, `actionBar` e messaggio scelto.
- Release: `mod_version=0.6.0` in `gradle.properties`, descrizione aggiornata in `neoforge.mods.toml`, `CHANGELOG.md` creato, `gradlew build` → `build/libs/serverwelcome-0.6.0.jar` (rimosso il jar precedente 0.1.0 da `build/libs`).
- Test runtime Fase 6 eseguiti: avvio 0.6.0 con 3 gruppi; join `Dev`; `serverwelcome welcome Dev` → dialog inglese (`lang=EN`, testi inglesi); `execute as Dev run serverwelcome interaction list` / `group get Dev` → output inglese; console/RCON → output italiano; test non-admin (`member`) e admin (`admin`) come sopra; hot reload `debug=true→false`.
- Limite noto: non sono state aggiunte altre lingue oltre italiano/inglese; eventuali altre lingue usano l'italiano predefinito.

## 16. Economia — implementazione e test (0.7.0)

### 16.1 API e comportamento

- `LivingDeathEvent` (NeoForge, game bus, `getEntity()` vittima `LivingEntity`, `getSource()` `DamageSource`); `DamageSource.getEntity()` restituisce l'entità **causante** (per proiettili/frecce è lo shooter; `getDirectEntity()` è il proiettile) → copre mischia e kill a distanza. `/damage <target> 200 minecraft:player_attack by Dev` crea una `DamageSource` con causante Dev (usato per testare la ricompensa kill senza interazione manuale).
- Vittima: `ServerPlayer` → `playerKillReward`; `Mob` → `mobKillReward` (tutti i mob vanilla e dei mod estendono `Mob`); altre `LivingEntity` (armor stand) escluse; `killer == victim` escluso; nessuna ricompensa se `getEntity()` non è un `ServerPlayer` (es. `/kill`, cadute, fuoco).
- `CompoundTag.putDouble(String, double)`, `getDoubleOr(String, double)`, `contains(String)` per `serverwelcome:balance` in `PlayerPersisted`.
- `ServerTickEvent.Post` per il contatore del tempo giocato: `intervalSeconds * 20` tick; `getServer().getPlayerList().getPlayers()` per l'accredito; config lette a ogni tick (hot reload immediato); `resetPlaytimeTimer()` su `interval`/`playreward` da comando.
- `ConfigValue.set(...)` + `SPEC.save()` per i setter economia (stesso meccanismo di `interaction ...`: file aggiornato, `ModConfigEvent.Reloading`, watcher FML).
- Comandi: `/balance`, `/bal`, `/money` registrati senza `requires` sul nodo base; argomento `player` con `.requires(canAdmin)`; `/serverwelcome economy ...` figli del nodo radice protetto da `canAdmin`.

### 16.2 Test runtime (server dev + client reale `en_us`, `integration.debug=true`)

- Join di `Dev`: `[debug] Join Dev: saldo iniziale impostato a $0.00`; `PlayerPersisted` → `"serverwelcome:balance": 0.0d`.
- `execute as Dev run balance` / `bal` → `Your balance: $0.00`; `balance` da console senza player → messaggio "Solo un player..." (IT); `balance Dev` da console → `Saldo di Dev: $0.00`; `serverwelcome economy list` da console (IT) e `execute as Dev run serverwelcome economy list` (EN).
- `economy give Dev 100` → `Accreditati $100.00 a Dev (nuovo saldo: $100.00)`; `execute as Dev run balance` → `Your balance: $100.00`; `take Dev 30` → `$70.00`; `take Dev 1000` → `Saldo insufficiente: Dev ha $70.00, non può essere ridotto di $1000.00.`; `set Dev 12.5` → `$12.50`; `PlayerPersisted` → `"serverwelcome:balance": 12.5d`.
- Setter: `interval 30`, `playreward 5`, `mobreward 3.5`, `playerreward 50` → risposte e file `serverwelcome-common.toml` aggiornato (`playtimeRewardIntervalSeconds = 30`, `playtimeRewardAmount = 5.0`, `mobKillReward = 3.5`, `playerKillReward = 50.0`).
- Tempo giocato: dopo ~30 s → log `Economia: ricompensa gioco di $5.00 accreditata a 1 player (ogni 30s)`; saldo `$12.50` → `$17.50` (`Your balance: $17.50`).
- Kill mob: `summon minecraft:zombie -30 80 30 {NoAI:1b}` + `damage @e[...] 200 minecraft:player_attack by Dev` → log `[debug] Economia: Dev ha ucciso il mob Zombie (minecraft:zombie): +$3.50 (saldo $21.00)`; saldo `$21.00`.
- Entità non-mob: armor stand danneggiato con `player_attack by Dev` → saldo invariato, nessun log economia.
- Kill senza player causante: maiale ucciso con `/kill` → saldo invariato.
- Ripristino: `interval 300`, `playreward 10`, `mobreward 2`, `playerreward 25`, `set Dev 0` (saldo `$0.00`), `debug=false`; lista economia ai default.
- Non testato a runtime: kill di un player da parte di un altro player (serve un secondo client; percorso `victim instanceof ServerPlayer` → `playerKillReward` + log INFO); mob di mod esterni (coperti da `instanceof Mob`).

### 16.3 Notifica privata del guadagno

- `EconomyManager.notifyEarning(player, key, args...)`: se `economy.notifyEarnings=true` invia con `player.sendSystemMessage(Component.literal(Messages.tr(Lang.forPlayer(player), key, args)).withStyle(GREEN))` → messaggio visibile **solo** al player destinatario, nella sua lingua; debug log `Notifica guadagno a <player>: <testo>`. Chiamata da: accredito tempo giocato (per ogni player), kill di mob/player (al killer), `economy give` (al destinatario, con la sua lingua anche se il comando arriva da console/altro admin).
- Test runtime (client `en_us` di `Dev`, log client `[CHAT]`): `You earned +$5.00 for playtime. Balance: $5.00.` (poi `Balance: $10.00.`), `You earned +$2.00 for killing Zombie. Balance: $12.00.`, `You received $50.00. Balance: $62.00.`; con `notifyEarnings=false` (hot reload) `economy give Dev 1` → saldo `$63.00` ma nessun nuovo messaggio `You received` nel log client (conteggio 1 → 1); ripristinato `notifyEarnings=true`. Il comando admin/RCON continua a ricevere la propria risposta (`Accreditati $50.00 a Dev (nuovo saldo: $62.00).`).
- Nuova chiave `notifyEarnings = true` aggiunta automaticamente da FML a `run/config/serverwelcome-common.toml`.

## 17. Kit system — implementazione e test (0.8.0)

### 17.1 API e comportamento

- **Serializzazione oggetti**: `ItemStack.CODEC.encodeStart(RegistryOps<Tag>, stack)` → `Tag.toString()` (SNBT; `CompoundTag.toString()` usa `StringTagVisitor`) e `TagParser.parseCompoundFully(snbt)` → `ItemStack.CODEC.parse(RegistryOps<Tag>, tag)`. `RegistryOps.create(NbtOps.INSTANCE, server.registryAccess())` richiede i registri del server: il caricamento dei kit avviene su `ServerStartedEvent` (`event.getServer().registryAccess()`), non nel costruttore della mod; il file viene creato vuoto (`kits = []`) se assente. Verificato: componente `minecraft:damage` preservato (`{components:{"minecraft:damage":5},count:1,id:"minecraft:netherite_sword"}`) e kit ricaricati dopo restart (`Kit caricati (3): starter, vip, boom`).
- **Inventario**: `player.getInventory().getContainerSize()` (36 + equipaggiamento) e `getItem(i)` per copiare tutti gli slot non vuoti; consegna con `Inventory.add(copy)` e `player.drop(resto, false)` se pieno.
- **GUI**: `KitShopMenu extends ChestMenu` con costruttore pubblico `ChestMenu(MenuType<?>, int, Inventory, Container, int)` e `MenuType.GENERIC_9x6`; `SimpleContainer(54)`; `SimpleMenuProvider` (`net.minecraft.world.SimpleMenuProvider`) + `player.openMenu(...)`; `clicked(int slotId, int button, ClickType, Player)` sovrascritto (nessuna chiamata a `super`, `quickMoveStack` → `ItemStack.EMPTY`) per bloccare ogni spostamento; aggiornamento icone con `SimpleContainer.setItem` + `broadcastChanges()` (sicuro anche senza `synchronizer`: `synchronizeSlotToRemote` controlla `synchronizer != null`). Icone: `DataComponents.CUSTOM_NAME` (Component) e `DataComponents.LORE` (`new ItemLore(List<Component>)`).
- **Sblocco permanente**: compound annidato in `PlayerPersisted` → `serverwelcome:kits` con `kitId -> 1b` (`getCompound`/`putBoolean`); verificato `{"serverwelcome:...", "serverwelcome:kits": {vip: 1b}}`.
- **Comandi**: `/serverkits` (`shop`/`list`/`claim`/`buy`) pubblici, registrati a parte (`KitCommands.registerPublic`), nome scelto per non confliggere con `/kit`; admin `/serverwelcome kit ...` come figlio del nodo radice `requires(canAdmin)`.

### 17.2 Test runtime (server dev + client reale `en_us`, `integration.debug=true`)

- Creazione: `execute as Dev run serverwelcome kit create starter Starter Kit` → `Kit 'Starter Kit' created with 6 items (free)...`; inventario Dev: item_frame, 6 porkchop, diamond_sword, golden_apple ×5, cooked_beef ×8, netherite_sword (damage 5) → 6 oggetti salvati in SNBT in `run/config/serverwelcome-kits.toml`.
- `kit create vip VIP Kit` + `kit set vip permanent 50`; `kit create boom Kit Esplosivo` + `kit set boom single 10`; `kit list` (IT) e `execute as Dev run serverkits list` (EN): starter free 6, vip permanent $50 locked, boom single $10 5.
- Riscatto/acquisto (Dev, saldo $52 dopo accredito tempo giocato): `serverkits claim starter` → `You claimed the kit Starter Kit.`; `claim vip` → `The kit VIP Kit is locked...`; `buy vip` → `You unlocked the kit VIP Kit for $50.00 and received the items. Balance: $2.00.` + `serverwelcome:kits: {vip: 1b}`; `serverwelcome economy give Dev 20` → $22; `claim vip` e `buy vip` → `You claimed the kit VIP Kit.` senza addebiti; `claim boom` → `The kit Kit Esplosivo is a single-purchase kit...`; `buy boom` → addebito $10 e consegna (×2, saldo $22 → $12 → $2); con saldo $2 un ulteriore acquisto di boom → `Insufficient balance: the kit Kit Esplosivo costs $10.00, you have $2.00.`
- Negozio GUI: `execute as Dev run serverkits shop` → log `Comando /serverkits shop di Dev: negozio aperto (3 kit)`, nessun errore server/client; click reale dell'utente su un kit (con saldo $2 su kit da $10) → log `Kit: messaggio a Dev: Insufficient balance...` (gestione click verificata).
- Admin: `kit replace temp` (31 oggetti), `kit displayname temp Temp Kit 2`, `kit give Dev temp` (messaggio al destinatario), `kit delete temp`; errori: kit già esistente, id > 32 caratteri, kit inesistente (`delete`/`set`/`claim`), `kit create` da console → `Questo comando richiede un player...`; `kit displayname starter &6Starter Kit` e ripristino.
- Persistenza: restart del server → `Kit caricati (3): starter, vip, boom`; stato permanente `vip` mantenuto (`serverkits list` → `permanent unlock (unlocked)`).
- Ripristino: saldo Dev riportato a $52; `debug=false`; kit demo lasciati nel file (`starter`, `vip`, `boom`).
- Non testato direttamente: acquisto positivo tramite click nel negozio (stesso metodo `KitManager.useKit` verificato da `/serverkits buy` e dal click con saldo insufficiente) e resa grafica della GUI (icone/lore/saldo) da confermare a schermo.

## 18. Server Utils — rebranding, `/utils help` e `/utils info` (0.9.0)

### 18.1 API e struttura

- **Nomi e artefatto**: `gradle.properties` → `mod_name=Server Utils`, `mod_version=0.9.0`; `build.gradle` → `archivesName = 'serverutils'` → `build/libs/serverutils-0.9.0.jar` (134061 byte). Nel jar `META-INF/neoforge.mods.toml`: `modId="serverwelcome"`, `version="0.9.0"`, `displayName="Server Utils"`. Il mod id interno resta `serverwelcome` per non invalidare config, dati player (`serverwelcome:*`) e permessi (`serverwelcome.*`) esistenti.
- **Versioni da FML**: `ModList.get().getModContainerById(modId)` → `Optional<ModContainer>`; `container.getModInfo()` (`IModInfo`) espone `getVersion()` (`ArtifactVersion`), `getDisplayName()`, `getDescription()`; `ModList.get().isLoaded("serverwelcome")` per lo stato di caricamento; la versione di NeoForge si legge dal mod container `"neoforge"`. Verificato: `Server Utils v0.9.0`, `NeoForge 21.11.42`.
- **Albero comandi**: `ServerWelcomeCommands.register` registra `buildRoot("utils")`, `buildRoot("serverutils")`, `buildRoot("serverwelcome")`. `buildRoot(literal)` mette `help` e `info` senza `requires` (pubblici) e aggiunge `.requires(ServerWelcomeCommands::canAdmin)` a ciascun sottocomando admin (`reload`, `welcome`, `prefix`, `group`, `interaction`, `economy`, `kit` compreso `KitCommands.adminNode().requires(...)`). `/balance` e `/serverkits` restano registrati a parte.
- **`/utils help`**: header con versione, sezione pubblica, sezione admin solo se `canAdmin(source)` (altrimenti riga "solo amministratori"), alias. **`/utils info`**: titolo+versione, stato (`healthy = modLoaded && configLoaded`, più `kitsLoaded = KitManager.isInitialized()` → `ops != null && kitsPath != null`), funzioni (on/off, modalità prefisso, numero gruppi, numero kit), comandi. Entrambi usano `text/Messages` (`utils.help.*`, `utils.info.*`) con `Lang.forSource` (IT/EN).
- **Logger**: `send(CommandSourceStack, String, ChatFormatting)` per righe colorate; `PREFIX` aggiornato a `[Server Utils]` (anche in `KitCommands`). Log di avvio: `Server Utils caricato (mod server-only: ...)`.

### 18.2 Test runtime (server dev + client reale `en_us`)

- Avvio server 0.9.0: `Gruppi caricati (3): member, vip, admin`, `Server Utils caricato (...)`, `Kit caricati (3): starter, vip, boom`; nessun WARN/ERROR.
- `/utils info` (console, IT): `Server Utils v0.9.0 - mod server-side per Minecraft 1.21.11 (NeoForge 21.11.42)`, `Stato: caricata correttamente (mod caricata: sì, config: sì, kit: sì)`, `Funzioni: benvenuto=on, prefisso=on (scoreboard), gruppi=on (3 gruppi), restrizioni=on, economia=on, kit=on (3 kit)`, riga comandi.
- `/utils info` via `execute as Dev run utils info` (EN): `Server Utils v0.9.0 - server-side mod for Minecraft 1.21.11 (NeoForge 21.11.42)`, `Status: loaded correctly (mod loaded: yes, config: yes, kits: yes)`, `Features: welcome=on, prefix=on (scoreboard), groups=on (3 groups), restrictions=on, economy=on, kits=on (3 kits)`, `Commands: ...`.
- `/utils help`: elenco IT completo per console; via `execute as Dev` elenco EN con sezione admin (Dev è admin); alias `/serverutils help` e `/serverwelcome info` rispondono correttamente (stesso albero).
- Comandi admin via `/utils`: `utils reload` (`Configurazione ricaricata: 3 gruppi (member, vip, admin); debug=on`), `utils kit list`, `utils economy list`, `utils group get Dev`, `utils interaction list`; alias legacy `/serverwelcome kit list`; invariati `execute as Dev run serverkits list` e `execute as Dev run balance`.
- Test non-admin: `Dev` deoppato e gruppo `member`, riconnesso con `debug=true` → log `Permesso serverwelcome.admin per Dev: PermissionAPI -> false` ripetuto durante la costruzione del command tree; i sottocomandi admin non vengono inviati al client. Ripristinati `utils group set Dev admin`, `op Dev`, `debug=false`, reconnessione: `[Admin] Dev` online, nessun errore.
- Client dev: la mod non è caricata lato client (dist `DEDICATED_SERVER`), nessuna modifica client necessaria; nessun errore nel log client.
- Stati finale: `debug=false`, `ops.json` Dev livello 4, kit demo (`starter`, `vip`, `boom`), gruppi `member` (displayName `Frocio`), `vip`, `admin`.

## 19. Sistema modulare — implementazione e test (0.10.0)

### 19.1 API e struttura

- **Brigadier 1.3.10 — `ArgumentBuilder.requires(Predicate)` SOSTITUISCE la condizione** (verificato con `javap -c` su `brigadier-1.3.10.jar`: assegna direttamente il campo `requirement`, non fa `and`). Per questo `ServerWelcomeCommands` usa `adminGate(ModuleId)` = `source -> canAdmin(source) && ModuleManager.isEnabled(module)` in un'unica lambda per i sottocomandi admin dei moduli (`welcome`, `prefix`, `group`, `interaction`, `economy`, `kit`), e `moduleGate(ModuleId)` per i comandi pubblici (`/balance`/`/bal`/`/money` → `ECONOMY`, `/serverkits` → `KITS`). `module`, `reload`, `help`, `info` restano sempre disponibili; il nodo `kit` riceve `adminGate(KITS)` al posto del vecchio `requires(canAdmin)`.
- **Aggiornamento dell'albero comandi**: `MinecraftServer#getCommands()` restituisce `Commands`; `Commands#sendCommands(ServerPlayer)` esiste in 1.21.11 (verificato con `javap` sulla classe decompilata). `ModuleCommands.refreshCommandTrees(server)` lo chiama per ogni player online dopo `enable`/`disable` e dopo `/utils reload`; i `requires` vengono rivalutati e i comandi dei moduli disattivati spariscono dal client senza riconnessione.
- **NightConfig 3.8.2**: `UnmodifiableConfig.valueMap()` è `@Deprecated` (verificato con `javap -v`); `ModulesConfig` itera `table.entrySet()` → `Entry#getKey()`.
- **Classi**: `module/ModuleId` (enum con `id()`, `byId()`, `hardDependencies()`, `softDependencies()`: `KITS → [ECONOMY]`), `module/ModuleManager` (`EnumMap<ModuleId, Boolean>`; `initialize()`, `reloadFromDisk()`, `isEnabled`, `isActive`, `countEnabled`, `enabledIds`, `enable`/`disable` con `ToggleResult`/`ToggleStatus`: `OK`, `ALREADY`, `MISSING_DEPENDENCY`, `REQUIRED_BY`, `SAVE_FAILED`), `config/ModulesConfig` (file `serverwelcome-modules.toml`, tabella `[modules]`, commento per modulo, `loadOrCreate`/`save`), `command/ModuleCommands` (`adminNode()` con `list`/`enable`/`disable`, `refreshCommandTrees`, `applyEffects`).
- **Persistenza**: `ModulesConfig.save` scrive header + `[modules]` con `welcome`, `prefix`, `perms`, `interaction`, `economy`, `kits`; `ModuleManager.enable/disable` scrivono prima il file e aggiornano la memoria solo se la scrittura riesce. `ConfigManager.initialize()` chiama `ModuleManager.initialize()` (prima dei gruppi); `/utils reload` chiama `ModuleManager.reloadFromDisk()` e unisce gli avvisi a `ReloadOutcome.warnings`.
- **Effetti**: `ModuleCommands.applyEffects`: `PREFIX`/`PERMS` → `PrefixManager.refreshAll`; `ECONOMY` disattivata → `EconomyManager.resetPlaytimeTimer()`. `PrefixManager` usa `isActive(PREFIX)` in `applyOnJoin`, `refresh` (`removePrefix` quando non attivo), `refreshAll`, listener; `resolveRank` usa `isActive(PERMS)`. `InteractionManager` usa `isActive(INTERACTION)` nei 4 listener; `EconomyManager` usa `isActive(ECONOMY)` in `applyOnJoin`, `onLivingDeath`, `onServerTick`; `JoinPipeline` usa `isActive` per `PERMS`, `PREFIX`, `WELCOME`, `ECONOMY`.
- **Kit senza economia**: `KitManager.useKit`/`claimKit` controllano `isEnabled(KITS)` (`kit.moduleDisabled`) e `economyAvailable(player)` (`kit.pay.economyDisabled`) prima di addebitare/sbloccare; i permanenti già posseduti e i kit gratuiti funzionano sempre. `KitShopMenu` usa `Items.BARRIER` + `kit.shop.economyDisabled`/`kit.shop.economyDisabledHint` per lo slot saldo e `kit.icon.unavailable` nelle lore dei kit a pagamento non sbloccati; `KitCommands.list` aggiunge `kit.list.note.economyOff`.
- **Messaggi**: nuove chiavi `module.*` (lista, stati, nomi moduli IT/EN, esiti, errori), `kit.moduleDisabled`, `kit.pay.economyDisabled`, `kit.shop.economyDisabled*`, `kit.icon.unavailable`, `kit.list.note.economyOff`, `utils.help.admin.module`, `utils.info.modules`.

### 19.2 Test runtime (server 0.10.0 + client reale `en_us`, `debug=true` durante i test)

- Avvio: `Creato file moduli predefinito: ...\run\config\serverwelcome-modules.toml`, `Moduli caricati (6/6 attivi): welcome, prefix, perms, interaction, economy, kits`; `/utils module list` IT e EN (`Server Utils modules (6/6 enabled)`, `kits ... (depends on: economy, optional)`); `/utils info`: `Moduli: welcome=on, ..., kits=on (6/6 attivi)`.
- `utils module disable economy` → `Modulo 'economy' (Economia) disattivato.`; file `economy = false`; `/balance` → `Unknown or incomplete command`; `/utils economy list` → `Incorrect argument for command`; `/utils help` senza `/balance` né `/utils economy ...`; `/utils info`: `economia=off`, `Moduli: ... economy=off (5/6 attivi)`.
- Economia disattivata con kit: `/serverkits list` (Dev EN) → `[economy disabled]` sui kit a pagamento, kit gratuito normale; `serverkits claim modtest` (permanente non sbloccato) e `serverkits buy boom` (singolo) → `The Economy module is disabled: paid kits are currently unavailable.` (nessun addebito/sblocco); `serverkits claim vip` (permanente già sbloccato) → `You claimed the kit VIP Kit.`; `serverkits shop` → `negozio aperto (5 kit)` senza errori; kill zombie (`/summon` + `/damage ... by Dev`) → nessuna ricompensa, `serverwelcome:balance` resta `252.0d`; `serverwelcome:kits: {vip: 1b}` invariato.
- `utils module enable economy` → `/balance` (`Your balance: $252.00`), `/serverkits list` senza nota, `claim modtest` → `The kit Mod Test is locked: buy it from the shop (/serverkits) or with /serverkits buy modtest.`; kill zombie → `Economia: Dev ha ucciso il mob Zombie (minecraft:zombie): +$2.00 (saldo $254.00)`, poi `utils economy set Dev 252` e `utils kit delete modtest` (4 kit rimasti: `starter`, `vip`, `boom`, `succhia` dell'utente).
- `utils module disable kits` → `serverkits list` → `Unknown or incomplete command`; `utils kit list` → `Incorrect argument for command`; `/utils help` senza `/serverkits` e senza `kit`; `/utils info`: `kit=off (4 kit)`; `enable kits` → `/serverkits list` OK, `vip` ancora `unlocked`.
- `utils module disable prefix` → `team list` da 1 team a `There are no teams` (log `Prefisso Dev: rimosso (modulo prefix non attivo o prefix.enabled=false)`), `utils prefix set` non disponibile, `info`: `prefisso=off`; `enable prefix` → team `sw_380df991-...` ricreato, rank `Admin`.
- `utils module disable perms` → `utils group get Dev` non disponibile, `info`: `gruppi=off`, log `Prefisso Dev: ... rank='Frocio' ...` (gruppo predefinito `member`); `enable perms` → `rank='Admin'`, `group get Dev` di nuovo disponibile (`admin (Admin)`, permesso `serverwelcome.admin`).
- `utils module disable welcome` → `utils welcome Dev` non disponibile, riga `welcome` omessa da `/utils help`; `enable welcome` → riga di nuovo presente. `interaction`: disable → comando non disponibile; enable → `/utils interaction list` OK.
- `/utils reload` dopo modifica manuale (`interaction = true` + chiave `pippo = true`): `Configurazione ricaricata: 3 gruppi ...; debug=on. 1 avvisi in console.`, log `[serverwelcome-modules.toml] chiave sconosciuta in [modules]: 'pippo' ignorata`, `Moduli ricaricati (6/6 attivi)`, `interaction list` di nuovo disponibile (albero comandi aggiornato). File TOML non valido (`[modules\ninteraction = false\n`): `Reload moduli fallita ... mantengo i moduli precedenti (6/6 attivi)`, `Reload: moduli: Invalid separator ' ' in table name.`, stati precedenti mantenuti, file ripristinato pulito con i comandi.
- Persistenza dopo restart: con `interaction` disattivato il server riparte con `Moduli caricati (5/6 attivi): welcome, prefix, perms, economy, kits`; `utils interaction list` non disponibile, `utils kit list`/`utils economy list` attivi; `enable interaction` → 6/6.
- Test non-admin (`Dev` deoppato + gruppo `member`, client reale riconnesso, `welcome` disattivato): log join `welcome=false, prefix=true ...`, `gruppo interno 'member' mantenuto`, `permessi effettivi -> admin=false, bypassInteraction=false`, `rank=Frocio`, `modulo welcome non attivo, dialog non inviato`; `Permesso serverwelcome.admin per Dev: PermissionAPI -> false` dal command tree; `[Frocio] Dev` online. Ripristinati `utils group set Dev admin`, `op Dev`, `enable welcome`, `debug=false`, riconnessione: `[Admin] Dev`, rank `Admin`, nessun errore.
- Stato finale: 6/6 moduli attivi, `debug=false`, `Dev` OP livello 4 gruppo `admin`, saldo `$252.00` + accrediti tempo giocato (`$272.00` al momento della verifica), kit `starter`, `vip` (sbloccato), `boom`, `succhia`; nessun WARN/ERROR dopo il restart finale; client con finestra Minecraft attiva e nessun errore nel log client.
- Non testato direttamente: resa grafica del negozio con economia disattivata e scomparsa visiva dei comandi nel client dopo `module disable` (logica server verificata: `sendCommands` chiamato senza errori, `requires` rivalutati); dipendenze obbligatorie (nessun modulo attuale le dichiara); click reale su kit a pagamento con economia disattivata (stessa `useKit` verificata da comando).

## 20. Teleportazione (Homes, Warps, TPA) e negozio generico — implementazione e test (0.11.0)

### 20.1 API verificate (javap su Minecraft 1.21.11 / NeoForge 21.11.42)

- `ResourceKey#identifier()` (in 1.21.11 NON esiste `location()`; il primo compile l'ha segnalato), `ResourceKey.create(Registries.DIMENSION, Identifier)`, `MinecraftServer#getLevel(ResourceKey<Level>)`, `Identifier.tryParse(String)` (null se non valido).
- `ServerPlayer#teleportTo(ServerLevel, double, double, double, Set<Relative>, float, float, boolean)` → `boolean` (usato con `Set.of(), yaw, pitch, true`); `ServerPlayer#getLanguage()` già noto; `PlayerList#getPlayer(UUID)`.
- `Component` è immutabile: `withStyle` esiste su `MutableComponent`; per un `Component` generico usare `name.copy().withStyle(...)`.
- `CompoundTag`: `putInt`, `getIntOr`, `putFloat`/`getFloatOr` (usato `putDouble`/`getDoubleOr` per yaw/pitch), `getCompoundOrEmpty`, `keySet()`; chiavi annidate in `PlayerPersisted`.
- `DataComponents.ENCHANTMENT_GLINT_OVERRIDE` (boolean) per evidenziare la scheda selezionata del negozio.
- `ServerPlayer#teleportTo`/`KitShopMenu`-style GUI: `ShopMenu` usa `MenuType.GENERIC_9x6`, `SimpleContainer(54)`, `SimpleMenuProvider`, `clicked`, `quickMoveStack` (stesse API verificate in 0.8.0).
- **`/data modify entity <player>` non è consentito** in 1.21.11 (`Unable to modify player data`): per la pulizia dei dati di test su `PlayerPersisted` è stato fermato il server e modificato offline `run/world/playerdata/380df991-....dat` con `nbt_edit.py` (gzip NBT), poi riavviato.
- **Brigadier**: `requires(...)` sostituisce la condizione (già verificato in 0.10.0); i nuovi comandi usano `moduleGate`/`adminGate` e `canManageFromSource` (predicato unico).

### 20.2 Struttura

- **Moduli**: `ModuleId` con `TELEPORTATION`, `HOMES`, `WARPS`, `TPA`; `parent()` (sottomoduli → `teleportation`), `isSubmodule()`, `submodules()`, `softDependencies()` (anche `HOMES`/`WARPS`/`TPA` → `ECONOMY`). `ModuleManager`: `isStoredEnabled` (stato salvato), `isEnabled` (salvato && padre attivo), `isActive` (aggiunge i flag di config: `teleportation.enabled`, `homes.enabled`, `warps.enabled`, `tpa.enabled`), `enable` con padre spento → `MISSING_DEPENDENCY` (related = padre), `disable` usa lo stato salvato e consente di spegnere il padre preservando i figli. `ModulesConfig`: descrizioni dei nuovi moduli, migrazione automatica (moduli mancanti aggiunti con `true` e file riscritto). `ModuleCommands`: lista con sottomoduli indentati (`"  "`), nota `(bloccato dal modulo principale ...)`, elenco sottomoduli; `applyEffects` per `TELEPORTATION/HOMES/WARPS/TPA` → `TeleportService.onModuleStateChanged()`.
- **Config** (`ServerWelcomeConfig`): sezione `[teleportation]` con sottosezioni `[teleportation.homes]`, `[teleportation.warps]`, `[teleportation.tpa]` (campi e default in `CONFIGURAZIONE.md`); validazioni: `initialHomes > maxHomes`, `minCooldownSeconds > baseCooldownSeconds`, `cooldownUpgradeStepSeconds <= 0` con `maxCooldownUpgrades > 0`.
- **Warps**: `config/WarpsConfig` (file `serverwelcome-warps.toml`, default `warps = []`, parsing con `TomlParser`, validazione nome/world/numeri/prezzo, `save` che riscrive `[[warps]]`); `teleport/warps/Warp`, `WarpManager` (`initialize` da `ConfigManager.initialize`, `reloadFromDisk` da `ConfigManager.reloadFromCommand`, `setWarp`/`deleteWarp`/`setPrice`, `canManage`/`canUse`, `teleportWarp` con `beforeTeleport = chargeIfNeeded`); `command/WarpsCommands` (`/warp`, `/warps`, `/setwarp`, `/delwarp`, admin `warp list|setprice`).
- **Homes**: `teleport/homes/Home`, `HomeManager` (chiavi `serverwelcome:homes`, `serverwelcome:homes:unlocked`, `serverwelcome:homes:bonus`; `hasAccess`, `allowedHomes`, `setHome`, `deleteHome`, `sendHomesList`, `teleportHome`, `purchaseUnlock`, `purchaseSlot`, `nextSlotCost`), `command/HomesCommands` (`/sethome`, `/home`, `/delhome`, `/homes`).
- **TPA**: `teleport/tpa/TpaManager` (chiavi `serverwelcome:tpa:unlocked`, `serverwelcome:tpa:cooldown_upgrades`; `hasAccess`, `needsUnlock`, `effectiveCooldownSeconds`, `canUpgradeCooldown`, `purchaseUnlock`, `purchaseCooldownUpgrade`, `sendRequest`, `acceptRequest`, `denyRequest`, `cancelOutgoing`, `onPlayerLoggedOut`, `onServerTick` con `purgeExpired`), `command/TpaCommands` (`/tpa`, `/tpaccept`, `/tpdeny`, `/tpcancel`).
- **Motore**: `teleport/TeleportService` (pending map, `start` immediato o schedulato, `onServerTick` con controlli modulo/online/movimento/danno/scadenza, `complete` con `beforeTeleport` + `teleportTo` + `onSuccess`, `cancel`, `onPlayerLoggedOut`, `onModuleStateChanged`), `teleport/TeleportDestination`.
- **Negozio**: `shop/ShopCategory` (KITS/HOMES/TPA), `shop/ShopOffer`, `shop/ShopCatalog` (offerte per categoria, `findOffer`, `availableOfferIds`, `buy`, icone, `sendPurchaseError`), `shop/ShopMenu` (9x6, schede slot 0..n con glint, offerte 4x7, saldo 49, `clicked`/`quickMoveStack` bloccati), `command/ShopCommands` (`/shop`, `/shop buy <offerta>`); `KitCommands.shop` apre `ShopMenu` su `ShopCategory.KITS`; `kit/KitShopMenu` rimosso; `economy/PurchaseResult` condiviso.
- **Permessi**: `PermissionNodes.WARPS_ADMIN` (`serverwelcome.warps.admin`), `PermissionNodes.WARPS_USE` (`serverwelcome.warps.use`), registrati in `PermissionGatherEvent.Nodes`.
- **Eventi**: `ServerWelcomeMod` registra `TeleportService::onServerTick`, `TeleportService::onPlayerLoggedOut`, `TpaManager::onServerTick`, `TpaManager::onPlayerLoggedOut`; log di avvio aggiornato.
- **Messaggi**: chiavi `common.playerOnly`, `common.moduleDisabled`, `shop.*` (titolo, categorie, icone, offerte, acquisti, errori), `homes.*`, `warps.*`, `tpa.*`, `module.name.{teleportation,homes,warps,tpa}`, `module.list.{parentOff,submodules}`, `utils.help.public.{homes,warps,tpa,shop}`, `utils.help.admin.warp`; `utils.info.features` esteso con `teleportazione (case, warp, tpa)`.

### 20.3 Test runtime (server 0.11.0 + client reale `en_us`, `debug=true` durante i test)

- Avvio: migrazione automatica di `serverwelcome-modules.toml` (`modulo 'teleportation'/'homes'/'warps'/'tpa' mancante ... aggiunto con true`), `Moduli caricati (10/10 attivi)`, creazione `serverwelcome-warps.toml` (`warps = []`), `Warp caricati (0)`, `PermissionNode registrati: ..., serverwelcome.warps.admin, serverwelcome.warps.use`; sezione `[teleportation]` creata da FML in `serverwelcome-common.toml`; `/utils module list` IT/EN con sottomoduli indentati; `/utils help` e `/utils info` aggiornati.
- Homes: `sethome test` → `Home 'test' set.` (1/1); `sethome second` → `Home limit reached (1/1)...`; `homes` → elenco con coordinate; `home test` → `Teleporting to home 'test' in 3 seconds...` → dopo 3 s `Teleported to home 'test'.` (log `Teleport: Dev teletrasportato ... [modulo=homes]`); secondo `home test` immediato → `Wait 4 more seconds before using /home.`; `home test` + spostamento di 0.5 blocchi (`/tp`) → `Teleport cancelled: you moved.`; in survival `home test` + `/damage Dev 1 minecraft:generic` → `Teleport cancelled: you took damage.` (in creative il danno non si applica); `delhome test` → `Home 'test' deleted.`, `homes` → `No saved homes: use /sethome [name].`.
- Homes negozio: `shop buy homes_slot` ×4 → `You bought an extra home slot (2/5) for $50.00...`, `(3/5) for $75.00`, `(4/5) for $100.00`, `(5/5) for $125.00` (`serverwelcome:homes:bonus: 4`); quinto tentativo → `Offer 'homes_slot' is not available. Offers: ..., homes_info, ...`; `shop buy homes_info` → `Maximum number of homes reached (5/5).`; con `defaultAvailable=false` (hot reload FML verificato): `sethome` → `You don't have access to homes...`, `shop buy homes_unlock` con saldo $57 → `Insufficient balance: it costs $100.00, you have $57.00.` (nessun addebito), poi con saldo sufficiente → `You unlocked Homes for $100.00. Balance: $332.00.` (`serverwelcome:homes:unlocked: 1b`), `sethome` funziona; secondo `homes_unlock` → offerta non disponibile; `defaultAvailable` riportato a `true`.
- TPA (single-player): cooldown upgrade ×3 → `TPA cooldown reduced to 20 seconds for $75.00...`, `... 10 seconds for $125.00...`, `... 5 seconds for $175.00...` (`serverwelcome:tpa:cooldown_upgrades: 3`); quarto → `Offer 'tpa_cooldown' is not available. Offers: ..., tpa_info`; `shop buy tpa_info` → `TPA cooldown is already at the minimum (5 seconds).`; con `defaultAvailable=false`: `shop buy tpa_unlock` → `You unlocked TPA for $100.00...` (`serverwelcome:tpa:unlocked: 1b`), ripetuto → offerta non disponibile; `tpa Dev` → `You cannot send a TPA request to yourself.`; `tpaccept`/`tpdeny` → `You have no incoming TPA requests.`; `tpcancel` → `You have no outgoing requests or ongoing teleports to cancel.`
- Warps: `setwarp test` → `Warp 'test' created.` (file `serverwelcome-warps.toml` aggiornato con world/x/y/z/yaw/pitch/price); `warps` e `utils warp list`; `warp test` → delay 3 s → `Teleported to warp 'test'.`; secondo `warp test` immediato → `Wait 4 more seconds before using a warp.`; `utils warp setprice test 15` → file `price = 15.0`, `warp test` → `Teleported to warp 'test' (paid $15.00, balance $227.00).` (saldo ridotto di 15); `utils warp setprice test 1000000` → `warp test` → `Insufficient balance: the warp test costs $1000000.00, you have $227.00.` (nessun addebito); `setprice 0` → `warp test` + spostamento → `Teleport cancelled: you moved.`; `delwarp test` → `Warp 'test' deleted.`; `warp test` → `Warp 'test' does not exist...`; `/utils reload` con warp `manual` inserito a mano nel file → `Warp ricaricati (1): manual`, visibile in `utils warp list`, poi `delwarp manual` da console.
- Moduli: `disable homes` → 9/10, `home persist` non disponibile, `warps`/`tpcancel` funzionano, `enable homes` → casa `persist` preservata; `home persist` + `disable homes` durante l'attesa → `Teleport cancelled: Homes module disabled.`; `disable teleportation` → 6/10, `home`/`sethome`/`warps`/`tpa`/`utils warp` non disponibili, `module list` mostra `(bloccato dal modulo principale teleportation)`, `enable homes` → `Impossibile attivare 'homes': richiede i moduli teleportation.`, `/serverkits list` e `/shop` restano attivi, `/utils help` omette case/warp/TPA/warp admin, `info` mostra `teleportazione=off (case=off, warp=off, tpa=off)` e 6/10; `enable teleportation` → 10/10 e comandi ripristinati.
- Economia disattivata: `shop buy homes_slot`/`shop buy tpa_cooldown` → `The Economy module is disabled: purchases are unavailable.` (nessun addebito); `/shop` e `/serverkits` aperti senza errori (`Comando /shop di Dev: negozio aperto (offerte disponibili: 6, categorie attive: 3)`).
- Persistenza dopo restart (server fermato, `PlayerPersisted` ripulito offline dai dati di test, riavvio): `Moduli caricati (10/10 attivi)`, `Warp caricati (1): wtest`, `serverwelcome:homes` con `persisttest`, saldo ripristinato `$452.00` (snapshot iniziale `$432.00` + 2 ricompense tempo giocato da $10), `homes` e `warps` mostrano i dati dopo il join; poi `delhome persisttest`, `delwarp wtest`.
- Test non-admin (`Dev` deoppato + gruppo `member`, client reale riconnesso): `Pipeline join` con `admin=false, bypassInteraction=false`, `Permesso serverwelcome.warps.admin per Dev: PermissionAPI -> false` (2 valutazioni: `/setwarp`, `/delwarp`), `serverwelcome.admin` falso; ripristinati `utils group set Dev admin`, `op Dev`, `debug=false`, riconnessione `[Admin] Dev`.
- **Interazione reale dell'utente**: durante i test l'utente ha cliccato nel negozio GUI (scheda TPA) acquistando `tpa_cooldown` #1 per $75 (`TPA: Dev ha acquistato il potenziamento cooldown #1 ...`) e ha provato `/tpa Dev`; acquisto e saldo dell'utente sono stati lasciati intatti (nessun ripristino).
- Stato finale: server 0.11.0 attivo, 10/10 moduli attivi, `debug=false`, `Dev` admin + OP livello 4, `[Admin] Dev` online, 4 kit, 0 warp, `serverwelcome:tpa:cooldown_upgrades: 1` (acquisto dell'utente), `serverwelcome:homes: {}` (vuoto), nessun WARN/ERROR nel log dopo il restart finale, nessun errore nel log client.

### 20.4 Limiti e parti non testate a runtime

- **TPA multi-player**: con un solo client non è stato possibile eseguire il flusso completo richiesta → notifica → `/tpaccept`/`/tpdeny` → delay/cancellazione → cooldown (i metodi `sendRequest`/`acceptRequest`/`denyRequest`/`cancelOutgoing` sono coperti solo per i casi single-player: self, nessuna richiesta, annullamento nulla; la logica di richiesta/accettazione e il cooldown post-teletrasporto sono da provare con due player reali).
- **Permessi warp con player non admin**: `warps.defaultAvailable=false` e `serverwelcome.warps.use`/`warps.admin` testati solo per il ramo "permesso assente" (command tree non-admin); il ramo con permesso concesso via gruppo o `PermissionAPI` resta da provare con un secondo player/gruppo.
- **Grafica**: resa delle schede Kit/Case, icone "Economia disattivata" e cambio categoria con click reale sono stati verificati solo in parte (click reale dell'utente sulla scheda TPA); il cross-dimension delle case non è stato provato.
- Cooldown e richieste TPA sono in memoria (transitori): non sopravvivono a un restart (i dati permanenti — case, warp, sblocchi, upgrade — sì).

## 21. Suoni vanilla di feedback — implementazione e test (0.12.0)

### 21.1 API verificate (javap, Minecraft 1.21.11)

- `SoundEvents` in 1.21.11 usa nomi senza prefisso `ENTITY_`/`BLOCK_`: `ENDERMAN_TELEPORT`, `PLAYER_TELEPORT`, `EXPERIENCE_ORB_PICKUP`, `ITEM_PICKUP`, `PLAYER_LEVELUP`, `VILLAGER_NO`, `VILLAGER_YES` sono `SoundEvent`; `UI_BUTTON_CLICK`, `NOTE_BLOCK_BASS`, `NOTE_BLOCK_PLING` sono `Holder.Reference<SoundEvent>`. `SoundEvent#location()` restituisce l'`Identifier` (es. `minecraft:entity.villager.no`).
- `Level.playSound(Entity except, double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch)` e l'overload con `Holder<SoundEvent>`: usati da `SoundService` alla posizione del player. `SoundSource` comprende `MASTER`, `PLAYERS`, `NEUTRAL`, `UI`, ecc.
- `ServerPlayer#playNotifySound` non esiste in 1.21.11 (non presente in `ServerPlayer`/`Entity`); per un suono personale si può usare `ClientboundSoundPacket(Holder<SoundEvent>, SoundSource, x, y, z, volume, pitch, seed)` inviato su `player.connection.send(...)` (metodo in `ServerCommonPacketListenerImpl`), ma richiede un `Holder` registrato: scelto `Level.playSound` alla posizione del player (suoni vanilla registrati, nessun pacchetto custom).
- Config: `[sounds]` con `enabled` (boolean) e `volume` (double 0..2) in `ServerWelcomeConfig` (`SOUNDS_ENABLED`, `SOUNDS_VOLUME`), sezione creata automaticamente da FML in `serverwelcome-common.toml`.

### 21.2 Struttura e agganci

- `sound/SoundService`: overload privati `play(ServerPlayer, SoundEvent|Holder<SoundEvent>, SoundSource, volume, pitch)`; `enabled()` = `SPEC.isLoaded() && SOUNDS_ENABLED && SOUNDS_VOLUME > 0`; volume effettivo = `base * SOUNDS_VOLUME` limitato 0..2; debug log `Suono: <player> -> <id> (vol=..., pitch=...)`; ogni chiamata in `try/catch RuntimeException`.
- API semantiche e volumi/pitch: `click` `UI_BUTTON_CLICK` 0.35/1.1; `success` `PLAYER_LEVELUP` 0.5/1.4; `claim` `ITEM_PICKUP` 0.55/1.2; `set` `EXPERIENCE_ORB_PICKUP` 0.55/1.25; `delete` `NOTE_BLOCK_BASS` 0.6/0.8; `error` `VILLAGER_NO` 0.5/1.05; `teleportStart` `ENDERMAN_TELEPORT` 0.55/1.35; `teleportSuccess` `PLAYER_TELEPORT` 0.8/1.0; `teleportCancel` `NOTE_BLOCK_BASS` 0.7/0.7; `requestSent` `EXPERIENCE_ORB_PICKUP` 0.5/1.5; `requestReceived` `NOTE_BLOCK_PLING` 0.9/1.4; `accepted` `VILLAGER_YES` 0.5/1.15; `denied` `NOTE_BLOCK_BASS` 0.6/0.9; `cancel` `NOTE_BLOCK_BASS` 0.6/0.85.
- **TeleportService**: `start` schedulato → `teleportStart`; `complete` riuscito → `teleportSuccess`; `beforeTeleport` falso → `error`; `notifyCancel` (escluso `LOGOUT`, player risolto con `ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayer(uuid)`) → `teleportCancel`. Tutti i teletrasporti (Homes, Warps, TPA) e le loro cancellazioni/errori sono coperti centralmente.
- **ShopMenu/ShopCatalog**: click su scheda → `click`; `buy` offerta inesistente, `sendPurchaseError` → `error`; acquisti riusciti (`homes_unlock`, `homes_slot`, `tpa_unlock`, `tpa_cooldown`) → `success`; offerte info → `click`.
- **KitManager**: `useKit`/`claimKit`: `error` per modulo disattivato, kit inesistente, locked, singleOnly, economia disattivata, saldo insufficiente; `claim` per riscatto (free/permanente posseduto); `success` per acquisto permanente/singolo.
- **HomeManager**: `set` su casa impostata/aggiornata, `delete` su eliminata, `error` su tutti i rami di errore di set/delete/lista/teletrasporto; `WarpManager`: `error` su errori di lista/teletrasporto; `WarpsCommands`: `set` su setwarp/setprice, `delete` su delwarp, `error` su errori admin. (Il pagamento fallito in `beforeTeleport` è sonorizzato da `TeleportService.complete`.)
- **TpaManager**: `requestSent` + `requestReceived` su invio; `accepted` al destinatario se delay > 0; `denied` a entrambi su rifiuto; `cancel` su annullamento, scadenza e logout dell'altra parte; `error` su tutti i rami di errore; il teletrasporto è sonorizzato da `TeleportService`.
- **ModuleCommands**: `success` su enable/disable riuscito, `click` su già attivo/disattivo, `error` su dipendenze mancanti/salvataggio fallito.

### 21.3 Test runtime (server 0.12.0 + client reale, `debug=true`)

- Avvio: `Configurazione caricata ... debug=false, moduli=10/10`; sezione `[sounds]` creata da FML in `serverwelcome-common.toml` (`enabled = true`, `volume = 1.0`).
- Errori (tutti come `Suono: Dev -> minecraft:entity.villager.no (vol=0.50, pitch=1.05)`): `sethome suonotest` con limite case 2/2 (`Home limit reached (2/2)`), `home inesistente` (`Home 'inesistente' does not exist`), `delhome inesistente`, `tpa Dev` (`You cannot send a TPA request to yourself`), `tpcancel` senza richieste, `execute as Dev run utils warp setprice inesistente 5`, `execute as Dev run shop buy inesistente` (`Offer 'inesistente' is not available`). `execute as Dev run utils module enable teleportation` (già attivo) → `Suono: Dev -> minecraft:ui.button.click (vol=0.35, pitch=1.1)`.
- Teletrasporto (warp temporaneo `suonotest` nella posizione del player, warp utente `cappella` non toccato): `setwarp suonotest` → `Suono: Dev -> minecraft:entity.experience_orb.pickup (vol=0.55, pitch=1.25)`; `warp suonotest` → `minecraft:entity.enderman.teleport (vol=0.55, pitch=1.35)`, dopo 3 s `Teleport: Dev teletrasportato ... [modulo=warps]`, `Suono: Dev -> minecraft:entity.player.teleport (vol=0.80, pitch=1.0)`, `Teleported to warp 'suonotest'`; seconda attesa annullata con `utils module disable warps` → `Suono: Dev -> minecraft:block.note_block.bass (vol=0.70, pitch=0.7)` e `Teleport cancelled: Warps module disabled.`; riattivato `warps`; `delwarp suonotest` → `Suono: Dev -> minecraft:block.note_block.bass (vol=0.60, pitch=0.8)`; `utils warp list` mostra solo `cappella`.
- Config hot reload: `[sounds] enabled=false` → `execute as Dev run home inesistente` non produce nuove righe `Suono:` (conteggio 14 → 14); ripristinato `enabled=true` e `debug=false`.
- Nessun errore server/client; `ServerWelcomeMod` senza WARN/ERROR; dati utente (`vip` group, 2 case, upgrade TPA, saldo, warp `cappella`) non modificati dai test.
- Non verificato a schermo: resa audio effettiva (volumi/pitch), click sulle schede del negozio e suono di acquisto riuscito (`PLAYER_LEVELUP`), suoni TPA di invio/ricezione/accettazione/rifiuto (richiedono due player); la logica di riproduzione è verificata nei log per tutti gli altri eventi.

## 22. Permessi multi-gruppo: gruppi principali e aggiuntivi (0.13.0)

### 22.1 Analisi del sistema precedente e modello

- Prima della 0.13.0: un solo gruppo per player in `PlayerPersisted` (`serverwelcome:group`), `InternalGroups.storedGroup/storedGroupId/has`, `PermissionManager.hasPermission` (gruppo → OP level 2 → `PermissionAPI`), `PermissionNodes` resolver `InternalGroups.has || OP`, `PrefixManager.resolveRank` = `displayName` del gruppo con fallback `perms.defaultGroup`, `GroupsConfig` con `[[perms.groups]]` (`id`, `displayName`, `permissions`; update displayName riga-per-riga), comandi `group get/set/displayname`.
- **Nuovo modello**: `GroupsConfig.GroupType` (`PRIMARY("primary")`, `SECONDARY("secondary")`); `GroupsConfig.Group(id, displayName, permissions, type)`; campo TOML `type` opzionale (assente → `primary`; non valido → avviso + `primary`); `GroupsConfig.save` riscrive header + tabelle con `id`, `displayName`, `type`, `permissions` (escape TOML con `escapeBasic`). Default file/`builtinDefaults`: `member` primary, `vip` secondary, `admin` primary.
- **Storage player** (`InternalGroups`): principale invariato `serverwelcome:group`; aggiuntivi `serverwelcome:addon_groups` = `CompoundTag` `id → 1b` (stessa tecnica di `serverwelcome:kits`; `CompoundTag.keySet()`, `getBooleanOr`, `putBoolean`, `remove`; il compound viene rimosso se vuoto). `storedAddonIds`, `hasAddon`, `storedAddonGroups` (risolti in ordine di config, id mancanti ignorati), `addAddon`/`removeAddon`.
- **Permessi effettivi**: `InternalGroups.has(player, perm)` = primary || addons; `grantingGroupId` per i log debug (`PermissionManager.hasPermission` logga il gruppo che concede); `effectivePermissions` = unione ordinata `LinkedHashSet`. `PermissionNodes` resolver e tutti i chiamanti esistenti (`canAdmin`, `canBypassInteraction`, `WarpManager`) restano invariati e usano automaticamente l'unione.
- **Join/validazione**: `PermissionManager.applyOnJoin` assegna `perms.defaultGroup` solo se esiste ed è `PRIMARY`; `ServerWelcomeConfig.validate` aggiunge avviso se `defaultGroup` è secondario; `PermissionManager.addAddonGroup/removeAddonGroup` wrapper dei metodi `InternalGroups`.

### 22.2 Prefisso

- `ServerWelcomeConfig.PREFIX_ADDON_FORMAT` (`prefix.addonFormat`, default `"\u00A7b[{addon}] \u00A7f"`, blank = nessuna etichetta); FML ha aggiunto la chiave a `serverwelcome-common.toml` esistente al primo avvio.
- `PrefixManager.buildPrefixText(player)` = `main` (`effectiveTemplate` con `{player}`/`{rank}` dove `{rank}` = displayName del gruppo principale, fallback defaultGroup) + `buildAddonPrefixText(player)`: per ogni `InternalGroups.storedAddonGroups(player)` sostituisce `{addon}` con il displayName e risolve `{player}`/`{rank}` con `TextParser.applyPlaceholders`; nessuna etichetta se `!ModuleManager.isActive(PERMS)` o formato vuoto. `buildPrefix` interpreta i colori legacy su tutto il testo. Verificato: `testo='&6[Admin] &f&b[VIP] &f'` con principale admin + aggiuntivo vip; `prefix set`/reset e modalità events usano lo stesso `buildPrefixText`.

### 22.3 Comandi e gestione file

- `ServerWelcomeCommands` (sotto `group`, `adminGate(PERMS)`): `list`, `get`, `create <id> <primary|secondary> [displayName...]`, `delete <group>`, `set <player> <group>` (suggerisce solo primary, rifiuta secondari), `add`/`remove <player> <group>` (suggeriscono secondari; `add` rifiuta primary), `type <group> <primary|secondary>`, `perm add|remove <group> <permesso>` (`greedyString`, pattern `^[A-Za-z0-9_.:-]{1,128}$`, suggerimenti sui 4 nodi noti), `displayname`. ID nuovo gruppo `^[a-z0-9_-]{1,32}$` normalizzato minuscolo; displayName max 64.
- `ConfigManager`: `GroupOutcome(boolean success, String error, Group group, List<String> warnings)`; `writeGroupsAndReload(next, action)`: legge backup bytes, `GroupsConfig.save`, `loadGroupsFromDisk()` + `ServerWelcomeConfig.validate`, in caso di errore ripristina il file e mantiene i gruppi in memoria; usato da `createGroup`, `deleteGroup`, `addGroupPermission`, `removeGroupPermission`, `setGroupType`. `setGroupDisplayName` resta con `updateDisplayNameInFile` (compatibile col formato di `save`, verificato su `tests` secondario).
- Effetti collaterali: `group set/add/remove/perm/delete` → `ModuleCommands.refreshCommandTrees(server)`; `group set/add/remove/displayname/delete` → `PrefixManager.refresh(target)`/`refreshAll`; `group delete` rimuove l'id dagli aggiuntivi dei player online e aggiorna il prefisso; `get` mostra principale, aggiuntivi e permessi effettivi; `list` mostra tipo/displayName/permessi.
- Messaggi: `group.get.*` aggiornati ("Gruppo principale di ...", `group.get.addons`, `group.get.perms` = permessi effettivi), nuovi `group.type.*`, `group.list.*`, `group.create.*`, `group.delete.*`, `group.add.*`, `group.remove.*`, `group.perm.*`, `group.set.secondary`, `group.op.failed`; aggiornata `utils.help.admin.group`; IT/EN.

### 22.4 Test runtime (server 0.13.0 + client reale, `debug=true` durante i test)

- Backup: creata `C:\Users\Dioni\Documents\Progetto predefinito\backup-pre-permessi-20261229-1612\` (59 file, 810 KB: `src/main`, `config` con groups/common/modules/warps/kits + snapshot playerdata Dev, `libs/serverutils-0.12.0.jar`, `RESTORE.md`) e tag git `backup/pre-permessi-0.12.0` su `830b6a6`.
- Avvio con file legacy senza `type`: `Gruppi caricati (3): member, vip, admin`; `utils group list` mostra i 3 gruppi `[principale]`; FML aggiunge `addonFormat = "§b[{addon}] §f"` in `prefix`.
- Migrazione live: `group set Dev admin` → "Gruppo principale di Dev cambiato: vip -> admin (Admin)" (prefisso `[Admin]`); `group type vip secondary` → "Tipo del gruppo 'vip' impostato: secondario."; `group add Dev vip` → "Gruppo aggiuntivo 'vip' (VIP) aggiunto a Dev."; `group get Dev` → principale `admin (Admin)`, aggiuntivi `vip (VIP)`, permessi effettivi `serverwelcome.admin, serverwelcome.bypass.interaction`; prefisso `&6[Admin] &f&b[VIP] &f`. File riscritto in formato canonico con `type` per tutti i gruppi, `member` displayName "Frocio" preservato, `vip` secondary, `admin` primary.
- Coesistenza senza OP: `deop Dev`, kick e riconnessione client → `list` `[Admin] [VIP] Dev`; log join: 65× `serverwelcome.admin per Dev: concesso dal gruppo interno 'admin'`, 1× `serverwelcome.bypass.interaction per Dev: concesso dal gruppo interno 'vip'`, `permessi effettivi -> admin=true, bypassInteraction=true`, nessun fallback OP. `group remove Dev vip`, kick/riconnessione (ancora deopped) → `admin=true` da gruppo `admin`, `bypassInteraction=false` (`Permesso serverwelcome.bypass.interaction per Dev: PermissionAPI -> false`), prefisso `[Admin]`.
- Gruppi temporanei: `group create testp primary &eTestP` e `group create tests secondary &a[TestS] &f`; errori `create tests` (esiste), `create bad.id` (ID non valido), `perm add tests serverwelcome.warps.use` ok, ripetuto (già presente), `perm add tests "bad perm"` (non valido), `perm remove tests serverwelcome.bypass.interaction` (assente), `group add Dev tests` ok (prefisso con etichetta), ripetuto (già presente), `group set Dev tests` rifiutato ("è secondario..."), `group add Dev admin` rifiutato ("è principale..."), `group remove Dev vip` (non presente). **Bug trovato**: i due messaggi di rifiuto avevano 2 `%s` con 1 argomento → `Format specifier '%s'`; corretto passando 2 argomenti e ritestato con esito corretto. `group displayname tests TestX` → prefisso `&6[Admin] &f&b[TestX] &f`; `group type tests primary` / `secondary` ok; `group get Dev` → aggiuntivo `tests (TestX)`, permessi effettivi `serverwelcome.admin, serverwelcome.warps.use`; `group list` corretto.
- Persistenza dopo restart con `tests` aggiunto a Dev: `Gruppi caricati (5)`, `serverwelcome:addon_groups: {tests: 1b}` preservato, join con `admin=true, bypassInteraction=false`, prefisso `[Admin] [[TestS] ]` (displayName decorato di prova); poi `group delete tests` → gruppo eliminato nonostante l'aggiuntivo online: `Comando group delete: gruppo aggiuntivo 'tests' rimosso da Dev`, prefisso `[Admin]`, chiave `addon_groups` rimossa da `PlayerPersisted`; `group delete testp` ok.
- Errori: `group delete member` ("è il gruppo predefinito"), `group delete admin` ("è il gruppo principale di: Dev"), `group type member secondary` (predefinito), `group type admin secondary` ("gruppo principale di: Dev"), `group delete nope` (inesistente), `group perm add nope serverwelcome.admin` (inesistente + elenco gruppi).
- Ripristino finale: `group add Dev vip` (prefisso `[Admin] [VIP]`), `op Dev`, `utils reload` (`3 gruppi (member, vip, admin); moduli=10/10; warp=1`), `debug=false`; `list` `[Admin] [VIP] Dev`, `Dev` OP 4, gruppo principale `admin` + aggiuntivo `vip`, saldo/case/warp/upgrade utente intatti.

### 22.5 Limiti

- Test con un solo player reale: l'assegnazione di gruppi aggiuntivi a un altro player non OP e i vincoli `delete`/`type` con più giocatori online sono verificati per costruzione ma da provare con due player.
- Le modifiche manuali al file gruppi senza `type` restano compatibili (primary) ma i comandi riscrivono il file in formato canonico (i commenti personalizzati vengono sostituiti dall'header standard).
- Un gruppo eliminato può restare come id "orfano" in `serverwelcome:addon_groups` di player offline: viene ignorato da `storedAddonGroups` (nessun permesso né etichetta); per i player online il comando `delete` lo rimuove subito.

## 23. Negozio: restyling visivo (0.14.0)

### 23.1 Analisi dello stato precedente (0.11.0-0.13.0)

- `ShopMenu.refresh` riempiva tutte le 54 slot con vetro grigio; le schede erano icone (chest/red_bed/ender_pearl) nelle slot 0..n con nome e glint sulla selezionata; le offerte stavano nelle slot fisse `CONTENT_SLOTS` (griglia 4x7 allineata in alto a sinistra: con 1-4 offerte la GUI risultava quasi vuota e sbilanciata); saldo in slot 49, titolo senza stile.
- Screenshot prima con client reale (`shop-before-1.png` Kit, `shop-before-homes.png` Case, `shop-before-tpa.png` TPA; finestra 854x480, gui scale auto, client `en_us`, origine client 533,300): confermavano griglia uniforme, offerte ammassate in alto a sinistra (es. 1 sola offerta TPA nello slot 10) e saldo isolato.

### 23.2 Modifiche

- `ShopCategory`: aggiunto `activePane` (vetro colorato della scheda attiva) con getter: `LIGHT_BLUE_STAINED_GLASS_PANE` Kit, `LIME_STAINED_GLASS_PANE` Case, `MAGENTA_STAINED_GLASS_PANE` TPA.
- `ShopMenu`:
  - `refresh`: sfondo `BLACK_STAINED_GLASS_PANE`; cornice `CYAN_STAINED_GLASS_PANE` nelle colonne 0 e 8 delle righe 1-4 e negli slot 48/50; titolo in oro; schede nelle slot 0..n costruite da `buildTabIcon` (vetro colorato `activePane` se attiva con nome oro in grassetto `» Nome` e lore `shop.tab.selected`, vetro grigio + nome grigio + lore `shop.tab.click` se inattiva, nessun glint); separatore ciano dopo l'ultima scheda; `buildCategoryHeaderIcon` nello slot 4 (icona della categoria attiva, non cliccabile, tooltip `shop.category.<id>` + `shop.tab.selected`); cornice ciano nello slot 8;
  - `layoutSlots(count)` (package-private): offerte centrate in righe 1-4, colonne 1-7 (max 28): 1 → slot 22, 2 → 21-22, 4 → 20-23, 7 → 19-25, 28 → griglia piena 10-16/19-25/28-34/37-43;
  - `buildPane` sostituisce `buildFiller`/`hideName`; saldo invariato in slot 49 (oro/barriera, tooltip `shop.balance*`/`shop.economyDisabled*`).
- Nessuna modifica a `ShopOffer`, `ShopCatalog`, `ShopCommands`, `Messages`, dati o suoni.

### 23.3 Test runtime (server 0.14.0 + client reale)

- Build: `BUILD SUCCESSFUL`; `build/libs/serverutils-0.14.0.jar` (273.633 byte), `META-INF/neoforge.mods.toml`: `modId="serverwelcome"`, `version="0.14.0"`, `displayName="Server Utils"`; rimosso il jar 0.13.0 da `build/libs/`.
- Avvio: `Moduli caricati (10/10 attivi)`, `Gruppi caricati (3): member, vip, admin`, `Warp caricati (1): cappella`; `/utils info` → `Server Utils v0.14.0`; `list` → `[Admin] [VIP] Dev`; `group get Dev` → principale `admin`, aggiuntivo `vip`, permessi effettivi `serverwelcome.admin, serverwelcome.bypass.interaction`; `debug=false`; `Dev` OP 4; nessun WARN/ERROR nel log server né ERROR/Exception nel log client.
- Screenshot e click reali (coordinate assolute schermo; scheda Kit slot 0 ≈ 816,370, Case slot 1 ≈ 852,370, TPA slot 2 ≈ 888,370):
  - `/shop` (via `execute as Dev run shop`) → scheda Kit attiva (vetro azzurro, slot 0), 4 offerte in riga (slot 20-23), icona chest nello slot 4, saldo $677.00 con tooltip "Balance: $677.00 / Click a category at the top to switch section; click an offer to buy or claim it." (`shop-final-kit.png`);
  - hover sulla scheda attiva → "» Kits / Selected category" in oro/grassetto + verde (`shop-final-tip-active.png`); hover sulla scheda inattiva TPA → "TPA / Click to open this category" in grigio (`shop-final-tip-inactive.png`);
  - click Case → scheda Case attiva (vetro lime, slot 1), 1 offerta (`homes_slot`) centrata nello slot 22 (`shop-final-homes.png`); click TPA → scheda TPA attiva (vetro magenta, slot 2), 1 offerta (`tpa_cooldown`, orologio) centrata nello slot 22 (`shop-final-tpa.png`); click Kit → ritorno alla scheda Kit;
  - `/shop buy inesistente` (da `execute as Dev`): messaggio rosso in chat `Offer 'inesistente' is not available. Offers: kit:starter, kit:vip, kit:boom, kit:succhia, homes_slot, tpa_cooldown.` (`shop-final-buy-unknown.png`) → percorso comando/offerte invariato, nessun addebito;
  - ESC → GUI chiusa, ritorno in gioco (`shop-final-closed.png`); saldo $687.00 (crescita per ricompensa tempo giocato durante i test, nessun dato utente modificato: `PlayerPersisted` con `serverwelcome:group: "admin"`, `serverwelcome:addon_groups: {vip: 1b}`, 2 case `cappella`/`cazzo`, `homes:bonus: 1`, `tpa:cooldown_upgrades: 1`, `kits: {vip: 1b}`).
- Screenshot: cartella `C:\Users\Dioni\AppData\Local\Temp\opencode\` (`shop-before-*.png`, `shop-after-3-*.png`, `shop-final-*.png`).

### 23.4 Limiti

- GUI 100% vanilla (mod server-only): i colori dei vetri dipendono dal resource pack del client e la resa è stata verificata solo con la finestra 854x480, gui scale auto e lingua client `en_us` (tooltip in inglese; in italiano le chiavi `shop.*` sono tradotte in `Messages`).
- Non testati a schermo: quarta categoria o 28 offerte (griglia piena), gui scale diversa, resource pack che modificano i vetri.
- Nessun test automatico di layout (`layoutSlots` è puro ma non c'è una suite di test): verifica tramite screenshot.

## 24. Player Management — implementazione e test (0.15.0)

### 24.1 Requisiti, piattaforma e decisioni

- Richiesta: modulo Player Management con `/feed`, `/heal`, `/fly`, `/god`, `/enderchest`, `/workbench`, `/hat`, `/ping`, `/playtime`, `/invsee`, `/trash`, `/repair`, permessi indipendenti, integrazione con LuckPerms quando disponibile, gestione dinamica (`/utils player enable|disable`), flag per singolo comando, messaggi personalizzati, "Fabric 1.21.11".
- Piattaforma reale del progetto: **NeoForge 21.11.42 / Minecraft 1.21.11 / Java 21** (mod server-only per ArcLight). Nessuna riscrittura del core: implementazione su NeoForge con Brigadier, riusando `ModuleId`/`ModuleManager`, `PermissionManager`/`PermissionNodes`, `Messages`/`Lang`, `SoundService`, `InternalGroups`/`PlayerPersisted`.
- **LuckPerms**: non esiste una build per NeoForge 1.21.11 ed era già stata esclusa nella Fase 1. I 20 permessi sono `PermissionNode` NeoForge con namespace `serverutils` (`serverutils.feed`, `serverutils.feed.others`, ..., `serverutils.repair.all`), registrati in `PermissionGatherEvent.Nodes`, con la stessa catena di `PermissionManager` (gruppo interno → OP level 2 → `PermissionAPI`): funzionano con i gruppi interni in `serverwelcome-groups.toml` e con qualunque handler `PermissionAPI` (es. inoltro Bukkit di ArcLight). I nodi storici restano `serverwelcome.*`.
- **Configurazione**: sezione `[player]` di `serverwelcome-common.toml` (TOML con hot reload FML, aggiunta automaticamente da FML ai file esistenti) invece del JSON di esempio: `enabled`, 12 flag (`feed`, `heal`, `fly`, `god`, `enderchest`, `workbench`, `hat`, `ping`, `playtime`, `invsee`, `trash`, `repair`), `invseeEditable=false`, `repairAllEnabled=true`, `flyPersistOnReconnect=true`, `godPersistOnReconnect=true`, `healExtinguishFire=true`, `healEffects=[17 effetti negativi vanilla]`. Messaggi IT/EN in `Messages` (convenzione della mod), log in italiano.

### 24.2 API verificate (sorgenti in `build/moddev/artifacts/neoforge-21.11.42-sources.jar`)

- **`Abilities.mayfly` è `@Deprecated` in NeoForge 21.11.11+**: indicato usare l'attributo `NeoForgeMod.CREATIVE_FLIGHT` (`neoforge:creative_flight`, `BooleanAttribute` syncabile, aggiunto agli attributi di `Player`) e `Player#mayFly()` = `abilities.mayfly || attribute > 0` (usato anche da `LocalPlayer` per il doppio salto, da `ServerPlayer.doTick` per azzerare `flying` e da `Player.causeFallDamage`). `GameType.updatePlayerAbilities` tocca solo `abilities.mayfly`, non l'attributo.
- **`LivingIncomingDamageEvent`**: evento cancellabile pubblicato in `LivingEntity.hurtServer` dopo i controlli di invulnerabilità e prima delle riduzioni; cancellarlo fa ritornare `false` (nessun danno, nessun knockback, nessuna durabilità consumata). Copre anche `genericKill` di `/kill` e `out_of_world`.
- **`FoodData`**: `setFoodLevel(int)`, `setSaturation(float)` (nessun setter per exhaustion, non necessario).
- **Ping**: `ServerPlayer.connection.latency()` (`ServerCommonPacketListenerImpl`).
- **`Inventory` 1.21.11**: `items` 0..35 (hotbar 0..8, inventario 9..35), armatura 36..39 (`FEET=36`, `LEGS=37`, `CHEST=38`, `HEAD=39`), offhand 40 (`Inventory.SLOT_OFFHAND`), body 41, saddle 42; `EntityEquipment` separato; `getContainerSize()` = 43. `PlayerEquipment` mappa `MAINHAND` sulla hotbar selezionata.
- **`AbstractContainerMenu`**: `doClick` indicizza `this.slots` (il menu server deve avere gli stessi slot del client: `GENERIC_9x6` = 90, `GENERIC_9x3` = 63); `addStandardInventorySlots(container, x, y)` è `protected` (righe a y, y+18, y+36; hotbar a y+58); `removed(Player)` restituisce il cursore al player (`dropOrPlaceInInventory`); `ChestMenu` richiede un `Container` di 54 slot per 9x6.
- **`ArmorSlot` è package-private**: `InvseeMenu.TargetArmorSlot` replica `mayPlace` (`stack.canEquip(slot, owner)`), `getMaxStackSize()=1`, `setByPlayer → owner.onEquipItem`, `mayPickup` con `EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)`, `isActive` con `owner.canUseSlot`.
- **Offline playtime**: `server.getPlayerList().loadPlayerData(NameAndId)` legge il playerdata; `NameAndId.fromJson`/`NameAndId.createOffline(name)`; `server.getServerDirectory()` per `usercache.json`.
- **Logout**: `PlayerLoggedOutEvent` arriva prima di `playerList.save(player)` (utile per azzerare l'attributo di volo prima del salvataggio).
- **Reload config**: `ModConfigEvent.Reloading` arriva dal thread del FileWatcher → `PlayerManager.onConfigReloadScheduled()` usa `server.execute(...)` (come `PrefixManager.refreshAllScheduled`).

### 24.3 Implementazione (riassunto; dettagli in `ARCHITETTURA_TECNICA.md` §19)

- Nuovo package `com.serverwelcome.player`: `PlayerCommand` (12 comandi, `hasOthers`), `PlayerConfig` (flag `[player]`), `PlayerPermissions` (20 nodi `serverutils.*`, `has` con catena `PermissionManager`), `PlayerManager` (feed, heal, fly, god, hat, repair, ping, playtime, stati in memoria, persistenza, eventi login/logout/tick/danno, reload config), `PlayerMenus` (apertura/chiusura menu), `InvseeMenu` (modificabile live), `ReadOnlySnapshotMenu` (copia in sola lettura), `TrashMenu` (cestino), `PlayerModuleMenu` (marker). Nuovo `command/PlayerCommands` (albero Brigadier, handler, `/utils player enable|disable`, `availableCommandsSummary`).
- Modifiche mirate: `ModuleId.PLAYER` + `ModulesConfig` descrizione + `ModuleManager.isActive`; `ServerWelcomeConfig` sezione `[player]` + validazione `healEffects`; `ConfigManager.onConfigReloading` → `onConfigReloadScheduled`; `ModuleCommands.toggleModule` pubblico + `applyEffects` caso `PLAYER`; `ServerWelcomeCommands` (registrazione comandi, nodo admin `player`, suggerimenti permessi con i 20 nodi, help dinamico, info); `PermissionNodes.onGatherNodes` → `PlayerPermissions.onGatherNodes`; `ServerWelcomeMod` (4 listener); `Messages` (chiavi `player.*`, `utils.help.public.player`, `utils.help.admin.player`, `module.name.player`, template `utils.info.features`/`utils.info.commands` aggiornati).
- **Fly**: attributo `neoforge:creative_flight` base 1.0 + `abilities.flying = true` + `onUpdateAbilities()`; off: base 0.0 + `flying = false` + `onUpdateAbilities()`; `ensureFlyAbilities` ogni 10 tick ripristina l'attributo se perso senza forzare `flying`; `suppressModFlight` al login/modulo spento.
- **Menu**: `InvseeMenu` = 90 slot (54 superiori: riga 0 armatura+offhand+4 segnaposto, righe 1-3 inventario target 9..35, riga 4 hotbar 0..8, riga 5 9 segnaposto; 54..89 = `addStandardInventorySlots(viewer, 8, 139)` oppure 36 segnaposto se `target == viewer`); `TargetArmorSlot`, `TargetOffhandSlot`, `FillerSlot` (contenitore privato, `mayPlace/mayPickup` false); `stillValid` richiede viewer+target online; `quickMoveStack` → EMPTY.
- **Iterazioni**: (1) `Abilities.mayfly` produceva un warning di deprecazione → passaggio all'attributo NeoForge; (2) `/invsee` modificabile su se stessi duplicava gli slot della hotbar (stessa `Inventory` su target e viewer → rischio duplicazione) → area inferiore a segnaposto quando `target == viewer` e rimosso il divieto self.

### 24.4 Test runtime (server 0.15.0 + client reale, `debug=false`)

- Build: `BUILD SUCCESSFUL`, `build/libs/serverutils-0.15.0.jar` (327.810 byte), `META-INF/neoforge.mods.toml`: `modId="serverwelcome"`, `version="0.15.0"`, `displayName="Server Utils"`; rimosso il jar 0.14.0.
- Avvio: `[serverwelcome-modules.toml] modulo 'player' mancante in [modules]: aggiunto con true`, `Moduli caricati (11/11 attivi): ..., player`, `PermissionNode registrati (24): ... + 20 nodi Player Management (serverutils.*)`; FML aggiunge `[player]` con tutte le chiavi in `serverwelcome-common.toml`; `/utils info` → `player=on (12/12 comandi)`, 11/11 moduli; `/utils help` → `Player Management: /feed [player], /heal [player], ...`; `/utils module list` → `player (Player Management): attivo`.
- Feed/heal: `feed Dev` 16→20 fame, 0→20 saturazione; `heal Dev` con poison/slowness/weakness/hunger (vita 14.2) → vita 20, effetti rimossi, fame 20→20, saturazione non toccata da `/heal`; messaggi EN sul client (`Hunger restored.`, `Health restored.`) e IT su console (`Fame di Dev ripristinata.`, `Salute di Dev ripristinata.`); notifica al target da console (`Rcon restored your hunger.`).
- Fly: attributo 1.0 dopo `fly Dev`; doppio salto reale sul client (chiave spazio via `keys.ps1`): `flying: 1b`, Y 79→81→90; `/fly Dev` off → attributo 0.0, `flying: 0b`; in Creativa `fly Dev` → "Il volo non è disponibile per Dev (solo Sopravvivenza o Avventura)."; Overworld→Nether (`execute in minecraft:the_nether run tp Dev -43 100 31`)→Overworld: attributo 1.0 in entrambe le dimensioni, doppio salto nel Nether → `flying: 1b`, al ritorno `flying: 1b`; morte per zombie in Sopravvivenza + respawn → attributo ancora 1.0 e volo funzionante; kick+relog con `flyPersistOnReconnect=true` → attributo 1.0 e `flying: 1b`; con `false`: flag assente, dopo il relog attributo 0.0, `flying: 0b`.
- God: flag `serverwelcome:god: 1b`; `/damage Dev 15` con `generic`, `fall`, `in_fire`, `on_fire`, `explosion`, `magic`, `wither`, `out_of_world`, `starve`, `drown` → "Target is invulnerable", vita 20; `/kill Dev` → vita 20; caduta reale da y=110 → atterra a y=69 con vita 20; `god Dev` off → flag rimosso, `/damage 4` applicato (20→17); relog con `godPersistOnReconnect=true` → danno bloccato; con `false` → danno applicato (20→17/18) e nessun flag.
- Hat/repair: come in `RISCHI_E_TEST.md` (sezione 0.15.0); NBT `Inventory`/`equipment` verificato a ogni passo; `repair all` 4 oggetti riparati (hotbar, spada, elmo testa, scudo offhand) e stick/diamante intatti.
- Ping/playtime: `ping Dev` 0 ms; `ping Nessuno` offline; `playtime Dev` `0g 0h 18m` da offline (file playerdata) e `0d 0h 2m` EN dal client; `serverwelcome:playtime` da 45L a 1519L durante i test, 1076→1076 in 4 s a modulo spento, 925L dopo il restart del server (non azzerato).
- GUI (click reali, finestra 854x480, `click.ps1`/`keys.ps1`/`shot.ps1`; attenzione: `shot.ps1` senza `-NoFocus` per evitare di catturare finestre sovrapposte): `/workbench` (Crafting vanilla), `/enderchest` (Ender Chest vanilla 9x3), `/invsee Dev` sola lettura (copia 9x6, click su hotbar target e su hotbar viewer senza effetto, NBT invariato, screenshot `pm-gui-invsee-readonly*.png`), `/invsee Dev` modificabile (`pm-gui-invsee-editable*.png`: spada hotbar.1→Slot 9, elmo testa→hotbar.7 con `equipment` senza head, stick rifiutato sullo slot elmo, spada sul cursore e click su segnaposto rifiutato, poi rimessa; area inferiore a segnaposto), `/trash` (`pm-gui-trash*.png`: diamante dalla hotbar al cestino, sparito alla chiusura, riapertura vuota).
- Modulo/config: `/utils player disable` → GUI invsee chiusa (`pm-before-disable.png` vs `pm-after-disable.png`), attributo 0.0, flag `fly`/`god` ancora `1b`, comandi rifiutati dal server (`feed Dev`, `fly Dev`, `execute as Dev run ping`), `info` `player=off (0/12)` 10/11, `help` senza riga, `playtime` fermo, `serverwelcome-modules.toml` `player = false`; `/utils player enable` → attributo 1.0, god riattivo, comandi ok, playtime riparte, file `player = true`; `/utils module disable|enable player` ok; flag singoli `hat/ping/repair=false` (hot reload da `FileWatcher`): `9/12`, help/info aggiornati, console e `execute` bloccati, chat client `/ping` → "Unknown or incomplete command", `feed` attivo; ripristino → 12/12.
- Permessi (Dev deoppato con `deop Dev`, gruppo `member` + aggiuntivo `vip`, client riavviato): chat `/ping`, `/feed`, `/hat` → "Unknown or incomplete command"; `/utils help` senza riga Player Management e senza sezione admin; `utils group perm add member serverutils.feed` e `serverutils.ping` (a caldo, `refreshCommandTrees`): chat `/ping` → `Your ping: 0 ms.`, `/feed` → `Hunger restored.`, `/ping Dev` → "Incorrect argument for command", `/hat`/`/trash` unknown; aggiunti `serverutils.ping.others` e `serverutils.feed.others`: `/ping Dev` e `/feed Dev` funzionano; `/utils help` → `Player Management: /feed [player], /ping [player]`; `utils help` come console mostra tutti i comandi attivi con `[player]`. Ripristino: permessi rimossi da `member`, `group set Dev admin`, `op Dev`, kick+relog → `[Admin] [VIP] Dev`, chat `/ping` ok.
- Pulizia e stato finale: inventario/equipaggiamento svuotati (`hotbar.0/2/7`, `inventory.0`, `weapon.offhand`), creativa, slot 5, posizione casa `cappella`, difficulty Easy, fly/god off, attributo 0.0, nessun flag persistito oltre `serverwelcome:playtime`, `debug=false`, `Dev` OP 4; nessun WARN/ERROR della mod né eccezioni nel log server, nessun ERROR/Exception nel log client.

### 24.5 Limiti

- Test con un solo client reale (secondo client non avviabile: i processi extra restano bloccati nell'avvio): comandi con argomento su un altro giocatore reale, `/invsee <altro>` modificabile con l'area inferiore del viewer, `/enderchest <altro>`, chiusura automatica di `/invsee` all'uscita del target e notifiche tra due giocatori sono verificati per costruzione e, per il ramo "altro"/notifiche, da console; da provare con due giocatori reali.
- Non testati a schermo: `clearFire()` di `/heal` con fuoco reale, crafting completo nella crafting table virtuale, suoni.
- `Abilities.mayfly` resta `0b` in Sopravvivenza (si usa l'attributo `neoforge:creative_flight`): il permesso di volo è visibile in NBT in `attributes` (base 1.0) e con il doppio salto, non nel campo `mayfly`.
- `/god` blocca anche `/kill`: per terminare un giocatore in god va prima disattivato `/god`.

## 25. Porting Fabric 1.21.11 - implementazione e test (0.15.0)

### 25.1 Requisiti, piattaforma e decisioni

- Progetto separato `server-welcome-fabric/` (nessuna modifica a `server-welcome-mod/`); stesso mod id `serverwelcome`, versione `0.15.0`, artefatto `build/libs/serverutils-0.15.0.jar`.
- **Piattaforma verificata** (meta.fabricmc.net / maven.fabricmc.net, 29/12/2026): Minecraft 1.21.11; Fabric Loader 0.20.1; Fabric API 0.141.7+1.21.11; Loom `net.fabricmc.fabric-loom-remap` 1.19.7; mappings `loom.officialMojangMappings()`.
- **Toolchain**: Loom 1.19.7 richiede Gradle ≥ 9.8 e JVM 25 → wrapper Gradle 9.9.4 e Gradle eseguito con JDK 25 (`jdk-25.0.4.101-hotspot`); il mod compila con `options.release = 21` (toolchain 21).
- **Dipendenze**: NightConfig `core/toml 3.8.3` (`implementation` + `include`); `me.lucko:fabric-permissions-api:0.6.1` (`modImplementation` + `include`, `exclude group: 'net.fabricmc.fabric-api'`); 0.7.x scartata perché compilata per Java 25.
- **Differenze ammesse**: `fabric.mod.json` + `ModInitializer`; `/utils info` mostra `Fabric 0.20.1`; NBT player `fabric:attachments.serverwelcome:persisted`; permessi esterni via fabric-permissions-api; hot reload via polling mtime ogni 20 tick; `events` via 3 mixin; `/fly` via `abilities.mayfly/flying` + annullamento danno da caduta; restrizioni via callback Fabric API.

### 25.2 API verificate (sorgenti Fabric API rimappati e jar Mojang named di Loom)

- **Vanilla 1.21.11**: `ServerPlayer.connection` (pubblico), `clientInformation().language()` (niente `getLanguage()`), `ServerPlayer.getTabListDisplayName()` ritorna `null` di default, `Player.getDisplayName()`, `LivingEntity.isEquippableInSlot(stack, slot)` (niente `ItemStack.canEquip`), `Abilities.mayfly/flying` + `onUpdateAbilities()`, `DamageTypeTags.IS_FALL`, `ClientboundPlayerInfoUpdatePacket(Action, ServerPlayer)`, `PlayerChatMessage.withUnsignedContent`, `PlayerList.loadPlayerData(NameAndId)`, `NameAndId.fromJson/createOffline`, `MinecraftServer.getServerDirectory()`, `ServerCommonPacketListenerImpl.latency()`, `Permissions.COMMANDS_GAMEMASTER`, `ItemStack.isDamageableItem/isDamaged/setDamageValue`, `Inventory` (0..35, 36..39 armatura, 40 offhand).
- **Fabric API 0.141.7**: `CommandRegistrationCallback.register(dispatcher, CommandBuildContext, CommandSelection)`; `ServerPlayConnectionEvents.JOIN/DISCONNECT` (`handler.player`); `ServerTickEvents.END_SERVER_TICK`; `ServerLifecycleEvents.SERVER_STARTING/STARTED/STOPPED`; `ServerLivingEntityEvents.ALLOW_DAMAGE` (iniettato in `LivingEntity.hurtServer` prima di `isSleeping`, `false` = nessun danno) e `AFTER_DEATH`; `UseBlockCallback` (testa di `ServerPlayerGameMode.useItemOn`, risultato ≠ PASS), `UseEntityCallback` (mixin `ServerGamePacketListenerImpl$1.onInteraction`), `AttackEntityCallback` (in `Player.attack`), `PlayerBlockBreakEvents.BEFORE`; Data Attachment `AttachmentRegistry.create(Identifier, builder.persistent(CompoundTag.CODEC).copyOnDeath())`, `AttachmentTarget.getAttached/setAttached`, storage nel playerdata in `fabric:attachments.<id>` (Fabric API `fabric-data-attachment-api-v1 1.8.49`).
- **fabric-permissions-api 0.6.1**: `me.lucko.fabric.api.permissions.v0.Permissions.check(ServerPlayer, String)`; senza provider restituisce `false`.
- **Mixin**: `Player.getDisplayName` (`@Inject` RETURN + `CallbackInfoReturnable`), `ServerPlayer.getTabListDisplayName` (RETURN), `ServerGamePacketListenerImpl.broadcastChatMessage(PlayerChatMessage)` (`@ModifyVariable` HEAD argsOnly); verifica bytecode del jar rimappato: target `method_5476` (`getDisplayName`), `RETURN`, return type `Component`.

### 25.3 Implementazione (riassunto; dettagli in `ARCHITETTURA_TECNICA.md` §20 e `PORTING_FABRIC.md`)

- **Shim**: `config/TomlConfigSpec` (Builder/comment/push/pop/define*/build, `ConfigValue` + tipi, get/set, load/reloadFromDisk/save/isLoaded, rendering TOML); `compat/ServerContext`; `perms/PermissionNode<T>`; 3 mixin in `com.serverwelcome.mixin` (`serverwelcome.mixins.json`).
- **ConfigManager**: init in `onInitialize()`; polling mtime/dimensione ogni 20 tick → `reloadCommonConfig` con stessi effetti di `onConfigReloading` (validate/log/`PrefixManager.refreshAllScheduled`/`PlayerManager.onConfigReloadScheduled`); `reloadFromCommand` rilegge anche il common da disco.
- **Persistenza**: `InternalGroups.PERSISTED` (Data Attachment persistente `copyOnDeath`, `CompoundTag`); fallback in memoria; `persistedData/persistedDataOrCreate`; path playerdata `fabric:attachments` → `serverwelcome:persisted`; `PlayerManager.getOfflinePlaytime` legge quello stesso path.
- **Bug e correzione**: al primo relog dopo il salvataggio Fabric loggava `(fabric-data-attachment-api-v1) Skipping invalid attachments: Found unknown attachment type serverwelcome:persisted` e azzerava i dati (gruppo riassegnato a `member`): l'allegato veniva registrato solo al primo accesso, dopo il caricamento del playerdata. Aggiunto `InternalGroups.register()` (forza l'inizializzazione di `AttachmentRegistry.create`) come prima riga di `ServerWelcomeMod.onInitialize()`. Dopo il fix: nessun warning e dati ripristinati al relog/restart.
- **Prefisso**: `PrefixManager` espone `applyTabListFormat(player, base)`, `applyNameFormat(player, base)`, `applyChatFormat(player, message)`; `refreshPlayerListName(player)` invia `ClientboundPlayerInfoUpdatePacket(Action.UPDATE_DISPLAY_NAME, player)` a tutti (sostituisce `refreshTabListName/refreshDisplayName`); `onPlayerLoggedOut(ServerPlayer)`. I mixin in modalità `scoreboard` sono no-op.
- **Volo/god**: `allowDamage(LivingEntity, DamageSource, float)` registrato su `ALLOW_DAMAGE`: god → `false`; player in `FLYING` con danno `DamageTypeTags.IS_FALL` → `false`. `grantFly` → `abilities.mayfly=true`, `flying=true`, `onUpdateAbilities()`; `revokeFly`/`clearFlying`/`suppressModFlight` → `mayfly=false`, `flying=false` (solo se non creativa), `onUpdateAbilities()`; `ensureFlyAbilities` ogni 10 tick. `Lang` → `clientInformation().language()`; `InvseeMenu` → `isEquippableInSlot`; `ServerWelcomeCommands` → `ServerContext.modVersion()/fabricLoaderVersion()`, callback `CommandRegistrationCallback`.
- **InteractionManager**: riscritto con i 4 callback Fabric, stessi messaggi/bypass/`try-catch`; `register()` chiamato in `onInitialize()`.

### 25.4 Test runtime (server Fabric 0.15.0 + client Fabric reale, JVM dev, `debug=true` durante i test poi `debug=false`)

- **Build**: `BUILD SUCCESSFUL`; `build/libs/serverutils-0.15.0.jar` (740.325 byte; `META-INF/jars/core-3.8.3.jar`, `toml-3.8.3.jar`, `fabric-permissions-api-0.6.1.jar`; 61 sorgenti `.java`); `fabric.mod.json` `id=serverwelcome`, `version=0.15.0`, `environment=server`.
- **Avvio**: 44 mod (Fabric API 0.141.7+1.21.11, fabric-permissions-api 0.6.1, serverwelcome 0.15.0); `Moduli caricati (11/11 attivi)`, `Gruppi caricati (3)`, `Warp caricati (1): cappella`, `Configurazione caricata: ... debug=false`, `PermissionNode disponibili (24)`, `Kit caricati (4)`; file config creati in `run/config` (`serverwelcome-common.toml` 12.980 byte con `[player]` generato, groups, kits, modules, warps); `/utils info` → `Server Utils v0.15.0 — mod server-side per Minecraft 1.21.11 (Fabric 0.20.1)`, `player=on (12/12 comandi)`, 11/11 moduli.
- **Join**: client Fabric connesso come `Dev`; `Join di Dev: pipeline schedulata tra 20 tick`, gruppo `member` al primo ingresso (poi `admin`), prefisso `[Admin] [VIP] Dev`, dialog di benvenuto solo al primo ingresso (`firstJoinOnly=true`).
- **Prefisso**: `scoreboard` → `team list` = `sw_380df991-...`, chat `<[Admin] [VIP] Dev> ritorno scoreboard`; hot reload a `events` → `team list` = `There are no teams`, chat `<[Admin] [VIP] Dev> ciao events mode` (mixin display name), tab list (Tab tenuto premuto, screenshot `fabric-tab-events.png`) `[Admin] [VIP] Dev` (mixin tab list); `applyToDisplayName=false` + `applyToChat=true` → `<Dev> [Admin] [VIP] corpo con prefisso`; `/utils prefix set Dev &e[Test] &f` → chat `<Dev> [Test] [VIP] corpo con override` e tab list `[Test] [VIP] Dev` (screenshot `fabric-tab-events-override.png`, refresh via `UPDATE_DISPLAY_NAME`); `/utils prefix clear` e ritorno a `scoreboard` → team ripristinato e chat `<[Admin] [VIP] Dev>`.
- **Gruppi/permessi**: `deop Dev` + `utils group set Dev member` → chat `/feed`, `/fly`, `/ping` → "Unknown or incomplete command"; `/utils reload`, `/utils group list` → "Incorrect argument"; `/utils info` e `/balance` disponibili; log `[debug] Permesso serverwelcome.admin per Dev: PermissionAPI -> false`; ripristinati `op Dev`, `group set Dev admin` (vip aggiuntivo già presente).
- **Economia/shop/kit**: playtime +$10 ogni 104 s (`Economia: ricompensa gioco di $10.00 accreditata a 1 player`), kill maiale con `damage ... by Dev` → +$2 (`Economia: Dev ha ucciso il mob Pig ... +$2.00`); `execute as Dev run shop buy homes_slot` → -$50, `homes:bonus 1`; `/serverkits list` (4 kit), `claim starter` (6 oggetti in inventario), `buy boom` ×2 (-$10 ciascuno, saldo 472→462), `/serverkits shop` GUI con saldo e click reale sull'offerta `succhia` → "Insufficient balance: the kit Cazzi costs $1000000.00, you have $472.00".
- **Case/warp/TPA**: `/sethome test1`, `/home test1` (messaggio 3 s, poi `Teleported to home`), `/homes`, `/delhome test1`, `/warp cappella` (3 s + `Teleported to warp`), `/warps`; `/tpa Notch` → "No player was found", `/tpaccept` → "You have no incoming TPA requests.".
- **Player Management**: `feed Dev` fame 20 saturazione 20.0; `heal Dev` con poison/slowness e vita 15 → 20.0, effetti rimossi; `fly Dev` → `abilities {mayfly: 1b, flying: 0b}` poi doppio salto reale (spazio) → `flying: 1b`, Y 73→75.16→81.90, off → `mayfly: 0b`; dimensione Nether→Overworld con `mayfly: 1b`; caduta da y=95 con fly attivo → nessun danno (20.0); `god Dev` → `/damage` generic/fall/explosion/magic/out_of_world "Target is invulnerable", `/kill` senza effetto, caduta reale y=95 vita 20.0, off → danno 4 → 17.0; `hat` (indossato, rimosso in mano, scambio, stick); `repair` (piccone `damage=100`→0, stick → suono `villager.no`), `repair all` (4 oggetti riparati: piccone, spada, elmo, scudo; stick intatto); `/ping` 0 ms; `/playtime` `0d 0h 4m` (poi `0d 0h 2m` ricalcolato dal nuovo conteggio); `/invsee Dev` GUI `Dev's Inventory` (sola lettura), `/enderchest`, `/workbench`, `/trash`, `/serverkits shop` (screenshot e click mouse verificato).
- **Suoni**: con `debug=true` log `[debug] Suono: Dev -> minecraft:entity.player.levelup (vol=0.50, pitch=1.4)` (feed/heal/kit), `entity.experience_orb.pickup` (hat/kit/casa), `ui.button.click` (fly off), `entity.villager.no` (errori), `block.note_block.bass` (delhome), `entity.enderman.teleport`/`entity.player.teleport` (teletrasporti).
- **Hot reload e reload**: modifica di `run/config/serverwelcome-common.toml` (`debug=false`→`true`, poi `mode`, `applyTo*`, ritorno ai valori NeoForge) → entro 3 s log `Configurazione ricaricata: ...` + `[debug] Configurazione ricaricata (file modificato)` + `Prefisso riapplicato ai player online`; `/utils reload` → `Configuration reloaded: 3 groups (member, vip, admin); debug=on.`.
- **Persistenza e Data Attachment**: `data get entity Dev fabric:attachments` → `{"serverwelcome:persisted": {"serverwelcome:initialized": 1b, "serverwelcome:addon_groups": {vip: 1b}, "serverwelcome:welcomed": 1b, "serverwelcome:balance": 482.0d, "serverwelcome:homes:bonus": 1, "serverwelcome:playtime": 550L, "serverwelcome:group": "admin", "serverwelcome:homes": {}}}`; file `run/world/playerdata/380df991-f603-344c-a090-369bad2a924a.dat` (GZip) contiene `fabric:attachments`, `serverwelcome:persisted`, `serverwelcome:balance/group/playtime/addon_groups/...`; dopo restart + relog: saldo 482, `homes:bonus 1`, playtime 550→560, gruppo `admin`, `vip`, nessun warning `Skipping invalid attachments`; morte per Husk in Sopravvivenza al warp + respawn (Tab+Spazio) con dati mantenuti (`copyOnDeath`).
- **Stato finale**: server e client Fabric attivi, `Dev` `[Admin] [VIP]` OP 4, Creativa, posizione (-89.5, 73, -49.5), inventario vuoto, vita/fame 20, difficulty Easy, fly/god spenti (nessun flag `serverwelcome:fly/god`), `debug=false`, 11/11 moduli; nessun ERROR/Exception della mod nel log server, nessun errore della mod nel log client (restano solo i 401 di autenticazione del client dev offline).

### 25.5 Limiti

- **Restrizioni interazione** (barili, letti, item frame, `preventBreakingBlockedBlocks`, `preventAttackingBlockedEntities`): codice portato e compilato, test live non eseguito in questa sessione (rimandato all'utente).
- Test con un solo client reale: TPA completo con due giocatori, comandi con argomento su un altro giocatore reale, `/invsee <altro>` con `invseeEditable=true`, `/enderchest <altro>`, chiusura automatica di `/invsee` all'uscita del target non ritestati su Fabric (stesso codice di NeoForge).
- LuckPerms non installato nel server di test: verificato solo il ramo "nessun provider" (`Permissions.check` → false).
- La morte di `Dev` durante il test (Husk al warp `cappella` in Sopravvivenza) è stata usata per verificare messaggio di morte con prefisso e `copyOnDeath`; lo stato è stato poi ripristinato.
- Il client dev Fabric in modalità offline logga errori di autenticazione (`401` su profile key pair) non legati alla mod.

## 26. Messaggi automatici (modulo `broadcast`) - implementazione e test (0.16.0, NeoForge + Fabric)

### 26.1 Requisiti e decisioni

- Richiesta: messaggi "universali" inviati ogni tot tempo personalizzabile, modificabili via comandi (testo e intervallo), con comando sotto `/utils`, inviati in tutti i mondi o solo in quelli scelti.
- **Modulo `broadcast`** (12° modulo, indipendente): stato in `serverwelcome-modules.toml` (`broadcast = true`, migrazione automatica) + flag `[broadcast] enabled` in `serverwelcome-common.toml`; comandi sotto `/utils broadcast` con `adminGate(ModuleId.BROADCAST)`.
- **Dati in file dedicato** `config/serverwelcome-broadcasts.toml` (stesso formato NightConfig su entrambi i loader): `intervalSeconds` (5..86400, default 300), `worlds` (`["*"]` = tutti i mondi / elenco di dimensioni), `messages` (rotazione; max 100 messaggi da 512 caratteri, niente newline). Default: 2 messaggi (`&6[Server Utils] &fBenvenuto su &e{server}&f!`, `&6[Server Utils] &fUsa &e/utils help &fper vedere i comandi disponibili.`).
- Semantica scelta: intervallo globale tra messaggi consecutivi; rotazione circolare; se nessun player è nei mondi selezionati il messaggio non viene inviato e l'indice non avanza; `send` (prossimo, avanza e azzera il timer) e `send <indice>` (specifico, non avanza); `worlds add` da `*` passa a `[dimensione]`; rimuovere l'ultima dimensione riporta a `*`; `{server}` → `welcome.serverName`; colori legacy `§`/`&`; nessun suono dedicato.

### 26.2 API verificate (vanilla 1.21.11, `javap` sul jar named)

- `net.minecraft.commands.arguments.IdentifierArgument.id()` e `IdentifierArgument.getId(context, name)` → `Identifier`: accetta `minecraft:the_nether` senza virgolette (scartati `StringArgumentType.word()` e `string()`, che rifiutano `:` con "Expected whitespace to end one argument, but found trailing data").
- `MinecraftServer.levelKeys()` → `Set<ResourceKey<Level>>`; `ResourceKey.identifier()` (in 1.21.11 non `location()`); dimensione del player: `player.level().dimension().identifier().toString()` (stesso uso di `JoinScheduler`/`TeleportDestination`).
- `ServerPlayer.sendSystemMessage(Component)`, `TextParser.applyPlaceholders(Map)` + `parseLegacy(String)`, `SharedSuggestionProvider.suggest(Collection<String>, builder)`, `IntegerArgumentType.integer(min, max)`.
- Timer: NeoForge `ServerTickEvent.Post` → `BroadcastManager.onServerTickEvent` → `onServerTick(MinecraftServer)`; Fabric `ServerTickEvents.END_SERVER_TICK` → `BroadcastManager.onServerTick(server)`.

### 26.3 Implementazione

- **`broadcast/BroadcastsConfig`** (identico nei due progetti): `loadOrCreate`/`save`; validazione tollerante con avvisi (`intervalSeconds` fuori range → 300 con avviso; `worlds` non lista/vuoto/invalido → `["*"]` con avviso; voci non valide ignorate; `*` normalizza a `["*"]`; messaggi vuoti/troppo lunghi/non testuali ignorati; oltre 100 ignorati con un avviso); scrittura con header, `worlds` inline e `messages` multiriga con escape TOML (`"`, `\`, `\n`, `\r`, `\t`, controlli).
- **`broadcast/BroadcastManager`**: stato volatile (`intervalSeconds`, `worlds`, `messages`, `nextIndex`, `ticksRemaining`); `initialize()` da `ConfigManager.initialize()`, `reloadFromDisk()` da `/utils reload` (in errore: log `Reload messaggi automatici fallita ... mantengo i messaggi precedenti (N)` e avviso `broadcast: ...`); `onServerTick` decrementa `ticksRemaining` (reset quando modulo non attivo o nessun messaggio), a zero invia `broadcastAt(server, snapshot, index, true)`, `accepts(player)` filtra per dimensione; `resetTimer()` su modifiche, enable/disable modulo (`ModuleCommands.applyEffects`), hot reload common (`ConfigManager.onConfigReloading` / `reloadCommonConfig`); `sendNext`/`sendIndex`; mutazioni sincronizzate con `AdminStatus` (`OK`, `ALREADY`, `EMPTY_TEXT`, `INVALID_TEXT`, `TOO_LONG`, `MAX_MESSAGES`, `INVALID_INDEX`, `INVALID_INTERVAL`, `INVALID_WORLD`, `ALL_WORLDS`, `WORLD_NOT_FOUND`, `SAVE_FAILED`) e scrittura su file prima dell'aggiornamento in memoria; log INFO per invii e modifiche, debug per testo inviato e skip senza destinatari. Differenza tra loader: solo `ensurePath()` (`FMLPaths.CONFIGDIR` vs `ServerContext.configDir()`) e l'adattatore `onServerTickEvent` (solo NeoForge).
- **`command/BroadcastCommands`** (identico): `adminNode()` con `list`, `add <testo>` (greedy), `set <indice> <testo>`, `remove <indice>`, `interval <secondi>` (range Brigadier 5..86400), `worlds all|add <dimensione>|remove <dimensione>` (`IdentifierArgument`, suggerimenti `WORLD_SUGGESTIONS` da `server.levelKeys()`), `send [indice]`; suggerimenti indici 1..N; messaggi IT/EN `broadcast.*` (26 chiavi) + `module.name.broadcast` + `utils.help.admin.broadcast`; `send` verifica `ModuleManager.isActive(BROADCAST)` → `common.moduleDisabled`; suoni `set`/`delete`/`success`/`click`/`error`.
- **Integrazione**: `ModuleId.BROADCAST`, `ModuleManager.isActive` (`BROADCAST_ENABLED`), `ModulesConfig.DESCRIPTIONS`, `ServerWelcomeConfig` (`[broadcast] enabled = true`), `ServerWelcomeCommands` (nodo admin, help condizionale, `utils.info.features` con `broadcast=%s (%s messaggi, %ss)`), `ConfigManager` (init, reload common, `reloadFromCommand` + log `broadcast=N`), `ModuleCommands` (`case BROADCAST -> resetTimer()`), `ServerWelcomeMod` (listener tick / chiamata in `END_SERVER_TICK`, log di avvio), `Messages` (IT/EN).

### 26.4 Test runtime NeoForge (server 0.16.0 + client reale, `debug=false`)

- Build: `build/libs/serverutils-0.16.0.jar` (357.855 byte), rimosso il jar 0.15.0; avvio: `modulo 'broadcast' mancante in [modules]: aggiunto con true`, `Moduli caricati (12/12 attivi): ..., player, broadcast`, `[broadcast] enabled = true` aggiunto in `serverwelcome-common.toml`, `Creato file messaggi automatici predefinito`, `Messaggi automatici caricati (2 messaggi, intervallo 300s, mondi: *)`.
- `/utils info` → `Server Utils v0.16.0 ... (NeoForge 21.11.42)`, `broadcast=on (2 messaggi, 300s)`, 12/12 moduli; `/utils help` → riga `/utils broadcast list | add <testo...> | set <indice> ...`; `/utils module list` → `broadcast (Messaggi automatici): attivo`.
- Comandi messaggi: `utils broadcast list` (2 messaggi, 300s, `tutti i mondi`); `interval 5` → file `intervalSeconds = 5`; `add &atest &fProva {server} {player}` → #3; `set 3 &btest2 &f{server} messaggio 3`; `set 99 testo` / `remove 99` → `Indice non valido: 99 (messaggi configurati: 3)`; `remove 3` → totale 2; `interval 1` → `Integer must not be less than 5: found 1`; `send 2` con 1 messaggio → `Indice non valido: 2 (messaggi configurati: 1)`.
- Invio automatico: dopo 5 s `Messaggi automatici: inviato messaggio 1/2 a 1 player (mondi: *)`, poi `2/2`; chat client con colori `[Server Utils] Benvenuto su Server ArcLight!` (screenshot `bc-neoforge-send.png`) e `{server}` sostituito.
- Mondi: `worlds remove minecraft:the_end` su `*` → messaggio "già inviati in tutti i mondi"; `worlds add minecraft:the_nether` → `Mondi: minecraft:the_nether`, 0 invii automatici in 6 s in Overworld, `send` → `Nessun player nei mondi selezionati (minecraft:the_nether): messaggio automatico #1 non inviato.`; Dev nel Nether → `send` `#1/2 inviato a 1 player (mondi: minecraft:the_nether)` (chat ricevuta), `send 2` `#2/2`, automatico dopo 5 s `2/2`; `worlds add minecraft:overworld` → `minecraft:the_nether, minecraft:overworld` e `send` funzionante in Overworld; `worlds remove` di entrambi → `tutti i mondi`; `worlds all` → "già inviati"; `worlds add minecraft:the_end` → solo End; `worlds remove minecraft:the_nether` → `non è tra i destinatari (mondi: minecraft:the_end)`; `worlds all` → ok; `worlds add minecraft:the_nether!` rifiutato dal parser.
- Modulo/config: `utils module disable broadcast` → info `broadcast=off (2 messaggi, 5s)`, 11/12, `utils broadcast list` → `Incorrect argument`, help senza riga, 0 invii in 6 s, file `broadcast = false`; `enable` → 1 invio in 6 s, `broadcast = true`. `[broadcast] enabled = false` via file (hot reload FML) → `broadcast=off`, `broadcast (Messaggi automatici): attivo [config: enabled=false]`, `broadcast list` stato `disattivo`, `send` → `Questa funzione è disattivata.`, 0 invii; ripristino `true` → `broadcast=on` e invii riattivati.
- `/utils reload`: file manuale (7 s, overworld, 3 messaggi con `\"` e `\\`) → `Messaggi automatici ricaricati (3 messaggi, intervallo 7s, mondi: minecraft:overworld)`, `Configurazione ricaricata: ... broadcast=3`, lista con virgolette/backslash letti correttamente; TOML rotto (`messages = [`) → `Reload messaggi automatici fallita ... mantengo i messaggi precedenti (3)`, risposta con `1 avvisi in console`, lista invariata; valori fuori regola (`intervalSeconds = 1`, `!!!non valido`, messaggi `""`/spazi) → `4 avvisi` e lista `intervallo 300 s, mondi: minecraft:overworld, minecraft:the_nether, messaggi: 1 [1] ok`.
- Ripristino default via comando (2 messaggi, 300s, `*`) e file conforme.

### 26.5 Test runtime Fabric (server 0.16.0 + client Fabric reale, `debug=false`)

- Build: `build/libs/serverutils-0.16.0.jar` (770.318 byte; 64 sorgenti); avvio: migrazione `broadcast` in modules (12/12), `TomlConfigSpec` aggiunge `[broadcast] enabled = true` in `serverwelcome-common.toml`, file `serverwelcome-broadcasts.toml` creato identico byte per byte a NeoForge (SHA-256 uguale), log `Messaggi automatici caricati (2 messaggi, intervallo 300s, mondi: *)`.
- `/utils info` → `Server Utils v0.16.0 ... (Fabric 0.20.1)`, `broadcast=on (2 messaggi, 300s)`, 12/12; help e module list ok; stessi comandi/messaggi di NeoForge (`list`, `interval 5`, `add`, `set`, `remove`, errori indice, `interval 1`).
- Automatico 5 s: `inviato messaggio 1/2 a 1 player (mondi: *)`, chat colorata `[Server Utils] Benvenuto su Server ArcLight!` (screenshot `bc-fabric-send.png`).
- Mondi: the_nether → 0 invii in Overworld, `send` senza destinatari, Dev nel Nether → `send`, `send 2`, automatico (`mondi: minecraft:the_nether`); add overworld → invio anche in Overworld; remove entrambi → `tutti i mondi`; `worlds all`, `worlds add minecraft:the_end`, `worlds remove minecraft:the_nether` → non trovato, `worlds add minecraft:the_nether!` rifiutato.
- Modulo/config: `utils module disable broadcast` → 0 invii in 6 s, file `broadcast = false`; `enable` → invii riattivati; `broadcast.enabled=false` via file (hot reload polling) → module list `[config: enabled=false]`, `send` → `Questa funzione è disattivata.`, 0 invii; ripristino → `broadcast=on`.
- `/utils reload`: file 7 s/overworld/2 messaggi con escape → `Messaggi automatici ricaricati (2 messaggi, intervallo 7s, mondi: minecraft:overworld)` e log `broadcast=2`; TOML rotto → `1 avvisi`, messaggi precedenti mantenuti; valori fuori regola → `4 avvisi`, `300 s`, 2 mondi, 1 messaggio.
- Persistenza: impostati via comando 7 s, 3° messaggio (`&dPersistenza {server}`) e `minecraft:the_end`, restart Fabric → `Messaggi automatici caricati (3 messaggi, intervallo 7s, mondi: minecraft:the_end)`; poi default ripristinati via comando e file di nuovo identico a NeoForge (hash uguale).
- Stato finale: server+client Fabric attivi, Dev `[Admin] [VIP]` OP 4 Creativa in Overworld (-89.5, 73, -49.5), inventario vuoto, vita/fame 20, difficulty Easy, `debug=false`, 12/12 moduli; nessun ERROR/Exception della mod.

### 26.6 Limiti

- Test con un solo client reale: il filtro per mondo è stato verificato spostando Dev tra Overworld e Nether; l'invio simultaneo a più giocatori in mondi diversi non è stato provato con più client.
- Il file `serverwelcome-broadcasts.toml` con `worlds` non valido o vuoto ricade su `["*"]` (tutti i mondi) con un avviso in console: se si vuole limitare i mondi usare i comandi o identificatori di dimensione validi.
- Nessun suono o effetto dedicato ai messaggi automatici nella 0.16.0 (aggiunto nella 0.17.0, vedi §27).

## 27. Suono di notifica dei messaggi automatici - implementazione e test (0.17.0, NeoForge + Fabric)

### 27.1 Requisiti e decisioni

- Richiesta: suono di notifica (tipo ding) per i messaggi automatici, attivabile/disattivabile anche da comando, udito da ogni player.
- **Configurazione** in `serverwelcome-broadcasts.toml` (stesso file del modulo `broadcast`): `soundEnabled` (default `true`), `soundId` (default `minecraft:block.note_block.pling`, "ding" della note block vanilla), `soundVolume` (0.1..2.0, default 0.9), `soundPitch` (0.5..2.0, default 1.4); chiavi mancanti → default senza avviso, valori non validi → default con avviso. Le modifiche del suono non azzerano il timer.
- **Comandi** sotto `/utils broadcast sound`: `on|off`, `set <suono>` (qualsiasi suono del registro vanilla, con suggerimenti), `volume <0.1..2.0>`, `pitch <0.5..2.0>`, `sound` senza argomenti (stato); `broadcast list` mostra la riga del suono; help aggiornato.
- **"Ogni player deve udirlo"**: il suono è inviato con `ClientboundSoundPacket` direttamente al singolo destinatario (`player.connection.send`), non con `Level.playSound` posizionale: ogni player che riceve il messaggio lo sente una volta sola, alla propria posizione, indipendentemente dalla distanza dagli altri o dalla dimensione; i player fuori dai mondi selezionati non ricevono né messaggio né suono. Rispetta `[sounds] enabled` e `[sounds] volume` (interruttore globale dei suoni della mod).

### 27.2 API verificate (`javap` sul jar named 1.21.11)

- `ServerPlayer` in 1.21.11 non ha `playNotifySound`; campo pubblico `player.connection` (`ServerGamePacketListenerImpl`), `ServerCommonPacketListenerImpl.send(Packet<?>)`.
- `ClientboundSoundPacket(Holder<SoundEvent> sound, SoundSource source, double x, double y, double z, float volume, float pitch, long seed)`; `SoundSource.MASTER`.
- `BuiltInRegistries.SOUND_EVENT.get(Identifier)` → `Optional<Holder.Reference<SoundEvent>>`; `containsKey(Identifier)`; `keySet()` → `Set<Identifier>` (usato per i suggerimenti di `sound set`).
- `IdentifierArgument.id()` + `getId(context, name)` per l'id del suono; `DoubleArgumentType.doubleArg(min, max)` per volume/pitch; `player.getRandom().nextLong()` per il seed.

### 27.3 Implementazione

- **`BroadcastsConfig`**: `Data` esteso con `soundEnabled, soundId, soundVolume, soundPitch`; `defaults()`; costanti `DEFAULT_SOUND_*`, `MIN/MAX_SOUND_VOLUME`, `MIN/MAX_SOUND_PITCH`; `round2`; parsing tollerante (`loadSoundEnabled`, `loadSoundId` con `Identifier.tryParse`, `loadRangedDouble` con range e arrotondamento); scrittura header aggiornato + `soundEnabled = ...`, `soundId = "..."`, `soundVolume = ...`, `soundPitch = ...` prima di `messages`.
- **`SoundService`** (identico nei due progetti): nuovo metodo `notification(ServerPlayer, Identifier, float, float) → boolean` con `ClientboundSoundPacket` (posizione del player, `SoundSource.MASTER`, volume scalato da `[sounds] volume`, seed casuale), log debug `Suono: <player> -> <id> (vol=..., pitch=...)`, errori in try/catch; usa gli helper esistenti `enabled()`/`scaled()`.
- **`BroadcastManager`**: campi `soundEnabled/soundId/soundVolume/soundPitch` + getter, `soundSummary()`, `fmt(double)` (2 decimali, `Locale.ROOT`), `apply`/`logLoaded` aggiornati; `saveState(BroadcastsConfig.Data)`; `setSoundEnabled` (`ALREADY` se già nello stato), `setSoundId` (`INVALID_SOUND` se `Identifier.tryParse` nullo o `!BuiltInRegistries.SOUND_EVENT.containsKey(id)`), `setSoundVolume`/`setSoundPitch` (`INVALID_VOLUME`/`INVALID_PITCH` fuori range, nessun salvataggio se invariato); `broadcastAt` invia il messaggio e poi, per ogni destinatario, `SoundService.notification`. Differenze tra loader: solo `ensurePath()` (`FMLPaths.CONFIGDIR` vs `ServerContext.configDir()`) e l'adattatore `onServerTickEvent` (solo NeoForge).
- **`BroadcastCommands`**: `SOUND_SUGGESTIONS` da `BuiltInRegistries.SOUND_EVENT.keySet()`; letterale `sound` con `executes(soundShow)` e figli `on`, `off`, `set <suono>` (`IdentifierArgument.id()`), `volume <valore>`, `pitch <valore>` (`DoubleArgumentType.doubleArg`); gestori `soundToggle`/`soundSet`/`soundVolume`/`soundPitch` con messaggi IT/EN e suoni di feedback (`set`/`delete`/`click`/`error`); `adminError` esteso con `INVALID_SOUND`, `INVALID_VOLUME`, `INVALID_PITCH`; `list` invia anche `broadcast.list.sound`.
- **`Messages`**: 10 nuove chiavi (`broadcast.list.sound`, `broadcast.sound.on.ok`, `off.ok`, `alreadyOn`, `alreadyOff`, `set.ok`, `volume.ok`, `pitch.ok`, `broadcast.err.invalidSound`, `invalidVolume`, `invalidPitch`) + `utils.help.admin.broadcast` aggiornato con `sound [on|off|set <suono>|volume <v>|pitch <v>]`; `ModulesConfig` descrizione aggiornata.
- **Nessuna modifica** a `ServerWelcomeMod`, `ConfigManager`, `ModuleCommands`, `ServerWelcomeConfig`: il suono vive dentro il modulo `broadcast` (timer e reload già esistenti).

### 27.4 Test runtime NeoForge (server 0.17.0 + client reale, `debug=true` durante i test poi `debug=false`)

- Build: `build/libs/serverutils-0.17.0.jar` (364.490 byte); rimosso il jar 0.16.0. Avvio con file 0.16 senza chiavi sound → default senza avvisi: `Messaggi automatici caricati (2 messaggi, intervallo 300s, mondi: *, suono: on (minecraft:block.note_block.pling, vol 0.90, pitch 1.40))`.
- `/utils info` → `Server Utils v0.17.0 - mod server-side per Minecraft 1.21.11 (NeoForge 21.11.42)`, `broadcast=on (2 messaggi, 300s)`, 12/12; `/utils help` → `... | send [indice] | sound [on|off|set <suono>|volume <v>|pitch <v>] - messaggi automatici`; `utils broadcast list` → `Suono di notifica: attivo (suono minecraft:block.note_block.pling, volume 0.90, pitch 1.40)`; `utils broadcast sound` → stessa riga.
- Suono attivo: `utils broadcast send 1` (da RCON, nessun suono di feedback del comando) → log `[debug] Suono: Dev -> minecraft:block.note_block.pling (vol=0.90, pitch=1.4)` e `[debug] Broadcast: testo inviato: '&6[Server Utils] &fBenvenuto su &e{server}&f!' (suono=on (minecraft:block.note_block.pling, vol 0.90, pitch 1.40))`; messaggio in chat.
- `sound off` → `Suono di notifica dei messaggi automatici disattivato.`; secondo `off` → `Il suono di notifica è già disattivato.`; `list` → `disattivo (...)`; `send 1` → messaggio inviato, nessuna riga `Suono:` e debug `(suono=off)`. `sound on` → `attivato (suono ..., volume 0.90, pitch 1.40).`; secondo `on` → `è già attivo`; `send` → suono di nuovo loggato.
- `sound set minecraft:entity.experience_orb.pickup` → `Suono di notifica impostato su 'minecraft:entity.experience_orb.pickup'.`; `send` → `[debug] Suono: Dev -> minecraft:entity.experience_orb.pickup (vol=0.90, pitch=1.4)`; `sound set minecraft:non_esiste` → `Suono non valido: 'minecraft:non_esiste' (esempio: minecraft:block.note_block.pling).`; `sound set minecraft:block.note_block.pling` → default.
- `sound volume 0.5`, `sound pitch 0.8` → `send` → `[debug] Suono: Dev -> minecraft:block.note_block.pling (vol=0.50, pitch=0.8)`; `volume 0.05` / `3` e `pitch 0.2` / `3` rifiutati da Brigadier (`Double must not be less than 0.1 / more than 2.0`, `less than 0.5`); ripristino 0.9 / 1.4.
- `[sounds] enabled=false` via hot reload FML → `send 1` messaggio regolare ma 0 righe `Suono:`; ripristino `true` → 1 suono. Filtro mondi: `worlds add minecraft:the_nether` con Dev in Overworld → `send 1` `Nessun player nei mondi selezionati...` e 0 suoni; Dev nel Nether → `send 1` inviato a 1 player e 1 suono; ritorno `worlds all`.
- Automatico (intervallo 5 s): `[debug] Suono: Dev -> minecraft:block.note_block.pling (vol=0.90, pitch=1.4)`, `Messaggi automatici: inviato messaggio 1/2 a 1 player (mondi: *)`, `[debug] Broadcast: testo inviato: '...' (suono=on (...))`.
- Persistenza: impostati via comando `experience_orb.pickup`, volume 0.7, pitch 1.1, `sound off`; restart NeoForge → `Messaggi automatici caricati (2 messaggi, intervallo 300s, mondi: *, suono: off)` e `broadcast list` → `disattivo (suono minecraft:entity.experience_orb.pickup, volume 0.70, pitch 1.10)`; ripristinati i default (on, `note_block.pling`, 0.9, 1.4), file riscritto con `soundEnabled = true`, `soundId = "minecraft:block.note_block.pling"`, `soundVolume = 0.9`, `soundPitch = 1.4`.

### 27.5 Test runtime Fabric (server 0.17.0 + client Fabric reale, `debug=true` durante i test poi `debug=false`)

- Build: `build/libs/serverutils-0.17.0.jar` (776.844 byte; 64 sorgenti); file `serverwelcome-broadcasts.toml` di default copiato da NeoForge identico byte per byte (hash SHA-256 uguale); avvio: `Messaggi automatici caricati (2 messaggi, intervallo 300s, mondi: *, suono: on (minecraft:block.note_block.pling, vol 0.90, pitch 1.40))`; `/utils info` → `Server Utils v0.17.0 ... (Fabric 0.20.1)`, `broadcast=on (2 messaggi, 300s)`, 12/12; `list`/`sound` con riga del suono.
- Suono attivo: `send 1` → `[debug] Suono: Dev -> minecraft:block.note_block.pling (vol=0.90, pitch=1.4)` + messaggio; `sound off` (secondo `off` → già disattivato) → `send 1` senza riga `Suono:`, debug `(suono=off)`; `sound on` → suono di nuovo; `sound set minecraft:entity.experience_orb.pickup` → `Suono: Dev -> minecraft:entity.experience_orb.pickup`; `sound set minecraft:non_esiste` → `Suono non valido...`; ritorno a `note_block.pling`.
- `sound volume 0.5` / `sound pitch 0.8` → `Suono: Dev -> ... (vol=0.50, pitch=0.8)`; range volume/pitch rifiutati da Brigadier; ripristino 0.9/1.4.
- `[sounds] enabled=false` via hot reload polling → 0 suoni di notifica; ripristino `true` → 1 suono; filtro mondi (Overworld vs Nether) → suono solo nel Nether; ritorno `worlds all`; automatico 5 s → `[debug] Suono: Dev -> ...pling`, `inviato messaggio 1/2 ...`, `(suono=on (...))`.
- `/utils reload` con file manomesso (`soundEnabled = "yes"`, `soundId = "non valido!!"`, `soundVolume = 5`, `soundPitch = 0.1`) → `4 avvisi in console`: `soundEnabled non booleano: uso true`, `soundId non valido 'non valido!!': uso minecraft:block.note_block.pling`, `soundVolume=5.0 fuori intervallo (0.1..2.0): uso 0.9`, `soundPitch=0.1 fuori intervallo (0.5..2.0): uso 1.4`; lista con i default; ripristinato il file di default via reload.
- Persistenza: `experience_orb.pickup`, volume 0.6, pitch 1.2, `sound off`; restart Fabric → `... suono: off` e lista `disattivo (suono minecraft:entity.experience_orb.pickup, volume 0.60, pitch 1.20)`; ripristinati i default via comando e file di nuovo identico a NeoForge.
- Stato finale Fabric: server+client attivi, Dev `[Admin] [VIP]` OP 4 Creativa in Overworld (-89.5, 73, -49.5), inventario vuoto, vita/fame 20, difficulty Easy, `debug=false`, 12/12 moduli; nessun ERROR/Exception della mod.

### 27.6 Limiti

- La resa audio non è ascoltabile dall'ambiente di test: verificati il pacchetto inviato al singolo destinatario (`ClientboundSoundPacket` con `player.connection.send`), il log debug `Suono:` per ogni destinatario e l'assenza di invio con suono off, `[sounds] enabled=false` o fuori dai mondi selezionati.
- Test con un solo client reale: l'invio del suono a più destinatari contemporaneamente non è stato osservato con più client, ma il codice invia un pacchetto distinto per ciascun destinatario nel loop di `broadcastAt`.
- Il suono è in `SoundSource.MASTER`: se il client ha il volume Master a zero (o `[sounds] enabled=false` / `volume=0` sul server) non viene udito; gli altri cursori di categoria del client non lo attenuano.

## 28. Sicurezza dei permessi - audit e hardening anti-escalation (0.18.0, NeoForge + Fabric)

### 28.1 API verificate (`javap` sul jar named 1.21.11)

- `CommandSourceStack`: `private final CommandSource source`; `withEntity(Entity)` (usato da `/execute as`) crea un nuovo stack copiando `source`, `permissions`, `silent`, callback, anchor, signingContext e chainer e sostituendo solo `entity`, `textName` e `displayName`; `getPlayer()` e `isPlayer()` leggono `entity`; `permissions()` resta il `PermissionSet` del chiamante originale.
- `ExecuteCommand.register`: `requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))` → `/execute` richiede OP level 2 in vanilla.
- `ServerPlayer`: `private final CommandSource commandSource` inizializzato nel costruttore a `new ServerPlayer$3(this)`; `public CommandSource commandSource()` lo restituisce; `public CommandSourceStack createCommandSourceStack()` usa proprio `commandSource()` come `source`; `ServerGamePacketListenerImpl` costruisce lo stack dei comandi chat con `player.createCommandSourceStack()`. Quindi per un player il campo `source` è l'istanza unica del player (non il `ServerPlayer` stesso), e `execute as` la conserva.
- **NeoForge Mixin**: `ModFileParser$MixinConfig` (loader 10.0.36) legge le voci `[[mixins]]` di `neoforge.mods.toml` con `config`; il `neoforge.mods.toml` di NeoForge 21.11.42 usa `[[mixins]] config = "neoforge.mixins.json"`; `net.fabricmc:sponge-mixin:0.16.5+mixin.0.8.7` è nel `compileClasspath`/`runtimeClasspath` NeoForge; il jar universale NeoForge usa nomi Mojang (`net/minecraft/core/MappedRegistry` in `MappedRegistryAccessor`), quindi `@Accessor("source")` vale a runtime.
- **Fabric**: Loom rimappa `@Accessor("source")` a intermediary nel jar di produzione (verificato con `javap -v`: `value="field_9819"`).

### 28.2 Vulnerabilità e correzione

- **Entity spoofing con `execute as`**: `canAdmin`, `PlayerPermissions.has` e `WarpsCommands.canManageFromSource` usavano `source.getPlayer()` (entity corrente). Con `/execute as <admin>` i permessi venivano valutati sull'admin sostituito invece che sul chiamante. In vanilla `/execute` richiede OP level 2 (già admin per progetto), quindi non era sfruttabile su server vanilla senza altri mod/plugin che concedessero `/execute` a non-OP; corretto comunque come difesa in profondità.
- **`PermissionManager.callerPlayer(CommandSourceStack)`** (entrambi i loader): legge `source` originale via `CommandSourceStackAccessor` (Mixin `com.serverwelcome.mixin.CommandSourceStackAccessor`, `@Accessor("source")`), poi `resolveCaller`: se `source` è un `ServerPlayer` lo usa, altrimenti confronta per identità con `player.commandSource()` dei giocatori online (`server.getPlayerList().getPlayers()`). Nessuna corrispondenza → `null` (console/RCON/command block/funzioni). Eccezioni → WARN + `null` (fail-closed). Debug log `Chiamante comando: player=<x> (entity=<y>)` / `sorgente non-player (entity=<y>)`.
- **Applicazione**: `ServerWelcomeCommands.canAdmin` (caller player → `PermissionManager.canAdmin(caller)`; altrimenti `source.permissions().hasPermission(COMMANDS_GAMEMASTER)`), `PlayerPermissions.has` (stesso schema), `WarpsCommands.canManageFromSource` (caller player → `WarpManager.canManage(caller)`; altrimenti permesso del command source). Il controllo `source.permissions()` non viene più usato come scorciatoia quando esiste un chiamante player (i permessi del player includono già il suo OP level 2).
- **Mixin NeoForge**: `serverwelcome.mixins.json` in `src/main/resources`, `[[mixins]] config = "serverwelcome.mixins.json"` in `neoforge.mods.toml`; prima della correzione la mod non aveva mixin su NeoForge. Su Fabric aggiunto `CommandSourceStackAccessor` a `serverwelcome.mixins.json`.
- **Audit degli altri punti**: `/utils` admin tutti con `requires(canAdmin)`/`adminGate`; `module`/`player enable|disable` sempre disponibili agli admin; comandi pubblici con argomento player (`/balance <player>`) con `requires(canAdmin)`; Player Management `.others` con `canUseOthers` e ricontrollo in `resolveTarget`; `/serverkits claim` nega kit permanenti non sbloccati e singoli; `/shop` valida le offerte; `/setwarp`/`/delwarp` con `canManageFromSource`; `/warp` con `canUse`; `/tpa` con richieste validate per mittente/destinatario; gruppi/permessi validati con regex e match esatto; nessun dato player scrivibile dal client (Data Attachment non sync, `PlayerPersisted`).

### 28.3 Test runtime NeoForge 0.18.0 + client reale (`debug=true` durante i test poi `debug=false`)

- Avvio: log `Mixing CommandSourceStackAccessor from serverwelcome.mixins.json into net.minecraft.commands.CommandSourceStack`; `/utils info` → `Server Utils v0.18.0` (NeoForge 21.11.42), 12/12; nessun errore mixin.
- Dev deoppato + gruppo `member` (OP 0), chat client: `/utils broadcast list`, `/utils broadcast sound off`, `/utils reload`, `/utils group set Dev admin`, `/utils module disable broadcast`, `/utils player disable` → `Incorrect argument for command`; `/feed`, `/fly`, `/god`, `/setwarp evil` → `Unknown or incomplete command`; `/warps` e `/balance` ok; log `Chiamante comando: player=Dev (entity=Dev)` + `Permesso serverwelcome.admin per Dev: PermissionAPI -> false`; suono di notifica ancora attivo (nessuna modifica).
- RCON `execute as Dev run ...` con Dev member/OP 0: `utils help` → sezione `Admin commands` presente; log `Chiamante comando: sorgente non-player (entity=Dev)`; `utils broadcast list`, `utils reload`, `feed Dev`, `setwarp securitytest` ok; `delwarp securitytest` ok.
- Dev deoppato + gruppo `admin` (OP 0), chat: `/utils broadcast list` e `/utils help` (admin) ok, log `Chiamante comando: player=Dev (entity=Dev)` + `Permesso serverwelcome.admin per Dev: concesso dal gruppo interno 'admin'`; `/setwarp secwarp` e `/delwarp secwarp` ok.
- Dev `member` OP 0 + `utils group perm add member serverutils.feed`: chat `/feed` → `Hunger restored.`; `utils group perm remove member serverutils.feed`: `/feed` → `Unknown or incomplete command` (log permessi `PermissionAPI -> false`).
- Ripristino: `group set Dev admin`, `group add Dev vip`, `op Dev`, `debug=false`; `/utils group get Dev` → admin + vip, `broadcast list` ok; nessun ERROR/Exception.

### 28.4 Test runtime Fabric 0.18.0 + client Fabric reale (`debug=true` durante i test poi `debug=false`)

- Avvio senza errori mixin (accessor `field_9819` nel jar); `/utils info` → `Server Utils v0.18.0 ... (Fabric 0.20.1)`, 12/12, broadcast e suono attivi.
- Dev deoppato + `member` (OP 0), chat: `/utils broadcast list`, `/utils broadcast sound off`, `/utils reload`, `/utils group set Dev admin` → `Incorrect argument`; `/feed`, `/setwarp evil` → `Unknown or incomplete command`; `/warps` ok; log `Chiamante comando: player=Dev (entity=Dev)` + `PermissionAPI -> false`.
- RCON `execute as Dev run utils help` con Dev member → `Admin commands` presente; log `Chiamante comando: sorgente non-player (entity=Rcon)` per i comandi RCON.
- Dev deoppato + `admin` (OP 0), chat: `/utils broadcast list`, `/setwarp secwarp`, `/delwarp secwarp` ok; `member` + `serverutils.feed` OP 0 → `/feed` ok, rimosso → negato.
- Ripristino `admin` + `vip`, `op Dev`, `debug=false`; Dev `[Admin] [VIP]` OP 4 Creativa, inventario vuoto, vita/fame 20, posizione base, difficulty Easy; nessun ERROR/Exception della mod.

### 28.5 Limiti residui

- OP level 2+ è amministratore per progetto (catena gruppo interno → OP level 2 → provider esterno): un player con OP 2 ha tutti i permessi della mod, come documentato.
- Non testabile in gioco con un client normale un `/execute` eseguito da un player non-OP (in vanilla richiede OP 2): la correttezza del chiamante è verificata con chat player (`player=Dev`) e `execute as Dev` da RCON (`sorgente non-player`, entity=Dev), più verifica bytecode di `withEntity`.
- Con un provider permessi esterno (LuckPerms su Fabric / handler `PermissionAPI` su NeoForge) l'esito dei nodi `serverwelcome.*`/`serverutils.*` dipende dalla configurazione del provider (admin); i gruppi interni e l'OP vengono comunque valutati prima del provider.

## 29. Messaggi automatici per-broadcast: testo, intervallo e suono indipendenti (0.19.0, NeoForge + Fabric)

### 29.1 Requisiti, schema e migrazione

- Richiesta: poter decidere **per ogni broadcast** testo, intervallo e suono di notifica (oltre ai mondi globali).
- **Formato 0.19** di `serverwelcome-broadcasts.toml`: `worlds` globale; lista di tabelle `[[broadcasts]]` con `text`, `intervalSeconds` (5..86400, default 300), `soundEnabled` (default true), `soundId` (default `minecraft:block.note_block.pling`), `soundVolume` (0.1..2.0, default 0.9), `soundPitch` (0.5..2.0, default 1.4). Lista vuota = `broadcasts = []`. Default (file nuovo): 2 broadcast con 300 s e suono ding attivo 0.9/1.4.
- **Semantica intervallo**: `intervalSeconds` di un broadcast = secondi di attesa **prima** di quel broadcast (dopo il precedente, o dall'avvio per il primo). Dopo l'invio di i il timer viene ricaricato con l'intervallo di i+1; senza destinatari l'indice non avanza e si riprova dopo l'intervallo dello stesso broadcast.
- **Migrazione**: un file 0.16-0.18 (chiavi globali `intervalSeconds`/`sound*` + `messages` stringa) viene convertito in memoria in `[[broadcasts]]` con gli stessi valori globali per ogni voce, `migrated=true`, log `File messaggi automatici in formato 0.16-0.18: convertito a [[broadcasts]] (N broadcast)` e riscrittura del file nel nuovo formato (all'avvio e a `/utils reload`).
- **Validazione per voce**: `broadcasts[i]` non tabella / `text` mancante, vuoto, con a capo o > 512 → voce ignorata con avviso; `intervalSeconds` fuori 5..86400 o non numerico → 300 con avviso; `soundEnabled` non booleano → true; `soundId` non valido → default pling; `soundVolume`/`soundPitch` fuori range → default con avviso; oltre 100 voci ignorate con un avviso. Campi mancanti → default senza avviso.

### 29.2 Implementazione

- **`broadcast/BroadcastsConfig`**: `record Entry(String text, int intervalSeconds, boolean soundEnabled, String soundId, double soundVolume, double soundPitch)`, `record Data(List<String> worlds, List<Entry> broadcasts)`, `record LoadResult(Data data, boolean created, boolean migrated, List<String> warnings)`; `defaultEntry`, `defaults`, `loadOrCreate` (ramo `broadcasts` / ramo legacy `messages` → `migrateLegacy`), helper `readInterval/readSoundEnabled/readSoundId/readRangedDouble` con label `broadcasts[i].<campo>`, `loadWorlds` invariato; `writeFile` scrive `worlds` e per ogni voce un blocco `[[broadcasts]]` (testo, intervallo, 4 campi suono); costanti `MAX_BROADCASTS=100`, `MAX_TEXT_LENGTH=512`.
- **`broadcast/BroadcastManager`**: lista `List<BroadcastsConfig.Entry> broadcasts` (niente più campi globali intervallo/suono); `broadcast(int)` 1-based; `intervalTicks(snapshot, index)`; `resetTimer()` usa l'intervallo del broadcast puntato da `nextIndex`; `onServerTick` a scadenza invia `broadcastAt(..., true)` e ricarica il timer con `intervalTicks(snapshot, nextIndex)` (se non inviato `nextIndex` resta); `broadcastAt` usa `Entry` per testo, suono (per-destinatario) e log `(intervallo=Xs, suono=...)`; `sendNext`/`sendIndex` invariati nella semantica; `logLoaded` stampa `(N messaggi, intervalli: ..., mondi: ...)`; `apply`/`migrateFile` per la migrazione; mutazioni: `addBroadcast` (default entry), `setBroadcastText`, `removeBroadcast`, `setBroadcastInterval(oneBased, seconds)`, `setBroadcastSoundEnabled/Id/Volume/Pitch(oneBased, ...)` (via `replaceBroadcast` + `saveState(new Data(worlds, next))`; il suono non azzera il timer, testo/intervallo/struttura sì); `soundSummary(Entry)`; `Result`/`AdminStatus` invariati (`INVALID_INDEX` con indice richiesto).
- **`command/BroadcastCommands`**: `interval <indice> <secondi>`; `sound <indice> [on|off|set <suono>|volume <v>|pitch <v>]` (`sound <indice>` mostra `broadcast.sound.show`); `list` con `[i] (Xs) testo` + riga indentata `broadcast.list.sound`; `add` usa i default 300 s/ding; `set`/`remove`/`worlds`/`send` invariati; `adminError` con messaggi `#indice`; suggerimenti indici 1..N e suoni dal registro.
- **`Messages`**: aggiornate `broadcast.list.header` (stato, mondi, numero broadcast), `broadcast.list.entry` (`[%s] (%ss) %s`), `broadcast.sound.show`, `broadcast.interval.ok`, `broadcast.sound.on.ok/off.ok/alreadyOn/alreadyOff/set.ok/volume.ok/pitch.ok` (con indice), `utils.help.admin.broadcast` (`interval <indice> <secondi>`, `sound <indice> [...]`), `utils.info.features` (`broadcast=%s (%s messaggi)`).
- **`ServerWelcomeCommands`**: `info` passa `BroadcastManager.broadcasts().size()` (niente argomento intervallo). **`ConfigManager`**: log reload `broadcast=N` con `BroadcastManager.broadcasts().size()`. **Nessuna modifica** a `ServerWelcomeMod`, `ModuleCommands`, `ServerWelcomeConfig` (resetTimer su enable/disable e hot reload già presenti).
- **Differenze tra loader**: solo `ensurePath()` (`FMLPaths.CONFIGDIR` vs `ServerContext.configDir()`) e l'adattatore `onServerTickEvent` (solo NeoForge).

### 29.3 Test runtime NeoForge 0.19.0 + client reale (`debug=true` durante i test poi `debug=false`)

- Build: `build/libs/serverutils-0.19.0.jar` (370.575 byte); avvio su file 0.18 (2 messaggi, 300 s, ding): `File messaggi automatici in formato 0.16-0.18: convertito a [[broadcasts]] (2 broadcast)`, `Messaggi automatici caricati (2 messaggi, intervalli: 300s, 300s, mondi: *)`; file riscritto con 2 `[[broadcasts]]` completi; `list` → `Messaggi automatici: attivo, mondi: tutti i mondi, broadcast: 2`, `[1] (300s) ...` + `Suono di notifica: attivo (suono minecraft:block.note_block.pling, volume 0.90, pitch 1.40)`.
- Per-broadcast: `interval 1 5`, `interval 2 9`, `sound 1 set minecraft:entity.experience_orb.pickup`, `sound 1 volume 0.6`, `sound 1 pitch 1.2`, `sound 2 off`; file aggiornato (entry 1: 5 s, experience_orb 0.6/1.2; entry 2: 9 s, `soundEnabled = false`), `list` coerente, `sound 1`/`sound 2` mostrano stato/id/volume/pitch.
- Invii manuali: `send 1` → `[debug] Suono: Dev -> minecraft:entity.experience_orb.pickup (vol=0.60, pitch=1.2)` + `Broadcast: testo inviato: '...' (intervallo=5s, suono=on (...))`; `send 2` → nessuna riga `Suono:`, debug `(intervallo=9s, suono=off)`.
- Automatico: dopo reset timer, `inviato messaggio 2/2` alle 20:48:22, `1/2` alle 20:48:27 (+5 s = intervallo di #1), `2/2` alle 20:48:36 (+9 s = intervallo di #2), `1/2` alle 20:48:41 (+5 s); suono experience_orb 0.60/1.2 solo con #1, nessun suono con #2.
- Errori/range: `interval 99 10`, `sound 99 on`, `set 99 testo`, `remove 99`, `send 99` → `Indice non valido: 99 (messaggi configurati: 2)`; `interval 1 1`, `volume 0.05`, `pitch 3` rifiutati da Brigadier; `sound 1 set minecraft:non_esiste` → `Suono non valido...`.
- `add &aTerzo broadcast di prova` → #3 con `(300s)` e suono pling attivo 0.90/1.40; `set 3`, `interval 3 7`, `sound 3 set minecraft:block.note_block.bell`, `sound 3 off` (secondo `off` → già disattivato), `list`, `remove 3`; `sound 3 on` su suono già attivo → già attivo.
- `/utils reload` con file 0.19 manomesso (`broadcasts[0]` text vuoto; `broadcasts[1]` interval 1, soundEnabled "yes", soundId "non valido!!", soundVolume 5, soundPitch 0.1; `broadcasts[2]` senza text; `broadcasts[3]` valido) → 7 avvisi in console (`broadcasts[0]: 'text' vuoto, broadcast ignorato`, `broadcasts[1].intervalSeconds=1 fuori intervallo ...`, `broadcasts[1].soundEnabled non booleano: uso true`, `broadcasts[1].soundId non valido ...`, `broadcasts[1].soundVolume=5.0 fuori intervallo ... uso 0.9`, `broadcasts[1].soundPitch=0.1 fuori intervallo ... uso 1.4`, `broadcasts[2]: 'text' mancante, broadcast ignorato`) e lista con 2 broadcast validi con i default applicati; ripristinati i 2 broadcast predefiniti (300 s, ding 0.9/1.4) via comando, file 0.19 completo.

### 29.4 Test runtime Fabric 0.19.0 + client Fabric reale (`debug=true` durante i test poi `debug=false`)

- Build: `build/libs/serverutils-0.19.0.jar` (782.499 byte; 65 sorgenti). Avvio su file 0.18 personalizzato (3 messaggi, 1000 s, ding): `File messaggi automatici in formato 0.16-0.18: convertito a [[broadcasts]] (3 broadcast)`, `Messaggi automatici caricati (3 messaggi, intervalli: 1000s, 1000s, 1000s, mondi: *)`; file riscritto in `[[broadcasts]]` preservando testi, intervalli e suono.
- Per-broadcast: `interval 1 5`, `interval 2 8`, `interval 3 6`, `sound 1 set minecraft:entity.experience_orb.pickup`, `sound 1 volume 0.6`, `sound 1 pitch 1.2`, `sound 2 off`, `sound 3 set minecraft:block.note_block.bell`; file e `list` coerenti.
- Invii manuali: `send 1` → `Suono: Dev -> minecraft:entity.experience_orb.pickup (vol=0.60, pitch=1.2)` e debug `(intervallo=5s, suono=on (...))`; `send 2` → nessun suono, `(intervallo=8s, suono=off)`; `send 3` → `Suono: Dev -> minecraft:block.note_block.bell (vol=0.90, pitch=1.4)` e `(intervallo=6s, suono=on (...))`.
- Automatico: `send` del prossimo (#2 alle 20:51:34) → #3 alle 20:51:40 (+6 s, intervallo di #3, suono bell), #4 (aggiunto dall'utente con intervallo 5 s) alle 20:51:48 (+5 s, pling), #1 alle 20:51:53 (+5 s, experience_orb 0.60/1.2) — ogni attesa è l'intervallo del broadcast inviato.
- Errori/range: `sound 99 on`, `interval 99 10` → `Indice non valido: 99 (messaggi configurati: 3)`; `sound 1 set minecraft:non_esiste` → `Suono non valido...`; `interval 1 1` → range Brigadier.
- Al termine: configurazione di prova riportata allo stato scelto dall'utente sul server Fabric (un broadcast con intervallo 5 s e suono pling attivo 0.90/1.40), `debug=false`; nessun ERROR/Exception della mod.

### 29.5 Limiti

- Test con un solo client reale; il timer è stato verificato con intervalli brevi (5–9 s) e log con timestamp.
- Il campo `intervalSeconds` di un broadcast è l'attesa **prima** di quel broadcast (non dopo): documentato nel file, in `CONFIGURAZIONE.md` e in `ARCHITETTURA_TECNICA.md` §21.5.
- Un file 0.19 modificato a mano con valori non validi viene corretto solo in memoria finché non si salva da comando (o si riavvia con un comando che riscrive); `/utils reload` segnala gli avvisi in console.

## 30. Cooldown dei kit (0.20.0, NeoForge + Fabric)

### 30.1 Requisiti e schema

- Richiesta: possibilità di impostare un cooldown per ogni kit, con parità di comportamento tra NeoForge e Fabric.
- **Dati kit** (`Kit`): nuovo campo `int cooldownSeconds` (0 = nessun cooldown; clamp a 0 in costruttore); `hasCooldown()`.
- **File `serverwelcome-kits.toml`**: `cooldownSeconds = N` per ogni `[[kits]]` (dopo `price`); range 0..604800 secondi (7 giorni), intero. Campo mancante = 0 senza avviso (file 0.8-0.19 compatibili); non numerico, non intero (es. `12.5`), negativo o oltre 604800 → 0 con avviso `kits['<id>'].cooldownSeconds ... uso 0`. `KitsConfig.save` riscrive il campo per tutti i kit alla prima modifica da comando.
- **Semantica**: il cooldown è l'attesa tra un riscatto/acquisto riuscito e il successivo dello stesso kit; vale per `free`, `permanent` (sbloccato o primo acquisto) e `single`; blocca prima di qualunque addebito/sblocco/consegna; `give` admin non controlla e non imposta il cooldown; `create` parte da 0 e `replace`/`set`/`displayname` mantengono il valore.
- **Persistenza**: scadenze per player in `PlayerPersisted` sotto `serverwelcome:kit_cooldowns` (`kitId → epoch millis`), come `serverwelcome:kits`; sopravvivono a logout, morte/respawn e riavvio; kit con cooldown 0 non scrivono nulla e ignorano scadenze residue; cambiare `cooldownSeconds` non azzera i timer attivi.

### 30.2 Implementazione

- **`kit/Kit`**: record `(id, displayName, type, price, cooldownSeconds, items)`; clamp `cooldownSeconds < 0 → 0`; `hasCooldown()`.
- **`config/KitsConfig`**: costanti `DEFAULT_COOLDOWN_SECONDS = 0`, `MAX_COOLDOWN_SECONDS = 604800`; header aggiornato; `loadOrCreate` legge `cooldownSeconds` con `readCooldown` (assente → 0; `Number` con `doubleValue()` finito, intero (`value == Math.rint(value)`) e in 0..604800 → cast a int; altrimenti avviso e 0); `new Kit(..., cooldownSeconds, items)`; `save` scrive `cooldownSeconds = N` dopo `price`. `KitsConfig` è identico su NeoForge e Fabric.
- **`kit/KitManager`**: `KEY_KIT_COOLDOWNS = "serverwelcome:kit_cooldowns"`; `cooldownRemainingSeconds(player, kit)` (0 se player/kit null o `!kit.hasCooldown()`, altrimenti legge `getLongOr(kit.id(), 0L)` da `PlayerPersisted` e restituisce `(remaining + 999) / 1000` se `until > now`); `blockedByCooldown(player, kit)` (se > 0: `msg(player, YELLOW, "kit.cooldown", remaining, kit.displayName())`, `SoundService.error`, `ConfigManager.debug("Kit: {} in cooldown per '{}' ({}s rimanenti)", ...)`, ritorna `true`); `markCooldown(player, kit)` (solo se `hasCooldown()`: crea/riusa il compound e `putLong(kit.id(), now + cooldownSeconds * 1000L)`). In `useKit` controllo di `blockedByCooldown` subito dopo `find` e `markCooldown` dopo ogni `giveKitItems` (free, permanent già sbloccato, acquisto permanent, acquisto single); in `claimKit` controllo in `FREE` e in `PERMANENT` dopo il controllo `ownsPermanent`, `markCooldown` dopo `giveKitItems`; `give` admin (in `KitCommands`) chiama direttamente `giveKitItems`. `AdminStatus.INVALID_COOLDOWN`; `setCooldown(rawId, seconds)` (INVALID_ID/NOT_FOUND/INVALID_COOLDOWN/SAVE_FAILED, sostituisce il record con `seconds`, salva, log `Kit '{}': cooldown impostato a {} secondi`); costruttori aggiornati in `create` (0), `replaceItems`/`setDisplayName`/`setTypePrice` (mantengono `existing.cooldownSeconds()`).
- **`command/KitCommands`**: nodo admin `kit cooldown <id> <seconds>` (`StringArgumentType.word()` con `KIT_SUGGESTIONS`, `IntegerArgumentType.integer(0, KitsConfig.MAX_COOLDOWN_SECONDS)`); `setCooldown` usa `KitManager.setCooldown`, messaggio `kit.admin.cooldown.set` (`Cooldown del kit '%s' impostato a %s secondi (0 = nessun cooldown).`), debug `Comando kit cooldown di {}: kit '{}' cooldown={}s`; `adminError` mappa `INVALID_COOLDOWN` → `kit.err.invalidCooldown` con `MAX_COOLDOWN_SECONDS`; `cooldownLabel(source, viewer, kit)` → `nessuno` se 0, altrimenti `N s` più `(disponibile tra M s)` se viewer in cooldown; `list` e `adminList` passano l'etichetta alle righe aggiornate.
- **`shop/ShopCatalog.buildKitIcon`**: se `kit.hasCooldown()` aggiunge alla lore `kit.icon.cooldown` (`Cooldown: %s s`) e, se il viewer è in cooldown, `kit.icon.cooldownRemaining` (`Disponibile tra: %s s`, giallo).
- **`text/Messages`**: nuove chiavi `kit.cooldown`, `kit.cooldown.none`, `kit.cooldown.short`, `kit.cooldown.remaining`, `kit.icon.cooldown`, `kit.icon.cooldownRemaining`, `kit.err.invalidCooldown`, `kit.admin.cooldown.set`; aggiornate `kit.list.entry.free/permanent/single` e `kit.admin.list.entry.free/entry` (argomento cooldown), `utils.help.admin.kit` (aggiunge `cooldown`).
- **Differenze tra loader**: nessuna logica propria; `Kit`, `KitsConfig`, `KitCommands`, `ShopCatalog`, `Messages` (a meno del titolo `Fabric %s`/`NeoForge %s`) sono identici; in `KitManager` cambiano solo `FMLPaths.CONFIGDIR`/`ServerContext.configDir()` e `onServerStarted(ServerStartedEvent)`/`onServerStarted(MinecraftServer)`. La persistenza usa lo stesso meccanismo `PlayerPersisted` (NeoForge: `PlayerPersisted` nel playerdata; Fabric: Data Attachment `fabric:attachments` → `serverwelcome:persisted`).

### 30.3 Test runtime NeoForge 0.20.0 + client reale (`debug=true` durante i test poi `debug=false`)

- Build: `build/libs/serverutils-0.20.0.jar` (373.761 byte; 59 sorgenti).
- File 0.19 senza `cooldownSeconds` (4 kit utente: starter, vip, boom, succhia): `Kit caricati (4)` senza avvisi; `/serverkits list` e `/utils kit list` → `cooldown: nessuno` per tutti.
- `/utils kit cooldown starter 8` → `Cooldown del kit 'starter' impostato a 8 secondi (0 = nessun cooldown).`; `kit list` e `serverkits list` → `cooldown: 8 s`; file riscritto con header 0.20 e `cooldownSeconds` per ogni kit (`starter=8`, `vip=0`, `boom=0`, `succhia=0`).
- Errori/range: `utils kit cooldown nope 5` → `Kit 'nope' inesistente.`; `utils kit cooldown starter -1` → `Integer must not be less than 0: found -1`; `starter 604801` → `Integer must not be more than 604800: found 604801`.
- Kit gratuito `starter`: `execute as Dev run serverkits claim starter` riuscito (log `You claimed the kit Capppella.`); secondo `claim` immediato → `Wait 8 more seconds before claiming the kit Capppella.` e log `Dev in cooldown per 'starter' (8s rimanenti)`; `buy` immediato → stessa risposta (log `8s`→`7s`); `execute as Dev run serverkits list` → `cooldown: 8 s (available in 8 s)`; `utils kit give Dev starter` durante il cooldown → `Kit 'Capppella' consegnato a Dev.` (bypass, nessun nuovo cooldown); dopo 8 s `claim` di nuovo riuscito. Screenshot GUI del negozio con hover su starter: lore `Free`, `Click to claim`, `Cooldown: 8 s`, `Available in: 8 s`, `6 items`.
- Kit permanente già sbloccato `vip` (cooldown 5 s): `claim` riuscito, secondo `claim` immediato → `Wait 5 more seconds before claiming the kit VIP Kit.`.
- Kit singolo `boom` (cooldown 6 s, saldo 1257.00): primo `buy` → saldo 1247.00 (addebito 10); secondo `buy` immediato → `Wait 6 more seconds before claiming the kit Kit Esplosivo.`, saldo invariato 1247.00; list `cooldown: 6 s (available in 5 s)`; dopo 7 s `buy` riuscito → saldo 1237.00.
- Kit permanente di prova `ctest` (creato con `execute as Dev run utils kit create ctest Test Kit`, `utils kit set ctest permanent 5`, `utils kit cooldown ctest 6`; saldo 1237.00): primo `buy` → `You unlocked the kit Test Kit for $5.00...`, saldo 1232.00; secondo `buy` e `claim` immediati → `Wait 6 more seconds...` / `Wait 5 more seconds...`, saldo 1232.00; dopo 7 s `claim` riuscito (`You claimed the kit Test Kit.`, saldo invariato); `utils kit delete ctest`; saldo ripristinato a 1257.00 con `utils economy set Dev 1257`.
- File manomesso (`vip=-5`, `boom="abc"`, `succhia=12.5`) + riavvio: avvisi `kits['vip'].cooldownSeconds=-5 fuori intervallo (0..604800 secondi, intero): uso 0`, `kits['boom'].cooldownSeconds non numerico: uso 0`, `kits['succhia'].cooldownSeconds=12.5 fuori intervallo ... uso 0`; 4 kit caricati con cooldown 0; `utils kit cooldown starter 120` riscrive il file canonico (120 + tre 0); `claim` di Dev riuscito.
- Persistenza: riavvio completo del server + riconnessione del client entro i 120 s → `execute as Dev run serverkits claim starter` → `Wait 28 more seconds before claiming the kit Capppella.` e list `cooldown: 120 s (available in 27 s)`; la scadenza è sopravvissuta a logout e restart (`serverwelcome:kit_cooldowns`).
- Ripristino: `utils kit cooldown starter 0` (file canonico con tutti `cooldownSeconds = 0`, hash SHA-256 `3FDB9B99014B5358D89209C6CCDE170263C13B29DA02B50F3983E66B2C7D4B1E`), `debug=false`, nessun errore della mod.

### 30.4 Test runtime Fabric 0.20.0 + client Fabric reale (`debug=true` durante i test poi `debug=false`)

- Build: `build/libs/serverutils-0.20.0.jar` (785.685 byte; 65 sorgenti).
- File 0.19 senza `cooldownSeconds` (stesso contenuto del backup NeoForge): `Kit caricati (4)` senza avvisi; `serverkits list`/`utils kit list` → `cooldown: nessuno` per tutti; `utils kit cooldown starter 8` → file riscritto con `cooldownSeconds` (starter=8, altri 0).
- Errori/range: `utils kit cooldown nope 5` → `Kit 'nope' inesistente.`; `-1` e `604801` rifiutati da Brigadier.
- Kit gratuito `starter`: `claim` riuscito, secondo `claim` e `buy` immediati → `Wait 8 more seconds...` / `Wait 7 more seconds...` con log `Dev in cooldown per 'starter' (8s/7s rimanenti)`; list `cooldown: 8 s (available in 7 s)`; `utils kit give Dev starter` durante il cooldown riuscito; `utils kit set starter free` e `utils kit displayname starter Capppella` mantengono `cooldown: 8 s`; dopo 8 s `claim` riuscito. Screenshot GUI del negozio ottenuto (menu Kit con offerte e lore); la lore con `Cooldown`/`Disponibile tra` è verificata su NeoForge con lo stesso codice (`ShopCatalog`/`Messages` identici).
- Kit singolo `boom` (cooldown 6 s): saldo $1122.00 (dopo la ricompensa playtime di +$10.00 alle 21:13:34, log `Economia: ricompensa gioco di $10.00`), primo `buy` → saldo $1112.00; secondo `buy` immediato bloccato con saldo invariato $1112.00; list `cooldown: 6 s (available in 5 s)`; dopo >6 s nuovo `buy` → saldo $1102.00 (addebito $10).
- Kit permanente di prova `ctest` (creato da inventario, `set permanent 5`, cooldown 6 s): primo `buy` $1102.00 → $1097.00 (log `You unlocked the kit Test Kit for $5.00...`); secondo `buy` e `claim` immediati bloccati con saldo invariato $1097.00; dopo 7 s `claim` riuscito (saldo invariato $1097.00); `delete ctest`; saldo ripristinato a $1112.00 (`utils economy set Dev 1112`).
- File manomesso (`starter=120`, `vip=-5`, `boom="abc"`, `succhia=12.5`) + riavvio: 3 avvisi `kits['vip'/'boom'/'succhia'].cooldownSeconds ... uso 0` e 4 kit caricati.
- Persistenza: `utils kit cooldown starter 300`, `claim` di Dev riuscito alle 21:21:18; riavvio completo del server Fabric (`Done (0.238s)` alle 21:22:xx) + riconnessione client Fabric; nuovo `claim` alle 21:25:10 → `Wait 68 more seconds before claiming the kit Capppella.` (log `Dev in cooldown per 'starter' (68s rimanenti)`) e list `cooldown: 300 s (available in 67 s)`: la scadenza del claim delle 21:21:18 è sopravvissuta a stop server, logout e restart, salvata in `fabric:attachments` → `serverwelcome:persisted` → `serverwelcome:kit_cooldowns`. (Un primo tentativo con cooldown 120 s è scaduto durante l'attesa tra i passi di test: il `claim` è riuscito correttamente dopo la scadenza.)
- Ripristino: `utils kit cooldown starter 0` (file canonico con tutti 0, SHA-256 identico a NeoForge: `3FDB9B99014B5358D89209C6CCDE170263C13B29DA02B50F3983E66B2C7D4B1E`), `debug=false`, `/utils info` → `Server Utils v0.20.0 ... (Fabric 0.20.1)`, 12/12 moduli, 4 kit, `broadcast=on (1 messaggi)`; nessun ERROR/Exception della mod.

### 30.5 Limiti

- Test con un solo client reale; il cooldown è stato verificato con scadenze brevi (5-8 s) e con una scadenza lunga (120 s NeoForge, 300 s Fabric) per il test di persistenza.
- La scadenza è salvata in epoch millis del server: un cambio manuale dell'orologio di sistema può anticipare o posticipare la scadenza (come per gli altri timestamp della mod).
- Cambiare `cooldownSeconds` non azzera i timer attivi né le scadenze residue: con cooldown 0 sono ignorate; riattivando un cooldown entro la vecchia scadenza, il timer precedente torna valido.
- Un file kit modificato a mano con valori non validi viene corretto solo in memoria finché non si salva da comando (o si riavvia con un comando che riscrive il file); gli avvisi sono in console all'avvio (i kit non hanno un `/utils reload` dedicato).

## 31. Formati durata per cooldown e intervalli (0.21.0, NeoForge + Fabric)

### 31.1 Requisiti e sintassi

- Richiesta: poter impostare cooldown e intervalli anche in giorni e minuti con sintassi breve (`1s` secondo, `1m` minuto, `1d` giorno, `h` ora), mantenendo compatibilità con i secondi interi già usati.
- **Sintassi** (`util/DurationParser`, identica su NeoForge e Fabric):
  - numero intero senza unità → secondi (`300` = 300 s; `0` = disattivato dove previsto);
  - una o più componenti `<intero><unità>` anche senza spazi (`1d12h`, `2m30s`, `1h30m`) o con spazi in stringa (`"1h 30m"`); unità: `s` = 1 s, `m` = 60 s (minuti), `h` = 3600 s, `d` = 86400 s (giorni); maiuscole/minuscole indifferenti;
  - rifiutati (errore, nessuna modifica): testo vuoto, decimali (`1.5m`), unità sconosciute (`1x`), segni negativi (`-1d`), unità mancante (`1d2`), overflow.
- **Range**: kit cooldown 0..604800 (7 giorni); broadcast interval 5..604800 (max alzato da 86400 a 604800); economy playtime interval 0..604800 (max alzato da 86400 a 604800).
- **Config**: `serverwelcome-kits.toml` → `cooldownSeconds` e `serverwelcome-broadcasts.toml` → `intervalSeconds` (anche ramo legacy/migrazione) accettano numero intero (secondi) oppure stringa durata; valori invalidi/fuori range → default con avviso; la scrittura resta numerica in secondi. I campi di `serverwelcome-common.toml` restano interi in secondi (spec NeoForge/Fabric).

### 31.2 Implementazione

- **`util/DurationParser`** (nuova classe in entrambi i progetti): `parse(String) → OptionalLong` (secondi) con parsing manuale di cifre + unità, spazi opzionali, `Math.multiplyExact`/`addExact` per l'overflow; `format(long)` (es. `1d 12h 30m 5s`, `0s`); `EXAMPLES = ["30s","5m","15m","1h","1d"]`; costanti `SECONDS_PER_MINUTE/HOUR/DAY`.
- **`command/KitCommands`**: nodo `cooldown <id> <durata>` con `StringArgumentType.string()` e `DURATION_SUGGESTIONS`; `setCooldown` fa `DurationParser.parse`, rifiuta vuoto/oltre `KitsConfig.MAX_COOLDOWN_SECONDS` con `kit.err.invalidCooldown` (max come argomento) e debug `durata non valida '<input>'`, poi chiama `KitManager.setCooldown(id, (int) secondi)`; rimosso `IntegerArgumentType` dal nodo.
- **`command/BroadcastCommands`**: nodo `interval <indice> <durata>` con `StringArgumentType.string()` e `DURATION_SUGGESTIONS`; `interval` valida con `DurationParser` range `MIN_INTERVAL_SECONDS..MAX_INTERVAL_SECONDS`, errore `broadcast.err.interval`, debug con input originale; `BroadcastsConfig.MAX_INTERVAL_SECONDS = 604800` (commento/header aggiornati: 5..604800 = 7 giorni, stringhe durata).
- **`command/ServerWelcomeCommands`** (NeoForge e Fabric): nodo `economy interval <durata>` con `StringArgumentType.string()`, suggerimenti `DurationParser.EXAMPLES`; handler con `DurationParser` e range 0..`ServerWelcomeConfig.ECONOMY_PLAYTIME_INTERVAL_MAX_SECONDS` (604800, nuovo), errore `economy.err.interval` (max come argomento), debug `durata non valida '<input>'`; `ServerWelcomeConfig` (entrambi i loader): `ECONOMY_PLAYTIME_INTERVAL_MAX_SECONDS = 604800`, `playtimeRewardIntervalSeconds` con max 604800 e commento aggiornato.
- **`config/KitsConfig.readCooldown`**: `String` → `DurationParser.parse` (vuoto o > 604800 → avviso `kits['id'].cooldownSeconds='<val>' non valido (usa secondi oppure s/m/h/d, 0..604800): uso 0`), `Number` invariato (intero 0..604800), altri tipi avviso; header aggiornato con le durate brevi.
- **`broadcast/BroadcastsConfig.readInterval`**: `String` → `DurationParser.parse` (vuoto → avviso `... non valido (usa secondi oppure s/m/h/d): uso 300`; fuori 5..604800 → avviso `... fuori intervallo (5..604800): uso 300`), `Number` invariato; header aggiornato.
- **`text/Messages`** (IT/EN): `kit.err.invalidCooldown` e `broadcast.err.interval` aggiornati con esempi `s/m/h/d`, nuovo `economy.err.interval`, `utils.help.admin.broadcast` con `interval <indice> <durata> (es. 30s, 5m, 1h, 1d)`. I messaggi di successo restano in secondi (`Cooldown del kit 'starter' impostato a 60 secondi...`, `Intervallo del broadcast #1 impostato a 120 secondi.`, `... 1800 secondi ...`).
- **Parità loader**: `DurationParser`, `KitsConfig`, `BroadcastsConfig`, `BroadcastCommands`, `KitCommands` identici; `ServerWelcomeCommands`/`ServerWelcomeConfig`/`Messages` hanno le stesse modifiche con le sole differenze di loader già esistenti.

### 31.3 Test runtime NeoForge 0.21.0 + client reale (`debug=true` durante i test poi `debug=false`)

- Build: `build/libs/serverutils-0.21.0.jar` (377.925 byte; 60 sorgenti con `DurationParser`).
- **Kit cooldown** (`/utils kit cooldown starter <durata>`): `1m` → 60 s; `2m30s` → 150 s; `1h` → 3600 s; `1d` → 86400 s; `7d` → 604800 s; `1d12h` → 129600 s; `1h30m` → 5400 s; `450` → 450 s; `0s` → 0 s. Errori (stesso messaggio `Cooldown non valido: usa un valore tra 0 e 604800 secondi (0 = nessun cooldown) oppure s/m/h/d (es. 30s, 15m, 2h, 1d, 7d).`): `abc`, `1x`, `1.5m`, `-1d`, `8d`, `604801`; `nope 1m` → `Kit 'nope' inesistente.`. Cooldown `1m` + `claim` di Dev: secondo `claim` immediato → `Wait 60 more seconds before claiming the kit Capppella.` (log `Dev in cooldown per 'starter' (60s rimanenti)`).
- **Broadcast interval**: `2m` → 120 s; `1h` → 3600 s; `1d` → 86400 s; `2d` → 172800 s; `7d` → 604800 s; `5s` → 5 s; `300` → 300 s. Errori (`Intervallo non valido: usa un valore tra 5 e 604800 secondi oppure s/m/h/d (es. 30s, 15m, 2h, 1d).`): `4s`, `0`, `abc`, `1.5m`, `8d`, `1x`; `interval 99 1m` → `Indice non valido: 99 (messaggi configurati: 2)`.
- **Broadcast config stringhe** (file 0.19+, `/utils reload`): `intervalSeconds = "15m"` e `"1d 12h"` → `[1] (900s)`, `[2] (129600s)`; `"boh"` e `"8d"` → avvisi `broadcasts[0].intervalSeconds='boh' non valido (usa secondi oppure s/m/h/d): uso 300` e `broadcasts[1].intervalSeconds=691200 fuori intervallo (5..604800): uso 300` (anche in `Reload: ...`), lista 300 s per entrambi; ripristinato file originale e ricaricato.
- **Economy interval**: `30m` → 1800 s (`economy list` → `intervallo gioco=1800s`); `1d` → 86400 s; `7d` → 604800 s; `0` → 0 s; `1h30m` → 5400 s; errori `abc` e `8d` → `Intervallo non valido: usa un valore tra 0 e 604800 secondi (0 = disattivata) oppure s/m/h/d (es. 30s, 15m, 2h, 1d).`; ripristinato `utils economy interval 104` (file `playtimeRewardIntervalSeconds = 104`).
- **Kit config stringhe** (riavvio): `starter = "2d"`, `vip = "1h 30m"`, `boom = "bogus"`, `succhia = "8d"` → avvisi `kits['boom'].cooldownSeconds='bogus' non valido (usa secondi oppure s/m/h/d, 0..604800): uso 0` e `kits['succhia'].cooldownSeconds='8d' ... uso 0`; `utils kit list` → starter 172800 s, vip 5400 s, boom/succhia nessuno; reset via comando a 0, file canonico 0.21 identico al backup (`hash` verificato), `debug=false`, nessun errore.

### 31.4 Test runtime Fabric 0.21.0 + client Fabric reale (`debug=true` durante i test poi `debug=false`)

- Build: `fabric/build/libs/serverutils-0.21.0.jar` (789.887 byte; 66 sorgenti con `DurationParser`).
- **Kit cooldown**: `2m30s` → 150 s; `1d` → 86400 s; `7d` → 604800 s; `8d`/`abc` → messaggio d'errore; cooldown `1m` + `claim` di Dev → secondo `claim` immediato `Wait 60 more seconds before claiming the kit Capppella.` (log `Dev in cooldown per 'starter' (60s rimanenti)`); `0` → 0 s.
- **Broadcast interval**: `2m` → 120 s; `1d` → 86400 s; `2d` → 172800 s; `4s`/`abc`/`1x` → errore; `5` → 5 s. File `intervalSeconds = "10m"` + `/utils reload` → `Messaggi automatici ricaricati (1 messaggi, intervalli: 600s, mondi: *)`; `"boh"` → avviso `broadcasts[0].intervalSeconds='boh' non valido (usa secondi oppure s/m/h/d): uso 300`; ripristinato il file (5 s) e l'header canonico 0.21.
- **Economy interval**: `30m` → 1800 s (`economy list` aggiornato); `abc` → errore; `1d` → 86400 s; ripristinato `104` (file `playtimeRewardIntervalSeconds = 104`).
- **Kit config stringhe** (riavvio): `starter = "1d"`, `vip = "bogus"`, `boom = "90s"`, `succhia = 0` → avviso `kits['vip'].cooldownSeconds='bogus' ... uso 0`; `utils kit list` → starter 86400 s, boom 90 s, vip/succhia nessuno; reset a 0 via comando, `debug=false`; file kit canonico 0.21 identico a quello NeoForge (SHA-256 `3815C8CC525027B63DDD98C47A93E6E445CC735D37F88195B9129BEE5AD8DA7F`); `/utils info` → `Server Utils v0.21.0 ... (Fabric 0.20.1)`, 12/12 moduli, nessun ERROR/Exception; server e client Fabric lasciati attivi.

### 31.5 Limiti

- I formati con unità sono accettati dai comandi che impostano durate (`/utils kit cooldown`, `/utils broadcast interval`, `/utils economy interval`) e dai file gestiti da NightConfig (`serverwelcome-kits.toml`, `serverwelcome-broadcasts.toml`); i valori numerici di `serverwelcome-common.toml` (es. cooldown teleportazione, delay, scadenza TPA) restano interi in secondi perché legati a `ModConfigSpec`/`TomlConfigSpec`.
- `m` significa sempre minuti (non mesi); non sono supportati decimali (`1.5m` va scritto `90s` o `1m30s`), né mesi/anni. Il massimo comune è 7 giorni (`7d` = 604800 s).
- Nei comandi l'argomento è una singola parola (`1h30m`, `30s`); per inserire spazi tra le componenti serve racchiudere la durata tra virgolette (`"1h 30m"`), come in `/utils kit cooldown starter "1h 30m"`. Nei file TOML la stringa tra virgolette ammette già gli spazi (`"1h 30m"`).
- Le visualizzazioni (liste, messaggi, lore) continuano a mostrare i secondi (es. `(120s)`, `cooldown: 60 s`, `Attendi ancora 60 secondi...`): il formato breve è un formato di input, non cambia i dati salvati né i messaggi esistenti.

## 32. Modulo ShortCommands: comandi abbreviati per i comandi più usati (0.22.0, NeoForge + Fabric)

### 32.1 Requisiti e comandi

- Richiesta: comandi abbreviati per i comandi admin più usati (`/day` giorno, `/night` notte, `/creative` modalità creativa, ...), raccolti in un modulo chiamato **ShortCommands**.
- **Modulo**: `shortcommands` (13° modulo, attivo di default, `module.name.shortcommands = "ShortCommands"`), disattivabile con `/utils module disable shortcommands`; nessun flag in `serverwelcome-common.toml` (come `kits`), nessun dato salvato.
- **Comandi** (tutti con `requires(modulo attivo && canAdmin)`):
  - `/day` → `ServerLevel.setDayTime(1000L)` (come `/time set day`), `/night` → `setDayTime(13000L)` (come `/time set night`), nella dimensione del chiamante; utilizzabili anche da console/RCON;
  - `/creative [player]`, `/survival [player]`, `/adventure [player]`, `/spectator [player]` → `ServerPlayer.setGameMode(GameType)`; senza argomento richiedono un player (da console: `Specifica un player...`), con `[player]` funzionano anche da console/RCON e notificano il destinatario.
- **Permessi**: stesso gate admin degli altri comandi di gestione (`ServerWelcomeCommands.canAdmin`: gruppo interno `serverwelcome.admin`, OP level 2, `PermissionAPI`; per console/RCON/command block il permesso del command source; identità reale del chiamante via `PermissionManager.callerPlayer`, non l'entity di `/execute as`). Con modulo disattivato i sei comandi non sono nell'albero (per nessuno) e non sono eseguibili.

### 32.2 Implementazione

- **`module/ModuleId`**: `SHORT_COMMANDS("shortcommands")`; `ModuleManager.isActive` → `true` quando il modulo è attivo (come `kits`); `ModulesConfig.DESCRIPTIONS` aggiunge la descrizione per `serverwelcome-modules.toml`; file esistenti senza chiave → migrazione automatica `true` con avviso.
- **`command/ShortCommands`** (nuova classe, identica su NeoForge e Fabric): `register(CommandDispatcher)` registra i sei literal con `GATE = ModuleManager.isEnabled(ModuleId.SHORT_COMMANDS) && ServerWelcomeCommands.canAdmin(source)`; `/day`/`/night` chiamano `setDayTime` e inviano `short.day.ok`/`short.night.ok`; i quattro comandi di modalità usano `EntityArgument.player()` opzionale, `setGameMode`, messaggi `short.gamemode.self/other/target` e nomi modalità `short.gamemode.creative/survival/adventure/spectator`; debug `ShortCommands: ...` con `integration.debug=true`.
- **`command/ServerWelcomeCommands`**: `canAdmin` reso `public static` e riusato da `ShortCommands`; `ShortCommands.register(dispatcher)` chiamato in `register` (NeoForge e Fabric); `/utils help` aggiunge `utils.help.admin.shortcommands` se il modulo è attivo.
- **`text/Messages`** (IT/EN): `module.name.shortcommands`, `utils.help.admin.shortcommands`, `short.day.ok`, `short.night.ok`, `short.err.playerOnly`, `short.gamemode.self/other/target`, `short.gamemode.creative/survival/adventure/spectator`.
- **Nessun'altra modifica**: niente config nuova in `serverwelcome-common.toml`, niente eventi o dati player; `ModuleCommands` aggiorna già l'albero comandi a enable/disable.

### 32.3 Test runtime NeoForge 0.22.0 + client reale (`debug=true` durante i test poi `debug=false`)

- Build: `build/libs/serverutils-0.22.0.jar` (383.700 byte; 61 sorgenti).
- Migrazione moduli: file esistente senza `shortcommands` → avviso `[serverwelcome-modules.toml] modulo 'shortcommands' mancante in [modules]: aggiunto con true`, `Moduli caricati (13/13 attivi): ..., broadcast, shortcommands`, file riscritto con `shortcommands = true`.
- `/utils info` → `Server Utils v0.22.0 ... (NeoForge 21.11.42)`, `Moduli: ..., shortcommands=on (13/13 attivi)`; `/utils module list` → `shortcommands (ShortCommands): attivo`; `/utils help` → `/day | /night | /creative | /survival | /adventure | /spectator [player] - scorciatoie admin (modulo shortcommands)`.
- `/day` → `Orario impostato a giorno.`, `time query daytime` → 1005; `/night` → `Orario impostato a notte.`, `time query daytime` → 13006 (valore 1000/13000 più i tick trascorsi).
- `/creative Dev` → `Modalità di gioco di Dev impostata su Creativa.`, `data get entity Dev playerGameType` → 1; `/survival Dev` → 0; `/adventure Dev` → 2; `/spectator Dev` → 3; `/survival Dev` → 0. Da console senza argomenti `/creative` → `Specifica un player: questo comando senza argomenti richiede un player.`; `execute as Dev run creative` → `Game mode set to Creative.` (messaggio nella lingua del client) e `playerGameType` 1 → poi riportato a 0 con `/survival Dev`.
- Modulo off/on: `utils module disable shortcommands` → `Modulo 'shortcommands' (ShortCommands) disattivato.` (12/13 attivi), `day` → `Unknown or incomplete command`; `utils module enable shortcommands` → riattivato (13/13), `day` di nuovo operativo.
- Log debug `ShortCommands:` (comandi, modalità, messaggi); al termine `debug=false`, nessun errore.

### 32.4 Test runtime Fabric 0.22.0 + client reale (`debug=true` durante i test poi `debug=false`)

- Build: `fabric/build/libs/serverutils-0.22.0.jar` (795.636 byte; 67 sorgenti).
- Migrazione moduli: avviso `modulo 'shortcommands' mancante in [modules]: aggiunto con true`, `Moduli caricati (13/13 attivi): ..., shortcommands`, file aggiornato con `shortcommands = true`.
- `/utils info` → `Server Utils v0.22.0 ... (Fabric 0.20.1)`, `Moduli: ..., shortcommands=on (13/13 attivi)`; `/utils module list` e `/utils help` con la riga ShortCommands.
- `/day` → tempo 1005; `/night` → 13005; `/creative Dev` → 1; `/survival Dev` → 0; `/adventure Dev` → 2; `/spectator Dev` → 3; `/survival Dev` → 0; `creative` da console senza argomenti → messaggio `Specifica un player...`; `execute as Dev run creative` → `Game mode set to Creative.` (self, `playerGameType` 1) poi `/survival Dev`.
- Modulo off/on: `utils module disable shortcommands` → `Modulo 'shortcommands' (ShortCommands) disattivato.` (12/13), `day` e `creative Dev` → `Unknown or incomplete command`; `utils module enable shortcommands` → 13/13 e `day` operativo.
- Stato finale: server+client Fabric attivi con 0.22.0, Dev `[Admin] [VIP]` OP 4 in Sopravvivenza, `shortcommands = true`, `debug=false`, nessun ERROR/Exception.

### 32.5 Limiti

- I comandi abbreviati sono volutamente limitati ai più usati (tempo e modalità di gioco); non sostituiscono `/time`/`/gamemode` di vanilla né aggiungono scorciatoie per tutti i comandi.
- `/day` e `/night` agiscono sulla dimensione del command source (come `/time set`): per un'altra dimensione usare `execute in <dimensione> run day`; non cambiano il meteo.
- I comandi di modalità senza `[player]` richiedono un player; da console/RCON serve `[player]`. Il destinatario di una modalità impostata da altri riceve un messaggio nella propria lingua.
- I nomi `/day`, `/night`, `/creative`, `/survival`, `/adventure`, `/spectator` possono sovrapporsi a comandi di altri plugin/mod: in caso di conflitto disattivare il modulo `shortcommands` o usare i comandi vanilla.
## 33. Packaging 0.22.1: README sul copyright dentro i jar (NeoForge + Fabric)

### 33.1 Contenuto e implementazione

- **File**: `src/main/resources/README.txt` (NeoForge) e `fabric/src/main/resources/README.txt` (Fabric), identici, inclusi nella **radice** del jar da `processResources` senza modifiche a `build.gradle`.
- **Contenuto** (2492 byte, UTF-8): intestazione `Server Utils (mod id: serverwelcome)` / `Minecraft 1.21.11 - NeoForge 21.11.42 / Fabric`; copyright `Copyright (c) 2026 alezzzzzzzzzzzio (Server Utils). All rights reserved.` (IT/EN); condizioni d'uso (installazione su server personale/pubblico consentita senza modifiche; redistribuzione, vendita, modifica, decompilazione e pubblicazione non consentite senza autorizzazione scritta; software fornito "AS IS" senza garanzie); note sulle librerie di terze parti (NeoForge MDK template MIT © 2023 NeoForged project, `fabric-permissions-api 0.6.1` MIT, NightConfig 3.8.3 LGPL-3.0) e sul marchio Minecraft (non affiliato a Mojang/Microsoft/NeoForge/Fabric); link al repository.
- **Metadati**: `gradle.properties` di entrambi i progetti a `mod_version=0.22.1`; `neoforge.mods.toml` generato con `version="0.22.1"` e `license="All Rights Reserved"`; `fabric.mod.json` con `"version":"0.22.1"` e `"license":"All-Rights-Reserved"`. Nessuna modifica a codice, config o dati.

### 33.2 Verifica

- Build NeoForge (JDK 21): `build/libs/serverutils-0.22.1.jar` (384.900 byte; 61 sorgenti); apertura con `System.IO.Compression.ZipFile`: 146 voci, `README.txt` presente (2492 byte), prime righe corrette; `META-INF/neoforge.mods.toml` con `version="0.22.1"`, `license="All Rights Reserved"`, `modId="serverwelcome"`.
- Build Fabric (JDK 25): `fabric/build/libs/serverutils-0.22.1.jar` (796.852 byte; 67 sorgenti; `serverutils-0.22.1-sources.jar` 199.357 byte); 161 voci, `README.txt` presente (2492 byte), `fabric.mod.json` con `version=0.22.1`, `license=All-Rights-Reserved`, `environment=server`, 3 jar-in-jar (`core-3.8.3`, `toml-3.8.3`, `fabric-permissions-api-0.6.1`).
- Runtime: nessuna modifica al comportamento (vedi §32); i jar 0.22.1 sono pronti all'uso in `mods/` sul server (non sul client) e allegati alla release GitHub `v0.22.1`.

### 33.3 Limiti

- Il copyright è una dichiarazione informativa nel jar e nei metadati (`All Rights Reserved`): non è una licenza open source; per usi diversi dall'installazione su server serve l'autorizzazione dell'autore.
- Le licenze delle librerie di terze parti incluse (NightConfig LGPL-3.0, fabric-permissions-api MIT, file MDK NeoForge MIT) restano quelle dei rispettivi progetti; il file `TEMPLATE_LICENSE.txt` del repository copre i file del template MDK.
## 34. Variante Fabric Loader 0.19.2 (0.22.1, Fabric)

### 34.1 Implementazione

- `fabric/src/main/resources/fabric.mod.json`: dipendenza `"fabricloader": ">=${loader_version_min}"` (prima era hardcoded `>=0.20.1`); `processResources` espande `version` e `loader_version_min`.
- `fabric/gradle.properties`: `loader_version=0.20.1` (Loader usato da build e run dev di default) e `loader_version_min=0.20.1` (requisito minimo nel jar di default).
- `fabric/build.gradle`: `artifact_suffix` opzionale (`-Partifact_suffix=...`) per non sovrascrivere il jar principale; il resto invariato.
- **Comando variante** (JDK 25 per Gradle, toolchain Java 21):
  `.\gradlew.bat build -Ploader_version=0.19.2 -Ploader_version_min=0.19.2 -Partifact_suffix=-fabric-loader0.19.2`
  → `fabric/build/libs/serverutils-fabric-loader0.19.2-0.22.1.jar` (796.852 byte; `fabric.mod.json` con `fabricloader >=0.19.2`, `version 0.22.1`, `README.txt` 2492 byte). Il jar principale `serverutils-0.22.1.jar` resta con `fabricloader >=0.20.1`.
- **CI**: nuovo job `fabric-loader-0192` in `.github/workflows/build.yml` (JDK 25, build con gli stessi `-P`, upload artefatto `serverutils-fabric-loader0192`).

### 34.2 Test runtime Fabric Loader 0.19.2 + client Fabric (server e client reali)

- `gradle.properties` impostato temporaneamente a `loader_version=0.19.2`, `loader_version_min=0.19.2`; build e avvio con Fabric Loader 0.19.2 + Fabric API 0.141.7+1.21.11 (la Fabric API richiede `fabricloader >=0.17.3`).
- Log server: `Loading Minecraft 1.21.11 with Fabric Loader 0.19.2`; `Moduli caricati (13/13 attivi): ..., shortcommands`; `Configurazione caricata: ..., debug=false, moduli=13/13`; `Kit caricati (4)`, `Messaggi automatici caricati (1 messaggi, intervalli: 5s, mondi: *)`; nessun errore mixin/mod.
- Client Fabric (Loader 0.19.2) connesso come Dev `[Admin] [VIP]`; `/utils info` → `Server Utils v0.22.1 - mod server-side per Minecraft 1.21.11 (Fabric 0.19.2)`, `Funzioni: ... broadcast=on (1 messaggi)`, `Moduli: ..., shortcommands=on (13/13 attivi)`.
- Comandi: `/day` → `Orario impostato a giorno.`, `time query daytime` → 1006; `/creative Dev` → `Modalità di gioco di Dev impostata su Creativa.`, `playerGameType` 1; `/survival Dev` → 0. Nessun ERROR/Exception.
- Al termine: fermati server e client di test; `gradle.properties` ripristinato (`loader_version=0.20.1`, `loader_version_min=0.20.1`); ricostruiti sia il jar principale (`fabricloader >=0.20.1`) sia la variante con suffisso (`fabricloader >=0.19.2`), copiata in `dist/serverutils-0.22.1-fabric-loader0.19.2.jar` e allegata alla release `v0.22.1`.

### 34.3 Limiti

- La variante è compilata e testata con Fabric Loader 0.19.2 + Fabric API 0.141.7+1.21.11 su Minecraft 1.21.11; non è stata testata con versioni di Loader precedenti alla 0.19.2 (il minimo dichiarato è `>=0.19.2`). Il jar standard resta quello consigliato con Loader ≥ 0.20.1 (`/utils info` mostra la versione del Loader in uso).
- La build con `-Ploader_version=...` può richiedere un secondo tentativo se Loom deve ricostruire la cache dopo il cambio di versione del Loader (avviso `rebuilding loom cache`); in CI il job dedicato parte con cache pulita.


## 35. Modulo `spawn` e suggerimenti permessi da plugin/mod (0.23.0, NeoForge + Fabric)

### 35.1 Implementazione
- Modulo `spawn` (`ModuleId.SPAWN`), `spawn/SpawnConfig` (`config/serverwelcome-spawn.toml`), `spawn/SpawnManager` (`setSpawn`, `teleportToSpawn`, `onPlayerLoggedIn`), comando `/utils setspawn [player]`, messaggi `spawn.*`, help `utils.help.admin.setspawn`, `spawn=%s` in `utils.info.features`; `ConfigManager.initialize()`/`reloadFromCommand()` caricano/rileggono il file; join listener su NeoForge (`PlayerEvent.PlayerLoggedInEvent`) e Fabric (`ServerPlayConnectionEvents.JOIN`).
- `perms/PermissionAdvisor` con catalogo (LuckPerms, EssentialsX, WorldEdit, WorldGuard, Vault, CoreProtect, GriefPrevention, CMI, PlaceholderAPI, Dynmap, FTB Chunks, FTB Ranks); `PERMISSION_SUGGESTIONS` in `ServerWelcomeCommands` usa `PermissionAdvisor.suggestions(PERMISSION_CANDIDATES)`; log `Suggerimenti permessi: ...` all'avvio (NeoForge `ServerStartedEvent`, Fabric `SERVER_STARTED`).

### 35.2 Test NeoForge 0.23.0 (server + client reali)
- Avvio: `[serverwelcome-modules.toml] modulo 'spawn' mancante in [modules]: aggiunto con true`; `Moduli caricati (14/14 attivi): welcome, prefix, perms, interaction, economy, kits, teleportation, homes, warps, tpa, player, broadcast, shortcommands, spawn`; `Creato file spawn predefinito: ...\run\config\serverwelcome-spawn.toml`; `Spawn caricato: non impostato in minecraft:overworld (0, 64, 0) yaw=0.0 pitch=0.0`.
- `/utils info` → `Server Utils v0.23.0 - mod server-side per Minecraft 1.21.11 (NeoForge 21.11.42)`, `..., spawn=on`, `Moduli: ..., shortcommands=on, spawn=on (14/14 attivi)`; `/utils module list` → `spawn (Spawn): attivo`; `/utils help` → `/utils setspawn [player] - imposta lo spawn del server dove si trova il player (o il player indicato)`.
- `/utils setspawn` da console/RCON senza argomenti → `Solo un player può eseguire /utils setspawn senza argomenti: indica un player con /utils setspawn <player>.`
- `/utils setspawn` in chat da Dev (posizione (11.x, 66.x, -5.x) → blocco (11, 66, -5)) → log `Comando setspawn di Dev: spawn impostato su (11, 66, -5) in minecraft:overworld (posizione di Dev)`; `run/config/serverwelcome-spawn.toml`: `active = true`, `world = "minecraft:overworld"`, `x = 11`, `y = 66`, `z = -5`, `yaw = 18.150326`, `pitch = -7.800027`; dopo `save-all flush` in `run/world/level.dat`: `spawn = {pos: [11, 66, -5], dimension: "minecraft:overworld", yaw: 18.150326, pitch: -7.800027}`.
- Test utente (Dev, client reale): `/utils setspawn` a (16, 79, -3) → `Comando setspawn di Dev: spawn impostato su (16, 79, -3) ...`; `/utils module disable spawn` → `Modulo 'spawn' disattivato (13/14 attivi)`; modulo riattivato (`spawn = true`).
- Suggerimenti permessi con mod di test `luckperms` (jar con `META-INF/neoforge.mods.toml`, `modId="luckperms"`, in `run/mods`): `Suggerimenti permessi: rilevati 1 plugin/mod del catalogo: LuckPerms (25 permessi suggeriti in /utils group perm add|remove)`; in chat `/utils group perm add admin luckperms.` + TAB → lista suggerimenti con `luckperms.*`, `luckperms.applyedits`, `luckperms.bulkupdate`, `luckperms.check`, `luckperms.editor`, `luckperms.export`, `luckperms.group.create`, `luckperms.group.delete`, `luckperms.group.parent.add`, `luckperms.group.parent.remove`, ... (screenshot `tab-luckperms-neoforge.png`); ESC per chiudere la chat.
- Pulizia: world spawn riportato a `(0, 68, 0)` con `/setworldspawn 0 68 0` (verificato in `level.dat`), `serverwelcome-spawn.toml` rimosso (ricreato `active = false`), dummy rimossa, `serverwelcome-modules.toml` con `spawn = true`.

### 35.3 Test Fabric 0.23.0 (server + client reali)
- Avvio: `[serverwelcome-modules.toml] modulo 'spawn' mancante in [modules]: aggiunto con true`; `Moduli caricati (14/14 attivi): ..., shortcommands, spawn`; `Creato file spawn predefinito: .\config\serverwelcome-spawn.toml`; `Spawn caricato: non impostato in minecraft:overworld (0, 64, 0) yaw=0.0 pitch=0.0`; `/utils info` → `Server Utils v0.23.0 - mod server-side per Minecraft 1.21.11 (Fabric 0.20.1)`, `spawn=on`, `14/14 attivi`.
- `/utils setspawn` in chat da Dev (posizione (-123.88, 83.0, -5.41) → blocco (-124, 83, -6)) → `Comando setspawn di Dev: spawn impostato su (-124, 83, -6) in minecraft:overworld (posizione di Dev)`; `fabric/run/config/serverwelcome-spawn.toml`: `active = true`, `x = -124`, `y = 83`, `z = -6`, `yaw = 76.79941`, `pitch = 11.250016`; dopo `save-all flush` in `fabric/run/world/level.dat`: `spawn = {pos: [-124, 83, -6], dimension: "minecraft:overworld", yaw: 76.799407, pitch: 11.250016}`.
- Spawn al join: `/tp Dev 200 70 200` → `Pos = [200.5, 31.55, 200.5]` (caduta), chiusura del client (`fabric-client.ps1 -KillExisting`) e riapertura → login a `(200.5, 31.55, 200.5)`, dopo il join `data get entity Dev Pos` → `[-123.5d, 83.0d, -5.5d]` (centro del blocco (-124, 83, -6)), `Health = 20.0f`.
- Toggle e console: `utils module disable spawn` → `Modulo 'spawn' (Spawn) disattivato.`; `utils setspawn Dev` → `Incorrect argument for command ... utils setspawn Dev<--[HERE]`; `utils module enable spawn` → `Modulo 'spawn' (Spawn) attivato.`; `utils setspawn Dev` da console → `Spawn del server impostato su (-124, 83, -6) in minecraft:overworld (posizione di Dev).`
- Suggerimenti permessi con mod di test Fabric `luckperms` e `ftbchunks` (`fabric.mod.json` con `id` corrispondente, in `fabric/run/mods`): `Suggerimenti permessi: rilevati 2 plugin/mod del catalogo: LuckPerms, FTB Chunks (29 permessi suggeriti in /utils group perm add|remove)`; in chat `/utils group perm add admin ftbchunks.` + TAB → `ftbchunks.chunk_load_offline`, `ftbchunks.max_claimed`, `ftbchunks.max_force_loaded`, `ftbchunks.no_wilderness` (screenshot `tab-ftbchunks-fabric.png`).
- Pulizia: `/setworldspawn -96 66 -48` (verificato in `level.dat`), dummy rimosse, `serverwelcome-spawn.toml` rimosso, server e client chiusi.

### 35.4 Build e variante Loader 0.19.2
- NeoForge `gradlew build` (JDK 21): `build/libs/serverutils-0.23.0.jar` 406.125 byte, 153 voci, `version="0.23.0"`, `README.txt` 2492 byte, classi `spawn/SpawnManager`, `spawn/SpawnConfig`, `perms/PermissionAdvisor`.
- Fabric `gradlew build` (JDK 25): `fabric/build/libs/serverutils-0.23.0.jar` 817.974 byte, 168 voci, 70 sorgenti, `fabric.mod.json` `"version":"0.23.0"`, `fabricloader >=0.20.1`.
- Variante Loader 0.19.2 (stessa build con `-Ploader_version=0.19.2 -Ploader_version_min=0.19.2 -Partifact_suffix=-fabric-loader0.19.2`, eseguita con `cmd /c` per evitare problemi di passaggio argomenti in PowerShell): `serverutils-fabric-loader0.19.2-0.23.0.jar` 817.974 byte, `fabricloader >=0.19.2`, `version 0.23.0` (compilata, non ritestata a runtime).
- `gradle.properties` Fabric resta sui default (`loader_version=0.20.1`, `loader_version_min=0.20.1`); i tre jar copiati in `dist/` (`serverutils-0.23.0-neoforge.jar`, `serverutils-0.23.0-fabric.jar`, `serverutils-0.23.0-fabric-loader0.19.2.jar`).

### 35.5 Limiti
- Rilevamento plugin Bukkit non testato su un server ibrido ArcLight reale (nessun ArcLight/Bukkit disponibile nell'ambiente di test): su NeoForge/Fabric puro il controllo restituisce `false` senza errori; il percorso `org.bukkit.Bukkit` via reflection è coperto solo a livello di codice.
- Il rilevamento delle mod è stato verificato con mod di test (id `luckperms`, `ftbchunks`), non con le mod reali installate.
- La variante Fabric Loader 0.19.2 non è stata riavviata a runtime nella 0.23.0.

## 36. Modulo `clearlag` — pulizia periodica dei drop a terra (0.24.0, NeoForge + Fabric)

### 36.1 Implementazione
- Modulo `clearlag` (`ModuleId.CLEARLAG("clearlag")`, 15° modulo, attivo di default, nessuna dipendenza): `ModulesConfig.DESCRIPTIONS` aggiornato per la migrazione automatica di `serverwelcome-modules.toml`, `module.name.clearlag = "ClearLag"`; `ModuleManager.isActive(CLEARLAG)` = modulo attivo **e** `ClearLagManager.isEnabled()` (`enabled` in `serverwelcome-clearlag.toml`); nessun flag in `serverwelcome-common.toml`.
- Nuove classi identiche sui due loader: `clearlag/ClearLagConfig` (`config/serverwelcome-clearlag.toml`, campi `enabled`, `intervalSeconds`, `warningEnabled`, `warningSeconds`, `warningText`, `cleanupMessageEnabled`, `cleanupMessageText`, `minAgeSeconds`, `excludedItems`, `worlds`; default 300 s, avviso 10 s, 0 esclusioni, `["*"]`; limiti 5..604800 s, 1..3600 s, 0..86400 s, testi max 512 senza a capo, max 200 esclusioni; durate stringa via `DurationParser`), `clearlag/ClearLagRules` (normalizzazione e match di ID esatti, `#tag`, wildcard sul path o sull'ID completo), `command/ClearLagCommands` (`/utils clearlag status|list|now|clear|on|off|interval|warning|message|minage|exclude|worlds`).
- `clearlag/ClearLagManager`: logica identica; differiscono solo il percorso del file (`FMLPaths.CONFIGDIR` su NeoForge, `ServerContext.configDir()` su Fabric) e il listener del tick (`ServerTickEvent.Post` in `ServerWelcomeMod` su NeoForge, `ServerTickEvents.END_SERVER_TICK` su Fabric). Timer a tick con avviso una sola volta per ciclo entro `warningSeconds` secondi, pulizia automatica con filtri mondi/esclusioni/età minima, messaggio di pulizia anche con `{count}=0` ai player nei mondi puliti, `cleanupNow` che azzera il timer e funziona con `enabled=false`, statistiche ultima pulizia, log di caricamento/ricarica/pulizia/avviso, mutatori sincronizzati con salvataggio canonico del file.
- Integrazione: `ConfigManager.initialize()`/`reloadFromDisk()` caricano/rileggono il file (log `ClearLag caricate|ricaricate: ...`, reload `clearlag=on|off`); `ServerWelcomeCommands` registra il nodo con `adminGate(ModuleId.CLEARLAG)` e la riga di help; `ModulesConfig`/`ModuleCommands` includono il modulo (15/15); `text/Messages` con blocco `clearlag.*`, `utils.help.admin.clearlag`, `utils.info.features` con `clearlag=%s`.

### 36.2 Test NeoForge 0.24.0 (server + client reali)
- Avvio: `[serverwelcome-modules.toml] modulo 'clearlag' mancante in [modules]: aggiunto con true`; `Moduli caricati (15/15 attivi): welcome, prefix, perms, interaction, economy, kits, teleportation, homes, warps, tpa, player, broadcast, shortcommands, spawn, clearlag`; `Creato file ClearLag predefinito: ...\run\config\serverwelcome-clearlag.toml`; `ClearLag caricate: pulizia automatica=on, intervallo=300s, avviso=on (10s), messaggio=on, eta' minima=0s, esclusioni=0, mondi=*`.
- `/utils info` → `Server Utils v0.24.0 - mod server-side per Minecraft 1.21.11 (NeoForge 21.11.42)`, `..., spawn=on, clearlag=on`, `Moduli: ..., spawn=on, clearlag=on (15/15 attivi)`; `/utils module list` → `clearlag (ClearLag): attivo`; `/utils help` → riga `/utils clearlag ...`; `/utils clearlag status` → `ClearLag: modulo attivo, pulizia automatica attiva, intervallo 300s, prossima pulizia tra 300s, mondi: tutti i mondi` + `Avviso: attivo, anticipo 10s, testo: ...` + `Messaggio di pulizia: attivo, testo: ...` + `Età minima dei drop: 0s` + `Oggetti esclusi (0): nessuno` + `Ultima pulizia: nessuna pulizia ancora eseguita`.
- Script RCON `clearlag-tests.ps1` (88 check): **88/88 PASS**. Copre: creazione default dopo cancellazione + `/utils reload`; pulizia manuale e conteggi per dimensione; esclusioni ID esatto (`minecraft:diamond`), tag (`#minecraft:swords`), wildcard con namespace (`minecraft:*_ore`) e sul path (`*_sword`), drop esclusi lasciati a terra e contati in `esclusi`; rifiuto di oggetto/tag sconosciuto, pattern non valido, duplicato; `exclude list/remove` e rimozione; `minage 30s` (drop fresco resta, drop con `Age:800s` rimosso) e `minage 0`; errori per `minage`/`interval`/`warning delay` fuori range o durata non valida; `interval 30s` accettato e `2s`/`700000`/`abc` rifiutati; `off`/`on` e già attivo/disattivo; `now` funzionante con pulizia automatica disattivata; `warning on/off/delay/text` e `message on/off/text` (testo vuoto e >512 caratteri rifiutati, stato mostrato); `worlds add` da `*` restringe a `minecraft:the_nether` (pulito solo lì, drop in overworld intatto), aggiunta di `minecraft:overworld` (pulizia in 2 mondi), rimozione fino all'ultimo mondo → ritorno a `*`, errori mondo duplicato/assente/non valido; `module disable clearlag` → `clearlag = false`, comando non più disponibile, `/utils info` `clearlag=off` e `14/15 attivi`; `module enable clearlag` → comando di nuovo disponibile; `/utils reload` dopo cancellazione del file → ricreato con i default.
- Test manuali sul TOML (NeoForge): durate stringa (`intervalSeconds = "1m"` → 60, `warningSeconds = "30s"` → 30, `minAgeSeconds = "5s"` → 5); duplicati nelle esclusioni ignorati; `"*"` in `worlds` prevale sulle altre voci; valori fuori range → default con avviso `[serverwelcome-clearlag.toml] ...`; TOML malformato → impostazioni precedenti mantenute; 201+ esclusioni → le voci oltre 200 ignorate con avviso; persistenza dopo riavvio del server (`ClearLag caricate: pulizia automatica=on, intervallo=45s, avviso=on (5s), ...`); config riportata ai default.
- Test con client reale: chat `/utils clearlag now` (`Pulizia eseguita: rimossi ...; messaggio inviato a 1 player. Prossima pulizia automatica tra ...s.`) e `/utils clearlag status`; avviso e messaggio di pulizia colorati con `{seconds}`/`{count}`/`{server}`; messaggi non ricevuti da chi è fuori dai mondi gestiti; `off` senza avvisi/pulizie automatiche; `now` con solo messaggio di pulizia (nessun avviso). Screenshot: `clearlag-neoforge-warning.png`, `clearlag-neoforge-cleanup.png`, `clearlag-neoforge-now-chat.png`, `clearlag-neoforge-status-chat.png`.

### 36.3 Test Fabric 0.24.0 (server + client reali)
- Avvio: `[serverwelcome-modules.toml] modulo 'clearlag' mancante in [modules]: aggiunto con true`; `Moduli caricati (15/15 attivi): ..., spawn, clearlag`; `Creato file ClearLag predefinito: .\config\serverwelcome-clearlag.toml`; `ClearLag caricate: pulizia automatica=on, intervallo=300s, avviso=on (10s), messaggio=on, eta' minima=0s, esclusioni=0, mondi=*`; `/utils info` → `Server Utils v0.24.0 - mod server-side per Minecraft 1.21.11 (Fabric 0.20.1)`, `clearlag=on`, `15/15 attivi`.
- Script RCON `clearlag-tests.ps1` (stessi 88 check di NeoForge): **88/88 PASS**.
- Test automatico con client reale (`debug=true` durante i test poi `debug=false`): intervallo breve, avviso inviato a 3 s dalla pulizia con testo personalizzato `&c[Test] &fPulizia tra {seconds}s su {server}`, al termine log `ClearLag (automatica): rimossi 4 drop in 3 mondi (esclusi 0, troppo recenti 0, player raggiunti dal messaggio 1)`; chat colorata `[ClearLag]`/`[Test]` (screenshot `clearlag-fabric-warning.png`, `clearlag-fabric-cleanup.png`); con `minecraft:diamond` escluso: `rimossi 2 drop ... esclusi 1` e drop restato a terra (screenshot `clearlag-fabric-excluded.png`); `Drop` visibili con `PickupDelay` (screenshot `clearlag-fabric-items.png`).
- Pulizia: server e client chiusi, forceload rimosso in overworld e nether, `fabric/run/config/serverwelcome-clearlag.toml` riportato ai default, `serverwelcome-modules.toml` con `clearlag = true` (15/15).

### 36.4 Build e variante Loader 0.19.2
- NeoForge `gradlew build` (JDK 21): `build/libs/serverutils-0.24.0.jar` 447.596 byte, 164 voci, 68 sorgenti, `version="0.24.0"`, `README.txt` 2492 byte, classi `clearlag/ClearLagConfig`, `clearlag/ClearLagManager`, `clearlag/ClearLagRules`, `command/ClearLagCommands`.
- Fabric `gradlew build` (JDK 25): `fabric/build/libs/serverutils-0.24.0.jar` 859.340 byte, 179 voci, 74 sorgenti, `fabric.mod.json` `"version":"0.24.0"`, `fabricloader >=0.20.1`, `README.txt` 2492 byte.
- Variante Loader 0.19.2 (stessa build con `-Ploader_version=0.19.2 -Ploader_version_min=0.19.2 -Partifact_suffix=-fabric-loader0.19.2`, eseguita con `cmd /c`): `serverutils-fabric-loader0.19.2-0.24.0.jar` 859.339 byte, 179 voci, `fabricloader >=0.19.2`, `version 0.24.0` (compilata, non ritestata a runtime nella 0.24.0).
- `gradle.properties` Fabric resta sui default (`loader_version=0.20.1`, `loader_version_min=0.20.1`); i tre jar copiati in `dist/` (`serverutils-0.24.0-neoforge.jar`, `serverutils-0.24.0-fabric.jar`, `serverutils-0.24.0-fabric-loader0.19.2.jar`).

### 36.5 Limiti
- I test di avviso/pulizia automatica con client reale sono stati eseguiti con un solo player (Dev) e in un ambiente dev; il comportamento con più player in mondi diversi è coperto dalla logica di filtro (`acceptsWorld`) ma non da un test multi-client.
- La variante Fabric Loader 0.19.2 non è stata riavviata a runtime nella 0.24.0.

## 37. Aggiornamento automatico `/utils update` (0.25.0, NeoForge + Fabric)

### 37.1 Implementazione
- `update/UpdateCore` (identica su NeoForge e Fabric; solo JDK + Gson): `perform(Request)` con API GitHub `releases/latest`, confronto versioni semantico (`Version.tryParse`/`parseReleaseTag`), scelta asset (`serverutils-<ver>-<suffix>.jar`), download in `config/serverwelcome-update/` (limite 10 MiB) con verifica dimensione + SHA-256 dal campo `digest` dell'API, `validateJar` (NeoForge: `META-INF/neoforge.mods.toml` con `modId="serverwelcome"` e `version`; Fabric: `fabric.mod.json` con id/version/`environment: server` e `depends.fabricloader` soddisfatto dal Loader in esecuzione), installazione diretta oppure fallback con marcatore `pending-update.txt` + script di supporto (`apply-update.ps1` su Windows / `apply-update.sh` su Unix) che attende la chiusura del PID del server; `cleanupOnStart` per backup `serverutils-*.jar.old`, temporanei `.serverutils-update-*.tmp` e marcatore pending.
- `update/UpdateManager` (una copia per loader): NeoForge usa `ModList`/`IModFile.getFilePath()`/`FMLEnvironment.isProduction()`/`FMLPaths.CONFIGDIR`; Fabric usa `ServerContext.modVersion()`, `FabricLoader.getModContainer(...).getOrigin().getPaths()`, `FabricLoader.isDevelopmentEnvironment()`, `ServerContext.configDir()`, `ServerContext.fabricLoaderVersion()` per scegliere `-fabric` o `-fabric-loader0.19.2` (Loader < 0.20.1).
- Integrazione: `ServerWelcomeCommands.buildRoot` aggiunge `update` e `update check` con `requires(canAdmin)`; `update(...)` traduce `UpdateCore.Status` in chiavi `update.*` IT/EN, suoni e log; help `utils.help.admin.update`; `ConfigManager.initialize()` chiama `UpdateManager.cleanupOnStart()` su entrambi i loader.

### 37.2 Test harness `UpdateCore` (24/24 PASS, JDK 21, API GitHub reale, release v0.24.0)
Harness standalone in `com.serverwelcome.update` compilato con `UpdateCore.java` + Gson 2.13.2, senza Minecraft/loader, eseguito con `currentVersion` fittizia `0.23.0` per forzare il download della release reale `v0.24.0`:
- `check-only` (0.23.0, neoforge) → `CHECK_AVAILABLE`, latest `0.24.0`, asset `serverutils-0.24.0-neoforge.jar`; versione 0.24.0 e 0.25.0 → `ALREADY_LATEST` (anche con `checkOnly=false`, senza download).
- `validateJar`: jar NeoForge 0.24.0 valido; jar Fabric standard 0.24.0 valido con Loader 0.20.1; rifiutato con Loader 0.19.2 (`richiede Fabric Loader >= 0.20.1 (in esecuzione 0.19.2)`); versione sbagliata rifiutata (`versione '0.24.0' ... attesa 0.25.0`); jar NeoForge spacciato per Fabric rifiutato (`manca fabric.mod.json`).
- **Installazione diretta Fabric standard**: target finto `mods_fabric/serverutils-0.23.0-fabric.jar`; download reale di `serverutils-0.24.0-fabric.jar`, SHA-256 `ba1ac7f0183735caa797dd67c035a0ebfb25f413c5eab348021614f9d26aaa67` e 859.340 byte verificati; `UPDATED_APPLIED`; nuovo file `mods_fabric/serverutils-0.24.0-fabric.jar` (859.340 byte, stesso SHA-256), vecchio target rimosso, nessun `.old`/`.tmp` residuo, file in staging eliminato.
- **Installazione diretta variante Fabric Loader 0.19.2**: target finto `mods_legacy/serverutils-0.23.0-fabric-loader0.19.2.jar`; download reale di `serverutils-0.24.0-fabric-loader0.19.2.jar` (859.339 byte, SHA-256 `3a2a6620220c6164920e2aefa1c4607f27f4be52925b83c9841426a6f073d74d`); `UPDATED_APPLIED`; `fabric.mod.json` del nuovo jar con `fabricloader >=0.19.2`.
- **Jar bloccato su Windows (helper)**: target `mods_locked/serverutils-0.23.0-neoforge.jar` (copia del jar 0.24.0) tenuto aperto con `JarFile`; `perform(0.23.0, neoforge)` → `UPDATED_PENDING` (`PID ...`), marcatore `config/serverwelcome-update/pending-update.txt` e `serverutils-0.24.0-neoforge.jar` (447.596 byte) in staging, nuovo jar NON ancora in `mods_locked`; dopo l'uscita del processo di test, lo script PowerShell ha sostituito il jar bloccato: in `mods_locked` resta solo `serverutils-0.24.0-neoforge.jar` (447.596 byte, `version="0.24.0"` in `neoforge.mods.toml`), vecchio jar 0.23.0/backup/marcatore rimossi, `update.log` con `In attesa della chiusura del server (PID ...)` e `Aggiornamento applicato: ...`; `helper-stdio.log` vuoto (nessun errore PowerShell).
- **Pulizia all'avvio**: marcatore 0.25.0 + file pronto + backup `.jar.old` + temporaneo `.tmp` con `cleanupOnStart(..., "0.24.0")` → 1 avviso (`aggiornamento in sospeso alla versione 0.25.0 non applicato ...`), marcatore rimosso, file pronto mantenuto, backup e temporaneo rimossi; caso `version <= current` → marcatore/file pronti/backup rimossi con info.
- **Errori**: `http://127.0.0.1:9/none` → `NETWORK_ERROR`; release inesistente (`.../releases/tags/v0.0.0`) → `HTTP_ERROR` con dettaglio `HTTP 404 ...`; marcatore pending 0.26.0 → `PENDING_EXISTS` (latest 0.26.0, nessun download); path non `.jar` o `null` → `DEV_ENV`.
- Risultato: `===== HARNESS RESULT: pass=24 fail=0 =====`.

### 37.3 Test comando `/utils update` nei server dev 0.25.0
- **NeoForge 0.25.0 (`runServer` + RCON)**: `/utils info` → `Server Utils v0.25.0 - mod server-side per Minecraft 1.21.11 (NeoForge 21.11.42)`, `Moduli: ... (15/15 attivi)`; `/utils help` → `/utils update [check] - controlla e installa l'ultima versione (serve un riavvio del server)`; `/utils update check` e `/utils update` → `Server Utils è già aggiornato: versione 0.25.0 (ultima release 0.24.0).`; log: `Aggiornamento: controllo release GitHub per NeoForge (versione attuale 0.25.0)` + `Aggiornamento: gia' aggiornato (versione 0.25.0, ultima release 0.24.0)`; avvio senza errori da `cleanupOnStart`.
- **Fabric 0.25.0 (`runServer` + RCON)**: `/utils info` → `Server Utils v0.25.0 - mod server-side per Minecraft 1.21.11 (Fabric 0.20.1)`, 15/15; `/utils update check` e `/utils update` → `Server Utils è già aggiornato: versione 0.25.0 (ultima release 0.24.0).`; log: `Aggiornamento: controllo release GitHub per Fabric (versione attuale 0.25.0)` + `Aggiornamento: gia' aggiornato (versione 0.25.0, ultima release 0.24.0)`; avvio senza errori da `cleanupOnStart`.
- In entrambi i server dev `runServer` la mod è caricata dalle classi: la funzione `currentJarPath()` restituisce `null` e, se ci fosse una versione nuova da installare, il comando risponderebbe `update.err.dev` (percorso verificato nell'harness con `DEV_ENV`).

### 37.4 Build e variante Loader 0.19.2
- NeoForge `gradlew build` (JDK 21): `build/libs/serverutils-0.25.0.jar` 481.566 byte, 175 voci, 70 sorgenti, `version="0.25.0"`, `README.txt` 2492 byte, classi `update/UpdateCore` (+ inner `Asset`, `CleanupReport`, `Request`, `Result`, `Status`, `Version`) e `update/UpdateManager`.
- Fabric `gradlew build` (JDK 25): `fabric/build/libs/serverutils-0.25.0.jar` 893.544 byte, 190 voci, 76 sorgenti, `fabric.mod.json` `"version":"0.25.0"`, `fabricloader >=0.20.1`, `README.txt` 2492 byte, stesse classi `update/*`.
- Variante Loader 0.19.2 (`-Ploader_version=0.19.2 -Ploader_version_min=0.19.2 -Partifact_suffix=-fabric-loader0.19.2`, con `cmd /c`): `serverutils-fabric-loader0.19.2-0.25.0.jar` 893.543 byte, 190 voci, `fabricloader >=0.19.2`, `version 0.25.0` (compilata, non ritestata a runtime nella 0.25.0). `gradle.properties` Fabric resta sui default (`0.20.1`/`0.20.1`).

### 37.5 Verifica post-release v0.25.0 (dopo la pubblicazione della release)
- Harness `PostRelease` (5/5 PASS) con `UpdateCore` e API GitHub reale dopo la pubblicazione della release `v0.25.0`:
  - `checkOnly` con versione fittizia 0.24.0, suffix `fabric`, Loader 0.20.1 → `CHECK_AVAILABLE`, latest `0.25.0`, asset `serverutils-0.25.0-fabric.jar`;
  - `checkOnly` con versione fittizia 0.24.0, suffix `fabric-loader0.19.2`, Loader 0.19.2 → `CHECK_AVAILABLE`, asset `serverutils-0.25.0-fabric-loader0.19.2.jar`;
  - versione 0.25.0 → `ALREADY_LATEST`;
  - download e installazione diretta del jar NeoForge pubblicato: `serverutils-0.25.0-neoforge.jar` (481.566 byte, SHA-256 `e34e980539efc7bfcec1d1a943d8c4719bd2be6f0096a47ceb4f0c51adc4fcc2`, `version="0.25.0"` in `neoforge.mods.toml`), vecchio finto jar 0.24.0 rimosso;
  - download e installazione diretta del jar Fabric pubblicato: `serverutils-0.25.0-fabric.jar` (893.544 byte, SHA-256 `19263faea132e7c7cdd50ea126bdedfe2eda38d6728ac5e15e7fe06502d6fc8a`, `"version":"0.25.0"` in `fabric.mod.json`), vecchio finto jar 0.24.0 rimosso; digest API verificato in entrambi i casi.
- La release GitHub `v0.25.0` è stata pubblicata con i 3 asset (NeoForge 481.566 byte, Fabric 893.544 byte, Fabric Loader 0.19.2 893.543 byte) e il sito GitHub Pages aggiornato a 0.25.0.

### 37.6 Limiti
- Il comando `/utils update` non è stato eseguito end-to-end su un server di produzione con download e riavvio reali: in `runServer` la mod è caricata dalle classi e l'installazione è bloccata con `DEV_ENV`. Il percorso completo (API GitHub reale, download, SHA-256, validazione, installazione diretta e sostituzione del jar bloccato su Windows tramite script di supporto) è coperto dall'harness `UpdateCore` con la release reale v0.24.0 e dal test del comando per la parte controllo/help/permessi/log su entrambi i loader.
- La 0.24.0 non contiene `/utils update`: il primo passaggio alla 0.25.0 richiede l'installazione manuale del jar; dalle versioni successive basta `/utils update` + riavvio.
- Il comando è sincrono e può bloccare brevemente il thread server durante il download; il limite API GitHub senza token è di 60 richieste/ora per IP.
- La variante Fabric Loader 0.19.2 non è stata riavviata a runtime nella 0.25.0; la scelta automatica dell'asset `-fabric-loader0.19.2` è coperta dall'harness (`assetSuffix` testato direttamente; `UpdateManager` Fabric usa `isVersionOlderThan(loader, 0, 20, 1)`).

## 38. Modulo `login` — autenticazione offline-mode, premium Mojang e blocco player non autenticati (0.25.1, NeoForge + Fabric)

### 38.1 Implementazione
- Modulo `login` (`ModuleId.LOGIN`, 16° modulo, attivo di default, nessuna dipendenza): `ModulesConfig` aggiornato, migrazione automatica di `serverwelcome-modules.toml`, `module.name.login = "Login"`; `ModuleManager.isActive(LOGIN)` = modulo attivo. `ConfigManager.initialize()` → `LoginManager.initialize()`, `/utils reload` → `LoginManager.reloadFromDisk()` (log `login=N account (M premium)`).
- File e classi identiche sui due loader: `login/LoginConfig` (`serverwelcome-login.toml`: `minPasswordLength` 8 [4..64], `maxPasswordLength` 64 [8..128], `maxLoginAttempts` 5 [1..20], `lockoutSeconds` 60 [1..86400], `loginTimeoutSeconds` 120 [10..3600]; fallback con avvisi), `login/LoginAccounts` (`serverwelcome-login-accounts.toml`: `[[accounts]]` con `name`, `premium`, `salt`, `hash`, `iterations`, `lastLogin`; validazione Base64/duplicati/range), `login/Passwords` (PBKDF2WithHmacSHA256, 210.000 iterazioni, salt 16 byte `SecureRandom`, chiave 256 bit, `MessageDigest.isEqual`), `command/LoginCommands` (pubblici `/register`/`/reg`, `/login`/`/l`, `/changepassword`, `/premium [confirm]`; admin `/utils login settings|timeout|lockout|status|reset|unpremium`).
- `login/LoginManager` (due copie; differiscono solo `ensurePaths()` e i listener NeoForge): sessioni `ConcurrentHashMap<UUID, LoginSession>`, lockout `nomeLower|ip`, pending premium con TTL 120 s; join blocca i player offline-mode non autenticati e invia prompt con secondi del timer; tick congela posizione (`teleportTo` se spostato), azzera movimento/fall distance, ferma veicoli, rende invulnerabili e disconnette allo scadere di `loginTimeoutSeconds`; `handleRegister`/`handleLogin`/`handleChangePassword`/`handlePremiumInfo`/`handlePremiumConfirm` con validazione, PBKDF2, tentativi e lockout; `adminSettings`/`adminSetTimeout`/`adminSetLockout`/`adminStatus`/`adminReset`/`adminUnpremium`; `usesPremiumHandshake`/`prepareLoginProfile` per il flusso premium; `onModuleStateChanged` per blocco/sblocco immediato.
- Mixin (identici sui due loader, aggiunti a `serverwelcome.mixins.json`): `ServerLoginPacketListenerImplMixin` (`@Redirect` su `MinecraftServer.usesAuthentication()` in `handleHello` = `server.usesAuthentication() || LoginManager.usesPremiumHandshake(requestedUsername, server)`; `@ModifyVariable` argsOnly su `startClientVerification(GameProfile)` → `LoginManager.prepareLoginProfile`), `LoginGuardMixin` (23 `@Inject` HEAD cancellabili su `ServerGamePacketListenerImpl` per movimento/veicoli/input/azioni/uso oggetti/interazioni/pick block/teleport-to-entity/animate/player command/abilità/carry item/contenitori/creativa/recipe/libri/cartelli/trade + chat e comandi con `remindLocked` e `isAllowedLockedCommand`), `ItemEntityPickupMixin` (`playerTouch` cancellato se `isLocked`). Applicazione verificata nei log: `Mixing ItemEntityPickupMixin ... into net.minecraft.world.entity.item.ItemEntity`, `Mixing ServerLoginPacketListenerImplMixin ... into net.minecraft.server.network.ServerLoginPacketListenerImpl`, `Mixing LoginGuardMixin ... into net.minecraft.server.network.ServerGamePacketListenerImpl` (NeoForge; su Fabric i test comportamentali confermano l'applicazione).
- Integrazione: `ServerWelcomeCommands.register` → `LoginCommands.registerPublic(dispatcher)`, `buildRoot` → `LoginCommands.adminNode().requires(adminGate(ModuleId.LOGIN))`, help `utils.help.admin.login`; `ModuleCommands.applyEffects` → `LoginManager.onModuleStateChanged(server, enabled)`; `ServerWelcomeMod` NeoForge listener join/logout/tick, Fabric chiamate in JOIN/DISCONNECT/tick; chiavi `login.*` IT/EN in `Messages`.

### 38.2 Test NeoForge 0.25.1 (server dev + client reale)
- Avvio: `[serverwelcome-modules.toml] modulo 'login' mancante in [modules]: aggiunto con true`; `Moduli caricati (16/16 attivi): ..., clearlag, login`; `Creato file Login predefinito: ...\run\config\serverwelcome-login.toml`; `Creato file account Login predefinito: ...\run\config\serverwelcome-login-accounts.toml`; `Login caricate: password 8-64 caratteri, tentativi=5, blocco=60s, timeout=120s, account=0 (premium=0)`; `/utils info` → `Server Utils v0.25.1 ... (NeoForge 21.11.42)`, `Moduli: ..., clearlag=on, login=on (16/16 attivi)`; `/utils help` → `/utils login settings|timeout <durata>|lockout <durata>|status|reset|unpremium <player> - gestisce il modulo Login ...`.
- Join bloccato (client reale, lingua en): messaggio `[Login] Welcome Dev! Register a password with /register <password> <confirm> to play (minimum 8 characters). You have 150 seconds.` (timeout temporaneo 150s durante il test, poi riportato a 120s); 25 pressioni di W → `data get entity Dev Pos` identico prima/dopo (`[8.41925157063803d, 64.0d, -10.47752454373023d]`); chat `ciao` e comando `/utils info` annullati (nessuna riga nel log, nessun output) con promemoria `[Login] You must log in first with /login <password> (or register with /register <password> <confirm>).`; log mixin `blockChat`/`blockCommand`/`blockSignedCommand` usati.
- Registrazione: `/register short short` → `Password must be between 8 and 64 characters long.`; `/register Password123 Different123` → `The two passwords do not match.`; `/register Password123 Password123` → `Registration complete: you are now logged in. Have fun!`; account creato con `salt = "ZELPm94auQbZy/xCzMMS3Q=="`, `hash = "VUpCCgLCoIuj+KHomx1Wpgd+S/FQF41BWQAz+vBsouk="`, `iterations = 210000`, `lastLogin = 1798661236609`; log `Login: Dev ha registrato la password (account creato)`; screenshot `login-locked.png`, `login-blocked-chat.png`, `login-registered.png`.
- Cambio password e login: `/changepassword Password123 NewPassword456` → `Password changed successfully.` (log `Login: Dev ha cambiato la password`); riavvio client → `Welcome Dev! Log in with /login <password> to play. You have 150 seconds.` (timer 150s di test); `/login WrongPass123` → `Wrong password. Attempts left: 4.`; `/login NewPassword456` → `Login successful. Have fun!`; log `password errata (tentativo 1/5)` e `autenticato con password`; screenshot `login-success.png`.
- Comandi timer/lockout: `/utils login settings` → `Login: timer di autenticazione=120s, blocco tentativi=60s, tentativi massimi=5, password=8-64 caratteri`; `/utils login timeout 5m` → 300s; `/utils login lockout 2m` → 120s; `/utils login timeout 5s` → `Timer di login non valido: usa un valore tra 10 e 3600 secondi oppure s/m/h/d (es. 30s, 2m, 5m).`; `/utils login lockout 0` → `Durata del blocco non valida: usa un valore tra 1 e 86400 secondi oppure s/m/h/d.`; `/utils login timeout 2m30s` → 150s; file aggiornato (`lockoutSeconds = 120`, `loginTimeoutSeconds = 150`).
- Lockout: `/utils login lockout 15s`; 5 `/login WrongPass123` → log `tentativo 1/5` ... `tentativo 5/5`, `Login: Dev bloccato per 15s dopo troppi tentativi falliti`, disconnessione `[Login] Too many failed login attempts: try again in 15 seconds.`; riconnessione entro il blocco → `Login: Dev rifiutato per blocco attivo (2s rimanenti)`; dopo la scadenza riconnessione e `/login NewPassword456` → `autenticato con password`.
- Timeout: `/utils login timeout 10s`; join senza login → dopo 10 s log `Login: Dev disconnesso per timeout di autenticazione (10s)` e `Lost connection: [Login] Login timed out: reconnect and use /login or /register.`; ripristinati `/utils login timeout 120s` e `/utils login lockout 60s` (`settings` → 120s/60s).
- Premium (client offline/cracked): `/premium` → avviso `To enable premium login (Mojang verification on next join) run /premium confirm. Do not do it if the account is not originally premium: you would be locked out until an admin runs /utils login unpremium <name>.`; `/premium confirm` → `premium = true` nel file, log `Login: Dev ha attivato la verifica premium (riconosciuto al prossimo accesso)`, disconnessione `[Login] Premium account enabled: reconnect for Mojang verification.`; riconnessione → log `[ServerLoginPacketListenerImpl]: Dev (/127.0.0.1:62341) lost connection: Disconnected`, nessun `UUID of player`/join, client con schermata `Failed to connect to the server - Failed to log in: Invalid session (Try restarting your game and the launcher)` (screenshot `login-premium-reject.png`); `/utils login unpremium Dev` → `Verifica premium rimossa per Dev: al prossimo accesso servirà la password.`, `premium = false`; riconnessione → prompt login, `/login NewPassword456` → autenticato.
- Admin: `/utils login status Dev` → `Account Dev: registrato=sì, premium=no, ultimo accesso=2026-12-30 20:55:02, blocco=nessuno` (durante i test corretto un `NullPointerException` quando l'account esiste ma il player non è online: `Optional.orElse(online.getGameProfile().name())` valutato eagerly → `orElseGet`; verificato dopo il fix con `Account Dev: registrato=sì, ...` e `Account 'Nessuno' non trovato.`); `/utils login reset Dev` online → reset, disconnessione `[Login] Your password was reset by an administrator: reconnect and register a new password.`, `registrato=no`; `/utils login status` offline con account → ok.
- Modulo on/off a runtime: `/utils module disable login` → `Modulo 'login' (Login) disattivato.`, log `Login: modulo disattivato (accesso libero, nessuna richiesta di password)`, `/utils info` del player sbloccato → `login=off (15/16 attivi)`, `/utils login ...` non disponibile; `/utils module enable login` → `Modulo 'login' (Login) attivato.`, log `Login: modulo attivato`, `Login: Dev in attesa di login (account registrato)`, player ri-bloccato fino a `/login`.
- Config: valori fuori range (`minPasswordLength=2`, `maxPasswordLength=10`, `maxLoginAttempts=99`, `lockoutSeconds=0`, `loginTimeoutSeconds=5`) + `/utils reload` → 4 avvisi (`minPasswordLength=2 fuori intervallo (4..64): uso 8`, `maxLoginAttempts=99 ... uso 5`, `lockoutSeconds=0 ... uso 60`, `loginTimeoutSeconds=5 ... uso 120`) e `password 8-10 caratteri`; file con BOM/errore di sintassi → `Reload Login fallita (...): mantengo le impostazioni e gli account precedenti`; file eliminato + `/utils reload` → ricreato con i default.

### 38.3 Test Fabric 0.25.1 (server dev + client reale)
- Avvio: `[serverwelcome-modules.toml] modulo 'login' mancante in [modules]: aggiunto con true`; `Moduli caricati (16/16 attivi): ..., clearlag, login`; creati `.\config\serverwelcome-login.toml` e `serverwelcome-login-accounts.toml`; `Login caricate: password 8-64 caratteri, tentativi=5, blocco=60s, timeout=120s, account=0 (premium=0)`; `/utils info` → `Server Utils v0.25.1 ... (Fabric 0.20.1)`, `login=on (16/16 attivi)`.
- Join bloccato (client reale): messaggio di registrazione; 20 pressioni di W → `data get entity Dev Pos` identico (`[-126.13846795388115d, 83.0d, -5.114237051766802d]`); chat/`/utils info` annullati con promemoria; `/register Password123 Password123` → `Login: Dev ha registrato la password (account creato)`; `/changepassword Password123 NewPassword456` → `Login: Dev ha cambiato la password`; riavvio client → `Login: Dev in attesa di login (account registrato)`; `/login WrongPass123` → `tentativo 1/5`; `/login NewPassword456` → `autenticato con password`.
- Premium: `/premium confirm` → `premium = true`, `Login: Dev ha attivato la verifica premium ...`, kick `[Login] Premium account enabled: reconnect for Mojang verification.`; riconnessione con client offline → log `Dev (/127.0.0.1:49469) lost connection: Disconnected` lato `ServerLoginPacketListenerImpl`, nessun join (schermata `Invalid session`, screenshot `login-fabric-premium-reject.png`); `/utils login unpremium Dev` → `premium=false`; `/utils login status Dev` → `Account Dev: registrato=sì, premium=no, ultimo accesso=2026-12-30 21:19:13, blocco=nessuno`; `/utils login reset Dev` → `registrato=no`; `status Nessuno` → non trovato.
- Comandi timer: `/utils login settings` → 120s/60s/5/8-64; `timeout 2m` → 120s; `timeout 3s` rifiutato (10..3600); `lockout 90s` → 90s; `timeout 120s` e `lockout 60s` ripristinati.
- Modulo: `/utils module disable login` → `Modulo 'login' (Login) disattivato.`, `/utils info` `login=off (15/16 attivi)`, `/utils login settings` → `Incorrect argument for command`, `/utils help` senza riga admin Login, log `Login: modulo disattivato (accesso libero, nessuna richiesta di password)`; `/utils module enable login` → `16/16`, comando e help di nuovo disponibili.
- Pulizia: server/client chiusi, porte 25565/25576 libere, config Login ai default, file account dei test rimosso (ricreato vuoto al prossimo avvio).

### 38.4 Build e variante Loader 0.19.2
- NeoForge `gradlew build` (JDK 21): `build/libs/serverutils-0.25.1.jar` 527.373 byte, 189 voci, 78 sorgenti, `version="0.25.1"`, `README.txt` 2492 byte, classi `login/*` (LoginConfig, LoginAccounts, Passwords, LoginManager) e `command/LoginCommands`, mixin `LoginGuardMixin`/`ServerLoginPacketListenerImplMixin`/`ItemEntityPickupMixin`.
- Fabric `gradlew build` (JDK 25): `fabric/build/libs/serverutils-0.25.1.jar` 939.167 byte, 204 voci, 84 sorgenti, `fabric.mod.json` `"version":"0.25.1"`, `fabricloader >=0.20.1`, `README.txt` 2492 byte.
- Variante Loader 0.19.2 (`-Ploader_version=0.19.2 -Ploader_version_min=0.19.2 -Partifact_suffix=-fabric-loader0.19.2`): `serverutils-fabric-loader0.19.2-0.25.1.jar` 939.167 byte, 204 voci, `fabricloader >=0.19.2`, `version 0.25.1` (compilata, non ritestata a runtime nella 0.25.1).
- Verifica file condivisi: `LoginConfig.java`, `LoginAccounts.java`, `Passwords.java`, `LoginCommands.java` e i 3 mixin sono byte-identical tra le due copie; `LoginManager.java` differisce solo per `ServerContext.configDir()` e l'assenza dei listener NeoForge.

### 38.5 Verifica post-release v0.25.1 (dopo la pubblicazione)
- Harness `PostRelease251` (5/5 PASS) con `UpdateCore` e API GitHub reale dopo la pubblicazione della release `v0.25.1`: `checkOnly` 0.25.0 → `CHECK_AVAILABLE` 0.25.1 per `serverutils-0.25.1-fabric.jar` e `serverutils-0.25.1-fabric-loader0.19.2.jar`; 0.25.1 → `ALREADY_LATEST`; download e installazione diretta del jar NeoForge pubblicato (`serverutils-0.25.1-neoforge.jar`, 527.373 byte, SHA-256 `e8d1825d295fd258b31946685692e1808bfbd67783c6a75d1890c54d828356a8`, `version="0.25.1"`) e del jar Fabric pubblicato (`serverutils-0.25.1-fabric.jar`, 939.167 byte, SHA-256 `3707d9e7cdf24757ee60622420ce10687a805204619cc07bffbf3127aa35a4c9`, `"version":"0.25.1"`), digest API verificati e vecchi jar 0.25.0 rimossi. La release GitHub `v0.25.1` è pubblicata con i 3 asset (NeoForge 527.373 byte, Fabric 939.167 byte, Fabric Loader 0.19.2 939.167 byte) e GitHub Pages aggiornato a 0.25.1.

### 38.6 Limiti
- La **verifica Mojang riuscita** con un account premium reale non è stata eseguita (nessun account premium disponibile nell'ambiente di test). È stato verificato su entrambi i loader il percorso di rifiuto con client offline/cracked su username premium (`Invalid session`, nessun join), e il codice riusa il flusso vanilla (`handleKey` → `hasJoinedServer` → `startClientVerification`) con conversione dell'UUID online in UUID offline e registrazione della verifica pending.
- Testare la variante Fabric Loader 0.19.2 a runtime (compilata ma non riavviata nella 0.25.1) e, su un server reale, il flusso completo con un account premium vero.
- Il file account e il lockout in memoria non sono pensati per server molto grandi (nessun database, liste in RAM); il lockout si azzera al riavvio. Su server offline un nome non ancora registrato può essere registrato dal primo che lo usa (limite intrinseco dell'offline-mode).
