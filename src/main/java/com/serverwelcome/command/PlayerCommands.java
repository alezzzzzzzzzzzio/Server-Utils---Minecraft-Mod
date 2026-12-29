package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.player.PlayerCommand;
import com.serverwelcome.player.PlayerConfig;
import com.serverwelcome.player.PlayerManager;
import com.serverwelcome.player.PlayerMenus;
import com.serverwelcome.player.PlayerPermissions;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import org.jspecify.annotations.Nullable;

/**
 * Comandi del modulo <b>Player Management</b> (modulo {@code player}, attivabile con
 * {@code /utils player enable|disable} o {@code /utils module ...}).
 *
 * <p>Comandi giocatore/amministrativi registrati direttamente:
 * {@code /feed [player]}, {@code /heal [player]}, {@code /fly [player]},
 * {@code /god [player]}, {@code /enderchest [player]}, {@code /workbench}, {@code /hat},
 * {@code /ping [player]}, {@code /playtime [player]}, {@code /invsee <player>},
 * {@code /trash}, {@code /repair [all]}.</p>
 *
 * <p>Ogni comando compare nell'albero (e nei suggerimenti) solo se il modulo è attivo,
 * il flag {@code player.<comando>} è true e il command source ha il permesso
 * {@code serverutils.<comando>} (o {@code .others} per l'argomento giocatore, o OP
 * level 2 / console). Le condizioni sono rivalutate dal server a ogni esecuzione;
 * disattivando il modulo o il singolo comando i comandi spariscono e non sono
 * utilizzabili nemmeno tramite percorsi alternativi (execute, funzioni, console).</p>
 */
public final class PlayerCommands {
    private static final Component PREFIX = Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA);

    /** Suggerimenti con i nomi dei giocatori online (usati dagli argomenti [player]). */
    private static final SuggestionProvider<CommandSourceStack> ONLINE_PLAYERS = (context, builder) -> {
        MinecraftServer server = context.getSource().getServer();
        if (server == null || server.getPlayerList() == null) {
            return SharedSuggestionProvider.suggest(List.of(), builder);
        }
        List<String> names = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            names.add(player.getGameProfile().name());
        }
        return SharedSuggestionProvider.suggest(names, builder);
    };

    private PlayerCommands() {}

    @FunctionalInterface
    private interface TargetHandler {
        int run(CommandContext<CommandSourceStack> context, @Nullable String targetName);
    }

    // ------------------------------------------------------------------
    // Albero admin: /utils player enable|disable
    // ------------------------------------------------------------------

    /**
     * Sotto-albero {@code /utils player} (sempre disponibile per gli admin, anche a
     * modulo spento, perché serve a riattivarlo): {@code enable} e {@code disable}
     * riusano la stessa logica di {@code /utils module enable|disable player}.
     */
    public static LiteralArgumentBuilder<CommandSourceStack> adminNode() {
        return Commands.literal("player")
                .then(Commands.literal("enable")
                        .executes(context -> ModuleCommands.toggleModule(context, ModuleId.PLAYER, true)))
                .then(Commands.literal("disable")
                        .executes(context -> ModuleCommands.toggleModule(context, ModuleId.PLAYER, false)));
    }

    // ------------------------------------------------------------------
    // Registrazione dei comandi
    // ------------------------------------------------------------------

    public static void registerPublic(CommandDispatcher<CommandSourceStack> dispatcher) {
        registerTargetCommand(dispatcher, PlayerCommand.FEED, PlayerCommands::feed);
        registerTargetCommand(dispatcher, PlayerCommand.HEAL, PlayerCommands::heal);
        registerTargetCommand(dispatcher, PlayerCommand.FLY, PlayerCommands::fly);
        registerTargetCommand(dispatcher, PlayerCommand.GOD, PlayerCommands::god);
        registerTargetCommand(dispatcher, PlayerCommand.ENDERCHEST, PlayerCommands::enderChest);
        registerTargetCommand(dispatcher, PlayerCommand.PING, PlayerCommands::ping);
        registerTargetCommand(dispatcher, PlayerCommand.PLAYTIME, PlayerCommands::playtime);

        dispatcher.register(Commands.literal(PlayerCommand.WORKBENCH.id())
                .requires(source -> canUse(source, PlayerCommand.WORKBENCH))
                .executes(PlayerCommands::workbench));
        dispatcher.register(Commands.literal(PlayerCommand.HAT.id())
                .requires(source -> canUse(source, PlayerCommand.HAT))
                .executes(PlayerCommands::hat));
        dispatcher.register(Commands.literal(PlayerCommand.TRASH.id())
                .requires(source -> canUse(source, PlayerCommand.TRASH))
                .executes(PlayerCommands::trash));

        dispatcher.register(Commands.literal(PlayerCommand.INVSEE.id())
                .requires(source -> canUse(source, PlayerCommand.INVSEE))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(ONLINE_PLAYERS)
                        .executes(PlayerCommands::invsee)));

        dispatcher.register(Commands.literal(PlayerCommand.REPAIR.id())
                .requires(PlayerCommands::canUseRepair)
                .executes(PlayerCommands::repair)
                .then(Commands.literal("all")
                        .requires(PlayerCommands::canUseRepairAll)
                        .executes(PlayerCommands::repairAll)));
    }

    /**
     * Registra un comando con {@code [player]} opzionale: senza argomento serve il
     * permesso base (e un player, non la console); con l'argomento serve il permesso
     * {@code .others} e il nodo argomento suggerisce i giocatori online.
     */
    private static void registerTargetCommand(CommandDispatcher<CommandSourceStack> dispatcher, PlayerCommand command,
            TargetHandler handler) {
        dispatcher.register(Commands.literal(command.id())
                .requires(source -> canUse(source, command))
                .executes(context -> handler.run(context, null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(source -> canUseOthers(source, command))
                        .suggests(ONLINE_PLAYERS)
                        .executes(context -> handler.run(context, StringArgumentType.getString(context, "player")))));
    }

    // ------------------------------------------------------------------
    // Condizioni dei comandi (permessi + modulo + flag di config)
    // ------------------------------------------------------------------

    private static boolean moduleAndCommandActive(PlayerCommand command) {
        return ModuleManager.isActive(ModuleId.PLAYER) && PlayerConfig.isCommandEnabled(command);
    }

    /** Visibilità del comando: modulo e flag attivi, permesso base oppure {@code .others}. */
    public static boolean canUse(CommandSourceStack source, PlayerCommand command) {
        if (!moduleAndCommandActive(command)) {
            return false;
        }
        if (PlayerPermissions.has(source, PlayerPermissions.base(command))) {
            return true;
        }
        PermissionNode<Boolean> others = PlayerPermissions.others(command);
        return others != null && PlayerPermissions.has(source, others);
    }

    /** Visibilità dell'argomento {@code <player>}: modulo e flag attivi + permesso {@code .others}. */
    public static boolean canUseOthers(CommandSourceStack source, PlayerCommand command) {
        if (!moduleAndCommandActive(command)) {
            return false;
        }
        PermissionNode<Boolean> others = PlayerPermissions.others(command);
        return others != null && PlayerPermissions.has(source, others);
    }

    /** {@code /repair} è visibile con {@code serverutils.repair} oppure con {@code repair.all} (se repairAllEnabled). */
    private static boolean canUseRepair(CommandSourceStack source) {
        if (!moduleAndCommandActive(PlayerCommand.REPAIR)) {
            return false;
        }
        return PlayerPermissions.has(source, PlayerPermissions.REPAIR)
                || (PlayerConfig.repairAllEnabled() && PlayerPermissions.has(source, PlayerPermissions.REPAIR_ALL));
    }

    private static boolean canUseRepairAll(CommandSourceStack source) {
        return moduleAndCommandActive(PlayerCommand.REPAIR)
                && PlayerConfig.repairAllEnabled()
                && PlayerPermissions.has(source, PlayerPermissions.REPAIR_ALL);
    }

    /**
     * Riga compatta dei comandi Player Management disponibili per il source (usata da
     * {@code /utils help}): mostra solo i comandi visibili con i permessi correnti.
     */
    public static String availableCommandsSummary(CommandSourceStack source) {
        List<String> parts = new ArrayList<>();
        for (PlayerCommand command : PlayerCommand.values()) {
            if (!canUse(source, command)) {
                continue;
            }
            boolean base = PlayerPermissions.has(source, PlayerPermissions.base(command));
            boolean others = command.hasOthers() && canUseOthers(source, command);
            parts.add("/" + usage(command, base, others, canUseRepairAll(source)));
        }
        return String.join(", ", parts);
    }

    private static String usage(PlayerCommand command, boolean base, boolean others, boolean repairAll) {
        return switch (command) {
            case FEED, HEAL, FLY, GOD, ENDERCHEST, PING, PLAYTIME ->
                    base && others ? command.id() + " [player]" : (others ? command.id() + " <player>" : command.id());
            case INVSEE -> command.id() + " <player>";
            case REPAIR -> base && repairAll ? "repair [all]" : (base ? "repair" : "repair all");
            default -> command.id();
        };
    }

    // ------------------------------------------------------------------
    // Risoluzione del destinatario
    // ------------------------------------------------------------------

    /**
     * Risolve il destinatario di un comando con {@code [player]}. Restituisce null (dopo
     * aver inviato il messaggio d'errore) se non è possibile procedere:
     * <ul>
     *   <li>senza argomento: serve un player (la console deve specificare il giocatore) e
     *       il permesso base;</li>
     *   <li>con argomento: serve il permesso {@code .others} e il giocatore deve essere
     *       online (messaggio localizzato se offline).</li>
     * </ul>
     */
    private static @Nullable ServerPlayer resolveTarget(CommandContext<CommandSourceStack> context, PlayerCommand command,
            @Nullable String targetName) {
        CommandSourceStack source = context.getSource();
        if (targetName == null) {
            ServerPlayer actor = source.getPlayer();
            if (actor == null) {
                send(source, tr(source, "player.consoleUsage", command.id()), ChatFormatting.RED);
                return null;
            }
            if (!PlayerPermissions.has(source, PlayerPermissions.base(command))) {
                sendNoPermission(source, PlayerPermissions.base(command));
                return null;
            }
            return actor;
        }
        if (!canUseOthers(source, command)) {
            sendNoPermission(source, PlayerPermissions.others(command));
            return null;
        }
        String name = targetName.trim();
        ServerPlayer target = source.getServer().getPlayerList().getPlayerByName(name);
        if (target == null) {
            send(source, tr(source, "player.offline", name), ChatFormatting.RED);
            SoundService.error(source.getPlayer());
            return null;
        }
        return target;
    }

    // ------------------------------------------------------------------
    // /feed [player]
    // ------------------------------------------------------------------

    private static int feed(CommandContext<CommandSourceStack> context, @Nullable String targetName) {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = resolveTarget(context, PlayerCommand.FEED, targetName);
        if (target == null) {
            return 0;
        }
        PlayerManager.feed(target);
        ServerPlayer actor = source.getPlayer();
        if (actor == target) {
            send(source, tr(source, "player.feed.self"), ChatFormatting.GREEN);
        } else {
            send(source, tr(source, "player.feed.other", target.getGameProfile().name()), ChatFormatting.GREEN);
            notify(target, "player.feed.target", source.getTextName());
        }
        SoundService.success(target);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /heal [player]
    // ------------------------------------------------------------------

    private static int heal(CommandContext<CommandSourceStack> context, @Nullable String targetName) {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = resolveTarget(context, PlayerCommand.HEAL, targetName);
        if (target == null) {
            return 0;
        }
        PlayerManager.heal(target);
        ServerPlayer actor = source.getPlayer();
        if (actor == target) {
            send(source, tr(source, "player.heal.self"), ChatFormatting.GREEN);
        } else {
            send(source, tr(source, "player.heal.other", target.getGameProfile().name()), ChatFormatting.GREEN);
            notify(target, "player.heal.target", source.getTextName());
        }
        SoundService.success(target);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /fly [player]
    // ------------------------------------------------------------------

    private static int fly(CommandContext<CommandSourceStack> context, @Nullable String targetName) {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = resolveTarget(context, PlayerCommand.FLY, targetName);
        if (target == null) {
            return 0;
        }
        ServerPlayer actor = source.getPlayer();
        boolean self = actor == target;
        PlayerManager.FlyResult result = PlayerManager.toggleFly(target);
        if (result == PlayerManager.FlyResult.NOT_APPLICABLE) {
            if (self) {
                send(source, tr(source, "player.fly.notApplicable"), ChatFormatting.RED);
            } else {
                send(source, tr(source, "player.fly.notApplicableOther", target.getGameProfile().name()),
                        ChatFormatting.RED);
            }
            SoundService.error(target);
            return 0;
        }
        boolean on = result == PlayerManager.FlyResult.ENABLED;
        ChatFormatting color = on ? ChatFormatting.GREEN : ChatFormatting.YELLOW;
        if (self) {
            send(source, tr(source, on ? "player.fly.self.on" : "player.fly.self.off"), color);
        } else {
            send(source, tr(source, on ? "player.fly.other.on" : "player.fly.other.off",
                    target.getGameProfile().name()), color);
            notify(target, on ? "player.fly.target.on" : "player.fly.target.off", source.getTextName());
        }
        if (on) {
            SoundService.success(target);
        } else {
            SoundService.click(target);
        }
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /god [player]
    // ------------------------------------------------------------------

    private static int god(CommandContext<CommandSourceStack> context, @Nullable String targetName) {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = resolveTarget(context, PlayerCommand.GOD, targetName);
        if (target == null) {
            return 0;
        }
        ServerPlayer actor = source.getPlayer();
        boolean self = actor == target;
        boolean on = PlayerManager.toggleGod(target);
        ChatFormatting color = on ? ChatFormatting.GREEN : ChatFormatting.YELLOW;
        if (self) {
            send(source, tr(source, on ? "player.god.self.on" : "player.god.self.off"), color);
        } else {
            send(source, tr(source, on ? "player.god.other.on" : "player.god.other.off",
                    target.getGameProfile().name()), color);
            notify(target, on ? "player.god.target.on" : "player.god.target.off", source.getTextName());
        }
        if (on) {
            SoundService.success(target);
        } else {
            SoundService.click(target);
        }
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /enderchest [player]
    // ------------------------------------------------------------------

    private static int enderChest(CommandContext<CommandSourceStack> context, @Nullable String targetName) {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = resolveTarget(context, PlayerCommand.ENDERCHEST, targetName);
        if (target == null) {
            return 0;
        }
        ServerPlayer actor = source.getPlayer();
        if (actor == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        if (actor == target) {
            PlayerMenus.openEnderChest(actor);
            ConfigManager.debug("Comando enderchest di {}: ender chest personale aperto", actor.getGameProfile().name());
        } else {
            PlayerMenus.openEnderChestOther(actor, target);
            send(source, tr(source, "player.enderchest.viewing", target.getGameProfile().name()), ChatFormatting.YELLOW);
            ConfigManager.debug("Comando enderchest di {}: ender chest di {} aperto in sola lettura",
                    actor.getGameProfile().name(), target.getGameProfile().name());
        }
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /ping [player]
    // ------------------------------------------------------------------

    private static int ping(CommandContext<CommandSourceStack> context, @Nullable String targetName) {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = resolveTarget(context, PlayerCommand.PING, targetName);
        if (target == null) {
            return 0;
        }
        int ms = PlayerManager.ping(target);
        ServerPlayer actor = source.getPlayer();
        if (actor == target) {
            send(source, tr(source, "player.ping.self", String.valueOf(ms)), ChatFormatting.GREEN);
        } else {
            send(source, tr(source, "player.ping.other", target.getGameProfile().name(), String.valueOf(ms)),
                    ChatFormatting.GREEN);
        }
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /playtime [player]
    // ------------------------------------------------------------------

    private static int playtime(CommandContext<CommandSourceStack> context, @Nullable String targetName) {
        CommandSourceStack source = context.getSource();
        if (targetName == null) {
            ServerPlayer target = resolveTarget(context, PlayerCommand.PLAYTIME, null);
            if (target == null) {
                return 0;
            }
            send(source, tr(source, "player.playtime.self",
                    formatPlaytime(source, PlayerManager.getPlaytimeSeconds(target))), ChatFormatting.GREEN);
            return Command.SINGLE_SUCCESS;
        }
        if (!canUseOthers(source, PlayerCommand.PLAYTIME)) {
            sendNoPermission(source, PlayerPermissions.others(PlayerCommand.PLAYTIME));
            return 0;
        }
        String name = targetName.trim();
        MinecraftServer server = source.getServer();
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        long seconds;
        String displayName;
        if (online != null) {
            seconds = PlayerManager.getPlaytimeSeconds(online);
            displayName = online.getGameProfile().name();
        } else {
            OptionalLong stored = PlayerManager.getOfflinePlaytime(server, name);
            if (stored.isEmpty()) {
                send(source, tr(source, "player.notFound", name), ChatFormatting.RED);
                SoundService.error(source.getPlayer());
                return 0;
            }
            seconds = stored.getAsLong();
            displayName = name;
        }
        send(source, tr(source, "player.playtime.other", displayName, formatPlaytime(source, seconds)),
                ChatFormatting.GREEN);
        return Command.SINGLE_SUCCESS;
    }

    /** Formatta i secondi in giorni, ore e minuti (unità localizzate: g/h/m in italiano, d/h/m in inglese). */
    private static String formatPlaytime(CommandSourceStack source, long seconds) {
        long safe = Math.max(0L, seconds);
        long days = safe / 86400L;
        long hours = (safe % 86400L) / 3600L;
        long minutes = (safe % 3600L) / 60L;
        return tr(source, "player.playtime.format", String.valueOf(days), String.valueOf(hours),
                String.valueOf(minutes));
    }

    // ------------------------------------------------------------------
    // /workbench
    // ------------------------------------------------------------------

    private static int workbench(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer actor = source.getPlayer();
        if (actor == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        PlayerMenus.openWorkbench(actor);
        ConfigManager.debug("Comando workbench di {}: crafting table virtuale aperta", actor.getGameProfile().name());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /hat
    // ------------------------------------------------------------------

    private static int hat(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer actor = source.getPlayer();
        if (actor == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        PlayerManager.HatResult result = PlayerManager.swapHat(actor);
        switch (result) {
            case EMPTY -> {
                send(source, tr(source, "player.hat.empty"), ChatFormatting.YELLOW);
                SoundService.error(actor);
                return 0;
            }
            case REMOVED -> {
                send(source, tr(source, "player.hat.removed"), ChatFormatting.GREEN);
                SoundService.set(actor);
            }
            case WORN -> {
                ItemStack head = actor.getItemBySlot(EquipmentSlot.HEAD);
                send(source, tr(source, "player.hat.worn", head.getHoverName().getString()), ChatFormatting.GREEN);
                SoundService.set(actor);
            }
        }
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /trash
    // ------------------------------------------------------------------

    private static int trash(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer actor = source.getPlayer();
        if (actor == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        PlayerMenus.openTrash(actor);
        ConfigManager.debug("Comando trash di {}: cestino temporaneo aperto", actor.getGameProfile().name());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /invsee <player>
    // ------------------------------------------------------------------

    private static int invsee(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer viewer = source.getPlayer();
        if (viewer == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        String name = StringArgumentType.getString(context, "player").trim();
        ServerPlayer target = source.getServer().getPlayerList().getPlayerByName(name);
        if (target == null) {
            send(source, tr(source, "player.offline", name), ChatFormatting.RED);
            SoundService.error(viewer);
            return 0;
        }
        boolean editable = PlayerConfig.invseeEditable();
        PlayerMenus.openInvsee(viewer, target);
        send(source, tr(source, editable ? "player.invsee.openedEditable" : "player.invsee.openedReadOnly",
                target.getGameProfile().name()), ChatFormatting.YELLOW);
        ConfigManager.debug("Comando invsee di {}: inventario di {} aperto ({})", viewer.getGameProfile().name(),
                target.getGameProfile().name(), editable ? "modificabile" : "sola lettura");
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /repair [all]
    // ------------------------------------------------------------------

    private static int repair(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer actor = source.getPlayer();
        if (actor == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        if (!PlayerPermissions.has(source, PlayerPermissions.REPAIR)) {
            sendNoPermission(source, PlayerPermissions.REPAIR);
            return 0;
        }
        PlayerManager.RepairResult result = PlayerManager.repairMainHand(actor);
        switch (result) {
            case NO_ITEM -> {
                send(source, tr(source, "player.repair.noItem"), ChatFormatting.YELLOW);
                SoundService.error(actor);
                return 0;
            }
            case NOT_DAMAGEABLE -> {
                send(source, tr(source, "player.repair.notDamageable"), ChatFormatting.YELLOW);
                SoundService.error(actor);
                return 0;
            }
            case ALREADY_FULL -> {
                send(source, tr(source, "player.repair.alreadyFull"), ChatFormatting.YELLOW);
                SoundService.click(actor);
                return 0;
            }
            case REPAIRED -> {
                send(source, tr(source, "player.repair.repaired", actor.getMainHandItem().getHoverName().getString()),
                        ChatFormatting.GREEN);
                SoundService.success(actor);
            }
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int repairAll(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer actor = source.getPlayer();
        if (actor == null) {
            send(source, tr(source, "common.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        if (!canUseRepairAll(source)) {
            if (!PlayerConfig.repairAllEnabled()) {
                send(source, tr(source, "player.repair.allDisabled"), ChatFormatting.RED);
            } else {
                sendNoPermission(source, PlayerPermissions.REPAIR_ALL);
            }
            return 0;
        }
        int repaired = PlayerManager.repairAll(actor);
        if (repaired <= 0) {
            send(source, tr(source, "player.repair.allNone"), ChatFormatting.YELLOW);
            SoundService.click(actor);
            return 0;
        }
        send(source, tr(source, "player.repair.allDone", String.valueOf(repaired)), ChatFormatting.GREEN);
        SoundService.success(actor);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // Helper messaggi
    // ------------------------------------------------------------------

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static void sendNoPermission(CommandSourceStack source, @Nullable PermissionNode<Boolean> node) {
        send(source, tr(source, "player.noPermission", node == null ? "?" : node.getNodeName()), ChatFormatting.RED);
        SoundService.error(source.getPlayer());
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> PREFIX.copy().append(Component.literal(text).withStyle(color)), false);
    }

    /** Notifica privata al destinatario di un comando eseguito su di lui da un altro (nella sua lingua). */
    private static void notify(ServerPlayer target, String key, Object... args) {
        String text = Messages.tr(Lang.forPlayer(target), key, args);
        target.sendSystemMessage(PREFIX.copy().append(Component.literal(text).withStyle(ChatFormatting.AQUA)));
    }
}
