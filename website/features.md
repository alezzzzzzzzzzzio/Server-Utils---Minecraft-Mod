# Server Utils — Funzionalità Detailed

## 👋 Sistema Benvenuto

- **NoticeDialog** visualizzato dopo `delayTicks` al primo join.
- Flag `serverwelcome:welcomed` per evitare ripetizioni.
- Testo in IT/EN basato sulla lingua del client, fallback in chat in caso di errore.
- Comando `/utils welcome <player>` per rigenerare manualmente il dialogo.

## 🧩 Sistema Modulare (0.10.0+)

Ogni funzionalità è un modulo indipendente attivabile/disattivabile:

| Modulo | Funzionalità | Dipendenze |
|--------|------------|------------|
| `welcome` | Benvenuto e dialoghi | None |
| `prefix` | Prefissi chat e gruppi | None |
| `perms` | Gruppi interni e permessi | None |
| `interaction` | Restrizioni interazione blocchi/entità | None |
| `economy` | Economia e ricompense | Opzionale per `kits` |
| `kits` | Kit system e negozio | Opzionale: `economy` |
| `teleportation` | Homes, Warps, TPA | Opzionale: `economy` |

- **Comandi sempre disponibili**: `/utils module list`, `/utils module enable <mod>`, `/utils module disable <mod>`.
- Disattivare un modulo non cancella dati o config; si adattano automaticamente.
- `/utils help` e `/utils info` mostrano solo le funzionalità dei moduli attivi.

## 💰 Economia

- **Saldo** salvato in `PlayerPersisted` (`serverwelcome:balance`), simbolo configurabile (`$` di default).
- **Guadagno tempo giocato**: ogni `playtimeRewardIntervalSeconds` (default 300s) accredita `playtimeRewardAmount` (default 10.0).
- **Guadagno kill**: `mobKillReward` (default 2.0) per qualsiasi mob ucciso da player; `playerKillReward` (default 25.0) per PvP.
- Notifiche private configurable (`economy.notifyEarnings`, default `true`).
- Comandi: `/balance`, `/balance <player>`, `/utils economy interval/playreward/mobreward/playerreward/give/take/set`.

## 🎁 Kit System

- **Creazione da inventario admin**: `/utils kit create <id> [nome...]`.
- **Tipi di acquisto**:
  - `free`: sempre riscattabile.
  - `permanent`: si paga una volta, sblocco salvato permanente.
  - `single`: si paga ogni volta.
- **Negozio GUI** 9×6: mostra fino a 28 kit con icona, nome, lore (tipo/prezzo/stato) e saldo centrale.
- Comandi: `/serverkits`, `/serverkits list`, `/serverkits claim <kit>`, `/serverkits buy <kit>`.
- Admin: `/utils kit replace <id>`, `/utils kit delete <id>`, `/utils kit displayname <id> <nome>`, `/utils kit set <id> free|permanent|single <prezzo>`, `/utils kit give <player> <id>`.

## 🌐 Teleportazione (0.11.0)

### Home
- `/sethome [nome]`, `/home [nome]`, `/delhome [nome]`, `/homes`.
- Slot base configurabili, slot extra sbloccabili con costi o permessi.
- Limiti: `maxHomes`, `delay`, `cancelOnMove/Damage/Logout`, `crossDimension`.

### Warp
- `/warp <nome>`, `/warps`, `/setwarp <nome>`, `/delwarp <nome>`.
- Warp globali in `serverwelcome-warps.toml` (coordinate, prezzo individuale).
- Permessi: `serverwelcome.warps.admin` (gestione), `serverwelcome.warps.use` (uso se `defaultAvailable=false`).
- Prezzo con `EconomyManager` (addebito solo a teletrasporto riuscito).

### TPA
- `/tpa <player>`, `/tpaccept [player]`, `/tpdeny [player]`, `/tpcancel`.
- Richieste con scadenza (`requestExpireSeconds`), una richiesta in uscita per player.
- Cooldown post-successo, potenziamenti acquistabili (`cooldown_upgrades`).
- Cancellazione su movimento/danno/logout/disconnessione.
- Sblocco permanente (`serverwelcome:tpa:unlocked`).

## 🏷️ Prefisso e Gruppi

- **Gruppi predefiniti**: `member`, `vip` (senza LuckPerms, gestiti internamente).
- Gruppo assegnato al join (`serverwelcome:group`), salvato in `PlayerPersisted`.
- **Prefisso modalità `scoreboard`**: team `sw_<uuid>`, tab list, nametag, chat vanilla.
- **Prefisso modalità `events`**: `TabListNameFormat`, `NameFormat`, `ServerChatEvent`.
- Placeholder `{player}`/`{rank}`, colori `§`/`&`, override per singolo giocatore (`/utils prefix set/clear`).
- Refresh su join, comandi e reload.

## 🚫 Restrizioni Interazione

- Blocchi configurabili: `minecraft:chest`, `#minecraft:beds`, `*_bed`, wildcard `*`.
- Entità configurabili: `minecraft:item_frame`, `minecraft:glow_item_frame`, `minecraft:armor_stand`, wildcard.
- In **survival**: azione annullata + `InteractionResult.FAIL` + messaggio action bar.
- Bypass permesso: `serverwelcome.bypass.interaction` (gruppo `vip`).
- Comandi: `/utils interaction list`, `block add|remove`, `entity add|remove`, `list`.

## 🛒 Negozio Generico

- Comando `/shop` apre GUI a schede: **Kit**, **Case**, **TPA**.
- Offerte: `kit:<id>`, `homes_unlock`, `homes_slot`, `tpa_unlock`, `tpa_cooldown`.
- `/shop buy <offerta>` acquista direttamente (stesso percorso del click).
- Acquisti validati server-side con `PurchaseResult` (già posseduto, slot max, saldo insufficiente, modulo disattivato).
- Se economia disattivata: offerte a pagamento non acquistabili, negozio mostra stato "Economia disattivata".

## 🔊 Suoni (0.12.0)

- Suoni vanilla solo server-side (`Level.playSound` alla posizione player).
- Configurabile `[sounds]` in `serverwelcome-common.toml` (`enabled`, `volume`).
- Eventi coperti: teletrasporti, negozio, case, warp, TPA, moduli.
- Debug: `integration.debug=true` logga ogni suono riprodotto.

## 📐 Personalizzazione Visiva

- Colori chat: `&` nei comandi, `§` nei file TOML.
- Lingue: italiano di default, inglese automatico per client `en`/`en_us`.
- Log server: sempre in italiano.
-Placeholder `{player}`, `{rank}` usable in prefix e messaggi.