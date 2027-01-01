package com.serverwelcome;

import com.serverwelcome.broadcast.BroadcastManager;
import com.serverwelcome.clearlag.ClearLagManager;
import com.serverwelcome.command.ServerWelcomeCommands;
import com.serverwelcome.compat.ServerContext;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.interaction.InteractionManager;
import com.serverwelcome.join.JoinScheduler;
import com.serverwelcome.kit.KitManager;
import com.serverwelcome.login.LoginManager;
import com.serverwelcome.perms.FabricPermissionBridge;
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
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point della mod (Fabric, solo lato server: {@code environment = "server"} in
 * {@code fabric.mod.json}).
 *
 * <p>Stessa struttura della versione NeoForge: all'avvio legge moduli, gruppi, warp e la
 * configurazione principale ({@link ConfigManager#initialize()}); registra comandi
 * ({@link CommandRegistrationCallback}), eventi di ciclo di vita del server, tick, join,
 * logout, morte e danno in arrivo (equivalente di {@code ServerTickEvent.Post},
 * {@code PlayerEvent.PlayerLoggedInEvent/PlayerLoggedOutEvent}, {@code LivingDeathEvent},
 * {@code LivingIncomingDamageEvent}), e i callback delle restrizioni di interazione.</p>
 *
 * <p>Nessuna registrazione lato client e nessun payload di rete: un client Fabric senza
 * questa mod può connettersi al server.</p>
 */
public class ServerWelcomeMod implements ModInitializer {
    public static final String MOD_ID = "serverwelcome";
    public static final Logger LOGGER = LoggerFactory.getLogger("ServerWelcomeMod");

    @Override
    public void onInitialize() {
        // Registra l'allegato persistente dei player PRIMA di qualsiasi caricamento playerdata
        // (altrimenti Fabric Data Attachment non riconosce l'id e scarta i dati salvati).
        com.serverwelcome.perms.InternalGroups.register();
        // Bridge fabric-permissions-api: i permessi dei gruppi interni (es. worldedit.*) valgono anche per WorldEdit e gli altri mod che usano l'API.
        FabricPermissionBridge.register();
        // Respawn: copia esplicita dei dati gruppo, refresh prefisso e albero comandi.
        RespawnSync.register();

        // Config principale (serverwelcome-common.toml), moduli, gruppi e warp.
        ConfigManager.initialize();
        PermissionNodes.logAvailable();

        // Ciclo di vita del server: server corrente + caricamento kit (richiede i registri del server).
        ServerLifecycleEvents.SERVER_STARTING.register(ServerContext::setCurrent);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ServerContext.setCurrent(server);
            KitManager.onServerStarted(server);
            PermissionAdvisor.logDetected();
            VanillaCommandPermissions.apply(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(LoginManager::onServerStopping);
        ServerLifecycleEvents.SERVER_STOPPED.register(ServerContext::clear);

        // Comandi: /utils (alias /serverutils, /serverwelcome), /balance, /serverkits, homes/warps/tpa, /shop, Player Management.
        CommandRegistrationCallback.EVENT.register(ServerWelcomeCommands::register);

        // Join/logout: stessa sequenza della versione NeoForge (scheduler join, prefisso, teleporti, TPA, Player Management).
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.player;
            JoinScheduler.onPlayerLoggedIn(player);
            SpawnManager.onPlayerLoggedIn(player);
            PlayerManager.onPlayerLoggedIn(player);
            LoginManager.onPlayerJoined(player);
            UpdateNotifier.onPlayerLoggedIn(player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.player;
            JoinScheduler.onPlayerLoggedOut(player);
            PrefixManager.onPlayerLoggedOut(player);
            TeleportService.onPlayerLoggedOut(player);
            TpaManager.onPlayerLoggedOut(player);
            PlayerManager.onPlayerLoggedOut(player);
            LoginManager.onPlayerLoggedOut(player);
        });

        // Tick server: hot reload config, coda join, economia (tempo giocato), teletrasporti, TPA, Player Management (playtime/volo), messaggi automatici.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ConfigManager.onServerTick(server);
            JoinScheduler.onServerTick(server);
            EconomyManager.onServerTick(server);
            TeleportService.onServerTick(server);
            TpaManager.onServerTick(server);
            PlayerManager.onServerTick(server);
            BroadcastManager.onServerTick(server);
            ClearLagManager.onServerTick(server);
            LoginManager.onServerTick(server);
        });

        // Economia: ricompensa kill (equivale a LivingDeathEvent).
        ServerLivingEntityEvents.AFTER_DEATH.register(EconomyManager::onLivingDeath);
        // Player Management: god e niente danno da caduta con /fly attivo (equivale a LivingIncomingDamageEvent).
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(PlayerManager::allowDamage);

        // Restrizioni di interazione survival (equivale a PlayerInteractEvent / BlockEvent.BreakEvent / AttackEntityEvent).
        InteractionManager.register();

        LOGGER.info("Server Utils caricato (mod server-only: moduli, config, gruppi, prefisso, dialog, restrizioni, economia, kit, teleportazione, player management e messaggi automatici pronti).");
    }
}
