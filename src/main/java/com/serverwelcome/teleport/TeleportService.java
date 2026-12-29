package com.serverwelcome.teleport;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.sound.SoundService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Motore condiviso dei teletrasporti ritardati (Homes, Warps, TPA).
 *
 * <p>Un teletraporto può essere immediato ({@code delaySeconds = 0}) oppure schedulato:
 * viene eseguito sul thread server in {@link #onServerTick(ServerTickEvent.Post)} quando
 * il tempo è scaduto. Durante l'attesa:</p>
 * <ul>
 *   <li>se il modulo ({@link ModuleId}) non è più attivo, il teletrasporto viene annullato
 *       ({@link CancelReason#MODULE_DISABLED});</li>
 *   <li>con {@code cancelOnMove} il teletrasporto si annulla se il player si allontana
 *       dal punto di partenza ({@link CancelReason#MOVE});</li>
 *   <li>con {@code cancelOnDamage} si annulla se la vita del player diminuisce o muore
 *       ({@link CancelReason#DAMAGE});</li>
 *   <li>con {@code cancelOnLogout} il logout annulla subito; senza, l'attesa prosegue e
 *       il teletrasporto si annulla solo alla scadenza se il player è ancora offline
 *       ({@link CancelReason#LOGOUT}); se rientra prima della scadenza viene eseguito.</li>
 * </ul>
 *
 * <p>Prima del teletrasporto viene invocato {@code beforeTeleport} (es. controllo e
 * addebito del costo warp): se restituisce {@code false} il teletrasporto non avviene
 * e il callback gestisce il messaggio. {@code onSuccess} viene chiamato dopo il
 * teletrasporto riuscito, {@code onCancel} dopo un annullamento (tranne il logout,
 * quando il player è offline). Un solo teletrasporto in attesa per player: uno nuovo
 * annulla il precedente.</p>
 */
public final class TeleportService {
    /** Motivo di annullamento di un teletrasporto in attesa. */
    public enum CancelReason {
        MOVE,
        DAMAGE,
        LOGOUT,
        MODULE_DISABLED,
        DESTINATION_UNAVAILABLE,
        CANCELLED
    }

    /** Condizioni di annullamento configurate per il teletrasporto. */
    public record CancelPolicy(boolean cancelOnMove, boolean cancelOnDamage, boolean cancelOnLogout) {}

    private static final class PendingTeleport {
        final UUID playerId;
        final ModuleId module;
        final Supplier<TeleportDestination> destination;
        final long executeAtMillis;
        final double startX;
        final double startY;
        final double startZ;
        final float startHealth;
        final CancelPolicy policy;
        final Predicate<ServerPlayer> beforeTeleport;
        final Consumer<ServerPlayer> onSuccess;
        final Consumer<CancelReason> onCancel;

        PendingTeleport(ServerPlayer player, ModuleId module, Supplier<TeleportDestination> destination,
                long executeAtMillis, CancelPolicy policy, Predicate<ServerPlayer> beforeTeleport,
                Consumer<ServerPlayer> onSuccess, Consumer<CancelReason> onCancel) {
            this.playerId = player.getUUID();
            this.module = module;
            this.destination = destination;
            this.executeAtMillis = executeAtMillis;
            this.startX = player.getX();
            this.startY = player.getY();
            this.startZ = player.getZ();
            this.startHealth = player.getHealth();
            this.policy = policy;
            this.beforeTeleport = beforeTeleport;
            this.onSuccess = onSuccess;
            this.onCancel = onCancel;
        }
    }

    private static final Map<UUID, PendingTeleport> PENDING = new LinkedHashMap<>();

    private TeleportService() {}

    // ------------------------------------------------------------------
    // Avvio / annullamento
    // ------------------------------------------------------------------

    /**
     * Avvia un teletrasporto (immediato se {@code delaySeconds <= 0}, altrimenti
     * schedulato). Restituisce {@code true} se il teletrasporto è stato eseguito o
     * schedulato; {@code false} se il modulo non è attivo o il teletrasporto immediato
     * non è riuscito (destinazione non disponibile o {@code beforeTeleport} falso).
     */
    public static boolean start(ServerPlayer player, ModuleId module, Supplier<TeleportDestination> destination,
            int delaySeconds, CancelPolicy policy, Predicate<ServerPlayer> beforeTeleport,
            Consumer<ServerPlayer> onSuccess, Consumer<CancelReason> onCancel) {
        if (player == null || module == null || destination == null || !ModuleManager.isActive(module)) {
            return false;
        }
        PendingTeleport previous = PENDING.remove(player.getUUID());
        if (previous != null) {
            notifyCancel(previous, CancelReason.CANCELLED);
        }
        long now = System.currentTimeMillis();
        long executeAt = now + Math.max(0, delaySeconds) * 1000L;
        PendingTeleport pending = new PendingTeleport(player, module, destination, executeAt, policy,
                beforeTeleport, onSuccess, onCancel);
        if (delaySeconds <= 0) {
            return complete(pending, player);
        }
        PENDING.put(player.getUUID(), pending);
        SoundService.teleportStart(player);
        ConfigManager.debug("Teleport: schedulato teletrasporto per {} (modulo={}, delay={}s)",
                player.getGameProfile().name(), module.id(), delaySeconds);
        return true;
    }

    /** {@code true} se il player ha un teletrasporto in attesa per il modulo indicato. */
    public static boolean hasPending(ServerPlayer player, ModuleId module) {
        if (player == null) {
            return false;
        }
        PendingTeleport pending = PENDING.get(player.getUUID());
        return pending != null && (module == null || pending.module == module);
    }

    /**
     * Annulla il teletrasporto in attesa del player (senza invocare {@code onCancel}:
     * il chiamante gestisce il proprio messaggio). Restituisce {@code true} se esisteva.
     */
    public static boolean cancel(ServerPlayer player, ModuleId module) {
        if (player == null) {
            return false;
        }
        PendingTeleport pending = PENDING.get(player.getUUID());
        if (pending == null || (module != null && pending.module != module)) {
            return false;
        }
        PENDING.remove(player.getUUID());
        ConfigManager.debug("Teleport: annullato teletrasporto in attesa di {} (modulo={})",
                player.getGameProfile().name(), pending.module.id());
        return true;
    }

    /** Annulla tutti i teletrasporti in attesa dei moduli non più attivi (chiamato al cambio modulo). */
    public static void onModuleStateChanged() {
        List<PendingTeleport> snapshot = new ArrayList<>(PENDING.values());
        for (PendingTeleport pending : snapshot) {
            if (!ModuleManager.isActive(pending.module)) {
                PENDING.remove(pending.playerId, pending);
                notifyCancel(pending, CancelReason.MODULE_DISABLED);
            }
        }
    }

    // ------------------------------------------------------------------
    // Eventi
    // ------------------------------------------------------------------

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer player)) {
                return;
            }
            PendingTeleport pending = PENDING.get(player.getUUID());
            if (pending != null && pending.policy.cancelOnLogout()) {
                PENDING.remove(player.getUUID());
                ConfigManager.debug("Teleport: teletrasporto di {} annullato al logout", player.getGameProfile().name());
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel cleanup dei teletrasporti al logout", e);
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        try {
            MinecraftServer server = event.getServer();
            if (server == null || server.getPlayerList() == null) {
                return;
            }
            long now = System.currentTimeMillis();
            List<PendingTeleport> snapshot = new ArrayList<>(PENDING.values());
            for (PendingTeleport pending : snapshot) {
                if (PENDING.get(pending.playerId) != pending) {
                    continue; // sostituito o annullato durante il ciclo
                }
                if (!ModuleManager.isActive(pending.module)) {
                    finishCancel(pending, CancelReason.MODULE_DISABLED);
                    continue;
                }
                ServerPlayer player = server.getPlayerList().getPlayer(pending.playerId);
                if (player == null) {
                    // Player offline: con cancelOnLogout il logout lo ha già rimosso; qui
                    // gestiamo il caso cancelOnLogout=false (attende la scadenza).
                    if (pending.policy.cancelOnLogout() || now >= pending.executeAtMillis) {
                        finishCancel(pending, CancelReason.LOGOUT);
                    }
                    continue;
                }
                if (pending.policy.cancelOnMove()) {
                    double dx = player.getX() - pending.startX;
                    double dy = player.getY() - pending.startY;
                    double dz = player.getZ() - pending.startZ;
                    if (dx * dx + dy * dy + dz * dz > 0.09) {
                        finishCancel(pending, CancelReason.MOVE);
                        continue;
                    }
                }
                if (pending.policy.cancelOnDamage()) {
                    if (player.isDeadOrDying() || player.getHealth() < pending.startHealth - 0.01f) {
                        finishCancel(pending, CancelReason.DAMAGE);
                        continue;
                    }
                }
                if (now >= pending.executeAtMillis) {
                    PENDING.remove(pending.playerId);
                    complete(pending, player);
                }
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel tick dei teletrasporti", e);
        }
    }

    // ------------------------------------------------------------------
    // Interni
    // ------------------------------------------------------------------

    private static boolean complete(PendingTeleport pending, ServerPlayer player) {
        try {
            if (pending.beforeTeleport != null && !pending.beforeTeleport.test(player)) {
                SoundService.error(player);
                return false;
            }
            TeleportDestination destination = pending.destination.get();
            if (destination == null) {
                notifyCancel(pending, CancelReason.DESTINATION_UNAVAILABLE);
                return false;
            }
            ServerLevel level = destination.resolveLevel(player.level().getServer());
            if (level == null) {
                notifyCancel(pending, CancelReason.DESTINATION_UNAVAILABLE);
                return false;
            }
            boolean teleported = player.teleportTo(level, destination.x(), destination.y(), destination.z(),
                    Set.of(), destination.yaw(), destination.pitch(), true);
            if (!teleported) {
                notifyCancel(pending, CancelReason.DESTINATION_UNAVAILABLE);
                return false;
            }
            ConfigManager.debug("Teleport: {} teletrasportato in {} ({}, {}, {}) [modulo={}]",
                    player.getGameProfile().name(), destination.dimensionString(),
                    destination.x(), destination.y(), destination.z(), pending.module.id());
            SoundService.teleportSuccess(player);
            if (pending.onSuccess != null) {
                pending.onSuccess.accept(player);
            }
            return true;
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nell'esecuzione del teletrasporto", e);
            return false;
        }
    }

    private static void finishCancel(PendingTeleport pending, CancelReason reason) {
        PENDING.remove(pending.playerId, pending);
        notifyCancel(pending, reason);
    }

    private static void notifyCancel(PendingTeleport pending, CancelReason reason) {
        // Al logout il player è offline: nessun messaggio/suono da inviare.
        if (reason == CancelReason.LOGOUT) {
            return;
        }
        try {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null && server.getPlayerList() != null) {
                ServerPlayer online = server.getPlayerList().getPlayer(pending.playerId);
                if (online != null) {
                    SoundService.teleportCancel(online);
                }
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel suono di annullamento teletrasporto", e);
        }
        if (pending.onCancel == null) {
            return;
        }
        try {
            pending.onCancel.accept(reason);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella notifica di annullamento teletrasporto", e);
        }
    }
}
