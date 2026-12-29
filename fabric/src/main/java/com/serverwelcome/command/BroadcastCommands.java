package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.broadcast.BroadcastManager;
import com.serverwelcome.broadcast.BroadcastsConfig;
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
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/**
 * Comandi admin del modulo Messaggi automatici ({@code /utils broadcast ...}).
 *
 * <p>Ogni broadcast (indice 1-based) ha testo, intervallo di attesa prima di esso e suono
 * di notifica propri:</p>
 * <ul>
 *   <li>{@code list}: stato, mondi e per ogni broadcast intervallo, suono e testo;</li>
 *   <li>{@code add <testo...>} / {@code set <indice> <testo...>} / {@code remove <indice>}:
 *       gestione dei broadcast (i nuovi nascono con intervallo 300 s e suono ding);</li>
 *   <li>{@code interval <indice> <durata>}: intervallo di attesa prima di quel broadcast
 *       (5..604800 secondi = 7 giorni; accetta anche {@code 30s}, {@code 5m}, {@code 2h}, {@code 1d});</li>
 *   <li>{@code worlds all | add <dimensione> | remove <dimensione>}: mondi destinatari
 *       globali ({@code *} = tutti i mondi);</li>
 *   <li>{@code send [indice]}: invia subito il prossimo broadcast (o quello indicato) ai
 *       player nei mondi selezionati;</li>
 *   <li>{@code sound <indice> [on|off|set <suono>|volume <v>|pitch <v>]}: suono di notifica
 *       di quel broadcast.</li>
 * </ul>
 *
 * <p>Il nodo è registrato sotto {@code /utils} (alias {@code /serverutils},
 * {@code /serverwelcome}) con {@code adminGate(ModuleId.BROADCAST)}: richiede permesso
 * admin e modulo attivo. Colori legacy {@code &}/{@code §}; {@code {server}} viene
 * sostituito con {@code welcome.serverName}.</p>
 */
public final class BroadcastCommands {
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

    private static final SuggestionProvider<CommandSourceStack> INDEX_SUGGESTIONS = (context, builder) -> {
        int count = BroadcastManager.broadcasts().size();
        List<String> indexes = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            indexes.add(String.valueOf(i));
        }
        return SharedSuggestionProvider.suggest(indexes, builder);
    };

    private static final SuggestionProvider<CommandSourceStack> DURATION_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(DurationParser.EXAMPLES, builder);

    private static final SuggestionProvider<CommandSourceStack> SOUND_SUGGESTIONS = (context, builder) -> {
        List<String> ids = new ArrayList<>();
        for (Identifier id : BuiltInRegistries.SOUND_EVENT.keySet()) {
            ids.add(id.toString());
        }
        return SharedSuggestionProvider.suggest(ids, builder);
    };

    private BroadcastCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> adminNode() {
        return Commands.literal("broadcast")
                .then(Commands.literal("list")
                        .executes(BroadcastCommands::list))
                .then(Commands.literal("add")
                        .then(Commands.argument("testo", StringArgumentType.greedyString())
                                .executes(BroadcastCommands::add)))
                .then(Commands.literal("set")
                        .then(Commands.argument("indice", IntegerArgumentType.integer(1, BroadcastsConfig.MAX_BROADCASTS))
                                .suggests(INDEX_SUGGESTIONS)
                                .then(Commands.argument("testo", StringArgumentType.greedyString())
                                        .executes(BroadcastCommands::set))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("indice", IntegerArgumentType.integer(1, BroadcastsConfig.MAX_BROADCASTS))
                                .suggests(INDEX_SUGGESTIONS)
                                .executes(BroadcastCommands::remove)))
                .then(Commands.literal("interval")
                        .then(Commands.argument("indice", IntegerArgumentType.integer(1, BroadcastsConfig.MAX_BROADCASTS))
                                .suggests(INDEX_SUGGESTIONS)
                                .then(Commands.argument("durata", StringArgumentType.string())
                                        .suggests(DURATION_SUGGESTIONS)
                                        .executes(BroadcastCommands::interval))))
                .then(Commands.literal("worlds")
                        .then(Commands.literal("all")
                                .executes(BroadcastCommands::worldsAll))
                        .then(Commands.literal("add")
                                .then(Commands.argument("dimensione", IdentifierArgument.id())
                                        .suggests(WORLD_SUGGESTIONS)
                                        .executes(BroadcastCommands::worldsAdd)))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("dimensione", IdentifierArgument.id())
                                        .suggests(WORLD_SUGGESTIONS)
                                        .executes(BroadcastCommands::worldsRemove))))
                .then(Commands.literal("send")
                        .executes(context -> send(context, -1))
                        .then(Commands.argument("indice", IntegerArgumentType.integer(1, BroadcastsConfig.MAX_BROADCASTS))
                                .suggests(INDEX_SUGGESTIONS)
                                .executes(context -> send(context, IntegerArgumentType.getInteger(context, "indice")))))
                .then(Commands.literal("sound")
                        .then(Commands.argument("indice", IntegerArgumentType.integer(1, BroadcastsConfig.MAX_BROADCASTS))
                                .suggests(INDEX_SUGGESTIONS)
                                .executes(BroadcastCommands::soundShow)
                                .then(Commands.literal("on")
                                        .executes(context -> soundToggle(context, true)))
                                .then(Commands.literal("off")
                                        .executes(context -> soundToggle(context, false)))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("suono", IdentifierArgument.id())
                                                .suggests(SOUND_SUGGESTIONS)
                                                .executes(BroadcastCommands::soundSet)))
                                .then(Commands.literal("volume")
                                        .then(Commands.argument("valore", DoubleArgumentType.doubleArg(
                                                        BroadcastsConfig.MIN_SOUND_VOLUME, BroadcastsConfig.MAX_SOUND_VOLUME))
                                                .executes(BroadcastCommands::soundVolume)))
                                .then(Commands.literal("pitch")
                                        .then(Commands.argument("valore", DoubleArgumentType.doubleArg(
                                                        BroadcastsConfig.MIN_SOUND_PITCH, BroadcastsConfig.MAX_SOUND_PITCH))
                                                .executes(BroadcastCommands::soundPitch)))));
    }

    // ------------------------------------------------------------------
    // /utils broadcast list
    // ------------------------------------------------------------------

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        boolean on = ModuleManager.isActive(ModuleId.BROADCAST);
        List<BroadcastsConfig.Entry> entries = BroadcastManager.broadcasts();
        String state = tr(source, on ? "module.state.on" : "module.state.off");
        send(source, tr(source, "broadcast.list.header", state,
                worldsText(source, BroadcastManager.worlds()),
                String.valueOf(entries.size())), ChatFormatting.AQUA);
        if (entries.isEmpty()) {
            send(source, tr(source, "broadcast.list.empty"), ChatFormatting.GRAY);
        } else {
            for (int i = 0; i < entries.size(); i++) {
                BroadcastsConfig.Entry entry = entries.get(i);
                send(source, tr(source, "broadcast.list.entry", String.valueOf(i + 1),
                        String.valueOf(entry.intervalSeconds()), TextParser.toLogText(entry.text())),
                        ChatFormatting.GRAY);
                send(source, "  " + soundLine(source, entry), ChatFormatting.DARK_GRAY);
            }
        }
        ConfigManager.debug("Comando broadcast list di {}: {} broadcast, mondi={}",
                source.getTextName(), entries.size(), BroadcastManager.worldsDisplay());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils broadcast add|set|remove
    // ------------------------------------------------------------------

    private static int add(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String text = StringArgumentType.getString(context, "testo");
        BroadcastManager.Result result = BroadcastManager.addBroadcast(text);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, text.trim().length());
        }
        send(source, tr(source, "broadcast.add.ok",
                String.valueOf(result.index()), String.valueOf(BroadcastManager.broadcasts().size())),
                ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast add di {}: aggiunto broadcast #{} (intervallo predefinito {}s, suono {})",
                source.getTextName(), result.index(), BroadcastsConfig.DEFAULT_INTERVAL_SECONDS,
                BroadcastsConfig.DEFAULT_SOUND_ID);
        return Command.SINGLE_SUCCESS;
    }

    private static int set(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int index = IntegerArgumentType.getInteger(context, "indice");
        String text = StringArgumentType.getString(context, "testo");
        BroadcastManager.Result result = BroadcastManager.setBroadcastText(index, text);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, text.trim().length());
        }
        send(source, tr(source, "broadcast.set.ok", String.valueOf(index)), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast set di {}: aggiornato testo del broadcast #{}", source.getTextName(), index);
        return Command.SINGLE_SUCCESS;
    }

    private static int remove(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int index = IntegerArgumentType.getInteger(context, "indice");
        BroadcastManager.Result result = BroadcastManager.removeBroadcast(index);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.remove.ok",
                String.valueOf(index), String.valueOf(BroadcastManager.broadcasts().size())),
                ChatFormatting.GREEN);
        SoundService.delete(source.getPlayer());
        ConfigManager.debug("Comando broadcast remove di {}: rimosso broadcast #{}", source.getTextName(), index);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils broadcast interval <indice> <durata>
    // ------------------------------------------------------------------

    private static int interval(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int index = IntegerArgumentType.getInteger(context, "indice");
        String rawDuration = StringArgumentType.getString(context, "durata");
        OptionalLong parsed = DurationParser.parse(rawDuration);
        if (parsed.isEmpty() || parsed.getAsLong() < BroadcastsConfig.MIN_INTERVAL_SECONDS
                || parsed.getAsLong() > BroadcastsConfig.MAX_INTERVAL_SECONDS) {
            send(source, tr(source, "broadcast.err.interval",
                    String.valueOf(BroadcastsConfig.MIN_INTERVAL_SECONDS),
                    String.valueOf(BroadcastsConfig.MAX_INTERVAL_SECONDS)), ChatFormatting.RED);
            ConfigManager.debug("Comando broadcast interval di {}: durata non valida '{}'",
                    source.getTextName(), rawDuration);
            return 0;
        }
        int seconds = (int) parsed.getAsLong();
        BroadcastManager.Result result = BroadcastManager.setBroadcastInterval(index, seconds);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.interval.ok", String.valueOf(index), String.valueOf(seconds)),
                ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast interval di {}: broadcast #{} intervallo {}s (input '{}')",
                source.getTextName(), index, seconds, rawDuration);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils broadcast worlds all|add|remove
    // ------------------------------------------------------------------

    private static int worldsAll(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        BroadcastManager.Result result = BroadcastManager.worldsAll();
        if (result.status() == BroadcastManager.AdminStatus.ALREADY) {
            send(source, tr(source, "broadcast.worlds.alreadyAll"), ChatFormatting.GRAY);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.worlds.all.ok"), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast worlds all di {}", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int worldsAdd(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String world = IdentifierArgument.getId(context, "dimensione").toString();
        BroadcastManager.Result result = BroadcastManager.worldsAdd(world);
        String current = worldsText(source, BroadcastManager.worlds());
        if (result.status() == BroadcastManager.AdminStatus.ALREADY) {
            send(source, tr(source, "broadcast.worlds.add.already", result.world(), current), ChatFormatting.GRAY);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.worlds.add.ok", result.world(), current), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast worlds add di {}: aggiunto mondo {}", source.getTextName(), result.world());
        return Command.SINGLE_SUCCESS;
    }

    private static int worldsRemove(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String world = IdentifierArgument.getId(context, "dimensione").toString();
        BroadcastManager.Result result = BroadcastManager.worldsRemove(world);
        String current = worldsText(source, BroadcastManager.worlds());
        if (result.status() == BroadcastManager.AdminStatus.ALL_WORLDS) {
            send(source, tr(source, "broadcast.worlds.remove.allWorlds"), ChatFormatting.YELLOW);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() == BroadcastManager.AdminStatus.WORLD_NOT_FOUND) {
            send(source, tr(source, "broadcast.worlds.remove.notFound", result.world(), current), ChatFormatting.RED);
            SoundService.error(source.getPlayer());
            return 0;
        }
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.worlds.remove.ok", result.world(), current), ChatFormatting.GREEN);
        SoundService.delete(source.getPlayer());
        ConfigManager.debug("Comando broadcast worlds remove di {}: rimosso mondo {}", source.getTextName(), result.world());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils broadcast send [indice]
    // ------------------------------------------------------------------

    private static int send(CommandContext<CommandSourceStack> context, int oneBased) {
        CommandSourceStack source = context.getSource();
        if (!ModuleManager.isActive(ModuleId.BROADCAST)) {
            send(source, tr(source, "common.moduleDisabled"), ChatFormatting.RED);
            SoundService.error(source.getPlayer());
            return 0;
        }
        BroadcastManager.SendResult result = oneBased < 0
                ? BroadcastManager.sendNext(source.getServer())
                : BroadcastManager.sendIndex(source.getServer(), oneBased);
        String worlds = worldsText(source, BroadcastManager.worlds());
        switch (result.status()) {
            case SENT -> {
                send(source, tr(source, "broadcast.send.ok",
                        String.valueOf(result.index() + 1), String.valueOf(result.total()),
                        String.valueOf(result.players()), worlds), ChatFormatting.GREEN);
                SoundService.success(source.getPlayer());
                ConfigManager.debug("Comando broadcast send di {}: broadcast #{} inviato a {} player",
                        source.getTextName(), result.index() + 1, result.players());
                return Command.SINGLE_SUCCESS;
            }
            case NO_RECIPIENTS -> {
                send(source, tr(source, "broadcast.send.noRecipients", worlds,
                        String.valueOf(result.index() + 1)), ChatFormatting.YELLOW);
                SoundService.click(source.getPlayer());
                ConfigManager.debug("Comando broadcast send di {}: nessun destinatario nei mondi {}",
                        source.getTextName(), worlds);
                return 0;
            }
            case INVALID_INDEX -> {
                send(source, tr(source, "broadcast.err.index", String.valueOf(oneBased),
                        String.valueOf(result.total())), ChatFormatting.RED);
                SoundService.error(source.getPlayer());
                return 0;
            }
            case NO_MESSAGES -> {
                send(source, tr(source, "broadcast.send.noMessages"), ChatFormatting.RED);
                SoundService.error(source.getPlayer());
                return 0;
            }
            default -> {
                return 0;
            }
        }
    }

    // ------------------------------------------------------------------
    // /utils broadcast sound <indice> [on|off|set <suono>|volume <v>|pitch <v>]
    // ------------------------------------------------------------------

    private static int soundShow(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int index = IntegerArgumentType.getInteger(context, "indice");
        BroadcastsConfig.Entry entry = BroadcastManager.broadcast(index);
        if (entry == null) {
            return adminError(source, invalidIndex(index), 0);
        }
        send(source, soundShowText(source, index, entry), ChatFormatting.AQUA);
        ConfigManager.debug("Comando broadcast sound di {}: broadcast #{} suono {}", source.getTextName(), index,
                BroadcastManager.soundSummary(entry));
        return Command.SINGLE_SUCCESS;
    }

    private static int soundToggle(CommandContext<CommandSourceStack> context, boolean enable) {
        CommandSourceStack source = context.getSource();
        int index = IntegerArgumentType.getInteger(context, "indice");
        BroadcastManager.Result result = BroadcastManager.setBroadcastSoundEnabled(index, enable);
        if (result.status() == BroadcastManager.AdminStatus.ALREADY) {
            send(source, tr(source, enable ? "broadcast.sound.alreadyOn" : "broadcast.sound.alreadyOff",
                    String.valueOf(index)), ChatFormatting.GRAY);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        BroadcastsConfig.Entry entry = BroadcastManager.broadcast(index);
        if (enable && entry != null) {
            send(source, tr(source, "broadcast.sound.on.ok", String.valueOf(index), entry.soundId(),
                    fmt(entry.soundVolume()), fmt(entry.soundPitch())), ChatFormatting.GREEN);
            SoundService.set(source.getPlayer());
        } else {
            send(source, tr(source, "broadcast.sound.off.ok", String.valueOf(index)), ChatFormatting.GREEN);
            SoundService.delete(source.getPlayer());
        }
        ConfigManager.debug("Comando broadcast sound {} di {}: broadcast #{}", enable ? "on" : "off",
                source.getTextName(), index);
        return Command.SINGLE_SUCCESS;
    }

    private static int soundSet(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int index = IntegerArgumentType.getInteger(context, "indice");
        String sound = IdentifierArgument.getId(context, "suono").toString();
        BroadcastManager.Result result = BroadcastManager.setBroadcastSoundId(index, sound);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.sound.set.ok", String.valueOf(index), result.world()), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast sound set di {}: broadcast #{} suono {}", source.getTextName(),
                index, result.world());
        return Command.SINGLE_SUCCESS;
    }

    private static int soundVolume(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int index = IntegerArgumentType.getInteger(context, "indice");
        double value = DoubleArgumentType.getDouble(context, "valore");
        BroadcastManager.Result result = BroadcastManager.setBroadcastSoundVolume(index, value);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        BroadcastsConfig.Entry entry = BroadcastManager.broadcast(index);
        String volume = fmt(entry == null ? value : entry.soundVolume());
        send(source, tr(source, "broadcast.sound.volume.ok", String.valueOf(index), volume), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast sound volume di {}: broadcast #{} volume {}", source.getTextName(),
                index, volume);
        return Command.SINGLE_SUCCESS;
    }

    private static int soundPitch(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int index = IntegerArgumentType.getInteger(context, "indice");
        double value = DoubleArgumentType.getDouble(context, "valore");
        BroadcastManager.Result result = BroadcastManager.setBroadcastSoundPitch(index, value);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        BroadcastsConfig.Entry entry = BroadcastManager.broadcast(index);
        String pitch = fmt(entry == null ? value : entry.soundPitch());
        send(source, tr(source, "broadcast.sound.pitch.ok", String.valueOf(index), pitch), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast sound pitch di {}: broadcast #{} pitch {}", source.getTextName(),
                index, pitch);
        return Command.SINGLE_SUCCESS;
    }

    /** Riga localizzata del suono di un broadcast, usata da {@code broadcast list} e {@code broadcast sound}. */
    private static String soundLine(CommandSourceStack source, BroadcastsConfig.Entry entry) {
        return tr(source, "broadcast.list.sound",
                tr(source, entry.soundEnabled() ? "module.state.on" : "module.state.off"),
                entry.soundId(), fmt(entry.soundVolume()), fmt(entry.soundPitch()));
    }

    private static String soundShowText(CommandSourceStack source, int index, BroadcastsConfig.Entry entry) {
        return tr(source, "broadcast.sound.show", String.valueOf(index),
                tr(source, entry.soundEnabled() ? "module.state.on" : "module.state.off"),
                entry.soundId(), fmt(entry.soundVolume()), fmt(entry.soundPitch()));
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    private static BroadcastManager.Result invalidIndex(int index) {
        return new BroadcastManager.Result(BroadcastManager.AdminStatus.INVALID_INDEX, index, null);
    }

    /**
     * Gestisce gli esiti di errore/uguali delle modifiche. {@code textLength} è la lunghezza
     * del testo inviato (per il messaggio "troppo lungo").
     */
    private static int adminError(CommandSourceStack source, BroadcastManager.Result result, int textLength) {
        switch (result.status()) {
            case EMPTY_TEXT -> send(source, tr(source, "broadcast.err.emptyText"), ChatFormatting.RED);
            case INVALID_TEXT -> send(source, tr(source, "broadcast.err.multiline"), ChatFormatting.RED);
            case TOO_LONG -> send(source, tr(source, "broadcast.err.tooLong",
                    String.valueOf(BroadcastsConfig.MAX_TEXT_LENGTH)), ChatFormatting.RED);
            case MAX_MESSAGES -> send(source, tr(source, "broadcast.err.maxMessages",
                    String.valueOf(BroadcastsConfig.MAX_BROADCASTS)), ChatFormatting.RED);
            case INVALID_INDEX -> send(source, tr(source, "broadcast.err.index",
                    String.valueOf(result.index()), String.valueOf(BroadcastManager.broadcasts().size())),
                    ChatFormatting.RED);
            case INVALID_INTERVAL -> send(source, tr(source, "broadcast.err.interval",
                    String.valueOf(BroadcastsConfig.MIN_INTERVAL_SECONDS),
                    String.valueOf(BroadcastsConfig.MAX_INTERVAL_SECONDS)), ChatFormatting.RED);
            // (la validazione della durata avviene in interval() prima di chiamare il manager)
            case INVALID_WORLD -> send(source, tr(source, "broadcast.err.invalidWorld",
                    result.world() == null ? "" : result.world()), ChatFormatting.RED);
            case INVALID_SOUND -> send(source, tr(source, "broadcast.err.invalidSound",
                    result.world() == null ? "" : result.world()), ChatFormatting.RED);
            case INVALID_VOLUME -> send(source, tr(source, "broadcast.err.invalidVolume",
                    fmt(BroadcastsConfig.MIN_SOUND_VOLUME), fmt(BroadcastsConfig.MAX_SOUND_VOLUME)),
                    ChatFormatting.RED);
            case INVALID_PITCH -> send(source, tr(source, "broadcast.err.invalidPitch",
                    fmt(BroadcastsConfig.MIN_SOUND_PITCH), fmt(BroadcastsConfig.MAX_SOUND_PITCH)),
                    ChatFormatting.RED);
            case SAVE_FAILED -> send(source, tr(source, "broadcast.err.save"), ChatFormatting.RED);
            default -> send(source, tr(source, "common.moduleDisabled"), ChatFormatting.RED);
        }
        SoundService.error(source.getPlayer());
        ConfigManager.debug("Comando broadcast di {}: errore {} (indice={}, valore={}, testo={} caratteri)",
                source.getTextName(), result.status(), result.index(), result.world(), textLength);
        return 0;
    }

    /** Mondi per i messaggi: "tutti i mondi" se {@code *}, altrimenti elenco separato da virgole. */
    private static String worldsText(CommandSourceStack source, List<String> worlds) {
        if (worlds.contains(BroadcastsConfig.ALL_WORLDS)) {
            return tr(source, "broadcast.list.worldsAll");
        }
        return String.join(", ", worlds);
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)), false);
    }
}
