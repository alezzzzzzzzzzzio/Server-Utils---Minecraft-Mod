# Server Utils — Riferimento Comandi

## 📡 Comando Principale

### `/utils` (alias `/serverutils`, `/serverwelcome`)

Menu principale della mod. Mostra stato rapido e collegamento ai sottocomandi.

| Situazione | Comportamento |
|------------|---------------|
| **Player senza permesso** | Mostra solo `/utils info` e `/utils help` (pubblici) |
| **Player con `serverwelcome.admin`** | Accesso totale a tutti i sottocomandi |
| **Console/RCon** | Stesso comportamento di OP level 2+ |

---

## ✅ Comandi Pubblici (accessibili a tutti)

### `/utils info`

Mostra informazioni sulla mod e stato funzionalità:

- Nome mod: "Server Utils"
- Versione (letta da FML)
- Versione NeoForge
- Stato caricamento (mod, config, kit)
- Stato funzionalità attive (benvenuto, prefisso, gruppi, restrizioni, economia, kit)
- Elenco comandi principali

### `/utils help`

Elenca i comandi disponibili:

- **Pubblici**: `/balance`, `/serverkits`
- **Admin** (se si ha permesso): tutti gli altri sottocomandi, indicati come tali
- Gli alias sono mostrati nei commenti

---

## 🛡️ Comandi Admin (richiedono `serverwelcome.admin`)

### Gestione Moduli

| Comando | Descrizione |
|---------|-------------|
| `/utils module list` | Lista tutti i moduli con stato attivo/disattivato e eventuali dipendenze |
| `/utils module enable <nome>` | Attiva un modulo disattivato (salvataggio immediato in `serverwelcome-modules.toml`) |
| `/utils module disable <nome>` | Disattiva un modulo attivo (salvataggio immediato, stato preservato) |

### Benvenuto

| Comando | Descrizione |
|---------|-------------|
| `/utils welcome <player>` | Mostra/ripristina il dialog di benvenuto per il player specificato |

### Prefisso

| Comando | Descrizione |
|---------|-------------|
| `/utils prefix set <player> &6[Tag] &f` | Imposta un prefisso personalizzato per un player (colori `&` in chat) |
| `/utils prefix clear <player>` | Rimuove il prefisso personalizzato e ripristina quello del gruppo |
| `/utils group displayname <group> <nome...>` | Cambia la parola visualizzata per un gruppo interno (scrive su `serverwelcome-groups.toml`) |

### Gruppi

| Comando | Descrizione |
|---------|-------------|
| `/utils group get <player>` | Mostra il gruppo corrente di un player |
| `/utils group set <player> <group>` | Imposta manualmente il gruppo di un player |

### Interazione

| Comando | Descrizione |
|---------|-------------|
| `/utils interaction list` | Mostra tutti i blocchi ed entità attualmente bloccati |
| `/utils interaction block add <id/tag>` | Aggiunge un blocco alla lista bloccata |
| `/utils interaction block remove <id/tag>` | Rimuove un blocco dalla lista bloccata |
| `/utils interaction entity add <id>` | Aggiunge un'entità alla lista bloccata |
| `/utils interaction entity remove <id>` | Rimuove un'entità dalla lista bloccata |

### Economia

| Comando | Descrizione |
|---------|-------------|
| `/balance` (alias `/bal`, `/money`) | Mostra il proprio saldo |
| `/balance <player>` | Mostra il saldo di un altro player (richiede permesso) |
| `/utils economy list` | Mostra le impostazioni economia correnti |
| `/utils economy interval <secondi>` | Imposta intervallo guadagno tempo giocato (0–86400, 0 = disattivato) |
| `/utils economy playreward <importo>` | Imposta ricompensa per intervallo tempo giocato |
| `/utils economy mobreward <importo>` | Imposta ricompensa kill mob |
| `/utils economy playerreward <importo>` | Imposta ricompensa kill player |
| `/utils economy give <player> <importo>` | Aggiunge saldo a un player |
| `/utils economy take <player> <importo>` | Rimuove saldo da un player (controlla sufficienza) |
| `/utils economy set <player> <importo>` | Imposta il saldo di un player |

### Kit

| Comando | Descrizione |
|---------|-------------|
| `/serverkits` | Apri negozio GUI kit (schermata principale) |
| `/serverkits list` | Lista tutti i kit con tipo, prezzo e stato |
| `/serverkits claim <kit>` | Riscatta kit gratuiti o permanenti già sbloccati |
| `/serverkits buy <kit>` | Acquista/riscatta un kit (stesso percorso del click GUI) |
| `/utils kit create <id> [nome...]` | Crea un kit salvando l'inventario corrente (admin) |
| `/utils kit replace <id>` | Aggiorna gli oggetti di un kit esistente |
| `/utils kit delete <id>` | Elimina un kit |
| `/utils kit displayname <id> <nome...>` | Imposta il nome visualizzato di un kit |
| `/utils kit set <id> free|permanent|single <prezzo>` | Imposta il tipo e prezzo di un kit |
| `/utils kit give <player> <id>` | Consegna un kit a un player specificato |

### Teleportazione

| Comando | Descrizione |
|---------|-------------|
| `/utils warp list` | Lista tutti i warp globali configurati |
| `/utils warp setprice <warp> <prezzo>` | Imposta il prezzo per un warp specifico |

### Negozio

| Comando | Descrizione |
|---------|-------------|
| `/shop` | Apri negozio GUI a schede (Kit, Case, TPA) |
| `/shop buy <offerta>` | Esegui acquisto (es. `kit:<id>`, `homes_unlock`, `homes_slot`, `tpa_unlock`, `tpa_cooldown`) |

### Ricarica Config

| Comando | Descrizione |
|---------|-------------|
| `/utils reload` | Ricarica tutti i file di configurazione e aggiorna l'albero comandi in tempo reale |

---

## ⚙️ Comandi di Configurazione Avanzata

### `/utils group displayname <group> <nome...>`

Cambia la "parola" del gruppo interno (quella che appare nel prefisso). Scrive su `serverwelcome-groups.toml` e riapplica il prefisso ai player online.

### `/utils prefix clear <player>`

Rimuove un prefisso personalizzato impostato in precedenza, ripristinando quello del gruppo del player.

### `/utils interaction block add|remove|list`

Gestisci l'elenco dei blocchi i cui click sono bloccati in survival (oltre a quelli di default like beds).

### `/utils warp setprice <warp> <prezzo>

Imposta o modifica il prezzo (in valuta economica) per l'uso di un warp. L'addebito avviene solo al completamento del teletrasporto.

---
---

*Tutti i comandi supportano i colori `&` in chat. Nei file di configurazione TOML usa il simbolo `§`.*