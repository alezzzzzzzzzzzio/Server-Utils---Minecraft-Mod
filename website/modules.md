# Server Utils — Sistema Modulare

Il sistema modulare (introduzione nella versione **0.10.0**) è il cuore organizzativo di Server Utils. Ogni funzionalità principale è un modulo indipendente che può essere attivato o disattivato senza perdere dati o configurazioni.

---

## 📦 Panoramica Moduli

| Modulo | Funzionalità Principale | Dipendenze | Comandi Admin |
|--------|------------------------|------------|---------------|
| `welcome` | Benvenuto e dialoghi | Nessuno | `/utils welcome` |
| `prefix` | Prefissi e gruppi | Nessuno | `/utils prefix`, `/utils group` |
| `perms` | Gruppi interni e permessi | Nessuno | `/utils group` |
| `interaction` | Restrizioni sopravvivenza | Nessuno | `/utils interaction` |
| `economy` | Economia e ricompense | Opzionale: `kits` | `/utils economy` |
| `kits` | Kit system e negozio | Opzionale: `economy` | `/serverkits`, `/utils kit` |
| `teleportation` | Homes, Warps, TPA | Opzionale: `economy` | `/utils warp`, `/tpa`, `/sethome`, `/home` |

---

## ⚙️ Stato Moduli

Lo stato attuale è salvato in `run/config/serverwelcome-modules.toml`:

```toml
[modules]
welcome = true
prefix = true
perms = true
interaction = true
economy = true
kits = true
teleportation = true
```

- **`true`**: modulo attivo, i suoi comandi sono nell'albero, i listener sono attivi.
- **`false`**: modulo disattivato, i suoi comandi spariscono dall'albero (`Comands.sendCommands` gating), i listener non eseguono nulla, il join salta le fasi relative.

### Modifica in tempo reale

Usa i comandi admin:

```powershell
# Disattiva il modulo economy
/utils module disable economy

# Riattiva il modulo kits
/utils module enable kits
```

In entrambi i casi, la modifica viene salvata immediatamente in `serverwelcome-modules.toml` e applicata in tempo reale.

---

## 🔗 Dipendenze Tra Moduli

| Modulo | Dipendenza Obbligatoria | Dipendenza Opzionale |
|--------|------------------------|----------------------|
| `economy` | Nessuna | `kits` (se disattivato, i kit a pagamento diventano inacquisti) |
| `kits` | `economy` opzionale | Nessuna |
| `teleportation` | `economy` opzionale | Nessuna |
| Altri moduli | Nessuna | — |

### Comportamento con dipendenze disattivate

- Se `economy` è **disattivato**:
  - I kit `permanent` e `single` mostrano "[economia disattivata]" e non sono acquistabili.
  - I kit `free` e i `permanent` già sbloccati rimangono funzionanti.
  - Le ricompense economia (guadagno tempo giocato, mob/player kill) non vengono erogate.
  - Il negozio mostra icona e lore "Economia disattivata".
  - Riattivando `economy`, tutte le funzionalità tornano operative senza perdere dati.

- Se `teleportation` è **disattivato**:
  - Comandi homes/warps/TPA rimossi dall'albero.
  - Dati player preservati (home, warp, richieste TPA) e ripristinati al riattivazione.
  - Cooldown e costi non vengono applicati fino a riattivazione.

- Se `kits` è **disattivato**:
  - Comandi `/serverkits` e `/utils kit ...` rimossi.
  - Negozio GUI sostituito da messaggio "Modulo kits disattivato".
  - Kit già creati e sblocchi permanenti preservati.

---

## 📜 Storia Sviluppo Moduli

| Versione | Modifiche |
|----------|-----------|
| **0.10.0** | Introduzione sistema modulare. Moduli base: `welcome`, `prefix`, `perms`, `interaction`, `economy`, `kits`. Comandi `module list/enable/disable`. Migrazione automatica config. |
| **0.11.0** | Aggiunto modulo `teleportation` (homes/warps/TPA con sottomoduli). Negozio generico a schede sostituisce `KitShopMenu`. 10 moduli totali (inclusi sottomoduli `homes`, `warps`, `tpa` sotto `teleportation`). |

---

## 🛠️ Sottomoduli di Teleportation

Il modulo `teleportation` contiene tre sottomoduli indipendenti (ciascuno può essere attivato/disattivato tramite il modulo padre):

### `homes`

- Comandi: `/sethome`, `/home`, `/delhome`, `/homes`.
- Configurazione in `teleportation.homes.*` di `serverwelcome-common.toml`.
- Dipendenza opzionale da `economy` (costi sblocco slot, upgrade).

### `warps`

- Comandi: `/warp`, `/warps`, `/setwarp`, `/delwarp`.
- Warp globali in `serverwelcome-warps.toml`.
- Permessi: `serverwelcome.warps.admin`, `serverwelcome.warps.use`.

### `tpa`

- Comandi: `/tpa`, `/tpaccept`, `/tpdeny`, `/tpcancel`.
- Configurazione in `teleportation.tpa.*`.
- Richieste con scadenza, cooldown, upgrade cooldown.

Per attivare/disattivare un sottomodulo specifico, si usa il modulo padre:

```powershell
# Disattiva solo i warps (mantenendo homes e TPA attivi)
/utils module disable warps

# Riattiva solo homes
/utils module enable homes
```

---
---

*Lo stato dei moduli è persistente: viene salvato in `serverwelcome-modules.toml` e ricaricato all'avvio e dopo `/utils reload`.*