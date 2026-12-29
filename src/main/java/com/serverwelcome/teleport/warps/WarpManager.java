package com.serverwelcome.teleport.warps;

import com.serverwelcome.compat.ServerContext;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.economy.EconomyManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.perms.PermissionNodes;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.teleport.TeleportDestination;
import com.serverwelcome.teleport.TeleportService;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sottomodulo Warps: warp globali salvati in {@code config/serverwelcome-warps.toml}.
 *
 * <p><b>Permessi</b>: {@code /setwarp}, {@code /delwarp} e {@code /utils warp ...}
 * richiedono il permesso admin oppure il nodo {@code serverwelcome.warps.admin}
 * ({@link PermissionNodes#WARPS_ADMIN}). L'uso dei warp è libero se
 * {@code warps.defaultAvailable=true}; altrimenti richiede {@code serverwelcome.warps.use}
 * ({@link PermissionNodes#WARPS_USE}) o un permesso di gestione.</p>
 *
 * <p><b>Costi</b>: ogni warp ha un {@code price} (0 = gratuito). Con prezzo &gt; 0 il
 * costo viene verificato all'avvio e addebitato solo al momento del teletrasporto
 * (se il teletrasporto viene annullato non si paga); richiede il modulo {@code economy}
 * attivo. Delay, cooldown e condizioni di annullamento sono in
 * {@code teleportation.warps.*}.</p>
 */
public final class WarpManager {
    private static volatile List<Warp> warps = List.of();
    private static volatile Path warpsPath;
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();

    private WarpManager() {}

    // ------------------------------------------------------------------
    // Inizializzazione e reload
    // ------------------------------------------------------------------

    /** Chiamato da {@code ConfigManager.initialize()}: crea/legge {@code serverwelcome-warps.toml}. */
    public static synchronized void initialize() {
        warpsPath = ServerContext.configDir().resolve(WarpsConfig.FILE_NAME);
        ServerWelcomeMod.LOGGER.info(loadAndApply());
    }

    /**
     * Rilegge il file dei warp (usato da {@code /utils reload}). In caso di errore
     * mantiene i warp precedenti. Restituisce gli avvisi/errori da mostrare in console.
     */
    public static synchronized List<String> reloadFromDisk() {
        if (warpsPath == null) {
            warpsPath = ServerContext.configDir().resolve(WarpsConfig.FILE_NAME);
        }
        try {
            WarpsConfig.LoadResult result = WarpsConfig.loadOrCreate(warpsPath);
            warps = List.copyOf(result.warps());
            List<String> warnings = new ArrayList<>();
            if (result.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file warp predefinito: {}", warpsPath);
            }
            for (String warning : result.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", WarpsConfig.FILE_NAME, warning);
                warnings.add(warning);
            }
            ServerWelcomeMod.LOGGER.info("Warp ricaricati ({}): {}", warps.size(),
                    warps.isEmpty() ? "nessuno" : String.join(", ", ids()));
            return List.copyOf(warnings);
        } catch (Exception e) {
            String message = compactMessage(e);
            ServerWelcomeMod.LOGGER.error("Reload warp fallita ({}): mantengo i warp precedenti ({}). Causa: {}",
                    warpsPath, warps.size(), message);
            return List.of("warp: " + message);
        }
    }

    private static String loadAndApply() {
        try {
            WarpsConfig.LoadResult result = WarpsConfig.loadOrCreate(warpsPath);
            warps = List.copyOf(result.warps());
            if (result.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file warp predefinito: {}", warpsPath);
            }
            for (String warning : result.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", WarpsConfig.FILE_NAME, warning);
            }
            return "Warp caricati (" + warps.size() + "): "
                    + (warps.isEmpty() ? "nessuno" : String.join(", ", ids()));
        } catch (Exception e) {
            String message = compactMessage(e);
            warps = List.of();
            return "Impossibile leggere " + warpsPath + ": nessun warp caricato (il file non viene modificato). Causa: "
                    + message;
        }
    }

    // ------------------------------------------------------------------
    // Accessori
    // ------------------------------------------------------------------

    public static List<Warp> warps() {
        return warps;
    }

    public static List<String> ids() {
        return warps.stream().map(Warp::name).toList();
    }

    /** Cerca un warp per nome (case-insensitive). */
    public static Optional<Warp> find(String rawName) {
        String name = normalizeName(rawName);
        if (name == null) {
            return Optional.empty();
        }
        for (Warp warp : warps) {
            if (warp.name().equals(name)) {
                return Optional.of(warp);
            }
        }
        return Optional.empty();
    }

    /** Normalizza e valida un nome warp; {@code null} se non valido. */
    public static String normalizeName(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.trim().toLowerCase(Locale.ROOT);
        return WarpsConfig.NAME_PATTERN.matcher(name).matches() ? name : null;
    }

    /** {@code true} se il player può creare/eliminare/modificare warp. */
    public static boolean canManage(ServerPlayer player) {
        return PermissionManager.canAdmin(player)
                || PermissionManager.hasPermission(player, PermissionNodes.WARPS_ADMIN);
    }

    /** {@code true} se il player può usare i warp (defaultAvailable oppure permesso/admin). */
    public static boolean canUse(ServerPlayer player) {
        if (ServerWelcomeConfig.WARPS_DEFAULT_AVAILABLE.get()) {
            return true;
        }
        return canManage(player) || PermissionManager.hasPermission(player, PermissionNodes.WARPS_USE);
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
    // Creazione, eliminazione, prezzo
    // ------------------------------------------------------------------

    public enum AdminStatus {
        OK_CREATED,
        OK_UPDATED,
        OK_DELETED,
        OK_PRICE,
        INVALID_NAME,
        INVALID_PRICE,
        NOT_FOUND,
        SAVE_FAILED
    }

    public record AdminResult(AdminStatus status, Warp warp) {}

    /** Crea o aggiorna il warp nella posizione attuale del player (mantiene il prezzo se esiste). */
    public static synchronized AdminResult setWarp(ServerPlayer player, String rawName) {
        String name = normalizeName(rawName);
        if (name == null) {
            return new AdminResult(AdminStatus.INVALID_NAME, null);
        }
        TeleportDestination position = TeleportDestination.of(player);
        Warp existing = find(name).orElse(null);
        double price = existing == null ? 0.0 : existing.price();
        Warp warp = new Warp(name, position.dimension(), position.x(), position.y(), position.z(),
                position.yaw(), position.pitch(), price);
        List<Warp> next = new ArrayList<>(warps);
        if (existing != null) {
            next.set(next.indexOf(existing), warp);
        } else {
            next.add(warp);
        }
        if (!save(next)) {
            return new AdminResult(AdminStatus.SAVE_FAILED, warp);
        }
        warps = List.copyOf(next);
        boolean created = existing == null;
        ServerWelcomeMod.LOGGER.info("Warp '{}' {} da {} in {} ({}, {}, {})", name,
                created ? "creato" : "aggiornato", player.getGameProfile().name(), position.dimensionString(),
                String.format(Locale.ROOT, "%.1f", position.x()), String.format(Locale.ROOT, "%.1f", position.y()),
                String.format(Locale.ROOT, "%.1f", position.z()));
        return new AdminResult(created ? AdminStatus.OK_CREATED : AdminStatus.OK_UPDATED, warp);
    }

    public static synchronized AdminResult deleteWarp(String rawName) {
        String name = normalizeName(rawName);
        if (name == null) {
            return new AdminResult(AdminStatus.INVALID_NAME, null);
        }
        Warp existing = find(name).orElse(null);
        if (existing == null) {
            return new AdminResult(AdminStatus.NOT_FOUND, null);
        }
        List<Warp> next = new ArrayList<>(warps);
        next.remove(existing);
        if (!save(next)) {
            return new AdminResult(AdminStatus.SAVE_FAILED, existing);
        }
        warps = List.copyOf(next);
        ServerWelcomeMod.LOGGER.info("Warp '{}' eliminato", name);
        return new AdminResult(AdminStatus.OK_DELETED, existing);
    }

    public static synchronized AdminResult setPrice(String rawName, double rawPrice) {
        String name = normalizeName(rawName);
        if (name == null) {
            return new AdminResult(AdminStatus.INVALID_NAME, null);
        }
        Warp existing = find(name).orElse(null);
        if (existing == null) {
            return new AdminResult(AdminStatus.NOT_FOUND, null);
        }
        double price = EconomyManager.normalize(rawPrice);
        if (price < 0.0) {
            return new AdminResult(AdminStatus.INVALID_PRICE, existing);
        }
        Warp updated = new Warp(existing.name(), existing.dimension(), existing.x(), existing.y(), existing.z(),
                existing.yaw(), existing.pitch(), price);
        List<Warp> next = new ArrayList<>(warps);
        next.set(next.indexOf(existing), updated);
        if (!save(next)) {
            return new AdminResult(AdminStatus.SAVE_FAILED, existing);
        }
        warps = List.copyOf(next);
        ServerWelcomeMod.LOGGER.info("Warp '{}': prezzo impostato a {}", name, EconomyManager.format(price));
        return new AdminResult(AdminStatus.OK_PRICE, updated);
    }

    private static boolean save(List<Warp> next) {
        if (warpsPath == null) {
            ServerWelcomeMod.LOGGER.error("Salvataggio warp impossibile: percorso non inizializzato");
            return false;
        }
        try {
            WarpsConfig.save(warpsPath, next);
            return true;
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.error("Salvataggio di {} fallito: {}", warpsPath, compactMessage(e));
            return false;
        }
    }

    // ------------------------------------------------------------------
    // Elenco e teletrasporto
    // ------------------------------------------------------------------

    /** Invia l'elenco dei warp disponibili (o il messaggio di permesso mancante). */
    public static void sendWarpList(ServerPlayer player) {
        if (!ModuleManager.isActive(ModuleId.WARPS)) {
            msg(player, ChatFormatting.RED, "common.moduleDisabled");
            SoundService.error(player);
            return;
        }
        if (!canUse(player)) {
            msg(player, ChatFormatting.RED, "warps.err.noPermission");
            SoundService.error(player);
            return;
        }
        if (warps.isEmpty()) {
            msg(player, ChatFormatting.GRAY, "warps.list.empty");
            return;
        }
        msg(player, ChatFormatting.AQUA, "warps.list.header", String.valueOf(warps.size()));
        for (Warp warp : warps) {
            String priceSuffix = warp.isFree() ? "" : " " + Messages.tr(Lang.forPlayer(player), "warps.list.price",
                    EconomyManager.format(warp.price()));
            msg(player, ChatFormatting.GREEN, "warps.list.entry", warp.name(), warp.dimension().toString(),
                    formatCoord(warp.x()), formatCoord(warp.y()), formatCoord(warp.z()), priceSuffix);
        }
    }

    /** Teletrasporta il player a un warp (con permessi, prezzo, delay, cooldown e cancellazione). */
    public static boolean teleportWarp(ServerPlayer player, String rawName) {
        if (!ModuleManager.isActive(ModuleId.WARPS)) {
            msg(player, ChatFormatting.RED, "common.moduleDisabled");
            SoundService.error(player);
            return false;
        }
        String name = normalizeName(rawName);
        if (name == null) {
            msg(player, ChatFormatting.RED, "warps.err.invalidName");
            SoundService.error(player);
            return false;
        }
        Warp warp = find(name).orElse(null);
        if (warp == null) {
            msg(player, ChatFormatting.YELLOW, "warps.err.notFound", name);
            SoundService.error(player);
            return false;
        }
        if (!canUse(player)) {
            msg(player, ChatFormatting.RED, "warps.err.noPermission");
            SoundService.error(player);
            return false;
        }
        long remaining = cooldownRemainingSeconds(player);
        if (remaining > 0) {
            msg(player, ChatFormatting.YELLOW, "warps.tp.cooldown", String.valueOf(remaining));
            SoundService.error(player);
            return false;
        }
        double price = EconomyManager.normalize(warp.price());
        if (price > 0.0) {
            if (!ModuleManager.isActive(ModuleId.ECONOMY)) {
                msg(player, ChatFormatting.RED, "warps.tp.economyDisabled");
                SoundService.error(player);
                return false;
            }
            double balance = EconomyManager.getBalance(player);
            if (balance < price) {
                msg(player, ChatFormatting.RED, "warps.tp.insufficient", warp.name(),
                        EconomyManager.format(price), EconomyManager.format(balance));
                SoundService.error(player);
                return false;
            }
        }

        int delay = ServerWelcomeConfig.WARPS_TELEPORT_DELAY_SECONDS.get();
        TeleportService.CancelPolicy policy = new TeleportService.CancelPolicy(
                ServerWelcomeConfig.WARPS_CANCEL_ON_MOVE.get(),
                ServerWelcomeConfig.WARPS_CANCEL_ON_DAMAGE.get(),
                ServerWelcomeConfig.WARPS_CANCEL_ON_LOGOUT.get());
        boolean started = TeleportService.start(player, ModuleId.WARPS,
                () -> warp.toDestination(),
                delay, policy,
                // Pagamento solo al momento del teletrasporto (se annullato non si paga).
                p -> chargeIfNeeded(p, warp, price),
                teleported -> onTeleportSuccess(teleported, warp, price),
                reason -> msg(player, ChatFormatting.YELLOW, cancelKey(reason)));
        if (!started) {
            return false;
        }
        if (delay > 0) {
            msg(player, ChatFormatting.GRAY, "warps.tp.started", warp.name(), String.valueOf(delay));
            ConfigManager.debug("Warps: {} in teletrasporto verso '{}' ({}s, prezzo {})",
                    player.getGameProfile().name(), warp.name(), delay, EconomyManager.format(price));
        }
        return true;
    }

    private static boolean chargeIfNeeded(ServerPlayer player, Warp warp, double price) {
        if (price <= 0.0) {
            return true;
        }
        if (!ModuleManager.isActive(ModuleId.ECONOMY)) {
            msg(player, ChatFormatting.RED, "warps.tp.economyDisabled");
            return false;
        }
        double balance = EconomyManager.getBalance(player);
        if (balance < price) {
            msg(player, ChatFormatting.RED, "warps.tp.insufficient", warp.name(),
                    EconomyManager.format(price), EconomyManager.format(balance));
            return false;
        }
        EconomyManager.addBalance(player, -price);
        return true;
    }

    private static void onTeleportSuccess(ServerPlayer player, Warp warp, double price) {
        int cooldown = ServerWelcomeConfig.WARPS_TELEPORT_COOLDOWN_SECONDS.get();
        if (cooldown > 0) {
            COOLDOWN_UNTIL.put(player.getUUID(), System.currentTimeMillis() + cooldown * 1000L);
        }
        if (price > 0.0) {
            msg(player, ChatFormatting.GREEN, "warps.tp.successPaid", warp.name(), EconomyManager.format(price),
                    EconomyManager.format(EconomyManager.getBalance(player)));
        } else {
            msg(player, ChatFormatting.GREEN, "warps.tp.success", warp.name());
        }
        ServerWelcomeMod.LOGGER.info("Warps: {} teletrasportato al warp '{}'{}", player.getGameProfile().name(),
                warp.name(), price > 0.0 ? " (pagato " + EconomyManager.format(price) + ")" : "");
    }

    private static String cancelKey(TeleportService.CancelReason reason) {
        return switch (reason) {
            case MOVE -> "warps.tp.cancel.move";
            case DAMAGE -> "warps.tp.cancel.damage";
            case MODULE_DISABLED -> "warps.tp.cancel.module";
            case DESTINATION_UNAVAILABLE -> "warps.tp.destinationUnavailable";
            case LOGOUT, CANCELLED -> "warps.tp.cancel.cancelled";
        };
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    private static String formatCoord(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String compactMessage(Throwable e) {
        String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        return message.replace('\r', ' ').replace('\n', ' ').replaceAll(" {2,}", " ").trim();
    }

    private static void msg(ServerPlayer player, ChatFormatting color, String key, Object... args) {
        String text = Messages.tr(Lang.forPlayer(player), key, args);
        player.sendSystemMessage(Component.literal(text).withStyle(color));
        ConfigManager.debug("Warps: messaggio a {}: {}", player.getGameProfile().name(), text);
    }
}
