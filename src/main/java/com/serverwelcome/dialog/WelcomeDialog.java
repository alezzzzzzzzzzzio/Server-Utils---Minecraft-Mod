package com.serverwelcome.dialog;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.perms.InternalGroups;
import com.serverwelcome.prefix.TextParser;
import com.serverwelcome.text.Lang;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerPlayer;

/**
 * Dialog di benvenuto basato sul {@link NoticeDialog} vanilla di Minecraft 1.21.11.
 *
 * <p>Testi da {@code [welcome]} di {@code serverwelcome-common.toml} con placeholder
 * {@code {player}} e {@code {server}} e colori legacy {@code §}/{@code &}. Il dialog
 * non mette in pausa il gioco ({@code pause=false}), si chiude con ESC o con il
 * pulsante ({@code afterAction=CLOSE}, pulsante senza azione server).</p>
 *
 * <p>Flag {@code serverwelcome:welcomed} (dentro {@code PlayerPersisted}) per
 * {@code welcome.firstJoinOnly}. In caso di eccezione in apertura, con
 * {@code welcome.fallbackToChat=true} gli stessi testi vengono inviati in chat.</p>
 */
public final class WelcomeDialog {
    /** Chiave nel persistent data del player (dentro PlayerPersisted): dialog già inviato. */
    public static final String KEY_WELCOMED = "serverwelcome:welcomed";

    private WelcomeDialog() {}

    // ------------------------------------------------------------------
    // Trigger: join e comando
    // ------------------------------------------------------------------

    /**
     * Invia il dialog al join secondo {@code welcome.firstJoinOnly}: con {@code true}
     * solo se {@code serverwelcome:welcomed} non è {@code true}; con {@code false} a
     * ogni join. Marca il flag se il dialog è stato consegnato (o inviato in chat
     * tramite fallback).
     */
    public static void sendOnJoin(ServerPlayer player) {
        String name = player.getGameProfile().name();
        boolean firstJoinOnly = ServerWelcomeConfig.WELCOME_FIRST_JOIN_ONLY.get();
        boolean alreadyWelcomed = isWelcomed(player);

        if (firstJoinOnly && alreadyWelcomed) {
            ServerWelcomeMod.LOGGER.info("Join di {}: dialog di benvenuto non inviato (già accolto, firstJoinOnly=true)", name);
            return;
        }

        if (open(player)) {
            markWelcomed(player);
            ServerWelcomeMod.LOGGER.info("Join di {}: dialog di benvenuto inviato ({})",
                    name, alreadyWelcomed ? "firstJoinOnly=false" : "primo ingresso");
        } else {
            ServerWelcomeMod.LOGGER.warn("Join di {}: dialog di benvenuto non consegnato (nessun fallback attivo)", name);
        }
    }

    /**
     * Invia il dialog manualmente (comando {@code /serverwelcome welcome <player>}):
     * ignora {@code welcome.enabled} e {@code welcome.firstJoinOnly} e marca il flag.
     *
     * @return {@code true} se il dialog è stato inviato (o consegnato via fallback chat)
     */
    public static boolean sendManual(ServerPlayer player) {
        boolean delivered = open(player);
        if (delivered) {
            markWelcomed(player);
            ServerWelcomeMod.LOGGER.info("Dialog di benvenuto inviato manualmente a {}", player.getGameProfile().name());
        }
        return delivered;
    }

    // ------------------------------------------------------------------
    // Apertura / costruzione / fallback
    // ------------------------------------------------------------------

    /**
     * Apre il dialog sul client del player. Se l'apertura lancia un'eccezione, logga
     * l'errore e, con {@code welcome.fallbackToChat=true}, invia i testi in chat.
     */
    public static boolean open(ServerPlayer player) {
        String name = player.getGameProfile().name();
        RenderedTexts texts = render(player);
        try {
            NoticeDialog dialog = toDialog(texts);
            player.openDialog(Holder.<Dialog>direct(dialog));
            ConfigManager.debug("Dialog di benvenuto per {} (lang={}): title='{}', body='{}', button='{}'",
                    name, Lang.forPlayer(player), texts.title().getString(), texts.body().getString(), texts.button().getString());
            return true;
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Apertura del dialog di benvenuto fallita per {}", name, e);
            if (ServerWelcomeConfig.WELCOME_FALLBACK_TO_CHAT.get()) {
                sendChatFallback(player, texts);
                return true;
            }
            return false;
        }
    }

    /** Costruisce il {@link NoticeDialog} vanilla dai testi già risolti. */
    private static NoticeDialog toDialog(RenderedTexts texts) {
        CommonDialogData common = new CommonDialogData(
                texts.title(),
                Optional.empty(),          // externalTitle
                true,                      // canCloseWithEscape
                false,                     // pause: NON mette in pausa il gioco
                DialogAction.CLOSE,        // afterAction
                List.of(new PlainMessage(texts.body(), PlainMessage.DEFAULT_WIDTH)),
                List.of());                // inputs

        ActionButton button = new ActionButton(
                new CommonButtonData(texts.button(), CommonButtonData.DEFAULT_WIDTH),
                Optional.empty());         // nessuna azione server: il pulsante chiude il dialog

        return new NoticeDialog(common, button);
    }

    /** Fallback: invia titolo, corpo e pulsante in chat. */
    private static void sendChatFallback(ServerPlayer player, RenderedTexts texts) {
        MutableComponent buttonLine = Component.literal("[").withStyle(ChatFormatting.GRAY)
                .append(texts.button())
                .append(Component.literal("]").withStyle(ChatFormatting.GRAY));
        player.sendSystemMessage(texts.title());
        player.sendSystemMessage(texts.body());
        player.sendSystemMessage(buttonLine);
        ServerWelcomeMod.LOGGER.warn("Dialog di benvenuto non aperto per {}: testi inviati in chat (fallback)",
                player.getGameProfile().name());
    }

    private record RenderedTexts(Component title, Component body, Component button) {}

    private static RenderedTexts render(ServerPlayer player) {
        Lang lang = Lang.forPlayer(player);
        Map<String, String> values = Map.of(
                "player", player.getGameProfile().name(),
                "server", ServerWelcomeConfig.WELCOME_SERVER_NAME.get());
        return new RenderedTexts(
                TextParser.parseLegacy(TextParser.applyPlaceholders(
                        pick(lang, ServerWelcomeConfig.WELCOME_TITLE.get(), ServerWelcomeConfig.WELCOME_TITLE_ENGLISH.get()), values)),
                TextParser.parseLegacy(TextParser.applyPlaceholders(
                        pick(lang, ServerWelcomeConfig.WELCOME_BODY.get(), ServerWelcomeConfig.WELCOME_BODY_ENGLISH.get()), values)),
                TextParser.parseLegacy(TextParser.applyPlaceholders(
                        pick(lang, ServerWelcomeConfig.WELCOME_BUTTON.get(), ServerWelcomeConfig.WELCOME_BUTTON_ENGLISH.get()), values)));
    }

    /**
     * Testo per la lingua del player: con {@link Lang#EN} usa la variante inglese se
     * non vuota, altrimenti il testo predefinito (italiano).
     */
    private static String pick(Lang lang, String base, String english) {
        if (lang == Lang.EN && english != null && !english.isBlank()) {
            return english;
        }
        return base == null ? "" : base;
    }

    // ------------------------------------------------------------------
    // Flag serverwelcome:welcomed
    // ------------------------------------------------------------------

    public static boolean isWelcomed(ServerPlayer player) {
        return InternalGroups.persistedData(player)
                .map(tag -> tag.getBooleanOr(KEY_WELCOMED, false))
                .orElse(false);
    }

    public static void markWelcomed(ServerPlayer player) {
        InternalGroups.persistedDataOrCreate(player).putBoolean(KEY_WELCOMED, true);
    }
}
