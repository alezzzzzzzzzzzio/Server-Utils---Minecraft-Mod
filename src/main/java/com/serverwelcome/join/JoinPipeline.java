package com.serverwelcome.join;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.dialog.WelcomeDialog;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.prefix.PrefixManager;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sequenza eseguita al join dopo {@code welcome.delayTicks}:
 * gruppo interno (Fase 2) -> prefisso (Fase 3) -> dialog di benvenuto (Fase 4).
 */
public final class JoinPipeline {
    private JoinPipeline() {}

    public static void run(ServerPlayer player, long requestedDelayTicks, long actualDelayTicks) {
        String name = player.getGameProfile().name();
        ServerWelcomeMod.LOGGER.info("Pipeline join eseguita per {} (attesa {} tick, richiesti {})",
                name, actualDelayTicks, requestedDelayTicks);

        if (ConfigManager.isDebug()) {
            ConfigManager.debug("Join {}: welcome={}, prefix={} (mode={}), perms={} (defaultGroup={}), interaction={}",
                    name,
                    ServerWelcomeConfig.WELCOME_ENABLED.get(),
                    ServerWelcomeConfig.PREFIX_ENABLED.get(),
                    ServerWelcomeConfig.PREFIX_MODE.get(),
                    ServerWelcomeConfig.PERMS_ENABLED.get(),
                    ServerWelcomeConfig.PERMS_DEFAULT_GROUP.get(),
                    ServerWelcomeConfig.INTERACTION_ENABLED.get());
        }

        // Fase 2: assegnazione del gruppo interno (serverwelcome:group / serverwelcome:initialized).
        if (ServerWelcomeConfig.PERMS_ENABLED.get()) {
            PermissionManager.applyOnJoin(player);
        } else {
            ConfigManager.debug("Join {}: perms.enabled=false, gruppo interno non valutato", name);
        }

        if (ConfigManager.isDebug()) {
            // Verifica dei fallback di autorizzazione (gruppo interno -> OP level 2 -> PermissionAPI).
            ConfigManager.debug("Join {}: permessi effettivi -> admin={}, bypassInteraction={}",
                    name, PermissionManager.canAdmin(player), PermissionManager.canBypassInteraction(player));
        }

        // Fase 3: applicazione del prefisso (usa il gruppo assegnato sopra per {rank}).
        if (ServerWelcomeConfig.PREFIX_ENABLED.get()) {
            PrefixManager.applyOnJoin(player);
        } else {
            ConfigManager.debug("Join {}: prefix.enabled=false, prefisso non applicato", name);
        }

        // Fase 4: invio del dialog di benvenuto.
        if (ServerWelcomeConfig.WELCOME_ENABLED.get()) {
            WelcomeDialog.sendOnJoin(player);
        } else {
            ConfigManager.debug("Join {}: welcome.enabled=false, dialog non inviato", name);
        }

        // Economia: saldo iniziale al primo join (economy.startingBalance, se economy.enabled).
        if (ServerWelcomeConfig.ECONOMY_ENABLED.get()) {
            EconomyManager.applyOnJoin(player);
        }
    }
}
