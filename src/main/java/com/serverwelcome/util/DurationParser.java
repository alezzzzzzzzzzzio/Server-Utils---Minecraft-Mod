package com.serverwelcome.util;

import java.util.List;
import java.util.OptionalLong;

/**
 * Converte durate scritte dall'utente in secondi.
 *
 * <p>Formati accettati:</p>
 * <ul>
 *   <li>numero intero semplice: secondi (es. {@code 300} = 300 s; compatibile con i comandi precedenti);</li>
 *   <li>una o più componenti {@code <intero><unità>} anche senza spazi (es. {@code 1s}, {@code 30m},
 *       {@code 2h}, {@code 1d}, {@code 1d12h}, {@code 1h 30m}); unità: {@code s} = secondi,
 *       {@code m} = minuti, {@code h} = ore, {@code d} = giorni (maiuscole/minuscole indifferenti).</li>
 * </ul>
 *
 * <p>Non sono ammessi decimali, unità sconosciute o valori negativi. In caso di formato non valido
 * o overflow restituisce {@link OptionalLong#empty()}; la verifica del range (min/max) resta al
 * chiamante, che conosce i limiti della propria impostazione.</p>
 */
public final class DurationParser {
    public static final long SECONDS_PER_MINUTE = 60L;
    public static final long SECONDS_PER_HOUR = 3600L;
    public static final long SECONDS_PER_DAY = 86400L;

    /** Esempi suggeriti nei comandi. */
    public static final List<String> EXAMPLES = List.of("30s", "5m", "15m", "1h", "1d");

    private DurationParser() {}

    /**
     * Converte {@code raw} in secondi. Un numero intero senza unità è interpretato come secondi.
     *
     * @return secondi, oppure vuoto se il formato non è valido o il valore va in overflow
     */
    public static OptionalLong parse(String raw) {
        if (raw == null) {
            return OptionalLong.empty();
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return OptionalLong.empty();
        }
        try {
            if (text.chars().allMatch(c -> c >= '0' && c <= '9')) {
                return OptionalLong.of(Long.parseLong(text));
            }
            long total = 0L;
            boolean any = false;
            int i = 0;
            int length = text.length();
            while (i < length) {
                while (i < length && Character.isWhitespace(text.charAt(i))) {
                    i++;
                }
                if (i >= length) {
                    break;
                }
                int start = i;
                while (i < length && text.charAt(i) >= '0' && text.charAt(i) <= '9') {
                    i++;
                }
                if (i == start) {
                    return OptionalLong.empty();
                }
                long value = Long.parseLong(text.substring(start, i));
                while (i < length && Character.isWhitespace(text.charAt(i))) {
                    i++;
                }
                if (i >= length) {
                    return OptionalLong.empty();
                }
                char unit = Character.toLowerCase(text.charAt(i++));
                long multiplier = switch (unit) {
                    case 's' -> 1L;
                    case 'm' -> SECONDS_PER_MINUTE;
                    case 'h' -> SECONDS_PER_HOUR;
                    case 'd' -> SECONDS_PER_DAY;
                    default -> -1L;
                };
                if (multiplier < 0L) {
                    return OptionalLong.empty();
                }
                total = Math.addExact(total, Math.multiplyExact(value, multiplier));
                any = true;
            }
            return any ? OptionalLong.of(total) : OptionalLong.empty();
        } catch (ArithmeticException | NumberFormatException e) {
            return OptionalLong.empty();
        }
    }

    /**
     * Formatta i secondi in forma compatta con unità (es. {@code 1d 12h 30m 5s}; {@code 0s});
     * utile per messaggi e documentazione.
     */
    public static String format(long seconds) {
        if (seconds <= 0L) {
            return "0s";
        }
        long remaining = seconds;
        StringBuilder sb = new StringBuilder();
        long days = remaining / SECONDS_PER_DAY;
        remaining %= SECONDS_PER_DAY;
        long hours = remaining / SECONDS_PER_HOUR;
        remaining %= SECONDS_PER_HOUR;
        long minutes = remaining / SECONDS_PER_MINUTE;
        remaining %= SECONDS_PER_MINUTE;
        if (days > 0) {
            sb.append(days).append('d');
        }
        if (hours > 0) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(hours).append('h');
        }
        if (minutes > 0) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(minutes).append('m');
        }
        if (remaining > 0) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(remaining).append('s');
        }
        return sb.toString();
    }
}
