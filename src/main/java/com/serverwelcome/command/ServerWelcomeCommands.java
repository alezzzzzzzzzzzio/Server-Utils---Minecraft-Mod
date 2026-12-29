package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.GroupsConfig;
import com.serverwelcome.config.GroupsConfig.Group;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.perms.InternalGroups;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.prefix.PrefixManager;
import com.serverwelcome.prefix.TextParser;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Comandi admin di ServerWelcome.
 *
 * <p>Fase 3: {@code reload}, {@code group get/set}, {@code prefix set/clear} sono
 * funzionanti; {@code welcome} è scheletro per la Fase 4.</p>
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
                                                .executes(ServerWelcomeCommands::prefixSet))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ServerWelcomeCommands::prefixClear))))
                .then(Commands.literal("group")
                        .then(Commands.literal("get")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ServerWelcomeCommands::groupGet)))
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("group", StringArgumentType.word())
                                                .suggests(GROUP_SUGGESTIONS)
                                                .executes(ServerWelcomeCommands::groupSet))))));
    }

    /**
     * Permesso admin. Per un player: gruppo interno {@code serverwelcome.admin} -> OP level 2
     * -> {@code PermissionAPI} (vedi {@link PermissionManager}); il controllo OP del command
     * source (console, command block, {@code execute as}) resta valido anche per i player.
     */
    private static boolean canAdmin(CommandSourceStack source) {
        if (source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            return true;
        }
        ServerPlayer player = source.getPlayer();
        return player != null && PermissionManager.canAdmin(player);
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

        // Riapplica il prefisso ai player online con i gruppi/config aggiornati.
        PrefixManager.refreshAll(source.getServer());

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
        ServerWelcomeMod.LOGGER.info("Reload config richiesta da {}: {} gruppi ({}); debug={}",
                caller, outcome.groupCount(), String.join(", ", outcome.groupIds()), ConfigManager.isDebug());
        return Command.SINGLE_SUCCESS;
    }

    private static int groupGet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        Optional<String> storedId = InternalGroups.storedGroupId(target);
        String initialized = InternalGroups.isInitialized(target) ? "sì" : "no";

        if (storedId.isEmpty()) {
            send(source, Component.literal("Gruppo interno di " + targetName
                    + ": nessuno (inizializzato: " + initialized + ").").withStyle(ChatFormatting.YELLOW));
            ConfigManager.debug("Comando group get di {} per {}: nessun gruppo (inizializzato={})",
                    source.getTextName(), targetName, initialized);
            return Command.SINGLE_SUCCESS;
        }

        String groupId = storedId.get();
        Optional<Group> group = ConfigManager.groups().find(groupId);
        if (group.isEmpty()) {
            send(source, Component.literal("Gruppo interno di " + targetName + ": " + groupId
                    + " (non definito in " + GroupsConfig.FILE_NAME + "; nessun permesso) [inizializzato: "
                    + initialized + "].").withStyle(ChatFormatting.YELLOW));
            ConfigManager.debug("Comando group get di {} per {}: gruppo '{}' non definito in {}",
                    source.getTextName(), targetName, groupId, GroupsConfig.FILE_NAME);
            return Command.SINGLE_SUCCESS;
        }

        Group found = group.get();
        send(source, Component.literal("Gruppo interno di " + targetName + ": " + found.id() + " ("
                + found.displayName() + ") [inizializzato: " + initialized + "].").withStyle(ChatFormatting.GREEN));
        String permissions = found.permissions().isEmpty()
                ? "nessuno"
                : String.join(", ", found.permissions());
        send(source, Component.literal("Permessi (" + found.permissions().size() + "): " + permissions)
                .withStyle(ChatFormatting.GRAY));
        ConfigManager.debug("Comando group get di {} per {}: gruppo={}, permessi={}",
                source.getTextName(), targetName, found.id(), found.permissions());
        return Command.SINGLE_SUCCESS;
    }

    private static int groupSet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        String groupId = StringArgumentType.getString(context, "group");
        String caller = source.getTextName();

        Optional<Group> group = ConfigManager.groups().find(groupId);
        if (group.isEmpty()) {
            String available = ConfigManager.groups().ids().isEmpty()
                    ? "nessuno"
                    : String.join(", ", ConfigManager.groups().ids());
            send(source, Component.literal("Gruppo '" + groupId + "' inesistente. Gruppi disponibili: "
                    + available + ".").withStyle(ChatFormatting.RED));
            ServerWelcomeMod.LOGGER.warn("Comando group set di {} per {}: gruppo '{}' inesistente (disponibili: {})",
                    caller, targetName, groupId, available);
            return 0;
        }

        Group newGroup = group.get();
        String previous = InternalGroups.storedGroupId(target).orElse(null);
        PermissionManager.setGroup(target, newGroup);
        // Refresh immediato del prefisso del player (il {rank} dipende dal gruppo).
        PrefixManager.refresh(target);

        if (newGroup.id().equals(previous)) {
            send(source, Component.literal("Gruppo interno di " + targetName + " era già '" + newGroup.id()
                    + "' (" + newGroup.displayName() + ").").withStyle(ChatFormatting.GRAY));
            ConfigManager.debug("Comando group set di {}: {} era già nel gruppo '{}'",
                    caller, targetName, newGroup.id());
        } else {
            send(source, Component.literal("Gruppo interno di " + targetName + " cambiato: "
                    + (previous == null ? "nessuno" : previous) + " -> " + newGroup.id()
                    + " (" + newGroup.displayName() + ").").withStyle(ChatFormatting.GREEN));
            ServerWelcomeMod.LOGGER.info("Comando group set di {}: gruppo di {} cambiato da {} a {} ({})",
                    caller, targetName, previous == null ? "nessuno" : previous, newGroup.id(), newGroup.displayName());
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int prefixSet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        String text = StringArgumentType.getString(context, "prefix");
        String caller = source.getTextName();

        if (!ServerWelcomeConfig.PREFIX_CUSTOM_OVERRIDES_ENABLED.get()) {
            send(source, Component.literal("Gli override del prefisso sono disabilitati (prefix.customOverridesEnabled=false).")
                    .withStyle(ChatFormatting.RED));
            ConfigManager.debug("Comando prefix set di {} per {}: rifiutato (customOverridesEnabled=false)",
                    caller, targetName);
            return 0;
        }
        if (text.isBlank()) {
            send(source, Component.literal("Il prefisso non può essere vuoto: usa /serverwelcome prefix clear "
                    + targetName + " per rimuovere l'override.").withStyle(ChatFormatting.RED));
            return 0;
        }

        String previous = PrefixManager.storedOverride(target).orElse(null);
        PrefixManager.setOverride(target, text);
        PrefixManager.refresh(target);

        MutableComponent message = Component.literal("Prefisso personalizzato di " + targetName + " impostato: ")
                .withStyle(ChatFormatting.GREEN)
                .append(PrefixManager.buildPrefix(target))
                .append(Component.literal(" (testo: '" + text + "')").withStyle(ChatFormatting.GRAY));
        if (!ServerWelcomeConfig.PREFIX_ENABLED.get()) {
            message.append(Component.literal(" [prefix.enabled=false: non applicato]").withStyle(ChatFormatting.YELLOW));
        }
        send(source, message);
        ServerWelcomeMod.LOGGER.info("Comando prefix set di {}: override prefisso di {} impostato ('{}', prima: {})",
                caller, targetName, TextParser.toLogText(text),
                previous == null ? "nessuno" : "'" + TextParser.toLogText(previous) + "'");
        return Command.SINGLE_SUCCESS;
    }

    private static int prefixClear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        String caller = source.getTextName();

        boolean existed = PrefixManager.clearOverride(target);
        PrefixManager.refresh(target);

        if (!existed) {
            send(source, Component.literal(targetName + " non aveva un prefisso personalizzato.")
                    .withStyle(ChatFormatting.GRAY));
            ConfigManager.debug("Comando prefix clear di {}: nessun override per {}", caller, targetName);
            return Command.SINGLE_SUCCESS;
        }

        MutableComponent message = Component.literal("Prefisso personalizzato di " + targetName
                + " rimosso; formato predefinito: ").withStyle(ChatFormatting.GREEN)
                .append(PrefixManager.buildPrefix(target));
        send(source, message);
        ServerWelcomeMod.LOGGER.info("Comando prefix clear di {}: override prefisso di {} rimosso", caller, targetName);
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
