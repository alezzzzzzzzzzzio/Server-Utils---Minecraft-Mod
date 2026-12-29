package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.teleport.warps.Warp;
import com.serverwelcome.teleport.warps.WarpManager;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

/**
 * Comandi del sottomodulo Warps.
 *
 * <p>Pubblici (gated sul modulo {@code warps}): {@code /warp [nome]}, {@code /warps}.
 * {@code /setwarp <nome>} e {@code /delwarp <nome>} richiedono il permesso admin o
 * {@code serverwelcome.warps.admin}. Admin: {@code /utils warp list} e
 * {@code /utils warp setprice <warp> <prezzo>}.</p>
 */
public final class WarpsCommands {
    private static final SuggestionProvider<CommandSourceStack> WARP_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(WarpManager.ids(), builder);

    private WarpsCommands() {}

    public static void registerPublic(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("warp")
                .requires(source -> ModuleManager.isEnabled(ModuleId.WARPS))
                .executes(WarpsCommands::listSelf)
                .then(Commands.argument("nome", StringArgumentType.word())
                        .suggests(WARP_SUGGESTIONS)
                        .executes(WarpsCommands::warp)));

        dispatcher.register(Commands.literal("warps")
                .requires(source -> ModuleManager.isEnabled(ModuleId.WARPS))
                .executes(WarpsCommands::listSelf));

        dispatcher.register(Commands.literal("setwarp")
                .requires(WarpsCommands::canManageFromSource)
                .then(Commands.argument("nome", StringArgumentType.word())
                        .executes(WarpsCommands::setWarp)));

        dispatcher.register(Commands.literal("delwarp")
                .requires(WarpsCommands::canManageFromSource)
                .then(Commands.argument("nome", StringArgumentType.word())
                        .suggests(WARP_SUGGESTIONS)
                        .executes(WarpsCommands::delWarp)));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> adminNode() {
        return Commands.literal("warp")
                .then(Commands.literal("list")
                        .executes(WarpsCommands::adminList))
                .then(Commands.literal("setprice")
                        .then(Commands.argument("warp", StringArgumentType.word())
                                .suggests(WARP_SUGGESTIONS)
                                .then(Commands.argument("prezzo", DoubleArgumentType.doubleArg(0.0, 1000000.0))
                                        .executes(WarpsCommands::setPrice))));
    }

    /**
     * Permesso per {@code /setwarp} e {@code /delwarp}: modulo warps attivo e, per un
     * player, admin oppure {@code serverwelcome.warps.admin}; per console/command block
     * il permesso del command source (OP level 2).
     */
    private static boolean canManageFromSource(CommandSourceStack source) {
        if (!ModuleManager.isEnabled(ModuleId.WARPS)) {
            return false;
        }
        // Identità reale del chiamante (mai getPlayer(): /execute as può sostituirlo).
        ServerPlayer player = PermissionManager.callerPlayer(source);
        if (player == null) {
            return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
        }
        return WarpManager.canManage(player);
    }

    // ------------------------------------------------------------------
    // Comandi pubblici
    // ------------------------------------------------------------------

    private static int listSelf(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        WarpManager.sendWarpList(player);
        return Command.SINGLE_SUCCESS;
    }

    private static int warp(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        return WarpManager.teleportWarp(player, StringArgumentType.getString(context, "nome"))
                ? Command.SINGLE_SUCCESS
                : 0;
    }

    private static int setWarp(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        String name = StringArgumentType.getString(context, "nome");
        WarpManager.AdminResult result = WarpManager.setWarp(player, name);
        return switch (result.status()) {
            case OK_CREATED -> {
                send(source, tr(source, "warps.set.created", result.warp().name()), ChatFormatting.GREEN);
                SoundService.set(player);
                yield Command.SINGLE_SUCCESS;
            }
            case OK_UPDATED -> {
                send(source, tr(source, "warps.set.updated", result.warp().name()), ChatFormatting.GREEN);
                SoundService.set(player);
                yield Command.SINGLE_SUCCESS;
            }
            default -> warpAdminError(source, result.status(), name);
        };
    }

    private static int delWarp(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String name = StringArgumentType.getString(context, "nome");
        WarpManager.AdminResult result = WarpManager.deleteWarp(name);
        if (result.status() == WarpManager.AdminStatus.OK_DELETED) {
            send(source, tr(source, "warps.del.ok", result.warp().name()), ChatFormatting.GREEN);
            SoundService.delete(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        return warpAdminError(source, result.status(), name);
    }

    // ------------------------------------------------------------------
    // Admin: /utils warp list|setprice
    // ------------------------------------------------------------------

    private static int adminList(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<Warp> warps = WarpManager.warps();
        if (warps.isEmpty()) {
            send(source, tr(source, "warps.list.empty"), ChatFormatting.GRAY);
            return Command.SINGLE_SUCCESS;
        }
        send(source, tr(source, "warps.admin.list.header", String.valueOf(warps.size())), ChatFormatting.AQUA);
        for (Warp warp : warps) {
            send(source, tr(source, "warps.admin.list.entry", warp.name(), warp.dimension().toString(),
                    formatCoord(warp.x()), formatCoord(warp.y()), formatCoord(warp.z()),
                    EconomyManager.format(warp.price())), ChatFormatting.GRAY);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int setPrice(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "warp");
        double price = DoubleArgumentType.getDouble(context, "prezzo");
        WarpManager.AdminResult result = WarpManager.setPrice(id, price);
        if (result.status() == WarpManager.AdminStatus.OK_PRICE) {
            send(source, tr(source, "warps.admin.setprice.ok", result.warp().name(),
                    EconomyManager.format(result.warp().price())), ChatFormatting.GREEN);
            SoundService.set(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        return warpAdminError(source, result.status(), id);
    }

    private static int warpAdminError(CommandSourceStack source, WarpManager.AdminStatus status, String name) {
        SoundService.error(source.getPlayer());
        switch (status) {
            case INVALID_NAME -> send(source, tr(source, "warps.err.invalidName"), ChatFormatting.RED);
            case INVALID_PRICE -> send(source, tr(source, "warps.err.invalidPrice"), ChatFormatting.RED);
            case NOT_FOUND -> send(source, tr(source, "warps.err.notFound", name), ChatFormatting.RED);
            case SAVE_FAILED -> send(source, tr(source, "warps.err.save"), ChatFormatting.RED);
            default -> send(source, tr(source, "warps.err.generic"), ChatFormatting.RED);
        }
        ConfigManager.debug("Comando warp di {}: errore {}", source.getTextName(), status);
        return 0;
    }

    private static String formatCoord(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)), false);
    }
}
