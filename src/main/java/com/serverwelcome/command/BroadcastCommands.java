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
import java.util.ArrayList;
import java.util.List;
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
 * <ul>
 *   <li>{@code list}: stato, intervallo, mondi e messaggi configurati;</li>
 *   <li>{@code add <testo...>} / {@code set <indice> <testo...>} / {@code remove <indice>}:
 *       gestione dei messaggi (indici 1-based);</li>
 *   <li>{@code interval <secondi>}: intervallo tra un messaggio e il successivo
 *       (5..86400 secondi);</li>
 *   <li>{@code worlds all | add <dimensione> | remove <dimensione>}: mondi destinatari
 *       ({@code *} = tutti i mondi);</li>
 *   <li>{@code send [indice]}: invia subito il prossimo messaggio (o quello indicato)
 *       ai player nei mondi selezionati.</li>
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
        int count = BroadcastManager.messages().size();
        List<String> indexes = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            indexes.add(String.valueOf(i));
        }
        return SharedSuggestionProvider.suggest(indexes, builder);
    };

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
                        .then(Commands.argument("indice", IntegerArgumentType.integer(1, BroadcastsConfig.MAX_MESSAGES))
                                .suggests(INDEX_SUGGESTIONS)
                                .then(Commands.argument("testo", StringArgumentType.greedyString())
                                        .executes(BroadcastCommands::set))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("indice", IntegerArgumentType.integer(1, BroadcastsConfig.MAX_MESSAGES))
                                .suggests(INDEX_SUGGESTIONS)
                                .executes(BroadcastCommands::remove)))
                .then(Commands.literal("interval")
                        .then(Commands.argument("secondi", IntegerArgumentType.integer(
                                        BroadcastsConfig.MIN_INTERVAL_SECONDS, BroadcastsConfig.MAX_INTERVAL_SECONDS))
                                .executes(BroadcastCommands::interval)))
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
                        .then(Commands.argument("indice", IntegerArgumentType.integer(1, BroadcastsConfig.MAX_MESSAGES))
                                .suggests(INDEX_SUGGESTIONS)
                                .executes(context -> send(context, IntegerArgumentType.getInteger(context, "indice")))))
                .then(Commands.literal("sound")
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
                                        .executes(BroadcastCommands::soundPitch))));
    }

    // ------------------------------------------------------------------
    // /utils broadcast list
    // ------------------------------------------------------------------

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        boolean on = ModuleManager.isActive(ModuleId.BROADCAST);
        List<String> messages = BroadcastManager.messages();
        String state = tr(source, on ? "module.state.on" : "module.state.off");
        send(source, tr(source, "broadcast.list.header", state,
                String.valueOf(BroadcastManager.intervalSeconds()),
                worldsText(source, BroadcastManager.worlds()),
                String.valueOf(messages.size())), ChatFormatting.AQUA);
        send(source, soundInfo(source), ChatFormatting.GRAY);
        if (messages.isEmpty()) {
            send(source, tr(source, "broadcast.list.empty"), ChatFormatting.GRAY);
        } else {
            for (int i = 0; i < messages.size(); i++) {
                send(source, tr(source, "broadcast.list.entry", String.valueOf(i + 1),
                        TextParser.toLogText(messages.get(i))), ChatFormatting.GRAY);
            }
        }
        ConfigManager.debug("Comando broadcast list di {}: {} messaggi, intervallo {}s, mondi={}",
                source.getTextName(), messages.size(), BroadcastManager.intervalSeconds(),
                BroadcastManager.worldsDisplay());
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils broadcast add|set|remove
    // ------------------------------------------------------------------

    private static int add(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String text = StringArgumentType.getString(context, "testo");
        BroadcastManager.Result result = BroadcastManager.addMessage(text);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, StringArgumentType.getString(context, "testo").trim().length());
        }
        send(source, tr(source, "broadcast.add.ok",
                String.valueOf(result.index()), String.valueOf(BroadcastManager.messages().size())),
                ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast add di {}: aggiunto messaggio #{}", source.getTextName(), result.index());
        return Command.SINGLE_SUCCESS;
    }

    private static int set(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int index = IntegerArgumentType.getInteger(context, "indice");
        String text = StringArgumentType.getString(context, "testo");
        BroadcastManager.Result result = BroadcastManager.setMessage(index, text);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, text.trim().length());
        }
        send(source, tr(source, "broadcast.set.ok", String.valueOf(index)), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast set di {}: aggiornato messaggio #{}", source.getTextName(), index);
        return Command.SINGLE_SUCCESS;
    }

    private static int remove(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int index = IntegerArgumentType.getInteger(context, "indice");
        BroadcastManager.Result result = BroadcastManager.removeMessage(index);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.remove.ok",
                String.valueOf(index), String.valueOf(BroadcastManager.messages().size())),
                ChatFormatting.GREEN);
        SoundService.delete(source.getPlayer());
        ConfigManager.debug("Comando broadcast remove di {}: rimosso messaggio #{}", source.getTextName(), index);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils broadcast interval
    // ------------------------------------------------------------------

    private static int interval(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int seconds = IntegerArgumentType.getInteger(context, "secondi");
        BroadcastManager.Result result = BroadcastManager.setInterval(seconds);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.interval.ok", String.valueOf(seconds)), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast interval di {}: intervallo {}s", source.getTextName(), seconds);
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
                ConfigManager.debug("Comando broadcast send di {}: messaggio #{} inviato a {} player",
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
    // /utils broadcast sound [on|off|set <suono>|volume <v>|pitch <v>]
    // ------------------------------------------------------------------

    private static int soundShow(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        send(source, soundInfo(source), ChatFormatting.AQUA);
        ConfigManager.debug("Comando broadcast sound di {}: stato={}", source.getTextName(),
                BroadcastManager.soundSummary());
        return Command.SINGLE_SUCCESS;
    }

    private static int soundToggle(CommandContext<CommandSourceStack> context, boolean enable) {
        CommandSourceStack source = context.getSource();
        BroadcastManager.Result result = BroadcastManager.setSoundEnabled(enable);
        if (result.status() == BroadcastManager.AdminStatus.ALREADY) {
            send(source, tr(source, enable ? "broadcast.sound.alreadyOn" : "broadcast.sound.alreadyOff"),
                    ChatFormatting.GRAY);
            SoundService.click(source.getPlayer());
            return Command.SINGLE_SUCCESS;
        }
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        if (enable) {
            send(source, tr(source, "broadcast.sound.on.ok", BroadcastManager.soundId(),
                    fmt(BroadcastManager.soundVolume()), fmt(BroadcastManager.soundPitch())), ChatFormatting.GREEN);
            SoundService.set(source.getPlayer());
        } else {
            send(source, tr(source, "broadcast.sound.off.ok"), ChatFormatting.GREEN);
            SoundService.delete(source.getPlayer());
        }
        ConfigManager.debug("Comando broadcast sound {} di {}", enable ? "on" : "off", source.getTextName());
        return Command.SINGLE_SUCCESS;
    }

    private static int soundSet(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String sound = IdentifierArgument.getId(context, "suono").toString();
        BroadcastManager.Result result = BroadcastManager.setSoundId(sound);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.sound.set.ok", result.world()), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast sound set di {}: suono {}", source.getTextName(), result.world());
        return Command.SINGLE_SUCCESS;
    }

    private static int soundVolume(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        double value = DoubleArgumentType.getDouble(context, "valore");
        BroadcastManager.Result result = BroadcastManager.setSoundVolume(value);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.sound.volume.ok", fmt(BroadcastManager.soundVolume())), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast sound volume di {}: volume {}", source.getTextName(),
                fmt(BroadcastManager.soundVolume()));
        return Command.SINGLE_SUCCESS;
    }

    private static int soundPitch(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        double value = DoubleArgumentType.getDouble(context, "valore");
        BroadcastManager.Result result = BroadcastManager.setSoundPitch(value);
        if (result.status() != BroadcastManager.AdminStatus.OK) {
            return adminError(source, result, 0);
        }
        send(source, tr(source, "broadcast.sound.pitch.ok", fmt(BroadcastManager.soundPitch())), ChatFormatting.GREEN);
        SoundService.set(source.getPlayer());
        ConfigManager.debug("Comando broadcast sound pitch di {}: pitch {}", source.getTextName(),
                fmt(BroadcastManager.soundPitch()));
        return Command.SINGLE_SUCCESS;
    }

    /** Riga di stato del suono di notifica (usata da {@code broadcast list} e {@code broadcast sound}). */
    private static String soundInfo(CommandSourceStack source) {
        return tr(source, "broadcast.list.sound",
                tr(source, BroadcastManager.soundEnabled() ? "module.state.on" : "module.state.off"),
                BroadcastManager.soundId(),
                fmt(BroadcastManager.soundVolume()),
                fmt(BroadcastManager.soundPitch()));
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    /**
     * Gestisce gli esiti di errore/uguali delle modifiche. {@code textLength} è la lunghezza
     * del testo inviato (per il messaggio "troppo lungo").
     */
    private static int adminError(CommandSourceStack source, BroadcastManager.Result result, int textLength) {
        switch (result.status()) {
            case EMPTY_TEXT -> send(source, tr(source, "broadcast.err.emptyText"), ChatFormatting.RED);
            case INVALID_TEXT -> send(source, tr(source, "broadcast.err.multiline"), ChatFormatting.RED);
            case TOO_LONG -> send(source, tr(source, "broadcast.err.tooLong",
                    String.valueOf(BroadcastsConfig.MAX_MESSAGE_LENGTH)), ChatFormatting.RED);
            case MAX_MESSAGES -> send(source, tr(source, "broadcast.err.maxMessages",
                    String.valueOf(BroadcastsConfig.MAX_MESSAGES)), ChatFormatting.RED);
            case INVALID_INDEX -> send(source, tr(source, "broadcast.err.index",
                    String.valueOf(result.index()), String.valueOf(BroadcastManager.messages().size())),
                    ChatFormatting.RED);
            case INVALID_INTERVAL -> send(source, tr(source, "broadcast.err.interval",
                    String.valueOf(BroadcastsConfig.MIN_INTERVAL_SECONDS),
                    String.valueOf(BroadcastsConfig.MAX_INTERVAL_SECONDS)), ChatFormatting.RED);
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
        ConfigManager.debug("Comando broadcast di {}: errore {} (indice={}, mondo={}, testo={} caratteri)",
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

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)), false);
    }
}
