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
import com.serverwelcome.dialog.WelcomeDialog;
import com.serverwelcome.interaction.InteractionRules;
import com.serverwelcome.perms.InternalGroups;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.prefix.PrefixManager;
import com.serverwelcome.prefix.TextParser;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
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
 * <p>Fase 5: tutti i sottocomandi sono funzionanti: {@code reload}, {@code welcome},
 * {@code group get/set/displayname}, {@code prefix set/clear},
 * {@code interaction list/block/entity add|remove}.</p>
 */
public final class ServerWelcomeCommands {
    private static final int MAX_DISPLAY_NAME_LENGTH = 64;
    private static final Component PREFIX = Component.literal("[ServerWelcome] ").withStyle(ChatFormatting.AQUA);

    private static final SuggestionProvider<CommandSourceStack> GROUP_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(ConfigManager.groups().ids(), builder);

    private static final List<String> BLOCK_ADD_CANDIDATES = List.of(
            "minecraft:barrel", "minecraft:chest", "minecraft:trapped_chest", "minecraft:ender_chest",
            "minecraft:shulker_box", "minecraft:hopper", "minecraft:furnace", "minecraft:blast_furnace",
            "minecraft:smoker", "minecraft:crafting_table", "minecraft:anvil", "minecraft:enchanting_table",
            "minecraft:brewing_stand", "minecraft:dispenser", "minecraft:dropper", "minecraft:beacon",
            "#minecraft:beds", "#minecraft:shulker_boxes", "#minecraft:doors", "#minecraft:signs", "*_bed");

    private static final List<String> ENTITY_ADD_CANDIDATES = List.of(
            "minecraft:item_frame", "minecraft:glow_item_frame", "minecraft:painting",
            "minecraft:armor_stand", "minecraft:minecart", "minecraft:chest_minecart");

    private static final SuggestionProvider<CommandSourceStack> BLOCK_ADD_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(BLOCK_ADD_CANDIDATES, builder);
    private static final SuggestionProvider<CommandSourceStack> ENTITY_ADD_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(ENTITY_ADD_CANDIDATES, builder);
    private static final SuggestionProvider<CommandSourceStack> BLOCK_REMOVE_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(
                    new ArrayList<>(ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.get()), builder);
    private static final SuggestionProvider<CommandSourceStack> ENTITY_REMOVE_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(
                    new ArrayList<>(ServerWelcomeConfig.INTERACTION_BLOCKED_ENTITIES.get()), builder);

    private ServerWelcomeCommands() {}

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("serverwelcome")
                .requires(ServerWelcomeCommands::canAdmin)
                .then(Commands.literal("reload")
                        .executes(ServerWelcomeCommands::reload))
                .then(Commands.literal("welcome")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ServerWelcomeCommands::welcome)))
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
                                                .executes(ServerWelcomeCommands::groupSet))))
                        .then(Commands.literal("displayname")
                                .then(Commands.argument("group", StringArgumentType.word())
                                        .suggests(GROUP_SUGGESTIONS)
                                        .then(Commands.argument("displayName", StringArgumentType.greedyString())
                                                .executes(ServerWelcomeCommands::groupDisplayName)))))
                .then(Commands.literal("interaction")
                        .then(Commands.literal("list")
                                .executes(ServerWelcomeCommands::interactionList))
                        .then(Commands.literal("block")
                                .then(Commands.literal("add")
                                        .then(Commands.argument("valore", StringArgumentType.greedyString())
                                                .suggests(BLOCK_ADD_SUGGESTIONS)
                                                .executes(context -> interactionAdd(context, true))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("valore", StringArgumentType.greedyString())
                                                .suggests(BLOCK_REMOVE_SUGGESTIONS)
                                                .executes(context -> interactionRemove(context, true)))))
                        .then(Commands.literal("entity")
                                .then(Commands.literal("add")
                                        .then(Commands.argument("valore", StringArgumentType.greedyString())
                                                .suggests(ENTITY_ADD_SUGGESTIONS)
                                                .executes(context -> interactionAdd(context, false))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("valore", StringArgumentType.greedyString())
                                                .suggests(ENTITY_REMOVE_SUGGESTIONS)
                                                .executes(context -> interactionRemove(context, false)))))));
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

    private static int groupDisplayName(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        String groupId = StringArgumentType.getString(context, "group");
        String newName = StringArgumentType.getString(context, "displayName").trim();
        String caller = source.getTextName();

        if (newName.isEmpty()) {
            send(source, Component.literal("Il nome visualizzato non può essere vuoto.").withStyle(ChatFormatting.RED));
            return 0;
        }
        if (newName.length() > MAX_DISPLAY_NAME_LENGTH) {
            send(source, Component.literal("Il nome visualizzato è troppo lungo (massimo "
                    + MAX_DISPLAY_NAME_LENGTH + " caratteri).").withStyle(ChatFormatting.RED));
            return 0;
        }

        ConfigManager.DisplayNameOutcome outcome = ConfigManager.setGroupDisplayName(groupId, newName);
        if (!outcome.success()) {
            send(source, Component.literal("Modifica del nome visualizzato fallita: " + outcome.error() + ".")
                    .withStyle(ChatFormatting.RED));
            ServerWelcomeMod.LOGGER.warn("Comando group displayname di {} per '{}': fallito ({})",
                    caller, groupId, outcome.error());
            return 0;
        }

        // Il {rank} di tutti i player online dipende dal displayName: riapplica il prefisso.
        PrefixManager.refreshAll(source.getServer());

        if (outcome.previousDisplayName().equals(outcome.newDisplayName())) {
            send(source, Component.literal("Il gruppo '" + groupId + "' ha già nome visualizzato '"
                    + newName + "'.").withStyle(ChatFormatting.GRAY));
            ConfigManager.debug("Comando group displayname di {}: gruppo '{}' già con nome '{}'",
                    caller, groupId, newName);
        } else {
            send(source, Component.literal("Nome visualizzato del gruppo '" + groupId + "' cambiato: '"
                    + outcome.previousDisplayName() + "' -> '" + newName + "'. Prefisso aggiornato per i player online.")
                    .withStyle(ChatFormatting.GREEN));
            ServerWelcomeMod.LOGGER.info("Comando group displayname di {}: gruppo '{}' rinominato da '{}' a '{}'",
                    caller, groupId, outcome.previousDisplayName(), newName);
        }
        if (!outcome.warnings().isEmpty()) {
            send(source, Component.literal(outcome.warnings().size() + " avvisi in console.").withStyle(ChatFormatting.YELLOW));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int welcome(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        String caller = source.getTextName();

        if (WelcomeDialog.sendManual(target)) {
            send(source, Component.literal("Dialog di benvenuto inviato a " + targetName
                    + (ServerWelcomeConfig.WELCOME_ENABLED.get() ? "." : " (welcome.enabled=false: invio manuale)."))
                    .withStyle(ChatFormatting.GREEN));
            ConfigManager.debug("Comando welcome di {} per {}: dialog inviato", caller, targetName);
            return Command.SINGLE_SUCCESS;
        }
        send(source, Component.literal("Invio del dialog di benvenuto a " + targetName
                + " fallito (dettagli in console; welcome.fallbackToChat=false).").withStyle(ChatFormatting.RED));
        ConfigManager.debug("Comando welcome di {} per {}: invio fallito", caller, targetName);
        return 0;
    }

    private static int interactionList(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<? extends String> blocks = ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.get();
        List<? extends String> entities = ServerWelcomeConfig.INTERACTION_BLOCKED_ENTITIES.get();

        send(source, Component.literal("Restrizioni interazione: enabled=" + ServerWelcomeConfig.INTERACTION_ENABLED.get()
                + ", survivalOnly=" + ServerWelcomeConfig.INTERACTION_SURVIVAL_ONLY.get()
                + ", blockAdventure=" + ServerWelcomeConfig.INTERACTION_BLOCK_ADVENTURE.get()
                + ", preventBreakingBlockedBlocks=" + ServerWelcomeConfig.INTERACTION_PREVENT_BREAKING_BLOCKED_BLOCKS.get()
                + ", preventAttackingBlockedEntities=" + ServerWelcomeConfig.INTERACTION_PREVENT_ATTACKING_BLOCKED_ENTITIES.get()
                + ".").withStyle(ChatFormatting.GRAY));
        send(source, Component.literal("Blocchi bloccati (" + blocks.size() + "): " + listOrNone(blocks))
                .withStyle(ChatFormatting.GREEN));
        send(source, Component.literal("Entità bloccate (" + entities.size() + "): " + listOrNone(entities))
                .withStyle(ChatFormatting.GREEN));
        send(source, Component.literal("Messaggio: '" + TextParser.toLogText(ServerWelcomeConfig.INTERACTION_MESSAGE.get())
                + "' (actionBar=" + ServerWelcomeConfig.INTERACTION_ACTION_BAR.get() + ").").withStyle(ChatFormatting.GRAY));
        ConfigManager.debug("Comando interaction list di {}", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int interactionAdd(CommandContext<CommandSourceStack> context, boolean block) {
        CommandSourceStack source = context.getSource();
        String caller = source.getTextName();
        String raw = StringArgumentType.getString(context, "valore");
        String kind = block ? "Blocco" : "Entità";

        Optional<String> normalized = block
                ? InteractionRules.normalizeBlockPattern(raw)
                : InteractionRules.normalizeEntityPattern(raw);
        if (normalized.isEmpty()) {
            String hint = block
                    ? "Valore non valido: usa un ID (es. minecraft:barrel), un tag (#minecraft:beds) o una wildcard (*_bed)."
                    : "Valore non valido: usa un ID (es. minecraft:item_frame) o una wildcard (*_frame).";
            send(source, Component.literal(hint).withStyle(ChatFormatting.RED));
            return 0;
        }
        String value = normalized.get();
        if (value.indexOf('*') < 0) {
            boolean exists = block
                    ? InteractionRules.blockPatternExists(value)
                    : InteractionRules.entityPatternExists(value);
            if (!exists) {
                send(source, Component.literal((block ? "Blocco/tag sconosciuto: '" : "Entità sconosciuta: '") + value
                        + "' (non presente nei registri del server).").withStyle(ChatFormatting.RED));
                ConfigManager.debug("Comando interaction {} add di {}: '{}' non esiste nei registri",
                        block ? "block" : "entity", caller, value);
                return 0;
            }
        }

        List<String> current = new ArrayList<>(block
                ? ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.get()
                : ServerWelcomeConfig.INTERACTION_BLOCKED_ENTITIES.get());
        for (String existing : current) {
            Optional<String> normExisting = block
                    ? InteractionRules.normalizeBlockPattern(existing)
                    : InteractionRules.normalizeEntityPattern(existing);
            if (normExisting.map(value::equals).orElse(false)) {
                send(source, Component.literal(kind + " già bloccato: '" + existing + "'.").withStyle(ChatFormatting.GRAY));
                return Command.SINGLE_SUCCESS;
            }
        }

        current.add(value);
        List<String> saved = new ArrayList<>(current);
        if (block) {
            ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.set(saved);
        } else {
            ServerWelcomeConfig.INTERACTION_BLOCKED_ENTITIES.set(saved);
        }
        ServerWelcomeConfig.SPEC.save();

        send(source, Component.literal(kind + " bloccato aggiunto: '" + value + "'. Lista (" + saved.size() + "): "
                + listOrNone(saved) + ".").withStyle(ChatFormatting.GREEN));
        ServerWelcomeMod.LOGGER.info("Comando interaction {} add di {}: aggiunto '{}' (lista: {})",
                block ? "block" : "entity", caller, value, listOrNone(saved));
        return Command.SINGLE_SUCCESS;
    }

    private static int interactionRemove(CommandContext<CommandSourceStack> context, boolean block) {
        CommandSourceStack source = context.getSource();
        String caller = source.getTextName();
        String raw = StringArgumentType.getString(context, "valore");
        String kind = block ? "Blocco" : "Entità";

        List<String> current = new ArrayList<>(block
                ? ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.get()
                : ServerWelcomeConfig.INTERACTION_BLOCKED_ENTITIES.get());
        String targetNormalized = (block
                ? InteractionRules.normalizeBlockPattern(raw)
                : InteractionRules.normalizeEntityPattern(raw))
                .orElseGet(() -> raw.trim().toLowerCase(Locale.ROOT));

        int foundIndex = -1;
        String removedValue = null;
        for (int i = 0; i < current.size(); i++) {
            String existing = current.get(i);
            Optional<String> normExisting = block
                    ? InteractionRules.normalizeBlockPattern(existing)
                    : InteractionRules.normalizeEntityPattern(existing);
            String candidate = normExisting.orElseGet(() -> existing.trim().toLowerCase(Locale.ROOT));
            if (candidate.equals(targetNormalized)) {
                foundIndex = i;
                removedValue = existing;
                break;
            }
        }
        if (foundIndex < 0) {
            send(source, Component.literal(kind + " non presente tra quelli bloccati: '" + raw + "'. Lista ("
                    + current.size() + "): " + listOrNone(current) + ".").withStyle(ChatFormatting.RED));
            return 0;
        }

        current.remove(foundIndex);
        List<String> saved = new ArrayList<>(current);
        if (block) {
            ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.set(saved);
        } else {
            ServerWelcomeConfig.INTERACTION_BLOCKED_ENTITIES.set(saved);
        }
        ServerWelcomeConfig.SPEC.save();

        send(source, Component.literal(kind + " rimosso dai bloccati: '" + removedValue + "'. Lista (" + saved.size()
                + "): " + listOrNone(saved) + ".").withStyle(ChatFormatting.GREEN));
        ServerWelcomeMod.LOGGER.info("Comando interaction {} remove di {}: rimosso '{}' (lista: {})",
                block ? "block" : "entity", caller, removedValue, listOrNone(saved));
        return Command.SINGLE_SUCCESS;
    }

    private static String listOrNone(Collection<? extends String> values) {
        return values.isEmpty() ? "nessuno" : String.join(", ", values);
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

    private static void send(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> PREFIX.copy().append(message), false);
    }
}
