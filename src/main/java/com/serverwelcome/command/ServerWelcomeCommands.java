package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Comandi admin di ServerWelcome.
 *
 * <p>Fase 1: {@code /serverwelcome reload} è funzionante; gli altri sottocomandi
 * sono registrati come scheletro e verranno completati nelle fasi 2-4.</p>
 */
public final class ServerWelcomeCommands {
    private static final Component PREFIX = Component.literal("[ServerWelcome] ").withStyle(ChatFormatting.AQUA);

    private static final SuggestionProvider<CommandSourceStack> GROUP_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(ConfigManager.groups().ids(), builder);

    private ServerWelcomeCommands() {}

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("serverwelcome")
                .requires(ServerWelcomeCommands::canAdmin)
                .then(Commands.literal("reload")
                        .executes(ServerWelcomeCommands::reload))
                .then(Commands.literal("welcome")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> notImplemented(context, "welcome", "Fase 4"))))
                .then(Commands.literal("prefix")
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("prefix", StringArgumentType.greedyString())
                                                .executes(context -> notImplemented(context, "prefix set", "Fase 3")))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(context -> notImplemented(context, "prefix clear", "Fase 3")))))
                .then(Commands.literal("group")
                        .then(Commands.literal("get")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(context -> notImplemented(context, "group get", "Fase 2"))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("group", StringArgumentType.word())
                                                .suggests(GROUP_SUGGESTIONS)
                                                .executes(context -> notImplemented(context, "group set", "Fase 2")))))));
    }

    /**
     * Fase 1: controllo temporaneo con OP level 2 (1.21.11: {@code Permissions.COMMANDS_GAMEMASTER}).
     * Fase 2: gruppo interno (serverwelcome.admin) -> OP -> PermissionAPI.
     */
    private static boolean canAdmin(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String caller = source.getTextName();

        ConfigManager.ReloadOutcome outcome = ConfigManager.reloadFromCommand();
        if (!outcome.success()) {
            send(source, Component.literal("Reload fallita: " + outcome.error()
                    + " (gruppi precedenti mantenuti, dettagli in console).").withStyle(ChatFormatting.RED));
            ServerWelcomeMod.LOGGER.warn("Reload config richiesta da {}: fallita ({})", caller, outcome.error());
            return 0;
        }

        StringBuilder message = new StringBuilder("Configurazione ricaricata: ")
                .append(outcome.groupCount())
                .append(outcome.groupCount() == 1 ? " gruppo" : " gruppi")
                .append(" (")
                .append(outcome.groupIds().isEmpty() ? "nessuno" : String.join(", ", outcome.groupIds()))
                .append("); debug=")
                .append(ConfigManager.isDebug() ? "on" : "off")
                .append('.');
        if (!outcome.warnings().isEmpty()) {
            message.append(' ').append(outcome.warnings().size()).append(" avvisi in console.");
        }
        send(source, Component.literal(message.toString()).withStyle(ChatFormatting.GREEN));
        return Command.SINGLE_SUCCESS;
    }

    private static int notImplemented(CommandContext<CommandSourceStack> context, String subcommand, String phase) {
        CommandSourceStack source = context.getSource();
        send(source, Component.literal("Il sottocomando '" + subcommand + "' non è ancora implementato (" + phase + ").")
                .withStyle(ChatFormatting.YELLOW));
        ConfigManager.debug("Comando /serverwelcome {} richiesto da {}: scheletro ({})",
                subcommand, source.getTextName(), phase);
        return 0;
    }

    private static void send(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> PREFIX.copy().append(message), false);
    }
}
