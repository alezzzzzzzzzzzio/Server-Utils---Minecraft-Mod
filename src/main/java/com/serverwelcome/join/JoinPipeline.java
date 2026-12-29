package com.serverwelcome.join;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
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
        // Fase 3: applicazione/aggiornamento del prefisso.
        // Fase 4: invio del dialog di benvenuto.
        ConfigManager.debug("Join {}: nessuna azione di gioco in Fase 1 (scheletro pipeline)", name);
    }
}
