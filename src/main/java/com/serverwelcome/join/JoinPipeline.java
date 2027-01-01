package com.serverwelcome.join;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.dialog.WelcomeDialog;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.kit.KitManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.InternalGroups;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.prefix.PrefixManager;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sequenza eseguita al join dopo {@code welcome.delayTicks}:
 * gruppo interno (Fase 2) -> prefisso (Fase 3) -> dialog di benvenuto (Fase 4) ->
 * saldo iniziale -> riscatto automatico dei kit del primo join.
 *
 * <p>Ogni fase controlla {@link ModuleManager#isActive(ModuleId)}: se il modulo è
 * disattivato (o il flag {@code enabled} della sua sezione di config è false) la fase
 * viene saltata senza errori.</p>
 */
public final class JoinPipeline {
    private JoinPipeline() {}

    public static void run(ServerPlayer player, long requestedDelayTicks, long actualDelayTicks) {
        String name = player.getGameProfile().name();
        // Stato di primo ingresso rilevato prima della fase permessi, che marca serverwelcome:initialized.
        boolean alreadyInitialized = InternalGroups.isInitialized(player);
        ServerWelcomeMod.LOGGER.info("Pipeline join eseguita per {} (attesa {} tick, richiesti {})",
                name, actualDelayTicks, requestedDelayTicks);

        if (ConfigManager.isDebug()) {
            ConfigManager.debug("Join {}: welcome={}, prefix={} (mode={}), perms={} (defaultGroup={}), interaction={}, economy={}, kits={}",
                    name,
                    ModuleManager.isActive(ModuleId.WELCOME),
                    ModuleManager.isActive(ModuleId.PREFIX),
                    ServerWelcomeConfig.PREFIX_MODE.get(),
                    ModuleManager.isActive(ModuleId.PERMS),
                    ServerWelcomeConfig.PERMS_DEFAULT_GROUP.get(),
                    ModuleManager.isActive(ModuleId.INTERACTION),
                    ModuleManager.isActive(ModuleId.ECONOMY),
                    ModuleManager.isActive(ModuleId.KITS));
        }

        // Fase 2: assegnazione del gruppo interno (serverwelcome:group / serverwelcome:initialized).
        if (ModuleManager.isActive(ModuleId.PERMS)) {
            PermissionManager.applyOnJoin(player);
        } else {
            ConfigManager.debug("Join {}: modulo perms non attivo, gruppo interno non valutato", name);
        }

        if (ConfigManager.isDebug()) {
            // Verifica dei fallback di autorizzazione (gruppo interno -> OP level 2 -> PermissionAPI).
            ConfigManager.debug("Join {}: permessi effettivi -> admin={}, bypassInteraction={}",
                    name, PermissionManager.canAdmin(player), PermissionManager.canBypassInteraction(player));
        }

        // Fase 3: applicazione del prefisso (usa il gruppo assegnato sopra per {rank}).
        if (ModuleManager.isActive(ModuleId.PREFIX)) {
            PrefixManager.applyOnJoin(player);
        } else {
            ConfigManager.debug("Join {}: modulo prefix non attivo, prefisso non applicato", name);
        }

        // Fase 4: invio del dialog di benvenuto.
        if (ModuleManager.isActive(ModuleId.WELCOME)) {
            WelcomeDialog.sendOnJoin(player);
        } else {
            ConfigManager.debug("Join {}: modulo welcome non attivo, dialog non inviato", name);
        }

        // Economia: saldo iniziale al primo join (economy.startingBalance, se il modulo economia è attivo).
        if (ModuleManager.isActive(ModuleId.ECONOMY)) {
            EconomyManager.applyOnJoin(player);
        }

        // Kit: riscatto automatico dei kit con firstJoin=true al primo join del player.
        if (ModuleManager.isActive(ModuleId.KITS)) {
            KitManager.applyOnJoin(player, alreadyInitialized);
        } else {
            ConfigManager.debug("Join {}: modulo kits non attivo, kit del primo join non riscattati", name);
        }
    }
}
