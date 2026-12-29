package com.serverwelcome.economy;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.InternalGroups;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Economia (simile a EssentialsX): saldo per player salvato in
 * {@code PlayerPersisted} ({@code serverwelcome:balance}), guadagni per tempo giocato
 * e per le kill.
 *
 * <ul>
 *   <li><b>Tempo giocato</b>: ogni {@code economy.playtimeRewardIntervalSeconds}
 *       secondi (0 = disattivata) accredita {@code economy.playtimeRewardAmount} a
 *       tutti i player online (contatore in {@link #onServerTick}).</li>
 *   <li><b>Kill di mob</b>: {@link LivingDeathEvent} con un player come causa
 *       ({@code getSource().getEntity()}); qualsiasi {@link Mob} (vanilla e moddati)
 *       dà {@code economy.mobKillReward}. Le entità viventi non-mob (es. armor stand)
 *       non danno nulla.</li>
 *   <li><b>Kill di player</b>: se la vittima è un altro {@link ServerPlayer} dà
 *       {@code economy.playerKillReward} (l'auto-kill non dà nulla).</li>
 * </ul>
 *
 * <p>Il modulo {@code economy} ({@code /utils module disable economy}) disattiva tutto
 * il sistema: nessun guadagno, saldo iniziale non assegnato, comandi {@code /balance} e
 * {@code /utils economy ...} non disponibili; il saldo salvato in
 * {@code PlayerPersisted} resta intatto e torna disponibile quando il modulo viene
 * riattivato. Anche con {@code economy.enabled=false} non si guadagna nulla (il saldo
 * salvato resta visibile con {@code /balance}). Gli importi sono arrotondati a 2
 * decimali e il saldo non scende mai sotto 0.</p>
 */
public final class EconomyManager {
    /** Chiave nel persistent data del player (dentro PlayerPersisted): saldo. */
    public static final String KEY_BALANCE = "serverwelcome:balance";

    private static long playtimeTicks = 0L;

    private EconomyManager() {}

    // ------------------------------------------------------------------
    // Saldo
    // ------------------------------------------------------------------

    public static double getBalance(ServerPlayer player) {
        return InternalGroups.persistedData(player)
                .map(tag -> tag.getDoubleOr(KEY_BALANCE, 0.0))
                .orElse(0.0);
    }

    public static boolean hasStoredBalance(ServerPlayer player) {
        return InternalGroups.persistedData(player).map(tag -> tag.contains(KEY_BALANCE)).orElse(false);
    }

    public static void setBalance(ServerPlayer player, double amount) {
        InternalGroups.persistedDataOrCreate(player).putDouble(KEY_BALANCE, normalize(amount));
    }

    /** Aggiunge {@code delta} (anche negativo) e restituisce il nuovo saldo; il saldo non scende sotto 0. */
    public static double addBalance(ServerPlayer player, double delta) {
        double next = normalize(getBalance(player) + delta);
        if (next < 0.0) {
            next = 0.0;
        }
        setBalance(player, next);
        return next;
    }

    /** Arrotonda a 2 decimali; NaN/infiniti diventano 0. */
    public static double normalize(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0;
        }
        return Math.round(value * 100.0) / 100.0;
    }

    /** Formatta un importo con il simbolo di {@code economy.currencySymbol} (es. {@code $10.00}). */
    public static String format(double amount) {
        String symbol = ServerWelcomeConfig.ECONOMY_CURRENCY_SYMBOL.get();
        if (symbol == null) {
            symbol = "";
        }
        return symbol + String.format(Locale.ROOT, "%.2f", normalize(amount));
    }

    /** Azzera il contatore della ricompensa per tempo giocato (es. dopo aver cambiato intervallo/importo). */
    public static void resetPlaytimeTimer() {
        playtimeTicks = 0L;
    }

    /**
     * Invia un messaggio privato (solo al player destinatario, nella sua lingua) che
     * comunica il guadagno ricevuto, se {@code economy.notifyEarnings=true}.
     */
    public static void notifyEarning(ServerPlayer player, String key, Object... args) {
        if (!ServerWelcomeConfig.ECONOMY_NOTIFY_EARNINGS.get()) {
            return;
        }
        String text = Messages.tr(Lang.forPlayer(player), key, args);
        player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GREEN));
        ConfigManager.debug("Notifica guadagno a {}: {}", player.getGameProfile().name(), text);
    }

    // ------------------------------------------------------------------
    // Join: saldo iniziale
    // ------------------------------------------------------------------

    public static void applyOnJoin(ServerPlayer player) {
        try {
            if (!ModuleManager.isActive(ModuleId.ECONOMY)) {
                return;
            }
            if (hasStoredBalance(player)) {
                return;
            }
            double starting = normalize(ServerWelcomeConfig.ECONOMY_STARTING_BALANCE.get());
            setBalance(player, starting);
            ConfigManager.debug("Join {}: saldo iniziale impostato a {}",
                    player.getGameProfile().name(), format(starting));
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nell'inizializzazione dell'economia al join", e);
        }
    }

    // ------------------------------------------------------------------
    // Kill di mob e player
    // ------------------------------------------------------------------

    public static void onLivingDeath(LivingDeathEvent event) {
        try {
            if (!ModuleManager.isActive(ModuleId.ECONOMY)) {
                return;
            }
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide()) {
                return;
            }
            Entity attacker = event.getSource().getEntity();
            if (!(attacker instanceof ServerPlayer killer) || killer == victim) {
                return;
            }

            double reward;
            boolean playerKill = victim instanceof ServerPlayer;
            if (playerKill) {
                reward = ServerWelcomeConfig.ECONOMY_PLAYER_KILL_REWARD.get();
            } else if (victim instanceof Mob) {
                reward = ServerWelcomeConfig.ECONOMY_MOB_KILL_REWARD.get();
            } else {
                // Entità viventi non-mob (es. armor stand): nessuna ricompensa.
                return;
            }
            reward = normalize(reward);
            if (reward <= 0.0) {
                return;
            }

            double newBalance = addBalance(killer, reward);
            String killerName = killer.getGameProfile().name();
            String victimName = victim.getName().getString();
            if (playerKill) {
                ServerWelcomeMod.LOGGER.info("Economia: {} ha ucciso il player {}: +{} (saldo {})",
                        killerName, victimName, format(reward), format(newBalance));
                notifyEarning(killer, "economy.notify.player", format(reward), victimName, format(newBalance));
            } else {
                ConfigManager.debug("Economia: {} ha ucciso il mob {} ({}): +{} (saldo {})",
                        killerName, victimName, idString(victim.getType()), format(reward), format(newBalance));
                notifyEarning(killer, "economy.notify.mob", format(reward), victimName, format(newBalance));
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella ricompensa per la kill", e);
        }
    }

    // ------------------------------------------------------------------
    // Tempo giocato
    // ------------------------------------------------------------------

    public static void onServerTick(ServerTickEvent.Post event) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded()) {
                return;
            }
            if (!ModuleManager.isActive(ModuleId.ECONOMY)) {
                playtimeTicks = 0L;
                return;
            }
            int intervalSeconds = ServerWelcomeConfig.ECONOMY_PLAYTIME_INTERVAL_SECONDS.get();
            double amount = normalize(ServerWelcomeConfig.ECONOMY_PLAYTIME_REWARD.get());
            if (intervalSeconds <= 0 || amount <= 0.0) {
                playtimeTicks = 0L;
                return;
            }
            long neededTicks = intervalSeconds * 20L;
            if (++playtimeTicks < neededTicks) {
                return;
            }
            playtimeTicks = 0L;

            MinecraftServer server = event.getServer();
            if (server == null || server.getPlayerList() == null) {
                return;
            }
            List<ServerPlayer> players = server.getPlayerList().getPlayers();
            if (players.isEmpty()) {
                return;
            }
            for (ServerPlayer player : players) {
                double next = addBalance(player, amount);
                notifyEarning(player, "economy.notify.playtime", format(amount), format(next));
            }
            ServerWelcomeMod.LOGGER.info("Economia: ricompensa gioco di {} accreditata a {} player (ogni {}s)",
                    format(amount), players.size(), intervalSeconds);
            ConfigManager.debug("Economia: intervallo gioco scaduto, {} tick dal prossimo accredito",
                    neededTicks);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella ricompensa per il tempo giocato", e);
        }
    }

    private static String idString(EntityType<?> type) {
        Identifier id = type == null ? null : BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return id == null ? "?" : id.toString();
    }
}
