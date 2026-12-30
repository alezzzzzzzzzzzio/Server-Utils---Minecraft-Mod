package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.clearlag.ClearLagConfig;
import com.serverwelcome.clearlag.ClearLagManager;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.prefix.TextParser;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import com.serverwelcome.util.DurationParser;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/**
 * Comandi admin del modulo ClearLag ({@code /utils clearlag ...}).
 *
 * <ul>
 *   <li>{@code status} (alias {@code list}, o nessun argomento): stato completo del modulo
 *       (pulizia automatica, intervallo, prossima pulizia, avviso, messaggio di pulizia,
 *       eta' minima, esclusioni, mondi, ultima pulizia);</li>
 *   <li>{@code now} (alias {@code clear}): esegue subito una pulizia e riporta i conteggi;</li>
 *   <li>{@code on|off}: attiva/disattiva la pulizia automatica ({@code enabled} nel file);</li>
 *   <li>{@code interval <durata>}: intervallo tra due pulizie (5..604800 s; accetta
 *       {@code 30s}, {@code 5m}, {@code 2h}, {@code 1d});</li>
 *   <li>{@code warning [on|off|delay <durata>|text <testo...>]}: avviso prima della pulizia
 *       (anticipo 1..3600 s, testo con {@code {seconds}}, {@code {server}}, colori {@code &}/{@code §});
 *       senza argomenti mostra le impostazioni dell'avviso;</li>
 *   <li>{@code message [on|off|text <testo...>]}: messaggio inviato a fine pulizia
 *       (testo con {@code {count}}, {@code {server}}, colori {@code &}/{@code §});</li>
 *   <li>{@code minage <durata>}: eta' minima dei drop da rimuovere (0 = tutti, max 86400 s);</li>
 *   <li>{@code exclude list|add <pattern>|remove <pattern>}: oggetti esclusi dalla pulizia
 *       (ID, {@code #tag} o wildcard {@code *});</li>
 *   <li>{@code worlds all|add <dimensione>|remove <dimensione>}: mondi in cui pulire
 *       ({@code *} = tutti i mondi).</li>
 * </ul>
 *
 * <p>Il nodo e' registrato sotto {@code /utils} (alias {@code /serverutils},
 * {@code /serverwelcome}) con {@code adminGate(ModuleId.CLEARLAG)}: richiede permesso
 * admin e modulo attivo (la pulizia automatica spenta non blocca i comandi).</p>
 */
public final class ClearLagCommands {
    private static final List<String> EXCLUDE_ADD_CANDIDATES = List.of(
            "minecraft:diamond", "minecraft:emerald", "minecraft:netherite_ingot", "minecraft:elytra",
            "minecraft:enchanted_book", "minecraft:shulker_box", "minecraft:totem_of_undying",
            "#minecraft:swords", "#minecraft:axes", "#minecraft:pickaxes", "#minecraft:shovels",
            "*_sword", "minecraft:*_ore");
    private static final List<String> WARNING_DELAY_SUGGESTIONS = List.of("5s", "10s", "30s", "1m", "5m");
    private static final List<String> MINAGE_SUGGESTIONS = List.of("0", "5s", "30s", "1m", "5m");

    private static final SuggestionProvider<CommandSourceStack> WORLD_SUGGESTIONS = (context, builder) -> {
        List<String> ids = new ArrayList<>();
        MinecraftServer server = context.getSource().getServer();
        if (server != null) {
            for (ResourceKey<Level> key : server.levelKeys()) {
                ids.add(key.identifier().toString());
            }
        }
        return SharedSuggestionProvider.suggest(ids, builder);
    };

    private static final SuggestionProvider<CommandSourceStack> DURATION_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(DurationParser.EXAMPLES, builder);

    private static final SuggestionProvider<CommandSourceStack> WARNING_DELAY =
            (context, builder) -> SharedSuggestionProvider.suggest(WARNING_DELAY_SUGGESTIONS, builder);

    private static final SuggestionProvider<CommandSourceStack> MINAGE =
            (context, builder) -> SharedSuggestionProvider.suggest(MINAGE_SUGGESTIONS, builder);

    private static final SuggestionProvider<CommandSourceStack> EXCLUDE_ADD_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(EXCLUDE_ADD_CANDIDATES, builder);

    private static final SuggestionProvider<CommandSourceStack> EXCLUDE_REMOVE_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(
                    ClearLagManager.data().excludedItems(), builder);

    private ClearLagCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> adminNode() {
        return Commands.literal("clearlag")
                .executes(ClearLagCommands::status)
                .then(Commands.literal("status")
                        .executes(ClearLagCommands::status))
                .then(Commands.literal("list")
                        .executes(ClearLagCommands::status))
                .then(Commands.literal("now")
                        .executes(ClearLagCommands::now))
                .then(Commands.literal("clear")
                        .executes(ClearLagCommands::now))
                .then(Commands.literal("on")
                        .executes(context -> toggleAuto(context, true)))
                .then(Commands.literal("off")
                        .executes(context -> toggleAuto(context, false)))
                .then(Commands.literal("interval")
                        .then(Commands.argument("durata", StringArgumentType.string())
                                .suggests(DURATION_SUGGESTIONS)
                                .executes(ClearLagCommands::interval)))
                .then(Commands.literal("warning")
                        .executes(ClearLagCommands::warningShow)
                        .then(Commands.literal("on")
                                .executes(context -> toggleWarning(context, true)))
                        .then(Commands.literal("off")
                                .executes(context -> toggleWarning(context, false)))
                        .then(Commands.literal("delay")
                                .then(Commands.argument("durata", StringArgumentType.string())
                                        .suggests(WARNING_DELAY)
                                        .executes(ClearLagCommands::warningDelay)))
                        .then(Commands.literal("text")
                                .then(Commands.argument("testo", StringArgumentType.greedyString())
                                        .executes(ClearLagCommands::warningText))))
                .then(Commands.literal("message")
                        .executes(ClearLagCommands::messageShow)
                        .then(Commands.literal("on")
                                .executes(context -> toggleMessage(context, true)))
                        .then(Commands.literal("off")
                                .executes(context -> toggleMessage(context, false)))
                        .then(Commands.literal("text")
                                .then(Commands.argument("testo", StringArgumentType.greedyString())
                                        .executes(ClearLagCommands::messageText))))
                .then(Commands.literal("minage")
                        .then(Commands.argument("durata", StringArgumentType.string())
                                .suggests(MINAGE)
                                .executes(ClearLagCommands::minAge)))
                .then(Commands.literal("exclude")
                        .then(Commands.literal("list")
                                .executes(ClearLagCommands::excludeList))
                        .then(Commands.literal("add")
                                .then(Commands.argument("oggetto", StringArgumentType.greedyString())
                                        .suggests(EXCLUDE_ADD_SUGGESTIONS)
                                        .executes(ClearLagCommands::excludeAdd)))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("oggetto", StringArgumentType.greedyString())
                                        .suggests(EXCLUDE_REMOVE_SUGGESTIONS)
                                        .executes(ClearLagCommands::excludeRemove))))
                .then(Commands.literal("worlds")
                        .then(Commands.literal("all")
                                .executes(ClearLagCommands::worldsAll))
                        .then(Commands.literal("add")
                                .then(Commands.argument("dimensione", IdentifierArgument.id())
                                        .suggests(WORLD_SUGGESTIONS)
                                        .executes(ClearLagCommands::worldsAdd)))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("dimensione", IdentifierArgument.id())
                                        .suggests(WORLD_SUGGESTIONS)
                                        .executes(ClearLagCommands::worldsRemove))));
    }

    // ------------------------------------------------------------------
    // /utils clearlag status | list
    // ------------------------------------------------------------------

    private static int status(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ClearLagConfig.Data data = ClearLagManager.data();
        String moduleState = tr(source, ModuleManager.isEnabled(ModuleId.CLEARLAG)
                ? "module.state.on" : "module.state.off");
        String autoState = tr(source, data.enabled() ? "clearlag.state.on" : "clearlag.state.off");
        send(source, tr(source, "clearlag.status.header", moduleState, autoState,
                String.valueOf(data.intervalSeconds()), String.valueOf(ClearLagManager.secondsUntilCleanup()),
                worldsText(source, data.worlds())), ChatFormatting.AQUA);
        send(source, warningLine(source, data), ChatFormatting.GRAY);
        send(source, messageLine(source, data), ChatFormatting.GRAY);
        send(source, tr(source, "clearlag.status.minage", String.valueOf(data.minAgeSeconds())),
                ChatFormatting.GRAY);
        send(source, tr(source, "clearlag.status.excluded", String.valueOf(data.excludedItems().size()),
                data.excludedItems().isEmpty()
                        ? tr(source, "common.none")
                        : String.join(", ", data.excludedItems())), ChatFormatting.GRAY);
        send(source, tr(source, "clearlag.status.last", lastCleanupText(source)), ChatFormatting.GRAY);
        ConfigManager.debug("Comando clearlag status di {}: enabled={}, intervallo={}s, prossima pulizia tra {}s, esclusioni={}, mondi={}",
                source.getTextName(), data.enabled(), data.intervalSeconds(), ClearLagManager.secondsUntilCleanup(),
                data.excludedItems().size(), ClearLagManager.worldsDisplay());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils clearlag now | clear
    // ------------------------------------------------------------------

    private static int now(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!ModuleManager.isEnabled(ModuleId.CLEARLAG)) {
            send(source, tr(source, "common.moduleDisabled"), ChatFormatting.RED);
            SoundService.error(source.getPlayer());
            return 0;
        }
        ClearLagManager.CleanupResult result = ClearLagManager.cleanupNow(source.getServer());
        ClearLagConfig.Data data = ClearLagManager.data();
        String messagePart = data.cleanupMessageEnabled()
                ? tr(source, "clearlag.now.messageOn", String.valueOf(result.notifiedPlayers()))
                : tr(source, "clearlag.now.messageOff");
        send(source, tr(source, "clearlag.now.ok",
                String.valueOf(result.removed()), String.valueOf(result.excluded()),
                String.valueOf(result.tooRecent()), String.valueOf(result.worlds()), messagePart,
                String.valueOf(ClearLagManager.secondsUntilCleanup())), ChatFormatting.GREEN);
        SoundService.success(source.getPlayer());
        ConfigManager.debug("Comando clearlag now di {}: rimossi {} drop (esclusi {}, troppo recenti {}, mondi {})",
                source.getTextName(), result.removed(), result.excluded(), result.tooRecent(), result.worlds());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils clearlag on | off
    // ------------------------------------------------------------------

    private static int toggleAuto(CommandContext<CommandSourceStack> context, boolean enable) {
        CommandSourceStack source = context.getSource();
        ClearLagManager.Result result = ClearLagManager.setEnabled(enable);
        if (result.status() == ClearLagManager.AdminStatus.ALREADY) {
            send(source, tr(source, enable ? "clearlag.alreadyOn" : "clearlag.alreadyOff"), ChatFormatting.GRAY);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        if (enable) {
            send(source, tr(source, "clearlag.on.ok",
                    String.valueOf(ClearLagManager.data().intervalSeconds())), ChatFormatting.GREEN);
            SoundService.set(source.getPlayer());
        } else {
            send(source, tr(source, "clearlag.off.ok"), ChatFormatting.GREEN);
            SoundService.delete(source.getPlayer());
        }
        ConfigManager.debug("Comando clearlag {} di {}", enable ? "on" : "off", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils clearlag interval <durata>
    // ------------------------------------------------------------------

    private static int interval(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawDuration = StringArgumentType.getString(context, "durata");
        OptionalLong parsed = DurationParser.parse(rawDuration);
        if (parsed.isEmpty() || parsed.getAsLong() < ClearLagConfig.MIN_INTERVAL_SECONDS
                || parsed.getAsLong() > ClearLagConfig.MAX_INTERVAL_SECONDS) {
            send(source, tr(source, "clearlag.err.interval",
                    String.valueOf(ClearLagConfig.MIN_INTERVAL_SECONDS),
                    String.valueOf(ClearLagConfig.MAX_INTERVAL_SECONDS)), ChatFormatting.RED);
            SoundService.error(source.getPlayer());
            ConfigManager.debug("Comando clearlag interval di {}: durata non valida '{}'",
                    source.getTextName(), rawDuration);
            return 0;
        }
        int seconds = (int) parsed.getAsLong();
        ClearLagManager.Result result = ClearLagManager.setInterval(seconds);
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "clearlag.interval.ok", String.valueOf(seconds)), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando clearlag interval di {}: intervallo {}s (input '{}')",
                source.getTextName(), seconds, rawDuration);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils clearlag warning [on|off|delay <durata>|text <testo...>]
    // ------------------------------------------------------------------

    private static int warningShow(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        send(source, warningLine(source, ClearLagManager.data()), ChatFormatting.AQUA);
        ConfigManager.debug("Comando clearlag warning di {}", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int toggleWarning(CommandContext<CommandSourceStack> context, boolean enable) {
        CommandSourceStack source = context.getSource();
        ClearLagManager.Result result = ClearLagManager.setWarningEnabled(enable);
        if (result.status() == ClearLagManager.AdminStatus.ALREADY) {
            send(source, tr(source, enable ? "clearlag.warning.alreadyOn" : "clearlag.warning.alreadyOff"),
                    ChatFormatting.GRAY);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        if (enable) {
            send(source, tr(source, "clearlag.warning.on.ok",
                    String.valueOf(ClearLagManager.data().warningSeconds())), ChatFormatting.GREEN);
            SoundService.set(source.getPlayer());
        } else {
            send(source, tr(source, "clearlag.warning.off.ok"), ChatFormatting.GREEN);
            SoundService.delete(source.getPlayer());
        }
        ConfigManager.debug("Comando clearlag warning {} di {}", enable ? "on" : "off", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int warningDelay(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawDuration = StringArgumentType.getString(context, "durata");
        OptionalLong parsed = DurationParser.parse(rawDuration);
        if (parsed.isEmpty() || parsed.getAsLong() < ClearLagConfig.MIN_WARNING_SECONDS
                || parsed.getAsLong() > ClearLagConfig.MAX_WARNING_SECONDS) {
            send(source, tr(source, "clearlag.err.warning",
                    String.valueOf(ClearLagConfig.MIN_WARNING_SECONDS),
                    String.valueOf(ClearLagConfig.MAX_WARNING_SECONDS)), ChatFormatting.RED);
            SoundService.error(source.getPlayer());
            ConfigManager.debug("Comando clearlag warning delay di {}: durata non valida '{}'",
                    source.getTextName(), rawDuration);
            return 0;
        }
        int seconds = (int) parsed.getAsLong();
        ClearLagManager.Result result = ClearLagManager.setWarningSeconds(seconds);
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "clearlag.warning.delay.ok", String.valueOf(seconds)), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando clearlag warning delay di {}: anticipo {}s (input '{}')",
                source.getTextName(), seconds, rawDuration);
        return Command.SINGLE_SUCCESS;
    }

    private static int warningText(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String text = StringArgumentType.getString(context, "testo");
        ClearLagManager.Result result = ClearLagManager.setWarningText(text);
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, text.trim().length());
        }
        send(source, tr(source, "clearlag.warning.text.ok"), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando clearlag warning text di {}: aggiornato testo avviso", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils clearlag message [on|off|text <testo...>]
    // ------------------------------------------------------------------

    private static int messageShow(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        send(source, messageLine(source, ClearLagManager.data()), ChatFormatting.AQUA);
        ConfigManager.debug("Comando clearlag message di {}", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int toggleMessage(CommandContext<CommandSourceStack> context, boolean enable) {
        CommandSourceStack source = context.getSource();
        ClearLagManager.Result result = ClearLagManager.setCleanupMessageEnabled(enable);
        if (result.status() == ClearLagManager.AdminStatus.ALREADY) {
            send(source, tr(source, enable ? "clearlag.message.alreadyOn" : "clearlag.message.alreadyOff"),
                    ChatFormatting.GRAY);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        if (enable) {
            send(source, tr(source, "clearlag.message.on.ok"), ChatFormatting.GREEN);
            SoundService.set(source.getPlayer());
        } else {
            send(source, tr(source, "clearlag.message.off.ok"), ChatFormatting.GREEN);
            SoundService.delete(source.getPlayer());
        }
        ConfigManager.debug("Comando clearlag message {} di {}", enable ? "on" : "off", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int messageText(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String text = StringArgumentType.getString(context, "testo");
        ClearLagManager.Result result = ClearLagManager.setCleanupMessageText(text);
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, text.trim().length());
        }
        send(source, tr(source, "clearlag.message.text.ok"), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando clearlag message text di {}: aggiornato testo messaggio di pulizia",
                source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils clearlag minage <durata>
    // ------------------------------------------------------------------

    private static int minAge(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String rawDuration = StringArgumentType.getString(context, "durata");
        OptionalLong parsed = DurationParser.parse(rawDuration);
        if (parsed.isEmpty() || parsed.getAsLong() < ClearLagConfig.MIN_AGE_SECONDS
                || parsed.getAsLong() > ClearLagConfig.MAX_AGE_SECONDS) {
            send(source, tr(source, "clearlag.err.minage",
                    String.valueOf(ClearLagConfig.MIN_AGE_SECONDS),
                    String.valueOf(ClearLagConfig.MAX_AGE_SECONDS)), ChatFormatting.RED);
            SoundService.error(source.getPlayer());
            ConfigManager.debug("Comando clearlag minage di {}: durata non valida '{}'",
                    source.getTextName(), rawDuration);
            return 0;
        }
        int seconds = (int) parsed.getAsLong();
        ClearLagManager.Result result = ClearLagManager.setMinAge(seconds);
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "clearlag.minage.ok", String.valueOf(seconds)), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando clearlag minage di {}: eta' minima {}s (input '{}')",
                source.getTextName(), seconds, rawDuration);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils clearlag exclude list|add|remove
    // ------------------------------------------------------------------

    private static int excludeList(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<String> excluded = ClearLagManager.data().excludedItems();
        send(source, tr(source, "clearlag.exclude.list.header", String.valueOf(excluded.size())),
                ChatFormatting.AQUA);
        if (excluded.isEmpty()) {
            send(source, tr(source, "clearlag.exclude.list.empty"), ChatFormatting.GRAY);
        } else {
            for (String pattern : excluded) {
                send(source, tr(source, "clearlag.exclude.list.entry", pattern), ChatFormatting.GRAY);
            }
        }
        ConfigManager.debug("Comando clearlag exclude list di {}: {} esclusioni",
                source.getTextName(), excluded.size());
        return Command.SINGLE_SUCCESS;
    }

    private static int excludeAdd(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String raw = StringArgumentType.getString(context, "oggetto");
        ClearLagManager.Result result = ClearLagManager.addExcluded(raw);
        if (result.status() == ClearLagManager.AdminStatus.ALREADY) {
            send(source, tr(source, "clearlag.exclude.add.already", result.value()), ChatFormatting.GRAY);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, raw.trim().length());
        }
        send(source, tr(source, "clearlag.exclude.add.ok", result.value(),
                String.valueOf(ClearLagManager.data().excludedItems().size())), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando clearlag exclude add di {}: aggiunto '{}'",
                source.getTextName(), result.value());
        return Command.SINGLE_SUCCESS;
    }

    private static int excludeRemove(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String raw = StringArgumentType.getString(context, "oggetto");
        ClearLagManager.Result result = ClearLagManager.removeExcluded(raw);
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, raw.trim().length());
        }
        send(source, tr(source, "clearlag.exclude.remove.ok", result.value(),
                String.valueOf(ClearLagManager.data().excludedItems().size())), ChatFormatting.GREEN);
        SoundService.delete(source.getPlayer());
        ConfigManager.debug("Comando clearlag exclude remove di {}: rimosso '{}'",
                source.getTextName(), result.value());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils clearlag worlds all|add|remove
    // ------------------------------------------------------------------

    private static int worldsAll(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ClearLagManager.Result result = ClearLagManager.worldsAll();
        if (result.status() == ClearLagManager.AdminStatus.ALREADY) {
            send(source, tr(source, "clearlag.worlds.alreadyAll"), ChatFormatting.GRAY);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "clearlag.worlds.all.ok"), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando clearlag worlds all di {}", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int worldsAdd(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String world = IdentifierArgument.getId(context, "dimensione").toString();
        ClearLagManager.Result result = ClearLagManager.worldsAdd(world);
        String current = worldsText(source, ClearLagManager.data().worlds());
        if (result.status() == ClearLagManager.AdminStatus.ALREADY) {
            send(source, tr(source, "clearlag.worlds.add.already", result.value(), current), ChatFormatting.GRAY);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "clearlag.worlds.add.ok", result.value(), current), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando clearlag worlds add di {}: aggiunto mondo {}",
                source.getTextName(), result.value());
        return Command.SINGLE_SUCCESS;
    }

    private static int worldsRemove(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String world = IdentifierArgument.getId(context, "dimensione").toString();
        ClearLagManager.Result result = ClearLagManager.worldsRemove(world);
        String current = worldsText(source, ClearLagManager.data().worlds());
        if (result.status() == ClearLagManager.AdminStatus.ALL_WORLDS) {
            send(source, tr(source, "clearlag.worlds.remove.allWorlds"), ChatFormatting.YELLOW);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() == ClearLagManager.AdminStatus.WORLD_NOT_FOUND) {
            send(source, tr(source, "clearlag.worlds.remove.notFound", result.value(), current),
                    ChatFormatting.RED);
            SoundService.error(source.getPlayer());
            return 0;
        }
        if (result.status() != ClearLagManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "clearlag.worlds.remove.ok", result.value(), current), ChatFormatting.GREEN);
        SoundService.delete(source.getPlayer());
        ConfigManager.debug("Comando clearlag worlds remove di {}: rimosso mondo {}",
                source.getTextName(), result.value());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    private static String warningLine(CommandSourceStack source, ClearLagConfig.Data data) {
        return tr(source, "clearlag.status.warning",
                tr(source, data.warningEnabled() ? "clearlag.feature.on" : "clearlag.feature.off"),
                String.valueOf(data.warningSeconds()), TextParser.toLogText(data.warningText()));
    }

    private static String messageLine(CommandSourceStack source, ClearLagConfig.Data data) {
        return tr(source, "clearlag.status.message",
                tr(source, data.cleanupMessageEnabled() ? "clearlag.feature.on" : "clearlag.feature.off"),
                TextParser.toLogText(data.cleanupMessageText()));
    }

    private static String lastCleanupText(CommandSourceStack source) {
        if (!ClearLagManager.hasLastCleanup()) {
            return tr(source, "clearlag.last.none");
        }
        return tr(source, "clearlag.last.value",
                String.valueOf(ClearLagManager.lastRemoved()),
                String.valueOf(ClearLagManager.lastExcluded()),
                String.valueOf(ClearLagManager.lastTooRecent()));
    }

    private static int adminError(CommandSourceStack source, ClearLagManager.Result result, int textLength) {
        switch (result.status()) {
            case EMPTY_TEXT -> send(source, tr(source, "clearlag.err.emptyText"), ChatFormatting.RED);
            case INVALID_TEXT -> send(source, tr(source, "clearlag.err.multiline"), ChatFormatting.RED);
            case TOO_LONG -> send(source, tr(source, "clearlag.err.tooLong",
                    String.valueOf(ClearLagConfig.MAX_TEXT_LENGTH)), ChatFormatting.RED);
            case INVALID_INTERVAL -> send(source, tr(source, "clearlag.err.interval",
                    String.valueOf(ClearLagConfig.MIN_INTERVAL_SECONDS),
                    String.valueOf(ClearLagConfig.MAX_INTERVAL_SECONDS)), ChatFormatting.RED);
            case INVALID_WARNING_SECONDS -> send(source, tr(source, "clearlag.err.warning",
                    String.valueOf(ClearLagConfig.MIN_WARNING_SECONDS),
                    String.valueOf(ClearLagConfig.MAX_WARNING_SECONDS)), ChatFormatting.RED);
            case INVALID_MIN_AGE -> send(source, tr(source, "clearlag.err.minage",
                    String.valueOf(ClearLagConfig.MIN_AGE_SECONDS),
                    String.valueOf(ClearLagConfig.MAX_AGE_SECONDS)), ChatFormatting.RED);
            case INVALID_PATTERN -> send(source, tr(source, "clearlag.err.pattern",
                    nullToEmpty(result.value())), ChatFormatting.RED);
            case UNKNOWN_ITEM -> send(source, tr(source, "clearlag.err.unknownItem",
                    nullToEmpty(result.value())), ChatFormatting.RED);
            case MAX_EXCLUDED -> send(source, tr(source, "clearlag.err.maxExcluded",
                    String.valueOf(ClearLagConfig.MAX_EXCLUDED_ITEMS)), ChatFormatting.RED);
            case NOT_FOUND -> send(source, tr(source, "clearlag.exclude.remove.notFound",
                    nullToEmpty(result.value())), ChatFormatting.RED);
            case INVALID_WORLD -> send(source, tr(source, "clearlag.err.invalidWorld",
                    nullToEmpty(result.value())), ChatFormatting.RED);
            case SAVE_FAILED -> send(source, tr(source, "clearlag.err.save"), ChatFormatting.RED);
            default -> send(source, tr(source, "common.moduleDisabled"), ChatFormatting.RED);
        }
        SoundService.error(source.getPlayer());
        ConfigManager.debug("Comando clearlag di {}: errore {} (valore={}, testo={} caratteri)",
                source.getTextName(), result.status(), result.value(), textLength);
        return 0;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** Mondi per i messaggi: "tutti i mondi" se {@code *}, altrimenti elenco separato da virgole. */
    private static String worldsText(CommandSourceStack source, List<String> worlds) {
        if (worlds.contains(ClearLagConfig.ALL_WORLDS)) {
            return tr(source, "clearlag.list.worldsAll");
        }
        return String.join(", ", worlds);
    }

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)), false);
    }
}
