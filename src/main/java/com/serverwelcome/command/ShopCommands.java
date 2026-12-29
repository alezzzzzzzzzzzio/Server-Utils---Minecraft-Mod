package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.shop.ShopCatalog;
import com.serverwelcome.shop.ShopMenu;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Comando pubblico del negozio generico: {@code /shop} (apre la GUI) e
 * {@code /shop buy <offerta>} (stesso percorso d'acquisto del click, utile anche da
 * console con {@code execute as <player> run shop buy ...}). Disponibile solo se almeno
 * una categoria del negozio è attiva (kit, case, TPA).
 */
public final class ShopCommands {
    private static final SuggestionProvider<CommandSourceStack> OFFER_SUGGESTIONS = (context, builder) -> {
        ServerPlayer player = context.getSource().getPlayer();
        List<String> ids = player == null ? List.of() : ShopCatalog.availableOfferIds(player);
        return SharedSuggestionProvider.suggest(ids, builder);
    };

    private ShopCommands() {}

    public static void registerPublic(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("shop")
                .requires(source -> ShopCatalog.shopAvailable())
                .executes(ShopCommands::open)
                .then(Commands.literal("buy")
                        .then(Commands.argument("offerta", StringArgumentType.word())
                                .suggests(OFFER_SUGGESTIONS)
                                .executes(ShopCommands::buy))));
    }

    private static int open(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        ShopMenu.open(player, null);
        ConfigManager.debug("Comando /shop di {}: negozio aperto (offerte disponibili: {}, categorie attive: {})",
                player.getGameProfile().name(), ShopCatalog.availableOfferIds(player).size(),
                com.serverwelcome.shop.ShopCategory.available().size());
        return Command.SINGLE_SUCCESS;
    }

    private static int buy(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        String offerId = StringArgumentType.getString(context, "offerta");
        return ShopCatalog.buy(player, offerId) ? Command.SINGLE_SUCCESS : 0;
    }

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)), false);
    }
}
