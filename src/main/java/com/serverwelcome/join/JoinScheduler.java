package com.serverwelcome.join;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Schedula un unico task ritardato al join ({@code welcome.delayTicks}) ed esegue
 * {@link JoinScheduler} -> {@link JoinPipeline} sul thread server.
 *
 * <p>Il task rilegge il player da {@code PlayerList} al momento dell'esecuzione:
 * se il player è uscito prima, il task viene semplicemente scartato. Al logout
 * il task pendente viene rimosso subito.</p>
 */
public final class JoinScheduler {
    private record PendingJoin(UUID playerId, String playerName, long scheduledAtTick, long dueTick, long sequence) {}

    private static final Map<UUID, PendingJoin> PENDING = new HashMap<>();
    private static long nextSequence = 0L;

    private JoinScheduler() {}

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }

        int delayTicks = Math.max(0, ServerWelcomeConfig.WELCOME_DELAY_TICKS.get());
        // delayTicks = 0 -> prossimo tick utile (mai nello stesso tick del join).
        int effectiveDelay = Math.max(1, delayTicks);
        long now = server.getTickCount();

        PendingJoin pending = new PendingJoin(
                player.getUUID(),
                player.getGameProfile().name(),
                now,
                now + effectiveDelay,
                nextSequence++);
        PENDING.put(player.getUUID(), pending);

        ServerWelcomeMod.LOGGER.info("Join di {}: pipeline schedulata tra {} tick (delayTicks={})",
                pending.playerName(), effectiveDelay, delayTicks);
        ConfigManager.debug("Join {}: uuid={}, dimension={}, pos={}",
                pending.playerName(),
                player.getUUID(),
                player.level().dimension().identifier(),
                player.blockPosition().toShortString());
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        PendingJoin removed = PENDING.remove(player.getUUID());
        if (removed != null) {
            ServerWelcomeMod.LOGGER.info("{} è uscito prima della pipeline join: task annullato", removed.playerName());
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();

        List<PendingJoin> due = null;
        for (PendingJoin pending : PENDING.values()) {
            if (pending.dueTick() <= now) {
                if (due == null) {
                    due = new ArrayList<>();
                }
                due.add(pending);
            }
        }
        if (due == null) {
            return;
        }

        due.sort(Comparator.comparingLong(PendingJoin::dueTick).thenComparingLong(PendingJoin::sequence));
        for (PendingJoin pending : due) {
            PENDING.remove(pending.playerId());
        }

        for (PendingJoin pending : due) {
            ServerPlayer player = server.getPlayerList().getPlayer(pending.playerId());
            if (player == null) {
                ConfigManager.debug("Join {}: player non più online al momento dell'esecuzione, pipeline ignorata",
                        pending.playerName());
                continue;
            }
            try {
                JoinPipeline.run(player, pending.dueTick() - pending.scheduledAtTick(), now - pending.scheduledAtTick());
            } catch (Throwable t) {
                ServerWelcomeMod.LOGGER.error("Errore nella pipeline join di {}", pending.playerName(), t);
            }
        }
    }

    /** Task attualmente in attesa (diagnostica/test). */
    public static int pendingCount() {
        return PENDING.size();
    }
}
