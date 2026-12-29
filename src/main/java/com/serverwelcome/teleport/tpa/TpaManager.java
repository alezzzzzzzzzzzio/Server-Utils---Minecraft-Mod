package com.serverwelcome.teleport.tpa;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.economy.PurchaseResult;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.InternalGroups;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.teleport.TeleportDestination;
import com.serverwelcome.teleport.TeleportService;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Sottomodulo TPA: richieste di teletrasporto tra player.
 *
 * <p><b>Flusso</b>: {@code /tpa <player>} crea una richiesta (una sola in uscita per
 * player, scadenza configurabile); il destinatario riceve la notifica e può accettare
 * ({@code /tpaccept}) o rifiutare ({@code /tpdeny}); il richiedente può annullare
 * ({@code /tpcancel}). All'accettazione il richiedente attende il delay configurato
 * (annullabile su movimento/danno/logout secondo config) e viene teletrasportato nella
 * posizione corrente del destinatario; al successo parte il cooldown del richiedente.</p>
 *
 * <p><b>Dati</b> (in {@code PlayerPersisted}): {@code serverwelcome:tpa:unlocked}
 * (sblocco permanente, usato quando {@code defaultAvailable=false}) e
 * {@code serverwelcome:tpa:cooldown_upgrades} (numero di potenziamenti del cooldown
 * acquistati). Richieste e cooldown attivi sono in memoria (transitori).</p>
 *
 * <p><b>Negozio</b>: sblocco ({@code tpa_unlock}) e potenziamenti del cooldown
 * ({@code tpa_cooldown}, costo crescente, riduzione di {@code cooldownUpgradeStepSeconds}
 * fino a {@code minCooldownSeconds} o {@code maxCooldownUpgrades}).</p>
 */
public final class TpaManager {
    public static final String KEY_UNLOCKED = "serverwelcome:tpa:unlocked";
    public static final String KEY_COOLDOWN_UPGRADES = "serverwelcome:tpa:cooldown_upgrades";

    public record TpaRequest(UUID sender, UUID target, long createdAtMillis, long expiresAtMillis) {}

    private static final Map<UUID, TpaRequest> OUTGOING = new LinkedHashMap<>();
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();

    private TpaManager() {}

    // ------------------------------------------------------------------
    // Accesso, cooldown e potenziamenti
    // ------------------------------------------------------------------

    public static boolean isUnlocked(ServerPlayer player) {
        return InternalGroups.persistedData(player)
                .map(tag -> tag.getBooleanOr(KEY_UNLOCKED, false))
                .orElse(false);
    }

    public static int cooldownUpgrades(ServerPlayer player) {
        return Math.max(0, InternalGroups.persistedData(player)
                .map(tag -> tag.getIntOr(KEY_COOLDOWN_UPGRADES, 0))
                .orElse(0));
    }

    /** {@code true} se il player può usare il TPA (modulo attivo e accesso presente). */
    public static boolean hasAccess(ServerPlayer player) {
        if (!ModuleManager.isActive(ModuleId.TPA)) {
            return false;
        }
        return ServerWelcomeConfig.TPA_DEFAULT_AVAILABLE.get() || isUnlocked(player);
    }

    /** {@code true} se il player deve ancora sbloccare il TPA. */
    public static boolean needsUnlock(ServerPlayer player) {
        return ModuleManager.isActive(ModuleId.TPA)
                && !ServerWelcomeConfig.TPA_DEFAULT_AVAILABLE.get()
                && !isUnlocked(player);
    }

    public static int baseCooldownSeconds() {
        return Math.max(0, ServerWelcomeConfig.TPA_BASE_COOLDOWN_SECONDS.get());
    }

    /** Cooldown minimo effettivo (limitato al cooldown base). */
    public static int floorCooldownSeconds() {
        return Math.min(baseCooldownSeconds(), Math.max(0, ServerWelcomeConfig.TPA_MIN_COOLDOWN_SECONDS.get()));
    }

    /** Cooldown effettivo del player in base ai potenziamenti acquistati. */
    public static int effectiveCooldownSeconds(ServerPlayer player) {
        int base = baseCooldownSeconds();
        int floor = floorCooldownSeconds();
        long reduction = (long) cooldownUpgrades(player) * Math.max(0, ServerWelcomeConfig.TPA_COOLDOWN_UPGRADE_STEP_SECONDS.get());
        return (int) Math.max(floor, base - reduction);
    }

    /** Cooldown che il player avrebbe dopo un ulteriore potenziamento. */
    public static int nextCooldownSeconds(ServerPlayer player) {
        int base = baseCooldownSeconds();
        int floor = floorCooldownSeconds();
        long reduction = (long) (cooldownUpgrades(player) + 1) * Math.max(0, ServerWelcomeConfig.TPA_COOLDOWN_UPGRADE_STEP_SECONDS.get());
        return (int) Math.max(floor, base - reduction);
    }

    /** {@code true} se il player può acquistare un potenziamento del cooldown. */
    public static boolean canUpgradeCooldown(ServerPlayer player) {
        if (!ModuleManager.isActive(ModuleId.TPA) || !hasAccess(player)) {
            return false;
        }
        int maxUpgrades = Math.max(0, ServerWelcomeConfig.TPA_MAX_COOLDOWN_UPGRADES.get());
        if (cooldownUpgrades(player) >= maxUpgrades) {
            return false;
        }
        if (ServerWelcomeConfig.TPA_COOLDOWN_UPGRADE_STEP_SECONDS.get() <= 0) {
            return false;
        }
        return effectiveCooldownSeconds(player) > floorCooldownSeconds();
    }

    public static double unlockCost() {
        return EconomyManager.normalize(ServerWelcomeConfig.TPA_UNLOCK_COST.get());
    }

    /** Costo del prossimo potenziamento del cooldown (cresce con i potenziamenti acquistati). */
    public static double nextUpgradeCost(ServerPlayer player) {
        double base = ServerWelcomeConfig.TPA_COOLDOWN_UPGRADE_COST.get();
        double step = ServerWelcomeConfig.TPA_COOLDOWN_UPGRADE_COST_STEP.get();
        return EconomyManager.normalize(base + step * cooldownUpgrades(player));
    }

    public static long cooldownRemainingSeconds(ServerPlayer player) {
        Long until = COOLDOWN_UNTIL.get(player.getUUID());
        if (until == null) {
            return 0;
        }
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0) {
            COOLDOWN_UNTIL.remove(player.getUUID());
            return 0;
        }
        return (remaining + 999) / 1000;
    }

    // ------------------------------------------------------------------
    // Acquisti nel negozio
    // ------------------------------------------------------------------

    /** Acquista lo sblocco permanente del TPA. */
    public static synchronized PurchaseResult purchaseUnlock(ServerPlayer player) {
        double price = unlockCost();
        double balance = EconomyManager.getBalance(player);
        if (!ModuleManager.isActive(ModuleId.TPA)) {
            return PurchaseResult.error(PurchaseResult.Status.MODULE_DISABLED, price, balance);
        }
        if (!needsUnlock(player)) {
            return PurchaseResult.error(PurchaseResult.Status.ALREADY_OWNED, price, balance);
        }
        if (price > 0.0) {
            if (!ModuleManager.isActive(ModuleId.ECONOMY)) {
                return PurchaseResult.error(PurchaseResult.Status.ECONOMY_DISABLED, price, balance);
            }
            if (balance < price) {
                return PurchaseResult.error(PurchaseResult.Status.INSUFFICIENT, price, balance);
            }
            balance = EconomyManager.addBalance(player, -price);
        }
        InternalGroups.persistedDataOrCreate(player).putBoolean(KEY_UNLOCKED, true);
        ServerWelcomeMod.LOGGER.info("TPA: {} ha sbloccato il TPA per {} (saldo {})",
                player.getGameProfile().name(), EconomyManager.format(price), EconomyManager.format(balance));
        return PurchaseResult.of(PurchaseResult.Status.OK, price, balance);
    }

    /** Acquista un potenziamento permanente del cooldown TPA. */
    public static synchronized PurchaseResult purchaseCooldownUpgrade(ServerPlayer player) {
        double price = nextUpgradeCost(player);
        double balance = EconomyManager.getBalance(player);
        if (!ModuleManager.isActive(ModuleId.TPA)) {
            return PurchaseResult.error(PurchaseResult.Status.MODULE_DISABLED, price, balance);
        }
        if (!hasAccess(player)) {
            return PurchaseResult.error(PurchaseResult.Status.NO_ACCESS, price, balance);
        }
        if (!canUpgradeCooldown(player)) {
            return PurchaseResult.error(PurchaseResult.Status.MAX_REACHED, price, balance);
        }
        if (price > 0.0) {
            if (!ModuleManager.isActive(ModuleId.ECONOMY)) {
                return PurchaseResult.error(PurchaseResult.Status.ECONOMY_DISABLED, price, balance);
            }
            if (balance < price) {
                return PurchaseResult.error(PurchaseResult.Status.INSUFFICIENT, price, balance);
            }
            balance = EconomyManager.addBalance(player, -price);
        }
        int next = cooldownUpgrades(player) + 1;
        InternalGroups.persistedDataOrCreate(player).putInt(KEY_COOLDOWN_UPGRADES, next);
        ServerWelcomeMod.LOGGER.info("TPA: {} ha acquistato il potenziamento cooldown #{} per {} (cooldown ora {}s, saldo {})",
                player.getGameProfile().name(), next, EconomyManager.format(price), effectiveCooldownSeconds(player),
                EconomyManager.format(balance));
        return PurchaseResult.of(PurchaseResult.Status.OK, price, balance);
    }

    // ------------------------------------------------------------------
    // Richieste: invio, accettazione, rifiuto, annullamento
    // ------------------------------------------------------------------

    /** Invia una richiesta TPA da {@code sender} a {@code target}. */
    public static boolean sendRequest(ServerPlayer sender, ServerPlayer target) {
        MinecraftServer server = sender.level().getServer();
        if (server == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        purgeExpired(server, now);
        if (!ModuleManager.isActive(ModuleId.TPA)) {
            msg(sender, ChatFormatting.RED, "common.moduleDisabled");
            SoundService.error(sender);
            return false;
        }
        if (sender.getUUID().equals(target.getUUID())) {
            msg(sender, ChatFormatting.RED, "tpa.err.self");
            SoundService.error(sender);
            return false;
        }
        if (!hasAccess(sender)) {
            msg(sender, ChatFormatting.YELLOW, "tpa.err.locked");
            SoundService.error(sender);
            return false;
        }
        long remaining = cooldownRemainingSeconds(sender);
        if (remaining > 0) {
            msg(sender, ChatFormatting.YELLOW, "tpa.err.cooldown", String.valueOf(remaining));
            SoundService.error(sender);
            return false;
        }
        TpaRequest existing = OUTGOING.get(sender.getUUID());
        if (existing != null) {
            String existingTarget = nameOf(server, existing.target());
            msg(sender, ChatFormatting.YELLOW, "tpa.err.alreadyOutgoing", existingTarget);
            SoundService.error(sender);
            return false;
        }
        int expireSeconds = Math.max(1, ServerWelcomeConfig.TPA_REQUEST_EXPIRE_SECONDS.get());
        TpaRequest request = new TpaRequest(sender.getUUID(), target.getUUID(), now, now + expireSeconds * 1000L);
        OUTGOING.put(sender.getUUID(), request);
        String senderName = sender.getGameProfile().name();
        String targetName = target.getGameProfile().name();
        msg(sender, ChatFormatting.GREEN, "tpa.request.sent", targetName, String.valueOf(expireSeconds));
        msg(target, ChatFormatting.AQUA, "tpa.request.received", senderName, String.valueOf(expireSeconds));
        SoundService.requestSent(sender);
        SoundService.requestReceived(target);
        ConfigManager.debug("TPA: {} ha inviato una richiesta a {} (scade tra {}s)", senderName, targetName, expireSeconds);
        return true;
    }

    /** Accetta una richiesta in arrivo (da {@code requestedSender} o l'ultima ricevuta). */
    public static boolean acceptRequest(ServerPlayer target, ServerPlayer requestedSender) {
        MinecraftServer server = target.level().getServer();
        if (server == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        purgeExpired(server, now);
        if (!ModuleManager.isActive(ModuleId.TPA)) {
            msg(target, ChatFormatting.RED, "common.moduleDisabled");
            SoundService.error(target);
            return false;
        }
        TpaRequest request = findIncoming(server, target, requestedSender, now);
        if (request == null) {
            if (requestedSender != null) {
                msg(target, ChatFormatting.YELLOW, "tpa.err.noIncomingFrom", requestedSender.getGameProfile().name());
            } else {
                msg(target, ChatFormatting.YELLOW, "tpa.err.noIncoming");
            }
            SoundService.error(target);
            return false;
        }
        OUTGOING.remove(request.sender(), request);
        String senderName = nameOf(server, request.sender());
        ServerPlayer sender = server.getPlayerList().getPlayer(request.sender());
        if (sender == null) {
            msg(target, ChatFormatting.RED, "tpa.err.senderOffline", senderName);
            SoundService.error(target);
            return false;
        }
        if (!hasAccess(sender)) {
            msg(target, ChatFormatting.YELLOW, "tpa.err.senderLocked", senderName);
            SoundService.error(target);
            return false;
        }
        long remaining = cooldownRemainingSeconds(sender);
        if (remaining > 0) {
            msg(target, ChatFormatting.YELLOW, "tpa.err.senderCooldown", senderName, String.valueOf(remaining));
            SoundService.error(target);
            return false;
        }

        String targetName = target.getGameProfile().name();
        int delay = Math.max(0, ServerWelcomeConfig.TPA_TELEPORT_DELAY_SECONDS.get());
        TeleportService.CancelPolicy policy = new TeleportService.CancelPolicy(
                ServerWelcomeConfig.TPA_CANCEL_ON_MOVE.get(),
                ServerWelcomeConfig.TPA_CANCEL_ON_DAMAGE.get(),
                ServerWelcomeConfig.TPA_CANCEL_ON_LOGOUT.get());
        boolean started = TeleportService.start(sender, ModuleId.TPA,
                () -> {
                    // Posizione corrente del destinatario al momento del teletrasporto.
                    ServerPlayer currentTarget = server.getPlayerList().getPlayer(target.getUUID());
                    return currentTarget == null ? null : TeleportDestination.of(currentTarget);
                },
                delay, policy, null,
                teleported -> {
                    int cooldown = effectiveCooldownSeconds(teleported);
                    if (cooldown > 0) {
                        COOLDOWN_UNTIL.put(teleported.getUUID(), System.currentTimeMillis() + cooldown * 1000L);
                    }
                    String teleportedName = teleported.getGameProfile().name();
                    msg(teleported, ChatFormatting.GREEN, "tpa.teleport.success", targetName, String.valueOf(cooldown));
                    ServerPlayer currentTarget = server.getPlayerList().getPlayer(target.getUUID());
                    if (currentTarget != null) {
                        msg(currentTarget, ChatFormatting.GREEN, "tpa.teleport.successTarget", teleportedName);
                    }
                    ServerWelcomeMod.LOGGER.info("TPA: {} teletrasportato da {} (cooldown {}s)", teleportedName,
                            targetName, cooldown);
                },
                reason -> {
                    msg(sender, ChatFormatting.YELLOW, tpaCancelKey(reason), targetName);
                    if (reason != TeleportService.CancelReason.DESTINATION_UNAVAILABLE) {
                        ServerPlayer currentTarget = server.getPlayerList().getPlayer(target.getUUID());
                        if (currentTarget != null) {
                            msg(currentTarget, ChatFormatting.GRAY, "tpa.teleport.cancelledTarget", senderName);
                        }
                    }
                });
        if (!started) {
            return false;
        }
        if (delay > 0) {
            msg(target, ChatFormatting.GREEN, "tpa.teleport.acceptTarget", senderName, String.valueOf(delay));
            msg(sender, ChatFormatting.GRAY, "tpa.teleport.delayed", targetName, String.valueOf(delay));
            SoundService.accepted(target);
        }
        ConfigManager.debug("TPA: {} ha accettato la richiesta di {} (delay={}s)", targetName, senderName, delay);
        return true;
    }

    /** Rifiuta una richiesta in arrivo (da {@code requestedSender} o l'ultima ricevuta). */
    public static boolean denyRequest(ServerPlayer target, ServerPlayer requestedSender) {
        MinecraftServer server = target.level().getServer();
        if (server == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        purgeExpired(server, now);
        if (!ModuleManager.isActive(ModuleId.TPA)) {
            msg(target, ChatFormatting.RED, "common.moduleDisabled");
            SoundService.error(target);
            return false;
        }
        TpaRequest request = findIncoming(server, target, requestedSender, now);
        if (request == null) {
            if (requestedSender != null) {
                msg(target, ChatFormatting.YELLOW, "tpa.err.noIncomingFrom", requestedSender.getGameProfile().name());
            } else {
                msg(target, ChatFormatting.YELLOW, "tpa.err.noIncoming");
            }
            SoundService.error(target);
            return false;
        }
        OUTGOING.remove(request.sender(), request);
        String senderName = nameOf(server, request.sender());
        String targetName = target.getGameProfile().name();
        msg(target, ChatFormatting.GREEN, "tpa.denied.target", senderName);
        SoundService.denied(target);
        ServerPlayer sender = server.getPlayerList().getPlayer(request.sender());
        if (sender != null) {
            msg(sender, ChatFormatting.YELLOW, "tpa.denied.sender", targetName);
            SoundService.denied(sender);
        }
        ConfigManager.debug("TPA: {} ha rifiutato la richiesta di {}", targetName, senderName);
        return true;
    }

    /** Annulla la richiesta in uscita o il teletrasporto TPA in corso del player. */
    public static boolean cancelOutgoing(ServerPlayer sender) {
        MinecraftServer server = sender.level().getServer();
        if (server == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        purgeExpired(server, now);
        TpaRequest request = OUTGOING.remove(sender.getUUID());
        if (request != null) {
            msg(sender, ChatFormatting.GREEN, "tpa.cancel.request", nameOf(server, request.target()));
            SoundService.cancel(sender);
            ConfigManager.debug("TPA: {} ha annullato la richiesta in uscita", sender.getGameProfile().name());
            return true;
        }
        if (TeleportService.cancel(sender, ModuleId.TPA)) {
            msg(sender, ChatFormatting.GREEN, "tpa.cancel.teleport");
            SoundService.cancel(sender);
            ConfigManager.debug("TPA: {} ha annullato il teletrasporto in corso", sender.getGameProfile().name());
            return true;
        }
        msg(sender, ChatFormatting.YELLOW, "tpa.err.nothingToCancel");
        SoundService.error(sender);
        return false;
    }

    // ------------------------------------------------------------------
    // Eventi e pulizia
    // ------------------------------------------------------------------

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer player)) {
                return;
            }
            MinecraftServer server = player.level().getServer();
            UUID id = player.getUUID();
            List<TpaRequest> removed = new ArrayList<>();
            Iterator<Map.Entry<UUID, TpaRequest>> iterator = OUTGOING.entrySet().iterator();
            while (iterator.hasNext()) {
                TpaRequest request = iterator.next().getValue();
                if (request.sender().equals(id) || request.target().equals(id)) {
                    iterator.remove();
                    removed.add(request);
                }
            }
            if (server == null || removed.isEmpty()) {
                return;
            }
            String loggedOutName = player.getGameProfile().name();
            for (TpaRequest request : removed) {
                UUID otherId = request.sender().equals(id) ? request.target() : request.sender();
                ServerPlayer other = server.getPlayerList().getPlayer(otherId);
                if (other != null) {
                    msg(other, ChatFormatting.YELLOW, "tpa.request.cancelledOffline", loggedOutName);
                    SoundService.cancel(other);
                }
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel cleanup delle richieste TPA al logout", e);
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        try {
            if (!ModuleManager.isActive(ModuleId.TPA)) {
                if (!OUTGOING.isEmpty()) {
                    OUTGOING.clear();
                }
                return;
            }
            if (OUTGOING.isEmpty()) {
                return;
            }
            MinecraftServer server = event.getServer();
            if (server == null) {
                return;
            }
            purgeExpired(server, System.currentTimeMillis());
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel tick delle richieste TPA", e);
        }
    }

    // ------------------------------------------------------------------
    // Interni
    // ------------------------------------------------------------------

    private static void purgeExpired(MinecraftServer server, long now) {
        if (OUTGOING.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, TpaRequest>> iterator = OUTGOING.entrySet().iterator();
        List<TpaRequest> expired = new ArrayList<>();
        while (iterator.hasNext()) {
            TpaRequest request = iterator.next().getValue();
            if (now >= request.expiresAtMillis()) {
                iterator.remove();
                expired.add(request);
            }
        }
        for (TpaRequest request : expired) {
            ServerPlayer sender = server.getPlayerList().getPlayer(request.sender());
            if (sender != null) {
                msg(sender, ChatFormatting.YELLOW, "tpa.request.expired", nameOf(server, request.target()));
                SoundService.cancel(sender);
            }
            ConfigManager.debug("TPA: richiesta di {} a {} scaduta", nameOf(server, request.sender()),
                    nameOf(server, request.target()));
        }
    }

    private static TpaRequest findIncoming(MinecraftServer server, ServerPlayer target, ServerPlayer requestedSender,
            long now) {
        if (requestedSender != null) {
            TpaRequest request = OUTGOING.get(requestedSender.getUUID());
            if (request != null && request.target().equals(target.getUUID()) && request.expiresAtMillis() > now) {
                return request;
            }
            return null;
        }
        TpaRequest latest = null;
        for (TpaRequest request : OUTGOING.values()) {
            if (request.target().equals(target.getUUID()) && request.expiresAtMillis() > now) {
                if (latest == null || request.createdAtMillis() > latest.createdAtMillis()) {
                    latest = request;
                }
            }
        }
        return latest;
    }

    private static String nameOf(MinecraftServer server, UUID id) {
        if (server == null || server.getPlayerList() == null) {
            return "?";
        }
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        return player == null ? "?" : player.getGameProfile().name();
    }

    private static String tpaCancelKey(TeleportService.CancelReason reason) {
        return switch (reason) {
            case MOVE -> "tpa.teleport.cancel.move";
            case DAMAGE -> "tpa.teleport.cancel.damage";
            case MODULE_DISABLED -> "tpa.teleport.cancel.module";
            case DESTINATION_UNAVAILABLE -> "tpa.teleport.cancel.targetOffline";
            case CANCELLED, LOGOUT -> "tpa.cancel.teleport";
        };
    }

    private static void msg(ServerPlayer player, ChatFormatting color, String key, Object... args) {
        String text = Messages.tr(Lang.forPlayer(player), key, args);
        player.sendSystemMessage(Component.literal(text).withStyle(color));
        ConfigManager.debug("TPA: messaggio a {}: {}", player.getGameProfile().name(), text);
    }
}
