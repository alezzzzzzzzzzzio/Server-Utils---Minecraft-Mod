package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.teleport.tpa.TpaManager;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Comandi pubblici del sottomodulo TPA (gated sul modulo {@code tpa}):
 * {@code /tpa <player>}, {@code /tpaccept [player]}, {@code /tpdeny [player]},
 * {@code /tpcancel}.
 */
public final class TpaCommands {
    private TpaCommands() {}

    public static void registerPublic(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tpa")
                .requires(source -> ModuleManager.isEnabled(ModuleId.TPA))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(TpaCommands::tpa)));

        dispatcher.register(Commands.literal("tpaccept")
                .requires(source -> ModuleManager.isEnabled(ModuleId.TPA))
                .executes(context -> accept(context, null))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> accept(context, EntityArgument.getPlayer(context, "player")))));

        dispatcher.register(Commands.literal("tpdeny")
                .requires(source -> ModuleManager.isEnabled(ModuleId.TPA))
                .executes(context -> deny(context, null))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> deny(context, EntityArgument.getPlayer(context, "player")))));

        dispatcher.register(Commands.literal("tpcancel")
                .requires(source -> ModuleManager.isEnabled(ModuleId.TPA))
                .executes(TpaCommands::cancel));
    }

    private static int tpa(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer sender = requirePlayer(source);
        if (sender == null) {
            return 0;
        }
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        return TpaManager.sendRequest(sender, target) ? Command.SINGLE_SUCCESS : 0;
    }

    private static int accept(CommandContext<CommandSourceStack> context, ServerPlayer requestedSender) {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = requirePlayer(source);
        if (target == null) {
            return 0;
        }
        return TpaManager.acceptRequest(target, requestedSender) ? Command.SINGLE_SUCCESS : 0;
    }

    private static int deny(CommandContext<CommandSourceStack> context, ServerPlayer requestedSender) {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = requirePlayer(source);
        if (target == null) {
            return 0;
        }
        return TpaManager.denyRequest(target, requestedSender) ? Command.SINGLE_SUCCESS : 0;
    }

    private static int cancel(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = requirePlayer(source);
        if (player == null) {
            return 0;
        }
        return TpaManager.cancelOutgoing(player) ? Command.SINGLE_SUCCESS : 0;
    }

    private static ServerPlayer requirePlayer(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(Messages.tr(Lang.forSource(source), "common.playerOnly"))
                            .withStyle(ChatFormatting.RED)), false);
        }
        return player;
    }
}
