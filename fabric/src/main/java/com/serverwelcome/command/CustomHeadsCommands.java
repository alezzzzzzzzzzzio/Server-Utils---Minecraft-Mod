package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.customheads.CustomHead;
import com.serverwelcome.customheads.CustomHeadsManager;
import com.serverwelcome.customheads.CustomHeadsMenu;
import com.serverwelcome.customheads.HeadCategory;
import com.serverwelcome.customheads.HeadTextures;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Comandi del modulo Custom Heads.
 *
 * <p>Pubblico (solo con modulo attivo): {@code /customheads [categoria]} apre il menu
 * delle teste; richiede il permesso {@code serverwelcome.customheads.use} (gruppo
 * interno, OP level 2 o LuckPerms/PermissionAPI).</p>
 *
 * <p>Admin sotto {@code /utils heads} (permesso admin e modulo attivo):
 * {@code list [categoria]}, {@code info <id>}, {@code add <id> <categoria> <texture>
 * [nome...]}, {@code remove <id>}, {@code rename <id> <nome...>}, {@code settexture
 * <id> <texture>}, {@code setcategory <id> <categoria>}, {@code give <player> <id>},
 * {@code reload}; categorie: {@code category list|add|rename|seticon|remove|move}.</p>
 */
public final class CustomHeadsCommands {
    private static final List<String> ICON_CANDIDATES = List.of(
            "minecraft:chest", "minecraft:apple", "minecraft:bone", "minecraft:lantern", "minecraft:nether_star",
            "minecraft:flower_pot", "minecraft:book", "minecraft:player_head", "minecraft:cake", "minecraft:gold_ingot",
            "minecraft:emerald", "minecraft:diamond", "minecraft:compass", "minecraft:clock", "minecraft:heart_of_the_sea");

    private static final SuggestionProvider<CommandSourceStack> HEAD_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(CustomHeadsManager.headIds(), builder);
    private static final SuggestionProvider<CommandSourceStack> CATEGORY_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(CustomHeadsManager.categoryIds(), builder);
    private static final SuggestionProvider<CommandSourceStack> ITEM_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(ICON_CANDIDATES, builder);

    private CustomHeadsCommands() {}

    // ------------------------------------------------------------------ Comando pubblico

    public static void registerPublic(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("customheads")
                .requires(source -> ModuleManager.isEnabled(ModuleId.CUSTOMHEADS))
                .executes(context -> open(context, null))
                .then(Commands.argument("categoria", StringArgumentType.word())
                        .suggests(CATEGORY_SUGGESTIONS)
                        .executes(context -> open(context, StringArgumentType.getString(context, "categoria")))));
    }

    private static int open(CommandContext<CommandSourceStack> context, String rawCategory) {
        CommandSourceStack source = context.getSource();
        ServerPlayer viewer = source.getPlayer();
        if (viewer == null) {
            sendKey(source, "common.playerOnly", ChatFormatting.RED);
            return 0;
        }
        if (!ModuleManager.isActive(ModuleId.CUSTOMHEADS)) {
            sendKey(source, "customheads.err.disabled", ChatFormatting.RED);
            return 0;
        }
        ServerPlayer caller = PermissionManager.callerPlayer(source);
        ServerPlayer subject = caller != null ? caller : viewer;
        if (!PermissionManager.canUseCustomHeads(subject)) {
            sendKey(source, "customheads.err.noPermission", ChatFormatting.RED);
            SoundService.error(viewer);
            return 0;
        }
        if (CustomHeadsManager.categories().isEmpty()) {
            sendKey(source, "customheads.err.noCategories", ChatFormatting.RED);
            return 0;
        }
        if (rawCategory != null && CustomHeadsManager.findCategory(rawCategory).isEmpty()) {
            sendKey(source, "customheads.err.unknownCategory", ChatFormatting.RED, rawCategory.trim(),
                    listOrNone(CustomHeadsManager.categoryIds()));
            SoundService.error(viewer);
            return 0;
        }
        boolean opened = CustomHeadsMenu.open(viewer, rawCategory);
        if (opened) {
            ConfigManager.debug("Comando /customheads di {}: menu aperto (categoria={})",
                    viewer.getGameProfile().name(), rawCategory == null ? "prima" : rawCategory);
        }
        return opened ? Command.SINGLE_SUCCESS : 0;
    }

    // ------------------------------------------------------------------ Nodo admin /utils heads

    public static LiteralArgumentBuilder<CommandSourceStack> adminNode() {
        return Commands.literal("heads")
                .then(Commands.literal("list")
                        .executes(context -> list(context, null))
                        .then(Commands.argument("categoria", StringArgumentType.word())
                                .suggests(CATEGORY_SUGGESTIONS)
                                .executes(context -> list(context, StringArgumentType.getString(context, "categoria")))))
                .then(Commands.literal("info")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(HEAD_SUGGESTIONS)
                                .executes(CustomHeadsCommands::info)))
                .then(Commands.literal("add")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .then(Commands.argument("categoria", StringArgumentType.word())
                                        .suggests(CATEGORY_SUGGESTIONS)
                                        .then(Commands.argument("texture", StringArgumentType.greedyString())
                                                .executes(CustomHeadsCommands::add)))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(HEAD_SUGGESTIONS)
                                .executes(CustomHeadsCommands::remove)))
                .then(Commands.literal("rename")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(HEAD_SUGGESTIONS)
                                .then(Commands.argument("nome", StringArgumentType.greedyString())
                                        .executes(CustomHeadsCommands::rename))))
                .then(Commands.literal("settexture")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(HEAD_SUGGESTIONS)
                                .then(Commands.argument("texture", StringArgumentType.greedyString())
                                        .executes(CustomHeadsCommands::setTexture))))
                .then(Commands.literal("setcategory")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(HEAD_SUGGESTIONS)
                                .then(Commands.argument("categoria", StringArgumentType.word())
                                        .suggests(CATEGORY_SUGGESTIONS)
                                        .executes(CustomHeadsCommands::setCategory))))
                .then(Commands.literal("give")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(HEAD_SUGGESTIONS)
                                        .executes(CustomHeadsCommands::give))))
                .then(Commands.literal("category")
                        .then(Commands.literal("list")
                                .executes(CustomHeadsCommands::categoryList))
                        .then(Commands.literal("add")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .executes(context -> categoryAdd(context, null))
                                        .then(Commands.argument("nome", StringArgumentType.greedyString())
                                                .executes(context -> categoryAdd(context,
                                                        StringArgumentType.getString(context, "nome"))))))
                        .then(Commands.literal("rename")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(CATEGORY_SUGGESTIONS)
                                        .then(Commands.argument("nome", StringArgumentType.greedyString())
                                                .executes(CustomHeadsCommands::categoryRename))))
                        .then(Commands.literal("seticon")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(CATEGORY_SUGGESTIONS)
                                        .then(Commands.argument("oggetto", StringArgumentType.greedyString())
                                                .suggests(ITEM_SUGGESTIONS)
                                                .executes(CustomHeadsCommands::categorySetIcon))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(CATEGORY_SUGGESTIONS)
                                        .executes(CustomHeadsCommands::categoryRemove)))
                        .then(Commands.literal("move")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(CATEGORY_SUGGESTIONS)
                                        .then(Commands.literal("up")
                                                .executes(context -> categoryMove(context, -1)))
                                        .then(Commands.literal("down")
                                                .executes(context -> categoryMove(context, 1))))))
                .then(Commands.literal("reload")
                        .executes(CustomHeadsCommands::reload));
    }

    // ------------------------------------------------------------------ Handler teste

    private static int list(CommandContext<CommandSourceStack> context, String rawCategory) {
        CommandSourceStack source = context.getSource();
        HeadCategory filter = null;
        if (rawCategory != null) {
            filter = CustomHeadsManager.findCategory(rawCategory).orElse(null);
            if (filter == null) {
                sendKey(source, "customheads.err.categoryNotFound", ChatFormatting.RED, rawCategory.trim(),
                        listOrNone(CustomHeadsManager.categoryIds()));
                SoundService.error(source.getPlayer());
                return 0;
            }
        }
        final String filterId = filter == null ? null : filter.id();
        List<CustomHead> heads = CustomHeadsManager.heads().stream()
                .filter(head -> filterId == null || head.category().equals(filterId)).toList();
        int categoryCount = filterId == null ? CustomHeadsManager.categories().size() : 1;
        sendKey(source, "customheads.admin.listHeader", ChatFormatting.AQUA,
                String.valueOf(heads.size()), String.valueOf(categoryCount));
        if (heads.isEmpty()) {
            if (filter != null) {
                sendKey(source, "customheads.admin.listEmptyCategory", ChatFormatting.GRAY,
                        CustomHeadsManager.plainName(filter.name()));
            } else {
                sendKey(source, "customheads.admin.listEmpty", ChatFormatting.GRAY);
            }
            return Command.SINGLE_SUCCESS;
        }
        for (CustomHead head : heads) {
            String url = HeadTextures.skinUrl(head.texture());
            sendKey(source, "customheads.admin.listEntry", ChatFormatting.GRAY, head.id(),
                    CustomHeadsManager.plainName(head.name()), head.category(), url == null ? "-" : url);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int info(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        Optional<CustomHead> found = CustomHeadsManager.findHead(rawId);
        if (found.isEmpty()) {
            sendNotFound(source, rawId, false);
            return 0;
        }
        CustomHead head = found.get();
        sendKey(source, "customheads.admin.infoTitle", ChatFormatting.AQUA, head.id());
        sendField(source, "id", head.id());
        sendField(source, "name", CustomHeadsManager.plainName(head.name()));
        String categoryLabel = CustomHeadsManager.findCategory(head.category())
                .map(category -> category.id() + " (" + CustomHeadsManager.plainName(category.name()) + ")")
                .orElse(head.category());
        sendField(source, "category", categoryLabel);
        String url = HeadTextures.skinUrl(head.texture());
        sendField(source, "texture", url == null ? "-" : url);
        sendField(source, "textureValue", head.texture());
        return Command.SINGLE_SUCCESS;
    }

    private static int add(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        String rawCategory = StringArgumentType.getString(context, "categoria");
        String rawTexture = StringArgumentType.getString(context, "texture");
        CustomHeadsManager.MutationResult result = CustomHeadsManager.addHead(rawId, rawCategory, rawTexture, null);
        if (!result.ok()) {
            return sendMutationError(source, result, false);
        }
        CustomHead created = CustomHeadsManager.findHead(rawId).orElse(null);
        String display = created == null ? rawId.trim().toLowerCase(java.util.Locale.ROOT)
                : CustomHeadsManager.plainName(created.name());
        String id = created == null ? rawId.trim().toLowerCase(java.util.Locale.ROOT) : created.id();
        String category = created == null ? rawCategory.trim().toLowerCase(java.util.Locale.ROOT) : created.category();
        return sendSuccess(source, result, "customheads.admin.added", display, id, category);
    }

    private static int remove(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        CustomHeadsManager.MutationResult result = CustomHeadsManager.removeHead(rawId);
        if (!result.ok()) {
            return sendMutationError(source, result, false);
        }
        String id = result.detail() == null || result.detail().isEmpty()
                ? rawId.trim().toLowerCase(java.util.Locale.ROOT) : result.detail();
        return sendSuccess(source, result, "customheads.admin.removed", id);
    }

    private static int rename(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        String rawName = StringArgumentType.getString(context, "nome");
        CustomHeadsManager.MutationResult result = CustomHeadsManager.renameHead(rawId, rawName);
        if (!result.ok()) {
            return sendMutationError(source, result, false);
        }
        CustomHead renamed = CustomHeadsManager.findHead(rawId).orElse(null);
        String display = renamed == null ? CustomHeadsManager.plainName(rawName) : CustomHeadsManager.plainName(renamed.name());
        String id = renamed == null ? rawId.trim().toLowerCase(java.util.Locale.ROOT) : renamed.id();
        return sendSuccess(source, result, "customheads.admin.renamed", id, display);
    }

    private static int setTexture(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        String rawTexture = StringArgumentType.getString(context, "texture");
        CustomHeadsManager.MutationResult result = CustomHeadsManager.setHeadTexture(rawId, rawTexture);
        if (!result.ok()) {
            return sendMutationError(source, result, false);
        }
        String id = CustomHeadsManager.findHead(rawId).map(CustomHead::id)
                .orElse(rawId.trim().toLowerCase(java.util.Locale.ROOT));
        return sendSuccess(source, result, "customheads.admin.textureSet", id);
    }

    private static int setCategory(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        String rawCategory = StringArgumentType.getString(context, "categoria");
        CustomHeadsManager.MutationResult result = CustomHeadsManager.setHeadCategory(rawId, rawCategory);
        if (!result.ok()) {
            return sendMutationError(source, result, false);
        }
        CustomHead head = CustomHeadsManager.findHead(rawId).orElse(null);
        String id = head == null ? rawId.trim().toLowerCase(java.util.Locale.ROOT) : head.id();
        String category = head == null ? rawCategory.trim().toLowerCase(java.util.Locale.ROOT) : head.category();
        return sendSuccess(source, result, "customheads.admin.categorySet", id, category);
    }

    private static int give(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer target;
        try {
            target = EntityArgument.getPlayer(context, "player");
        } catch (Exception e) {
            sendKey(source, "customheads.err.playerNotFound", ChatFormatting.RED);
            return 0;
        }
        String rawId = StringArgumentType.getString(context, "id");
        Optional<CustomHead> found = CustomHeadsManager.findHead(rawId);
        if (found.isEmpty()) {
            sendNotFound(source, rawId, false);
            SoundService.error(source.getPlayer());
            return 0;
        }
        CustomHeadsManager.giveHeadItem(target, found.get());
        sendKey(source, "customheads.admin.given", ChatFormatting.GREEN, found.get().id(), target.getGameProfile().name());
        SoundService.success(source.getPlayer());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------ Handler categorie

    private static int categoryList(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<HeadCategory> categories = CustomHeadsManager.categories();
        sendKey(source, "customheads.admin.categoryListHeader", ChatFormatting.AQUA, String.valueOf(categories.size()));
        for (HeadCategory category : categories) {
            sendKey(source, "customheads.admin.categoryEntry", ChatFormatting.GRAY, category.id(),
                    CustomHeadsManager.plainName(category.name()), category.icon(),
                    String.valueOf(CustomHeadsManager.headsInCategoryCount(category.id())));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int categoryAdd(CommandContext<CommandSourceStack> context, String rawName) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        CustomHeadsManager.MutationResult result = CustomHeadsManager.addCategory(rawId, rawName);
        if (!result.ok()) {
            return sendMutationError(source, result, true);
        }
        HeadCategory created = CustomHeadsManager.findCategory(rawId).orElse(null);
        String id = created == null ? rawId.trim().toLowerCase(java.util.Locale.ROOT) : created.id();
        String display = created == null ? CustomHeadsManager.plainName(rawName == null ? id : rawName)
                : CustomHeadsManager.plainName(created.name());
        return sendSuccess(source, result, "customheads.admin.categoryAdded", id, display);
    }

    private static int categoryRename(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        String rawName = StringArgumentType.getString(context, "nome");
        CustomHeadsManager.MutationResult result = CustomHeadsManager.renameCategory(rawId, rawName);
        if (!result.ok()) {
            return sendMutationError(source, result, true);
        }
        HeadCategory renamed = CustomHeadsManager.findCategory(rawId).orElse(null);
        String id = renamed == null ? rawId.trim().toLowerCase(java.util.Locale.ROOT) : renamed.id();
        String display = renamed == null ? CustomHeadsManager.plainName(rawName) : CustomHeadsManager.plainName(renamed.name());
        return sendSuccess(source, result, "customheads.admin.categoryRenamed", id, display);
    }

    private static int categorySetIcon(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        String rawIcon = StringArgumentType.getString(context, "oggetto");
        CustomHeadsManager.MutationResult result = CustomHeadsManager.setCategoryIcon(rawId, rawIcon);
        if (!result.ok()) {
            return sendMutationError(source, result, true);
        }
        HeadCategory category = CustomHeadsManager.findCategory(rawId).orElse(null);
        String id = category == null ? rawId.trim().toLowerCase(java.util.Locale.ROOT) : category.id();
        String icon = category == null ? rawIcon.trim() : category.icon();
        return sendSuccess(source, result, "customheads.admin.categoryIconSet", id, icon);
    }

    private static int categoryRemove(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        Optional<HeadCategory> before = CustomHeadsManager.findCategory(rawId);
        String id = before.map(HeadCategory::id).orElse(rawId.trim().toLowerCase(java.util.Locale.ROOT));
        CustomHeadsManager.MutationResult result = CustomHeadsManager.removeCategory(rawId);
        if (!result.ok()) {
            return sendMutationError(source, result, true);
        }
        return sendSuccess(source, result, "customheads.admin.categoryRemoved", id);
    }

    private static int categoryMove(CommandContext<CommandSourceStack> context, int delta) {
        CommandSourceStack source = context.getSource();
        String rawId = StringArgumentType.getString(context, "id");
        CustomHeadsManager.MutationResult result = CustomHeadsManager.moveCategory(rawId, delta);
        if (!result.ok()) {
            return sendMutationError(source, result, true);
        }
        String id = rawId.trim().toLowerCase(java.util.Locale.ROOT);
        int position = 0;
        List<HeadCategory> categories = CustomHeadsManager.categories();
        for (int i = 0; i < categories.size(); i++) {
            if (categories.get(i).id().equals(id)) {
                position = i + 1;
                break;
            }
        }
        return sendSuccess(source, result, "customheads.admin.categoryMoved", id, String.valueOf(position));
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        CustomHeadsManager.ReloadOutcome outcome = CustomHeadsManager.reload();
        if (!outcome.success()) {
            sendKey(source, "customheads.admin.reloadFailed", ChatFormatting.RED, outcome.error());
            SoundService.error(source.getPlayer());
            return 0;
        }
        sendKey(source, "customheads.admin.reloaded", ChatFormatting.GREEN,
                String.valueOf(outcome.heads()), String.valueOf(outcome.categories()));
        if (!outcome.warnings().isEmpty()) {
            sendKey(source, "warnings.inConsole", ChatFormatting.YELLOW, String.valueOf(outcome.warnings().size()));
        }
        SoundService.success(source.getPlayer());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------ Helper risultati

    private static int sendSuccess(CommandSourceStack source, CustomHeadsManager.MutationResult result,
            String successKey, Object... successArgs) {
        sendKey(source, successKey, ChatFormatting.GREEN, successArgs);
        if (!result.warnings().isEmpty()) {
            sendKey(source, "warnings.inConsole", ChatFormatting.YELLOW, String.valueOf(result.warnings().size()));
        }
        SoundService.success(source.getPlayer());
        return Command.SINGLE_SUCCESS;
    }

    private static int sendMutationError(CommandSourceStack source, CustomHeadsManager.MutationResult result,
            boolean category) {
        switch (result.status()) {
            case INVALID_ID -> sendKey(source, "customheads.err.invalidId", ChatFormatting.RED, result.detail());
            case INVALID_NAME -> sendKey(source, "customheads.err.invalidName", ChatFormatting.RED, result.detail());
            case ALREADY_EXISTS -> sendKey(source,
                    category ? "customheads.err.categoryExists" : "customheads.err.headExists",
                    ChatFormatting.RED, result.detail());
            case NOT_FOUND -> sendNotFound(source, result.detail(), category);
            case CATEGORY_NOT_FOUND -> sendKey(source, "customheads.err.categoryNotFound", ChatFormatting.RED,
                    result.detail(), listOrNone(CustomHeadsManager.categoryIds()));
            case CATEGORY_NOT_EMPTY -> sendKey(source, "customheads.err.categoryNotEmpty", ChatFormatting.RED,
                    result.detail());
            case LAST_CATEGORY -> sendKey(source, "customheads.err.lastCategory", ChatFormatting.RED);
            case CATEGORY_LIMIT -> sendKey(source, "customheads.err.categoryLimit", ChatFormatting.RED,
                    result.detail());
            case HEAD_LIMIT -> sendKey(source, "customheads.err.headLimit", ChatFormatting.RED, result.detail());
            case INVALID_TEXTURE -> sendKey(source, "customheads.err.invalidTexture", ChatFormatting.RED);
            case INVALID_ICON -> sendKey(source, "customheads.err.invalidIcon", ChatFormatting.RED, result.detail());
            case SAVE_FAILED -> sendKey(source, "customheads.err.saveFailed", ChatFormatting.RED, result.detail());
            default -> sendKey(source, "customheads.err.generic", ChatFormatting.RED);
        }
        SoundService.error(source.getPlayer());
        return 0;
    }

    private static void sendNotFound(CommandSourceStack source, String rawId, boolean category) {
        String available = category ? listOrNone(CustomHeadsManager.categoryIds())
                : listOrNone(CustomHeadsManager.headIds());
        sendKey(source, category ? "customheads.err.categoryNotFound" : "customheads.err.headNotFound",
                ChatFormatting.RED, rawId == null ? "" : rawId.trim(), available);
    }

    private static void sendField(CommandSourceStack source, String fieldKey, String value) {
        sendKey(source, "customheads.admin.infoEntry", ChatFormatting.GRAY,
                tr(source, "customheads.field." + fieldKey), value);
    }

    private static String listOrNone(List<String> values) {
        return values.isEmpty() ? "-" : String.join(", ", values);
    }

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static void sendKey(CommandSourceStack source, String key, ChatFormatting color, Object... args) {
        send(source, tr(source, key, args), color);
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)), false);
    }
}
