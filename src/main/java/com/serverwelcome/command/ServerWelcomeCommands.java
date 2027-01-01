package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.broadcast.BroadcastManager;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.GroupsConfig;
import com.serverwelcome.config.GroupsConfig.Group;
import com.serverwelcome.config.GroupsConfig.GroupType;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.customheads.CustomHeadsManager;
import com.serverwelcome.dialog.WelcomeDialog;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.interaction.InteractionRules;
import com.serverwelcome.kit.KitManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.InternalGroups;
import com.serverwelcome.perms.PermissionAdvisor;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.perms.VanillaCommandPermissions;
import com.serverwelcome.player.PlayerConfig;
import com.serverwelcome.player.PlayerPermissions;
import com.serverwelcome.prefix.PrefixManager;
import com.serverwelcome.prefix.TextParser;
import com.serverwelcome.shop.ShopCatalog;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.spawn.SpawnManager;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import com.serverwelcome.update.UpdateCore;
import com.serverwelcome.update.UpdateManager;
import com.serverwelcome.util.DurationParser;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;

/**
 * Comandi di Server Utils.
 *
 * <p>Comando principale {@code /utils} (alias {@code /serverutils} e {@code /serverwelcome}):
 * {@code help} e {@code info} sono disponibili per tutti; tutti gli altri sottocomandi
 * ({@code reload}, {@code module}, {@code welcome}, {@code group}, {@code prefix},
 * {@code interaction}, {@code economy}, {@code kit}) richiedono il permesso admin
 * ({@code canAdmin}: OP level 2 del command source oppure, per un player, gruppo interno
 * {@code serverwelcome.admin} → OP level 2 → {@code PermissionAPI}). I sottocomandi delle
 * funzioni modulari richiedono anche che il relativo {@link ModuleId} sia attivo
 * ({@code /utils module enable|disable}); {@code /utils module ...}, {@code reload},
 * {@code help} e {@code info} restano sempre disponibili agli admin. Le risposte ai player
 * sono in italiano o inglese in base alla lingua del client ({@link Lang}/{@link Messages});
 * i log del server restano in italiano.</p>
 */
public final class ServerWelcomeCommands {
    private static final int MAX_DISPLAY_NAME_LENGTH = 64;
    private static final Component PREFIX = Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA);

    private static final Pattern PERMISSION_PATTERN = Pattern.compile("^[A-Za-z0-9_.:*-]{1,128}$");
    private static final List<String> PERMISSION_CANDIDATES = buildPermissionCandidates();

    /**
     * Nodi interni suggeriti da {@code /utils group perm add|remove}: nodi storici + nodi Player
     * Management. I suggerimenti completi aggiungono i permessi dei plugin/mod rilevati sul server
     * (vedi {@link PermissionAdvisor}).
     */
    private static List<String> buildPermissionCandidates() {
        List<String> candidates = new ArrayList<>(List.of(
                "serverwelcome.admin", "serverwelcome.bypass.interaction",
                "serverwelcome.warps.admin", "serverwelcome.warps.use",
                "serverwelcome.customheads.use"));
        for (PermissionNode<Boolean> node : PlayerPermissions.all()) {
            candidates.add(node.getNodeName());
        }
        return List.copyOf(candidates);
    }

    private static final SuggestionProvider<CommandSourceStack> GROUP_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(ConfigManager.groups().ids(), builder);
    private static final SuggestionProvider<CommandSourceStack> PRIMARY_GROUP_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(primaryGroupIds(), builder);
    private static final SuggestionProvider<CommandSourceStack> SECONDARY_GROUP_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(secondaryGroupIds(), builder);
    private static final SuggestionProvider<CommandSourceStack> PERMISSION_SUGGESTIONS =
            (context, builder) -> {
                List<String> all = new ArrayList<>(PermissionAdvisor.suggestions(PERMISSION_CANDIDATES));
                if (context.getSource().getServer() != null) {
                    for (String permission : VanillaCommandPermissions.suggestions(context.getSource().getServer())) {
                        if (!all.contains(permission)) {
                            all.add(permission);
                        }
                    }
                }
                return SharedSuggestionProvider.suggest(all, builder);
            };

    private static List<String> primaryGroupIds() {
        return ConfigManager.groups().groups().stream().filter(Group::isPrimary).map(Group::id).toList();
    }

    private static List<String> secondaryGroupIds() {
        return ConfigManager.groups().groups().stream().filter(Group::isSecondary).map(Group::id).toList();
    }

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
        // /utils è il comando principale (corto); /serverutils e /serverwelcome restano come alias.
        dispatcher.register(buildRoot("utils"));
        dispatcher.register(buildRoot("serverutils"));
        dispatcher.register(buildRoot("serverwelcome"));

        // /balance (alias /bal, /money): disponibile solo con il modulo economy attivo; il proprio saldo
        // per tutti, quello di un altro player richiede il permesso admin.
        for (String alias : List.of("balance", "bal", "money")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(moduleGate(ModuleId.ECONOMY))
                    .executes(ServerWelcomeCommands::balanceSelf)
                    .then(Commands.argument("player", EntityArgument.player())
                            .requires(ServerWelcomeCommands::canAdmin)
                            .executes(ServerWelcomeCommands::balanceOther)));
        }

        // Comandi pubblici dei kit: /kit e /serverkits (alias; aprono il negozio sulla scheda Kit).
        KitCommands.registerPublic(dispatcher);

        // Teleportazione: Homes, Warps, TPA e negozio generico (/shop).
        HomesCommands.registerPublic(dispatcher);
        WarpsCommands.registerPublic(dispatcher);
        TpaCommands.registerPublic(dispatcher);
        ShopCommands.registerPublic(dispatcher);

        // Player Management: /feed, /heal, /fly, /god, /enderchest, /workbench, /hat, /ping, /playtime, /invsee, /trash, /repair.
        PlayerCommands.registerPublic(dispatcher);

        // ShortCommands (0.22.0): /day, /night, /creative, /survival, /adventure, /spectator [player].
        ShortCommands.register(dispatcher);

        // Login (0.25.1): /register, /login, /changepassword, /premium.
        LoginCommands.registerPublic(dispatcher);

        // Custom Heads (0.26.0): /customheads [categoria] apre il menu delle teste.
        CustomHeadsCommands.registerPublic(dispatcher);
    }

    /**
     * Costruisce l'albero del comando amministrativo (registrato come {@code /utils} con gli
     * alias {@code /serverutils} e {@code /serverwelcome}): {@code help} e {@code info} sono
     * pubblici, tutti gli altri sottocomandi hanno {@code requires(canAdmin)}.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> buildRoot(String literal) {
        return Commands.literal(literal)
                .then(Commands.literal("help")
                        .executes(ServerWelcomeCommands::help))
                .then(Commands.literal("info")
                        .executes(ServerWelcomeCommands::info))
                .then(Commands.literal("reload")
                        .requires(ServerWelcomeCommands::canAdmin)
                        .executes(ServerWelcomeCommands::reload))
                .then(Commands.literal("update")
                        .requires(ServerWelcomeCommands::canAdmin)
                        .executes(context -> update(context, false))
                        .then(Commands.literal("check")
                                .executes(context -> update(context, true))))
                .then(ModuleCommands.adminNode().requires(ServerWelcomeCommands::canAdmin))
                .then(PlayerCommands.adminNode().requires(ServerWelcomeCommands::canAdmin))
                .then(Commands.literal("setspawn")
                        .requires(adminGate(ModuleId.SPAWN))
                        .executes(context -> setSpawn(context, null))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> setSpawn(context, EntityArgument.getPlayer(context, "player")))))
                .then(Commands.literal("welcome")
                        .requires(adminGate(ModuleId.WELCOME))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ServerWelcomeCommands::welcome)))
                .then(Commands.literal("prefix")
                        .requires(adminGate(ModuleId.PREFIX))
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("prefix", StringArgumentType.greedyString())
                                                .executes(ServerWelcomeCommands::prefixSet))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ServerWelcomeCommands::prefixClear))))
                .then(Commands.literal("group")
                        .requires(adminGate(ModuleId.PERMS))
                        .then(Commands.literal("list")
                                .executes(ServerWelcomeCommands::groupList))
                        .then(Commands.literal("get")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ServerWelcomeCommands::groupGet)))
                        .then(Commands.literal("create")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .then(Commands.literal("primary")
                                                .executes(context -> groupCreate(context, GroupType.PRIMARY, null))
                                                .then(Commands.argument("displayName", StringArgumentType.greedyString())
                                                        .executes(context -> groupCreate(context, GroupType.PRIMARY,
                                                                StringArgumentType.getString(context, "displayName")))))
                                        .then(Commands.literal("secondary")
                                                .executes(context -> groupCreate(context, GroupType.SECONDARY, null))
                                                .then(Commands.argument("displayName", StringArgumentType.greedyString())
                                                        .executes(context -> groupCreate(context, GroupType.SECONDARY,
                                                                StringArgumentType.getString(context, "displayName")))))))
                        .then(Commands.literal("delete")
                                .then(Commands.argument("group", StringArgumentType.word())
                                        .suggests(GROUP_SUGGESTIONS)
                                        .executes(ServerWelcomeCommands::groupDelete)))
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("group", StringArgumentType.word())
                                                .suggests(PRIMARY_GROUP_SUGGESTIONS)
                                                .executes(ServerWelcomeCommands::groupSet))))
                        .then(Commands.literal("add")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("group", StringArgumentType.word())
                                                .suggests(SECONDARY_GROUP_SUGGESTIONS)
                                                .executes(ServerWelcomeCommands::groupAdd))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("group", StringArgumentType.word())
                                                .suggests(SECONDARY_GROUP_SUGGESTIONS)
                                                .executes(ServerWelcomeCommands::groupRemove))))
                        .then(Commands.literal("type")
                                .then(Commands.argument("group", StringArgumentType.word())
                                        .suggests(GROUP_SUGGESTIONS)
                                        .then(Commands.literal("primary")
                                                .executes(context -> groupType(context, GroupType.PRIMARY)))
                                        .then(Commands.literal("secondary")
                                                .executes(context -> groupType(context, GroupType.SECONDARY)))))
                        .then(Commands.literal("perm")
                                .then(Commands.literal("add")
                                        .then(Commands.argument("group", StringArgumentType.word())
                                                .suggests(GROUP_SUGGESTIONS)
                                                .then(Commands.argument("permesso", StringArgumentType.greedyString())
                                                        .suggests(PERMISSION_SUGGESTIONS)
                                                        .executes(context -> groupPerm(context, true)))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("group", StringArgumentType.word())
                                                .suggests(GROUP_SUGGESTIONS)
                                                .then(Commands.argument("permesso", StringArgumentType.greedyString())
                                                        .suggests(PERMISSION_SUGGESTIONS)
                                                        .executes(context -> groupPerm(context, false))))))
                        .then(Commands.literal("displayname")
                                .then(Commands.argument("group", StringArgumentType.word())
                                        .suggests(GROUP_SUGGESTIONS)
                                        .then(Commands.argument("displayName", StringArgumentType.greedyString())
                                                .executes(ServerWelcomeCommands::groupDisplayName)))))
                .then(Commands.literal("interaction")
                        .requires(adminGate(ModuleId.INTERACTION))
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
                                                .executes(context -> interactionRemove(context, false))))))
                .then(Commands.literal("economy")
                        .requires(adminGate(ModuleId.ECONOMY))
                        .then(Commands.literal("list")
                                .executes(ServerWelcomeCommands::economyList))
                        .then(Commands.literal("interval")
                                .then(Commands.argument("durata", StringArgumentType.string())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                DurationParser.EXAMPLES, builder))
                                        .executes(ServerWelcomeCommands::economyInterval)))
                        .then(Commands.literal("playreward")
                                .then(Commands.argument("importo", DoubleArgumentType.doubleArg(0.0, 1000000.0))
                                        .executes(ServerWelcomeCommands::economyPlayReward)))
                        .then(Commands.literal("mobreward")
                                .then(Commands.argument("importo", DoubleArgumentType.doubleArg(0.0, 1000000.0))
                                        .executes(ServerWelcomeCommands::economyMobReward)))
                        .then(Commands.literal("playerreward")
                                .then(Commands.argument("importo", DoubleArgumentType.doubleArg(0.0, 1000000.0))
                                        .executes(ServerWelcomeCommands::economyPlayerReward)))
                        .then(Commands.literal("give")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("importo", DoubleArgumentType.doubleArg(0.01, 1000000.0))
                                                .executes(context -> economyAdjust(context, EconomyAction.GIVE)))))
                        .then(Commands.literal("take")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("importo", DoubleArgumentType.doubleArg(0.01, 1000000.0))
                                                .executes(context -> economyAdjust(context, EconomyAction.TAKE)))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("importo", DoubleArgumentType.doubleArg(0.0, 1000000.0))
                                                .executes(context -> economyAdjust(context, EconomyAction.SET))))))
                .then(WarpsCommands.adminNode().requires(adminGate(ModuleId.WARPS)))
                .then(KitCommands.adminNode().requires(adminGate(ModuleId.KITS)))
                .then(BroadcastCommands.adminNode().requires(adminGate(ModuleId.BROADCAST)))
                .then(ClearLagCommands.adminNode().requires(adminGate(ModuleId.CLEARLAG)))
                .then(LoginCommands.adminNode().requires(adminGate(ModuleId.LOGIN)))
                .then(CustomHeadsCommands.adminNode().requires(adminGate(ModuleId.CUSTOMHEADS)));
    }

    /**
     * Condizione per un sottocomando amministrativo di un modulo: permesso admin e modulo attivo.
     * Nota: in Brigadier 1.3.10 {@code requires(...)} SOSTITUISCE la condizione precedente, non la
     * combina: per questo il controllo admin e quello di modulo sono in un'unica lambda.
     */
    private static Predicate<CommandSourceStack> adminGate(ModuleId module) {
        return source -> canAdmin(source) && ModuleManager.isEnabled(module);
    }

    /** Condizione per un comando pubblico legato a un modulo (es. {@code /balance}). */
    private static Predicate<CommandSourceStack> moduleGate(ModuleId module) {
        return source -> ModuleManager.isEnabled(module);
    }

    private enum EconomyAction {
        GIVE,
        TAKE,
        SET
    }

    /**
     * Permesso admin, richiesto da ogni sottocomando amministrativo ({@code reload},
     * {@code module}, {@code welcome}, {@code prefix}, {@code group}, {@code interaction},
     * {@code economy}, {@code kit}): {@code help} e {@code info} restano pubblici, mentre i
     * sottocomandi delle funzioni modulari richiedono anche il modulo attivo (vedi
     * {@link #adminGate(ModuleId)}). Per un player: gruppo interno
     * {@code serverwelcome.admin} -> OP level 2 -> {@code PermissionAPI} (vedi
     * {@link PermissionManager}); il controllo OP del command source (console, command
     * block, {@code execute as}) resta valido anche per i player. Nessun altro percorso
     * permette di modificare configurazione, moduli, gruppi, prefissi, restrizioni,
     * economia o kit. Nota: i permessi via gruppo interno restano attivi anche con il
     * modulo {@code perms} disattivato, così un admin senza OP non resta bloccato fuori.
     */
    public static boolean canAdmin(CommandSourceStack source) {
        // Identità reale: mai getPlayer(), che /execute as può sostituire con un altro player.
        ServerPlayer caller = PermissionManager.callerPlayer(source);
        if (caller != null) {
            return PermissionManager.canAdmin(caller);
        }
        // Console, RCON, command block, funzioni: vale il permesso del command source.
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    // ------------------------------------------------------------------
    // /serverwelcome reload
    // ------------------------------------------------------------------

    private static int reload(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String caller = source.getTextName();

        ConfigManager.ReloadOutcome outcome = ConfigManager.reloadFromCommand();
        if (!outcome.success()) {
            send(source, Component.literal(tr(source, "reload.failed", outcome.error())).withStyle(ChatFormatting.RED));
            ServerWelcomeMod.LOGGER.warn("Reload config richiesta da {}: fallita ({})", caller, outcome.error());
            return 0;
        }

        // Riapplica il prefisso ai player online con i gruppi/config aggiornati
        // (se i moduli o prefix.enabled sono cambiati, i prefissi vengono aggiunti o rimossi).
        PrefixManager.refreshAll(source.getServer());
        // I moduli potrebbero essere cambiati sul file: reinvia l'albero comandi ai player online.
        ModuleCommands.refreshCommandTrees(source.getServer());

        String ids = outcome.groupIds().isEmpty() ? noneWord(source) : String.join(", ", outcome.groupIds());
        String debug = ConfigManager.isDebug() ? "on" : "off";
        String text = outcome.groupCount() == 1
                ? tr(source, "reload.ok.group", ids, debug)
                : tr(source, "reload.ok.groups", String.valueOf(outcome.groupCount()), ids, debug);
        if (!outcome.warnings().isEmpty()) {
            text += " " + tr(source, "warnings.inConsole", String.valueOf(outcome.warnings().size()));
        }
        send(source, Component.literal(text).withStyle(ChatFormatting.GREEN));
        ServerWelcomeMod.LOGGER.info("Reload config richiesta da {}: {} gruppi ({}); debug={}",
                caller, outcome.groupCount(), String.join(", ", outcome.groupIds()), ConfigManager.isDebug());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils update [check]
    // ------------------------------------------------------------------

    private static int update(CommandContext<CommandSourceStack> context, boolean checkOnly) {
        CommandSourceStack source = context.getSource();
        String caller = source.getTextName();
        UpdateCore.Result result = UpdateManager.update(checkOnly);
        String current = result.currentVersion() == null ? "?" : result.currentVersion();
        String latest = result.latestVersion() == null ? "?" : result.latestVersion();
        String asset = result.assetName() == null ? "?" : result.assetName();
        String detail = result.detail() == null ? "" : result.detail();
        String text;
        ChatFormatting color;
        switch (result.status()) {
            case ALREADY_LATEST -> {
                text = tr(source, "update.alreadyLatest", current, latest);
                color = ChatFormatting.GREEN;
            }
            case CHECK_AVAILABLE -> {
                text = tr(source, "update.available", latest, current, asset);
                color = ChatFormatting.GOLD;
            }
            case UPDATED_APPLIED -> {
                text = tr(source, "update.applied", latest, asset);
                color = ChatFormatting.GREEN;
            }
            case UPDATED_PENDING -> {
                text = tr(source, "update.pending", latest, asset);
                color = ChatFormatting.GREEN;
            }
            case PENDING_EXISTS -> {
                text = tr(source, "update.pendingExists", latest, asset);
                color = ChatFormatting.YELLOW;
            }
            case DEV_ENV -> {
                text = tr(source, "update.err.dev");
                color = ChatFormatting.RED;
            }
            case NETWORK_ERROR -> {
                text = tr(source, "update.err.network", detail);
                color = ChatFormatting.RED;
            }
            case RATE_LIMIT -> {
                text = tr(source, "update.err.rateLimit");
                color = ChatFormatting.RED;
            }
            case HTTP_ERROR -> {
                text = tr(source, "update.err.http", detail);
                color = ChatFormatting.RED;
            }
            case INVALID_RELEASE -> {
                text = tr(source, "update.err.release", detail);
                color = ChatFormatting.RED;
            }
            case ASSET_NOT_FOUND -> {
                text = tr(source, "update.err.asset", asset, latest, detail);
                color = ChatFormatting.RED;
            }
            case DOWNLOAD_FAILED -> {
                text = tr(source, "update.err.download", detail);
                color = ChatFormatting.RED;
            }
            case TOO_LARGE -> {
                text = tr(source, "update.err.tooLarge", detail);
                color = ChatFormatting.RED;
            }
            case SIZE_MISMATCH -> {
                text = tr(source, "update.err.size", detail);
                color = ChatFormatting.RED;
            }
            case DIGEST_MISMATCH -> {
                text = tr(source, "update.err.digest", detail);
                color = ChatFormatting.RED;
            }
            case INVALID_JAR -> {
                text = tr(source, "update.err.jar", latest, detail);
                color = ChatFormatting.RED;
            }
            case IO_ERROR -> {
                text = tr(source, "update.err.io", detail);
                color = ChatFormatting.RED;
            }
            case HELPER_FAILED -> {
                text = tr(source, "update.err.helper", asset, detail);
                color = ChatFormatting.RED;
            }
            default -> {
                text = tr(source, "update.err.generic", detail);
                color = ChatFormatting.RED;
            }
        }
        send(source, text, color);
        if (result.ok()) {
            if (result.status() == UpdateCore.Status.CHECK_AVAILABLE
                    || result.status() == UpdateCore.Status.ALREADY_LATEST) {
                SoundService.click(source.getPlayer());
            } else {
                SoundService.success(source.getPlayer());
            }
        } else {
            SoundService.error(source.getPlayer());
        }
        ConfigManager.debug("Comando update (check={}) di {}: stato={}, attuale={}, ultima={}, asset={}, dettaglio={}",
                checkOnly, caller, result.status(), current, latest, asset, detail);
        return result.ok() ? Command.SINGLE_SUCCESS : 0;
    }

    // ------------------------------------------------------------------
    // /serverwelcome group get|set|displayname
    // ------------------------------------------------------------------

    private static int groupGet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        Optional<String> storedId = InternalGroups.storedGroupId(target);
        boolean initializedFlag = InternalGroups.isInitialized(target);
        String initialized = initializedFlag ? tr(source, "common.yes") : "no";

        if (storedId.isEmpty()) {
            send(source, Component.literal(tr(source, "group.get.none", targetName, initialized))
                    .withStyle(ChatFormatting.YELLOW));
        } else {
            String groupId = storedId.get();
            Optional<Group> group = ConfigManager.groups().find(groupId);
            if (group.isEmpty()) {
                send(source, Component.literal(tr(source, "group.get.unknown", targetName, groupId, initialized))
                        .withStyle(ChatFormatting.YELLOW));
            } else {
                Group found = group.get();
                send(source, Component.literal(tr(source, "group.get.found", targetName, found.id(),
                        found.displayName(), initialized)).withStyle(ChatFormatting.GREEN));
            }
        }

        List<Group> addons = InternalGroups.storedAddonGroups(target);
        String addonList = addons.isEmpty() ? noneWord(source)
                : String.join(", ", addons.stream().map(g -> g.id() + " (" + g.displayName() + ")").toList());
        send(source, Component.literal(tr(source, "group.get.addons", String.valueOf(addons.size()), addonList))
                .withStyle(ChatFormatting.GRAY));

        Set<String> effective = InternalGroups.effectivePermissions(target);
        String permissions = effective.isEmpty() ? noneWord(source) : String.join(", ", effective);
        send(source, Component.literal(tr(source, "group.get.perms", String.valueOf(effective.size()), permissions))
                .withStyle(ChatFormatting.GRAY));
        ConfigManager.debug("Comando group get di {} per {}: principale={}, aggiuntivi={}, permessi={}",
                source.getTextName(), targetName, storedId.orElse("nessuno"),
                addons.stream().map(Group::id).toList(), effective);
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
                    ? noneWord(source)
                    : String.join(", ", ConfigManager.groups().ids());
            send(source, Component.literal(tr(source, "group.set.unknown", groupId, available))
                    .withStyle(ChatFormatting.RED));
            ServerWelcomeMod.LOGGER.warn("Comando group set di {} per {}: gruppo '{}' inesistente (disponibili: {})",
                    caller, targetName, groupId, available);
            return 0;
        }

        Group newGroup = group.get();
        if (newGroup.type() != GroupType.PRIMARY) {
            send(source, Component.literal(tr(source, "group.set.secondary", newGroup.id(), newGroup.id()))
                    .withStyle(ChatFormatting.RED));
            ConfigManager.debug("Comando group set di {} per {}: gruppo '{}' rifiutato (tipo secondario)",
                    caller, targetName, newGroup.id());
            return 0;
        }
        String previous = InternalGroups.storedGroupId(target).orElse(null);
        PermissionManager.setGroup(target, newGroup);
        // Refresh immediato del prefisso del player (il {rank} dipende dal gruppo principale).
        PrefixManager.refresh(target);
        // Il gruppo principale può cambiare i permessi (es. serverwelcome.admin): aggiorna l'albero comandi.
        ModuleCommands.refreshCommandTrees(source.getServer());

        if (newGroup.id().equals(previous)) {
            send(source, Component.literal(tr(source, "group.set.same", targetName, newGroup.id(), newGroup.displayName()))
                    .withStyle(ChatFormatting.GRAY));
            ConfigManager.debug("Comando group set di {}: {} era già nel gruppo '{}'",
                    caller, targetName, newGroup.id());
        } else {
            String previousLabel = previous == null ? noneWord(source) : previous;
            send(source, Component.literal(tr(source, "group.set.changed", targetName, previousLabel,
                    newGroup.id(), newGroup.displayName())).withStyle(ChatFormatting.GREEN));
            ServerWelcomeMod.LOGGER.info("Comando group set di {}: gruppo di {} cambiato da {} a {} ({})",
                    caller, targetName, previous == null ? "nessuno" : previous, newGroup.id(), newGroup.displayName());
        }
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils group list|create|delete|add|remove|type|perm (dalla 0.13.0)
    // ------------------------------------------------------------------

    private static int groupList(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<Group> groups = ConfigManager.groups().groups();
        send(source, tr(source, "group.list.header", String.valueOf(groups.size())), ChatFormatting.AQUA);
        for (Group group : groups) {
            String typeLabel = tr(source, "group.type." + group.type().id());
            String permissions = group.permissions().isEmpty() ? noneWord(source)
                    : String.join(", ", group.permissions());
            send(source, tr(source, "group.list.entry", group.id(), group.displayName(), typeLabel, permissions),
                    ChatFormatting.GRAY);
        }
        ConfigManager.debug("Comando group list di {}: {} gruppi", source.getTextName(), groups.size());
        return Command.SINGLE_SUCCESS;
    }

    private static int groupCreate(CommandContext<CommandSourceStack> context, GroupType type, String rawDisplayName) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id").trim().toLowerCase(Locale.ROOT);
        if (!GroupsConfig.ID_PATTERN.matcher(id).matches()) {
            send(source, tr(source, "group.create.invalidId"), ChatFormatting.RED);
            return 0;
        }
        if (ConfigManager.groups().contains(id)) {
            send(source, tr(source, "group.create.exists", id), ChatFormatting.RED);
            return 0;
        }
        String displayName = rawDisplayName == null ? id : rawDisplayName.trim();
        if (displayName.isEmpty()) {
            displayName = id;
        }
        if (displayName.length() > MAX_DISPLAY_NAME_LENGTH) {
            send(source, tr(source, "group.displayname.toolong", String.valueOf(MAX_DISPLAY_NAME_LENGTH)),
                    ChatFormatting.RED);
            return 0;
        }
        ConfigManager.GroupOutcome outcome = ConfigManager.createGroup(id, displayName, type);
        if (!outcome.success()) {
            send(source, tr(source, "group.op.failed", outcome.error()), ChatFormatting.RED);
            return 0;
        }
        String typeLabel = tr(source, "group.type." + type.id());
        send(source, tr(source, "group.create.ok", id, displayName, typeLabel), ChatFormatting.GREEN);
        ServerWelcomeMod.LOGGER.info("Comando group create di {}: gruppo '{}' creato (tipo={}, displayName='{}')",
                source.getTextName(), id, type.id(), displayName);
        sendGroupWarnings(source, outcome.warnings());
        return Command.SINGLE_SUCCESS;
    }

    private static int groupDelete(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String groupId = StringArgumentType.getString(context, "group");
        if (!ConfigManager.groups().contains(groupId)) {
            send(source, tr(source, "group.delete.notFound", groupId), ChatFormatting.RED);
            return 0;
        }
        if (groupId.equals(ServerWelcomeConfig.PERMS_DEFAULT_GROUP.get())) {
            send(source, tr(source, "group.delete.default", groupId), ChatFormatting.RED);
            return 0;
        }
        var server = source.getServer();
        List<String> primaryUsers = new ArrayList<>();
        if (server != null && server.getPlayerList() != null) {
            for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                if (InternalGroups.storedGroupId(online).map(groupId::equals).orElse(false)) {
                    primaryUsers.add(online.getGameProfile().name());
                }
            }
        }
        if (!primaryUsers.isEmpty()) {
            send(source, tr(source, "group.delete.inUse", groupId, String.join(", ", primaryUsers)),
                    ChatFormatting.RED);
            return 0;
        }
        ConfigManager.GroupOutcome outcome = ConfigManager.deleteGroup(groupId);
        if (!outcome.success()) {
            send(source, tr(source, "group.op.failed", outcome.error()), ChatFormatting.RED);
            return 0;
        }
        if (server != null && server.getPlayerList() != null) {
            for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                if (InternalGroups.removeAddon(online, groupId)) {
                    PrefixManager.refresh(online);
                    ConfigManager.debug("Comando group delete: gruppo aggiuntivo '{}' rimosso da {}",
                            groupId, online.getGameProfile().name());
                }
            }
        }
        ModuleCommands.refreshCommandTrees(server);
        send(source, tr(source, "group.delete.ok", groupId), ChatFormatting.GREEN);
        ServerWelcomeMod.LOGGER.info("Comando group delete di {}: gruppo '{}' eliminato",
                source.getTextName(), groupId);
        sendGroupWarnings(source, outcome.warnings());
        return Command.SINGLE_SUCCESS;
    }

    private static int groupAdd(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        String groupId = StringArgumentType.getString(context, "group");
        String caller = source.getTextName();
        Optional<Group> group = ConfigManager.groups().find(groupId);
        if (group.isEmpty()) {
            send(source, tr(source, "group.set.unknown", groupId, availableGroupIds(source)), ChatFormatting.RED);
            return 0;
        }
        Group addon = group.get();
        if (addon.type() != GroupType.SECONDARY) {
            send(source, tr(source, "group.add.primary", addon.id(), addon.id()), ChatFormatting.RED);
            return 0;
        }
        if (!PermissionManager.addAddonGroup(target, addon)) {
            send(source, tr(source, "group.add.already", targetName, addon.id()), ChatFormatting.GRAY);
            return Command.SINGLE_SUCCESS;
        }
        PrefixManager.refresh(target);
        ModuleCommands.refreshCommandTrees(source.getServer());
        send(source, tr(source, "group.add.ok", addon.id(), addon.displayName(), targetName), ChatFormatting.GREEN);
        ServerWelcomeMod.LOGGER.info("Comando group add di {}: gruppo aggiuntivo '{}' ({}) aggiunto a {}",
                caller, addon.id(), addon.displayName(), targetName);
        return Command.SINGLE_SUCCESS;
    }

    private static int groupRemove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        String groupId = StringArgumentType.getString(context, "group");
        String caller = source.getTextName();
        Optional<Group> group = ConfigManager.groups().find(groupId);
        if (group.isEmpty()) {
            send(source, tr(source, "group.set.unknown", groupId, availableGroupIds(source)), ChatFormatting.RED);
            return 0;
        }
        Group addon = group.get();
        if (!PermissionManager.removeAddonGroup(target, addon.id())) {
            send(source, tr(source, "group.remove.missing", targetName, addon.id()), ChatFormatting.GRAY);
            return Command.SINGLE_SUCCESS;
        }
        PrefixManager.refresh(target);
        ModuleCommands.refreshCommandTrees(source.getServer());
        send(source, tr(source, "group.remove.ok", addon.id(), targetName), ChatFormatting.GREEN);
        ServerWelcomeMod.LOGGER.info("Comando group remove di {}: gruppo aggiuntivo '{}' rimosso da {}",
                caller, addon.id(), targetName);
        return Command.SINGLE_SUCCESS;
    }

    private static int groupType(CommandContext<CommandSourceStack> context, GroupType type) {
        CommandSourceStack source = context.getSource();
        String groupId = StringArgumentType.getString(context, "group");
        Optional<Group> existing = ConfigManager.groups().find(groupId);
        if (existing.isEmpty()) {
            send(source, tr(source, "group.delete.notFound", groupId), ChatFormatting.RED);
            return 0;
        }
        Group group = existing.get();
        String typeLabel = tr(source, "group.type." + type.id());
        if (group.type() == type) {
            send(source, tr(source, "group.type.same", groupId, typeLabel), ChatFormatting.GRAY);
            return Command.SINGLE_SUCCESS;
        }
        if (type == GroupType.SECONDARY) {
            if (groupId.equals(ServerWelcomeConfig.PERMS_DEFAULT_GROUP.get())) {
                send(source, tr(source, "group.type.default", groupId), ChatFormatting.RED);
                return 0;
            }
            var server = source.getServer();
            List<String> primaryUsers = new ArrayList<>();
            if (server != null && server.getPlayerList() != null) {
                for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                    if (InternalGroups.storedGroupId(online).map(groupId::equals).orElse(false)) {
                        primaryUsers.add(online.getGameProfile().name());
                    }
                }
            }
            if (!primaryUsers.isEmpty()) {
                send(source, tr(source, "group.type.inUse", groupId, String.join(", ", primaryUsers)),
                        ChatFormatting.RED);
                return 0;
            }
        }
        ConfigManager.GroupOutcome outcome = ConfigManager.setGroupType(groupId, type);
        if (!outcome.success()) {
            send(source, tr(source, "group.op.failed", outcome.error()), ChatFormatting.RED);
            return 0;
        }
        send(source, tr(source, "group.type.ok", groupId, typeLabel), ChatFormatting.GREEN);
        ServerWelcomeMod.LOGGER.info("Comando group type di {}: gruppo '{}' impostato come {}",
                source.getTextName(), groupId, type.id());
        sendGroupWarnings(source, outcome.warnings());
        return Command.SINGLE_SUCCESS;
    }

    private static int groupPerm(CommandContext<CommandSourceStack> context, boolean add) {
        CommandSourceStack source = context.getSource();
        String groupId = StringArgumentType.getString(context, "group");
        String permission = StringArgumentType.getString(context, "permesso").trim();
        Optional<Group> existing = ConfigManager.groups().find(groupId);
        if (existing.isEmpty()) {
            send(source, tr(source, "group.set.unknown", groupId, availableGroupIds(source)), ChatFormatting.RED);
            return 0;
        }
        if (!PERMISSION_PATTERN.matcher(permission).matches()) {
            send(source, tr(source, "group.perm.invalid"), ChatFormatting.RED);
            return 0;
        }
        Group group = existing.get();
        boolean has = group.permissions().contains(permission);
        if (add && has) {
            send(source, tr(source, "group.perm.add.already", groupId, permission), ChatFormatting.GRAY);
            return Command.SINGLE_SUCCESS;
        }
        if (!add && !has) {
            send(source, tr(source, "group.perm.remove.missing", groupId, permission), ChatFormatting.GRAY);
            return Command.SINGLE_SUCCESS;
        }
        ConfigManager.GroupOutcome outcome = add
                ? ConfigManager.addGroupPermission(groupId, permission)
                : ConfigManager.removeGroupPermission(groupId, permission);
        if (!outcome.success()) {
            send(source, tr(source, "group.op.failed", outcome.error()), ChatFormatting.RED);
            return 0;
        }
        send(source, tr(source, add ? "group.perm.add.ok" : "group.perm.remove.ok", permission, groupId),
                ChatFormatting.GREEN);
        ModuleCommands.refreshCommandTrees(source.getServer());
        ServerWelcomeMod.LOGGER.info("Comando group perm {} di {}: permesso '{}' {} al gruppo '{}'",
                add ? "add" : "remove", source.getTextName(), permission,
                add ? "aggiunto" : "rimosso", groupId);
        sendGroupWarnings(source, outcome.warnings());
        return Command.SINGLE_SUCCESS;
    }

    private static String availableGroupIds(CommandSourceStack source) {
        List<String> ids = ConfigManager.groups().ids();
        return ids.isEmpty() ? noneWord(source) : String.join(", ", ids);
    }

    private static void sendGroupWarnings(CommandSourceStack source, List<String> warnings) {
        if (!warnings.isEmpty()) {
            send(source, tr(source, "warnings.inConsole", String.valueOf(warnings.size())), ChatFormatting.YELLOW);
        }
    }

    private static int groupDisplayName(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        String groupId = StringArgumentType.getString(context, "group");
        String newName = StringArgumentType.getString(context, "displayName").trim();
        String caller = source.getTextName();

        if (newName.isEmpty()) {
            send(source, Component.literal(tr(source, "group.displayname.empty")).withStyle(ChatFormatting.RED));
            return 0;
        }
        if (newName.length() > MAX_DISPLAY_NAME_LENGTH) {
            send(source, Component.literal(tr(source, "group.displayname.toolong",
                    String.valueOf(MAX_DISPLAY_NAME_LENGTH))).withStyle(ChatFormatting.RED));
            return 0;
        }

        ConfigManager.DisplayNameOutcome outcome = ConfigManager.setGroupDisplayName(groupId, newName);
        if (!outcome.success()) {
            send(source, Component.literal(tr(source, "group.displayname.failed", outcome.error()))
                    .withStyle(ChatFormatting.RED));
            ServerWelcomeMod.LOGGER.warn("Comando group displayname di {} per '{}': fallito ({})",
                    caller, groupId, outcome.error());
            return 0;
        }

        // Il {rank} di tutti i player online dipende dal displayName: riapplica il prefisso.
        PrefixManager.refreshAll(source.getServer());

        if (outcome.previousDisplayName().equals(outcome.newDisplayName())) {
            send(source, Component.literal(tr(source, "group.displayname.same", groupId, newName))
                    .withStyle(ChatFormatting.GRAY));
            ConfigManager.debug("Comando group displayname di {}: gruppo '{}' già con nome '{}'",
                    caller, groupId, newName);
        } else {
            send(source, Component.literal(tr(source, "group.displayname.changed", groupId,
                    outcome.previousDisplayName(), newName)).withStyle(ChatFormatting.GREEN));
            ServerWelcomeMod.LOGGER.info("Comando group displayname di {}: gruppo '{}' rinominato da '{}' a '{}'",
                    caller, groupId, outcome.previousDisplayName(), newName);
        }
        if (!outcome.warnings().isEmpty()) {
            send(source, Component.literal(tr(source, "warnings.inConsole",
                    String.valueOf(outcome.warnings().size()))).withStyle(ChatFormatting.YELLOW));
        }
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /serverwelcome welcome
    // ------------------------------------------------------------------

    private static int welcome(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        String caller = source.getTextName();

        if (WelcomeDialog.sendManual(target)) {
            String key = ServerWelcomeConfig.WELCOME_ENABLED.get() ? "welcome.sent" : "welcome.sent.manual";
            send(source, Component.literal(tr(source, key, targetName)).withStyle(ChatFormatting.GREEN));
            ConfigManager.debug("Comando welcome di {} per {}: dialog inviato", caller, targetName);
            return Command.SINGLE_SUCCESS;
        }
        send(source, Component.literal(tr(source, "welcome.failed", targetName)).withStyle(ChatFormatting.RED));
        ConfigManager.debug("Comando welcome di {} per {}: invio fallito", caller, targetName);
        return 0;
    }

    // ------------------------------------------------------------------
    // /serverwelcome interaction list|block|entity
    // ------------------------------------------------------------------

    private static int interactionList(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<? extends String> blocks = ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.get();
        List<? extends String> entities = ServerWelcomeConfig.INTERACTION_BLOCKED_ENTITIES.get();

        send(source, Component.literal(tr(source, "interaction.list.header",
                ServerWelcomeConfig.INTERACTION_ENABLED.get(),
                ServerWelcomeConfig.INTERACTION_SURVIVAL_ONLY.get(),
                ServerWelcomeConfig.INTERACTION_BLOCK_ADVENTURE.get(),
                ServerWelcomeConfig.INTERACTION_PREVENT_BREAKING_BLOCKED_BLOCKS.get(),
                ServerWelcomeConfig.INTERACTION_PREVENT_ATTACKING_BLOCKED_ENTITIES.get())).withStyle(ChatFormatting.GRAY));
        send(source, Component.literal(tr(source, "interaction.list.blocks",
                String.valueOf(blocks.size()), listOrNone(source, blocks))).withStyle(ChatFormatting.GREEN));
        send(source, Component.literal(tr(source, "interaction.list.entities",
                String.valueOf(entities.size()), listOrNone(source, entities))).withStyle(ChatFormatting.GREEN));
        send(source, Component.literal(tr(source, "interaction.list.message",
                TextParser.toLogText(ServerWelcomeConfig.INTERACTION_MESSAGE.get()),
                ServerWelcomeConfig.INTERACTION_ACTION_BAR.get())).withStyle(ChatFormatting.GRAY));
        ConfigManager.debug("Comando interaction list di {}", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int interactionAdd(CommandContext<CommandSourceStack> context, boolean block) {
        CommandSourceStack source = context.getSource();
        String caller = source.getTextName();
        String raw = StringArgumentType.getString(context, "valore");

        Optional<String> normalized = block
                ? InteractionRules.normalizeBlockPattern(raw)
                : InteractionRules.normalizeEntityPattern(raw);
        if (normalized.isEmpty()) {
            String key = block ? "interaction.add.invalid.block" : "interaction.add.invalid.entity";
            send(source, Component.literal(tr(source, key)).withStyle(ChatFormatting.RED));
            return 0;
        }
        String value = normalized.get();
        if (value.indexOf('*') < 0) {
            boolean exists = block
                    ? InteractionRules.blockPatternExists(value)
                    : InteractionRules.entityPatternExists(value);
            if (!exists) {
                String key = block ? "interaction.add.unknown.block" : "interaction.add.unknown.entity";
                send(source, Component.literal(tr(source, key, value)).withStyle(ChatFormatting.RED));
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
                String key = block ? "interaction.add.already.block" : "interaction.add.already.entity";
                send(source, Component.literal(tr(source, key, existing)).withStyle(ChatFormatting.GRAY));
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

        String key = block ? "interaction.add.ok.block" : "interaction.add.ok.entity";
        send(source, Component.literal(tr(source, key, value, String.valueOf(saved.size()), listOrNone(source, saved)))
                .withStyle(ChatFormatting.GREEN));
        ServerWelcomeMod.LOGGER.info("Comando interaction {} add di {}: aggiunto '{}' (lista: {})",
                block ? "block" : "entity", caller, value, listOrNoneUnlocalized(saved));
        return Command.SINGLE_SUCCESS;
    }

    private static int interactionRemove(CommandContext<CommandSourceStack> context, boolean block) {
        CommandSourceStack source = context.getSource();
        String caller = source.getTextName();
        String raw = StringArgumentType.getString(context, "valore");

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
            String key = block ? "interaction.remove.missing.block" : "interaction.remove.missing.entity";
            send(source, Component.literal(tr(source, key, raw, String.valueOf(current.size()),
                    listOrNone(source, current))).withStyle(ChatFormatting.RED));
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

        String key = block ? "interaction.remove.ok.block" : "interaction.remove.ok.entity";
        send(source, Component.literal(tr(source, key, removedValue, String.valueOf(saved.size()),
                listOrNone(source, saved))).withStyle(ChatFormatting.GREEN));
        ServerWelcomeMod.LOGGER.info("Comando interaction {} remove di {}: rimosso '{}' (lista: {})",
                block ? "block" : "entity", caller, removedValue, listOrNoneUnlocalized(saved));
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /serverwelcome prefix set|clear
    // ------------------------------------------------------------------

    private static int prefixSet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        String text = StringArgumentType.getString(context, "prefix");
        String caller = source.getTextName();

        if (!ServerWelcomeConfig.PREFIX_CUSTOM_OVERRIDES_ENABLED.get()) {
            send(source, Component.literal(tr(source, "prefix.set.disabled")).withStyle(ChatFormatting.RED));
            ConfigManager.debug("Comando prefix set di {} per {}: rifiutato (customOverridesEnabled=false)",
                    caller, targetName);
            return 0;
        }
        if (text.isBlank()) {
            send(source, Component.literal(tr(source, "prefix.set.empty", targetName)).withStyle(ChatFormatting.RED));
            return 0;
        }

        String previous = PrefixManager.storedOverride(target).orElse(null);
        PrefixManager.setOverride(target, text);
        PrefixManager.refresh(target);

        MutableComponent message = Component.literal(tr(source, "prefix.set.ok", targetName))
                .withStyle(ChatFormatting.GREEN)
                .append(PrefixManager.buildPrefix(target))
                .append(Component.literal(tr(source, "prefix.set.source", text)).withStyle(ChatFormatting.GRAY));
        if (!ServerWelcomeConfig.PREFIX_ENABLED.get()) {
            message.append(Component.literal(tr(source, "prefix.set.notApplied")).withStyle(ChatFormatting.YELLOW));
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
            send(source, Component.literal(tr(source, "prefix.clear.none", targetName)).withStyle(ChatFormatting.GRAY));
            ConfigManager.debug("Comando prefix clear di {}: nessun override per {}", caller, targetName);
            return Command.SINGLE_SUCCESS;
        }

        MutableComponent message = Component.literal(tr(source, "prefix.clear.ok", targetName))
                .withStyle(ChatFormatting.GREEN)
                .append(PrefixManager.buildPrefix(target));
        send(source, message);
        ServerWelcomeMod.LOGGER.info("Comando prefix clear di {}: override prefisso di {} rimosso", caller, targetName);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /balance (alias /bal, /money)
    // ------------------------------------------------------------------

    private static int balanceSelf(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, Component.literal(tr(source, "balance.console")).withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        String balance = EconomyManager.format(EconomyManager.getBalance(player));
        send(source, Component.literal(tr(source, "balance.self", balance)).withStyle(ChatFormatting.GREEN));
        ConfigManager.debug("Comando balance di {}: saldo {}", player.getGameProfile().name(), balance);
        return Command.SINGLE_SUCCESS;
    }

    private static int balanceOther(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        String balance = EconomyManager.format(EconomyManager.getBalance(target));
        send(source, Component.literal(tr(source, "balance.other", targetName, balance)).withStyle(ChatFormatting.GREEN));
        ConfigManager.debug("Comando balance di {} per {}: saldo {}", source.getTextName(), targetName, balance);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /serverwelcome economy list|interval|playreward|mobreward|playerreward|give|take|set
    // ------------------------------------------------------------------

    private static int economyList(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        send(source, Component.literal(tr(source, "economy.list.header",
                ServerWelcomeConfig.ECONOMY_ENABLED.get(),
                ServerWelcomeConfig.ECONOMY_CURRENCY_SYMBOL.get(),
                EconomyManager.format(ServerWelcomeConfig.ECONOMY_STARTING_BALANCE.get()),
                String.valueOf(ServerWelcomeConfig.ECONOMY_PLAYTIME_INTERVAL_SECONDS.get()),
                EconomyManager.format(ServerWelcomeConfig.ECONOMY_PLAYTIME_REWARD.get()),
                EconomyManager.format(ServerWelcomeConfig.ECONOMY_MOB_KILL_REWARD.get()),
                EconomyManager.format(ServerWelcomeConfig.ECONOMY_PLAYER_KILL_REWARD.get()))).withStyle(ChatFormatting.GRAY));
        ConfigManager.debug("Comando economy list di {}", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int economyInterval(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawDuration = StringArgumentType.getString(context, "durata");
        OptionalLong parsed = DurationParser.parse(rawDuration);
        if (parsed.isEmpty() || parsed.getAsLong() > ServerWelcomeConfig.ECONOMY_PLAYTIME_INTERVAL_MAX_SECONDS) {
            send(source, Component.literal(tr(source, "economy.err.interval",
                    String.valueOf(ServerWelcomeConfig.ECONOMY_PLAYTIME_INTERVAL_MAX_SECONDS)))
                    .withStyle(ChatFormatting.RED));
            ConfigManager.debug("Comando economy interval di {}: durata non valida '{}'",
                    source.getTextName(), rawDuration);
            return 0;
        }
        int seconds = (int) parsed.getAsLong();
        ServerWelcomeConfig.ECONOMY_PLAYTIME_INTERVAL_SECONDS.set(seconds);
        ServerWelcomeConfig.SPEC.save();
        EconomyManager.resetPlaytimeTimer();
        send(source, Component.literal(tr(source, "economy.set.interval", String.valueOf(seconds)))
                .withStyle(ChatFormatting.GREEN));
        ServerWelcomeMod.LOGGER.info("Comando economy interval di {}: intervallo gioco impostato a {}s (input '{}')",
                source.getTextName(), seconds, rawDuration);
        return Command.SINGLE_SUCCESS;
    }

    private static int economyPlayReward(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        double amount = EconomyManager.normalize(DoubleArgumentType.getDouble(context, "importo"));
        ServerWelcomeConfig.ECONOMY_PLAYTIME_REWARD.set(amount);
        ServerWelcomeConfig.SPEC.save();
        EconomyManager.resetPlaytimeTimer();
        send(source, Component.literal(tr(source, "economy.set.playreward", EconomyManager.format(amount),
                String.valueOf(ServerWelcomeConfig.ECONOMY_PLAYTIME_INTERVAL_SECONDS.get())))
                .withStyle(ChatFormatting.GREEN));
        ServerWelcomeMod.LOGGER.info("Comando economy playreward di {}: ricompensa gioco impostata a {}",
                source.getTextName(), EconomyManager.format(amount));
        return Command.SINGLE_SUCCESS;
    }

    private static int economyMobReward(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        double amount = EconomyManager.normalize(DoubleArgumentType.getDouble(context, "importo"));
        ServerWelcomeConfig.ECONOMY_MOB_KILL_REWARD.set(amount);
        ServerWelcomeConfig.SPEC.save();
        send(source, Component.literal(tr(source, "economy.set.mobreward", EconomyManager.format(amount)))
                .withStyle(ChatFormatting.GREEN));
        ServerWelcomeMod.LOGGER.info("Comando economy mobreward di {}: ricompensa kill mob impostata a {}",
                source.getTextName(), EconomyManager.format(amount));
        return Command.SINGLE_SUCCESS;
    }

    private static int economyPlayerReward(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        double amount = EconomyManager.normalize(DoubleArgumentType.getDouble(context, "importo"));
        ServerWelcomeConfig.ECONOMY_PLAYER_KILL_REWARD.set(amount);
        ServerWelcomeConfig.SPEC.save();
        send(source, Component.literal(tr(source, "economy.set.playerreward", EconomyManager.format(amount)))
                .withStyle(ChatFormatting.GREEN));
        ServerWelcomeMod.LOGGER.info("Comando economy playerreward di {}: ricompensa kill player impostata a {}",
                source.getTextName(), EconomyManager.format(amount));
        return Command.SINGLE_SUCCESS;
    }

    private static int economyAdjust(CommandContext<CommandSourceStack> context, EconomyAction action)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String targetName = target.getGameProfile().name();
        double amount = EconomyManager.normalize(DoubleArgumentType.getDouble(context, "importo"));
        String caller = source.getTextName();

        switch (action) {
            case GIVE -> {
                double next = EconomyManager.addBalance(target, amount);
                send(source, Component.literal(tr(source, "economy.give", EconomyManager.format(amount), targetName,
                        EconomyManager.format(next))).withStyle(ChatFormatting.GREEN));
                // Messaggio privato al player che riceve i soldi (nella sua lingua).
                EconomyManager.notifyEarning(target, "economy.notify.give", EconomyManager.format(amount),
                        EconomyManager.format(next));
                ServerWelcomeMod.LOGGER.info("Comando economy give di {}: +{} a {} (saldo {})",
                        caller, EconomyManager.format(amount), targetName, EconomyManager.format(next));
            }
            case TAKE -> {
                double current = EconomyManager.getBalance(target);
                if (current < amount) {
                    send(source, Component.literal(tr(source, "economy.take.insufficient", targetName,
                            EconomyManager.format(current), EconomyManager.format(amount))).withStyle(ChatFormatting.RED));
                    return 0;
                }
                double next = EconomyManager.addBalance(target, -amount);
                send(source, Component.literal(tr(source, "economy.take", EconomyManager.format(amount), targetName,
                        EconomyManager.format(next))).withStyle(ChatFormatting.GREEN));
                ServerWelcomeMod.LOGGER.info("Comando economy take di {}: -{} a {} (saldo {})",
                        caller, EconomyManager.format(amount), targetName, EconomyManager.format(next));
            }
            case SET -> {
                double previous = EconomyManager.getBalance(target);
                EconomyManager.setBalance(target, amount);
                send(source, Component.literal(tr(source, "economy.set", targetName, EconomyManager.format(amount),
                        EconomyManager.format(previous))).withStyle(ChatFormatting.GREEN));
                ServerWelcomeMod.LOGGER.info("Comando economy set di {}: saldo di {} impostato a {} (prima {})",
                        caller, targetName, EconomyManager.format(amount), EconomyManager.format(previous));
            }
        }
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils setspawn [player]
    // ------------------------------------------------------------------

    private static int setSpawn(CommandContext<CommandSourceStack> context, ServerPlayer explicitTarget)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = explicitTarget != null ? explicitTarget : source.getPlayer();
        if (target == null) {
            send(source, tr(source, "spawn.err.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        if (!ModuleManager.isEnabled(ModuleId.SPAWN)) {
            send(source, tr(source, "common.moduleDisabled"), ChatFormatting.RED);
            return 0;
        }
        if (!SpawnManager.setSpawn(target)) {
            send(source, tr(source, "spawn.err.failed"), ChatFormatting.RED);
            return 0;
        }
        BlockPos pos = target.blockPosition();
        String dimension = target.level().dimension().identifier().toString();
        send(source, tr(source, "spawn.set.ok",
                String.valueOf(pos.getX()), String.valueOf(pos.getY()), String.valueOf(pos.getZ()),
                dimension, target.getGameProfile().name()), ChatFormatting.GREEN);
        ServerWelcomeMod.LOGGER.info("Comando setspawn di {}: spawn impostato su ({}, {}, {}) in {} (posizione di {})",
                source.getTextName(), pos.getX(), pos.getY(), pos.getZ(), dimension, target.getGameProfile().name());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils help e /utils info (pubblici)
    // ------------------------------------------------------------------

    private static int help(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        send(source, tr(source, "utils.help.header", modVersion()), ChatFormatting.AQUA);
        send(source, tr(source, "utils.help.public.header"), ChatFormatting.GOLD);
        // I comandi pubblici vengono mostrati solo se il relativo modulo è attivo.
        if (ModuleManager.isEnabled(ModuleId.ECONOMY)) {
            send(source, tr(source, "utils.help.public.balance"), ChatFormatting.GRAY);
        }
        if (ModuleManager.isEnabled(ModuleId.KITS)) {
            send(source, tr(source, "utils.help.public.kits"), ChatFormatting.GRAY);
        }
        if (ModuleManager.isEnabled(ModuleId.HOMES)) {
            send(source, tr(source, "utils.help.public.homes"), ChatFormatting.GRAY);
        }
        if (ModuleManager.isEnabled(ModuleId.WARPS)) {
            send(source, tr(source, "utils.help.public.warps"), ChatFormatting.GRAY);
        }
        if (ModuleManager.isEnabled(ModuleId.TPA)) {
            send(source, tr(source, "utils.help.public.tpa"), ChatFormatting.GRAY);
        }
        if (ShopCatalog.shopAvailable()) {
            send(source, tr(source, "utils.help.public.shop"), ChatFormatting.GRAY);
        }
        if (ModuleManager.isEnabled(ModuleId.CUSTOMHEADS)) {
            send(source, tr(source, "utils.help.public.customheads"), ChatFormatting.GRAY);
        }
        if (ModuleManager.isEnabled(ModuleId.PLAYER)) {
            String playerCommands = PlayerCommands.availableCommandsSummary(source);
            if (!playerCommands.isEmpty()) {
                send(source, tr(source, "utils.help.public.player", playerCommands), ChatFormatting.GRAY);
            }
        }
        if (canAdmin(source)) {
            send(source, tr(source, "utils.help.admin.header"), ChatFormatting.GOLD);
            List<String> keys = new ArrayList<>();
            keys.add("utils.help.admin.help");
            keys.add("utils.help.admin.info");
            keys.add("utils.help.admin.reload");
            keys.add("utils.help.admin.update");
            keys.add("utils.help.admin.module");
            keys.add("utils.help.admin.player");
            if (ModuleManager.isEnabled(ModuleId.WELCOME)) {
                keys.add("utils.help.admin.welcome");
            }
            if (ModuleManager.isEnabled(ModuleId.PREFIX)) {
                keys.add("utils.help.admin.prefix");
            }
            if (ModuleManager.isEnabled(ModuleId.PERMS)) {
                keys.add("utils.help.admin.group");
            }
            if (ModuleManager.isEnabled(ModuleId.INTERACTION)) {
                keys.add("utils.help.admin.interaction");
            }
            if (ModuleManager.isEnabled(ModuleId.ECONOMY)) {
                keys.add("utils.help.admin.economy");
            }
            if (ModuleManager.isEnabled(ModuleId.WARPS)) {
                keys.add("utils.help.admin.warp");
            }
            if (ModuleManager.isEnabled(ModuleId.KITS)) {
                keys.add("utils.help.admin.kit");
            }
            if (ModuleManager.isEnabled(ModuleId.BROADCAST)) {
                keys.add("utils.help.admin.broadcast");
            }
            if (ModuleManager.isEnabled(ModuleId.SHORT_COMMANDS)) {
                keys.add("utils.help.admin.shortcommands");
            }
            if (ModuleManager.isEnabled(ModuleId.SPAWN)) {
                keys.add("utils.help.admin.setspawn");
            }
            if (ModuleManager.isEnabled(ModuleId.CLEARLAG)) {
                keys.add("utils.help.admin.clearlag");
            }
            if (ModuleManager.isEnabled(ModuleId.LOGIN)) {
                keys.add("utils.help.admin.login");
            }
            if (ModuleManager.isEnabled(ModuleId.CUSTOMHEADS)) {
                keys.add("utils.help.admin.heads");
            }
            for (String key : keys) {
                send(source, tr(source, key), ChatFormatting.GRAY);
            }
        } else {
            send(source, tr(source, "utils.help.nonAdmin"), ChatFormatting.DARK_GRAY);
        }
        send(source, tr(source, "utils.help.aliases"), ChatFormatting.DARK_GRAY);
        ConfigManager.debug("Comando /utils help di {}", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int info(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        boolean modLoaded = ModList.get().isLoaded(ServerWelcomeMod.MOD_ID);
        boolean configLoaded = ServerWelcomeConfig.SPEC.isLoaded();
        boolean kitsLoaded = KitManager.isInitialized();
        boolean healthy = modLoaded && configLoaded;
        String yes = tr(source, "common.yes");
        String no = "no";

        send(source, tr(source, "utils.info.title", modVersion(), neoForgeVersion()), ChatFormatting.AQUA);
        send(source, tr(source, "utils.info.status",
                tr(source, healthy ? "utils.info.status.ok" : "utils.info.status.problem"),
                modLoaded ? yes : no, configLoaded ? yes : no, kitsLoaded ? yes : no),
                healthy ? ChatFormatting.GREEN : ChatFormatting.RED);
        // Le funzioni sono "on" solo se il modulo è attivo E il flag enabled della sua sezione di config è true.
        send(source, tr(source, "utils.info.features",
                onOff(ModuleManager.isActive(ModuleId.WELCOME)),
                onOff(ModuleManager.isActive(ModuleId.PREFIX)), ServerWelcomeConfig.PREFIX_MODE.get(),
                onOff(ModuleManager.isActive(ModuleId.PERMS)), String.valueOf(ConfigManager.groups().size()),
                onOff(ModuleManager.isActive(ModuleId.INTERACTION)),
                onOff(ModuleManager.isActive(ModuleId.ECONOMY)),
                onOff(kitsLoaded && ModuleManager.isActive(ModuleId.KITS)), String.valueOf(KitManager.kits().size()),
                onOff(ModuleManager.isActive(ModuleId.TELEPORTATION)),
                onOff(ModuleManager.isActive(ModuleId.HOMES)),
                onOff(ModuleManager.isActive(ModuleId.WARPS)),
                onOff(ModuleManager.isActive(ModuleId.TPA)),
                onOff(ModuleManager.isActive(ModuleId.PLAYER)),
                String.valueOf(ModuleManager.isActive(ModuleId.PLAYER) ? PlayerConfig.enabledCommandCount() : 0),
                onOff(ModuleManager.isActive(ModuleId.BROADCAST)),
                String.valueOf(BroadcastManager.broadcasts().size()),
                onOff(ModuleManager.isActive(ModuleId.SPAWN)),
                onOff(ModuleManager.isActive(ModuleId.CLEARLAG)),
                onOff(ModuleManager.isActive(ModuleId.CUSTOMHEADS)),
                String.valueOf(CustomHeadsManager.heads().size())),
                ChatFormatting.GRAY);
        send(source, tr(source, "utils.info.modules", modulesSummary(),
                String.valueOf(ModuleManager.countEnabled()), String.valueOf(ModuleId.values().length)),
                ChatFormatting.GRAY);
        send(source, tr(source, "utils.info.commands"), ChatFormatting.GRAY);
        ConfigManager.debug("Comando /utils info di {}: modLoaded={}, configLoaded={}, kitsLoaded={}, moduli={}/{}",
                source.getTextName(), modLoaded, configLoaded, kitsLoaded,
                ModuleManager.countEnabled(), ModuleId.values().length);
        return Command.SINGLE_SUCCESS;
    }

    private static String modulesSummary() {
        StringBuilder sb = new StringBuilder();
        for (ModuleId module : ModuleId.values()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(module.id()).append('=').append(onOff(ModuleManager.isEnabled(module)));
        }
        return sb.toString();
    }

    private static String onOff(boolean value) {
        return value ? "on" : "off";
    }

    /** Versione della mod da FML (neoforge.mods.toml), es. {@code 0.9.0}; {@code "?"} se non disponibile. */
    private static String modVersion() {
        return ModList.get().getModContainerById(ServerWelcomeMod.MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("?");
    }

    private static String neoForgeVersion() {
        return ModList.get().getModContainerById("neoforge")
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("?");
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static String noneWord(CommandSourceStack source) {
        return tr(source, "common.none");
    }

    private static String listOrNone(CommandSourceStack source, Collection<? extends String> values) {
        return values.isEmpty() ? noneWord(source) : String.join(", ", values);
    }

    private static String listOrNoneUnlocalized(Collection<? extends String> values) {
        return values.isEmpty() ? "nessuno" : String.join(", ", values);
    }

    private static void send(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> PREFIX.copy().append(message), false);
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        send(source, Component.literal(text).withStyle(color));
    }
}
