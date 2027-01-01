package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.KitsConfig;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.kit.Kit;
import com.serverwelcome.kit.KitManager;
import com.serverwelcome.kit.KitType;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.shop.ShopCategory;
import com.serverwelcome.shop.ShopMenu;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import com.serverwelcome.util.DurationParser;
import java.util.List;
import java.util.OptionalLong;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Comandi dei kit.
 *
 * <p>Comandi pubblici (nessun permesso) sotto {@code /kit} e {@code /serverkits} — nome distinto da
 * (alias storico mantenuto):</p>
 * <ul>
 *   <li>{@code /kit}, {@code /serverkits} o {@code /serverkits shop}: apre il negozio GUI sulla scheda Kit;</li>
 *   <li>{@code /serverkits list}: elenco kit con tipo/prezzo/stato;</li>
 *   <li>{@code /serverkits claim <kit>}: riscatta kit gratuiti o permanenti sbloccati;</li>
 *   <li>{@code /serverkits buy <kit>}: come il click nel negozio (riscatta o acquista).</li>
 * </ul>
 *
 * <p>Comandi admin (sotto {@code /utils kit ...}, alias {@code /serverutils} e
 * {@code /serverwelcome}, protetti da {@code canAdmin}): {@code create}, {@code replace},
 * {@code delete}, {@code displayname <id> <nome...>},
 * {@code description <id> <testo...>|clear}, {@code icon <id>|clear} (l'icona è l'oggetto
 * in mano a chi esegue), {@code firstjoin <id> on|off} (riscatto automatico al primo join),
 * {@code set <id> free|permanent <prezzo>|single <prezzo>},
 * {@code cooldown <id> <durata>} (secondi oppure s/m/h/d, es. {@code 30m}, {@code 1d}),
 * {@code list}, {@code give <player> <kit>}.</p>
 */
public final class KitCommands {
    private static final SuggestionProvider<CommandSourceStack> KIT_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(KitManager.ids(), builder);
    private static final SuggestionProvider<CommandSourceStack> DURATION_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(DurationParser.EXAMPLES, builder);

    private KitCommands() {}

    // ------------------------------------------------------------------
    // Comandi pubblici: /serverkits
    // ------------------------------------------------------------------

    public static void registerPublic(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Comando pubblico disponibile solo con il modulo kits attivo (gli admin lo gestiscono da /utils module).
        dispatcher.register(Commands.literal("serverkits")
                .requires(source -> ModuleManager.isEnabled(ModuleId.KITS))
                .executes(KitCommands::shop)
                .then(Commands.literal("shop").executes(KitCommands::shop))
                .then(Commands.literal("list").executes(KitCommands::list))
                .then(Commands.literal("claim")
                        .then(Commands.argument("kit", StringArgumentType.word())
                                .suggests(KIT_SUGGESTIONS)
                                .executes(KitCommands::claim)))
                .then(Commands.literal("buy")
                        .then(Commands.argument("kit", StringArgumentType.word())
                                .suggests(KIT_SUGGESTIONS)
                                .executes(KitCommands::buy))));

        // Alias corto /kit: apre il negozio direttamente sulla scheda Kit (stesso gate del modulo kits).
        dispatcher.register(Commands.literal("kit")
                .requires(source -> ModuleManager.isEnabled(ModuleId.KITS))
                .executes(KitCommands::shop));
    }

    private static int shop(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "kit.actions.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        ShopMenu.open(player, ShopCategory.KITS);
        ConfigManager.debug("Comando /kit o /serverkits shop di {}: negozio aperto sulla scheda Kit ({} kit)",
                player.getGameProfile().name(), KitManager.kits().size());
        return Command.SINGLE_SUCCESS;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<Kit> kits = KitManager.kits();
        if (kits.isEmpty()) {
            send(source, tr(source, "kit.list.empty"), ChatFormatting.GRAY);
            return Command.SINGLE_SUCCESS;
        }
        send(source, tr(source, "kit.list.header", String.valueOf(kits.size())), ChatFormatting.AQUA);
        ServerPlayer viewer = source.getPlayer();
        boolean economyActive = ModuleManager.isActive(ModuleId.ECONOMY);
        String economyOffNote = economyActive ? "" : " " + tr(source, "kit.list.note.economyOff");
        for (Kit kit : kits) {
            String count = String.valueOf(kit.items().size());
            String cooldown = cooldownLabel(source, viewer, kit);
            String line = switch (kit.type()) {
                case FREE -> tr(source, "kit.list.entry.free", kit.displayName(), kit.id(), count, cooldown);
                case PERMANENT -> {
                    boolean owned = viewer != null && KitManager.ownsPermanent(viewer, kit.id());
                    String status = tr(source, owned ? "kit.list.status.owned" : "kit.list.status.locked");
                    yield tr(source, "kit.list.entry.permanent", kit.displayName(), kit.id(),
                            EconomyManager.format(kit.price()), status, count, cooldown) + economyOffNote;
                }
                case SINGLE -> tr(source, "kit.list.entry.single", kit.displayName(), kit.id(),
                        EconomyManager.format(kit.price()), count, cooldown) + economyOffNote;
            };
            send(source, line, ChatFormatting.GREEN);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int claim(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "kit.actions.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        return KitManager.claimKit(player, StringArgumentType.getString(context, "kit"))
                ? Command.SINGLE_SUCCESS
                : 0;
    }

    private static int buy(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            send(source, tr(source, "kit.actions.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        return KitManager.useKit(player, StringArgumentType.getString(context, "kit"))
                ? Command.SINGLE_SUCCESS
                : 0;
    }

    // ------------------------------------------------------------------
    // Comandi admin: /utils kit ... (alias /serverutils, /serverwelcome)
    // ------------------------------------------------------------------

    public static LiteralArgumentBuilder<CommandSourceStack> adminNode() {
        return Commands.literal("kit")
                .then(Commands.literal("create")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .executes(context -> create(context, null))
                                .then(Commands.argument("displayName", StringArgumentType.greedyString())
                                        .executes(context -> create(context,
                                                StringArgumentType.getString(context, "displayName"))))))
                .then(Commands.literal("replace")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(KIT_SUGGESTIONS)
                                .executes(KitCommands::replace)))
                .then(Commands.literal("delete")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(KIT_SUGGESTIONS)
                                .executes(KitCommands::delete)))
                .then(Commands.literal("displayname")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(KIT_SUGGESTIONS)
                                .then(Commands.argument("displayName", StringArgumentType.greedyString())
                                        .executes(KitCommands::setDisplayName))))
                .then(Commands.literal("description")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(KIT_SUGGESTIONS)
                                .then(Commands.literal("clear").executes(KitCommands::clearDescription))
                                .then(Commands.argument("description", StringArgumentType.greedyString())
                                        .executes(KitCommands::setDescription))))
                .then(Commands.literal("icon")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(KIT_SUGGESTIONS)
                                .executes(KitCommands::setIcon)
                                .then(Commands.literal("clear").executes(KitCommands::clearIcon))))
                .then(Commands.literal("firstjoin")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(KIT_SUGGESTIONS)
                                .then(Commands.literal("on")
                                        .executes(context -> setFirstJoin(context, true)))
                                .then(Commands.literal("off")
                                        .executes(context -> setFirstJoin(context, false)))))
                .then(Commands.literal("set")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(KIT_SUGGESTIONS)
                                .then(Commands.literal("free")
                                        .executes(context -> setType(context, KitType.FREE, 0.0)))
                                .then(Commands.literal("permanent")
                                        .then(Commands.argument("price", DoubleArgumentType.doubleArg(0.01, 1000000.0))
                                                .executes(context -> setType(context, KitType.PERMANENT,
                                                        DoubleArgumentType.getDouble(context, "price")))))
                                .then(Commands.literal("single")
                                        .then(Commands.argument("price", DoubleArgumentType.doubleArg(0.01, 1000000.0))
                                                .executes(context -> setType(context, KitType.SINGLE,
                                                        DoubleArgumentType.getDouble(context, "price")))))))
                .then(Commands.literal("cooldown")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(KIT_SUGGESTIONS)
                                .then(Commands.argument("durata", StringArgumentType.string())
                                        .suggests(DURATION_SUGGESTIONS)
                                        .executes(KitCommands::setCooldown))))
                .then(Commands.literal("list").executes(KitCommands::adminList))
                .then(Commands.literal("give")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(KIT_SUGGESTIONS)
                                        .executes(KitCommands::give))));
    }

    private static int create(CommandContext<CommandSourceStack> context, String displayName) {
        CommandSourceStack source = context.getSource();
        ServerPlayer admin = source.getPlayer();
        if (admin == null) {
            send(source, tr(source, "kit.err.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        String id = StringArgumentType.getString(context, "id");
        KitManager.AdminResult result = KitManager.create(id, displayName, KitManager.collectInventory(admin));
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        Kit kit = result.kit();
        send(source, tr(source, "kit.admin.created", kit.displayName(), String.valueOf(kit.items().size()), kit.id()),
                ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit create di {}: kit '{}' creato con {} oggetti",
                source.getTextName(), kit.id(), kit.items().size());
        return Command.SINGLE_SUCCESS;
    }

    private static int replace(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer admin = source.getPlayer();
        if (admin == null) {
            send(source, tr(source, "kit.err.playerOnly"), ChatFormatting.RED);
            return 0;
        }
        String id = StringArgumentType.getString(context, "id");
        KitManager.AdminResult result = KitManager.replaceItems(id, KitManager.collectInventory(admin));
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        Kit kit = result.kit();
        send(source, tr(source, "kit.admin.replaced", kit.displayName(), String.valueOf(kit.items().size())),
                ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit replace di {}: kit '{}' aggiornato con {} oggetti",
                source.getTextName(), kit.id(), kit.items().size());
        return Command.SINGLE_SUCCESS;
    }

    private static int delete(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        KitManager.AdminResult result = KitManager.delete(id);
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        send(source, tr(source, "kit.admin.deleted", result.kit().id()), ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit delete di {}: kit '{}' eliminato", source.getTextName(), result.kit().id());
        return Command.SINGLE_SUCCESS;
    }

    private static int setDisplayName(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        String name = StringArgumentType.getString(context, "displayName").trim();
        if (name.isEmpty() || name.length() > 64) {
            send(source, tr(source, "kit.err.invalidName"), ChatFormatting.RED);
            return 0;
        }
        KitManager.AdminResult result = KitManager.setDisplayName(id, name);
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        send(source, tr(source, "kit.admin.renamed", result.kit().id(), result.kit().displayName()), ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit displayname di {}: kit '{}' -> '{}'",
                source.getTextName(), result.kit().id(), result.kit().displayName());
        return Command.SINGLE_SUCCESS;
    }

    private static int setDescription(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        String description = StringArgumentType.getString(context, "description").trim();
        if (description.isEmpty() || description.length() > KitsConfig.MAX_DESCRIPTION_LENGTH) {
            send(source, tr(source, "kit.err.invalidDescription",
                    String.valueOf(KitsConfig.MAX_DESCRIPTION_LENGTH)), ChatFormatting.RED);
            return 0;
        }
        KitManager.AdminResult result = KitManager.setDescription(id, description);
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        Kit kit = result.kit();
        send(source, tr(source, "kit.admin.description.set", kit.id(), kit.description()), ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit description di {}: kit '{}' descrizione impostata ({} caratteri)",
                source.getTextName(), kit.id(), kit.description().length());
        return Command.SINGLE_SUCCESS;
    }

    private static int clearDescription(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        KitManager.AdminResult result = KitManager.clearDescription(id);
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        send(source, tr(source, "kit.admin.description.cleared", result.kit().id()), ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit description clear di {}: descrizione del kit '{}' rimossa",
                source.getTextName(), result.kit().id());
        return Command.SINGLE_SUCCESS;
    }

    private static int setIcon(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer admin = source.getPlayer();
        if (admin == null) {
            send(source, tr(source, "kit.err.iconPlayerOnly"), ChatFormatting.RED);
            return 0;
        }
        String id = StringArgumentType.getString(context, "id");
        KitManager.AdminResult result = KitManager.setIcon(id, admin.getMainHandItem());
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        Kit kit = result.kit();
        String iconName = kit.icon().getHoverName().getString();
        send(source, tr(source, "kit.admin.icon.set", kit.id(), iconName), ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit icon di {}: kit '{}' icona impostata ({})",
                source.getTextName(), kit.id(), iconName);
        return Command.SINGLE_SUCCESS;
    }

    private static int clearIcon(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        KitManager.AdminResult result = KitManager.clearIcon(id);
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        send(source, tr(source, "kit.admin.icon.cleared", result.kit().id()), ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit icon clear di {}: icona personalizzata del kit '{}' rimossa",
                source.getTextName(), result.kit().id());
        return Command.SINGLE_SUCCESS;
    }

    private static int setFirstJoin(CommandContext<CommandSourceStack> context, boolean enabled) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        KitManager.AdminResult result = KitManager.setFirstJoin(id, enabled);
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        Kit kit = result.kit();
        send(source, tr(source, enabled ? "kit.admin.firstjoin.on" : "kit.admin.firstjoin.off", kit.id()),
                ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit firstjoin di {}: kit '{}' riscatto automatico al primo join {}",
                source.getTextName(), kit.id(), enabled ? "attivato" : "disattivato");
        return Command.SINGLE_SUCCESS;
    }

    private static int setType(CommandContext<CommandSourceStack> context, KitType type, double price) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        KitManager.AdminResult result = KitManager.setTypePrice(id, type, price);
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        Kit kit = result.kit();
        String message = switch (type) {
            case FREE -> tr(source, "kit.admin.set.free", kit.id());
            case PERMANENT -> tr(source, "kit.admin.set.permanent", kit.id(), EconomyManager.format(kit.price()));
            case SINGLE -> tr(source, "kit.admin.set.single", kit.id(), EconomyManager.format(kit.price()));
        };
        send(source, message, ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit set di {}: kit '{}' tipo={} prezzo={}",
                source.getTextName(), kit.id(), kit.type().id(), EconomyManager.format(kit.price()));
        return Command.SINGLE_SUCCESS;
    }

    private static int setCooldown(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        String rawDuration = StringArgumentType.getString(context, "durata");
        OptionalLong parsed = DurationParser.parse(rawDuration);
        if (parsed.isEmpty() || parsed.getAsLong() > KitsConfig.MAX_COOLDOWN_SECONDS) {
            send(source, tr(source, "kit.err.invalidCooldown",
                    String.valueOf(KitsConfig.MAX_COOLDOWN_SECONDS)), ChatFormatting.RED);
            ConfigManager.debug("Comando kit cooldown di {}: durata non valida '{}'",
                    source.getTextName(), rawDuration);
            return 0;
        }
        int seconds = (int) parsed.getAsLong();
        KitManager.AdminResult result = KitManager.setCooldown(id, seconds);
        if (result.status() != KitManager.AdminStatus.OK) {
            return adminError(source, result.status(), id);
        }
        Kit kit = result.kit();
        send(source, tr(source, "kit.admin.cooldown.set", kit.id(), String.valueOf(kit.cooldownSeconds())),
                ChatFormatting.GREEN);
        ConfigManager.debug("Comando kit cooldown di {}: kit '{}' cooldown={}s",
                source.getTextName(), kit.id(), kit.cooldownSeconds());
        return Command.SINGLE_SUCCESS;
    }

    private static int adminList(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<Kit> kits = KitManager.kits();
        if (kits.isEmpty()) {
            send(source, tr(source, "kit.list.empty"), ChatFormatting.GRAY);
            return Command.SINGLE_SUCCESS;
        }
        send(source, tr(source, "kit.admin.list.header", String.valueOf(kits.size())), ChatFormatting.AQUA);
        for (Kit kit : kits) {
            String typeLabel = tr(source, "kit.type." + kit.type().id());
            String count = String.valueOf(kit.items().size());
            String cooldown = cooldownLabel(source, null, kit);
            String line = kit.isFree()
                    ? tr(source, "kit.admin.list.entry.free", kit.displayName(), kit.id(), typeLabel, count, cooldown)
                    : tr(source, "kit.admin.list.entry", kit.displayName(), kit.id(), typeLabel,
                            EconomyManager.format(kit.price()), count, cooldown);
            if (kit.claimsOnFirstJoin()) {
                line += " " + tr(source, "kit.admin.list.firstjoinTag");
            }
            send(source, line, ChatFormatting.GRAY);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int give(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String id = StringArgumentType.getString(context, "id");
        Kit kit = KitManager.find(id).orElse(null);
        if (kit == null) {
            send(source, tr(source, "kit.err.notFound", id), ChatFormatting.RED);
            return 0;
        }
        KitManager.giveKitItems(target, kit);
        String targetName = target.getGameProfile().name();
        send(source, tr(source, "kit.admin.give.source", kit.displayName(), targetName), ChatFormatting.GREEN);
        String targetText = Messages.tr(Lang.forPlayer(target), "kit.admin.give.target", kit.displayName());
        target.sendSystemMessage(Component.literal(targetText).withStyle(ChatFormatting.GREEN));
        ServerWelcomeMod.LOGGER.info("Comando kit give di {}: kit '{}' consegnato a {}",
                source.getTextName(), kit.id(), targetName);
        return Command.SINGLE_SUCCESS;
    }

    private static int adminError(CommandSourceStack source, KitManager.AdminStatus status, String id) {
        String key = switch (status) {
            case INVALID_ID -> "kit.err.invalidId";
            case ALREADY_EXISTS -> "kit.err.alreadyExists";
            case NOT_FOUND -> "kit.err.notFound";
            case EMPTY_INVENTORY -> "kit.err.emptyInventory";
            case INVALID_PRICE -> "kit.err.invalidPrice";
            case INVALID_NAME -> "kit.err.invalidName";
            case INVALID_DESCRIPTION -> "kit.err.invalidDescription";
            case INVALID_COOLDOWN -> "kit.err.invalidCooldown";
            case EMPTY_HAND -> "kit.err.emptyHand";
            case SAVE_FAILED -> "kit.err.save";
            case OK -> null;
        };
        if (key == null) {
            return Command.SINGLE_SUCCESS;
        }
        boolean needsId = status == KitManager.AdminStatus.ALREADY_EXISTS
                || status == KitManager.AdminStatus.NOT_FOUND;
        String message = needsId ? tr(source, key, id)
                : status == KitManager.AdminStatus.INVALID_COOLDOWN
                        ? tr(source, key, String.valueOf(KitsConfig.MAX_COOLDOWN_SECONDS))
                        : status == KitManager.AdminStatus.INVALID_DESCRIPTION
                                ? tr(source, key, String.valueOf(KitsConfig.MAX_DESCRIPTION_LENGTH))
                                : tr(source, key);
        send(source, message, ChatFormatting.RED);
        ConfigManager.debug("Comando kit di {}: errore {} (id={})", source.getTextName(), status, id);
        return 0;
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    /**
     * Etichetta cooldown per liste: "nessuno" se il kit non ha cooldown, altrimenti
     * "Xs" con l'eventuale tempo rimanente del viewer tra parentesi.
     */
    private static String cooldownLabel(CommandSourceStack source, ServerPlayer viewer, Kit kit) {
        if (!kit.hasCooldown()) {
            return tr(source, "kit.cooldown.none");
        }
        String label = tr(source, "kit.cooldown.short", String.valueOf(kit.cooldownSeconds()));
        if (viewer != null) {
            long remaining = KitManager.cooldownRemainingSeconds(viewer, kit);
            if (remaining > 0) {
                label += " (" + tr(source, "kit.cooldown.remaining", String.valueOf(remaining)) + ")";
            }
        }
        return label;
    }

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)), false);
    }
}
