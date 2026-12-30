package com.serverwelcome.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.broadcast.BroadcastManager;
import com.serverwelcome.clearlag.ClearLagManager;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.customheads.CustomHeadsManager;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.login.LoginManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.player.PlayerManager;
import com.serverwelcome.prefix.PrefixManager;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.teleport.TeleportService;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Comandi di gestione dei moduli ({@code /utils module ...}, alias {@code /serverutils},
 * {@code /serverwelcome}): sempre disponibili per gli admin, anche con tutti i moduli
 * disattivati, perché servono a riattivarli.
 *
 * <ul>
 *   <li>{@code /utils module list}: elenco moduli con stato, dipendenze e nota se il
 *       flag {@code enabled} della config li tiene spenti;</li>
 *   <li>{@code /utils module enable <modulo>}: attiva il modulo (verifica le dipendenze
 *       obbligatorie), salva {@code serverwelcome-modules.toml} e applica subito gli
 *       effetti (prefisso, timer economia, albero comandi dei player online);</li>
 *   <li>{@code /utils module disable <modulo>}: disattiva il modulo (rifiuta se richiesto
 *       da un altro modulo attivo), salva e applica subito gli effetti.</li>
 * </ul>
 */
public final class ModuleCommands {
    private static final SuggestionProvider<CommandSourceStack> MODULE_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(availableIds(), builder);

    private ModuleCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> adminNode() {
        return Commands.literal("module")
                .then(Commands.literal("list")
                        .executes(ModuleCommands::list))
                .then(Commands.literal("enable")
                        .then(Commands.argument("modulo", StringArgumentType.word())
                                .suggests(MODULE_SUGGESTIONS)
                                .executes(context -> toggle(context, true))))
                .then(Commands.literal("disable")
                        .then(Commands.argument("modulo", StringArgumentType.word())
                                .suggests(MODULE_SUGGESTIONS)
                                .executes(context -> toggle(context, false))));
    }

    // ------------------------------------------------------------------
    // /utils module list
    // ------------------------------------------------------------------

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int total = ModuleId.values().length;
        send(source, tr(source, "module.list.header",
                String.valueOf(ModuleManager.countEnabled()), String.valueOf(total)), ChatFormatting.AQUA);
        for (ModuleId module : ModuleId.values()) {
            boolean on = ModuleManager.isEnabled(module);
            StringBuilder extra = new StringBuilder();
            ModuleId parent = module.parent();
            if (parent != null && ModuleManager.isStoredEnabled(module) && !ModuleManager.isEnabled(parent)) {
                extra.append(' ').append(tr(source, "module.list.parentOff", parent.id()));
            } else if (on && !ModuleManager.isActive(module)) {
                extra.append(' ').append(tr(source, "module.list.configOff"));
            }
            if (!module.submodules().isEmpty()) {
                extra.append(' ').append(tr(source, "module.list.submodules", ids(module.submodules())));
            }
            if (!module.hardDependencies().isEmpty()) {
                extra.append(' ').append(tr(source, "module.list.dep.hard", ids(module.hardDependencies())));
            }
            if (!module.softDependencies().isEmpty()) {
                extra.append(' ').append(tr(source, "module.list.dep.soft", ids(module.softDependencies())));
            }
            String name = tr(source, "module.name." + module.id());
            String state = tr(source, on ? "module.state.on" : "module.state.off");
            String prefix = module.isSubmodule() ? "  " : "";
            send(source, prefix + tr(source, "module.list.entry", module.id(), name, state, extra.toString()),
                    on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
        }
        ConfigManager.debug("Comando module list di {}: {}/{} moduli attivi",
                source.getTextName(), ModuleManager.countEnabled(), total);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // /utils module enable|disable <modulo>
    // ------------------------------------------------------------------

    private static int toggle(CommandContext<CommandSourceStack> context, boolean enable) {
        CommandSourceStack source = context.getSource();
        String raw = StringArgumentType.getString(context, "modulo");
        ModuleId module = ModuleId.byId(raw).orElse(null);
        if (module == null) {
            send(source, tr(source, "module.err.unknown", raw.trim(), String.join(", ", availableIds())),
                    ChatFormatting.RED);
            return 0;
        }
        return toggleModule(context, module, enable);
    }

    /**
     * Attiva/disattiva un modulo con messaggi, effetti immediati, log e refresh
     * dell'albero comandi. Usato da {@code /utils module enable|disable <modulo>} e da
     * {@code /utils player enable|disable}.
     */
    public static int toggleModule(CommandContext<CommandSourceStack> context, ModuleId module, boolean enable) {
        CommandSourceStack source = context.getSource();
        ModuleManager.ToggleResult result = enable ? ModuleManager.enable(module) : ModuleManager.disable(module);
        switch (result.status()) {
            case OK -> {
                ServerWelcomeMod.LOGGER.info("Comando module {} di {}: modulo '{}' {}",
                        enable ? "enable" : "disable", source.getTextName(), module.id(),
                        enable ? "attivato" : "disattivato");
                applyEffects(source.getServer(), module, enable);
                refreshCommandTrees(source.getServer());
                send(source, tr(source, enable ? "module.enabled" : "module.disabled", module.id(),
                        tr(source, "module.name." + module.id())), ChatFormatting.GREEN);
                SoundService.success(source.getPlayer());
                return Command.SINGLE_SUCCESS;
            }
            case ALREADY -> {
                send(source, tr(source, enable ? "module.alreadyOn" : "module.alreadyOff", module.id()),
                        ChatFormatting.GRAY);
                SoundService.click(source.getPlayer());
                return Command.SINGLE_SUCCESS;
            }
            case MISSING_DEPENDENCY -> {
                send(source, tr(source, "module.err.missingDep", module.id(), ids(result.related())),
                        ChatFormatting.RED);
                SoundService.error(source.getPlayer());
                return 0;
            }
            case REQUIRED_BY -> {
                send(source, tr(source, "module.err.requiredBy", module.id(), ids(result.related())),
                        ChatFormatting.RED);
                SoundService.error(source.getPlayer());
                return 0;
            }
            case SAVE_FAILED -> {
                send(source, tr(source, "module.err.save"), ChatFormatting.RED);
                SoundService.error(source.getPlayer());
                return 0;
            }
            default -> {
                return 0;
            }
        }
    }

    /**
     * Effetti immediati dell'attivazione/disattivazione di un modulo (i dati non vengono
     * mai toccati: solo lo stato runtime viene adattato).
     */
    private static void applyEffects(MinecraftServer server, ModuleId module, boolean enabled) {
        switch (module) {
            case PREFIX, PERMS -> PrefixManager.refreshAll(server);
            case ECONOMY -> {
                if (!enabled) {
                    EconomyManager.resetPlaytimeTimer();
                }
            }
            case TELEPORTATION, HOMES, WARPS, TPA -> TeleportService.onModuleStateChanged();
            case PLAYER -> PlayerManager.onModuleStateChanged(server, enabled);
            case BROADCAST -> BroadcastManager.resetTimer();
            case CLEARLAG -> ClearLagManager.resetTimer();
            case LOGIN -> LoginManager.onModuleStateChanged(server, enabled);
            case CUSTOMHEADS -> CustomHeadsManager.onModuleStateChanged(server, enabled);
            default -> {
            }
        }
    }

    /**
     * Reinvia l'albero dei comandi ai player online: le condizioni {@code requires} dei
     * sottocomandi (permessi e moduli attivi) vengono rivalutate subito dal server.
     */
    public static void refreshCommandTrees(MinecraftServer server) {
        if (server == null || server.getPlayerList() == null) {
            return;
        }
        try {
            int count = 0;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                server.getCommands().sendCommands(player);
                count++;
            }
            ConfigManager.debug("Albero comandi reinviato a {} player", count);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nell'aggiornamento dell'albero comandi", e);
        }
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    private static List<String> availableIds() {
        return java.util.Arrays.stream(ModuleId.values()).map(ModuleId::id).toList();
    }

    private static String ids(List<ModuleId> modules) {
        return modules.stream().map(ModuleId::id).collect(Collectors.joining(", "));
    }

    private static String tr(CommandSourceStack source, String key, Object... args) {
        return Messages.tr(Lang.forSource(source), key, args);
    }

    private static void send(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(color)), false);
    }
}
