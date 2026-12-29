package com.serverwelcome.kit;

import java.util.Locale;

/**
 * Tipi di kit del negozio.
 */
public enum KitType {
    /** Gratuito: riscattabile sempre, senza costi. */
    FREE("free"),
    /** Sblocco permanente: si paga una volta e resta disponibile per sempre. */
    PERMANENT("permanent"),
    /** Acquisto singolo: si paga ogni volta; ogni acquisto consegna il kit una volta. */
    SINGLE("single");

    private final String id;

    KitType(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    /** Converte {@code free}/{@code permanent}/{@code single} (case-insensitive); {@code null} se sconosciuto. */
    public static KitType fromId(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "free" -> FREE;
            case "permanent" -> PERMANENT;
            case "single" -> SINGLE;
            default -> null;
        };
    }
}
