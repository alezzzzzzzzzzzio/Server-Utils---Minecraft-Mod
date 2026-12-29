package com.serverwelcome.economy;

/**
 * Esito di un acquisto nel negozio (sblocco di una funzione, potenziamento, ecc.).
 * Restituito dai moduli al negozio, che invia il messaggio localizzato al player.
 *
 * @param status esito dell'operazione
 * @param price prezzo applicato (o richiesto in caso di saldo insufficiente)
 * @param balance saldo del player dopo l'operazione (o attuale in caso di errore)
 */
public record PurchaseResult(Status status, double price, double balance) {
    public enum Status {
        /** Acquisto completato. */
        OK,
        /** La funzione o il potenziamento è già stato acquistato. */
        ALREADY_OWNED,
        /** Serve prima sbloccare la funzione principale. */
        NO_ACCESS,
        /** Livello massimo o slot massimi già raggiunti. */
        MAX_REACHED,
        /** Il modulo Economia è disattivato e l'acquisto è a pagamento. */
        ECONOMY_DISABLED,
        /** Saldo insufficiente. */
        INSUFFICIENT,
        /** Il modulo della funzione è disattivato. */
        MODULE_DISABLED,
        /** Salvataggio dei dati fallito. */
        SAVE_FAILED
    }

    public boolean ok() {
        return status == Status.OK;
    }

    public static PurchaseResult of(Status status, double price, double balance) {
        return new PurchaseResult(status, EconomyManager.normalize(price), EconomyManager.normalize(balance));
    }

    public static PurchaseResult error(Status status, double price, double balance) {
        return of(status, price, balance);
    }
}
