package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.login.LoginConfig;
import com.serverwelcome.login.LoginManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import com.serverwelcome.util.DurationParser;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Comandi del modulo Login.
 *
 * <p>Pubblici (disponibili solo con il modulo attivo): {@code /register <password>
 * <conferma>} (alias {@code /reg}), {@code /login <password>} (alias {@code /l}),
 * {@code /changepassword <vecchia> <nuova>}, {@code /premium [confirm]}. Sono gli unici
 * comandi consentiti a un player non ancora autenticato (vedi
 * {@code LoginGuardMixin} / {@link LoginManager#isAllowedLockedCommand(String)}).</p>
 *
 * <p>Admin sotto {@code /utils} (modulo attivo, permesso admin): {@code /utils login
 * settings|timeout <durata>|lockout <durata>}, {@code /utils login spawn [set [player]|clear]}
 * (spawn temporaneo di login/registrazione), {@code /utils login status <player>},
 * {@code /utils login reset <player>} (azzera la password), {@code /utils login
 * unpremium <player>} (rimuove il flag premium).</p>
 */
public final class LoginCommands {
    private static final SuggestionProvider<CommandSourceStack> PLAYER_SUGGESTIONS =
            (context, builder) -> {
                Set<String> seen = new LinkedHashSet<>();
                List<String> names = new ArrayList<>();
                MinecraftServer server = context.getSource().getServer();
                if (server != null && server.getPlayerList() != null) {
                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        String name = player.getGameProfile().name();
                        if (seen.add(name.toLowerCase(Locale.ROOT))) {
                            names.add(name);
                        }
                    }
                }
                for (String name : LoginManager.knownNames()) {
                    if (seen.add(name.toLowerCase(Locale.ROOT))) {
                        names.add(name);
                    }
                }
                return SharedSuggestionProvider.suggest(names, builder);
            };

    private LoginCommands() {}

    public static void registerPublic(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String alias : List.of("register", "reg")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(LoginCommands::moduleEnabled)
                    .then(Commands.argument("password", StringArgumentType.word())
                            .then(Commands.argument("conferma", StringArgumentType.word())
                                    .executes(LoginCommands::register))));
        }
        for (String alias : List.of("login", "l")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(LoginCommands::moduleEnabled)
                    .then(Commands.argument("password", StringArgumentType.word())
                            .executes(LoginCommands::login)));
        }
        dispatcher.register(Commands.literal("changepassword")
                .requires(LoginCommands::moduleEnabled)
                .then(Commands.argument("vecchia", StringArgumentType.word())
                        .then(Commands.argument("nuova", StringArgumentType.word())
                                .executes(LoginCommands::changePassword))));
        dispatcher.register(Commands.literal("premium")
                .requires(LoginCommands::moduleEnabled)
                .executes(LoginCommands::premiumInfo)
                .then(Commands.literal("confirm")
                        .executes(LoginCommands::premiumConfirm)));
    }

    private static final SuggestionProvider<CommandSourceStack> DURATION_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(DurationParser.EXAMPLES, builder);

    /** Nodo admin {@code /utils login ...} (registrato con adminGate(ModuleId.LOGIN)). */
    public static LiteralArgumentBuilder<CommandSourceStack> adminNode() {
        return Commands.literal("login")
                .executes(LoginCommands::adminSettings)
                .then(Commands.literal("settings")
                        .executes(LoginCommands::adminSettings))
                .then(Commands.literal("timeout")
                        .then(Commands.argument("durata", StringArgumentType.string())
                                .suggests(DURATION_SUGGESTIONS)
                                .executes(LoginCommands::adminTimeout)))
                .then(Commands.literal("lockout")
                        .then(Commands.argument("durata", StringArgumentType.string())
                                .suggests(DURATION_SUGGESTIONS)
                                .executes(LoginCommands::adminLockout)))
                .then(Commands.literal("spawn")
                        .executes(LoginCommands::adminSpawnStatus)
                        .then(Commands.literal("set")
                                .executes(context -> adminSpawnSet(context, null))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(context -> adminSpawnSet(context,
                                                EntityArgument.getPlayer(context, "player")))))
                        .then(Commands.literal("clear")
                                .executes(LoginCommands::adminSpawnClear)))
                .then(Commands.literal("status")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(PLAYER_SUGGESTIONS)
                                .executes(LoginCommands::adminStatus)))
                .then(Commands.literal("reset")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(PLAYER_SUGGESTIONS)
                                .executes(LoginCommands::adminReset)))
                .then(Commands.literal("unpremium")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(PLAYER_SUGGESTIONS)
                                .executes(LoginCommands::adminUnpremium)));
    }

    private static boolean moduleEnabled(CommandSourceStack source) {
        return ModuleManager.isActive(ModuleId.LOGIN);
    }

    private static int register(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return playerOnly(context);
        }
        int result = LoginManager.handleRegister(player,
                StringArgumentType.getString(context, "password"),
                StringArgumentType.getString(context, "conferma"));
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int login(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return playerOnly(context);
        }
        int result = LoginManager.handleLogin(player, StringArgumentType.getString(context, "password"));
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int changePassword(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return playerOnly(context);
        }
        int result = LoginManager.handleChangePassword(player,
                StringArgumentType.getString(context, "vecchia"),
                StringArgumentType.getString(context, "nuova"));
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int premiumInfo(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return playerOnly(context);
        }
        return LoginManager.handlePremiumInfo(player) != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int premiumConfirm(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return playerOnly(context);
        }
        return LoginManager.handlePremiumConfirm(player) != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int adminSettings(CommandContext<CommandSourceStack> context) {
        int result = LoginManager.adminSettings(context.getSource());
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int adminTimeout(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String raw = StringArgumentType.getString(context, "durata");
        OptionalLong parsed = DurationParser.parse(raw);
        if (parsed.isEmpty() || parsed.getAsLong() < LoginConfig.MIN_LOGIN_TIMEOUT_SECONDS
                || parsed.getAsLong() > LoginConfig.MAX_LOGIN_TIMEOUT_SECONDS) {
            source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(Messages.tr(Lang.forSource(source), "login.err.timeout",
                            String.valueOf(LoginConfig.MIN_LOGIN_TIMEOUT_SECONDS),
                            String.valueOf(LoginConfig.MAX_LOGIN_TIMEOUT_SECONDS))).withStyle(ChatFormatting.RED)), false);
            return 0;
        }
        int result = LoginManager.adminSetTimeout(source, (int) parsed.getAsLong());
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int adminLockout(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String raw = StringArgumentType.getString(context, "durata");
        OptionalLong parsed = DurationParser.parse(raw);
        if (parsed.isEmpty() || parsed.getAsLong() < LoginConfig.MIN_LOCKOUT_SECONDS
                || parsed.getAsLong() > LoginConfig.MAX_LOCKOUT_SECONDS) {
            source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(Messages.tr(Lang.forSource(source), "login.err.lockoutSetting",
                            String.valueOf(LoginConfig.MIN_LOCKOUT_SECONDS),
                            String.valueOf(LoginConfig.MAX_LOCKOUT_SECONDS))).withStyle(ChatFormatting.RED)), false);
            return 0;
        }
        int result = LoginManager.adminSetLockout(source, (int) parsed.getAsLong());
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int adminSpawnStatus(CommandContext<CommandSourceStack> context) {
        int result = LoginManager.adminSpawnStatus(context.getSource());
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int adminSpawnSet(CommandContext<CommandSourceStack> context, ServerPlayer explicitTarget)
            throws CommandSyntaxException {
        ServerPlayer target = explicitTarget != null ? explicitTarget : context.getSource().getPlayer();
        int result = LoginManager.adminSetLoginSpawn(context.getSource(), target);
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int adminSpawnClear(CommandContext<CommandSourceStack> context) {
        int result = LoginManager.adminClearLoginSpawn(context.getSource());
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int adminStatus(CommandContext<CommandSourceStack> context) {
        int result = LoginManager.adminStatus(context.getSource(),
                StringArgumentType.getString(context, "player"));
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int adminReset(CommandContext<CommandSourceStack> context) {
        int result = LoginManager.adminReset(context.getSource(),
                StringArgumentType.getString(context, "player"));
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int adminUnpremium(CommandContext<CommandSourceStack> context) {
        int result = LoginManager.adminUnpremium(context.getSource(),
                StringArgumentType.getString(context, "player"));
        return result != 0 ? Command.SINGLE_SUCCESS : 0;
    }

    private static int playerOnly(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Component message = Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(Messages.tr(Lang.forSource(source), "login.needPlayer"))
                        .withStyle(ChatFormatting.RED));
        source.sendSuccess(() -> message, false);
        return 0;
    }
}
