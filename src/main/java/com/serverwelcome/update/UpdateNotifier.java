package com.serverwelcome.update;

import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Avviso automatico di una nuova release di Server Utils, inviato <b>solo agli admin</b>
 * e <b>sempre in inglese</b> (indipendentemente dalla lingua del client).
 *
 * <p>Il controllo GitHub e' bloccante e puo' richiedere qualche secondo: parte in un
 * thread daemon al primo accesso di un admin (una sola volta per avvio del server) e il
 * risultato viene riutilizzato per gli admin che entrano in seguito. L'invio dei
 * messaggi e' sempre schedulato sul thread del server. In caso di errore di rete il
 * controllo automatico non ripete la richiesta; resta disponibile il comando
 * {@code /utils update check}.</p>
 */
public final class UpdateNotifier {
    private static final AtomicBoolean CHECK_STARTED = new AtomicBoolean(false);
    private static volatile UpdateCore.Result cachedResult;

    private UpdateNotifier() {}

    /** Listener NeoForge per {@code PlayerEvent.PlayerLoggedInEvent}. */
    public static void onPlayerLoggedInEvent(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            onPlayerLoggedIn(player);
        }
    }

    /** Da chiamare al join di ogni player: filtra internamente gli admin. */
    public static void onPlayerLoggedIn(ServerPlayer player) {
        if (player == null || !PermissionManager.canAdmin(player)) {
            return;
        }
        UpdateCore.Result result = cachedResult;
        if (result != null && result.status() == UpdateCore.Status.CHECK_AVAILABLE) {
            send(player, result);
            return;
        }
        startCheckOnce(player.level().getServer());
    }

    private static void startCheckOnce(MinecraftServer server) {
        if (server == null || !CHECK_STARTED.compareAndSet(false, true)) {
            return;
        }
        Thread thread = new Thread(() -> {
            UpdateCore.Result result;
            try {
                result = UpdateManager.update(true);
            } catch (RuntimeException e) {
                // Il comando manuale resta disponibile; l'avviso automatico non ripete.
                return;
            }
            cachedResult = result;
            if (result.status() != UpdateCore.Status.CHECK_AVAILABLE) {
                return;
            }
            server.execute(() -> {
                for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                    if (PermissionManager.canAdmin(online)) {
                        send(online, result);
                    }
                }
            });
        }, "ServerUtils-UpdateNotify");
        thread.setDaemon(true);
        thread.start();
    }

    private static void send(ServerPlayer player, UpdateCore.Result result) {
        String body = Messages.tr(Lang.EN, "update.admin.available",
                result.latestVersion(), result.currentVersion());
        Component message = Component.literal("[Server Utils] ")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(body).withStyle(ChatFormatting.GOLD));
        player.sendSystemMessage(message);
    }
}
