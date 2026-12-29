# Server Utils — Domande Frequenti

## ❓ La mod è lato client?

No. **Server Utils è una mod solo lato server** (`dist = Dist.DEDICATED_SERVER`). I giocatori possono unirsi al server senza aver installato nulla. L'unico requisito è che il server abbia la mod attiva.

---

## ❓ Ho bisogno di LuckPerms?

No. La mod include un sistema di gruppi interni gestito direttamente. Tuttavia, se il tuo server usa già LuckPerms, la mod tenterà di integrarsi con esso (cadendo sui gruppi interni se non disponibile).

---

## ❓ I giocatori vedono i comandi nel loro chat?

No. I sottocomandi amministrativi di `/utils` sono protetti da `requires` e non compaiono nell'albero comandi dei player non autorizzati. I comandi pubblici (`/balance`, `/serverkits`, `/shop`, home, warp, TPA) sono eseguibili da tutti, subordinatamente al modulo attivo.

---

## ❓ Come faccio a resettare tutto o configurare da zero?

Puoi cancellare tutti i file di configurazione nella cartella `run/config/`. Al prossimo avvio del server, la mod li rigenererà automaticamente coi valori di default. **Attenzione**: questo cancellerà dati player come saldi, case, warp, kit sbloccati.

---

## ❓ Posso usare i colori `§` nei comandi?

Sì. Nei file di configurazione TOML usa il simbolo `§` (es. `prefixColor = "§c"`). Nei comandi in chat usa `&` (es. `/utils prefix set me &c[Capo]`).

---

## ❓ Come si passa dalla lingua italiana a quella inglese?

I testi sono automatici: se il client del player ha impostazioni `en` o `en_us`, i messaggi saranno in inglese. Altrimenti sono in italiano. Non c'è una impostazione esplicita per cambiare lingua: dipende dalla lingua del client Minecraft.

---

## ❓ Cosa succede se disattivo il modulo economy?

- I guadagni (tempo giocato, kill mob/player) si fermano.
- I comandi `/balance`, `/utils economy ...` mostrano lo stato attuale.
- I kit `permanent` e `single` diventano inacquisti con messaggio "[economia disattivata]".
- I kit `free` e i `permanent` già sbloccati continuano a funzionare.
- Il negozio GUI mostra "Economia disattivata" al posto del saldo.
- Riattivando economy, tutto torna come prima senza perdite.

---

## ❓ I warp richiedono economy?

No, i warp sono indipendenti. Puoi usarli anche senza economy attivata. Tuttavia, se economy è attiva, puoi impostare un prezzo per ciascun warp (l'addebito avviene solo a teletrasporto riuscito).

---

## ❓ Come faccio a dare un kit a un player specifico?

Usa il comando admin:

```powershell
/utils kit give <player> <id>
```

Dove `<id>` è l'identificativo del kit (es. `starter`, `vip`). Il giocatore riceverà immediatamente gli oggetti nell'inventario (se c'è spazio, altrimenti gli oggetti cadranno a piedi).

---

## ❓ Posso personalizzare i messaggi di errore?

Sì. I messaggi sono localizzati in italiano e inglese automaticamente. Puoi aggiungere traduzioni personalizzate modificando le chiavi nei file di lingua generati (o sovrascrivendo i valori nelle sezioni `[welcome]`, `[economy]` ecc. del config TOML).

---

## ❓ Il server crasha all'avvio. Cosa controllo?

1. Verifica che la versione NeoForge sia **21.11.42** (corrispondente a Minecraft 1.21.11).
2. Assicurati che Java 21 sia disponibile (`java --version`).
3. Controlla il log della cartella `run/` per errori di caricamento configurazione.
4. Verifica che non ci siano altri mod che usino lo stesso ID mod (`serverwelcome`) in conflitto.

Se il problema persista, consulta `VERIFICHE_TECNICHE.md` nella cartella superiore del progetto per note dettagliate sui test eseguiti.