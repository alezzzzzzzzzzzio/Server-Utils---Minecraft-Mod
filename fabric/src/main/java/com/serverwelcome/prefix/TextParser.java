package com.serverwelcome.prefix;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Utility per i testi del prefisso: sostituzione dei placeholder e parsing dei
 * codici colore legacy.
 */
public final class TextParser {
    /** Codice sezione (§): usato nei file di configurazione. */
    public static final char SECTION = '\u00A7';
    /** Ampersand (&): alternativa comoda per i comandi in chat (dove § non è digitabile). */
    public static final char AMPERSAND = '&';

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(player|rank|server|seconds|count)}");

    private TextParser() {}

    /**
     * Sostituisce {@code {player}} e {@code {rank}} in un solo passaggio: i valori
     * inseriti non vengono reinterpretati come placeholder. Gli altri placeholder
     * noti (es. {@code {server}}) restano letterali.
     */
    public static String applyPlaceholders(String template, String playerName, String rank) {
        return applyPlaceholders(template, Map.of(
                "player", playerName == null ? "" : playerName,
                "rank", rank == null ? "" : rank));
    }

    /**
     * Se {@code value} inizia con codici di formattazione legacy (es. {@code &9},
     * {@code §2}, {@code &l&9}) e il placeholder e' preceduto (ignorando eventuali
     * codici di formato) da una parentesi aperta ({@code [}, {@code (}, {@code <},
     * {@code &#123;}), copia quei codici subito prima della parentesi: la parentesi
     * aperta prende cosi' lo stesso colore del nome del gruppo (es.
     * {@code §6[§9Helper] §f} da {@code §6[{rank}] §f} con rank {@code &9Helper}).
     */
    public static String hoistLeadingStyle(String template, String placeholder, String value) {
        if (template == null || template.isEmpty() || placeholder == null || placeholder.isEmpty()
                || value == null || value.isEmpty()) {
            return template == null ? "" : template;
        }
        int index = template.indexOf(placeholder);
        if (index < 0) {
            return template;
        }
        String leading = leadingFormatting(value);
        if (leading.isEmpty()) {
            return template;
        }
        int pos = index;
        while (pos >= 2 && isLegacyCodeAt(template, pos - 2)) {
            pos -= 2;
        }
        if (pos <= 0) {
            return template;
        }
        char before = template.charAt(pos - 1);
        if (before != '[' && before != '(' && before != '<' && before != '{') {
            return template;
        }
        int insertAt = pos - 1;
        return template.substring(0, insertAt) + leading + template.substring(insertAt);
    }

    private static String leadingFormatting(String value) {
        int i = 0;
        while (i + 1 < value.length() && (value.charAt(i) == SECTION || value.charAt(i) == AMPERSAND)
                && ChatFormatting.getByCode(value.charAt(i + 1)) != null) {
            i += 2;
        }
        return value.substring(0, i);
    }

    private static boolean isLegacyCodeAt(String text, int index) {
        if (index < 0 || index + 1 >= text.length()) {
            return false;
        }
        char c = text.charAt(index);
        return (c == SECTION || c == AMPERSAND) && ChatFormatting.getByCode(text.charAt(index + 1)) != null;
    }

    /**
     * Sostituisce i placeholder {@code {player}}, {@code {rank}}, {@code {server}},
     * {@code {seconds}}, {@code {count}} presenti in {@code values} in un solo passaggio;
     * i placeholder senza valore restano letterali e i valori inseriti non vengono
     * reinterpretati.
     */
    public static String applyPlaceholders(String template, Map<String, String> values) {
        if (template == null || template.isEmpty()) {
            return "";
        }
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder(template.length() + 16);
        while (matcher.find()) {
            String replacement = values.get(matcher.group(1));
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement != null ? replacement : matcher.group()));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * Rende leggibile un testo con {@code §} nei log (il logger rimuove i codici
     * sezione): sostituisce {@code §} con {@code &}.
     */
    public static String toLogText(String text) {
        return text == null ? "" : text.replace(SECTION, AMPERSAND);
    }

    /**
     * Converte un testo con codici legacy in {@code Component}.
     *
     * <p>Codici riconosciuti (preceduti da {@code §} oppure {@code &}):
     * {@code 0-9} e {@code a-f} (colori), {@code k-o} (stili), {@code r} (reset).
     * Un codice non valido (es. {@code &} seguito da una lettera qualsiasi) resta
     * testo letterale.</p>
     */
    public static MutableComponent parseLegacy(String text) {
        MutableComponent result = Component.literal("");
        if (text == null || text.isEmpty()) {
            return result;
        }

        Style style = Style.EMPTY;
        StringBuilder run = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if ((c == SECTION || c == AMPERSAND) && i + 1 < text.length()) {
                ChatFormatting formatting = ChatFormatting.getByCode(text.charAt(i + 1));
                if (formatting != null) {
                    if (run.length() > 0) {
                        result.append(Component.literal(run.toString()).setStyle(style));
                        run.setLength(0);
                    }
                    style = style.applyLegacyFormat(formatting);
                    i += 2;
                    continue;
                }
            }
            run.append(c);
            i++;
        }
        if (run.length() > 0) {
            result.append(Component.literal(run.toString()).setStyle(style));
        }
        return result;
    }
}
