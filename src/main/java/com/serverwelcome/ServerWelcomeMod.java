package com.serverwelcome;

import com.mojang.logging.LogUtils;
import com.serverwelcome.broadcast.BroadcastManager;
import com.serverwelcome.clearlag.ClearLagManager;
import com.serverwelcome.command.ServerWelcomeCommands;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.interaction.InteractionManager;
import com.serverwelcome.join.JoinScheduler;
import com.serverwelcome.kit.KitManager;
import com.serverwelcome.login.LoginManager;
import com.serverwelcome.perms.PermissionAdvisor;
import com.serverwelcome.perms.PermissionNodes;
import com.serverwelcome.perms.RespawnSync;
import com.serverwelcome.perms.VanillaCommandPermissions;
import com.serverwelcome.player.PlayerManager;
import com.serverwelcome.prefix.PrefixManager;
import com.serverwelcome.spawn.SpawnManager;
import com.serverwelcome.teleport.TeleportService;
import com.serverwelcome.teleport.tpa.TpaManager;
import com.serverwelcome.update.UpdateNotifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Entry point della mod.
 *
 * <p>Mod solo lato server: {@code dist = Dist.DEDICATED_SERVER} fa sì che la classe
 * non venga caricata sul client. Non registrare payload di rete non-optional né
 * codice client (vedi {@code ARCHITETTURA_TECNICA.md}, sezione "Mod solo server").</p>
 */
@Mod(value = ServerWelcomeMod.MOD_ID, dist = Dist.DEDICATED_SERVER)
public class ServerWelcomeMod {
    public static final String MOD_ID = "serverwelcome";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ServerWelcomeMod(IEventBus modBus, ModContainer container) {
        // Config principale (serverwelcome-common.toml) gestita da FML.
        container.registerConfig(ModConfig.Type.COMMON, ServerWelcomeConfig.SPEC, ServerWelcomeConfig.FILE_NAME);
        modBus.addListener(ConfigManager::onConfigLoading);
        modBus.addListener(ConfigManager::onConfigReloading);

        // Gruppi interni (serverwelcome-groups.toml): crea il file predefinito se assente.
        ConfigManager.initialize();

        // Eventi di gioco (game bus).
        NeoForge.EVENT_BUS.addListener(JoinScheduler::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(JoinScheduler::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(JoinScheduler::onServerTick);
        NeoForge.EVENT_BUS.addListener(ServerWelcomeCommands::register);
        NeoForge.EVENT_BUS.addListener(PermissionNodes::onGatherNodes);
        NeoForge.EVENT_BUS.addListener(PrefixManager::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(PrefixManager::onTabListNameFormat);
        NeoForge.EVENT_BUS.addListener(PrefixManager::onNameFormat);
        NeoForge.EVENT_BUS.addListener(PrefixManager::onServerChat);
        NeoForge.EVENT_BUS.addListener(InteractionManager::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(InteractionManager::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(InteractionManager::onEntityInteractSpecific);
        NeoForge.EVENT_BUS.addListener(InteractionManager::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(InteractionManager::onAttackEntity);
        NeoForge.EVENT_BUS.addListener(EconomyManager::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(EconomyManager::onServerTick);
        NeoForge.EVENT_BUS.addListener(KitManager::onServerStarted);
        NeoForge.EVENT_BUS.addListener(TeleportService::onServerTick);
        NeoForge.EVENT_BUS.addListener(TeleportService::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(TpaManager::onServerTick);
        NeoForge.EVENT_BUS.addListener(TpaManager::onPlayerLoggedOut);
        // Player Management: playtime, volo/god (login, logout, tick, danni).
        NeoForge.EVENT_BUS.addListener(PlayerManager::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(PlayerManager::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(PlayerManager::onServerTick);
        NeoForge.EVENT_BUS.addListener(PlayerManager::onLivingIncomingDamage);
        // Messaggi automatici: timer a tick (invio a rotazione nei mondi selezionati).
        NeoForge.EVENT_BUS.addListener(BroadcastManager::onServerTickEvent);
        // Spawn del server: al join, con il modulo spawn attivo e lo spawn impostato, il player spawna allo spawn.
        NeoForge.EVENT_BUS.addListener(SpawnManager::onPlayerLoggedInEvent);
        // ClearLag: timer a tick (avviso con anticipo, pulizia periodica dei drop a terra).
        NeoForge.EVENT_BUS.addListener(ClearLagManager::onServerTickEvent);
        // Login: blocco dei player non autenticati (join/logout/tick).
        NeoForge.EVENT_BUS.addListener(LoginManager::onPlayerLoggedInEvent);
        NeoForge.EVENT_BUS.addListener(LoginManager::onPlayerLoggedOutEvent);
        NeoForge.EVENT_BUS.addListener(LoginManager::onServerTickEvent);
        NeoForge.EVENT_BUS.addListener(LoginManager::onServerStoppingEvent);
        // Suggerimenti permessi: all'avvio logga i plugin/mod del catalogo rilevati sul server.
        NeoForge.EVENT_BUS.addListener(PermissionAdvisor::onServerStarted);
        // Permessi dei comandi vanilla (minecraft.command.<comando>) gestiti dai gruppi interni.
        NeoForge.EVENT_BUS.addListener(VanillaCommandPermissions::onServerStarted);
        // Respawn: copia difensiva dei dati gruppo e refresh di prefisso/albero comandi.
        NeoForge.EVENT_BUS.addListener(RespawnSync::onPlayerClone);
        NeoForge.EVENT_BUS.addListener(RespawnSync::onPlayerRespawn);
        // Aggiornamenti: avviso automatico (una volta per avvio) ai soli admin, in inglese.
        NeoForge.EVENT_BUS.addListener(UpdateNotifier::onPlayerLoggedInEvent);

        LOGGER.info("Server Utils caricato (mod server-only: moduli, config, gruppi, prefisso, dialog, restrizioni, economia, kit, teleportazione, player management e messaggi automatici pronti).");
    }
}
