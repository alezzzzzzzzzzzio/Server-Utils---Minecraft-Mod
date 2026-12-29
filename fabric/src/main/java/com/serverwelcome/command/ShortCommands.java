package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Modulo {@code shortcommands} (0.22.0): scorciatoie per i comandi admin più usati.
 *
 * <ul>
 *   <li>{@code /day} — imposta l'orario a giorno (1000 tick) nella dimensione del chiamante;</li>
 *   <li>{@code /night} — imposta l'orario a notte (13000 tick) nella dimensione del chiamante;</li>
 *   <li>{@code /creative}, {@code /survival}, {@code /adventure}, {@code /spectator [player]} —
 *       impostano la modalità di gioco del chiamante oppure del player indicato.</li>
 * </ul>
 *
 * <p>Tutti i comandi compaiono solo con il modulo {@code shortcommands} attivo e richiedono lo
 * stesso permesso admin degli altri comandi di gestione ({@code serverwelcome.admin}, OP level 2,
 * {@code PermissionAPI}, oppure permesso del command source per console/RCON/command block):
 * il controllo passa da {@link ServerWelcomeCommands#canAdmin(CommandSourceStack)}, che usa
 * l'identità reale del chiamante (mai l'entity di {@code /execute as}).</p>
 */
public final class ShortCommands {
    private static final long DAY_TICKS = 1000L;
    private static final long NIGHT_TICKS = 13000L;

    private static final Predicate<CommandSourceStack> GATE =
            source -> ModuleManager.isEnabled(ModuleId.SHORT_COMMANDS) && ServerWelcomeCommands.canAdmin(source);

    private ShortCommands() {}

    /** Registra i comandi abbreviati (chiamato da {@link ServerWelcomeCommands#register}). */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("day")
                .requires(GATE)
                .executes(ShortCommands::day));
        dispatcher.register(Commands.literal("night")
                .requires(GATE)
                .executes(ShortCommands::night));
        registerGameMode(dispatcher, "creative", GameType.CREATIVE);
        registerGameMode(dispatcher, "survival", GameType.SURVIVAL);
        registerGameMode(dispatcher, "adventure", GameType.ADVENTURE);
        registerGameMode(dispatcher, "spectator", GameType.SPECTATOR);
    }

    private static void registerGameMode(CommandDispatcher<CommandSourceStack> dispatcher, String literal, GameType mode) {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(literal)
                .requires(GATE)
                .executes(context -> setGameMode(context, mode, null));
        node.then(Commands.argument("player", EntityArgument.player())
                .executes(context -> setGameMode(context, mode, EntityArgument.getPlayer(context, "player"))));
        dispatcher.register(node);
    }

    // ------------------------------------------------------------------
    // /day, /night
    // ------------------------------------------------------------------

    private static int day(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        level.setDayTime(DAY_TICKS);
        send(source, "short.day.ok", ChatFormatting.GREEN);
        ConfigManager.debug("ShortCommands: /day di {} -> orario {} tick (giorno) in {}",
                source.getTextName(), DAY_TICKS, level.dimension().identifier());
        return Command.SINGLE_SUCCESS;
    }

    private static int night(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        level.setDayTime(NIGHT_TICKS);
        send(source, "short.night.ok", ChatFormatting.GREEN);
        ConfigManager.debug("ShortCommands: /night di {} -> orario {} tick (notte) in {}",
                source.getTextName(), NIGHT_TICKS, level.dimension().identifier());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /creative, /survival, /adventure, /spectator [player]
    // ------------------------------------------------------------------

    private static int setGameMode(CommandContext<CommandSourceStack> context, GameType mode, ServerPlayer target)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = target != null ? target : source.getPlayer();
        if (player == null) {
            send(source, "short.err.playerOnly", ChatFormatting.RED);
            return 0;
        }
        player.setGameMode(mode);
        String modeId = modeId(mode);
        String sourceModeName = Messages.tr(Lang.forSource(source), "short.gamemode." + modeId);
        ServerPlayer caller = source.getPlayer();
        boolean self = target == null || (caller != null && target.getUUID().equals(caller.getUUID()));
        if (self) {
            send(source, "short.gamemode.self", ChatFormatting.GREEN, sourceModeName);
        } else {
            send(source, "short.gamemode.other", ChatFormatting.GREEN, player.getGameProfile().name(), sourceModeName);
            String targetModeName = Messages.tr(Lang.forPlayer(player), "short.gamemode." + modeId);
            String targetText = Messages.tr(Lang.forPlayer(player), "short.gamemode.target", targetModeName);
            player.sendSystemMessage(Component.literal(targetText).withStyle(ChatFormatting.GREEN));
        }
        ConfigManager.debug("ShortCommands: {} ha impostato la modalita' di gioco di {} a {}",
                source.getTextName(), player.getGameProfile().name(), modeId);
        return Command.SINGLE_SUCCESS;
    }

    private static String modeId(GameType mode) {
        return switch (mode) {
            case CREATIVE -> "creative";
            case SURVIVAL -> "survival";
            case ADVENTURE -> "adventure";
            case SPECTATOR -> "spectator";
        };
    }

    private static void send(CommandSourceStack source, String key, ChatFormatting color, Object... args) {
        String text = Messages.tr(Lang.forSource(source), key, args);
        source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)), false);
        ConfigManager.debug("ShortCommands: messaggio a {}: {}", source.getTextName(), text);
    }
}
