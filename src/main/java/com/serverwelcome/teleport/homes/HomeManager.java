package com.serverwelcome.teleport.homes;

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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sottomodulo Homes (case multiple per player).
 *
 * <p><b>Dati</b> (in {@code PlayerPersisted}): {@code serverwelcome:homes} (compound
 * nome → coordinate/dimensione), {@code serverwelcome:homes:unlocked} (sblocco
 * permanente, usato quando {@code defaultAvailable=false}), {@code serverwelcome:homes:bonus}
 * (slot aggiuntivi acquistati). Disattivare il modulo non tocca questi dati.</p>
 *
 * <p><b>Accesso e limiti</b>: {@code defaultAvailable=true} → tutti hanno accesso;
 * {@code false} → serve l'acquisto di {@code homes_unlock} nel negozio. Le case
 * disponibili sono {@code min(maxHomes, initialHomes + bonus)} (0 se non c'è accesso).</p>
 *
 * <p><b>Teletrasporto</b>: usa {@link TeleportService} con delay, cooldown e condizioni
 * di annullamento da config ({@code teleportation.homes.*}); con
 * {@code crossDimension=false} blocca le case in altre dimensioni.</p>
 */
public final class HomeManager {
    public static final String KEY_HOMES = "serverwelcome:homes";
    public static final String KEY_UNLOCKED = "serverwelcome:homes:unlocked";
    public static final String KEY_BONUS = "serverwelcome:homes:bonus";
    public static final String DEFAULT_HOME = "home";
    public static final Pattern NAME_PATTERN = Pattern.compile("^[a-z0-9_-]{1,32}$");

    private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();

    private HomeManager() {}

    // ------------------------------------------------------------------
    // Nomi e dati salvati
    // ------------------------------------------------------------------

    /** Normalizza e valida un nome casa; {@code null} se non valido. */
    public static String normalizeName(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.trim().toLowerCase(Locale.ROOT);
        return NAME_PATTERN.matcher(name).matches() ? name : null;
    }

    public static boolean isUnlocked(ServerPlayer player) {
        return InternalGroups.persistedData(player)
                .map(tag -> tag.getBooleanOr(KEY_UNLOCKED, false))
                .orElse(false);
    }

    public static int bonusSlots(ServerPlayer player) {
        return Math.max(0, InternalGroups.persistedData(player)
                .map(tag -> tag.getIntOr(KEY_BONUS, 0))
                .orElse(0));
    }

    public static int maxHomes() {
        return Math.max(0, ServerWelcomeConfig.HOMES_MAX_HOMES.get());
    }

    /** Case iniziali (limitate a maxHomes). */
    public static int initialHomes() {
        return Math.min(Math.max(0, ServerWelcomeConfig.HOMES_INITIAL_HOMES.get()), maxHomes());
    }

    /** {@code true} se il player può usare le case (modulo attivo e accesso presente). */
    public static boolean hasAccess(ServerPlayer player) {
        if (!ModuleManager.isActive(ModuleId.HOMES)) {
            return false;
        }
        return ServerWelcomeConfig.HOMES_DEFAULT_AVAILABLE.get() || isUnlocked(player);
    }

    /** Numero massimo di case per il player (0 se non ha accesso). */
    public static int allowedHomes(ServerPlayer player) {
        if (!hasAccess(player)) {
            return 0;
        }
        return Math.min(maxHomes(), initialHomes() + bonusSlots(player));
    }

    /** Mappa ordinata (per nome) delle case salvate del player. */
    public static Map<String, Home> homesMap(ServerPlayer player) {
        Map<String, Home> homes = new java.util.TreeMap<>();
        CompoundTag root = InternalGroups.persistedData(player).orElse(null);
        if (root == null) {
            return homes;
        }
        Optional<CompoundTag> stored = root.getCompound(KEY_HOMES);
        if (stored.isEmpty()) {
            return homes;
        }
        for (String key : stored.get().keySet()) {
            stored.get().getCompound(key).flatMap(tag -> Home.fromTag(key, tag)).ifPresent(home -> homes.put(key, home));
        }
        return homes;
    }

    public static List<Home> homes(ServerPlayer player) {
        return new ArrayList<>(homesMap(player).values());
    }

    public static Optional<Home> find(ServerPlayer player, String rawName) {
        String name = normalizeName(rawName);
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(homesMap(player).get(name));
    }

    private static CompoundTag homesTagOrCreate(ServerPlayer player, boolean create) {
        CompoundTag root = InternalGroups.persistedDataOrCreate(player);
        Optional<CompoundTag> existing = root.getCompound(KEY_HOMES);
        if (existing.isPresent()) {
            return existing.get();
        }
        if (!create) {
            return null;
        }
        CompoundTag created = new CompoundTag();
        root.put(KEY_HOMES, created);
        return created;
    }

    // ------------------------------------------------------------------
    // /sethome, /delhome, /homes
    // ------------------------------------------------------------------

    /** Imposta (o aggiorna) una casa nella posizione attuale del player. */
    public static synchronized boolean setHome(ServerPlayer player, String rawName) {
        if (!ModuleManager.isActive(ModuleId.HOMES)) {
            msg(player, ChatFormatting.RED, "common.moduleDisabled");
            SoundService.error(player);
            return false;
        }
        String name = normalizeName(rawName);
        if (name == null) {
            msg(player, ChatFormatting.RED, "homes.err.invalidName");
            SoundService.error(player);
            return false;
        }
        if (!hasAccess(player)) {
            msg(player, ChatFormatting.YELLOW, "homes.err.noAccess");
            SoundService.error(player);
            return false;
        }
        CompoundTag homes = homesTagOrCreate(player, true);
        boolean existed = homes.contains(name);
        int allowed = allowedHomes(player);
        if (allowed <= 0) {
            msg(player, ChatFormatting.RED, "homes.err.noSlots");
            SoundService.error(player);
            return false;
        }
        if (!existed && homes.keySet().size() >= allowed) {
            msg(player, ChatFormatting.RED, "homes.err.limit", String.valueOf(homes.keySet().size()),
                    String.valueOf(allowed));
            SoundService.error(player);
            return false;
        }
        TeleportDestination position = TeleportDestination.of(player);
        Home home = new Home(name, position.dimension(), position.x(), position.y(), position.z(),
                position.yaw(), position.pitch());
        homes.put(name, home.toTag());
        msg(player, ChatFormatting.GREEN, existed ? "homes.set.updated" : "homes.set.ok", name);
        SoundService.set(player);
        ServerWelcomeMod.LOGGER.info("Homes: {} {} la casa '{}' ({} case su {})",
                player.getGameProfile().name(), existed ? "ha aggiornato" : "ha impostato", name,
                homes.keySet().size(), allowed);
        return true;
    }

    public static synchronized boolean deleteHome(ServerPlayer player, String rawName) {
        if (!ModuleManager.isActive(ModuleId.HOMES)) {
            msg(player, ChatFormatting.RED, "common.moduleDisabled");
            SoundService.error(player);
            return false;
        }
        String name = normalizeName(rawName);
        if (name == null) {
            msg(player, ChatFormatting.RED, "homes.err.invalidName");
            SoundService.error(player);
            return false;
        }
        CompoundTag homes = homesTagOrCreate(player, false);
        if (homes == null || !homes.contains(name)) {
            msg(player, ChatFormatting.YELLOW, "homes.err.notFound", name);
            SoundService.error(player);
            return false;
        }
        homes.remove(name);
        msg(player, ChatFormatting.GREEN, "homes.del.ok", name);
        SoundService.delete(player);
        ServerWelcomeMod.LOGGER.info("Homes: {} ha eliminato la casa '{}'", player.getGameProfile().name(), name);
        return true;
    }

    /** Invia al player l'elenco delle proprie case (o il motivo se non disponibile). */
    public static void sendHomesList(ServerPlayer player) {
        if (!ModuleManager.isActive(ModuleId.HOMES)) {
            msg(player, ChatFormatting.RED, "common.moduleDisabled");
            SoundService.error(player);
            return;
        }
        if (!hasAccess(player)) {
            msg(player, ChatFormatting.YELLOW, "homes.err.noAccess");
            SoundService.error(player);
            return;
        }
        Map<String, Home> homes = homesMap(player);
        int allowed = allowedHomes(player);
        if (homes.isEmpty()) {
            msg(player, ChatFormatting.GRAY, "homes.list.empty");
            return;
        }
        msg(player, ChatFormatting.AQUA, "homes.list.header", String.valueOf(homes.size()), String.valueOf(allowed));
        for (Home home : homes.values()) {
            msg(player, ChatFormatting.GREEN, "homes.list.entry", home.name(),
                    home.dimension() == null ? "?" : home.dimension().toString(),
                    formatCoord(home.x()), formatCoord(home.y()), formatCoord(home.z()));
        }
    }

    // ------------------------------------------------------------------
    // Teletrasporto
    // ------------------------------------------------------------------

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

    /** Teletrasporta il player a una casa (con delay/cooldown/cancellazione da config). */
    public static boolean teleportHome(ServerPlayer player, String rawName) {
        if (!ModuleManager.isActive(ModuleId.HOMES)) {
            msg(player, ChatFormatting.RED, "common.moduleDisabled");
            SoundService.error(player);
            return false;
        }
        String name = normalizeName(rawName);
        if (name == null) {
            msg(player, ChatFormatting.RED, "homes.err.invalidName");
            SoundService.error(player);
            return false;
        }
        if (!hasAccess(player)) {
            msg(player, ChatFormatting.YELLOW, "homes.err.noAccess");
            SoundService.error(player);
            return false;
        }
        Home home = find(player, name).orElse(null);
        if (home == null) {
            msg(player, ChatFormatting.YELLOW, "homes.err.notFound", name);
            SoundService.error(player);
            return false;
        }
        long remaining = cooldownRemainingSeconds(player);
        if (remaining > 0) {
            msg(player, ChatFormatting.YELLOW, "homes.tp.cooldown", String.valueOf(remaining));
            SoundService.error(player);
            return false;
        }
        if (!ServerWelcomeConfig.HOMES_CROSS_DIMENSION.get() && !home.toDestination().isSameDimension(player)) {
            msg(player, ChatFormatting.RED, "homes.tp.crossDimension");
            SoundService.error(player);
            return false;
        }

        int delay = ServerWelcomeConfig.HOMES_TELEPORT_DELAY_SECONDS.get();
        TeleportService.CancelPolicy policy = new TeleportService.CancelPolicy(
                ServerWelcomeConfig.HOMES_CANCEL_ON_MOVE.get(),
                ServerWelcomeConfig.HOMES_CANCEL_ON_DAMAGE.get(),
                ServerWelcomeConfig.HOMES_CANCEL_ON_LOGOUT.get());
        boolean started = TeleportService.start(player, ModuleId.HOMES,
                () -> home.toDestination(),
                delay, policy, null,
                teleported -> onTeleportSuccess(teleported, home),
                reason -> msg(player, ChatFormatting.YELLOW, cancelKey(reason)));
        if (!started) {
            return false;
        }
        if (delay > 0) {
            msg(player, ChatFormatting.GRAY, "homes.tp.started", home.name(), String.valueOf(delay));
            ConfigManager.debug("Homes: {} in teletrasporto verso la casa '{}' ({}s)",
                    player.getGameProfile().name(), home.name(), delay);
        }
        return true;
    }

    private static void onTeleportSuccess(ServerPlayer player, Home home) {
        int cooldown = ServerWelcomeConfig.HOMES_TELEPORT_COOLDOWN_SECONDS.get();
        if (cooldown > 0) {
            COOLDOWN_UNTIL.put(player.getUUID(), System.currentTimeMillis() + cooldown * 1000L);
        }
        msg(player, ChatFormatting.GREEN, "homes.tp.success", home.name());
        ServerWelcomeMod.LOGGER.info("Homes: {} teletrasportato alla casa '{}'", player.getGameProfile().name(),
                home.name());
    }

    private static String cancelKey(TeleportService.CancelReason reason) {
        return switch (reason) {
            case MOVE -> "homes.tp.cancel.move";
            case DAMAGE -> "homes.tp.cancel.damage";
            case MODULE_DISABLED -> "homes.tp.cancel.module";
            case DESTINATION_UNAVAILABLE -> "homes.tp.destinationUnavailable";
            case LOGOUT, CANCELLED -> "homes.tp.cancel.cancelled";
        };
    }

    // ------------------------------------------------------------------
    // Negozio: sblocco e slot aggiuntivi
    // ------------------------------------------------------------------

    public static double unlockCost() {
        return EconomyManager.normalize(ServerWelcomeConfig.HOMES_UNLOCK_COST.get());
    }

    /** {@code true} se il player deve ancora sbloccare il sistema Case. */
    public static boolean needsUnlock(ServerPlayer player) {
        return ModuleManager.isActive(ModuleId.HOMES)
                && !ServerWelcomeConfig.HOMES_DEFAULT_AVAILABLE.get()
                && !isUnlocked(player);
    }

    /** {@code true} se il player può acquistare un ulteriore slot casa. */
    public static boolean canBuySlot(ServerPlayer player) {
        return ModuleManager.isActive(ModuleId.HOMES) && hasAccess(player) && allowedHomes(player) < maxHomes();
    }

    /** Costo del prossimo slot casa per il player (cresce con gli slot già acquistati). */
    public static double nextSlotCost(ServerPlayer player) {
        double base = ServerWelcomeConfig.HOMES_SLOT_UPGRADE_COST.get();
        double step = ServerWelcomeConfig.HOMES_SLOT_UPGRADE_COST_STEP.get();
        return EconomyManager.normalize(base + step * bonusSlots(player));
    }

    /** Acquista lo sblocco permanente del sistema Case. */
    public static synchronized PurchaseResult purchaseUnlock(ServerPlayer player) {
        double price = unlockCost();
        double balance = EconomyManager.getBalance(player);
        if (!ModuleManager.isActive(ModuleId.HOMES)) {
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
        ServerWelcomeMod.LOGGER.info("Homes: {} ha sbloccato il sistema Case per {} (saldo {})",
                player.getGameProfile().name(), EconomyManager.format(price), EconomyManager.format(balance));
        return PurchaseResult.of(PurchaseResult.Status.OK, price, balance);
    }

    /** Acquista un slot casa aggiuntivo permanente. */
    public static synchronized PurchaseResult purchaseSlot(ServerPlayer player) {
        double price = nextSlotCost(player);
        double balance = EconomyManager.getBalance(player);
        if (!ModuleManager.isActive(ModuleId.HOMES)) {
            return PurchaseResult.error(PurchaseResult.Status.MODULE_DISABLED, price, balance);
        }
        if (!hasAccess(player)) {
            return PurchaseResult.error(PurchaseResult.Status.NO_ACCESS, price, balance);
        }
        if (allowedHomes(player) >= maxHomes()) {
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
        int nextBonus = bonusSlots(player) + 1;
        InternalGroups.persistedDataOrCreate(player).putInt(KEY_BONUS, nextBonus);
        ServerWelcomeMod.LOGGER.info("Homes: {} ha acquistato uno slot casa per {} (case {}/{}, saldo {})",
                player.getGameProfile().name(), EconomyManager.format(price), allowedHomes(player), maxHomes(),
                EconomyManager.format(balance));
        return PurchaseResult.of(PurchaseResult.Status.OK, price, balance);
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    private static String formatCoord(Object value) {
        if (value instanceof Number number) {
            return String.format(Locale.ROOT, "%.1f", number.doubleValue());
        }
        return String.valueOf(value);
    }

    private static void msg(ServerPlayer player, ChatFormatting color, String key, Object... args) {
        String text = Messages.tr(Lang.forPlayer(player), key, args);
        player.sendSystemMessage(Component.literal(text).withStyle(color));
        ConfigManager.debug("Homes: messaggio a {}: {}", player.getGameProfile().name(), text);
    }
}
