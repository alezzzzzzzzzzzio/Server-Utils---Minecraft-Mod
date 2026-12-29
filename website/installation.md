# Server Utils — Guida all'Installazione

## ⚠️ Avviso Importante

Questa mod è **solo lato server** (`dist = Dist.DEDICATED_SERVER`). Non richiede l'installazione di alcun modulo client: i giocatori possono unirsi al server senza avere la mod installata.

## 📋 Prerequisiti

- **Minecraft server** versione **1.21.11**
- **NeoForge** installer versione **21.11.42** (allineato ad ArcLight, branch `GroupOfSoldiers`)
- **Java 21** (JDK, non solo JRE)
- **Gradle Wrapper** versione 9.2.1 (incluso nel progetto)
- **ModDevGradle** plugin 2.0.152 (automatico con la struttura del progetto)

## 🏗️ Installazione Passo-Passo

### 1. Prepara il server

1. Scarica il server Minecraft 1.21.11 da [official.minecraft.net](https://www.minecraft.net/en-us/download/server).
2. Esegui il server una prima volta per generare `eula.txt`, `server.properties` e la cartella `world/`.
3. Imposta in `server.properties`:
   - `online-mode=false` (consigliato per server di sviluppo)
   - `enable-rcon=true` (per admin remoti)
   - `rcon.port=25576` (porta RCON default)
   - `server-port=25565` (porta standard)

### 2. Aggiungi la mod

1. Scarica o compila il file `serverutils-<version>.jar` dalla cartella `build/libs/` dopo aver eseguito `./gradlew.bat build`.
2. Metti il file `.jar` nella cartella `mods/` del tuo server.
3. Avvia il server: la mod verrà caricata automaticamente (è dedicata server, non appearà nella lista mod client).

### 3. Configurazione iniziale

Al primo avvio, la mod genererà automaticamente i file di configurazione in `run/config/` (o `run-client/config/`):

1. `serverwelcome-common.toml` — Impostazioni generali
2. `serverwelcome-groups.toml` — Gruppi e permessi interni
3. `serverwelcome-kits.toml` — Definizione kit
4. `serverwelcome-modules.toml` — Stato moduli (attivi di default)
5. `serverwelcome-warps.toml` — Warp globali

### 4. Avvia il server di sviluppo

Usa il wrapper Gradle incluso:

```powershell
# Avvia server sviluppocon configurazione dedicata
.\gradlew.bat runServer
```

Il server si avvierà nella cartella `run/` con:
- Porta **25565** (configurabile in `server.properties`)
- RCON attivato su porta **25576**
- `online-mode=false`
- Config generati e pronti all'uso

### 5. Avvia il client di sviluppo (opzionale)

Per testare in locale, avvia un client che si connetterà automaticamente:

```powershell
.\gradlew.bat runClient
```

Il client si connetterà a `127.0.0.1:25565` all'avvio. Se il server non è attivo, il client resterà aperto sul menu principale.

## 🔌 Accesso ai comandi

Una volta avviato il server, gli amministratori possono usare:

- **Console/RCon**: qualsiasi comando `/utils ...`
- **Player OP**: permessi basati su `serverwelcome.admin` e nodi moduli

## 🛠️ Compilazione manuale (sviluppatori)

```powershell
# Compila e crea l'artifact JAR
.\gradlew.bat build

# L'artifact sarà in: build/libs/serverutils-<version>.jar
```

## 📦 Pubblicazione

Il progetto usa il plugin `maven-pubblica`. Per pubblicare su un repository locale:

```powershell
.\gradlew.bat publishToMavenLocal
```

L'artefatto ha nome `serverutils-<version>.jar` (compatibilità con convenzioni nome mod), mentre l'ID interno rimane `serverwelcome`.