package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.teleport.homes.HomeManager;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Comandi pubblici del sottomodulo Homes (gated sul modulo {@code homes} e sul modulo
 * principale {@code teleportation}): {@code /sethome [nome]}, {@code /home [nome]},
 * {@code /delhome [nome]}, {@code /homes}.
 */
public final class HomesCommands {
    private static final SuggestionProvider<CommandSourceStack> HOME_SUGGESTIONS = (context, builder) -> {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return SharedSuggestionProvider.suggest(java.util.List.of(), builder);
        }
        return SharedSuggestionProvider.suggest(HomeManager.homesMap(player).keySet(), builder);
    };

    private HomesCommands() {}

    public static void registerPublic(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("sethome")
                .requires(source -> ModuleManager.isEnabled(ModuleId.HOMES))
                .executes(context -> setHome(context, HomeManager.DEFAULT_HOME))
                .then(Commands.argument("nome", StringArgumentType.word())
                        .executes(context -> setHome(context, StringArgumentType.getString(context, "nome")))));

        dispatcher.register(Commands.literal("home")
                .requires(source -> ModuleManager.isEnabled(ModuleId.HOMES))
                .executes(context -> home(context, HomeManager.DEFAULT_HOME))
                .then(Commands.argument("nome", StringArgumentType.word())
                        .suggests(HOME_SUGGESTIONS)
                        .executes(context -> home(context, StringArgumentType.getString(context, "nome")))));

        dispatcher.register(Commands.literal("delhome")
                .requires(source -> ModuleManager.isEnabled(ModuleId.HOMES))
                .executes(context -> delHome(context, HomeManager.DEFAULT_HOME))
                .then(Commands.argument("nome", StringArgumentType.word())
                        .suggests(HOME_SUGGESTIONS)
                        .executes(context -> delHome(context, StringArgumentType.getString(context, "nome")))));

        dispatcher.register(Commands.literal("homes")
                .requires(source -> ModuleManager.isEnabled(ModuleId.HOMES))
                .executes(HomesCommands::homes));
    }

    private static int setHome(CommandContext<CommandSourceStack> context, String name) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        return HomeManager.setHome(player, name) ? Command.SINGLE_SUCCESS : 0;
    }

    private static int home(CommandContext<CommandSourceStack> context, String name) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        return HomeManager.teleportHome(player, name) ? Command.SINGLE_SUCCESS : 0;
    }

    private static int delHome(CommandContext<CommandSourceStack> context, String name) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        return HomeManager.deleteHome(player, name) ? Command.SINGLE_SUCCESS : 0;
    }

    private static int homes(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        HomeManager.sendHomesList(player);
        return Command.SINGLE_SUCCESS;
    }

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)), false);
    }
}
