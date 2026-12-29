package com.serverwelcome.text;

import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Lingue supportate per i testi mostrati ai player, scelte in base alla lingua del
 * client ({@code ServerPlayer#clientInformation().language()}, es. {@code it_it}, {@code en_us}).
 *
 * <p>L'inglese ({@link #EN}) è usato per i codici {@code en}, {@code en_*}/{@code en-*};
 * qualsiasi altra lingua usa l'italiano ({@link #IT}) come predefinito. Per console e
 * command block (nessun client) si usa {@link #IT}. I log del server restano in italiano.</p>
 */
public enum Lang {
    IT,
    EN;

    /** Converte un codice lingua del client (es. {@code en_us}) nella lingua supportata. */
    public static Lang of(@Nullable String languageCode) {
        if (languageCode != null) {
            String code = languageCode.toLowerCase(Locale.ROOT);
            if (code.equals("en") || code.startsWith("en_") || code.startsWith("en-")) {
                return EN;
            }
        }
        return IT;
    }

    /** Lingua del client del player; {@code null} o non player → {@link #IT}. */
    public static Lang forPlayer(@Nullable ServerPlayer player) {
        return player == null ? IT : of(player.clientInformation().language());
    }

    /** Lingua del command source: quella del player, altrimenti {@link #IT} (console, command block). */
    public static Lang forSource(CommandSourceStack source) {
        return forPlayer(source.getPlayer());
    }
}
