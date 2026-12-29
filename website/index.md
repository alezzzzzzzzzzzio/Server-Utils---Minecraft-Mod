# Server Utils — Documentazione Mod NeoForge

**Server Utils** (mod ID interno `serverwelcome`) è una mod server-side per Minecraft 1.21.11 con NeoForge, pensata per ArcLight. Offre un'ampia gamma di funzionalità per la gestione del server, fidelizzazione dei giocatori e automazione, il tutto senza richiedere alcun client installato.

--- 

## 🛠️ Cosa offre

| Funzione | Descrizione |
|----------|-------------|
| **Benvenuto** | Dialog di benvenuto personalizzabile in italiano/inglese, con flag `serverwelcome:welcomed` per evitare ripetizioni. |
| **Moduli** | Sistema modulare (0.10.0+) con attivazione/disattivazione da comando: `welcome`, `prefix`, `perms`, `interaction`, `economy`, `kits`, `teleportation`. |
| **Economia** | Guadagno per tempo giocato e kill (mob/player), comandi `/balance`, `/economy give/take/set`, valuta configurabile. |
| **Kit** | Sistema kit da inventario, negozio GUI 9×6, tipi `free`/`permanent`/`single`, comandi `/serverkits` e admin. |
| **Teleportazione** | Homes (`/sethome`, `/home`), Warps globali (`/warp`, `/setwarp`), TPA (`/tpa`, `/tpaccept`) con cooldown e costi. |
| **Prefisso** | Prefisso chat per gruppo e per giocatore, modalità `scoreboard` o `events`, placeholder `{player}`/`{rank}`. |
| **Restrizioni** | Blocco interazioni survival (barili, letti, item frame, glow item frame), bypass con permesso `serverwelcome.bypass.interaction`. |
| **Negozio** | GUI a schede `/shop` (Kit, Case, TPA), acquisti validate server-side, integrazione economia. |
| **Suoni** | Feedback sonori vanilla per eventi chiave (teletrasporti, acquisti, moduli). |

--- 

## 📦 Requisiti

- Minecraft 1.21.11
- NeoForge 21.11.42 (branch `GroupOfSoldiers`)
- Java 21
- Gradle wrapper 9.2.1 + ModDevGradle 2.0.152

--- 

## 🚀 Avvio rapido

```powershell
# Compila la mod
.\gradlew.bat build

# Avvia server di sviluppo
.\gradlew.bat runServer

# Avvia client di sviluppo (si connette automaticamente al server)
.\gradlew.bat runClient
```

--- 

## 📁 Struttura configurazione

I file di config si trovano in `run/config/` (o `run-client/config/`) e sono hot-reloadable:

- `serverwelcome-common.toml` — Impostazioni generali (economia, interazione, teleportazione)
- `serverwelcome-groups.toml` — Gruppi interni e permessi
- `serverwelcome-kits.toml` — Definizione kit (oggetti SNBT)
- `serverwelcome-modules.toml` — Stato moduli attivi/disattivati
- `serverwelcome-warps.toml` — Warp globali e prezzi

--- 

## 📜 Comandi principali

| Comando | Descrizione | Permesso |
|---------|-------------|----------|
| `/utils` | Menu principale (alias `/serverutils`, `/serverwelcome`) | Pubblico |
| `/utils info` | Mostra nome, versione, stato mod/config/kit e funzioni attive | Pubblico |
| `/utils help` | Elenca comandi pubblici (admin: anche quelli admin) | Pubblico / Admin |
| `/utils module list` | Lista tutti i moduli e il loro stato | Admin |
| `/utils module enable/disable <nome>` | Attiva/disattiva un modulo | Admin |
| `/utils welcome <player>` | Mostra dialog di benvenuto | Admin |
| `/utils prefix set <player> &6[Capo] &f` | Imposta prefisso per un giocatore | Admin |
| `/utils group displayname <group> <nome...>` | Cambia parola del gruppo | Admin |
| `/utils interaction block add minecraft:chest` | Aggiunge blocco alla lista bloccata | Admin |
| `/utils economy give <player> <importo>` | Aggiunge saldo | Admin |
| `/utils economy list` | Mostra impostazioni economia | Admin |
| `/utils warp setprice <warp> <prezzo>` | Imposta prezzo warp | Admin |
| `/utils shop` | Apri negozio GUI a schede | Pubblico |
| `/utils kit create <id> [nome...]` | Crea kit da inventario admin | Admin |

Per l'elenco completo digita `/utils help`.

--- 

## 🌐 Lingue

I testi mostrati ai player sono automaticamente in **inglese** se il client è impostato in `en`/`en_us`, altrimenti in **italiano**. Console e log del server restano in italiano.

I file di configurazione supportano entrambi i simboli: `&` in chat (comandi) e `§` nei file TOML.