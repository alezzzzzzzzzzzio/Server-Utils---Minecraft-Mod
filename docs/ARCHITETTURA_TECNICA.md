# Architettura Tecnica — Mod Server-Side (ArcLight 1.21.11)

Riferimenti verificati su Minecraft 1.21.11 / NeoForge 21.11.x (javadoc 21.11.48, dicembre 2026) e sulla branch ArcLight 1.21.11 `GroupOfSoldiers`. Dettaglio delle fonti in `VERIFICHE_TECNICHE.md`.

---

## 1. Contesto runtime

| Componente | Valore |
|---|---|
| Minecraft | 1.21.11 |
| Java | 21 |
| Server | ArcLight 1.21.11 (`GroupOfSoldiers`) |
| Loader | **NeoForge 21.11.42** (versione usata da ArcLight; Forge non supportato su questa branch) |
| Bukkit API | 1.21-R7 (inclusa da ArcLight) |
| Mod target | NeoForge 21.11.x, build allineata ad ArcLight (pin `neo_version=21.11.42`) |

### Implicazioni ArcLight

- **Nessuna dipendenza da LuckPerms.** La mod funziona da sola.
- ArcLight è un server Bukkit costruito sopra NeoForge: espone `config/arclight.conf` con l'opzione `compatibility.forward-permission`:
  - `true` (tipico): le query al permesso NeoForge vengono inoltrate a Bukkit;
  - `reverse`: le query Bukkit vengono inoltrate al permesso NeoForge;
  - `false`: forwarding disabilitato.
  Il valore effettivo va verificato sul server: i controlli interni della mod non devono dipendere solo da `PermissionAPI`, ma avere fallback su gruppo interno e OP.
- La branch 1.21.11 è **sperimentale/legacy** nella wiki ArcLight: versioni di NeoForge e comportamento possono cambiare. Bloccare le versioni e testare dopo ogni aggiornamento.
- Vault ed EssentialsX Chat sono plugin Bukkit: la mod non può registrarvisi direttamente senza un plugin di supporto (vedi §4.4 e §5.4).

### Mod solo server

- Classe principale: `@Mod(value = "serverwelcome", dist = Dist.DEDICATED_SERVER)`: la classe mod viene caricata solo sul server dedicato.
- `META-INF/neoforge.mods.toml` come da MDK 1.21.11: `license`, `[[mods]]` (`modId`, `version`, `displayName`, `description`) e dipendenze `neoforge`/`minecraft` (con `side="BOTH"`). **Nessun `displayTest`**: era la proprietà di Forge (e delle vecchie versioni NeoForge) per le mod server-only, ma FML 10.x (usato da NeoForge 1.21.11) non la legge più.
- **Connessione senza la mod sul client**: in NeoForge 1.21.x la compatibilità è negoziata sui canali payload (`RegisterPayloadHandlersEvent` / `PayloadRegistrar`). Un canale mancante sul client fa fallire il join **solo se non è `optional`**. La mod non registra alcun payload (e in futuro, se servisse, li registrerebbe solo con `.optional()`), quindi i client che non ce l'hanno entrano normalmente.
- Nessuna registrazione client: niente `RegisterClient*`, niente asset, niente entità/blocchi/item custom.
- **Il player non installa questa mod**; deve comunque avere i requisiti del server ArcLight (versione, loader e mod già richieste dal modpack).

---

## 2. Componenti della mod

### 2.1 Entry point

```java
@Mod(value = "serverwelcome", dist = Dist.DEDICATED_SERVER)
public class ServerWelcomeMod {
    public ServerWelcomeMod(IEventBus modBus, ModContainer container) {
        // registrazione listener game bus: NeoForge.EVENT_BUS.addListener(...)
        // registrazione PermissionNode: PermissionGatherEvent.Nodes
    }
}
```

- Eventi di gioco (player join, interazioni, chat, permessi) su `NeoForge.EVENT_BUS`.
- Eventi di mod/registrazione sul `modBus` iniettato.

### 2.2 Configurazione

Cinque file nella cartella `config/` (schema completo in `CONFIGURAZIONE.md`):

| File | Gestore | Contenuto |
|---|---|---|
| `serverwelcome-common.toml` | NeoForge `ModConfigSpec` (`ModConfig.Type.COMMON`, registrato con `ModContainer.registerConfig`) | `[welcome]`, `[prefix]`, `[perms]` (`enabled`, `defaultGroup`, `firstJoinOnly`), `[interaction]`, `[economy]`, `[teleportation]` (`enabled` + `homes`/`warps`/`tpa`), `[sounds]`, `[integration]` |
| `serverwelcome-groups.toml` | NightConfig 3.8.3 (`TomlParser`/`TomlWriter`, incluso in NeoForge) | array di tabelle `[[perms.groups]]` (`id`, `displayName`, `permissions`) |
| `serverwelcome-kits.toml` | NightConfig 3.8.3 | array di tabelle `[[kits]]` (`id`, `displayName`, `type`, `price`, `items` in SNBT) |
| `serverwelcome-modules.toml` | NightConfig 3.8.3 | tabella `[modules]` con stato booleano per ogni `ModuleId` (`welcome`, `prefix`, `perms`, `interaction`, `economy`, `kits`, `teleportation`, `homes`, `warps`, `tpa`) |
| `serverwelcome-warps.toml` | NightConfig 3.8.3 (`config/WarpsConfig`) | array di tabelle `[[warps]]` (`name`, `world`, `x`, `y`, `z`, `yaw`, `pitch`, `price`) |

- I gruppi stanno in un file separato perché `ModConfigSpec` non supporta gli array di tabelle (`[[perms.groups]]`): `ConfigManager` crea il file con i gruppi predefiniti (`member`, `vip`) se assente, lo valida (id duplicati/mancanti, displayName, permessi) e in caso di TOML non valido **non** lo sovrascrive e mantiene i gruppi precedenti.
- `serverwelcome-common.toml` è ricaricato automaticamente da FML quando cambia (`ModConfigEvent.Loading`/`Reloading`, mod bus): i valori letti da `ModConfigSpec` sono sempre aggiornati. `ConfigManager.onConfigLoading/onConfigReloading` aggiorna il flag `debug` e rivalida le incoerenze con i gruppi (`perms.defaultGroup` inesistente, `prefix.format` vuoto, doppio prefisso `events`).
- `/utils reload` rilegge `serverwelcome-groups.toml`, rivalida tutto e aggiorna il flag `debug`; il reload dei file `ModConfig` non viene forzato perché FML non espone un reload pubblico per singola config (`ConfigTracker.loadConfigs` riaprirebbe tutti i config).
- Classi: `com.serverwelcome.config.ServerWelcomeConfig` (spec), `GroupsConfig` (parsing/scrittura gruppi), `ConfigManager` (stato runtime, validazione, debug, reload).

### 2.3 Eventi e ordine di esecuzione al join

- `PlayerEvent.PlayerLoggedInEvent` (non cancellabile, game bus; `event.getEntity()` è il `ServerPlayer` lato server).
- `PlayerEvent.PlayerLoggedOutEvent` per cleanup.
- `ServerChatEvent` (server-only, cancellabile; `setMessage(Component)`).
- `PlayerInteractEvent.*`, `AttackEntityEvent`, `BlockEvent.BreakEvent` (dettagli §6).

**Attenzione al timing**: `PlayerLoggedInEvent` scatta dentro `PlayerList.placeNewPlayer`, prima che il client abbia completato il primo tick. Per gruppo, prefisso e dialog conviene schedulare un **unico task ritardato** sul thread server, non eseguire tutto dentro l'evento.

Implementazione (Fase 1, estesa in Fasi 2-4): `JoinScheduler` mantiene una coda di join pendenti per UUID e la processa in `ServerTickEvent.Post` (coda ordinata per tick di scadenza; nessun `TickTask`); `JoinPipeline` esegue gruppo interno (Fase 2) → prefisso (Fase 3) → dialog di benvenuto (Fase 4). `delayTicks = 0` equivale a 1 tick (mai nello stesso tick del join). Al logout (`PlayerLoggedOutEvent`) il task pendente viene rimosso subito; all'esecuzione il player viene riletto da `PlayerList` e, se non è più online, il task viene scartato senza errori.

Flusso join (dopo `welcome.delayTicks`, default 20 tick; `0` = prossimo tick utile):

1. Se il player non è più online (disconnesso durante l'attesa), interrompere il task senza errori.
2. Se `perms.enabled`: assegna il gruppo interno secondo `firstJoinOnly` → §5.
3. Se `prefix.enabled`: applica/aggiorna il prefisso → §4.
4. Se `welcome.enabled`: invia il dialog di benvenuto → §3.
5. Persistenza aggiornata (§8).

Ordine obbligatorio: il prefisso usa il gruppo assegnato al punto 2 (`{rank}`).

---

## 3. Messaggio di benvenuto via Dialog

### 3.1 Classi verificate (Minecraft 1.21.11)

| Simbolo | FQN / nota |
|---|---|
| `Dialog` | `net.minecraft.server.dialog.Dialog` (interfaccia) |
| `NoticeDialog` | `net.minecraft.server.dialog.NoticeDialog` (record: `common`, `action`) |
| `CommonDialogData` | `net.minecraft.server.dialog.CommonDialogData` |
| `PlainMessage` | `net.minecraft.server.dialog.body.PlainMessage` (record: `contents`, `width`) |
| `ActionButton` | `net.minecraft.server.dialog.ActionButton` (record: `button`, `action`) |
| `CommonButtonData` | `net.minecraft.server.dialog.CommonButtonData` (record: `label`, `tooltip`, `width`) |
| `DialogAction` | `net.minecraft.server.dialog.DialogAction` (`CLOSE`, `NONE`, `WAIT_FOR_RESPONSE`) |
| Apertura | `ServerPlayer.openDialog(Holder<Dialog>)` |
| Packet (solo se serve) | `net.minecraft.network.protocol.common.ClientboundShowDialogPacket`, costruttore `(Holder<Dialog>)` |

> La bozza precedente usava `new Dialog(...)`, `DialogBody`, `ActionButton(Component, Optional, int)` e il package `network.protocol.game`: erano tutti errati.

### 3.2 Implementazione consigliata

Usare `ServerPlayer.openDialog(Holder.direct(dialog))`: è l'API vanilla che incapsula l'invio del packet. Non serve costruire il packet a mano.

```java
public static void openWelcome(ServerPlayer player, String title, String body, String buttonLabel) {
    CommonDialogData common = new CommonDialogData(
        Component.literal(title),
        Optional.empty(),          // externalTitle
        true,                      // canCloseWithEscape
        false,                     // pause: NON mettere in pausa il gioco
        DialogAction.CLOSE,        // afterAction
        List.of(new PlainMessage(Component.literal(body), PlainMessage.DEFAULT_WIDTH)),
        List.of()                  // inputs
    );

    ActionButton ok = new ActionButton(
        new CommonButtonData(Component.literal(buttonLabel), CommonButtonData.DEFAULT_WIDTH),
        Optional.empty()           // nessuna azione server; chiude il dialog
    );

    NoticeDialog dialog = new NoticeDialog(common, ok);
    player.openDialog(Holder.direct(dialog));
}
```

- `Holder` è `net.minecraft.core.Holder`.
- In alternativa al pulsante custom: `NoticeDialog.DEFAULT_ACTION` (pulsante OK di default: `CommonComponents.GUI_OK`, larghezza 150, `Optional.empty()` come azione).
- `Optional.empty()` come azione del pulsante non invia click event al server: è lo stesso schema di `NoticeDialog.DEFAULT_ACTION`; il pulsante chiude il dialog (`afterAction = CLOSE`). Il comportamento di chiusura con pulsante/ESC va confermato a schermo sul client.
- `CommonDialogData` vuole anche `List<Input>` e `List<DialogBody>`: qui lista vuota e un solo `PlainMessage`.

Implementazione Fase 3-4 (`dialog/WelcomeDialog`):

- `WelcomeDialog.sendOnJoin(player)` (chiamato da `JoinPipeline` se `welcome.enabled`) e `WelcomeDialog.sendManual(player)` (comando `/utils welcome <player>`).
- Testi: `welcome.title`, `welcome.body`, `welcome.button` (oppure `titleEnglish`/`bodyEnglish`/`buttonEnglish` se il client del player è in inglese e la variante non è vuota) con placeholder `{player}` e `{server}` (`TextParser.applyPlaceholders` con `Map`) e colori legacy `§`/`&` (`TextParser.parseLegacy`); `Component` pronti per `CommonDialogData`/`CommonButtonData`. Il debug log riporta `lang=EN|IT` e i testi risolti.
- Struttura: `CommonDialogData(title, Optional.empty(), true, false, DialogAction.CLOSE, List.of(new PlainMessage(body, PlainMessage.DEFAULT_WIDTH)), List.of())`; `ActionButton(new CommonButtonData(button, CommonButtonData.DEFAULT_WIDTH), Optional.empty())`; `NoticeDialog`; `player.openDialog(Holder.<Dialog>direct(dialog))`. Il codec di rete (`ByteBufCodecs.holder`) supporta gli holder diretti (`DIRECT_HOLDER_ID = 0`).
- Log: al join `dialog di benvenuto inviato (primo ingresso)` / `(firstJoinOnly=false)`; se già inviato con `firstJoinOnly=true`: `dialog di benvenuto non inviato (già accolto, firstJoinOnly=true)`; con debug anche i testi risolti (`title`, `body`, `button`). Comando manuale: `Dialog di benvenuto inviato manualmente a <player>`.

### 3.3 Trigger e timing

- Schedulare l'apertura dopo `welcome.delayTicks` tick dal join (default 20) sul thread server: in Fase 4 l'apertura avviene in `JoinPipeline` (ultimo passo dopo gruppo e prefisso, già dentro il task ritardato di `JoinScheduler`).
- `welcome.firstJoinOnly = true`: inviare solo se il flag `serverwelcome:welcomed` (in `PlayerPersisted`) non è `true`; poi salvarlo. Con `false` inviare a ogni join. Il flag viene marcato quando il dialog è stato consegnato (apertura riuscita o fallback chat); se l'apertura fallisce senza fallback il flag non viene marcato (così il prossimo join riprova).
- `/utils welcome <player>` (`WelcomeDialog.sendManual`): invia manualmente il dialog ignorando `welcome.enabled` e `welcome.firstJoinOnly`, e marca `serverwelcome:welcomed`.
- Dialog non blocca il gioco (`pause=false`, `afterAction=CLOSE`).
- Testi: usare `Component.literal` o parsing legacy `§`/`&`; MiniMessage non è nativo di NeoForge, richiede la libreria Adventure (vedi §4.6).

### 3.4 Fallback

- Client 1.21.11 vanilla supporta i dialog: il caso normale è coperto.
- Se `openDialog` lancia un'eccezione (client incompatibile/versione strana) e `welcome.fallbackToChat = true`, loggare l'errore e inviare il testo in chat con `player.sendSystemMessage(...)`.
- Implementazione Fase 4 (`WelcomeDialog.open`): `try { build + player.openDialog(...) } catch (RuntimeException e) { LOGGER.error(..., e); if (fallbackToChat) sendChatFallback(...) }`. Il fallback invia titolo, corpo e `[pulsante]` in chat (stessi testi/colori del dialog) e restituisce `true` (consegna riuscita).

---

## 4. Prefisso davanti al nome

### 4.1 Dove deve comparire

- **Tab list** (lista player)
- **Nametag** sopra la testa
- **Chat** (dove il formato chat lo consente)

### 4.2 Modalità `scoreboard` (predefinita, compatibile con plugin)

Usa un `PlayerTeam` dello scoreboard del server (`ServerScoreboard`, che trasmette i pacchetti ai client):

```java
ServerScoreboard board = server.getScoreboard();
String teamName = "sw_" + player.getUUID();
PlayerTeam team = board.getPlayerTeam(teamName);
if (team == null) team = board.addPlayerTeam(teamName);
team.setPlayerPrefix(prefixComponent);                       // PlayerTeam#setPlayerPrefix(Component)
if (board.getPlayersTeam(player.getScoreboardName()) != team) {
    board.addPlayerToTeam(player.getScoreboardName(), team); // rimuove automaticamente da un eventuale team precedente
}
player.refreshDisplayName();   // azzera eventuali cache della modalità events
player.refreshTabListName();
```

- Implementazione Fase 3 (`PrefixManager.applyScoreboard`): `MinecraftServer.getScoreboard()` restituisce `ServerScoreboard`; `PlayerTeam#setPlayerPrefix(Component)` (non `setPrefix`; nessun limite di 16 caratteri nelle versioni moderne; il nome team `sw_<uuid>` di 39 caratteri è accettato). `getPlayerTeam(teamName)` va controllato prima di `addPlayerTeam` (che altrimenti logga un warning "existing team").
- In vanilla il prefisso del team compare in tab list, nametag e chat (`Player.getDisplayName()` applica `PlayerTeam.formatNameForTeam`).
- `refreshDisplayName()` e `refreshTabListName()` dopo il cambio team evitano doppi prefissi quando si passa da `events` a `scoreboard` (le cache `displayname`/`tabListDisplayName` vengono ricalcolate con i listener `events` che ora non agiscono).
- **Vantaggi**: funziona senza mod client ed è lo stesso canale usato/letto da molti plugin tab list e chat.
- **Limiti**:
  - un solo team per player: conflitti con plugin che creano i propri team (es. TAB); il team della mod va riconosciuto dal prefisso `sw_` e rimosso al leave se posseduto;
  - non permette di scegliere separatamente tab list / nametag / chat: in questa modalità il prefisso appare ovunque il team sia mostrato;
  - se EssentialsX Chat o un altro plugin riscrive il formato chat, il prefisso del team può non comparire in chat (o comparire due volte se si somma un secondo prefisso): scegliere una sola fonte.

Cleanup al logout (`PlayerLoggedOutEvent` → `PrefixManager.onPlayerLoggedOut`): rimuovere il player dal team; se il team è `sw_<uuid>` e vuoto, rimuoverlo dallo scoreboard (`removePlayerFromTeam` + `removePlayerTeam`). Lo stesso cleanup viene fatto quando si passa alla modalità `events` o si disabilita il prefisso.

Log di verifica: il prefisso del team compare anche in `Player.getDisplayName()` lato server (es. risposta di `/data get entity <player> ...` → `[VIP] Dev has ...`), mentre `/data get entity <player> NeoForgeData` conferma i dati persistiti.

### 4.3 Modalità `events` (NeoForge, controllo granulare)

| Canale | Evento / metodo | Note |
|---|---|---|
| Tab list | `PlayerEvent.TabListNameFormat` → `setDisplayName(Component)` | poi `ServerPlayer.refreshTabListName()` per aggiornare; copre solo la tab list |
| Nome mittente in chat e messaggi server (join, morti, comandi) | `PlayerEvent.NameFormat` → `setDisplayname(Component)` (nota: `n` minuscola in `setDisplayname`) | poi `player.refreshDisplayName()`; agisce sul `getDisplayName()` lato server. `ChatType.bind(ChatType.CHAT, player)` (eseguito dal server in `ServerGamePacketListenerImpl.broadcastChatMessage`) usa proprio `player.getDisplayName()` come nome mittente → il prefisso compare davanti al nome (`<[Novizio] Steve> ciao`) |
| Corpo del messaggio di chat (opzionale, **non** il nome) | `ServerChatEvent` → `setMessage(prefix.append(event.getMessage()))` | server-only, cancellabile; `event.getMessage()` è il contenuto decorato del messaggio (`PlayerChatMessage.decoratedContent()`), **senza** il nome del mittente: il prefisso finisce davanti al testo (`<Steve> [Novizio] ciao`), non davanti al nome |

- `TabListNameFormat` e `NameFormat` non sono cancellabili, sono sul game bus.
- **Il nametag sopra la testa non è coperto dalla modalità `events`**: è renderizzato dal client con `EntityRenderer.getNameTag` → `entity.getDisplayName()` → `Player.getDisplayName()` lato client, che applica il prefisso del team dello scoreboard (sincronizzato dal server). `NameFormat` agisce sul display name lato server (usato per chat, join, morti) ma non modifica il nametag renderizzato dal client: con soli eventi server-side il nametag non si può modificare. Per il nametag serve `mode = "scoreboard"` (oppure un plugin/pacchetto dedicato).
- **`ServerChatEvent` non mette il prefisso davanti al nome**: per il prefisso sul nome in chat serve `NameFormat` (oppure la modalità `scoreboard`). `applyToChat` è utile solo se si vuole decorare il corpo del messaggio; non va abilitato insieme a `applyToDisplayName`, perché la riga di chat mostrerebbe il prefisso due volte (davanti al nome e davanti al testo: `<[Novizio] Steve> [Novizio] ciao`).
- Anche in `scoreboard` non usare `NameFormat`/`ServerChatEvent` insieme al prefisso del team sullo stesso canale: il team aggiunge già il prefisso attorno al display name e la riga di chat lo mostrerebbe due volte.

Implementazione Fase 3 (`PrefixManager`):

- Listener sul game bus: `onTabListNameFormat`, `onNameFormat`, `onServerChat`; agiscono solo con `prefix.enabled=true` e `prefix.mode="events"` e secondo i flag `applyToTabList`, `applyToDisplayName`, `applyToChat`.
- `TabListNameFormat.getDisplayName()` parte da `null` (default vanilla): il listener usa come base `Component.literal(username)` (o il displayName impostato da un altro listener) e imposta `setDisplayName(prefix + base)`.
- `NameFormat`: l'evento parte con `displayname = username` (`player.getName()`); il listener imposta `setDisplayname(prefix + base)`. `Player.getDisplayName()` cachea il risultato in `displayname`; `player.refreshDisplayName()` lo ricalcola. `NameFormat` agisce sul display name lato server (chat, join, morti, comandi) ma non sul nametag.
- `ServerChatEvent`: `event.getMessage()` è un `Component` (corpo decorato senza nome mittente); il listener fa `event.setMessage(buildPrefix(player).append(event.getMessage()))` → `<Steve> [Novizio] ciao`. Non va attivato insieme a `applyToDisplayName` (avviso in validazione e in `ConfigManager`).
- `player.refreshTabListName()` ricalcola `getTabListDisplayName()` con l'evento e trasmette `ClientboundPlayerInfoUpdatePacket` se cambiato; `player.refreshDisplayName()` ricalcola il nome lato server.
- Cambio modalità/disable via reload: `PrefixManager.refresh(player)` pulisce il team `sw_<uuid>` e ricalcola le cache; `prefix.enabled=false` rimuove team e prefissi.
- Hot reload di `serverwelcome-common.toml` (`ModConfigEvent.Reloading` sul thread `FileWatcher-1-thread-1`): `ConfigManager.onConfigReloading` chiama `PrefixManager.refreshAllScheduled()`, che esegue `refreshAll(server)` sul thread server con `server.execute(...)` (o direttamente se già sul thread server). Verificato: log `[Server thread] ... Prefisso riapplicato ai player online: N`.

### 4.4 Compatibilità Vault / EssentialsX Chat

- **Vault** e **EssentialsX Chat** sono plugin Bukkit: una mod NeoForge **non può** registrarsi direttamente come provider Vault `Chat`/`Permission`. Serve un piccolo plugin Bukkit di supporto (estensione opzionale, fuori MVP) che parli con la mod (es. file di stato/JSON o comando) e registri il servizio tramite `ServicesManager`.
- **EssentialsX Chat** gestisce il formato chat per conto suo. Se è installato:
  - consigliato: lasciare a EssentialsX la chat, usare la mod solo per tab list/nametag (`mode = "scoreboard"` e niente prefisso chat aggiuntivo), oppure disabilitare il formato chat di EssentialsX se si vuole il prefisso della mod;
  - non sommare prefisso mod + prefisso EssentialsX.
- Il prefisso scoreboard resta comunque visibile in tab list/nametag anche con EssentialsX installato.

### 4.5 Formato, placeholder e override

- `prefix.format` con placeholder:
  - `{player}` → username
  - `{rank}` → `displayName` del gruppo interno (fallback: id gruppo; se il player non ha gruppo o `perms.enabled=false`, usa `displayName` di `perms.defaultGroup`)
- Override per singolo player: `/utils prefix set <player> <testo...>` salva `serverwelcome:prefix` (dentro `PlayerPersisted`); `/utils prefix clear <player>` torna al formato.
- Implementazione Fase 3 (`PrefixManager`, `TextParser`):
  - `effectiveTemplate(player)`: se `prefix.customOverridesEnabled=true` e il player ha un override non vuoto → usa l'override; altrimenti `prefix.format`. Con `customOverridesEnabled=false` l'override salvato viene ignorato dal refresh e `prefix set` viene rifiutato.
  - `resolveRank(player)`: se `perms.enabled=true` e il player ha un gruppo definito → `displayName` del gruppo; altrimenti `displayName` di `perms.defaultGroup` (fallback: id del default, `?` se vuoto).
  - `TextParser.applyPlaceholders(template, player, rank)`: sostituzione in un solo passaggio di `{player}` e `{rank}`, applicata anche al testo dell'override (es. override `&d[{rank}] &7{player} &f` → `§d[VIP] §7Dev §f`). I valori inseriti non vengono reinterpretati.
  - `buildPrefixText(player)` = template con placeholder risolti; `buildPrefix(player)` = `TextParser.parseLegacy(...)` → `Component` pronto per team/eventi.
  - Refresh del canale attivo: `PrefixManager.refresh(player)` (usato da `group set`, `prefix set/clear`, hot reload, reload); `/utils reload` chiama `PrefixManager.refreshAll(server)`; al logout `onPlayerLoggedOut` rimuove il team.
- Esempio: `format = "§6[{rank}] §f"` → `[Novizio] Steve` / `[VIP] Alex`.

### 4.6 Colori e formattazione

- NeoForge non include MiniMessage nativamente: usare i codici legacy (helper `TextParser.parseLegacy`) oppure `Component`/`ChatFormatting`, oppure aggiungere la dipendenza Adventure MiniMessage.
- Implementazione Fase 3 (`prefix/TextParser`): codici legacy con prefisso `§` oppure `&` (colori `0-9`/`a-f`, stili `k-o`, reset `r`; maiuscole accettate). Un codice non valido (es. `&` seguito da una lettera normale) resta testo letterale. Il supporto a `&` serve perché la chat vanilla non accetta `§` come carattere digitabile: in chat si usa `&6[Capo] &f`, nei file di configurazione funziona anche `§`. Ogni segmento diventa un figlio di `Component` con lo `Style` accumulato (`Style.applyLegacyFormat`).
- Il logger di gioco/FML rimuove i codici `§` dai messaggi: per i log la mod usa `TextParser.toLogText` (`§` → `&`) così il prefisso applicato è leggibile (`testo='&6[VIP] &f'`).

---

## 5. Gruppi e permessi dei nuovi player (senza LuckPerms)

### 5.1 Cosa fa la mod

- Al primo join assegna il gruppo principale `perms.defaultGroup` (`member`, deve essere `type = "primary"`), salva `serverwelcome:group` e marca `serverwelcome:initialized = true`.
- Dalla 0.13.0 ogni player può avere, oltre al gruppo principale, più **gruppi aggiuntivi** (`type = "secondary"`) salvati in `serverwelcome:addon_groups` (vedi §17): i permessi effettivi sono l'unione di principale + aggiuntivi e il prefisso mostra l'etichetta del principale seguita da quelle degli aggiuntivi.
- I permessi dei gruppi sono definiti in `config/serverwelcome-groups.toml` (`[[perms.groups]]`, campi `type` e `permissions`).
- La mod li usa per i propri controlli: comando admin, bypass delle restrizioni, warp, ecc.
- `firstJoinOnly = true`: assegna il default **solo** se `serverwelcome:initialized` non è `true` (vero primo ingresso). Un player già inizializzato non viene mai toccato, nemmeno se il suo gruppo fosse stato cambiato con `/utils group set`.
- `firstJoinOnly = false` ("ensure group"): a ogni join, se `serverwelcome:group` manca, assegna `perms.defaultGroup`; se esiste, lo lascia invariato.
- In entrambi i casi l'assegnazione è idempotente e non sovrascrive mai un gruppo esistente. Se al primo join `serverwelcome:group` esiste già (es. impostato da un admin), il gruppo resta quello e `serverwelcome:initialized` viene comunque marcato `true`.

### 5.2 Integrazione NeoForge PermissionAPI

Implementazione (Fase 2, package `com.serverwelcome.perms`):

- `PermissionNodes`: nodi `serverwelcome.admin` e `serverwelcome.bypass.interaction` (`PermissionNode<Boolean>`, `PermissionTypes.BOOLEAN`), registrati in `PermissionGatherEvent.Nodes` sul game bus (`NeoForge.EVENT_BUS`). Il costruttore `new PermissionNode<>(modId, path, ...)` antepone `serverwelcome.`. Il resolver di default (usato quando nessun handler esterno risponde, ad es. NeoForge senza ArcLight) restituisce `gruppo interno || OP level 2` e **non** chiama `PermissionAPI` (evita ricorsione).
- In 1.21.11 il vecchio `player.hasPermissions(2)` non esiste più: il controllo OP level 2 è `player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)` (`PermissionLevel.GAMEMASTERS` = 2).
- `InternalGroups`: lookup del gruppo principale salvato in `player.getPersistentData()` (`serverwelcome:group`) e dei gruppi aggiuntivi (`serverwelcome:addon_groups`) contro i gruppi caricati da `ConfigManager.groups()`, e dei permessi effettivi (unione principale + aggiuntivi).
- `PermissionManager.hasPermission(player, node)` con fallback nell'ordine **gruppi interni (principale + aggiuntivi) → OP level 2 → `PermissionAPI`**:

```java
if (InternalGroups.has(player, node.getNodeName())) return true;          // gruppi interni (principale + aggiuntivi)
if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) return true; // OP level 2
return Boolean.TRUE.equals(PermissionAPI.getPermission(player, node));    // PermissionAPI (verifica handler attivo + catch)
```

- Con ArcLight e `forward-permission = true` la query a `PermissionAPI` può essere inoltrata a Bukkit: senza plugin permessi il risultato può essere `false`. Per questo gruppo interno e OP vengono controllati prima della `PermissionAPI`. La query viene saltata se `PermissionAPI.getActivePermissionHandler() == null` e protetta da `try/catch` (`UnregisteredPermissionException` o handler esterni che falliscono) con warning in log e risultato `false`.
- Nodi: `serverwelcome.admin` (comandi admin), `serverwelcome.bypass.interaction` (bypass restrizioni, usato dalla Fase 5). Il fallback OP level 2 vale per entrambi.
- Per i comandi: `canAdmin(CommandSourceStack)` accetta il permesso del command source (console = tutti, command block = OP level 2, `execute as` da console) oppure, per un player, `PermissionManager.canAdmin(player)`. In questo modo `requires(...)` filtra il comando anche dal command tree inviato al client.

### 5.3 Limite sui plugin esterni

- Il gruppo interno è visibile solo alla mod. **Altri plugin Bukkit non lo vedono.**
- Per applicare i permessi del gruppo anche ai plugin serve una di queste strade:
  1. **Plugin Bukkit bridge opzionale** (`serverwelcome-bridge`), che legge il gruppo/permessi (es. file JSON scritto dalla mod) e crea un `PermissionAttachment` sul `Player` Bukkit:
     ```java
     PermissionAttachment att = bukkitPlayer.addAttachment(pluginInstance);
     for (String perm : groupPermissions) att.setPermission(perm, true);
     ```
     Richiede un vero `Plugin` Bukkit: non può essere fatto direttamente dalla mod NeoForge.
  2. Un plugin permessi esterno compatibile con ArcLight: in quel caso la mod può delegare o affiancarsi.
- Questa è un'estensione opzionale (fuori MVP), da pianificare solo se i permessi devono valere per altri plugin.

### 5.4 Vault / provider permessi

- Come per Vault Chat, un provider Vault `Permission` richiede un plugin Bukkit: va nel bridge opzionale, non nella mod.
- Senza bridge e senza plugin permessi, l'MVP copre: gruppo interno, prefisso `{rank}`, comandi admin e bypass restrizioni.

### 5.5 Sicurezza

- Non fidarsi del client.
- Validare il gruppo contro la lista caricata da `serverwelcome-groups.toml` (`[[perms.groups]]`): gruppo sconosciuto → rifiutare/loggare.
- Rate-limit sui comandi admin.
- Loggare assegnazioni e cambi gruppo.

---

## 6. Restrizioni interazione (survival)

### 6.1 Cosa vietare

- **Blocchi**: barili (`minecraft:barrel`), letti (tutti i 16 letti colorati).
- **Entità**: item frame (`minecraft:item_frame`), glow item frame (`minecraft:glow_item_frame`).
- Lista configurabile.

**Errore corretto dalla bozza**: in 1.21.11 **non esiste** `minecraft:bed`. I letti sono `white_bed`, `orange_bed`, …, `black_bed` e hanno il block tag `#minecraft:beds`. Usare il tag (consigliato) o la wildcard `*_bed`.
Gli item frame non sono blocchi ma entità: `blockedEntities`, non `blockedBlocks`.

### 6.2 Eventi veri (NeoForge 21.11.x)

| Caso | Evento | Classe |
|---|---|---|
| Right-click su blocco | `PlayerInteractEvent.RightClickBlock` | `net.neoforged.neoforge.event.entity.player` |
| Right-click su entità (generico) | `PlayerInteractEvent.EntityInteract` | idem |
| Right-click su entità (specifico, parte prima) | `PlayerInteractEvent.EntityInteractSpecific` | idem |
| Attacco a entità (opzionale) | `AttackEntityEvent` | idem, cancellabile |
| Rottura blocco (opzionale) | `BlockEvent.BreakEvent` | `net.neoforged.neoforge.event.level` |

- Gli eventi `PlayerInteractEvent` sono sul game bus e vengono sparati **su entrambi i lati**: controllare `event.getLevel().isClientSide()` e uscire lato client.
- `EntityInteract` ed `EntityInteractSpecific` coprono fasi diverse dello stesso right-click: `EntityInteract` può non scattare se `EntityInteractSpecific` ha già gestito l'interazione, quindi per gli item frame vanno intercettati **entrambi**.
- `BlockEvent.BreakEvent` è già server-only.
- Gli eventi scattano per ogni mano: inviare il messaggio solo con `event.getHand() == InteractionHand.MAIN_HAND` per evitare doppioni.

### 6.3 Logica consigliata

```java
// RightClickBlock (estratto)
if (event.getLevel().isClientSide()) return;
if (!(event.getEntity() instanceof ServerPlayer player)) return;
if (!InteractionRules.isAffectedGameMode(player)) return;   // survival; opz. adventure
if (InteractionRules.canBypass(player)) return;             // serverwelcome.bypass.interaction
BlockState state = event.getLevel().getBlockState(event.getPos());
if (!InteractionRules.isBlockedBlock(state)) return;

event.setCanceled(true);
event.setCancellationResult(InteractionResult.FAIL);        // ferma la pipeline
if (event.getHand() == InteractionHand.MAIN_HAND) {
    InteractionRules.notifyBlocked(player);
}
```

- `InteractionResult.FAIL` (record `InteractionResult.Fail`) è il risultato definitivo di fallimento: segnala al chiamante che l'interazione è fallita e ferma la pipeline (la mano secondaria non viene processata).
- Alternativa più permissiva: non cancellare, ma `event.setUseBlock(TriState.FALSE)` per negare solo l'uso del blocco lasciando passare l'uso dell'item (es. piazzare un blocco contro il barile). Da scegliere in base al comportamento voluto; per "non interagire affatto" usare cancel + `FAIL`.
- Per le entità: stessa logica su `EntityInteract` e `EntityInteractSpecific`; il target è `event.getTarget()`, il tipo si ottiene da `BuiltInRegistries.ENTITY_TYPE.getKey(target.getType())`.
- Per i blocchi: match su `BuiltInRegistries.BLOCK.getKey(state.getBlock())`, su `state.is(BlockTags.BEDS)` e/o wildcard sul path.
- Messaggio: `player.displayClientMessage(Component, true)` per action bar, `false`/`sendSystemMessage` per chat, secondo `interaction.actionBar`.
- **Predizione client**: la mod è solo server; il client può predire per un attimo l'apertura del barile o la rotazione del frame prima della correzione del server. Lo stato server resta bloccato; verificare in test l'assenza di desync persistenti (in particolare letto/item frame).

Implementazione Fase 5 (`interaction/InteractionManager`, `interaction/InteractionRules`):

- **Eventi** (game bus, `ServerWelcomeMod`): `onRightClickBlock`, `onEntityInteract`, `onEntityInteractSpecific`, `onBlockBreak`, `onAttackEntity`. Controllo lato server: per `PlayerInteractEvent` `event.getLevel().isClientSide()` esce; per le entità `event.getEntity() instanceof ServerPlayer`.
- **Ordine dei controlli**: `interaction.enabled` → modalità di gioco (`InteractionRules.isAffectedGameMode`) → match del target (`matchesBlock`/`matchesEntity`) → bypass (`PermissionManager.canBypassInteraction`, solo se il target è bloccato: evita query `PermissionAPI` sulle interazioni normali) → cancel + `InteractionResult.FAIL` + messaggio (solo `InteractionHand.MAIN_HAND` per i right-click).
- **Modalità di gioco** (`isAffectedGameMode`): `survivalOnly=true` (default) → bloccati SURVIVAL e, solo se `blockAdventure=true`, ADVENTURE; CREATIVE/SPECTATOR esclusi. Con `survivalOnly=false` → tutte le modalità.
- **Match blocchi** (`InteractionRules.matchesBlock`): ID esatto (`minecraft:barrel`, namespace `minecraft` implicito), tag (`#minecraft:beds` → `TagKey.create(Registries.BLOCK, id)` + `state.is(tagKey)`), wildcard `*` (`*_bed` sul path, `minecraft:*_bed` sull'ID completo). Match entità (`matchesEntity`): ID esatto + wildcard.
- **Normalizzazione/validazione** (`normalizeBlockPattern`/`normalizeEntityPattern`): minuscolo, `Identifier.tryParse` (default `minecraft:`), tag solo per i blocchi, wildcard con sintassi `[a-z0-9/._*:-]+`. Le voci non valide in config vengono ignorate con avviso in `ServerWelcomeConfig.validate`.
- **Entità**: `EntityInteract` ed `EntityInteractSpecific` sono entrambi gestiti; sul server ne scatta uno solo per click: `EntityInteractSpecific` quando il pacchetto `ServerboundInteractPacket` contiene la posizione locale (es. item frame), altrimenti `EntityInteract` via `Player.interactOn` → `CommonHooks.onInteractEntity`. Con `FAIL` la pipeline si ferma (nessuna rotazione/asportazione item nel frame).
- **Opzioni** (`onBlockBreak`, `onAttackEntity`): attive solo con `preventBreakingBlockedBlocks`/`preventAttackingBlockedEntities`; cancellano l'evento e notificano con lo stesso messaggio (senza filtro mano, l'evento è unico). `BlockEvent.BreakEvent` è server-only; `AttackEntityEvent` filtrato con `instanceof ServerPlayer`.
- **Messaggio**: `TextParser.parseLegacy(interaction.message)` oppure `messageEnglish` se il client del player è in inglese (colori `§`/`&`); `actionBar=true` → `player.displayClientMessage(component, true)`, altrimenti `player.sendSystemMessage(component)`; messaggio vuoto → nessun invio. Debug log `Interazione bloccata: <player> -> blocco|entità <id> (hand=...)`, `Notifica blocco a <player>: lang=..., actionBar=..., messaggio='...'` e `Interazione consentita (bypass ...)`.
- **Vincolo 1.21.11**: non esiste `minecraft:bed`; i letti sono coperti da `#minecraft:beds` (o `*_bed`).

### 6.4 Opzioni extra (default false)

- `preventBreakingBlockedBlocks = true` → `BlockEvent.BreakEvent`: impedisce di rompere barili/letti (anche con tool). Utile se "non interagire" deve includere il non distruggere.
- `preventAttackingBlockedEntities = true` → `AttackEntityEvent`: impedisce di colpire/rompere item frame e glow item frame.
- Questi eventi non sono necessari per il solo right-click; attivarli solo se richiesto.
- Implementazione Fase 5: entrambi gli eventi sono registrati; i listener escono subito se l'evento non è attivo/abilitato o se il player non è interessato (modalità/bypass). Quando bloccano: `setCanceled(true)` + `notifyBlocked(player)` (stesso messaggio `interaction.message`).

### 6.5 Compatibilità

- Solo interazione player: hopper, comparatori, redstone e villager non sono toccati.
- Creative/spectator non bloccati (`survivalOnly = true`; `blockAdventure` opzionale).
- Se un altro plugin Bukkit cancella gli stessi eventi, l'ordine non cambia il risultato (bloccato).
- I letti restano utilizzabili dai villager e dalle meccaniche del mondo: la restrizione è solo sul right-click del player.

---

## 7. Comandi (`/utils`, alias `/serverutils` e `/serverwelcome`)

Comando principale **`/utils`** (dalla 0.9.0; alias `/serverutils` e `/serverwelcome`, stesso albero). `/utils help` e `/utils info` sono pubblici; tutti gli altri sottocomandi richiedono `serverwelcome.admin` (gruppo interno, PermissionNode o OP level 2) sul rispettivo nodo (`requires(canAdmin)`).

| Comando | Effetto |
|---|---|
| `/utils help` | (pubblico) Elenco comandi pubblici dei moduli attivi; se il command source è admin, anche la sezione admin (filtrata per moduli attivi) e gli alias (Fase 12, adattato ai moduli in 0.10.0) |
| `/utils info` | (pubblico) Nome/versione mod (da `ModList.getModContainerById(...).getModInfo().getVersion()`), versione NeoForge, stato caricamento (mod/config/kit), stato funzioni effettivo, stato moduli, comandi principali (Fase 12, esteso in 0.10.0) |
| `/utils reload` | Ricarica la config (gruppi, `serverwelcome-modules.toml` e `serverwelcome-warps.toml`), riapplica il prefisso ai player online e reinvia l'albero comandi |
| `/utils module list\|enable\|disable <modulo>` | Elenca/attiva/disattiva i moduli (sempre disponibile per gli admin); gerarchia, dipendenze, persistenza, effetti immediati (0.10.0, aggiornato 0.11.0, §14) |
| `/utils warp list` / `/utils warp setprice <warp> <prezzo>` | (admin, modulo `warps`) Elenco warp configurati / imposta il prezzo di utilizzo, salvato in `serverwelcome-warps.toml` (0.11.0, §15) |
| `/utils welcome <player>` | Invia il dialog manualmente |
| `/utils prefix set <player> <testo...>` | Imposta override prefisso (e aggiorna il player se online) |
| `/utils prefix clear <player>` | Rimuove override (e aggiorna il player se online) |
| `/utils group set <player> <group>` | Cambia gruppo interno (validato contro config) e aggiorna il prefisso del player |
| `/utils group get <player>` | Mostra gruppo e permessi |
| `/utils group displayname <group> <nome...>` | Cambia il nome visualizzato del gruppo (`displayName`, cioè la parola di `{rank}` nel prefisso standard) scrivendolo in `serverwelcome-groups.toml`, ricarica i gruppi e riapplica il prefisso ai player online (Fase 4) |
| `/utils interaction list` | Mostra flag e liste correnti di blocchi/entità bloccati (Fase 5) |
| `/utils interaction block add <id\|#tag\|wildcard>` | Aggiunge un blocco/tag/wildcard a `interaction.blockedBlocks` (validato contro i registri), salva `serverwelcome-common.toml` e applica subito (Fase 5) |
| `/utils interaction block remove <id\|#tag\|wildcard>` | Rimuove una voce da `interaction.blockedBlocks` (confronto normalizzato) e salva (Fase 5) |
| `/utils interaction entity add <id\|wildcard>` | Aggiunge un'entità a `interaction.blockedEntities` (validata contro i registri) e salva (Fase 5) |
| `/utils interaction entity remove <id\|wildcard>` | Rimuove un'entità da `interaction.blockedEntities` e salva (Fase 5) |

Implementazione con `RegisterCommandsEvent` e Brigadier; permission check tramite `InteractionRules.canBypass`-style helper. Validare sempre i nomi player (offline) e i gruppi.

Note 1.21.11: `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` è il `PermissionCheck` standard lato Brigadier; nel codice si può usare `source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)` (in 1.21.11 `CommandSourceStack.hasPermission(int)` non esiste più).

**Sicurezza dei comandi (Fase 6, aggiornata 0.9.0 e 0.10.0)**: fino alla 0.8.0 il `requires(canAdmin)` era sul nodo radice `serverwelcome` e copriva tutti i sottocomandi. Dalla 0.9.0 l'albero è costruito da `buildRoot(literal)` e registrato per `utils`, `serverutils` e `serverwelcome`: `help` e `info` sono pubblici (senza `requires`), mentre **ogni** sottocomando amministrativo (`reload`, `welcome`, `prefix`, `group`, `interaction`, `economy`, `kit`) ha il proprio `requires(ServerWelcomeCommands::canAdmin)` (anche il nodo `KitCommands.adminNode()`). Dalla 0.10.0 ogni sottocomando di una funzione modulare richiede anche il modulo attivo (`adminGate(ModuleId)` = `canAdmin && isEnabled(module)` in un'unica lambda, perché `requires(...)` di Brigadier 1.3.10 sostituisce la condizione precedente e non la combina); i comandi pubblici `/balance` (`moduleGate(ECONOMY)`) e `/serverkits` (`moduleGate(KITS)`) sono gated sul modulo; `reload`, `module`, `help`, `info` restano sempre disponibili. Non esistono altri percorsi in gioco per modificare configurazione, moduli, gruppi, prefissi, restrizioni, economia o kit. `canAdmin(CommandSourceStack)` accetta il permesso del command source (console = tutti, command block = OP level 2) oppure, per un player, `PermissionManager.canAdmin(player)` (gruppo `serverwelcome.admin` → OP level 2 → `PermissionAPI`); i permessi via gruppo interno non dipendono dal modulo `perms`, così un admin senza OP non resta bloccato. Con un player deoppato e senza `serverwelcome.admin` i sottocomandi admin vengono esclusi dal command tree inviato al client e rifiutati lato server in fase di parse (verificato in Fase 6, 0.9.0 e 0.10.0: `help`/`info` restano visibili e funzionanti, i sottocomandi admin no). I gruppi predefiniti `member` e `vip` non hanno `serverwelcome.admin`; `vip` ha solo il bypass delle restrizioni.

Stato Fase 6 (`ServerWelcomeCommands`): tutti i sottocomandi sono funzionanti (`help`, `info`, `reload`, `module ...`, `welcome`, `group get/set/displayname`, `prefix set/clear`, `interaction list/block/entity add|remove`, `economy ...`, `kit ...` via `KitCommands.adminNode()`).

- `interaction block|entity add|remove <valore>` (argomento `greedyString`, perché Brigadier `word()`/`string()` non accettano `:` senza virgolette): normalizza il valore (`InteractionRules.normalize*`), per gli ID/tag non wildcard verifica l'esistenza nei registri (`blockPatternExists`/`entityPatternExists`: `BuiltInRegistries.BLOCK.containsKey`, `getTags().anyMatch(tag.key().location().equals(id))`, `ENTITY_TYPE.containsKey`), rifiuta duplicati normalizzati e valori non validi; modifica la lista con `ConfigValue.set(new ArrayList<>(...))` e chiama `ServerWelcomeConfig.SPEC.save()` (scrive il file via FML preservando i commenti e invia `ModConfigEvent.Reloading`; il watcher FML può emettere un secondo reload, innocuo). `remove` confronta le voci in forma normalizzata (es. `chest` rimuove `minecraft:chest`).
- `interaction list` mostra `enabled`, `survivalOnly`, `blockAdventure`, `preventBreakingBlockedBlocks`, `preventAttackingBlockedEntities`, le due liste e il messaggio (con `§` reso come `&` per leggibilità).

- `welcome <player>` chiama `WelcomeDialog.sendManual(target)` (vedi §3.3); risponde con esito positivo o errore se l'invio fallisce senza fallback.
- `group displayname <group> <nome...>` (greedy, trim, max 64 caratteri) chiama `ConfigManager.setGroupDisplayName`: `GroupsConfig.updateDisplayNameInFile` aggiorna il file TOML preservando commenti/formato (tabella `[[perms.groups]]`, sostituisce la riga `displayName` o la inserisce dopo `id`), poi il file viene riletto e validato; se non valido viene ripristinato il backup e restano i gruppi precedenti. In caso di successo `PrefixManager.refreshAll(server)` riapplica il prefisso a tutti i player online. Accetta codici colore legacy (`&`/`§`) nel nome: vengono interpretati dal parser del prefisso quando `{rank}` è nel template.

- `group set` valida il gruppo contro `serverwelcome-groups.toml` (gruppo sconosciuto → errore con elenco gruppi disponibili), aggiorna `serverwelcome:group` e marca `serverwelcome:initialized = true`, poi chiama `PrefixManager.refresh(target)` così `{rank}` cambia subito.
- `prefix set <player> <testo...>` (argomento greedy) rifiuta se `prefix.customOverridesEnabled=false` o testo vuoto; salva l'override in `serverwelcome:prefix`, aggiorna il prefisso del player e mostra l'anteprima renderizzata con il testo sorgente tra parentesi.
- `prefix clear <player>` rimuove l'override (se presente), riapplica il formato predefinito e lo mostra.
- `reload` rilegge i gruppi e chiama `PrefixManager.refreshAll(server)` per riapplicare il prefisso a tutti i player online.
- Il controllo admin usa il helper gruppo interno `serverwelcome.admin` → OP level 2 → `PermissionAPI` (console/command block restano consentiti dal permesso del command source).

---

## 8. Persistenza e logging

- Dati per player in `player.getPersistentData()`, **dentro il sotto-compound `PlayerPersisted`** (`Player.PERSISTED_NBT_TAG`): in 1.21.11 `ServerPlayer.restoreFrom` (respawn dopo morte, uscita dall'End) copia al nuovo player solo questo sotto-compound, non le chiavi alla radice. Chiavi (namespace `serverwelcome`):
  - `serverwelcome:initialized` (boolean) — prima inizializzazione eseguita (gruppo di default valutato); usato da `perms.firstJoinOnly`
  - `serverwelcome:group` (string) — id del gruppo interno corrente
  - `serverwelcome:prefix` (string, override) — prefisso personalizzato del player (Fase 3: `/utils prefix set|clear`, letto da `PrefixManager.storedOverride`)
  - `serverwelcome:welcomed` (boolean) — dialog di benvenuto già inviato; usato da `welcome.firstJoinOnly` (Fase 4: letto/scritto da `WelcomeDialog.isWelcomed`/`markWelcomed`)
- Implementazione Fase 2: `PermissionManager.applyOnJoin(player)` (chiamato da `JoinPipeline` se `perms.enabled`) e `PermissionManager.setGroup` leggono/scrivono il sotto-compound tramite `InternalGroups.persistedData`/`persistedDataOrCreate`, con `getString`/`getBooleanOr`/`putString`/`putBoolean` (in 1.21.11 i getter restituiscono `Optional`). Il tutto finisce in `NeoForgeData.PlayerPersisted` nel file playerdata (`world/playerdata/<uuid>.dat`), verificato con `/data get entity <player> NeoForgeData` e ispezionando il `.dat`.
- I dati sono salvati nel player data vanilla; sopravvivono a restart, morti e respawn (verificato in Fase 2 con restart del server, rejoin e morte+respawn).
- Logging (`ServerWelcome` logger): join, gruppo assegnato, prefisso applicato, dialog inviato, interazioni bloccate (solo `debug=true`), errori con stacktrace.
- `[integration] debug = true` → log dettagliato di ogni decisione.

### 8.1 Localizzazione dei testi ai player (Fase 6)

- **Lingua scelta in base al client**: `ServerPlayer#getLanguage()` (codice inviato dal client, es. `it_it`, `en_us`; aggiornato da `ClientInformation`/`updateOptions`). `text/Lang`: `en`, `en_*`, `en-*` → `EN`; qualsiasi altra lingua → `IT` (predefinito). Console e command block → `IT`; i log del server restano in italiano.
- **Testi configurabili**: in `[welcome]` `titleEnglish`, `bodyEnglish`, `buttonEnglish` (usati con `EN` se non vuoti, altrimenti `title`/`body`/`button`); in `[interaction]` `messageEnglish` (se non vuoto, altrimenti `message`). I placeholder `{player}`/`{server}` e i colori legacy funzionano anche nelle varianti inglesi.
- **Messaggi integrati dei comandi**: `text/Messages.tr(lang, key, args...)` con tabella IT/EN (segnaposto `%s` via `String.format`), scelti con `Lang.forSource(source)` (lingua del player che esegue il comando; console → `IT`). Anche `execute as <player> run serverwelcome ...` usa la lingua del player (il `CommandSourceStack` ha `entity` = player).
- **Nessun resource pack né chiave `Component.translatable` della mod**: il client non ha la mod, quindi i testi vengono inviati già risolti nella lingua scelta.
- **Robustezza (Fase 6)**: i listener di prefisso e interazione controllano `ServerWelcomeConfig.SPEC.isLoaded()` e catturano `RuntimeException` loggando l'errore senza rompere l'evento vanilla.

---

## 9. Compatibilità e conflitti

| Interferenza | Effetto | Mitigazione |
|---|---|---|
| Plugin tab list (TAB, ecc.) | Può sovrascrivere team/scoreboard | Testare; usare modalità `events` per tab list/messaggi (senza nametag) o disabilitare il prefisso mod |
| EssentialsX Chat | Riscrive il formato chat | Lasciare la chat a EssentialsX; mod solo tab/nametag |
| Vault | Nessun provider nativo dalla mod | Bridge plugin opzionale |
| `forward-permission` ArcLight | PermissionAPI inoltrato a Bukkit | Fallback interno + OP |
| Altri plugin interazione | Ordine eventi | Cancellazione idempotente |
| Client senza mod | Nessun problema (mod server-only) | Nessun payload non-optional registrato; testare il join (negoziazione canali NeoForge) |
| Versioni ArcLight 1.21.11 | Branch sperimentale | Pin versione, test di regressione |

---

## 10. Non-obiettivi (fuori scope MVP)

- Nessuna GUI client, asset, item/blocco/entità custom.
- Nessun supporto a versioni Minecraft diverse da 1.21.11.
- Nessuna registrazione diretta Vault (richiede bridge Bukkit, estensione futura).
- Nessun sistema di permessi gerarchico completo: solo gruppo interno + nodi esposti.

---

## 11. Economia (estensione 0.7.0, richiesta utente)

Sistema di soldi simile a EssentialsX, senza plugin esterni: `economy/EconomyManager` + sezione `[economy]` di `serverwelcome-common.toml`.

- **Saldo**: `double` in `PlayerPersisted` sotto `serverwelcome:balance` (`CompoundTag.getDoubleOr`/`putDouble`); arrotondato a 2 decimali (`normalize`), mai sotto 0; `format` = simbolo (`economy.currencySymbol`, default `$`) + `String.format(Locale.ROOT, "%.2f", ...)`. `startingBalance` (default 0) viene assegnato al primo join se il saldo non è ancora salvato (`EconomyManager.applyOnJoin`, ultimo passo di `JoinPipeline`).
- **Guadagno per tempo giocato**: `EconomyManager.onServerTick(ServerTickEvent.Post)` conta i tick; ogni `economy.playtimeRewardIntervalSeconds * 20` tick (0 = disattivata) accredita `economy.playtimeRewardAmount` a tutti i player online (`server.getPlayerList().getPlayers()`), con log INFO di riepilogo. Se `amount <= 0` o `enabled=false` il contatore viene azzerato. `resetPlaytimeTimer()` viene chiamato quando i comandi cambiano intervallo/importo.
- **Guadagno per kill**: `EconomyManager.onLivingDeath(LivingDeathEvent)` (game bus, solo server): `event.getSource().getEntity()` è l'entità **causante** (per frecce/proiettili è lo shooter), quindi copre mischia e proiettili; se è un `ServerPlayer` diverso dalla vittima:
  - vittima `ServerPlayer` → `economy.playerKillReward` (default 25.0), log INFO;
  - vittima `Mob` (qualsiasi mob, vanilla o moddato: tutti i mob dei mod estendono `Mob`) → `economy.mobKillReward` (default 2.0), log debug con nome e ID entità;
  - altre `LivingEntity` non-mob (es. armor stand) e auto-kill → nessuna ricompensa; kill senza player causante (comandi `/kill`, fuoco, cadute, mob vs mob) → nessuna ricompensa.
- **Comandi**:
  - `/balance` (alias `/bal`, `/money`, nessun permesso): saldo del player; da console senza argomenti mostra un messaggio d'aiuto; `/balance <player>` richiede `canAdmin` (stesso helper dei comandi admin).
  - `/utils economy list` — impostazioni correnti;
  - `/utils economy interval <secondi>` (0–86400), `playreward <importo>` (0–1e6), `mobreward <importo>`, `playerreward <importo>` — aggiornano `ConfigValue` e chiamano `SPEC.save()` (file aggiornato e reload come per `interaction ...`); `interval`/`playreward` azzerano il timer del tempo giocato;
  - `/utils economy give|take|set <player> <importo>` — gestione manuale del saldo (`take` rifiuta se il saldo è inferiore all'importo).
  - Tutti i comandi `/utils economy ...` sono sotto il nodo radice `requires(canAdmin)`.
- **Localizzazione**: risposte di `/balance` ed `economy ...` via `text/Messages` (IT/EN in base alla lingua di chi esegue); i log restano in italiano.
- **Notifica privata del guadagno**: `EconomyManager.notifyEarning(player, key, args)` invia con `player.sendSystemMessage(...)` (solo al destinatario, nessun broadcast) un messaggio verde nella lingua del player (`Lang.forPlayer`) quando guadagna: `economy.notify.playtime` (tempo giocato), `economy.notify.mob` (nome del mob), `economy.notify.player` (nome della vittima), `economy.notify.give` (accredito admin in `economy give`). Controllata da `economy.notifyEarnings` (default `true`); con `false` non viene inviato nulla (accredito comunque effettuato). Il debug log riporta `Notifica guadagno a <player>: <testo>`.
- **Robustezza**: guardia `SPEC.isLoaded()` e `try/catch RuntimeException` in entrambi i listener; su `economy.enabled=false` non si guadagna nulla ma il saldo resta visibile.
- **Limiti**: niente `/pay`, `/baltop` né interesse/limiti; il saldo non è visibile ai plugin Bukkit (come i gruppi, servirà il bridge opzionale); il sistema è indipendente da Vault.

---

## 12. Kit system (estensione 0.8.0, richiesta utente)

- **Classi**: `kit/KitManager` (stato, caricamento/salvataggio, creazione/modifica, riscatto/acquisto, sblocco permanente), `kit/Kit` (record: id, displayName, tipo, prezzo, lista di `ItemStack` copiati), `kit/KitType` (`FREE`, `PERMANENT`, `SINGLE`), `kit/KitShopMenu` (GUI), `config/KitsConfig` (file `config/serverwelcome-kits.toml`), `command/KitCommands` (comandi pubblici `/serverkits` e nodo admin `/utils kit ...`).
- **File kit** `config/serverwelcome-kits.toml`: `[[kits]]` con `id` (`[a-z0-9_-]{1,32}`), `displayName`, `type` (`free`/`permanent`/`single`), `price` (0 per free, >0 per paid), `items` = lista di stringhe SNBT. Serializzazione con `ItemStack.CODEC.encodeStart(RegistryOps<Tag>, stack)` (`RegistryOps.create(NbtOps.INSTANCE, server.registryAccess())`) → `Tag.toString()` (SNBT); lettura con `TagParser.parseCompoundFully(snbt)` + `ItemStack.CODEC.parse(ops, tag)`. Così componenti, incantesimi, nomi, NBT e item moddati sono preservati. `RegistryOps` richiede i registri del server: il caricamento avviene su `ServerStartedEvent` (`KitManager.initialize(server)`), non nel costruttore della mod; il file viene creato vuoto (`kits = []`) se assente; voci non valide ignorate con avviso; il file viene riscritto a ogni modifica da comando.
- **Creazione da inventario** (admin): `KitManager.collectInventory(player)` copia tutti gli slot non vuoti di `player.getInventory()` (0..`getContainerSize()-1`: inventario principale, armatura, mano secondaria); `kit create <id> [nome...]` crea un kit `free`; `kit replace <id>` sostituisce gli oggetti mantenendo nome/tipo/prezzo; `kit delete`, `kit displayname`, `kit set <id> free|permanent <prezzo>|single <prezzo>`, `kit list`, `kit give <player> <id>`. Tutti i comandi admin sono figli del nodo `/utils` protetto da `canAdmin`; `create`/`replace` richiedono che a eseguire sia un player (l'inventario viene letto da chi esegue: con `execute as <player>` funziona anche da console).
- **Comandi pubblici** (nessun permesso): `/serverkits` (o `/serverkits shop`) apre il negozio GUI; `/serverkits list` elenca i kit con tipo/prezzo/stato; `/serverkits claim <kit>` riscatta kit gratuiti o permanenti sbloccati; `/serverkits buy <kit>` esegue la stessa azione del click nel negozio. Nome `/serverkits` scelto per non confliggere con `/kit` di altri mod.
- **Tipi di acquisto**:
  - `free`: riscattabile sempre, senza costi;
  - `permanent`: primo acquisto (saldo ≥ prezzo) → `EconomyManager.addBalance(player, -price)`, sblocco salvato in `PlayerPersisted` sotto `serverwelcome:kits` (compound `kitId -> 1b`), oggetti consegnati subito; da allora `claim`, `buy` o click nel negozio consegnano il kit senza addebiti;
  - `single`: ogni acquisto addebita il prezzo e consegna il kit una volta; nessuno stato salvato (per riaverlo bisogna riacquistarlo); `claim` non è disponibile per i single.
  - Saldo insufficiente → nessun addebito, messaggio localizzato; `useKit`/`claimKit` restituiscono esito e messaggi via `Messages` (IT/EN con `Lang.forPlayer`).
- **Consegna oggetti** (`giveKitItems`): `player.getInventory().add(copy)`; se l'inventario è pieno il resto viene fatto cadere con `player.drop(stack, false)`.
- **Negozio GUI** (`KitShopMenu extends ChestMenu`): `MenuType.GENERIC_9x6` (cassa 9x6 vanilla, nessuna mod client), `SimpleContainer(54)` dedicato; griglia kit 4x7 negli slot 10–16, 19–25, 28–34, 37–43 (max 28 kit), slot 49 con lingotto d'oro e saldo, riempimento in vetro grigio. Icona = primo oggetto del kit (`copyWithCount(1)`), `DataComponents.CUSTOM_NAME` = nome kit (colori legacy, non italico), `DataComponents.LORE` = tipo/prezzo/stato/numero oggetti (`ItemLore`). `clicked(slotId, ...)` sovrascritto: click su uno slot kit → `KitManager.useKit` + `refresh(player)` (`SimpleContainer.setItem` + `broadcastChanges`); ogni altro click (inventario, fuori, drag, swap) ignorato e `quickMoveStack` restituisce `ItemStack.EMPTY` → nessun oggetto può essere preso/spostato. Apertura con `player.openMenu(new SimpleMenuProvider(...))`, titolo localizzato.
- **Localizzazione**: chiavi `kit.*` in `text/Messages` (negozio, icone, riscatto/acquisto, elenco, errori admin, comandi); log del server in italiano.

### 12.1 Cooldown dei kit (0.20.0, NeoForge + Fabric)

- **Dati**: `Kit` diventa `record Kit(String id, String displayName, KitType type, double price, int cooldownSeconds, List<ItemStack> items)` con `hasCooldown()` (`cooldownSeconds > 0`) e clamp a 0 dei valori negativi; `KitsConfig` aggiunge `DEFAULT_COOLDOWN_SECONDS = 0` e `MAX_COOLDOWN_SECONDS = 604800` (7 giorni). In `serverwelcome-kits.toml` ogni `[[kits]]` scrive `cooldownSeconds = N` dopo `price`; in lettura il campo mancante vale 0 senza avviso (compatibilità con i file 0.8-0.19), mentre valori non numerici, non interi o fuori 0..604800 vengono sostituiti con 0 e segnalati con `kits['<id>'].cooldownSeconds ... uso 0`. `KitsConfig.save` riscrive il campo per tutti i kit alla prima modifica da comando.
- **Persistenza delle scadenze**: `KitManager.KEY_KIT_COOLDOWNS = "serverwelcome:kit_cooldowns"` in `PlayerPersisted` (stesso meccanismo di `serverwelcome:kits`): compound `kitId → epoch millis` di scadenza. `cooldownRemainingSeconds(player, kit)` restituisce 0 se il kit non ha cooldown o non c'è scadenza, altrimenti i secondi rimanenti arrotondati per eccesso (`(remaining + 999) / 1000`, stessa formula di Warp/TPA); `markCooldown(player, kit)` scrive solo per kit con cooldown > 0 (`now + cooldownSeconds * 1000L`). I dati sopravvivono a logout, morte/respawn e riavvii; kit con cooldown 0 non scrivono nulla e ignorano eventuali scadenze residue.
- **Applicazione**: `blockedByCooldown(player, kit)` (messaggio `kit.cooldown` giallo `Attendi ancora %s secondi prima di riscattare il kit %s.`, `SoundService.error`, log debug `Kit: <player> in cooldown per '<id>' (Ns rimanenti)`) viene chiamato in `useKit` (tutti i tipi, prima di addebito/sblocco/consegna) e in `claimKit` nei rami `FREE` e `PERMANENT` sbloccato; `markCooldown` segue ogni `giveKitItems` riuscito in `useKit` (free, permanent già sbloccato, acquisto permanent, acquisto single) e in `claimKit` (free, permanent sbloccato). `give <player> <id>` (admin) chiama direttamente `giveKitItems` senza controllo né registrazione del cooldown. Se il cooldown è attivo non vengono addebitati né sbloccati nulla.
- **Admin**: `KitManager.setCooldown(rawId, seconds)` valida id (INVALID_ID), esistenza (NOT_FOUND) e range 0..604800 (nuovo `AdminStatus.INVALID_COOLDOWN`), sostituisce il record mantenendo gli altri campi, salva e logga `Kit '<id>': cooldown impostato a N secondi`; `KitCommands` aggiunge `/utils kit cooldown <id> <secondi>` (`IntegerArgumentType.integer(0, MAX_COOLDOWN_SECONDS)`), messaggio `kit.admin.cooldown.set`, errore `kit.err.invalidCooldown` (con il massimo come argomento), debug `Comando kit cooldown di <source>: kit '<id>' cooldown=Ns`. `create` usa 0; `replaceItems`, `setDisplayName`, `setTypePrice` mantengono il cooldown esistente.
- **Visualizzazione**: `KitCommands.list`/`adminList` aggiungono `cooldown: <Xs|nessuno>` alle righe (`kit.cooldown.none`/`kit.cooldown.short`); per il viewer player, `cooldownLabel` aggiunge `(disponibile tra N s)` (`kit.cooldown.remaining`) se il kit è in cooldown. `ShopCatalog.buildKitIcon` aggiunge alla lore `Cooldown: N s` (`kit.icon.cooldown`) e, se attivo per il viewer, `Disponibile tra: N s` (`kit.icon.cooldownRemaining`) in giallo. Help admin aggiornato (`cooldown` nell'elenco di `/utils kit`).
- **Parità loader**: `Kit`, `KitsConfig`, `KitCommands`, `ShopCatalog`, `Messages` e la logica cooldown di `KitManager` sono identici su NeoForge e Fabric (in `KitManager` cambiano solo `FMLPaths.CONFIGDIR` vs `ServerContext.configDir()` e la firma di `onServerStarted`). Dettagli e test in `VERIFICHE_TECNICHE.md` §30.
- **Formati durata (0.21.0)**: `/utils kit cooldown <id> <durata>` usa `StringArgumentType.string()` + `DurationParser` (secondi interi oppure `30s`, `15m`, `2h`, `1d`, composti come `1h30m`); range invariato 0..604800, messaggio d'errore `kit.err.invalidCooldown` aggiornato con gli esempi; `KitsConfig.readCooldown` accetta anche stringhe durata nel file (`"2d"`, `"1h 30m"`) e in caso di stringa non valida/fuori range avvisa e usa 0. Vedi §23.

---

## 13. Server Utils — rebranding e comandi help/info (0.9.0)

- **Naming**: display name **Server Utils** (`mod_name` in `gradle.properties` → `neoforge.mods.toml`, descrizione aggiornata, artefatto Gradle `serverutils-<version>.jar` via `archivesName = 'serverutils'` in `build.gradle`). Per compatibilità restano invariati: mod id `serverwelcome` (annotazione `@Mod`), package `com.serverwelcome`, file di config `config/serverwelcome-common.toml` / `serverwelcome-groups.toml` / `serverwelcome-kits.toml`, chiavi in `PlayerPersisted` (`serverwelcome:*`) e nodi permesso (`serverwelcome.admin`, `serverwelcome.bypass.interaction`). Prefisso messaggi `[Server Utils]` (`ServerWelcomeCommands.PREFIX`, `KitCommands`) e log di avvio `Server Utils caricato (...)`.
- **Comando `/utils`**: `ServerWelcomeCommands.register` costruisce l'albero con `buildRoot(literal)` e lo registra tre volte (`utils`, `serverutils`, `serverwelcome`). `help` e `info` sono registrati senza `requires` (pubblici); ogni altro sottocomando ha `requires(ServerWelcomeCommands::canAdmin)` sul proprio nodo. `/balance` (`bal`, `money`) e `/serverkits` restano registrati a parte come prima.
- **`/utils help`**: invia header con la versione (`modVersion()`), sezione pubblica (`/balance`, `/serverkits`), poi — solo se `canAdmin(source)` — la sezione admin (`help`, `info`, `reload`, `welcome`, `prefix`, `group`, `interaction`, `economy`, `kit`) oppure, per i non admin, la riga "I comandi admin sono disponibili solo per gli amministratori"; chiude con gli alias (`/serverutils`, `/serverwelcome`). Testi da chiavi `utils.help.*` in `text/Messages` (IT/EN via `Lang.forSource`).
- **`/utils info`**: nome e versione (`ModList.get().getModContainerById(ServerWelcomeMod.MOD_ID).map(c -> c.getModInfo().getVersion().toString())`), versione NeoForge (`getModContainerById("neoforge")`), stato `modLoaded` (`ModList.get().isLoaded(MOD_ID)`), `configLoaded` (`ServerWelcomeConfig.SPEC.isLoaded()`), `kitsLoaded` (`KitManager.isInitialized()`: `ops != null && kitsPath != null`, quindi `true` dopo `ServerStartedEvent`), stato funzioni (`WELCOME_ENABLED`, `PREFIX_ENABLED`/`PREFIX_MODE`, `PERMS_ENABLED`/numero gruppi, `INTERACTION_ENABLED`, `ECONOMY_ENABLED`, kit inizializzati/numero kit) e riga comandi. Chiavi `utils.info.*` in `text/Messages`.
- **Logger**: aggiunto `send(CommandSourceStack, String, ChatFormatting)` per le righe colorate; `KitManager.isInitialized()` pubblico per `info`.
- **Testi aggiornati**: i messaggi di suggerimento (`prefix.set.empty`, `kit.admin.created`) e i commenti nei file di config generati (`GroupsConfig`, `KitsConfig`) ora indicano `/utils ...`.
- **Verifica permessi**: `execute as <player> run ...` conserva i permessi del command source originale (console/RCON), quindi non è un test dei permessi del player. Test con `Dev` deoppato e gruppo `member` e client reale riconnesso: `debug=true` → `Permesso serverwelcome.admin per Dev: PermissionAPI -> false` dal command tree; `/utils help` e `/utils info` restano pubblici, i sottocomandi admin non sono nel tree né eseguibili; ripristinato `Dev` con gruppo `admin` + `op Dev`.

---

## 14. Sistema modulare (0.10.0)

- **Moduli** (`module/ModuleId`, enum): `WELCOME`, `PREFIX`, `PERMS`, `INTERACTION`, `ECONOMY`, `KITS`, `TELEPORTATION` (padre) e i sottomoduli `HOMES`, `WARPS`, `TPA` (id minuscoli `welcome`, `prefix`, `perms`, `interaction`, `economy`, `kits`, `teleportation`, `homes`, `warps`, `tpa`). Nuovo modulo = nuova costante (+ `parent()` se sottomodulo) + uso di `isEnabled`/`isActive` + chiavi `module.name.<id>` in `Messages`.
- **Gerarchia** (0.11.0): `ModuleId.parent()` (`homes`/`warps`/`tpa` → `teleportation`), `isSubmodule()`, `submodules()`. `ModuleManager.isStoredEnabled` = stato salvato; `isEnabled` = salvato && padre attivo (ricorsivo); `enable` di un sottomodulo con padre spento → `MISSING_DEPENDENCY` con il padre; `disable` del padre consentito e i figli risultano disattivati preservando lo stato salvato (tornano attivi riattivando il padre). `ModulesConfig` migra automaticamente i file esistenti aggiungendo i moduli mancanti con `true` e riscrivendoli.
- **Dipendenze**: `hardDependencies()` (vuote per i moduli attuali) e `softDependencies()` (`KITS`, `HOMES`, `WARPS`, `TPA` → `[ECONOMY]`). `ModuleManager.enable` rifiuta con `MISSING_DEPENDENCY` se manca una dipendenza obbligatoria; `disable` rifiuta con `REQUIRED_BY` se un altro modulo attivo la richiede; le dipendenze opzionali non bloccano nulla e vengono gestite dai consumatori (kit, case, warp, TPA).
- **Stato e persistenza** (`module/ModuleManager`, `config/ModulesConfig`, file `config/serverwelcome-modules.toml`): `EnumMap<ModuleId, Boolean>` inizialmente tutto `true`; `initialize()` (chiamato da `ConfigManager.initialize()` nel costruttore della mod) crea/legge il file; `enable`/`disable` scrivono prima il file (`ModulesConfig.save`: header commentato + tabella `[modules]` con commento per modulo) e solo dopo aggiornano lo stato in memoria (`SAVE_FAILED` se la scrittura fallisce). `reloadFromDisk()` (chiamato da `/utils reload`) rilegge il file: modulo mancante → aggiunto con `true` e file riscritto, non booleano → `true` con avviso; chiave sconosciuta → avviso (iterazione con `UnmodifiableConfig.entrySet().getKey()`, perché `valueMap()` è deprecated in NightConfig 3.8.2); TOML non valido → errore e stati precedenti mantenuti.
- **Doppio interruttore**: `isEnabled(module)` = stato effettivo del modulo (usato per l'albero comandi); `isActive(module)` = `isEnabled` && flag `enabled` della sezione di config (`SPEC.isLoaded()` richiesto; per `KITS` nessun flag legacy → `true`; `TELEPORTATION` → `teleportation.enabled`; `HOMES`/`WARPS`/`TPA` → `teleportation.enabled` && proprio `enabled`). Disattivare un modulo non tocca `serverwelcome-common.toml` né i dati player: riattivandolo tutto riparte com'era.
- **Comandi** (`command/ModuleCommands`): `adminNode()` registrato in `buildRoot` con `requires(canAdmin)` (sempre disponibile). `list` mostra stato (sottomoduli indentati, nota `(bloccato dal modulo principale ...)` se il padre è spento, `[config: enabled=false]`, dipendenze, elenco sottomoduli); `enable|disable <modulo>` usano `ModuleId.byId` (case-insensitive) e `ModuleManager.enable/disable`; dopo `OK` chiamano `applyEffects(server, module, enabled)` e `refreshCommandTrees(server)`. Suggerimenti = tutti gli id dei moduli.
- **Effetti immediati**: `PREFIX`/`PERMS` → `PrefixManager.refreshAll(server)`; `ECONOMY` disattivata → `EconomyManager.resetPlaytimeTimer()`; `TELEPORTATION`/`HOMES`/`WARPS`/`TPA` → `TeleportService.onModuleStateChanged()` (annulla i teletrasporti in attesa dei moduli non più attivi con notifica `MODULE_DISABLED`); `refreshCommandTrees` → `server.getCommands().sendCommands(player)` per ogni player online (metodo verificato in 1.21.11), così i `requires` vengono rivalutati e i comandi dei moduli disattivati spariscono dal client.
- **Adattamento dei sistemi**:
  - `JoinPipeline`: ogni fase (perms, prefix, welcome, economy) controlla `ModuleManager.isActive(...)`; log debug con stato di tutti i moduli.
  - `PrefixManager`: `applyOnJoin`/`refresh`/listener eventi usano `isActive(PREFIX)`; `refresh` con modulo off chiama `removePrefix` (team rimosso, nomi aggiornati); `resolveRank` usa `isActive(PERMS)`.
  - `InteractionManager`: tutti i listener usano `isActive(INTERACTION)`.
  - `EconomyManager`: `applyOnJoin`, `onLivingDeath`, `onServerTick` usano `isActive(ECONOMY)`; saldo salvato intatto.
  - `KitManager`: guardia `isEnabled(KITS)` in `useKit`/`claimKit` (messaggio `kit.moduleDisabled`); `economyAvailable(player)` blocca acquisto/sblocco dei kit a pagamento quando `isActive(ECONOMY)` è falso (messaggio `kit.pay.economyDisabled`), mentre i kit gratuiti e i permanenti già sbloccati restano utilizzabili.
  - `ShopMenu` (0.11.0, sostituisce `KitShopMenu`): icona saldo = lingotto d'oro con saldo se economia attiva, altrimenti barriera con "Economia disattivata"; icone kit a pagamento non sbloccati/singoli con "Non disponibile: economia disattivata" al posto dell'azione di acquisto.
  - `KitCommands.list`: nota `[economia disattivata]` sui kit a pagamento quando l'economia è spenta.
  - `ServerWelcomeCommands.help`: sezioni pubblica e admin filtrate con `isEnabled(module)`; `info`: funzioni con `isActive(module)` + riga `Moduli: welcome=on, ... (N/10 attivi)`.
  - `/utils reload`: `ConfigManager.reloadFromCommand` chiama anche `ModuleManager.reloadFromDisk()` e `WarpManager.reloadFromDisk()` e unisce gli avvisi; il comando poi fa `PrefixManager.refreshAll` e `ModuleCommands.refreshCommandTrees`.
- **Verifica**: test runtime completi in `VERIFICHE_TECNICHE.md` §19.

---

## 15. Teleportazione (Homes, Warps, TPA) e negozio generico (0.11.0)

### 15.1 Motore condiviso

- **`teleport/TeleportDestination`** (record `Identifier dimension, x, y, z, yaw, pitch`): `of(player)` usa `player.level().dimension().identifier()` (in 1.21.11 `ResourceKey` espone `identifier()`, non `location()`), `resolveLevel(server)` con `ResourceKey.create(Registries.DIMENSION, id)` e `server.getLevel(key)`; `isSameDimension` per `crossDimension`.
- **`teleport/TeleportService`**: mappa `UUID → PendingTeleport`; `start(player, module, Supplier<TeleportDestination>, delaySeconds, CancelPolicy(cancelOnMove, cancelOnDamage, cancelOnLogout), Predicate<ServerPlayer> beforeTeleport, Consumer<ServerPlayer> onSuccess, Consumer<CancelReason> onCancel)`. Se `delaySeconds <= 0` esegue subito; altrimenti schedula e `onServerTick(ServerTickEvent.Post)` controlla ogni tick: modulo attivo (`MODULE_DISABLED`), player online (con `cancelOnLogout=false` attende la scadenza), movimento (distanza² > 0.09 → `MOVE`), danno (`getHealth()` diminuito o `isDeadOrDying()` → `DAMAGE`), scadenza → `complete`. `complete` esegue `beforeTeleport` (es. addebito warp), risolve la destinazione (per TPA è la posizione corrente del destinatario), chiama `player.teleportTo(level, x, y, z, Set.of(), yaw, pitch, true)` (firma 8 argomenti verificata in 1.21.11) e `onSuccess.accept(player)`. Un nuovo `start` dello stesso player annulla il precedente (`CANCELLED`). `onPlayerLoggedOut` rimuove subito se `cancelOnLogout`; `cancel(player, module)` per `/tpcancel`; `onModuleStateChanged()` per i cambi modulo.
- **`economy/PurchaseResult`**: record `(Status status, double price, double balance)` con `Status = OK, ALREADY_OWNED, NO_ACCESS, MAX_REACHED, ECONOMY_DISABLED, INSUFFICIENT, MODULE_DISABLED, SAVE_FAILED`; usato da `HomeManager`/`TpaManager` e interpretato da `ShopCatalog` per i messaggi.

### 15.2 Homes (`teleport/homes/HomeManager`, `Home`, `command/HomesCommands`)

- Dati in `PlayerPersisted`: `serverwelcome:homes` (compound nome → tag `world`, `x`, `y`, `z`, `yaw`, `pitch`), `serverwelcome:homes:unlocked` (boolean), `serverwelcome:homes:bonus` (int). Nomi `[a-z0-9_-]{1,32}`, default `home`.
- Accesso: `hasAccess` = modulo attivo && (`defaultAvailable` || `unlocked`); `allowedHomes` = `min(maxHomes, initialHomes + bonus)` (0 senza accesso). `setHome` aggiorna se esiste, altrimenti rifiuta se `homes.size() >= allowed`; `teleportHome` controlla accesso, esistenza, cooldown (mappa in memoria), `crossDimension`, poi `TeleportService` con delay/cooldown/cancellazione da config e messaggi `homes.tp.*`; `onSuccess` imposta cooldown e messaggio; `onCancel` mappa `CancelReason` su `homes.tp.cancel.*`/`destinationUnavailable`.
- Negozio: `unlockCost`, `needsUnlock`, `canBuySlot`, `nextSlotCost = slotUpgradeCost + slotUpgradeCostStep * bonus`; `purchaseUnlock`/`purchaseSlot` (synchronized) controllano modulo, stato, economia (solo se prezzo > 0) e saldo, scalano con `EconomyManager.addBalance` e salvano lo stato solo dopo il pagamento.

### 15.3 Warps (`teleport/warps/WarpManager`, `Warp`, `config/WarpsConfig`, `command/WarpsCommands`)

- `WarpsConfig` (`serverwelcome-warps.toml`): `warps = []` di default; parsing con `TomlParser`, validazione nome/world (`Identifier.tryParse`)/numeri/prezzo ≥ 0; `save` riscrive `[[warps]]`. `WarpManager.initialize()` chiamato da `ConfigManager.initialize()`; `reloadFromDisk()` da `/utils reload` (TOML non valido → warp precedenti mantenuti).
- Permessi: `canManage = canAdmin || hasPermission(WARPS_ADMIN)` (`serverwelcome.warps.admin`); `canUse = defaultAvailable || canManage || hasPermission(WARPS_USE)` (`serverwelcome.warps.use`). `WarpsCommands.canManageFromSource`: per console/command block `source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)`, per player `WarpManager.canManage`.
- `setWarp` crea/aggiorna (preserva il prezzo), `deleteWarp`, `setPrice`; `teleportWarp`: nome valido, esistenza, `canUse`, cooldown, per prezzo > 0 controllo modulo `economy` e saldo; `TeleportService` con `beforeTeleport = chargeIfNeeded` (ricontrolla e addebita solo al completamento: se annullato non si paga) e `onSuccess` (cooldown + messaggio `warps.tp.success`/`successPaid`). `/utils warp list|setprice` sotto `adminGate(WARPS)`.

### 15.4 TPA (`teleport/tpa/TpaManager`, `command/TpaCommands`)

- Dati: `serverwelcome:tpa:unlocked` (boolean), `serverwelcome:tpa:cooldown_upgrades` (int); richieste in `LinkedHashMap<UUID sender, TpaRequest(sender, target, createdAt, expiresAt)>` e cooldown in mappa in memoria.
- Accesso: modulo attivo && (`defaultAvailable` || `unlocked`). Cooldown: `floor = min(base, minCooldown)`, `effective = max(floor, base - upgrades * step)`, `canUpgradeCooldown` = accesso && upgrades < max && step > 0 && effective > floor; `nextUpgradeCost = cooldownUpgradeCost + cooldownUpgradeCostStep * upgrades`. `purchaseUnlock`/`purchaseCooldownUpgrade` come per Homes.
- Flusso: `sendRequest` (self, accesso, cooldown, una sola richiesta in uscita, scadenza `requestExpireSeconds`, notifiche a entrambi); `acceptRequest` (richiesta specifica o ultima in arrivo, rimozione, controlli richiedente online/accesso/cooldown, `TeleportService.start` con il richiedente come player sorvegliato e destinazione dinamica = posizione corrente del destinatario al completamento; `onSuccess` imposta cooldown e messaggi; `onCancel` messaggi `tpa.teleport.cancel.*`); `denyRequest`; `cancelOutgoing` (richiesta in uscita oppure `TeleportService.cancel(player, TPA)`); `purgeExpired` su tick e su ogni operazione con notifica `tpa.request.expired`; `onPlayerLoggedOut` rimuove le richieste del player e avvisa l'altra parte; con TPA disattivato `onServerTick` svuota le richieste e `TeleportService` annulla i teletrasporti in attesa.

### 15.5 Negozio generico (`shop/ShopCategory`, `ShopOffer`, `ShopCatalog`, `ShopMenu`, `command/ShopCommands`)

- **Categorie** (`ShopCategory`): `KITS` (modulo `KITS`, icona chest, vetro scheda attiva azzurro), `HOMES` (modulo `HOMES`, icona red_bed, vetro lime), `TPA` (modulo `TPA`, icona ender_pearl, vetro magenta); `activePane()` (0.14.0) è il vetro colorato della scheda quando la categoria è selezionata; `available()` filtra con `ModuleManager.isActive(module)`. Nuova categoria = nuova costante (icona + `activePane`) + offerte in `ShopCatalog` + chiavi `shop.category.<id>`.
- **Offerte** (`ShopOffer`: `id()`, `icon(viewer, lang)`, `click(viewer)`): costruite da `ShopCatalog.offers(category, viewer)` in base allo stato corrente — kit (`kit:<id>`, icona/lore come il vecchio negozio, click → `KitManager.useKit`), case (`homes_unlock`, `homes_slot`, `homes_info`), TPA (`tpa_unlock`, `tpa_cooldown`, `tpa_info`). `findOffer`/`availableOfferIds`/`buy` ricostruiscono le offerte dallo stato attuale, così offerte non più valide non sono acquistabili; `/shop buy <offerta>` chiama lo stesso `click` del GUI. `sendPurchaseError` traduce `PurchaseResult.Status` in messaggi `shop.err.*`.
- **`ShopMenu extends ChestMenu`** (9x6, restyling visivo 0.14.0): sfondo scuro (`BLACK_STAINED_GLASS_PANE`), cornice ciano (`CYAN_STAINED_GLASS_PANE`) nelle colonne 0 e 8 delle righe 1-4 e negli slot 48/50 affiancati al saldo, titolo in oro. Riga 0: schede delle categorie attive nelle slot 0..n come vetro colorato (`ShopCategory.activePane()`) se selezionata o vetro grigio se inattiva (nome oro in grassetto con prefisso `» ` e lore `shop.tab.selected` per quella attiva, nome grigio e lore `shop.tab.click` per le altre; `tabBySlot`), separatore ciano dopo l'ultima scheda, icona della categoria attiva nello slot 4 (non cliccabile) e cornice ciano nello slot 8. Offerte centrate nell'area contenuti (righe 1-4, colonne 1-7) da `layoutSlots(count)`: `rows = ceil(count/7)`, `startRow = 1 + (4 - rows)/2`, ogni riga centrata orizzontalmente (`startCol = 1 + (7 - inRow)/2`), fino a 28 offerte (`offerBySlot`). Saldo in slot 49 (oro se economia attiva, barriera "Economia disattivata" altrimenti). `clicked`: scheda → cambia `currentCategory`; offerta → `offer.click`; poi `refresh`; ogni altro click ignorato, `quickMoveStack` → `EMPTY`. `open(player, initial)` sceglie la categoria iniziale se disponibile o la prima attiva; se nessuna categoria è attiva invia `shop.err.unavailable`.
- **Comandi**: `/serverkits` (`KitCommands`) apre `ShopMenu` sulla scheda `KITS` (resta gated su `ModuleId.KITS`); `/shop` e `/shop buy <offerta>` (`ShopCommands`) sono gated su `ShopCatalog.shopAvailable()` (= almeno una categoria attiva) e sono pubblici.
- **Verifica**: test runtime in `VERIFICHE_TECNICHE.md` §20.

---

## 16. Suoni vanilla di feedback (0.12.0)

- **`sound/SoundService`**: tutti i suoni sono **vanilla Minecraft** (`SoundEvents`), riprodotti dal server con `Level.playSound(null, x, y, z, sound/Holder, SoundSource, volume, pitch)` alla posizione del player (nessun asset o registrazione lato client). In 1.21.11 i nomi dei campi non hanno il prefisso `ENTITY_` (`ENDERMAN_TELEPORT`, `PLAYER_TELEPORT`, `EXPERIENCE_ORB_PICKUP`, `ITEM_PICKUP`, `PLAYER_LEVELUP`, `VILLAGER_NO`, `VILLAGER_YES`) e alcuni sono `Holder.Reference<SoundEvent>` (`UI_BUTTON_CLICK`, `NOTE_BLOCK_BASS`, `NOTE_BLOCK_PLING`): `SoundService` ha due overload privati `play(ServerPlayer, SoundEvent, ...)` e `play(ServerPlayer, Holder<SoundEvent>, ...)` che usano gli overload corrispondenti di `Level.playSound`.
- **Config `[sounds]`**: `enabled = true`, `volume = 1.0` (range 0..2, hot reload). `SoundService.enabled()` richiede `SPEC.isLoaded() && SOUNDS_ENABLED && SOUNDS_VOLUME > 0`; il volume effettivo è `base * SOUNDS_VOLUME` limitato a 0..2. Ogni riproduzione logga con `ConfigManager.debug("Suono: <player> -> <sound id> (vol=..., pitch=...)")`.
- **API semantiche**: `click` (`ui.button.click`, 0.35/1.1), `success` (`player.levelup`, 0.5/1.4), `claim` (`item.pickup`, 0.55/1.2), `set` (`experience.orb.pickup`, 0.55/1.25), `delete` (`note_block.bass`, 0.6/0.8), `error` (`villager.no`, 0.5/1.05), `teleportStart` (`enderman.teleport`, 0.55/1.35), `teleportSuccess` (`player.teleport`, 0.8/1.0), `teleportCancel` (`note_block.bass`, 0.7/0.7), `requestSent` (`experience.orb.pickup`, 0.5/1.5), `requestReceived` (`note_block.pling`, 0.9/1.4), `accepted` (`villager.yes`, 0.5/1.15), `denied`/`cancel` (`note_block.bass`, 0.6/0.9–0.85).
- **Punti di aggancio**:
  - `TeleportService`: `start` schedulato → `teleportStart`; `complete` riuscito → `teleportSuccess`; `beforeTeleport` falso → `error`; `notifyCancel` (tranne `LOGOUT`, player risolto da `ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayer(uuid)`) → `teleportCancel`. Copre automaticamente Homes, Warps e TPA.
  - `ShopMenu.clicked`: click su scheda → `click`. `ShopCatalog`: `buy` offerta inesistente → `error`; `sendPurchaseError` → `error`; `purchaseHomesUnlock/Slot`, `purchaseTpaUnlock/Cooldown` riusciti → `success`; offerte info (`homes_info`, `tpa_info`) → `click`.
  - `KitManager`: `useKit`/`claimKit` → `claim` su riscatto, `success` su acquisto, `error` su modulo disattivato/kit inesistente/locked/singleOnly/economia disattivata/saldo insufficiente.
  - `HomeManager`: `set` su casa impostata/aggiornata, `delete` su eliminata, `error` su tutti i rami di errore (set/delete/lista/teletrasporto).
  - `WarpManager`: `error` su tutti i rami di errore di `sendWarpList`/`teleportWarp`; `WarpsCommands`: `set` su setwarp/setprice, `delete` su delwarp, `error` su errori admin; il pagamento fallito in `beforeTeleport` riceve `error` da `TeleportService.complete`.
  - `TpaManager`: `requestSent` + `requestReceived` su invio, `accepted` al destinatario se delay > 0, `denied` a entrambi su rifiuto, `cancel` su annullamento/scadenza/logout dell'altra parte, `error` su tutti i rami di errore; il teletrasporto (start/success/cancel) è sonorizzato da `TeleportService`.
  - `ModuleCommands`: `success` su enable/disable riuscito, `click` su già attivo/disattivo, `error` su dipendenze/salvataggio fallito.
- **Verifica**: test runtime in `VERIFICHE_TECNICHE.md` §21.

---

## 17. Permessi multi-gruppo: gruppi principali e aggiuntivi (0.13.0)

### 17.1 Modello

- **`GroupsConfig.Group`**: `(String id, String displayName, List<String> permissions, GroupType type)`; `GroupType` = `PRIMARY("primary")` | `SECONDARY("secondary")`, `GroupType.fromId` case-insensitive. In TOML il campo `type` è opzionale: assente → `primary` (compatibilità con i file precedenti); valore non valido → avviso e `primary`. Default file e `builtinDefaults()`: `member` primary, `vip` secondary (bypass), `admin` primary (`serverwelcome.admin`); `GroupsConfig.save(file, groups)` riscrive header + tabelle `[[perms.groups]]` (`id`, `displayName`, `type`, `permissions`).
- **Dati player** (`InternalGroups`, dentro `PlayerPersisted`):
  - gruppo principale: `serverwelcome:group` (stringa, invariato);
  - gruppi aggiuntivi: `serverwelcome:addon_groups` (compound `id gruppo → 1b`); letti con `storedAddonIds`/`hasAddon`, risolti contro la config in ordine di file con `storedAddonGroups` (id non più definiti ignorati), modificati con `addAddon`/`removeAddon` (il compound viene rimosso quando resta vuoto).
- **Permessi effettivi**: `InternalGroups.has(player, permission)` = permesso nel gruppo principale **oppure** in uno dei gruppi aggiuntivi; `grantingGroupId(player, permission)` indica quale gruppo lo concede (usato nei log di debug di `PermissionManager`); `effectivePermissions(player)` restituisce l'unione ordinata senza duplicati (mostrata da `group get`). `PermissionNodes` (resolver di default), `PermissionManager.canAdmin/canBypassInteraction`, `WarpManager.canManage/canUse` usano già `InternalGroups.has`, quindi ereditano automaticamente i gruppi aggiuntivi.
- **Assegnazione al join**: `PermissionManager.applyOnJoin` assegna `perms.defaultGroup` solo se esiste ed è `PRIMARY`; altrimenti warning e nessuna assegnazione. `ServerWelcomeConfig.validate` segnala come avviso un `defaultGroup` inesistente o secondario. `PermissionManager.setGroup` (principale) e `addAddonGroup`/`removeAddonGroup` (aggiuntivi) sono i wrapper usati dai comandi.

### 17.2 Prefisso

- `prefix.addonFormat` (nuova chiave in `serverwelcome-common.toml`, default `§b[{addon}] §f`; vuoto = nessuna etichetta): `PrefixManager.buildPrefixText(player)` = `prefix.format` risolto con `{player}` e `{rank}` (displayName del gruppo principale, fallback defaultGroup come prima) **+** per ogni gruppo aggiuntivo (in ordine di config) `addonFormat` con `{addon}` sostituito dal displayName del secondario e `{player}`/`{rank}` risolti. `buildPrefix()` interpreta i colori legacy su tutto il testo; funziona con override (`prefix set` sostituisce solo il formato principale, le etichette aggiuntive restano accodate) e con modalità `scoreboard`/`events`. Con modulo `perms` non attivo (o `perms.enabled=false`) le etichette aggiuntive non vengono mostrate, come già per `{rank}`. Esempio: principale `admin` ("Admin") + aggiuntivo `vip` ("VIP") → `§6[Admin] §f§b[VIP] §f`.

### 17.3 Comandi e persistenza config

- Albero in `ServerWelcomeCommands` sotto `group` (`adminGate(PERMS)`): `list`, `get`, `create`, `delete`, `set` (suggerisce solo `primary`), `add`/`remove` (suggeriscono `secondary`), `type`, `perm add|remove`, `displayname`. Argomenti permesso in `greedyString` (validazione `^[A-Za-z0-9_.:-]{1,128}$`, suggerimenti sui nodi noti), id nuovo gruppo `^[a-z0-9_-]{1,32}$` normalizzato minuscolo, displayName max 64.
- **`ConfigManager`**: `GroupOutcome` + `writeGroupsAndReload(next, action)` (backup bytes del file, `GroupsConfig.save`, rilettura/validazione con `loadGroupsFromDisk`, ripristino del backup e gruppi precedenti in caso di errore) usato da `createGroup`, `deleteGroup`, `addGroupPermission`, `removeGroupPermission`, `setGroupType`; `setGroupDisplayName` resta con l'aggiornamento riga-per-riga (`updateDisplayNameInFile`) compatibile col formato di `save`. Tutte le operazioni loggano in italiano e uniscono gli avvisi di `ServerWelcomeConfig.validate`.
- **Vincoli**: `set` rifiuta i secondari; `add` rifiuta i principali; `delete` rifiuta il gruppo predefinito e un gruppo usato come principale da player online, e per gli altri rimuove il gruppo dagli aggiuntivi dei player online aggiornando il prefisso; `type secondary` rifiuta il gruppo predefinito e un gruppo principale di player online; `perm add` su gruppo che ha già il permesso e `perm remove` su permesso assente sono no-op con messaggio; ogni modifica di permessi/gerarchia/gruppi chiama `ModuleCommands.refreshCommandTrees(server)` e `PrefixManager.refresh(target)`/`refreshAll` dove serve.
- **Messaggi** (`text/Messages`): chiavi `group.type.*`, `group.get.addons`, `group.get.found/none/unknown` aggiornate a "gruppo principale", `group.set.secondary`, `group.add.*`, `group.remove.*`, `group.create.*`, `group.delete.*`, `group.type.*`, `group.perm.*`, `group.list.*`, `group.op.failed`; aggiornata `utils.help.admin.group`.
- **Backup**: `backup-pre-permessi-20261229-1612/` nella root (sorgenti, config, jar 0.12.0, snapshot playerdata, `RESTORE.md`) e tag git `backup/pre-permessi-0.12.0`.
- **Verifica**: test runtime in `VERIFICHE_TECNICHE.md` §22.
---

## 18. Negozio: restyling visivo (0.14.0)

- **Obiettivo**: il negozio 0.11.0-0.13.0 era una griglia grigia uniforme con le icone delle categorie in alto a sinistra, offerte allineate in alto a sinistra e molte slot vuote (poco leggibile con 1-4 offerte, "strano" alla vista). Restyling solo di presentazione (ShopMenu, ShopCategory): nessuna modifica a offerte, click, acquisti, comandi o dati salvati.
- **Layout attuale** (cassa 9x6, `MenuType.GENERIC_9x6`):
  - sfondo `BLACK_STAINED_GLASS_PANE`; cornice `CYAN_STAINED_GLASS_PANE` nelle colonne 0 e 8 delle righe 1-4 (area offerte) e negli slot 48/50 affiancati al saldo; titolo del negozio in oro (`ChatFormatting.GOLD`);
  - riga 0: schede delle categorie attive nelle slot 0..n come vetro colorato (`ShopCategory.activePane()`: `LIGHT_BLUE_STAINED_GLASS_PANE` Kit, `LIME_STAINED_GLASS_PANE` Case, `MAGENTA_STAINED_GLASS_PANE` TPA) se selezionata, `GRAY_STAINED_GLASS_PANE` se inattiva; la scheda attiva ha nome oro in grassetto con prefisso `» `, lore `shop.tab.selected` ("Categoria selezionata") e nessun glint; le inattive nome grigio e lore `shop.tab.click`; separatore ciano nello slot successivo all'ultima scheda; icona della categoria attiva nello slot 4 (non cliccabile, tooltip `shop.category.<id>` + `shop.tab.selected`); cornice ciano nello slot 8;
  - offerte centrate nell'area contenuti (righe 1-4, colonne 1-7) da `layoutSlots(count)` (package-private): 1 offerta → slot 22, 2 → 21-22, 4 → 20-23, fino a 28 nella griglia 4x7 piena;
  - saldo nello slot 49 (lingotto d'oro se `economy` attivo, barriera con "Economia disattivata" altrimenti) tra i due accenti ciano.
- **File**: `shop/ShopMenu.java` (javadoc, `refresh`, `layoutSlots`, `buildPane`, `buildTabIcon`, `buildCategoryHeaderIcon`), `shop/ShopCategory.java` (`activePane` + getter). Nessuna nuova chiave `Messages`: riusate `shop.tab.selected`, `shop.tab.click`, `shop.category.*`, `shop.balance*`, `shop.economyDisabled*`.
- **Verifica**: screenshot prima/dopo con client reale e click del mouse sulle schede; dettagli in `VERIFICHE_TECNICHE.md` §23.

---

## 19. Player Management (0.15.0)

### 19.1 Modulo e integrazione con il core

- **`ModuleId.PLAYER`** (`id = "player"`): 11° modulo di primo livello, senza dipendenze; `serverwelcome-modules.toml` viene migrato automaticamente (`player = true`); `ModuleManager.isActive(PLAYER)` = modulo attivo && `player.enabled` in `serverwelcome-common.toml`.
- **Comandi di attivazione**: `/utils player enable|disable` (`PlayerCommands.adminNode()`, `canAdmin`, sempre disponibile anche a modulo spento) richiama `ModuleCommands.toggleModule(context, ModuleId.PLAYER, enable)`, estratto da `ModuleCommands.toggle` per condividere messaggi, log, effetti e refresh dell'albero comandi con `/utils module enable|disable player`. In `ModuleCommands.applyEffects` il caso `PLAYER` chiama `PlayerManager.onModuleStateChanged(server, enabled)`.
- **Effetti disattivazione**: `PlayerManager.clearFlying` azzera l'attributo di volo e `flying` (solo Sopravvivenza/Avventura) per i giocatori online, `GOD` viene svuotato, `PlayerMenus.closeAll` chiude i menu del modulo; il playtime si ferma; i dati persistiti (`serverwelcome:playtime`, `serverwelcome:fly`, `serverwelcome:god`) non vengono toccati. **Riattivazione**: `restorePersistedStates` ripristina volo/god per i giocatori online con flag persistito e persistenza attiva.
- **Hot reload config**: `ConfigManager.onConfigReloading` chiama `PlayerManager.onConfigReloadScheduled()` (come `PrefixManager.refreshAllScheduled`, esegue sul thread server): riallinea gli stati temporanei ai flag (`fly`/`god` spenti → `clearFlying`/`GOD.clear`), chiude i menu dei comandi disattivati (`PlayerMenus.closeDisabled`), ripristina gli stati persistiti se i comandi sono tornati attivi e reinvia l'albero comandi (`ModuleCommands.refreshCommandTrees`). Anche `/utils reload` reinvia l'albero comandi. In `PlayerManager.onServerTick` c'è comunque una guardia di sicurezza che pulisce gli stati se modulo/comando risultano spenti.
- **Listener** (in `ServerWelcomeMod`): `PlayerManager.onPlayerLoggedIn` (ripristino/pulizia flag e attributo), `onPlayerLoggedOut` (rimozione stato in memoria, azzeramento attributo se la persistenza è spenta, prima del salvataggio del playerdata), `onServerTick` (playtime + riapplicazione volo), `onLivingIncomingDamage` (god). `PlayerPermissions.onGatherNodes` è richiamato da `PermissionNodes.onGatherNodes`.

### 19.2 Comandi e permessi

- **`PlayerCommand`** (enum): `FEED`, `HEAL`, `FLY`, `GOD`, `ENDERCHEST`, `WORKBENCH`, `HAT`, `PING`, `PLAYTIME`, `INVSEE`, `TRASH`, `REPAIR`; `hasOthers()` true per i primi 7 (feed, heal, fly, god, enderchest, ping, playtime). `PlayerConfig` legge i 12 flag `[player]`, `invseeEditable`, `repairAllEnabled`, `flyPersistOnReconnect`, `godPersistOnReconnect`, `healExtinguishFire`, `healEffectIds` (con default sicuri se la config non è caricata).
- **`PlayerPermissions`**: 20 `PermissionNode<Boolean>` registrati con namespace `serverutils` (`serverutils.feed`, `serverutils.feed.others`, ..., `serverutils.repair.all`), resolver di default `InternalGroups.has || OP level 2`; `has(source, node)` usa la stessa catena di `PermissionManager` (OP level 2 del command source → gruppo interno del player → OP level 2 → `PermissionAPI`). `base(command)`/`others(command)`/`all()`/`nodeNames()`.
- **Albero Brigadier** (`PlayerCommands.registerPublic`): `registerTargetCommand` registra `/<comando>` con `requires(canUse(source, cmd))` (modulo attivo && flag && (permesso base || `.others`)) e il figlio `player` (word, suggerimenti giocatori online) con `requires(canUseOthers)` (modulo attivo && flag && `.others`). `WORKBENCH`, `HAT`, `TRASH`, `INVSEE` hanno `requires(canUse)`; `INVSEE` richiede l'argomento `player`; `REPAIR` ha `requires(canUseRepair)` (base `repair` oppure `repair.all` con `repairAllEnabled`) e il figlio `all` con `requires(canUseRepairAll)` (`repair.all` + `repairAllEnabled` + flag `repair`). Tutte le condizioni sono rivalutate dal server a ogni esecuzione; disattivando modulo o flag i comandi spariscono anche da console/`execute`.
- **Risoluzione destinatario** (`resolveTarget`): senza argomento serve un player (console → `player.consoleUsage`) e il permesso base; con argomento serve `.others` e un giocatore online (`player.offline` se assente). I comandi GUI richiedono un viewer player (`common.playerOnly` da console). `PLAYTIME` con argomento risolve prima l'online, poi `PlayerManager.getOfflinePlaytime`.
- **Messaggi**: `Messages` IT/EN (`player.*`, `utils.help.public.player`, `utils.help.admin.player`, `module.name.player`); notifiche private al target (`notify`) quando un comando viene eseguito su di lui da un altro; `/utils help` mostra una riga dinamica `Player Management: ...` costruita da `PlayerCommands.availableCommandsSummary(source)` (solo comandi visibili con i permessi correnti); `/utils info` aggiunge `player=on (N/12 comandi)`.
- **Suggerimenti permessi**: `ServerWelcomeCommands.PERMISSION_CANDIDATES` = 4 nodi storici + i 20 `serverutils.*` (usati da `/utils group perm add|remove`).

### 19.3 Stato, persistenza e API 1.21.11

- **Playtime**: `serverwelcome:playtime` (long secondi) in `PlayerPersisted`; `PlayerManager.onServerTick` aggiunge +1 secondo a ogni player online ogni 20 tick mentre il modulo è attivo (anche con comando `playtime` spento). Salvato nel playerdata (logout/autosave/stop). Offline: `getOfflinePlaytime(server, name)` risolve `NameAndId` da `usercache.json` (`server.getServerDirectory()` + `NameAndId.fromJson`) o `NameAndId.createOffline(name)` e legge il file con `server.getPlayerList().loadPlayerData(id)` → `NeoForgeData.PlayerPersisted.serverwelcome:playtime` (nessun caricamento nel mondo). Formato `player.playtime.format` (`%sg %sh %sm` IT, `%sd %sh %sm` EN).
- **Volo**: in 1.21.11 NeoForge `Abilities.mayfly` è deprecato; il permesso di volo si dà con l'attributo `NeoForgeMod.CREATIVE_FLIGHT` (`neoforge:creative_flight`, `BooleanAttribute` syncabile, già presente negli attributi di `Player`): `attribute.setBaseValue(1.0)` + `abilities.flying = true` + `onUpdateAbilities()`; per togliere `setBaseValue(0.0)`, `flying = false` (solo Sopravvivenza/Avventura) + `onUpdateAbilities()`. `Player#mayFly()` e `LocalPlayer#mayFly()` leggono `abilities.mayfly || attribute > 0`, quindi doppio salto e volo client funzionano, `ServerPlayer.doTick` non azzera `flying`, `Player.causeFallDamage` non applica danni da caduta e l'attributo (base value) viene copiato da `restoreFrom` a respawn/cambio dimensione. `ensureFlyAbilities` (ogni 10 tick per i player in `FLYING`) riapplica l'attributo se perso, senza forzare `flying` (il giocatore può atterrare col doppio salto). In Creativa/Spettatore `/fly` risponde "non applicabile" e non tocca le abilità della modalità. `clearFlying`/logout azzerano l'attributo anche in Creativa (non influisce sul volo della modalità) così non sopravvive a logout con persistenza spenta o a modulo spento.
- **God**: `GOD` (set di UUID) + `LivingIncomingDamageEvent` (cancellato se il player è in god; copre danno generico, caduta, fuoco, esplosioni, magia, wither, vuoto, fame, annegamento e `genericKill` di `/kill`); nessuna modifica ad abilità, movimento o oggetti.
- **Feed/heal**: `FoodData.setFoodLevel(20)` + `setSaturation(20.0F)`; `setHealth(getMaxHealth())`, rimozione degli effetti configurati iterando `getActiveEffects()` (copia) e confrontando `BuiltInRegistries.MOB_EFFECT.getKey(...)`, `clearFire()` se `healExtinguishFire`. Nessuna modifica a fame/saturazione in `/heal`.
- **Hat**: `setItemSlot(EquipmentSlot.HEAD, copia mano)` + `setItemInHand(MAIN_HAND, copia testa)` + `broadcastChanges()` su `inventoryMenu` (e `containerMenu` se diverso); scambio atomico senza bisogno di spazio, nessuna duplicazione o perdita. `repair`/`repair all`: `ItemStack.setDamageValue(0)` solo su `isDamageableItem() && isDamaged()` (0..40: hotbar, inventario, armatura, offhand).
- **Ping**: `ServerPlayer.connection.latency()` (0 se `connection == null`).
- **Persistenza flag**: `serverwelcome:fly`/`serverwelcome:god` booleani scritti con `persistOnReconnect=true` e rimossi al toggle off / con persistenza spenta; al login il volo resta solo se comando+persistenza+flag sono tutti attivi, altrimenti l'attributo salvato viene azzerato (`suppressModFlight`).

### 19.4 Menu (`PlayerMenus`, `PlayerModuleMenu`, `InvseeMenu`, `ReadOnlySnapshotMenu`, `TrashMenu`)

- **`PlayerModuleMenu`**: interfaccia marker con `commandId()`; tutti i menu del modulo la implementano (inclusi `EnderChestMenu` e `WorkbenchMenu` interni a `PlayerMenus`). `closeAll(server)` chiude ogni menu del modulo aperto; `closeDisabled(server)` solo quelli il cui comando non è più attivo.
- **`ReadOnlySnapshotMenu extends ChestMenu`**: copia in sola lettura (`clicked` non chiama `super`, `quickMoveStack` → `EMPTY`); usata da `/invsee` con `invseeEditable=false` (snapshot 9x6: riga 0 armatura+offhand+4 vetri, righe 1-3 inventario 9..35, riga 4 hotbar 0..8, riga 5 vetri; 54 slot contenitore + 36 del viewer come una cassa vanilla) e da `/enderchest <altro>` (snapshot 9x3 di 27 slot).
- **`InvseeMenu extends AbstractContainerMenu`**: menu modificabile live (solo con `invseeEditable=true`). 90 slot totali come `ChestMenu` 9x6 (necessario perché il client GENERIC_9x6 ha 90 slot: 54 contenitore + 36 inventario). Slot 0-53: riga 0 armatura target (elmo 39, petto 38, gambe 37, stivali 36) con `TargetArmorSlot` (`mayPlace = stack.canEquip(slot, owner)`, max 1, `setByPlayer → owner.onEquipItem`, `mayPickup` rispetta `PREVENT_ARMOR_CHANGE`), offhand (40) con `TargetOffhandSlot` (`onEquipItem`), 4 segnaposto; righe 1-3 inventario 9..35; riga 4 hotbar 0..8; riga 5 9 segnaposto. Slot 54-89: `addStandardInventorySlots(viewerInventory, 8, 139)` (inventario completo del viewer) oppure 36 segnaposto se `target == viewer` (evita slot duplicati sullo stesso contenitore). Gli slot puntano direttamente a `target.getInventory()`: nessuna copia, nessun ripristino alla chiusura, nessuna duplicazione/perdita. `quickMoveStack` → `EMPTY`; `stillValid` richiede viewer e target online (`!hasDisconnected && !isRemoved && isAlive` e presenti in `PlayerList`); `removed` ereditato restituisce il cursore al viewer.
- **`TrashMenu extends ChestMenu`**: `SimpleContainer(54)` nuovo per apertura; `removed` chiama `super.removed` (cursore restituito al player) e svuota il contenitore; il contenitore non è più referenziato → nessun oggetto residuo.
- **`EnderChestMenu`**: `ChestMenu` 9x3 sul `PlayerEnderChestContainer` reale (`viewerInventory.player.getEnderChestInventory()`); **`WorkbenchMenu`**: `CraftingMenu(id, inventory)` (ricette e consumi vanilla).
- **Verifica**: dettagli e test in `VERIFICHE_TECNICHE.md` §24.

## 20. Portabilità Fabric 1.21.11 (0.15.0)

Il progetto `server-welcome-fabric/` è il port della stessa mod (mod id `serverwelcome`, versione 0.15.0) su **Fabric Loader 0.20.1 / Fabric API 0.141.7+1.21.11** con mappings Mojang: package, classi di dominio, comandi, messaggi, config, GUI, suoni e dati player sono gli stessi della versione NeoForge. Il codice loader-specifico è isolato in pochi punti.

### 20.1 Entry point ed eventi

- **`ServerWelcomeMod implements ModInitializer`** (`fabric.mod.json`: `environment: "server"`, entrypoint `main`, mixin `serverwelcome.mixins.json`, dipendenze `fabricloader >=0.20.1`, `minecraft ~1.21.11`, `java >=21`, `fabric-api *`). In `onInitialize()`: `InternalGroups.register()` (registrazione forzata dell'allegato persistente **prima** del caricamento dei playerdata), `ConfigManager.initialize()`, `PermissionNodes.logAvailable()`.
- **Listener Fabric** (stessa sequenza della versione NeoForge): `ServerLifecycleEvents.SERVER_STARTING/STARTED/STOPPED` → `ServerContext` + `KitManager.onServerStarted`; `CommandRegistrationCallback` → `ServerWelcomeCommands.register(dispatcher, buildContext, selection)`; `ServerPlayConnectionEvents.JOIN/DISCONNECT` → JoinScheduler, PrefixManager.onPlayerLoggedOut, TeleportService, TpaManager, PlayerManager; `ServerTickEvents.END_SERVER_TICK` → ConfigManager.onServerTick (hot reload), JoinScheduler, EconomyManager, TeleportService, TpaManager, PlayerManager; `ServerLivingEntityEvents.AFTER_DEATH` → `EconomyManager.onLivingDeath(victim, source)`; `ServerLivingEntityEvents.ALLOW_DAMAGE` → `PlayerManager.allowDamage(entity, source, amount)`; `InteractionManager.register()`.
- **Restrizioni interazione**: `UseBlockCallback` (equivale a `PlayerInteractEvent.RightClickBlock`: in testa a `ServerPlayerGameMode.useItemOn`, `FAIL` ferma la pipeline), `UseEntityCallback` (mixin `ServerGamePacketListenerImpl$1.onInteraction`), `PlayerBlockBreakEvents.BEFORE` (`false` annulla la rottura), `AttackEntityCallback`. Stessi messaggi/bypass/mano principale della versione NeoForge.

### 20.2 Shim di portabilità (`com.serverwelcome.compat`, `config`, `perms`, `mixin`)

- **`config/TomlConfigSpec`**: shim NightConfig con la stessa API di `ModConfigSpec` usata da `ServerWelcomeConfig` (`Builder` con `comment/push/pop/define/defineInRange/defineInList/defineListAllowEmpty/build(fileName)`, `ConfigValue<T>` + `BooleanValue/IntValue/DoubleValue`, `get/set`, `load/reloadFromDisk/save/isLoaded`, rendering con commenti/sezioni e tabulazioni come il file NeoForge). `ConfigManager.onServerTick(server)` confronta ogni 20 tick data/ora e dimensione del file `serverwelcome-common.toml` e, se cambiati, esegue lo stesso percorso del reload FML (validazione, log, `PrefixManager.refreshAllScheduled`, `PlayerManager.onConfigReloadScheduled`); `/utils reload` rilegge anche il common.
- **`compat/ServerContext`**: riferimento al server corrente (`SERVER_STARTING/STARTED/STOPPED`), `configDir()` da `FabricLoader`, `modVersion()`/`fabricLoaderVersion()` per `/utils info`.
- **Persistenza player**: `InternalGroups.PERSISTED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath("serverwelcome","persisted"), b -> b.persistent(CompoundTag.CODEC).copyOnDeath())`; accesso con `((AttachmentTarget) player).getAttached/setAttached`; `register()` forza l'inizializzazione. Nel playerdata: `fabric:attachments` → `serverwelcome:persisted` → chiavi `serverwelcome:*` (stesse chiavi di `PlayerPersisted`). La lettura offline del playtime (`PlayerManager.getOfflinePlaytime`) cerca `fabric:attachments.serverwelcome:persisted.serverwelcome:playtime`. `copyOnDeath` mantiene i dati al respawn (come `PlayerPersisted`).
- **Permessi**: `perms/PermissionNode<T>` locale (stessi nomi `serverwelcome.admin`, `serverwelcome.bypass.interaction`, `serverwelcome.warps.admin`, `serverwelcome.warps.use` + 20 `serverutils.*`); `PermissionManager.queryPermissionApi` chiama `me.lucko.fabric.api.permissions.v0.Permissions.check(player, nodeName)` (LuckPerms su Fabric ascolta `PermissionCheckEvent`; senza provider → false). Catena invariata: console/OP level 2 del source → gruppo interno → OP level 2 → Permissions.check.
- **Prefisso `events` (mixin)**: `PlayerDisplayNameMixin` (`@Inject` RETURN su `Player.getDisplayName`, solo `ServerPlayer` → `PrefixManager.applyNameFormat`), `ServerPlayerTabListMixin` (`@Inject` RETURN su `ServerPlayer.getTabListDisplayName`, che vanilla ritorna `null` → `applyTabListFormat`), `ServerGamePacketListenerImplChatMixin` (`@ModifyVariable` HEAD argsOnly su `broadcastChatMessage(PlayerChatMessage)` → `message.withUnsignedContent(prefix + decoratedContent())` via `applyChatFormat`). Il refresh del nome in tab list (`PrefixManager.refreshPlayerListName`) invia `ClientboundPlayerInfoUpdatePacket(Action.UPDATE_DISPLAY_NAME, player)` a tutti. In modalità `scoreboard` i mixin non fanno nulla e vale il team `sw_<uuid>` vanilla.
- **Volo survival**: niente attributo `neoforge:creative_flight` → `abilities.mayfly = true` + `abilities.flying = true` + `onUpdateAbilities()`, `ensureFlyAbilities` ogni 10 tick per i player in `FLYING` (respawn/cambio dimensione), `suppressModFlight`/`clearFlying` al logout/modulo spento; `ALLOW_DAMAGE` annulla i danni con `DamageTypeTags.IS_FALL` per chi è in `FLYING` (parità con `Player#mayFly()` NeoForge).
- **God**: `ALLOW_DAMAGE` restituisce `false` per i player in `GOD` (copre combattimento, caduta, fuoco, esplosioni, magia, veleno, vuoto, `/kill`).
- **Altre API**: `Lang` usa `ServerPlayer.clientInformation().language()`; `InvseeMenu.TargetArmorSlot.mayPlace` usa `owner.isEquippableInSlot(stack, slot)`; `ServerWelcomeCommands` usa `FabricLoader`/`ServerContext` per `/utils info` (testo `Fabric %s`).

### 20.3 Build e pacchetto

- `build.gradle`: Loom `net.fabricmc.fabric-loom-remap` 1.19.7, `minecraft 1.21.11`, `mappings loom.officialMojangMappings()`, `fabric-loader 0.20.1`, `fabric-api 0.141.7+1.21.11`; `implementation` + `include` per `night-config:core/toml:3.8.3`; `modImplementation` + `include` (con `exclude group: 'net.fabricmc.fabric-api'`) per `me.lucko:fabric-permissions-api:0.6.1`. Compilato con `options.release = 21`, UTF-8. Wrapper Gradle 9.9.4 (Loom 1.19.7 richiede Gradle ≥ 9.8 e Gradle gira su JVM 25).
- Il jar finale `build/libs/serverutils-0.15.0.jar` contiene le classi della mod, `fabric.mod.json`, `serverwelcome.mixins.json` e in `META-INF/jars/` i tre jar-in-jar (`core-3.8.3.jar`, `toml-3.8.3.jar`, `fabric-permissions-api-0.6.1.jar`).
- **Verifica**: dettagli e test in `VERIFICHE_TECNICHE.md` §25 e `PORTING_FABRIC.md`.

## 21. Messaggi automatici — modulo `broadcast` (0.16.0)

Modulo indipendente (12° in `ModuleId`, nessuna dipendenza) che invia messaggi periodici a rotazione ai giocatori, in tutti i mondi o solo in quelli scelti. Stessa implementazione su NeoForge e Fabric.

### 21.1 File e dati (`broadcast/BroadcastsConfig`, `config/serverwelcome-broadcasts.toml`)

- **Schema**: `intervalSeconds` (intero, 5..86400, default 300), `worlds` (lista di stringhe: `["*"]` = tutti i mondi, altrimenti elenco di dimensioni es. `["minecraft:overworld", "minecraft:the_nether"]`), `messages` (lista di testi inviati in rotazione, uno per intervallo; max 100 messaggi, max 512 caratteri ciascuno), suono di notifica (0.17.0): `soundEnabled` (booleano, default `true`), `soundId` (stringa, suono vanilla del registro `BuiltInRegistries.SOUND_EVENT`, default `minecraft:block.note_block.pling`), `soundVolume` (0.1..2.0, default 0.9), `soundPitch` (0.5..2.0, default 1.4).
- **Default** (file creato al primo avvio): 2 messaggi (`&6[Server Utils] &fBenvenuto su &e{server}&f!`, `&6[Server Utils] &fUsa &e/utils help &fper vedere i comandi disponibili.`), 300 s, `["*"]`, suono attivo `minecraft:block.note_block.pling` vol 0.9 pitch 1.4; il file generato è identico tra i due loader.
- **Lettura tollerante**: `intervalSeconds` fuori range → default con avviso; `worlds` con `*` → solo `["*"]`, voci non valide ignorate con avviso, lista vuota/invalida → `["*"]` con avviso; messaggi vuoti/troppo lunghi/non testuali ignorati con avviso, oltre 100 ignorati con un solo avviso; chiavi del suono mancanti → default senza avviso, `soundEnabled` non booleano / `soundId` con sintassi non valida / `soundVolume` o `soundPitch` fuori range → default con avviso (volume e pitch arrotondati a 2 decimali); file TOML non valido → errore, restano i dati precedenti (su reload) o i default in memoria (all'avvio).
- **Scrittura** (`save`): header con commenti + `intervalSeconds`, `worlds`, `soundEnabled`, `soundId`, `soundVolume`, `soundPitch`, `messages` (una voce per riga, stringhe con escape di `"`/`\`/controlli). Scritto a ogni modifica da comando.
- **Chiave `[broadcast] enabled`** in `serverwelcome-common.toml` (`ServerWelcomeConfig.BROADCAST_ENABLED`): interruttore di config del modulo; lo stato on/off del modulo resta in `serverwelcome-modules.toml`. `ModuleManager.isActive(BROADCAST)` = modulo attivo && flag.

### 21.2 Gestore (`broadcast/BroadcastManager`)

- **Stato**: `intervalSeconds`, `worlds`, `messages` (liste immutabili), `nextIndex` (prossimo messaggio, 0-based), `ticksRemaining` (default `intervalSeconds * 20`). `initialize()` è chiamato da `ConfigManager.initialize()` dopo i warp; `reloadFromDisk()` da `/utils reload` (ricarica anche i default se il file manca). `resetTimer()` azzera il conto alla rovescia (modifiche da comando, enable/disable modulo, hot reload di `serverwelcome-common.toml`).
- **Timer**: `onServerTick(MinecraftServer)` a ogni tick del server — NeoForge `ServerTickEvent.Post` → `onServerTickEvent(ServerTickEvent.Post)`, Fabric `ServerTickEvents.END_SERVER_TICK`. Se modulo non attivo o nessun messaggio: `resetTimer()`. Altrimenti decrementa `ticksRemaining`; a zero invia il messaggio `nextIndex` ai player con `accepts(player)` vero, avanza `nextIndex` e ricarica il timer. Se non ci sono destinatari non invia, non avanza l'indice e logga solo in debug.
- **Filtro mondi**: `accepts(player)` = `worlds.contains("*")` oppure `worlds.contains(player.level().dimension().identifier().toString())`; i player vengono raccolti da `server.getPlayerList().getPlayers()`.
- **Testo**: `{server}` → `welcome.serverName` (`TextParser.applyPlaceholders`), poi `TextParser.parseLegacy` (colori `§`/`&`); inviato con `player.sendSystemMessage(Component)`; nessun prefisso `[Server Utils]` aggiunto d'ufficio (sta nel testo del messaggio).
- **Suono di notifica** (0.17.0): campi `soundEnabled`, `soundId`, `soundVolume`, `soundPitch` (getter omonimi, `soundSummary()` per log/messaggi); in `broadcastAt`, per ogni destinatario, dopo il messaggio, se `soundEnabled` e l'id è un `Identifier` valido chiama `SoundService.notification(player, id, volume, pitch)` (dettagli in §21.4).
- **Log**: all'invio `Messaggi automatici: inviato messaggio i/n a k player (mondi: ...)`; debug `Broadcast: testo inviato: '...' (suono=on (...)/off)`; modifiche e reload loggati a INFO, errori di lettura/scrittura a ERROR/WARN; caricamento/reload `Messaggi automatici caricati/ricaricati (N messaggi, intervallo Xs, mondi: ..., suono: ...)`.
- **Invio manuale**: `sendNext(server)` (come il timer: avanza la rotazione e azzera il timer) e `sendIndex(server, i)` (messaggio specifico 1-based, non avanza la rotazione); `SendStatus` = `SENT`, `NO_RECIPIENTS`, `NO_MESSAGES`, `INVALID_INDEX`.
- **Modifiche**: `addMessage`, `setMessage`, `removeMessage`, `setInterval`, `worldsAll`, `worldsAdd`, `worldsRemove`, `setSoundEnabled`, `setSoundId`, `setSoundVolume`, `setSoundPitch`, sincronizzate; validano l'input (`EMPTY_TEXT`, `INVALID_TEXT` per newline, `TOO_LONG`, `MAX_MESSAGES`, `INVALID_INDEX`, `INVALID_INTERVAL`, `INVALID_WORLD`, `ALL_WORLDS`, `WORLD_NOT_FOUND`, `INVALID_SOUND` per id non presente in `BuiltInRegistries.SOUND_EVENT`, `INVALID_VOLUME`, `INVALID_PITCH`, `ALREADY`, `SAVE_FAILED`), scrivono il file e solo dopo aggiornano lo stato in memoria (in caso di errore di scrittura nulla cambia). `worldsAdd` da `["*"]` passa a `[dimensione]`; `worldsAdd "*"` equivale a `worldsAll`; `worldsRemove` dell'ultima dimensione riporta a `["*"]`. Le modifiche del suono non azzerano il timer (valgono dal messaggio successivo); invio e volume/pitch vengono arrotondati a 2 decimali.

### 21.3 Comandi (`command/BroadcastCommands`)

- Nodo `broadcast` registrato in `ServerWelcomeCommands.buildRoot` con `adminGate(ModuleId.BROADCAST)` (permesso admin + modulo attivo): compare sotto `/utils`, `/serverutils`, `/serverwelcome`.
- **`list`**: stato (attivo/disattivo secondo `isActive`), intervallo, mondi (`tutti i mondi` o elenco), numero messaggi, riga `Suono di notifica: attivo/disattivo (suono <id>, volume <v>, pitch <p>)` ed elenco `[i] testo` (con `§` mostrato come `&`). **`add <testo...>`**, **`set <indice> <testo...>`**, **`remove <indice>`** (indici 1-based, suggeriti; range Brigadier 1..100), **`interval <secondi>`** (range 5..86400), **`worlds all | add <dimensione> | remove <dimensione>`** (argomento `net.minecraft.commands.arguments.IdentifierArgument.id()`, suggerimenti da `server.levelKeys()`; `*` non è suggerito perché il parser accetta solo identificatori validi), **`send [indice]`** (controlla `isActive`: se disattivo → `common.moduleDisabled`), **`sound [on|off|set <suono>|volume <v>|pitch <v>]`** (`set` con `IdentifierArgument.id()` + suggerimenti da `BuiltInRegistries.SOUND_EVENT.keySet()`, rifiuto id non registrati; `volume` 0.1..2.0, `pitch` 0.5..2.0 con `DoubleArgumentType`; `sound` senza argomenti mostra lo stato). Suoni di feedback dei comandi: `SoundService.set` per le modifiche, `delete` per rimozione mondo/messaggio e per `sound off`, `success` per `send`, `click` per gli stati "già", `error` per gli errori.
- **`/utils help`**: riga admin `utils.help.admin.broadcast` solo se il modulo è attivo (include `sound [on|off|set <suono>|volume <v>|pitch <v>]`). **`/utils info`**: `broadcast=%s (%s messaggi, %ss)` in `utils.info.features` (categoria messaggi/conteggio/interval); `/utils module list` include `broadcast (Messaggi automatici)`.
- **Verifica**: dettagli e test in `VERIFICHE_TECNICHE.md` §26 (0.16.0) e §27 (0.17.0).

### 21.4 Suono di notifica (`SoundService.notification`, 0.17.0)

- **Perché un pacchetto diretto**: `SoundService` classico usa `Level.playSound(null, x, y, z, ...)` alla posizione di un player (raggio dipendente dal volume, altri player vicini lo sentirebbero più volte). Per il suono di notifica di un broadcast (non legato a una posizione) ogni destinatario deve sentirlo esattamente una volta: `SoundService.notification(ServerPlayer, Identifier, float volume, float pitch)` risolve il suono in `BuiltInRegistries.SOUND_EVENT.get(id)` (`Holder<SoundEvent>`, `null` → nessun invio) e invia `new ClientboundSoundPacket(sound, SoundSource.MASTER, player.getX(), player.getY(), player.getZ(), scaledVolume, pitch, player.getRandom().nextLong())` con `player.connection.send(...)`. In 1.21.11 `ServerPlayer` non ha `playNotifySound`: verificati con `javap` il costruttore di `ClientboundSoundPacket` (`Holder<SoundEvent>, SoundSource, double, double, double, float, float, long`), `ServerPlayer.connection` pubblico, `ServerCommonPacketListenerImpl.send(Packet<?>)`, `Registry.get(Identifier)`, `Registry.containsKey`, `Registry.keySet`.
- **Filtri**: il packet parte solo per i destinatari del messaggio (player nei mondi selezionati) e solo se `soundEnabled`; `SoundService.notification` rispetta anche `[sounds] enabled` e moltiplica il volume per `[sounds] volume` (range finale 0..2, come gli altri suoni della mod). Nessuna registrazione client, nessun asset: suono vanilla del registro.
- **Log**: con `integration.debug = true`, una riga `[debug] Suono: <player> -> <id> (vol=<v>, pitch=<p>)` per ogni destinatario; `Broadcast: testo inviato: '...' (suono=on (...)/off)` riepiloga la configurazione usata. Caricamento/reload: `suono: on (<id>, vol <v>, pitch <p>)` o `suono: off`.
- **Sicurezza**: errori di invio catturati (`try/catch RuntimeException`, log errore); id non valido nel file → default con avviso; id valido nel file ma assente dal registro a runtime → nessun suono, nessun errore; modifiche da comando validate sul registro e salvate solo se la scrittura del file riesce.

### 21.5 Formato 0.19: broadcast per-voce (testo, intervallo e suono indipendenti)

Dalla 0.19.0 lo schema globale di §21.1-§21.3 (intervallo e suono unici per tutti i messaggi) è sostituito da broadcast con impostazioni proprie; `worlds` resta globale.

- **File** (`BroadcastsConfig`, `Data(List<String> worlds, List<Entry> broadcasts)`): `worlds = [...]` + una tabella `[[broadcasts]]` per voce con `text`, `intervalSeconds` (5..86400, default 300), `soundEnabled` (default true), `soundId` (default `minecraft:block.note_block.pling`), `soundVolume` (0.1..2.0, default 0.9), `soundPitch` (0.5..2.0, default 1.4). `Entry` è il record `(text, intervalSeconds, soundEnabled, soundId, soundVolume, soundPitch)`; `defaultEntry(text)` crea una voce con i default (usata da `defaults()` e da `add`). Validazione per voce: `broadcasts[i]: 'text' mancante/vuoto/troppo lungo/con a capo` → voce ignorata; campi numerici/booleani/id non validi → default con avviso (`broadcasts[i].<campo> ...`); max 100 voci. Lista vuota = `broadcasts = []`.
- **Migrazione 0.16-0.18**: se il file non ha `broadcasts` ma ha `messages`, `loadOrCreate` legge i vecchi campi globali (`intervalSeconds`, `soundEnabled`, `soundId`, `soundVolume`, `soundPitch` con gli stessi default/avvisi) e converte ogni stringa di `messages` in un `Entry` con quei valori; `LoadResult(..., migrated = true)` fa sì che `BroadcastManager.initialize/reloadFromDisk` logghi `File messaggi automatici in formato 0.16-0.18: convertito a [[broadcasts]] (N broadcast)` e riscriva il file nel nuovo formato. I testi/valori esistenti vengono preservati.
- **Timer per voce** (`BroadcastManager`): `ticksRemaining` è inizializzato con `intervalSeconds` del broadcast puntato da `nextIndex` (`intervalTicks(snapshot, nextIndex)`): all'avvio si aspetta l'intervallo del primo; dopo l'invio di i, `nextIndex` passa a i+1 e il timer viene ricaricato con l'intervallo di i+1; se non ci sono destinatari `nextIndex` resta invariato e si riprova dopo l'intervallo dello stesso broadcast. `sendNext` avanza e ricarica il timer; `sendIndex` non avanza e non tocca il timer. `setBroadcastText`/`setBroadcastInterval`/`add`/`remove`/cambi ai mondi azzerano il timer (riparte dal prossimo broadcast); le modifiche al suono (`setBroadcastSoundEnabled/Id/Volume/Pitch`) non lo toccano. `broadcastAt` usa i campi `Entry` per testo, suono e log (`Broadcast: testo inviato: '...' (intervallo=Xs, suono=on (...)/off)`); `logLoaded` stampa `(N messaggi, intervalli: 300s, 300s, mondi: ...)`.
- **Comandi** (`BroadcastCommands`): `add <testo...>` (default 300 s + ding), `set <indice> <testo...>`, `remove <indice>`, `interval <indice> <secondi>`, `sound <indice> [on|off|set <suono>|volume <v>|pitch <v>]` (`sound <indice>` senza suffisso mostra lo stato; `set` con `IdentifierArgument` + registro, `volume`/`pitch` con `DoubleArgumentType`), `worlds all|add|remove`, `send [indice]`, `list` (`[i] (Xs) testo` + riga indentata `Suono di notifica: ...`). `BroadcastManager.broadcast(i)` restituisce l'`Entry` 1-based o `null`; `AdminStatus`/`Result` invariati (`INVALID_INDEX` per indici fuori range in ogni comando). `/utils info` mostra `broadcast=on (N messaggi)`; help aggiornato con le nuove sintassi (`interval <indice> <secondi>`, `sound <indice> [...]`).
- **Messaggi IT/EN**: `broadcast.list.header` (stato, mondi, numero broadcast), `broadcast.list.entry` (`[%s] (%ss) %s`), `broadcast.sound.show` (stato suono di #i), `broadcast.interval.ok` (`Intervallo del broadcast #%s impostato a %s secondi.`), `broadcast.sound.on.ok/off.ok/alreadyOn/alreadyOff/set.ok/volume.ok/pitch.ok` (tutti con `#indice`), `utils.help.admin.broadcast`, `utils.info.features` (`broadcast=%s (%s messaggi)`).
- **Verifica**: dettagli e test in `VERIFICHE_TECNICHE.md` §29.
- **Formati durata (0.21.0)**: `MAX_INTERVAL_SECONDS` portato da 86400 a 604800 (7 giorni); `intervalSeconds` (nuovo formato e migrazione legacy) accetta anche stringhe durata (`"15m"`, `"1d"`, `"1h 30m"`) tramite `DurationParser`; il comando `/utils broadcast interval <indice> <durata>` usa `StringArgumentType.string()` + `DurationParser` con validazione 5..604800 e messaggio `broadcast.err.interval` aggiornato; il file continua a essere scritto con secondi numerici. Vedi §23.

## 22. Sicurezza dei permessi: identità del chiamante e anti-escalation (0.18.0)

### 22.1 Modello di fiducia

- **Sorgenti fidate**: console, RCON e command block (permesso del command source ≥ OP level 2, `Permissions.COMMANDS_GAMEMASTER`); il personale con OP level 2+ (amministratore per progetto); i provider permessi esterni configurati dall'admin (`PermissionAPI` su NeoForge, LuckPerms via `fabric-permissions-api` su Fabric).
- **Chiamante player**: ogni controllo di permesso basato su comando deve usare il player che ha **originato** il comando. Catena: gruppo interno (principale + aggiuntivi, match esatto del nome nodo) → OP level 2 del player → provider esterno → `false` (fail-closed).
- **Dati player**: gruppo (`serverwelcome:group`), gruppi aggiuntivi (`serverwelcome:addon_groups`), squilibri/economia, case, ecc. sono salvati solo lato server (NeoForge `PlayerPersisted`, Fabric Data Attachment `serverwelcome:persisted` non sincronizzato col client) e scritti esclusivamente da comandi admin o dalla logica server; il client non può modificarli. Id di gruppo sconosciuti o non più definiti non concedono nulla (`InternalGroups.storedGroup` vuoto / addon ignorati).

### 22.2 Vulnerabilità individuata e correzione: entity spoofing con `execute as`

- **Problema**: i controlli usavano `CommandSourceStack#getPlayer()`, che restituisce l'`entity` corrente dello stack. `/execute as <player> run <comando>` crea un nuovo stack con `withEntity(target)`: `getEntity()`/`getPlayer()`/`getTextName()` diventano quelli del target, mentre `source` e `permissions` restano quelli del chiamante originale. Se un chiamante non-admin riusciva a eseguire `/execute` (in vanilla richiede OP level 2, `ExecuteCommand.register` usa `Commands.LEVEL_GAMEMASTERS`; altri mod/plugin potrebbero concederlo diversamente), poteva far valutare i permessi di `canAdmin`, `PlayerPermissions.has` e `WarpsCommands.canManageFromSource` sull'entity sostituita (es. un admin) invece che su di sé.
- **Verifica su 1.21.11** (`javap` sul jar named): `CommandSourceStack` ha `private final CommandSource source`; `withEntity` copia `source`, `permissions` e il resto dal stack originale cambiando solo entity/textName/displayName; `ServerPlayer` non implementa `CommandSource` ma ha `private final CommandSource commandSource` inizializzato nel costruttore a un'istanza interna (`ServerPlayer$3`) e esposto da `public CommandSource commandSource()`; `ServerPlayer#createCommandSourceStack()` usa proprio `commandSource()` come `source`; `ServerPlayer#commandSource()` è pubblico.
- **`PermissionManager.callerPlayer(CommandSourceStack)`** (identico nei due loader):
  1. legge il campo `source` originale con il Mixin accessor `CommandSourceStackAccessor` (`@Accessor("source")`; su Fabric rimappato a `field_9819` nel jar di produzione, su NeoForge runtime Mojang-named);
  2. `resolveCaller`: se `source` è già un `ServerPlayer` lo usa; altrimenti scorre `server.getPlayerList().getPlayers()` e restituisce il player per cui `player.commandSource() == original` (confronto per identità: l'istanza è unica per player e non falsificabile);
  3. se nessun player corrisponde (console, RCON, command block, funzioni, altre sorgenti) restituisce `null`;
  4. in caso di eccezione (`RuntimeException | LinkageError`) logga un WARN e restituisce `null` (fail-closed).
  Con `integration.debug = true` logga `Chiamante comando: player=<x> (entity=<y>)` oppure `sorgente non-player (entity=<y>)`.
- **Punti di applicazione**:
  - `ServerWelcomeCommands.canAdmin(CommandSourceStack)`: se `callerPlayer` restituisce un player → `PermissionManager.canAdmin(caller)`; altrimenti → `source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)`. Usato da tutti i nodi admin `/utils` (`requires(canAdmin)`/`adminGate`), da `/utils help` e dal caricamento dinamico.
  - `PlayerPermissions.has(CommandSourceStack, PermissionNode)`: stesso schema per tutti i comandi Player Management e relativi `.others`.
  - `WarpsCommands.canManageFromSource`: per un player → `WarpManager.canManage(caller)`; altrimenti → permesso del command source.
  - Gli altri usi di `source.getPlayer()` nei comandi (feedback/suoni, posizione per `/sethome`, `/setwarp`, attore di `/feed` senza argomento su richiesta di console/`execute as`) non decidono i permessi; i callback ri-controllano comunque i permessi con `PlayerPermissions.has`/`canUseOthers` rivalutati sul chiamante reale.
- **NeoForge Mixin**: `src/main/java/com/serverwelcome/mixin/CommandSourceStackAccessor.java`, `src/main/resources/serverwelcome.mixins.json` (`required: true`, `package com.serverwelcome.mixin`, `mixins: ["CommandSourceStackAccessor"]`), dichiarato in `neoforge.mods.toml` con `[[mixins]] config = "serverwelcome.mixins.json"` (meccanismo FML loader 10, verificato su `ModFileParser$MixinConfig` e sul `neoforge.mods.toml` di NeoForge 21.11.42; Sponge Mixin è già nel compile classpath tramite `net.fabricmc:sponge-mixin:0.16.5+mixin.0.8.7`). Su Fabric lo stesso accessor è nel `serverwelcome.mixins.json` esistente (4 mixin).

### 22.3 Audit degli altri punti di autorizzazione

- **Albero `/utils`**: `help` e `info` pubblici; `reload` con `requires(canAdmin)`; `module` e `player` con `requires(canAdmin)`; `welcome`, `prefix`, `group`, `interaction`, `economy`, `warp`, `kit`, `broadcast` con `adminGate(module)` = `canAdmin && ModuleManager.isEnabled(module)` (Brigadier valuta `requires` anche sui nodi padre, lato server, a ogni parsing: non aggirabile dal client). `module enable|disable` e `player enable|disable` restano disponibili agli admin anche con i moduli spenti per poterli riattivare.
- **Comandi pubblici**: `/balance` (l'argomento `<player>` richiede `canAdmin`), `/serverkits` (solo shop/list/claim/buy del giocatore; kit permanenti non sbloccati e kit singoli non riscattabili con `claim`, addebito con controllo saldo), `/shop` (offerte del catalogo, acquisto server-side), `/sethome|/home|/delhome|/homes` (solo i propri dati, player-only), `/warp|/warps` (`warps.use`/gestione se `defaultAvailable=false`), `/tpa|/tpaccept|/tpdeny|/tpcancel` (richieste validate per mittente/destinatario), `/utils broadcast sound` ecc. sotto adminGate.
- **Player Management**: `/feed`, `/heal`, `/fly`, `/god`, `/enderchest`, `/ping`, `/playtime` con permesso base per sé e `.others` indipendente per l'argomento `<player>`; `/invsee`, `/trash`, `/workbench`, `/hat`, `/repair` (`/repair all` richiede `repair.all` + `repairAllEnabled`); ogni callback ri-verifica i permessi con `PlayerPermissions.has` (ora sul chiamante reale) e il modulo/flag attivo.
- **Nomi e input**: gruppi (`[a-z0-9_-]{1,32}`), permessi (`[A-Za-z0-9_.:-]{1,128}`), dimensioni e suoni (`IdentifierArgument` + registro), offerte/kit/warp validati contro config; nessuna wildcard nei permessi interni.
- **Nessuna registrazione lato client, nessun payload di rete non-optional**: il client non può alterare dati o permessi; un client senza mod si connette ma non ha alcun canale per inviare richieste alla mod oltre ai comandi vanilla filtrati dal server.

### 22.4 Test (NeoForge 0.18.0 e Fabric 0.18.0 + client reali, `debug=true` durante i test poi `debug=false`)

- **NeoForge**: log `Mixing CommandSourceStackAccessor from serverwelcome.mixins.json into net.minecraft.commands.CommandSourceStack`. Dev deoppato + `member` (OP 0) da chat: `/utils broadcast list|sound off`, `/utils reload`, `/utils group set Dev admin`, `/utils module disable broadcast`, `/utils player disable` → `Incorrect argument for command`; `/feed`, `/fly`, `/god`, `/setwarp evil` → `Unknown or incomplete command`; log `Chiamante comando: player=Dev (entity=Dev)` + `Permesso serverwelcome.admin per Dev: PermissionAPI -> false`; il tentativo `sound off` non cambia il suono. RCON `execute as Dev run utils help` con Dev member → sezione `Admin commands` presente e log `Chiamante comando: sorgente non-player (entity=Dev)`; `execute as Dev run utils broadcast list|utils reload|feed Dev|setwarp securitytest` ok (warp poi eliminato). Dev deoppato + gruppo `admin` (OP 0) da chat: `/utils broadcast list`, `/utils help` (admin), `/setwarp secwarp`, `/delwarp secwarp` ok con log `Chiamante comando: player=Dev (entity=Dev)` + `concesso dal gruppo interno 'admin'`. Dev `member` OP 0 + `serverutils.feed` → `/feed` ok; rimosso → negato. Ripristino `admin`+`vip`, `op Dev`, `debug=false`.
- **Fabric**: stessi risultati (accessor rimappato a `field_9819` nel jar): Dev deoppato + `member` OP 0 da chat → comandi admin/player negati con log `Chiamante comando: player=Dev (entity=Dev)` e `PermissionAPI -> false`; RCON `execute as Dev run utils help` con Dev member → sezione admin presente e log `sorgente non-player (entity=Rcon)`; Dev deoppato + `admin` (OP 0) da chat → `/utils broadcast list`, `/setwarp secwarp`, `/delwarp secwarp` ok; `/feed` con `serverutils.feed` su `member` OP 0 ok, rimosso → negato; ripristino `admin`+`vip`, `op Dev`, `debug=false`, stato pulito.
- **Limiti del test**: non è stato possibile eseguire `/execute` come player non-OP reale (in vanilla richiede OP level 2); la correttezza del chiamante è verificata in entrambe le direzioni: chat player → `player=Dev` anche con entity=Dev, e `execute as Dev` da RCON → `sorgente non-player (entity=Dev)` (legge il `source` originale, non l'entity). OP level 2+ resta admin per progetto.

## 23. Formati durata (0.21.0, NeoForge + Fabric)

- **Richiesta**: poter impostare cooldown e intervalli anche in giorni e minuti, con sintassi breve `1s` (secondi), `1m` (minuti), `1d` (giorni), e in generale `h` (ore), mantenendo i secondi interi per compatibilità.
- **Utility condivisa** `util/DurationParser` (identica su NeoForge e Fabric):
  - `parse(String) → OptionalLong` (secondi): numero intero senza unità = secondi; altrimenti una o più componenti `<intero><unità>` separate anche senza spazi o con spazi (`1d`, `30m`, `2h`, `1d12h`, `1h 30m`); unità `s`=1, `m`=60, `h`=3600, `d`=86400 (maiuscole/minuscole indifferenti); decimali, unità sconosciute, valori negativi, testo vuoto e overflow → vuoto;
  - `format(long)` per etichette compatte (`1d 12h 30m 5s`, `0s`); `EXAMPLES = ["30s","5m","15m","1h","1d"]` usato come suggerimento nei comandi.
- **Comandi interessati** (tutti con argomento `<durata>` di tipo `StringArgumentType.string()`, suggerimenti `EXAMPLES`, messaggio d'errore aggiornato con esempi; i valori restano memorizzati e mostrati in secondi):
  - `/utils kit cooldown <id> <durata>`: range 0..604800 (0 = nessun cooldown); errore `kit.err.invalidCooldown` con il massimo; `KitManager.setCooldown` continua a ricevere secondi interi;
  - `/utils broadcast interval <indice> <durata>`: range 5..604800 (max alzato da 86400 a 604800 = 7 giorni); errore `broadcast.err.interval` con min e max;
  - `/utils economy interval <durata>`: range 0..604800 (max alzato da 86400 a 604800; nuovo `ServerWelcomeConfig.ECONOMY_PLAYTIME_INTERVAL_MAX_SECONDS = 604800`, usato anche nel limite di `playtimeRewardIntervalSeconds`); errore `economy.err.interval` con il massimo.
- **File di configurazione**: `serverwelcome-kits.toml` (`cooldownSeconds`) e `serverwelcome-broadcasts.toml` (`intervalSeconds`, anche nel ramo di migrazione 0.16-0.18) accettano sia un numero (secondi, comportamento precedente) sia una stringa durata (`"30s"`, `"15m"`, `"2h"`, `"1d"`, `"1h 30m"`). Stringa non valida o fuori range → valore di default con avviso in console (`... non valido (usa secondi oppure s/m/h/d): uso ...` / `... fuori intervallo (5..604800): uso ...`). La scrittura resta numerica in secondi. I campi numerici di `serverwelcome-common.toml` (es. cooldown teleportazione) restano interi in secondi perché gestiti da `ModConfigSpec`/`TomlConfigSpec`.
- **Messaggi IT/EN**: aggiornati `kit.err.invalidCooldown`, `broadcast.err.interval`, nuovo `economy.err.interval`, `utils.help.admin.broadcast` (`interval <indice> <durata>`); i messaggi di successo continuano a riportare i secondi (`60 secondi`, `120 secondi`, ...). Test e dettagli in `VERIFICHE_TECNICHE.md` §31.

## 24. Modulo ShortCommands — comandi abbreviati per i comandi più usati (0.22.0, NeoForge + Fabric)

- **Modulo**: nuova costante `ModuleId.SHORT_COMMANDS("shortcommands")` (13° modulo, di primo livello, nessuna dipendenza, senza flag legacy in `serverwelcome-common.toml`: come `kits`, `isActive` coincide con `isEnabled`). `ModulesConfig` aggiunge la descrizione per il file `serverwelcome-modules.toml`; un file esistente senza la chiave viene migrato automaticamente con l'avviso `modulo 'shortcommands' mancante in [modules]: aggiunto con true`. `Messages` aggiunge `module.name.shortcommands = "ShortCommands"`.
- **Classe** `command/ShortCommands` (identica su NeoForge e Fabric): `register(CommandDispatcher<CommandSourceStack>)` registra i literal `/day`, `/night`, `/creative`, `/survival`, `/adventure`, `/spectator`. Tutti hanno la condizione `GATE = source -> ModuleManager.isEnabled(ModuleId.SHORT_COMMANDS) && ServerWelcomeCommands.canAdmin(source)`: il controllo riusa `canAdmin` (reso `public`, stessa logica di sicurezza della 0.18.0: `PermissionManager.callerPlayer` per i player, permesso del command source per console/RCON/command block, fail-closed). Con il modulo disattivato i comandi non sono nell'albero per nessuno (admin inclusi) e il toggle del modulo reinvia subito l'albero ai player online (`ModuleCommands.refreshCommandTrees`).
- **`/day` e `/night`**: `source.getLevel().setDayTime(1000L)` / `setDayTime(13000L)` (stessi valori di `/time set day`/`night`); funzionano nella dimensione del chiamante (anche con `execute in <dimensione>`), da player o da console/RCON; nessun dato salvato.
- **`/creative`, `/survival`, `/adventure`, `/spectator [player]`**: senza argomento usano `source.getPlayer()` (da console senza argomento → messaggio `short.err.playerOnly`); con `[player]` (`EntityArgument.player()`) funzionano anche da console/RCON. Chiamano `ServerPlayer.setGameMode(GameType)`; messaggio al chiamante `short.gamemode.self` o `short.gamemode.other` e, se il destinatario è un altro player, anche `short.gamemode.target` nella lingua del destinatario (nomi modalità `short.gamemode.creative/survival/adventure/spectator` IT/EN).
- **Messaggi e help**: chiavi `short.*` in `text/Messages`; `/utils help` aggiunge `utils.help.admin.shortcommands` quando il modulo è attivo (`/day | /night | /creative | /survival | /adventure | /spectator [player]`). `/utils info` elenca `shortcommands=on` tra i moduli (13/13) e `/utils module list` mostra `shortcommands (ShortCommands)`.
- **Registrazione**: `ShortCommands.register(dispatcher)` è chiamato da `ServerWelcomeCommands.register` dopo i comandi Player Management, su entrambi i loader (stesso albero comandi). Nessuna configurazione o dato player nuovo. Dettagli e test in `VERIFICHE_TECNICHE.md` §32.

## 25. Modulo `spawn` — spawn del server avanzato (0.23.0, NeoForge + Fabric)

- **Modulo**: nuova costante `ModuleId.SPAWN("spawn")` (14° modulo, di primo livello, nessuna dipendenza, senza flag legacy in `serverwelcome-common.toml`: come `kits`/`shortcommands`, `isActive` coincide con `isEnabled`). `ModulesConfig` aggiunge la descrizione per `serverwelcome-modules.toml`; un file esistente senza la chiave viene migrato automaticamente con l'avviso `modulo 'spawn' mancante in [modules]: aggiunto con true`. `Messages` aggiunge `module.name.spawn = "Spawn"`.
- **Dati** (`config/serverwelcome-spawn.toml`, classe `spawn/SpawnConfig`, stesso formato su NeoForge e Fabric): `active` (boolean, `false` alla creazione), `world` (id dimensione, default `minecraft:overworld`), `x`, `y`, `z` (interi, blocco), `yaw`, `pitch` (float). `loadOrCreate` crea il file con `active = false` se assente e tollera valori mancanti/non validi con avvisi (`active: atteso true/false, uso false`, `world non valido '...': uso ...`, `x: atteso un numero intero, uso ...`); `save` riscrive il file con header commentato.
- **`spawn/SpawnManager`** (`ConfigManager.initialize()` chiama `SpawnManager.initialize()`, `/utils reload` chiama `SpawnManager.reloadFromDisk()` con gli altri file; percorso `FMLPaths.CONFIGDIR` su NeoForge, `ServerContext.configDir()` su Fabric):
  - `setSpawn(ServerPlayer target)`: legge `BlockPos pos = target.blockPosition()` (blocco esatto dei piedi del player, `floor` di x/y/z) e `yaw`/`pitch` del player, crea `SpawnConfig.SpawnData(true, livello.dimension().identifier(), pos.getX(), pos.getY(), pos.getZ(), yaw, pitch)`, salva il file e chiama `applyToWorld`: `server.setRespawnData(LevelData.RespawnData.of(level.dimension(), pos, yaw, pitch))` sulla dimensione del player. `MinecraftServer.setRespawnData` (vanilla 1.21.11) scrive `worldData.overworldData().setSpawn(respawnData)` (persistito in `level.dat`), invia `ClientboundSetDefaultSpawnPositionPacket` a tutti i player e aggiorna `effectiveRespawnData`: anche il rispawn dopo la morte senza letto/ancora usa la nuova posizione;
  - `teleportToSpawn(ServerPlayer player)`: legge lo `SpawnData` corrente, risolve il `ServerLevel` della dimensione con `server.getLevel(ResourceKey.create(Registries.DIMENSION, world))` e chiama `player.teleportTo(level, x + 0.5, y, z + 0.5, Set.of(), yaw, pitch, true)` (centro del blocco dello spawn, rotazione salvata). Restituisce `false` se la dimensione non è caricata o il teletrasporto non riesce;
  - `onPlayerLoggedIn(ServerPlayer player)`: se `ModuleManager.isActive(ModuleId.SPAWN)` e `spawn.active()` → `teleportToSpawn(player)` (try/catch con log errore). Su NeoForge il listener è `SpawnManager::onPlayerLoggedInEvent` (`PlayerEvent.PlayerLoggedInEvent`, registrato in `ServerWelcomeMod`); su Fabric è chiamato in `ServerPlayConnectionEvents.JOIN` subito dopo `JoinScheduler.onPlayerLoggedIn(player)`. Con `active = false` (spawn mai impostato con `/utils setspawn`) il join resta vanilla;
  - `spawn()` / `isSet()` per diagnostica; `describe()` per i log (`attivo`/`non impostato` + coordinate + rotazione).
- **Comando `/utils setspawn [player]`** (in `ServerWelcomeCommands.buildRoot`, condizione `adminGate(ModuleId.SPAWN)` = `canAdmin` + modulo attivo): il literal ha `executes` (senza argomento: `source.getPlayer()`, da console/RCON → `spawn.err.playerOnly`) e il figlio `player` (`EntityArgument.player()`: usa quel player, funziona anche da console). `setSpawn(context, target)` ricontrolla il modulo, chiama `SpawnManager.setSpawn(target)`, risponde `spawn.set.ok` con `(x, y, z)`, dimensione e nome del player, e logga `Comando setspawn di <source>: spawn impostato su (x, y, z) in <dimensione> (posizione di <player>)`.
- **Messaggi e help**: chiavi `spawn.set.ok`, `spawn.err.playerOnly`, `spawn.err.failed` (IT/EN); `utils.help.admin.setspawn` aggiunta a `/utils help` quando il modulo è attivo; `/utils info` aggiunge `spawn=%s` alla riga Funzioni e include `spawn=on/off` tra i moduli (14/14); `utils.info.features` aggiornato su entrambi i loader.
- **Disattivazione**: `ModuleCommands.applyEffects` non richiede azioni particolari per `spawn` (nessuno stato runtime da azzerare): il toggle salva `serverwelcome-modules.toml`, aggiorna l'albero comandi dei player online (il comando sparisce) e `onPlayerLoggedIn` non teletrasporta più; file e spawn della world restano invariati. Dettagli e test in `VERIFICHE_TECNICHE.md` §35.

## 26. `perms/PermissionAdvisor` — suggerimenti permessi da plugin/mod rilevati (0.23.0, NeoForge + Fabric)

- **Obiettivo**: facilitare `/utils group perm add|remove <gruppo> <permesso>` mostrando nei suggerimenti Tab (cliccabili in chat) anche i permessi dei plugin/mod più usati realmente presenti sul server, senza doverli ricordare o copiare a mano.
- **Catalogo** (`record Entry(String name, List<String> pluginNames, List<String> modIds, List<String> permissions)`, lista statica `CATALOG`): LuckPerms (plugin `LuckPerms`, mod `luckperms`, 25 nodi `luckperms.*`), EssentialsX (plugin `Essentials`/`EssentialsX`), WorldEdit (plugin `WorldEdit`, mod `worldedit`), WorldGuard (plugin `WorldGuard`, mod `worldguard`), Vault (plugin `Vault`, nessun nodo proprio), CoreProtect, GriefPrevention, CMI, PlaceholderAPI, Dynmap (plugin `dynmap`/`Dynmap`), FTB Chunks (mod `ftbchunks`: `ftbchunks.max_claimed`, `ftbchunks.max_force_loaded`, `ftbchunks.chunk_load_offline`, `ftbchunks.no_wilderness`), FTB Ranks (mod `ftbranks`: `command.ftbranks`, `ftbranks.admin`).
- **Rilevamento** (rifatto a ogni chiamata, senza cache: pochi controlli, funziona anche se i plugin vengono caricati dopo la mod):
  - mod: `ModList.get().isLoaded(modId)` su NeoForge, `FabricLoader.getInstance().isModLoaded(modId)` su Fabric (try/catch `RuntimeException | LinkageError`);
  - plugin Bukkit/Spigot/Paper (server ibridi tipo ArcLight): reflection su `org.bukkit.Bukkit` → `getServer().getPluginManager().getPlugin(nome)` e, se disponibile, `isPluginEnabled(nome)`; qualunque `Throwable` (incluso `ClassNotFoundException` su NeoForge/Fabric puro) → `false` senza errori.
- **API**: `detectedEntries()`, `detectedPermissions()` (unione senza duplicati in ordine di catalogo), `suggestions(List<String> base)` (prima i nodi interni di Server Utils, poi i permessi rilevati, senza duplicati), `logDetected()`.
- **Integrazione nei comandi** (`ServerWelcomeCommands`): `PERMISSION_CANDIDATES` resta la base interna (4 nodi `serverwelcome.*` + 20 nodi `serverutils.*` da `PlayerPermissions.all()`); il provider `PERMISSION_SUGGESTIONS` usato da `perm add` e `perm remove` chiama `PermissionAdvisor.suggestions(PERMISSION_CANDIDATES)` a ogni richiesta di Tab. Il client filtra i suggerimenti in base a quanto digitato (es. `luckperms.` → solo i nodi LuckPerms).
- **Log all'avvio**: su NeoForge `NeoForge.EVENT_BUS.addListener(PermissionAdvisor::onServerStarted)` (`ServerStartedEvent`), su Fabric `PermissionAdvisor.logDetected()` in `ServerLifecycleEvents.SERVER_STARTED`: `Suggerimenti permessi: rilevati N plugin/mod del catalogo: <nomi> (M permessi suggeriti in /utils group perm add|remove)` oppure `Suggerimenti permessi: nessun plugin/mod del catalogo rilevato (restano i soli nodi di Server Utils)`.
- **Nessun nuovo modulo/config/dato player**: la funzione è sempre attiva come parte dei comandi gruppo; non modifica file né permessi, aggiunge solo voci ai suggerimenti. Dettagli e test in `VERIFICHE_TECNICHE.md` §35.

## 27. Modulo `clearlag` — pulizia periodica dei drop a terra (0.24.0, NeoForge + Fabric)

- **Modulo**: nuova costante `ModuleId.CLEARLAG("clearlag")` (15° modulo, di primo livello, nessuna dipendenza, attivo di default). `ModulesConfig.DESCRIPTIONS` aggiunge la descrizione per `serverwelcome-modules.toml`; un file esistente senza la chiave viene migrato automaticamente con l'avviso `modulo 'clearlag' mancante in [modules]: aggiunto con true`. `Messages` aggiunge `module.name.clearlag = "ClearLag"`.
- **Doppio interruttore**: `ModuleManager.isActive(ModuleId.CLEARLAG)` restituisce `isEnabled(CLEARLAG) && ClearLagManager.isEnabled()`, dove `ClearLagManager.isEnabled()` legge `enabled` da `serverwelcome-clearlag.toml` (nessun flag in `serverwelcome-common.toml`). Quindi il modulo spento in `serverwelcome-modules.toml` blocca timer e comandi; `enabled = false` nel file dedicato sospende solo la pulizia automatica (timer fermo, `clearlag=off` nella riga Funzioni di `/utils info`, comando manuale `now` disponibile). `ConfigManager.initialize()` chiama `ClearLagManager.initialize()` dopo spawn/broadcast; `ConfigManager.reloadFromDisk()` chiama `ClearLagManager.reloadFromDisk()` e aggiunge gli avvisi a quelli del reload; il log di reload aggiunge `clearlag=on|off`.
- **Timer**: su NeoForge `ServerWelcomeMod` registra `NeoForge.EVENT_BUS.addListener(ClearLagManager::onServerTickEvent)` (`ServerTickEvent.Post` → `onServerTick(server)`); su Fabric `ServerTickEvents.END_SERVER_TICK.register(server -> ClearLagManager.onServerTick(server))`. Il timer vive sul thread server ed è a tick (`TICKS_PER_SECOND = 20`): `ticksRemaining` (inizializzato a `intervalSeconds * 20`; `-1` = da inizializzare) e `warningSent` (booleano, un avviso per ciclo). Ogni tick:
  - se `!ModuleManager.isActive(CLEARLAG)` → `resetTimer()` e return;
  - se `warningEnabled && !warningSent && remaining > 0` e `remaining <= warningSeconds * 20` → `warningSent = true`, `broadcastWarning(server, snapshot, secondi arrotondati per eccesso)` (invia `warningText` con `{seconds}`/`{server}` ai soli player nei mondi gestiti; log info `ClearLag: avviso di pulizia inviato a N player (Xs alla pulizia)` solo se `N > 0`, altrimenti solo debug);
  - decrementa `remaining`: se ancora `> 0` salva `ticksRemaining` e return; allo scadere reimposta `ticksRemaining = intervalSeconds * 20`, `warningSent = false` e chiama `performCleanup(server, snapshot, true)` con log `ClearLag (automatica): ...`.
  - Se l'anticipo dell'avviso è ≥ intervallo, dopo il reset del ciclo il tick successivo trova già `remaining <= warningTicks` e invia l'avviso con i secondi effettivi mancanti (una sola volta). Le modifiche a `intervalSeconds`, `enabled` e al ricaricamento chiamano `resetTimer()` (intervallo pieno); `warningEnabled`/`warningSeconds` resettano solo `warningSent`.
- **Configurazione** (`clearlag/ClearLagConfig`, file `config/serverwelcome-clearlag.toml`, stessa classe su entrambi i loader):
  - record `Data(boolean enabled, int intervalSeconds, boolean warningEnabled, int warningSeconds, String warningText, boolean cleanupMessageEnabled, String cleanupMessageText, int minAgeSeconds, List<String> excludedItems, List<String> worlds)` con metodi `with*` immutabili e `cleansAllWorlds()`;
  - costanti: `DEFAULT_ENABLED=true`, `DEFAULT_INTERVAL_SECONDS=300` (`MIN_INTERVAL_SECONDS=5`, `MAX_INTERVAL_SECONDS=604800`), `DEFAULT_WARNING_ENABLED=true`, `DEFAULT_WARNING_SECONDS=10` (`MIN_WARNING_SECONDS=1`, `MAX_WARNING_SECONDS=3600`), `DEFAULT_CLEANUP_MESSAGE_ENABLED=true`, `DEFAULT_MIN_AGE_SECONDS=0` (`MIN_AGE_SECONDS=0`, `MAX_AGE_SECONDS=86400`), `MAX_TEXT_LENGTH=512`, `MAX_EXCLUDED_ITEMS=200`, `ALL_WORLDS="*"`; testi predefiniti `&e[ClearLag] &fI drop a terra verranno rimossi tra &c{seconds} &fsecondi!` e `&a[ClearLag] &fRimossi &e{count} &fdrop dal terreno.`;
  - `loadOrCreate(file)`: se assente crea il file con i default (`LoadResult(created=true)`), altrimenti legge con `TomlParser`; `readBoolean`, `readSeconds` (numero oppure stringa via `DurationParser.parse`, range min..max, fallback + avviso `[serverwelcome-clearlag.toml] ...`), `readText` (stringa non vuota, senza `\n`/`\r`, max 512, altrimenti default + avviso), `loadExcluded` (lista di stringhe → `ClearLagRules.normalizePattern`, duplicati ignorati, voci non valide ignorate con avviso, limite 200 con avviso sulle voci in eccesso), `loadWorlds` (assente → `["*"]`; se contiene `"*"` vince su tutto; stringhe validate con `Identifier.tryParse`; vuoto/nessuna valida → `["*"]` con avviso);
  - `save(file, data)` riscrive header commentato + campi in formato canonico (stringhe con escape TOML di `"`, `\`, caratteri di controllo).
- **Regole pure** (`clearlag/ClearLagRules`, identiche su NeoForge e Fabric): `normalizePattern(raw)` (trim + minuscolo; `#` + `Identifier` per i tag; wildcard con caratteri `[a-z0-9/._*:-]`; ID con `Identifier` → namespace `minecraft:` implicito), `patternExists(normalized)` (ID presente in `BuiltInRegistries.ITEM`, tag presente in `BuiltInRegistries.ITEM.getTags()`; wildcard sempre `true`), `matchesItem(stack, patterns)` (tag via `stack.is(TagKey.create(Registries.ITEM, id))`; wildcard: se il pattern contiene `:` confronta `itemId.toString()`, altrimenti `itemId.getPath()` con match glob `^...$` dove `*` = `.*` e il resto è quotato; ID esatto con `itemId.toString().equals(pattern)`).
- **`clearlag/ClearLagManager`** (unica differenza tra loader: `ensurePath()` usa `FMLPaths.CONFIGDIR` su NeoForge e `ServerContext.configDir()` su Fabric; per il resto identico):
  - stato statico `volatile`: `data` (default), `ticksRemaining`, `warningSent`, statistiche ultima pulizia (`lastCleanupMillis`, `lastRemoved`, `lastExcluded`, `lastTooRecent`); `initialize()` azzera le statistiche, carica/crea il file, logga `ClearLag caricate: ...`; `reloadFromDisk()` in caso di eccezione logga `Reload ClearLag fallita (...): mantengo le impostazioni precedenti (...)`;
  - `performCleanup(server, snapshot, announce)`: per ogni `ServerLevel` di `server.getAllLevels()` accettato da `acceptsWorld` (`worlds.contains("*") || worlds.contains(dimensione)`), incrementa `worldsScanned`, scorre `level.getAllEntities()`, considera solo `ItemEntity` non rimosse con stack non vuoto: se `ClearLagRules.matchesItem` → `excluded++` e resta; se `minAgeSeconds > 0 && item.getAge() < minAgeSeconds * 20` → `tooRecent++` e resta; altrimenti aggiunge a `toRemove` e a fine mondo chiama `discard()` (con controllo `isRemoved()`) contando `removed`. Se `announce && cleanupMessageEnabled`, costruisce il componente con `cleanupMessageText` e `{count}` (più `{server}` da `ServerWelcomeConfig.WELCOME_SERVER_NAME`) e lo invia con `player.sendSystemMessage` ai soli player nei mondi accettati, contando `notified`. Aggiorna le statistiche dell'ultima pulizia e restituisce `CleanupResult(removed, excluded, tooRecent, worldsScanned, notifiedPlayers)`;
  - `buildComponent(raw, placeholders)`: `TextParser.applyPlaceholders` + `TextParser.parseLegacy` (colori `&`/`§`), con `{server}` sempre risolto se la config comune è caricata;
  - `cleanupNow(server)`: esegue `performCleanup(server, data, true)`, `resetTimer()`, log `ClearLag (manuale): ...` e restituisce il risultato; `logCleanup(kind, result)` logga info se `removed > 0`, altrimenti solo debug;
  - mutatori sincronizzati usati dai comandi (`setEnabled`, `setInterval`, `setWarningEnabled`, `setWarningSeconds`, `setWarningText`, `setCleanupMessageEnabled`, `setCleanupMessageText`, `setMinAge`, `addExcluded`, `removeExcluded`, `worldsAll`, `worldsAdd`, `worldsRemove`): validano l'input, salvano il file prima di aggiornare lo stato in memoria (`saveState`, in caso di errore `SAVE_FAILED`), aggiornano il timer/segnale di avviso quando serve e loggano la modifica. `worldsAdd` da `*` sostituisce con la sola dimensione indicata; `worldsRemove` con `*` restituisce `ALL_WORLDS`, mentre rimuovendo l'ultima dimensione reinserisce `*`. `Result(AdminStatus, value)` con stati `OK`, `ALREADY`, `EMPTY_TEXT`, `INVALID_TEXT`, `TOO_LONG`, `INVALID_INTERVAL`, `INVALID_WARNING_SECONDS`, `INVALID_MIN_AGE`, `INVALID_PATTERN`, `UNKNOWN_ITEM`, `MAX_EXCLUDED`, `NOT_FOUND`, `INVALID_WORLD`, `ALL_WORLDS`, `WORLD_NOT_FOUND`, `SAVE_FAILED`;
  - `secondsUntilCleanup()`: secondi arrotondati per eccesso dai tick rimanenti (usato da `status` e da `now` per indicare la prossima pulizia).
- **Comandi** (`command/ClearLagCommands`, identico su NeoForge e Fabric): `adminNode()` registrato in `ServerWelcomeCommands.buildRoot` con `adminGate(ModuleId.CLEARLAG)` (permesso admin + modulo attivo) sotto il literal `clearlag`; `executes` senza argomenti = `status`; figli `status`, `list`, `now`, `clear`, `on`, `off`, `interval <durata>`, `warning [on|off|delay <durata>|text <testo...>]`, `message [on|off|text <testo...>]`, `minage <durata>`, `exclude list|add <oggetto...>|remove <oggetto...>`, `worlds all|add <dimensione>|remove <dimensione>`. Argomenti: `StringArgumentType.string()` per durate (con suggerimenti), `greedyString()` per testi e pattern, `IdentifierArgument.id()` per le dimensioni (suggerite da `server.levelKeys()`). Risposte con prefisso `[Server Utils]` e colori (`AQUA` intestazioni/errori di stato, `GREEN` successi, `GRAY` dettagli, `RED` errori, `YELLOW` avviso `worlds remove` con `*`); suoni `SoundService.set/delete/click/error/success`; log debug delle operazioni. `now` ricontrolla `ModuleManager.isEnabled(CLEARLAG)`.
- **Messaggi IT/EN**: blocco `clearlag.*` in `text/Messages` (`status.header/warning/message/minage/excluded/last`, `last.none/value`, `now.ok/messageOn/messageOff`, `state.on/off`, `feature.on/off`, `on/off/alreadyOn/alreadyOff`, `interval.ok`, `warning.*`, `message.*`, `minage.ok`, `err.*`, `exclude.*`, `worlds.*`, `list.worldsAll`); `utils.help.admin.clearlag`; `utils.info.features` con `clearlag=%s` (attivo se `ModuleManager.isActive(CLEARLAG)`). Il conteggio moduli di `/utils info` e `/utils module list` include automaticamente `clearlag` (15/15).
- **Prestazioni e sicurezza**: la scansione avviene solo allo scadere dell'intervallo o su comando admin e visita le entità dei soli mondi accettati (nessuna allocazione persistente oltre alle liste temporanee); i comandi sono sotto `adminGate` con permesso rivalutato sul chiamante reale (stessa infrastruttura della 0.18.0); nessun dato player nuovo, nessun payload di rete, nessuna registrazione lato client. Dettagli e test in `VERIFICHE_TECNICHE.md` §36.

## 28. Aggiornamento automatico `update/UpdateCore` + `update/UpdateManager` (0.25.0, NeoForge + Fabric)

- **Obiettivo**: aggiornare Server Utils con un comando (`/utils update`), senza rimuovere/rimettere a mano il jar; dopo il comando basta riavviare il server. `/utils update check` esegue solo il controllo versione. Comando admin sempre disponibile (`requires(canAdmin)` in `ServerWelcomeCommands.buildRoot`, stessa sicurezza sul chiamante reale della 0.18.0), non legato a moduli; help `utils.help.admin.update`.
- **Separazione**: `update/UpdateCore` (identica su NeoForge e Fabric, solo JDK + Gson, nessun import Minecraft/loader) contiene API GitHub, download, verifica, installazione, script di supporto e pulizia; `update/UpdateManager` (due copie sottili) rileva piattaforma/versione/jar/cartella config e delega a `UpdateCore.perform(Request)`; `ConfigManager.initialize()` chiama `UpdateManager.cleanupOnStart()`.
- **`UpdateCore.Request`**: `apiUrl` (default `https://api.github.com/repos/alezzzzzzzzzzzio/Server-Utils---Minecraft-Mod/releases/latest`), `currentJar` (null in sviluppo), `currentVersion`, `platformName`, `assetSuffix`, `loaderVersion`, `configDir`, `checkOnly`, `log` (`Consumer<String>`). `UpdateCore.Result(Status status, String currentVersion, String latestVersion, String assetName, String detail)` con stati `CHECK_AVAILABLE`, `ALREADY_LATEST`, `UPDATED_APPLIED`, `UPDATED_PENDING`, `PENDING_EXISTS`, `DEV_ENV`, `NETWORK_ERROR`, `RATE_LIMIT`, `HTTP_ERROR`, `INVALID_RELEASE`, `ASSET_NOT_FOUND`, `DOWNLOAD_FAILED`, `TOO_LARGE`, `SIZE_MISMATCH`, `DIGEST_MISMATCH`, `INVALID_JAR`, `IO_ERROR`, `HELPER_FAILED`.
- **Flusso `perform`**:
  1. confronto versioni: `Version.tryParse` (regex `^v?X.Y.Z(?:[-+].*)?$`) per la versione corrente (fallback `0.0.0` se non parsabile), `Version.parseReleaseTag` (solo `^v?X.Y.Z$`) per `tag_name`; se `latest <= current` → `ALREADY_LATEST` (con pulizia di un eventuale marcatore pending già applicato);
  2. chiamata API con `HttpClient` (connect timeout 8 s, richiesta 30 s, redirect `NORMAL`), header `User-Agent: ServerUtils-Updater/<ver>`, `Accept: application/vnd.github+json`, `X-GitHub-Api-Version: 2022-11-28`; risposta max 2 MiB; 403/429 con `X-RateLimit-Remaining: 0` o corpo "rate limit" → `RATE_LIMIT`; altri status ≠ 200 → `HTTP_ERROR` con dettaglio `HTTP <codice> - <estratto>`; `IOException`/`IllegalArgumentException` → `NETWORK_ERROR`; `InterruptedException` → ripristina il flag e `NETWORK_ERROR`;
  3. parsing Gson di `tag_name` e `assets[]` (`name`, `browser_download_url`, `size`, `digest`); asset atteso `serverutils-<latest>-<suffix>.jar`; se assente → `ASSET_NOT_FOUND` con elenco nomi; se `checkOnly` → `CHECK_AVAILABLE`;
  4. marcatore `config/serverwelcome-update/pending-update.txt` (`version`, `asset`, `from`, `target`, `newTarget`, `staged`, `backup`): se presente per una versione > corrente → `PENDING_EXISTS`; se ≤ corrente viene ripulito e si prosegue; se `currentJar` è null/non file `.jar` → `DEV_ENV`;
  5. download in `config/serverwelcome-update/<asset>.part` (`BodyHandlers.ofInputStream`, buffer 8192, limite 10 MiB → `TOO_LARGE`), `MessageDigest` SHA-256 incrementale; status ≠ 200 → `DOWNLOAD_FAILED`; `IOException` → `DOWNLOAD_FAILED`; dimensione API > 0 e diversa → `SIZE_MISMATCH`; `digest` `sha256:<hex>` presente e diverso → `DIGEST_MISMATCH`; in assenza di digest si logga e si prosegue con dimensione+metadati;
  6. `validateJar(file, expectedVersion, suffix, loaderVersion)`: se `suffix` inizia con `fabric` apre `fabric.mod.json` (Gson) e verifica `id == serverwelcome`, `version == expectedVersion`, `environment == server`, `depends.fabricloader` (vincolo `>=X.Y.Z` o `X.Y.Z`) soddisfatto da `loaderVersion`; altrimenti apre `META-INF/neoforge.mods.toml` e verifica `modId` `serverwelcome` (regex multilinea) e `version` uguale a `expectedVersion`; errori → `INVALID_JAR` e file `.part` eliminato;
  7. il file valido viene spostato in `config/serverwelcome-update/<asset>.jar` e si chiama `install(...)`.
- **Installazione (`install`)**:
  - `modsDir = currentJar.getParent()`; `newTarget = modsDir/serverutils-<latest>-<suffix>.jar` (nome canonico, verificato che il parent resti `modsDir`); `backup = currentJar + ".old"`; controllo `Files.isWritable(modsDir)` → altrimenti `IO_ERROR`;
  - copia il file pronto in `modsDir/.serverutils-update-<latest>.tmp`;
  - **diretta**: se `newTarget == currentJar`, `Files.move(tmp, currentJar, REPLACE_EXISTING)`; altrimenti `Files.move(currentJar, backup, REPLACE_EXISTING)`, `Files.move(tmp, newTarget, REPLACE_EXISTING)`, `Files.deleteIfExists(backup)` (in caso di errore sul second move tenta di ripristinare `backup → currentJar`). Su Linux la rinomina di un jar aperto funziona e il vecchio inode resta al processo; il nuovo file ha il nome canonico della nuova versione. Successo → `UPDATED_APPLIED` (rimuove temporaneo e file pronto, log `jar sostituito: ...`);
  - **fallback con script di supporto** (quando la mossa diretta fallisce, tipicamente `AccessDeniedException`/file in uso su Windows): scrive marcatore e script `config/serverwelcome-update/apply-update.ps1` (Windows) o `apply-update.sh` (altri) e avvia il processo in background con `ProcessBuilder` (`powershell.exe -NoProfile -NonInteractive -ExecutionPolicy Bypass -WindowStyle Hidden -File ...` oppure `/bin/sh ...`), argomenti: PID del processo server (`ProcessHandle.current().pid()`), `currentJar`, `staged`, `newTarget`, `backup`, marcatore, `update.log`; stdio redirezionato su `helper-stdio.log`. Attende 800 ms: se il processo è già terminato → `HELPER_FAILED` (marcatore rimosso, dettaglio con exit code e coda dello stdio); altrimenti `UPDATED_PENDING` con `PID <n>, file pronto: <staged>`;
  - **script PowerShell**: `Wait-Process -Id $ServerPid` (attende la fine del server; se il PID non esiste prosegue), `Start-Sleep 400 ms`, poi fino a 60 tentativi ogni 500 ms: se esiste `TargetJar` lo sposta in `BackupJar`, rimuove l'eventuale `NewTarget`, sposta `StagedJar` in `NewTarget`, elimina backup e marcatore; in caso di errore ripristina il backup su `TargetJar`. Scrive `update.log` con data/ora (`In attesa...`, `Tentativo N fallito...`, `Aggiornamento applicato: ...` o `ERRORE: ...`). **Script sh**: attende con `kill -0 $PID` finché il processo è vivo, poi stessa sequenza con `mv -f` e `rm -f`.
- **Pulizia all'avvio (`cleanupOnStart`)**: legge il marcatore; se `version <= currentVersion` logga `aggiornamento alla versione X applicato (in esecuzione Y)` e rimuove marcatore, `staged` e `backup`; se `version > currentVersion` logga avviso `aggiornamento in sospeso alla versione X non applicato ... file pronto: <staged>` e rimuove il marcatore (il file pronto resta per un nuovo `/utils update`); scorre `modsDir` e rimuove `serverutils-*.jar.old` e `.serverutils-update-*.tmp`. Restituisce `CleanupReport(info, warnings)` che `UpdateManager` logga con `LOGGER.info/warn("Aggiornamento: ...")`.
- **`UpdateManager` NeoForge**: `platformName="NeoForge"`, `assetSuffix="neoforge"`, `currentVersion` da `ModList.get().getModContainerById(MOD_ID).getModInfo().getVersion()`, `currentJarPath` da `ModList.get().getModFileById(MOD_ID).getFile().getFilePath()` (null se `!FMLEnvironment.isProduction()`, path non regolare o non `.jar`), `configDir = FMLPaths.CONFIGDIR.get()`.
- **`UpdateManager` Fabric**: `platformName="Fabric"`, `currentVersion = ServerContext.modVersion()`, `loaderVersion = ServerContext.fabricLoaderVersion()`, `assetSuffix = "fabric-loader0.19.2"` se `UpdateCore.isVersionOlderThan(loader, 0, 20, 1)` altrimenti `"fabric"`, `currentJarPath` = primo path `.jar` regolare di `FabricLoader.getModContainer(MOD_ID).getOrigin().getPaths()` (null se `FabricLoader.isDevelopmentEnvironment()`), `configDir = ServerContext.configDir()`.
- **Comando** (`ServerWelcomeCommands.update`): chiama `UpdateManager.update(checkOnly)` sul thread server, traduce `Status` in chiavi `update.*` IT/EN (`update.alreadyLatest`, `update.available`, `update.applied`, `update.pending`, `update.pendingExists`, `update.err.*`), colori (verde successo, oro disponibile, giallo pending già presente, rosso errori) e suoni (`click` per check/already, `success` per installato/pending, `error` per errori); log debug `Comando update (check=...) di ...`. In sviluppo l'installazione risponde `update.err.dev`; `check` funziona comunque.
- **Sicurezza**: HTTPS verso GitHub, verifica crittografica SHA-256 col digest fornito dall'API (quando presente), controllo dimensione e metadati prima di scrivere in `mods/`, nessuna esecuzione di codice scaricato (lo script di supporto è generato localmente e contiene solo comandi di spostamento file), limite 10 MiB sul download, permesso admin sul chiamante reale; nessun token né configurazione aggiuntiva. Dettagli e test in `VERIFICHE_TECNICHE.md` §37.

## 29. Modulo `login` — autenticazione offline-mode, premium Mojang e blocco player non autenticati (0.25.1, NeoForge + Fabric)

- **Modulo**: `ModuleId.LOGIN("login")` (16° modulo, di primo livello, nessuna dipendenza, attivo di default), `ModulesConfig.DESCRIPTIONS` aggiornato, migrazione automatica di `serverwelcome-modules.toml` (`modulo 'login' mancante in [modules]: aggiunto con true`), `module.name.login = "Login"`; `ModuleManager.isActive(LOGIN)` coincide con il modulo attivo (nessun flag legacy). `/utils info` e `/utils module list` includono `login` (16/16).
- **Configurazione** (`login/LoginConfig`, `config/serverwelcome-login.toml`, identica sui due loader): record `Data(minPasswordLength, maxPasswordLength, maxLoginAttempts, lockoutSeconds, loginTimeoutSeconds)`; default 8 / 64 / 5 / 60 / 120; limiti 4..64, 8..128 (se `max < min` → `max = max(min, 64)` con avviso), 1..20, 1..86400, 10..3600; `loadOrCreate` tollerante (valori mancanti → default, non numerici/fuori range → default + avviso `[serverwelcome-login.toml] ...`), `save` canonico con header. File malformato → il chiamante mantiene i valori precedenti.
- **Account** (`login/LoginAccounts`, `config/serverwelcome-login-accounts.toml`, identica): record `Account(name, premium, salt, hash, iterations, lastLoginMillis)` con `hasPassword()` (salt e hash non vuoti), `withPremium`, `withPassword`, `withoutPassword`, `withLastLogin`; `LoginAccounts` immutabile con lookup case-insensitive (`key(name) = name.trim().toLowerCase(ROOT)`), `accounts()`, `find`, `names`, `size`, `premiumCount`, `of(List)`; `loadOrCreate` legge `[[accounts]]` (nome obbligatorio ≤ 32 caratteri, duplicati ignorati con avviso, `premium` booleano default false, `iterations` in 10.000..2.000.000 default 210.000, `lastLogin` ≥ 0 default 0, `salt`/`hash` Base64 validati e svuotati con avviso se incompleti/non validi); `save` riscrive header + tabelle canoniche con escape TOML.
- **Password** (`login/Passwords`, identica): PBKDF2WithHmacSHA256, 210.000 iterazioni (`DEFAULT_ITERATIONS`), salt casuale 16 byte (`SecureRandom`), chiave 256 bit, hash Base64 (`hashBase64`), verifica con `MessageDigest.isEqual` (`verify`, false su dati corrotti o iterazioni fuori range), helper Base64. Nessuna password in chiaro su disco o nei log.
- **`login/LoginManager`** (due copie: differiscono solo `ensurePaths()` — `FMLPaths.CONFIGDIR` su NeoForge, `ServerContext.configDir()` su Fabric — e i listener NeoForge `PlayerEvent.PlayerLoggedInEvent`/`PlayerLoggedOutEvent`/`ServerTickEvent.Post`; su Fabric le chiamate sono in `ServerWelcomeMod`):
  - **Stato**: `config` e `accounts` volatili; `SESSIONS: ConcurrentHashMap<UUID, LoginSession>` (nome, `joinedAtMillis`, `originalInvulnerable`, `authenticated` volatile, `lastRemindMillis`, `failedAttempts`, posizione di blocco `lockLevel/x/y/z/yaw/pitch` catturata al primo tick); `LOCKOUTS: ConcurrentHashMap<String, Long>` con chiave `nomeLower|ip` (`ServerPlayer.getIpAddress()`); `PREMIUM_PENDING: ConcurrentHashMap<String, Long>` (nomeLower → timestamp della verifica Mojang, TTL 120 s). `initialize()` crea/legge i file, logga `Login caricate: password A-B caratteri, tentativi=N, blocco=Ns, timeout=Ns, account=N (premium=M)`; `reloadFromDisk()` rilegge entrambi i file tenendo i precedenti in caso di errore (log `Reload Login fallita`), usato da `/utils reload` (log `login=N account (M premium)`); `summary()` per il log di reload.
  - **Join** (`onPlayerJoined`): se modulo inattivo → nulla; se `server.usesAuthentication()` (online-mode) → sessione `authenticated = true` senza blocco; altrimenti controlla il lockout per `nomeLower|ip` (se attivo → `disconnect` con `login.lockout.kick` e secondi rimanenti, nessuna sessione); consuma `PREMIUM_PENDING` (se timestamp entro 120 s → `beginSession(player, true)`); crea la sessione (`beginSession`): se premium verificato → `authenticated = true`, aggiorna `lastLogin`, messaggio `login.join.premiumOk`, suono di successo, log `Login: X autenticato come premium (verifica Mojang riuscita)`; se esiste account con password → messaggio `login.join.login` (o `login.join.loginPremium` se `premium=true` ma senza verifica pending) con secondi del timer; altrimenti `login.join.register` con minimo password e secondi; log `in attesa di login/registrazione`; suono click.
  - **Tick** (`onServerTick`, ogni tick): se modulo inattivo → `unlockAll`; pulizia periodica di `LOCKOUTS` scaduti e `PREMIUM_PENDING` oltre TTL (ogni 200 tick); per ogni player con sessione non autenticata: se `now - joinedAt > loginTimeoutSeconds*1000` → rimuove sessione, `disconnect` con `login.timeout.kick`, log `disconnesso per timeout di autenticazione (Ns)`; al primo tick cattura la posizione; imposta `setInvulnerable(true)`, `setDeltaMovement(Vec3.ZERO)`, `resetFallDistance()`, `stopRiding()` se passeggero; se livello diverso o posizione spostata oltre 0,1 blocco → `teleportTo(lockLevel, x, y, z, Set.of(), yaw, pitch, true)` e azzera di nuovo movimento/fall distance.
  - **Blocco lato server** (`isLocked(ServerPlayer)` = modulo attivo && sessione presente && `!authenticated`; `isAllowedLockedCommand(raw)` consente solo `login`/`l`/`register`/`reg`/`premium` come primo token, rimuovendo eventuale `/` iniziale; `remindLocked` invia `login.reminder` al massimo ogni 1,5 s).
  - **Registrazione** (`handleRegister`): richiede sessione non autenticata, rifiuta se account già con password (`login.err.exists`), valida lunghezza (min/max) / conferma / password ≠ username (`validateNewPassword`), genera salt + hash PBKDF2, salva l'account (mantenendo l'eventuale flag premium e `lastLogin = now`), `finishAuthentication` (autenticato, tenta 0, ripristina `originalInvulnerable`, reset fall movement), messaggio `login.registered`, suono, log `Login: X ha registrato la password (account creato)`.
  - **Login** (`handleLogin`): controlla lockout (`login.err.lockout`), richiede account con password (`login.err.notRegistered`), verifica PBKDF2; password errata → `failedAttempts++`, log `password errata (tentativo A/M)`; se restano tentativi → `login.err.wrongPassword` con N; se esauriti → `LOCKOUTS.put(key, now + lockoutSeconds*1000)`, rimuove sessione, `disconnect` con `login.lockout.kick`, log `bloccato per Ns dopo troppi tentativi falliti`; password corretta → rimuove lockout, azzera tentativi, aggiorna `lastLogin`, `finishAuthentication`, `login.loggedIn`, log `autenticato con password`.
  - **Cambio password** (`handleChangePassword`): solo autenticato, verifica vecchia (`login.err.wrongOldPassword`), valida nuova (`validateNewPassword`), rifiuta se uguale alla vecchia (`login.err.samePassword`), nuovo salt/hash, salva, `login.changed`, log.
  - **Premium**: `handlePremiumInfo` (online-mode → `login.premium.onlineMode`; non autenticato → `login.premium.err.locked`; niente account/password → `login.premium.err.noAccount`; già premium → `login.premium.already`; altrimenti `login.premium.info` con avviso su `/premium confirm` e recupero admin); `handlePremiumConfirm` stesse validazioni, salva `premium = true`, rimuove la sessione, log `ha attivato la verifica premium ...`, `disconnect` con `login.premium.kick`.
  - **Admin**: `adminSettings` (`login.admin.settings` con timer, lockout, tentativi, range password), `adminSetTimeout` (range `LoginConfig.MIN/MAX_LOGIN_TIMEOUT_SECONDS`, salva `LoginConfig.save`, aggiorna `config`, messaggio `login.admin.timeout.ok`, log `Comando login timeout di ...`), `adminSetLockout` (range 1..86400, `login.admin.lockoutSetting.ok`), `adminStatus` (trova account o player online; `orElseGet` sul nome per evitare NPE con account offline; stato registrato/premium/ultimo accesso formattato `yyyy-MM-dd HH:mm:ss` o `mai`/blocco secondi se online), `adminReset` (azzera password, salva, disconnette il player online con `login.admin.kickedReset`, avvisa se premium con `login.admin.reset.premiumNote`), `adminUnpremium` (se non premium → `login.admin.unpremium.already`; altrimenti `premium=false`, salva, disconnette online con `login.admin.kickedUnpremium`, `login.admin.unpremium.ok`). `knownNames()` per i suggerimenti Tab (uniti ai player online in `LoginCommands`).
  - **Salvataggio** (`saveAccount`/`saveConfig` sincronizzati): costruiscono la nuova lista/file, scrivono il TOML e solo dopo aggiornano lo stato volatile; in caso di `IOException` loggano l'errore e rispondono `login.err.save`/`login.err.saveConfig`.
  - **Modulo on/off** (`onModuleStateChanged`): disattivazione → `unlockAll` (ripristina `originalInvulnerable` e reset fall distance ai player bloccati), `SESSIONS.clear()`, `PREMIUM_PENDING.clear()`, log `Login: modulo disattivato (accesso libero, nessuna richiesta di password)`; attivazione → log `Login: modulo attivato`, se server online-mode nulla, altrimenti per ogni player online rimuove la vecchia sessione e `beginSession(player, false)` (blocco immediato con prompt login/registrazione).
  - **Handshake premium**: `usesPremiumHandshake(username, server)` = server non online-mode && modulo attivo && `isPremiumMarked(username)`; `prepareLoginProfile(profile, server)`: se server online-mode o modulo inattivo o account non premium → profilo invariato; se l'UUID del profilo è già quello offline (chiamata offline non verificata) → invariato; altrimenti crea `new GameProfile(offlineId, name, profile.properties())` con `offlineId = UUIDUtil.createOfflineProfile(name).id()`, registra `PREMIUM_PENDING.put(key, now)`, log `verifica premium riuscita per X (UUID Mojang ... convertito in UUID offline ... per mantenere i dati)` e restituisce il profilo convertito.
- **Mixin**:
  - `ServerLoginPacketListenerImplMixin`: `@Shadow @Final MinecraftServer server`, `@Shadow @Nullable String requestedUsername`; `@Redirect` su `MinecraftServer.usesAuthentication()` in `handleHello` → `server.usesAuthentication() || LoginManager.usesPremiumHandshake(requestedUsername, server)` (per gli username premium il vanilla esegue `ClientboundHelloPacket`, crittografia e `handleKey` → `hasJoinedServer`); `@ModifyVariable(method = "startClientVerification", at = @At("HEAD"), argsOnly = true)` su `GameProfile` → `LoginManager.prepareLoginProfile(profile, server)`.
  - `LoginGuardMixin` (`ServerGamePacketListenerImpl`, `@Shadow public ServerPlayer player`): `@Inject` a HEAD cancellabile su `handleMovePlayer`, `handleMoveVehicle`, `handlePlayerInput`, `handlePlayerAction`, `handleUseItemOn`, `handleUseItem`, `handleInteract`, `handlePickItemFromBlock`, `handlePickItemFromEntity`, `handleTeleportToEntityPacket`, `handleAnimate`, `handlePlayerCommand`, `handlePlayerAbilities`, `handleSetCarriedItem`, `handleContainerClick`, `handleContainerButtonClick`, `handleSetCreativeModeSlot`, `handlePlaceRecipe`, `handleEditBook`, `handleSignUpdate`, `handleSelectTrade` (cancel se `isLocked`); `handleChat` (cancel + `remindLocked`); `handleChatCommand` e `handleSignedChatCommand` (cancel + `remindLocked` se non `isAllowedLockedCommand(packet.command())`).
  - `ItemEntityPickupMixin` (`ItemEntity.playerTouch`): cancel se il player è un `ServerPlayer` con `isLocked`.
  - I tre mixin sono in `serverwelcome.mixins.json` su entrambi i loader (NeoForge: 4 mixin totali; Fabric: 7 con i 4 esistenti); il remapping Fabric usa il refmap Loom come per gli altri mixin.
- **Comandi** (`command/LoginCommands`, identico): pubblici con `requires(LoginManager::... moduleEnabled = ModuleManager.isActive(LOGIN))`: `/register`/`/reg` (`password`, `conferma` word), `/login`/`/l` (`password`), `/changepassword` (`vecchia`, `nuova`), `/premium` (`confirm`); admin `adminNode()` sotto `/utils login` con `adminGate(ModuleId.LOGIN)`: `executes`/`settings`, `timeout <durata>` (StringArgumentType.string + suggerimenti `DurationParser.EXAMPLES`, range 10..3600, errori `login.err.timeout`), `lockout <durata>` (range 1..86400, `login.err.lockoutSetting`), `status`/`reset`/`unpremium <player>` con suggerimenti Tab (player online + nomi account); callback non-player → `login.needPlayer`. Nessun argomento password viene loggato.
- **Integrazione**: `ServerWelcomeCommands.register` chiama `LoginCommands.registerPublic(dispatcher)`; `buildRoot` aggiunge `LoginCommands.adminNode().requires(adminGate(ModuleId.LOGIN))`; `/utils help` aggiunge `utils.help.admin.login` se il modulo è attivo; `ConfigManager.initialize()` chiama `LoginManager.initialize()`, `reloadFromDisk()` chiama `LoginManager.reloadFromDisk()` e logga `login=...`; `ModuleCommands.applyEffects` `case LOGIN -> LoginManager.onModuleStateChanged(server, enabled)`; `ServerWelcomeMod` NeoForge registra `LoginManager::onPlayerLoggedInEvent`/`onPlayerLoggedOutEvent`/`onServerTickEvent`, Fabric chiama `onPlayerJoined` in JOIN (dopo SpawnManager), `onPlayerLoggedOut` in DISCONNECT e `onServerTick` nel tick.
- **Messaggi**: blocco `login.*` IT/EN (join, già autenticato, registrato, login, cambiata, errori password/username/lunghezza/tentativi/lockout/timeout/promemoria/salvataggio, premium info/already/activated/kick/locked/noAccount/onlineMode, admin settings/timeout/lockout/status/reset/unpremium/notFound/kickedReset/kickedUnpremium), `module.name.login`, `utils.help.admin.login`.
- **Sicurezza e limiti**: blocco interamente server-side (pacchetti annullati + tick freeze + invulnerabilità + pickup bloccato); password solo hash PBKDF2-HMAC-SHA256 salato con confronto in tempo costante e nessun log; lockout per nome+IP in memoria (non persistente); timer di autenticazione configurabile e applicato subito; verifica premium basata sull'handshake online-mode vanilla di Mojang per il singolo username, fail-closed; l'UUID offline viene mantenuto per non perdere i dati; su server offline un nome non ancora registrato può essere registrato dal primo che lo usa (rischio intrinseco dell'offline-mode, mitigato da registrazione tempestiva e `/premium`); la verifica Mojang riuscita richiede un account premium valido e i server Mojang raggiungibili. Dettagli e test in `VERIFICHE_TECNICHE.md` §38.

## 30. Modulo `customheads` — menu Custom Heads con teste vanilla personalizzate e catalogo predefinito (0.26.0-0.26.1, NeoForge + Fabric)

- **Modulo**: `ModuleId.CUSTOMHEADS("customheads")` (17° modulo, di primo livello, nessuna dipendenza, attivo di default), `ModulesConfig.DESCRIPTIONS` aggiornato, migrazione automatica di `serverwelcome-modules.toml` (`modulo 'customheads' mancante in [modules]: aggiunto con true`), `module.name.customheads = "Custom Heads"`; `ModuleManager.isActive(CUSTOMHEADS)` coincide con il modulo attivo (nessun flag legacy; `case CUSTOMHEADS -> true` nello switch). `/customheads` e `/utils heads` usano `ModuleManager.isEnabled(CUSTOMHEADS)`; `ModuleCommands.applyEffects` chiama `CustomHeadsManager.onModuleStateChanged(server, enabled)` che, in disattivazione, chiude i menu `CustomHeadsMenu` aperti (`player.closeContainer()`), lasciando intatti file e catalogo.
- **Modello** (`customheads/CustomHead`, `customheads/HeadCategory`, `customheads/CustomHeadsDefaults`, identici): `CustomHead(id, name, category, texture)` (texture = Base64 canonico della proprietà `textures`), `HeadCategory(id, name, icon)` con `defaults()` = `decorations` (Decorazioni, `minecraft:lantern`), `objects` (Oggetti, `minecraft:chest`), `animals` (Animali, `minecraft:bone`), `food` (Cibo, `minecraft:apple`), `symbols` (Simboli, `minecraft:nether_star`). **`CustomHeadsDefaults.heads()`** (0.26.1) = 28 teste predefinite con nome colorato e texture abbinata all'oggetto (Base64 canonici di skin su `textures.minecraft.net`): Decorazioni `lantern` Lanterna, `flower_pot` Vaso di fiori, `campfire` Falò, `candle` Candela, `lamp` Lampada; Oggetti `chest` Baule, `barrel` Botte, `book` Libro, `clock` Orologio, `key` Chiave; Animali `cat` Gatto, `dog` Cane (Shiba), `panda` Panda, `bee` Ape (bombo), `penguin` Pinguino; Cibo `apple` Mela, `cake` Torta, `donut` Ciambella, `ice_cream` Gelato (cono), `carrot` Carota, `watermelon` Anguria, `pizza` Pizza, `cookie` Biscotto; Simboli `star` Stella, `heart` Cuore, `diamond` Diamante, `crown` Corona, `smiley` Faccina felice. Ogni record passa da `HeadTextures.normalize` alla costruzione.
- **Texture** (`customheads/HeadTextures`, identica): `normalize(raw)` accetta (1) valore Base64 della proprietà `textures` (anche senza padding o con virgolette doppie attorno), (2) URL `http(s)` dell'immagine (max 512 caratteri, URI con host valido), (3) hash esadecimale 32..128 (`http://textures.minecraft.net/texture/<hash>`); per URL/hash costruisce `{"textures":{"SKIN":{"url":"..."}}}` con Gson e lo codifica in Base64; per il Base64 decodifica e valida il JSON (`textures.SKIN.url` stringa `http(s)` valida) restituendo il Base64 canonico; `skinUrl(base64)` per display/log. Input non validi → `null` (testa ignorata in caricamento, errore `Texture non valida` nei comandi).
- **Configurazione** (`customheads/CustomHeadsConfig`, `config/serverwelcome-customheads.toml`, identica): costante `CATALOG_VERSION = 2`, schema `catalogVersion` + `[[categories]]` (`id`, `name`, `icon`) e `[[heads]]` (`id`, `name`, `category`, `texture`) con header commentato; `Catalog.defaults()` = 5 categorie predefinite + 28 teste di `CustomHeadsDefaults.heads()`; `loadOrCreate` crea il file con il catalogo predefinito se assente; **migrazione 0.26.0 → 0.26.1**: se il file non ha `catalogVersion` (o < 2) e ha esattamente le 5 categorie predefinite (stessi id e ordine, `hasDefaultCategoryIds`) e nessuna testa, `loadOrCreate` aggiunge `CustomHeadsDefaults.heads()`, riscrive il file canonico e restituisce `LoadResult(migrated, created=false, upgradedDefaults=true, warnings)`; un file con `catalogVersion = 2` e `heads = []` resta vuoto, categorie/teste personalizzate non vengono toccate; `save` scrive `catalogVersion` e gli eventuali array vuoti `categories = []`/`heads = []` alla radice prima di `[[categories]]`/`[[heads]]` (in TOML dopo un'intestazione di tabella le chiavi appartengono alla tabella); validazione: ID `[a-z0-9_-]{1,32}` univoci e normalizzati lowercase, nome trim max 64 (se assente → id; se dopo la rimozione dei codici colore è vuoto → id con avviso), categoria inesistente → prima categoria con avviso, icona non valida (non parsabile come `Identifier`) → `minecraft:chest` con avviso, texture non valida → testa ignorata con avviso, duplicati ignorati, limiti 9 categorie (`MAX_CATEGORIES`) e 1000 teste (`MAX_HEADS`), categoria vuota → categorie predefinite con avviso; `save` canonico con escape TOML. TOML malformato → eccezione gestita dal manager (catalogo precedente mantenuto). validazione: ID `[a-z0-9_-]{1,32}` univoci e normalizzati lowercase, nome trim max 64 (se assente → id; se dopo la rimozione dei codici colore è vuoto → id con avviso), categoria inesistente → prima categoria con avviso, icona non valida (non parsabile come `Identifier`) → `minecraft:chest` con avviso, texture non valida → testa ignorata con avviso, duplicati ignorati, limiti 9 categorie (`MAX_CATEGORIES`) e 1000 teste (`MAX_HEADS`), categoria vuota → categorie predefinite con avviso; `save` canonico con escape TOML. TOML malformato → eccezione gestita dal manager (catalogo precedente mantenuto).
- **Gestore** (`customheads/CustomHeadsManager`, due copie: differiscono solo `ensurePath()` — `FMLPaths.CONFIGDIR` su NeoForge, `ServerContext.configDir()` su Fabric): catalogo volatile `CustomHeadsConfig.Catalog` inizializzato con `CustomHeadsConfig.defaults()`; `DiskLoad` porta anche `upgradedDefaults`; `initialize()` crea/legge il file, se `created` logga `Creato file Custom Heads predefinito: ...`, se `upgradedDefaults` logga `Custom Heads: aggiunto il catalogo predefinito di N teste (migrazione file 0.26.0)` e poi `Custom Heads caricate: N teste in M categorie (...)`; `reload()`/`reloadFromDisk()` rileggono il file (stessi log di creazione/migrazione), in caso di errore loggano `Reload Custom Heads fallita ...` e mantengono il catalogo; `summary()` per `/utils reload` (`N teste in M categorie`); accessori `categories()`, `heads()`, `categoryIds()`, `headIds()`, `findCategory`, `findHead`, `headsInCategory`, `headsInCategoryCount`, `canUse`.
  - **Testa vanilla** (`buildHeadStack`): `LinkedHashMultimap<String, Property>` con `new Property("textures", head.texture())` → `new PropertyMap(properties)` → `new GameProfile(headUuid(head), profileName(head), propertyMap)` (authlib 7: `GameProfile` record con `properties()`); `ItemStack(new Items.PLAYER_HEAD)` con `DataComponents.PROFILE = ResolvableProfile.createResolved(profile)` e `DataComponents.CUSTOM_NAME = TextParser.parseLegacy(head.name())` non corsivo. `headUuid = UUID.nameUUIDFromBytes("serverwelcome:customhead:" + id + ":" + texture)` (deterministico: teste identiche si impilano; texture diversa → UUID diverso e cache skin client distinta); `profileName` = nome senza colori, solo `[A-Za-z0-9_]`, max 16, fallback `CustomHead`; il nome mostrato resta comunque il `custom_name` (colori legacy). Nessun blocco/oggetto registrato: il piazzamento usa `SkullBlockEntity.applyImplicitComponents` che copia `PROFILE` e `CUSTOM_NAME` dalla testa.
  - **Consegna** (`giveHead(player, id)` per il menu, `giveHeadItem(player, head)` anche per l'admin): `player.getInventory().add(stack)`, se resta qualcosa `player.drop(stack, false)` + messaggio `customheads.giveDropped`, messaggio `customheads.given` con il nome senza codici colore e suono `SoundService.claim`. `onModuleStateChanged` chiude i menu aperti.
  - **Mutazioni admin** (`addHead`, `removeHead`, `renameHead`, `setHeadTexture`, `setHeadCategory`, `addCategory`, `renameCategory`, `setCategoryIcon`, `removeCategory`, `moveCategory`): sincronizzate, validano input/categorie/limiti, costruiscono le nuove liste immutabili e passano da `writeAndReload`: backup dei byte del file, `CustomHeadsConfig.save`, rilettura/validazione; in caso di errore ripristina il backup e restituisce `MutationResult(status, detail, warnings)` con `MutationStatus` (`OK`, `INVALID_ID`, `INVALID_NAME`, `ALREADY_EXISTS`, `NOT_FOUND`, `CATEGORY_NOT_FOUND`, `CATEGORY_NOT_EMPTY`, `LAST_CATEGORY`, `CATEGORY_LIMIT`, `HEAD_LIMIT`, `INVALID_TEXTURE`, `INVALID_ICON`, `SAVE_FAILED`); `setCategoryIcon` valida l'oggetto in `BuiltInRegistries.ITEM` (non aria); `removeCategory` rifiuta categorie con teste o l'ultima; `moveCategory` scambia di ±1 posizione (no-op agli estremi); log `Custom Heads: <azione>` e warning del file.
- **Menu** (`customheads/CustomHeadsMenu extends ChestMenu`, identico): `MenuType.GENERIC_9x6`, titolo `customheads.title` oro; `open(player, categoria)` controlla modulo attivo e categorie, risolve la categoria richiesta (`customheads.err.unknownCategory` con elenco) e apre `SimpleMenuProvider`; `refresh(player)` ridisegna sfondo nero, cornice ciano (lati righe 1-4 e accenti riga 5), schede categoria (icona `categoryIcon`: oggetto della categoria o fallback `minecraft:chest`; nome oro con `» ` e glint `ENCHANTMENT_GLINT_OVERRIDE` se selezionata, grigio se inattiva; lore `Categoria selezionata`/`Clicca per aprire questa categoria`), teste della categoria (slot centrati `layoutSlots(count)` 4x7 = 28 per pagina; icona = `buildHeadStack` + lore `Categoria: <nome>` e `Clicca per ottenere questa testa`; se vuota barriera con `Nessuna testa in questa categoria`), frecce `ARROW` (slot 45, se pagina > 0) e `SPECTRAL_ARROW` (slot 53, se pagina successiva), libro `BOOK` (slot 49: `Pagina X/Y`, categoria, `Teste in questa categoria: N (totale: M)`, suggerimento). `clicked(slot, button, type, player)` non chiama `super`: verifica modulo/permesso (altrimenti chiude), scheda → cambia `currentCategoryId` e azzera `page`, testa → `CustomHeadsManager.giveHead(player, head.id())` (lookup sul catalogo corrente), frecce → cambia pagina, altri click ignorati; `refresh` dopo i cambi; `quickMoveStack` restituisce `ItemStack.EMPTY`.
- **Comandi** (`command/CustomHeadsCommands`, identico): pubblico `/customheads [categoria]` (registrato con `requires(ModuleManager.isEnabled(CUSTOMHEADS))`, suggerimenti categorie; `source.getPlayer()` per il viewer, `PermissionManager.callerPlayer(source)` per il chiamante reale — se il chiamante è un player viene verificato quello, altrimenti il viewer — `PermissionManager.canUseCustomHeads` → altrimenti `customheads.err.noPermission` e suono errore; categoria inesistente → `customheads.err.unknownCategory`; `CustomHeadsMenu.open`). Admin `adminNode()` letterale `heads` con `list [categoria]`, `info <id>`, `add <id> <categoria> <texture...>` (greedyString per accettare Base64/URL/hash senza virgolette), `remove`, `rename <id> <nome...>`, `settexture <id> <texture...>` (greedy), `setcategory`, `give <player> <id>` (`EntityArgument.player()`), `reload`, `category list|add <id> [nome...]|rename <id> <nome...>|seticon <id> <oggetto...> (greedy)|remove <id>|move <id> up|down`; suggerimenti Tab per teste, categorie, oggetti icona, player; mappatura `MutationStatus` → chiavi `customheads.err.*` (INVALID_ID/NAME/TEXTURE/ICON, ALREADY_EXISTS head/categoria, NOT_FOUND, CATEGORY_NOT_FOUND, CATEGORY_NOT_EMPTY, LAST_CATEGORY, CATEGORY_LIMIT, HEAD_LIMIT, SAVE_FAILED, playerNotFound, generic) e messaggi di successo `customheads.admin.*`; `give` usa `giveHeadItem(target, head)` e messaggio `customheads.admin.given` all'admin; `reload` usa `CustomHeadsManager.reload()` e mostra `customheads.admin.reloaded` o `reloadFailed`.
- **Permessi**: `PermissionNodes.CUSTOMHEADS_USE` (`serverwelcome.customheads.use`, descrizione `Accesso al menu Custom Heads (/customheads)`) registrato in `PermissionGatherEvent.Nodes` su NeoForge e definito in `PermissionNodes` Fabric; log `PermissionNode registrati (25)` / `PermissionNode disponibili (25)` = 5 storici (`admin`, `bypass.interaction`, `warps.admin`, `warps.use`, `customheads.use`) + 20 `serverutils.*`; `PermissionManager.canUseCustomHeads(player)` = `hasPermission(player, CUSTOMHEADS_USE)` (gruppo interno → OP level 2 → PermissionAPI/LuckPerms); nodo aggiunto ai suggerimenti di `/utils group perm add|remove`.
- **Integrazione**: `ModuleId`, `ModulesConfig`, `ModuleManager`, `ModuleCommands`, `ConfigManager.initialize()` (`CustomHeadsManager.initialize()`) e `reloadFromDisk()` (`CustomHeadsManager.reloadFromDisk()`, log `heads=...`), `ServerWelcomeCommands` (registrazione comando pubblico, nodo admin `CustomHeadsCommands.adminNode().requires(adminGate(ModuleId.CUSTOMHEADS))`, help pubblico `utils.help.public.customheads`, help admin `utils.help.admin.heads`, `utils.info.features` con `customheads=%s (%s teste)`, `utils.info.commands` con `/customheads`, candidato permesso `serverwelcome.customheads.use`), `Messages` (chiavi `customheads.*`, `module.name.customheads`, help/info); `ServerWelcomeMod` non richiede modifiche (nessun listener).
- **Sicurezza e limiti**: tutte le mutazioni sono server-side e riservate agli admin (`adminGate`), il menu è in sola lettura per la GUI (nessun item asportabile) e consegna solo teste dal catalogo; il permesso del menu è verificato sul chiamante reale e rivalidato a ogni click; le texture sono validate come URL `http(s)` con host (nessun `file:`/`data:`), niente esecuzione di codice; file con backup/ripristino su errore; nessun nuovo blocco/oggetto/pacchetto di rete (la testa viaggia come normale item vanilla con componente profilo). Limiti: il catalogo predefinito è una selezione curata di 28 teste (le skin sono ospitate su `textures.minecraft.net`, quindi il client deve poterle raggiungere come per le teste vanilla; gli admin possono rinominarle, cambiarne texture, spostarle o rimuoverle), max 9 categorie e 28 teste per pagina, nessuna ricerca, nessuna anteprima 3D oltre al tooltip della testa. Dettagli e test in `VERIFICHE_TECNICHE.md` §39.
