package com.serverwelcome.perms;

import com.serverwelcome.ServerWelcomeMod;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionProviderCheck;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Permessi dei comandi vanilla ({@code minecraft.command.<comando>}) gestiti dai gruppi
 * interni di Server Utils.
 *
 * <p>I comandi vanilla con requisito di livello (es. {@code /gamemode}, {@code /time},
 * {@code /tp}, {@code /give}) usano predicate {@link PermissionProviderCheck} creati da
 * {@code Commands.hasPermission(...)}. All'avvio del server questo gestore avvolge il
 * requisito dei nodi radice di quei comandi (e degli eventuali sotto-nodi con lo stesso
 * requisito) in modo che, oltre al permesso vanilla (OP/console/RCON), valga anche il
 * permesso interno {@code minecraft.command.<radice>} (o una wildcard come
 * {@code minecraft.command.*} o {@code *}). I comandi di Server Utils e degli altri mod
 * con requisiti propri non vengono toccati.</p>
 *
 * <p>Il controllo usa {@link PermissionManager#callerPlayer(CommandSourceStack)}, quindi
 * {@code /execute as <altro>} non permette di usare i permessi di un altro player. I
 * permessi dei gruppi sono letti a ogni controllo: dopo {@code /utils group perm add}
 * l'albero comandi viene reinviato ai player online (vedi {@code ModuleCommands}).</p>
 */
public final class VanillaCommandPermissions {
    /** Prefisso dei permessi interni per i comandi vanilla (es. {@code minecraft.command.gamemode}). */
    public static final String PREFIX = "minecraft.command.";

    private static final Field REQUIREMENT_FIELD = resolveRequirementField();
    private static boolean warningLogged;

    private VanillaCommandPermissions() {}

    /** Listener NeoForge: applica i permessi all'avvio del server, dopo la registrazione dei comandi. */
    public static void onServerStarted(ServerStartedEvent event) {
        apply(event.getServer());
    }

    /** Avvolge i requisiti dei comandi vanilla nel dispatcher del server. */
    public static void apply(MinecraftServer server) {
        if (server == null || server.getCommands() == null) {
            return;
        }
        try {
            RootCommandNode<CommandSourceStack> root = server.getCommands().getDispatcher().getRoot();
            int wrapped = 0;
            for (CommandNode<CommandSourceStack> node : root.getChildren()) {
                if (!(node instanceof LiteralCommandNode<CommandSourceStack>)) {
                    continue;
                }
                if (!(node.getRequirement() instanceof PermissionProviderCheck<?>)) {
                    continue;
                }
                String permission = PREFIX + node.getName().toLowerCase(java.util.Locale.ROOT);
                wrapped += wrapTree(node, permission);
            }
            if (wrapped > 0) {
                ServerWelcomeMod.LOGGER.info(
                        "Permessi comandi vanilla: {} requisiti collegati ai gruppi interni ({}<comando>, wildcard * supportato)",
                        wrapped, PREFIX);
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nell'applicazione dei permessi ai comandi vanilla", e);
        }
    }

    private static int wrapTree(CommandNode<CommandSourceStack> node, String permission) {
        int wrapped = 0;
        if (node.getRequirement() instanceof PermissionProviderCheck<?>
                && !(node.getRequirement() instanceof WrappedRequirement)) {
            Predicate<CommandSourceStack> original = node.getRequirement();
            if (setRequirement(node, new WrappedRequirement(original, permission))) {
                wrapped++;
            }
        }
        for (CommandNode<CommandSourceStack> child : node.getChildren()) {
            wrapped += wrapTree(child, permission);
        }
        return wrapped;
    }

    private static boolean setRequirement(CommandNode<CommandSourceStack> node,
            Predicate<CommandSourceStack> requirement) {
        if (REQUIREMENT_FIELD == null) {
            if (!warningLogged) {
                warningLogged = true;
                ServerWelcomeMod.LOGGER.warn(
                        "Permessi comandi vanilla non disponibili: campo requirement di Brigadier non accessibile");
            }
            return false;
        }
        try {
            REQUIREMENT_FIELD.set(node, requirement);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!warningLogged) {
                warningLogged = true;
                ServerWelcomeMod.LOGGER.warn(
                        "Permessi comandi vanilla non disponibili: impossibile aggiornare i requisiti ({})",
                        e.toString());
            }
            return false;
        }
    }

    /**
     * Permessi suggeriti per i comandi vanilla: {@code minecraft.command.*} e un nodo per
     * ogni comando radice con requisito di livello presente nel dispatcher del server.
     */
    public static List<String> suggestions(MinecraftServer server) {
        if (server == null || server.getCommands() == null) {
            return List.of();
        }
        List<String> permissions = new ArrayList<>();
        try {
            RootCommandNode<CommandSourceStack> root = server.getCommands().getDispatcher().getRoot();
            for (CommandNode<CommandSourceStack> node : root.getChildren()) {
                if (!(node instanceof LiteralCommandNode<CommandSourceStack>)) {
                    continue;
                }
                if (node.getRequirement() instanceof PermissionProviderCheck<?>
                        || node.getRequirement() instanceof WrappedRequirement) {
                    String permission = PREFIX + node.getName().toLowerCase(java.util.Locale.ROOT);
                    if (!permissions.contains(permission)) {
                        permissions.add(permission);
                    }
                }
            }
        } catch (RuntimeException e) {
            return List.of();
        }
        if (permissions.isEmpty()) {
            return List.of();
        }
        Collections.sort(permissions);
        permissions.add(0, PREFIX + "*");
        return List.copyOf(permissions);
    }

    private static Field resolveRequirementField() {
        try {
            Field field = CommandNode.class.getDeclaredField("requirement");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ServerWelcomeMod.LOGGER.warn(
                    "Campo requirement di Brigadier non accessibile: permessi comandi vanilla non collegati ({})",
                    e.toString());
            return null;
        }
    }

    /** Predicato che somma il permesso interno {@code minecraft.command.<radice>} al requisito vanilla. */
    private static final class WrappedRequirement implements Predicate<CommandSourceStack> {
        private final Predicate<CommandSourceStack> original;
        private final String permission;

        private WrappedRequirement(Predicate<CommandSourceStack> original, String permission) {
            this.original = original;
            this.permission = permission;
        }

        @Override
        public boolean test(CommandSourceStack source) {
            if (source == null) {
                return false;
            }
            if (original.test(source)) {
                return true;
            }
            ServerPlayer caller = PermissionManager.callerPlayer(source);
            return caller != null && InternalGroups.has(caller, permission);
        }
    }
}
