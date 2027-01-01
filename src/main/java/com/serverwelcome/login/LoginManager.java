package com.serverwelcome.login;

import com.mojang.authlib.GameProfile;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.InternalGroups;
import com.serverwelcome.sound.SoundService;
import com.serverwelcome.text.Lang;
import com.serverwelcome.text.Messages;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Modulo Login: autenticazione sicura per server offline-mode (cracked) e
 * riconoscimento premium tramite verifica Mojang.
 *
 * <p>Al join, se il modulo e' attivo e il server e' offline-mode, il player viene
 * bloccato (posizione congelata, invulnerabile, chat/comandi/interazioni bloccati dai
 * mixin {@code LoginGuardMixin} e {@code ItemEntityPickupMixin}) finche' non esegue
 * {@code /register <password> <conferma>} (primo accesso) o {@code /login <password>}.
 * Le password sono salvate solo come hash PBKDF2-HMAC-SHA256 con salt casuale in
 * {@code config/serverwelcome-login-accounts.toml}.</p>
 *
 * <p><b>Premium</b>: dopo il login il player puo' eseguire {@code /premium confirm};
 * l'account viene marcato premium e il player viene disconnesso. Al successivo accesso
 * il mixin {@code ServerLoginPacketListenerImplMixin} forza l'handshake online-mode di
 * Mojang solo per quell'username: se la sessione e' valida il profilo (UUID Mojang,
 * proprieta' skin) viene convertito nell'UUID offline del nome per mantenere i dati
 * player, e il player entra gia' autenticato senza password. Se la verifica fallisce
 * (account non premium, sessione non valida, server Mojang non raggiungibili) il join
 * viene rifiutato dal flusso vanilla. Un admin puo' rimuovere il flag premium con
 * {@code /utils login unpremium <player>} e resettare la password con
 * {@code /utils login reset <player>}.</p>
 */
public final class LoginManager {
    private static final String PREFIX = "[Login] ";
    private static final long PENDING_PREMIUM_TTL_MS = 120_000L;
    private static final long REMIND_INTERVAL_MS = 1500L;
    /** Scostamento massimo (al quadrato) dalla posizione bloccata prima di correggere il client. */
    private static final double LOCK_POSITION_EPSILON_SQR = 1.0E-4;
    /** Chiave nel persistent data del player con la posizione da ripristinare dopo lo spawn di login. */
    private static final String PERSIST_RETURN_KEY = "serverwelcome:login_return";
    private static final Set<String> LOCKED_ALLOWED_COMMANDS =
            Set.of("login", "l", "register", "reg", "premium");
    private static final DateTimeFormatter LAST_LOGIN_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private static volatile LoginConfig.Data config = LoginConfig.defaults();
    private static volatile LoginAccounts accounts = LoginAccounts.empty();
    private static volatile Path configPath;
    private static volatile Path accountsPath;

    private static final Map<UUID, LoginSession> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, ReturnPoint> RETURN_POINTS = new ConcurrentHashMap<>();
    private static final Map<String, Long> LOCKOUTS = new ConcurrentHashMap<>();
    private static final Map<String, Long> PREMIUM_PENDING = new ConcurrentHashMap<>();

    private LoginManager() {}

    /** Posizione nel mondo prima del teletrasporto allo spawn di login. */
    private record ReturnPoint(ServerLevel level, double x, double y, double z, float yaw, float pitch) {}

    private static final class LoginSession {
        final String name;
        final long joinedAtMillis;
        final boolean originalInvulnerable;
        volatile boolean authenticated;
        volatile long lastRemindMillis;
        final AtomicBoolean positionCorrection = new AtomicBoolean();
        int failedAttempts;
        volatile boolean lockCaptured;
        volatile ServerLevel lockLevel;
        volatile double x;
        volatile double y;
        volatile double z;
        volatile float yaw;
        volatile float pitch;

        LoginSession(String name, long joinedAtMillis, boolean originalInvulnerable) {
            this.name = name;
            this.joinedAtMillis = joinedAtMillis;
            this.originalInvulnerable = originalInvulnerable;
        }
    }

    // ------------------------------------------------------------------
    // Inizializzazione e reload
    // ------------------------------------------------------------------

    public static synchronized void initialize() {
        ensurePaths();
        SESSIONS.clear();
        RETURN_POINTS.clear();
        LOCKOUTS.clear();
        PREMIUM_PENDING.clear();
        try {
            LoginConfig.LoadResult cfg = LoginConfig.loadOrCreate(configPath);
            if (cfg.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file Login predefinito: {}", configPath);
            }
            for (String warning : cfg.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", LoginConfig.FILE_NAME, warning);
            }
            config = cfg.data();
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.error(
                    "Impossibile leggere {}: uso i valori predefiniti in memoria (il file non viene modificato). Causa: {}",
                    configPath, compactMessage(e));
            config = LoginConfig.defaults();
        }
        try {
            LoginAccounts.LoadResult acc = LoginAccounts.loadOrCreate(accountsPath);
            if (acc.created()) {
                ServerWelcomeMod.LOGGER.info("Creato file account Login predefinito: {}", accountsPath);
            }
            for (String warning : acc.warnings()) {
                ServerWelcomeMod.LOGGER.warn("[{}] {}", LoginAccounts.FILE_NAME, warning);
            }
            accounts = acc.accounts();
        } catch (Exception e) {
            ServerWelcomeMod.LOGGER.error(
                    "Impossibile leggere {}: uso nessun account in memoria (il file non viene modificato). Causa: {}",
                    accountsPath, compactMessage(e));
            accounts = LoginAccounts.empty();
        }
        logLoaded("caricate");
    }

    /** Rilegge impostazioni e account (usato da /utils reload); in caso di errore mantiene i dati precedenti. */
    public static synchronized List<String> reloadFromDisk() {
        ensurePaths();
        try {
            LoginConfig.LoadResult cfg = LoginConfig.loadOrCreate(configPath);
            LoginAccounts.LoadResult acc = LoginAccounts.loadOrCreate(accountsPath);
            List<String> warnings = new ArrayList<>();
            for (String warning : cfg.warnings()) {
                warnings.add("[" + LoginConfig.FILE_NAME + "] " + warning);
            }
            for (String warning : acc.warnings()) {
                warnings.add("[" + LoginAccounts.FILE_NAME + "] " + warning);
            }
            config = cfg.data();
            accounts = acc.accounts();
            logLoaded("ricaricate");
            return List.copyOf(warnings);
        } catch (Exception e) {
            String message = compactMessage(e);
            ServerWelcomeMod.LOGGER.error(
                    "Reload Login fallita ({}): mantengo le impostazioni e gli account precedenti. Causa: {}",
                    configPath, message);
            return List.of("login: " + message);
        }
    }

    private static void logLoaded(String action) {
        LoginConfig.Data cfg = config;
        LoginAccounts acc = accounts;
        ServerWelcomeMod.LOGGER.info(
                "Login {}: password {}-{} caratteri, tentativi={}, blocco={}s, timeout={}s, spawn login={}, account={} (premium={})",
                action, cfg.minPasswordLength(), cfg.maxPasswordLength(), cfg.maxLoginAttempts(),
                cfg.lockoutSeconds(), cfg.loginTimeoutSeconds(), describeLoginSpawn(cfg),
                acc.size(), acc.premiumCount());
    }

    private static String describeLoginSpawn(LoginConfig.Data cfg) {
        if (!cfg.loginSpawnActive()) {
            return "non impostato";
        }
        return "attivo in " + cfg.loginSpawnWorld() + " (" + cfg.loginSpawnX() + ", " + cfg.loginSpawnY()
                + ", " + cfg.loginSpawnZ() + ") yaw=" + cfg.loginSpawnYaw() + " pitch=" + cfg.loginSpawnPitch();
    }

    /** Riassunto per il log di /utils reload. */
    public static String summary() {
        LoginAccounts acc = accounts;
        return acc.size() + " account (" + acc.premiumCount() + " premium)";
    }

    public static LoginConfig.Data config() {
        return config;
    }

    public static LoginAccounts accounts() {
        return accounts;
    }

    private static void ensurePaths() {
        if (configPath == null) {
            configPath = FMLPaths.CONFIGDIR.get().resolve(LoginConfig.FILE_NAME);
        }
        if (accountsPath == null) {
            accountsPath = FMLPaths.CONFIGDIR.get().resolve(LoginAccounts.FILE_NAME);
        }
    }

    // ------------------------------------------------------------------
    // Listener (NeoForge)
    // ------------------------------------------------------------------

    /** Listener NeoForge: {@code PlayerEvent.PlayerLoggedInEvent}. */
    public static void onPlayerLoggedInEvent(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            onPlayerJoined(player);
        }
    }

    /** Listener NeoForge: {@code PlayerEvent.PlayerLoggedOutEvent}. */
    public static void onPlayerLoggedOutEvent(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            onPlayerLoggedOut(player);
        }
    }

    /** Listener NeoForge: {@code ServerTickEvent.Post}. */
    public static void onServerTickEvent(ServerTickEvent.Post event) {
        onServerTick(event.getServer());
    }

    /** Listener NeoForge: {@code ServerStoppingEvent} (prima del salvataggio dei playerdata). */
    public static void onServerStoppingEvent(ServerStoppingEvent event) {
        onServerStopping(event.getServer());
    }

    // ------------------------------------------------------------------
    // Attivazione/disattivazione modulo
    // ------------------------------------------------------------------

    public static void onModuleStateChanged(MinecraftServer server, boolean enabled) {
        if (!enabled) {
            if (server != null) {
                unlockAll(server);
            } else {
                SESSIONS.clear();
                RETURN_POINTS.clear();
            }
            PREMIUM_PENDING.clear();
            ServerWelcomeMod.LOGGER.info("Login: modulo disattivato (accesso libero, nessuna richiesta di password)");
            return;
        }
        ServerWelcomeMod.LOGGER.info("Login: modulo attivato");
        if (server == null || server.usesAuthentication()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SESSIONS.remove(player.getUUID());
            beginSession(player, false, false);
        }
    }

    private static void unlockAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            LoginSession session = SESSIONS.remove(player.getUUID());
            ReturnPoint point = RETURN_POINTS.remove(player.getUUID());
            if (point != null) {
                if (teleportToReturnPoint(player, point)) {
                    clearPersistedReturn(player);
                } else if (session != null && !session.authenticated) {
                    // Se il ritorno non riesce, il player resta libero ma la posizione
                    // salvata rimane nel persistent data per il prossimo accesso.
                    ConfigManager.debug("Login: ritorno alla posizione salvata non riuscito per {}",
                            player.getGameProfile().name());
                }
            }
            if (session != null && !session.authenticated) {
                player.setInvulnerable(session.originalInvulnerable);
                player.resetFallDistance();
            }
        }
        SESSIONS.clear();
        RETURN_POINTS.clear();
    }

    // ------------------------------------------------------------------
    // Join / logout / tick
    // ------------------------------------------------------------------

    public static void onPlayerJoined(ServerPlayer player) {
        if (player == null) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (server != null) {
            // Dopo un arresto anomalo il playerdata puo' contenere ancora la posizione dello
            // spawn di login: il punto salvato nel persistent data permette di recuperare
            // l'ultima posizione reale nel mondo.
            ReturnPoint recovered = peekPersistedReturn(player, server);
            if (recovered != null && teleportToReturnPoint(player, recovered)) {
                clearPersistedReturn(player);
                ServerWelcomeMod.LOGGER.info(
                        "Login: {} riportato all'ultima posizione salvata prima dello spawn di login",
                        player.getGameProfile().name());
            }
        }
        if (!ModuleManager.isActive(ModuleId.LOGIN)) {
            return;
        }
        if (server != null && server.usesAuthentication()) {
            // Server online-mode: tutti i player sono gia' verificati da Mojang.
            LoginSession session = new LoginSession(player.getGameProfile().name(),
                    System.currentTimeMillis(), player.isInvulnerable());
            session.authenticated = true;
            SESSIONS.put(player.getUUID(), session);
            return;
        }
        String name = player.getGameProfile().name();
        long now = System.currentTimeMillis();
        Long lockedUntil = LOCKOUTS.get(lockoutKey(player));
        if (lockedUntil != null) {
            if (lockedUntil > now) {
                int seconds = remainingSeconds(lockedUntil, now);
                disconnect(player, "login.lockout.kick", seconds);
                ServerWelcomeMod.LOGGER.info("Login: {} rifiutato per blocco attivo ({}s rimanenti)", name, seconds);
                return;
            }
            LOCKOUTS.remove(lockoutKey(player));
        }
        boolean premiumVerified = consumePendingPremium(name);
        beginSession(player, premiumVerified, true);
    }

    private static void beginSession(ServerPlayer player, boolean premiumVerified, boolean fromJoin) {
        String name = player.getGameProfile().name();
        long now = System.currentTimeMillis();
        LoginSession session = new LoginSession(name, now, player.isInvulnerable());
        SESSIONS.put(player.getUUID(), session);
        if (premiumVerified) {
            session.authenticated = true;
            updateLastLogin(name);
            send(player, "login.join.premiumOk", ChatFormatting.GREEN, name);
            SoundService.success(player);
            ServerWelcomeMod.LOGGER.info("Login: {} autenticato come premium (verifica Mojang riuscita)", name);
            return;
        }
        if (fromJoin) {
            RETURN_POINTS.remove(player.getUUID());
            ReturnPoint returnPoint = applyLoginSpawn(player);
            if (returnPoint != null) {
                RETURN_POINTS.put(player.getUUID(), returnPoint);
                storePersistedReturn(player, returnPoint);
            }
        }
        if (!session.lockCaptured) {
            captureLockPosition(player, session);
        }
        Optional<LoginAccounts.Account> account = accounts.find(name);
        String timeout = String.valueOf(config.loginTimeoutSeconds());
        if (account.isPresent() && account.get().hasPassword()) {
            if (account.get().premium()) {
                send(player, "login.join.loginPremium", ChatFormatting.YELLOW, name, timeout);
            } else {
                send(player, "login.join.login", ChatFormatting.YELLOW, name, timeout);
            }
            ServerWelcomeMod.LOGGER.info("Login: {} in attesa di login (account registrato{})", name,
                    account.get().premium() ? ", premium non verificato" : "");
        } else {
            send(player, "login.join.register", ChatFormatting.YELLOW, name,
                    String.valueOf(config.minPasswordLength()), timeout);
            ServerWelcomeMod.LOGGER.info("Login: {} in attesa di registrazione", name);
        }
        SoundService.click(player);
    }

    public static void onPlayerLoggedOut(ServerPlayer player) {
        if (player == null) {
            return;
        }
        SESSIONS.remove(player.getUUID());
        ReturnPoint point = RETURN_POINTS.remove(player.getUUID());
        if (point != null && restoreForRemoval(player, point)) {
            // Ripristina la posizione prima del salvataggio del playerdata (logout) e
            // rimuove il punto di ritorno persistente.
            clearPersistedReturn(player);
        }
    }

    /** Al momento dello stop del server riporta i player bloccati alla posizione salvata prima dello spawn di login. */
    public static void onServerStopping(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ReturnPoint point = RETURN_POINTS.remove(player.getUUID());
            if (point != null && restoreForRemoval(player, point)) {
                clearPersistedReturn(player);
            }
        }
    }

    public static void onServerTick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        if (!ModuleManager.isActive(ModuleId.LOGIN)) {
            if (!SESSIONS.isEmpty()) {
                unlockAll(server);
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (server.getTickCount() % 200 == 0) {
            LOCKOUTS.entrySet().removeIf(entry -> entry.getValue() <= now);
            PREMIUM_PENDING.entrySet().removeIf(entry -> now - entry.getValue() > PENDING_PREMIUM_TTL_MS);
        }
        LoginConfig.Data cfg = config;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            LoginSession session = SESSIONS.get(player.getUUID());
            if (session == null || session.authenticated) {
                continue;
            }
            if (now - session.joinedAtMillis > cfg.loginTimeoutSeconds() * 1000L) {
                SESSIONS.remove(player.getUUID());
                disconnect(player, "login.timeout.kick");
                ServerWelcomeMod.LOGGER.info("Login: {} disconnesso per timeout di autenticazione ({}s)",
                        session.name, cfg.loginTimeoutSeconds());
                continue;
            }
            if (!session.lockCaptured) {
                captureLockPosition(player, session);
            }
            player.setInvulnerable(true);
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            if (player.isPassenger()) {
                player.stopRiding();
            }
            boolean movedFromLock = player.level() != session.lockLevel
                    || player.position().distanceToSqr(session.x, session.y, session.z) > LOCK_POSITION_EPSILON_SQR;
            if (movedFromLock || session.positionCorrection.getAndSet(false)) {
                snapToLock(player, session);
            }
        }
    }

    private static void captureLockPosition(ServerPlayer player, LoginSession session) {
        session.lockLevel = player.level();
        session.x = player.getX();
        session.y = player.getY();
        session.z = player.getZ();
        session.yaw = player.getYRot();
        session.pitch = player.getXRot();
        session.lockCaptured = true;
    }

    /**
     * Riporta il player alla posizione bloccata inviando al client un pacchetto di
     * teletrasporto assoluto sulla posizione (la rotazione del client resta libera).
     */
    private static void snapToLock(ServerPlayer player, LoginSession session) {
        player.teleportTo(session.lockLevel, session.x, session.y, session.z,
                Relative.ROTATION, 0.0F, 0.0F, true);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    /**
     * Chiamato dal mixin a ogni pacchetto di movimento di un player bloccato (che viene
     * annullato): se il client dichiara di essersi spostato dalla posizione bloccata,
     * segna una correzione da inviare al prossimo tick, cosi' il client non vede il player
     * muoversi ma viene riportato indietro. Puo' essere chiamato da un thread di rete.
     */
    public static void onBlockedMove(ServerPlayer player, ServerboundMovePlayerPacket packet) {
        if (player == null || packet == null) {
            return;
        }
        LoginSession session = SESSIONS.get(player.getUUID());
        if (session == null || session.authenticated || !session.lockCaptured) {
            return;
        }
        double dx = packet.getX(session.x) - session.x;
        double dy = packet.getY(session.y) - session.y;
        double dz = packet.getZ(session.z) - session.z;
        if (dx * dx + dy * dy + dz * dz > LOCK_POSITION_EPSILON_SQR) {
            session.positionCorrection.set(true);
        }
    }

    // ------------------------------------------------------------------
    // Blocco dei player non autenticati (usato dai mixin)
    // ------------------------------------------------------------------

    /** {@code true} se il player e' online, il modulo e' attivo e non e' ancora autenticato. */
    public static boolean isLocked(ServerPlayer player) {
        if (player == null || !ModuleManager.isActive(ModuleId.LOGIN)) {
            return false;
        }
        LoginSession session = SESSIONS.get(player.getUUID());
        return session != null && !session.authenticated;
    }

    /** Comandi consentiti a un player non autenticato (login/register/premium e alias). */
    public static boolean isAllowedLockedCommand(String rawCommand) {
        if (rawCommand == null) {
            return false;
        }
        String command = rawCommand.trim();
        if (command.startsWith("/")) {
            command = command.substring(1).trim();
        }
        if (command.isEmpty()) {
            return false;
        }
        int space = command.indexOf(' ');
        String root = (space >= 0 ? command.substring(0, space) : command).toLowerCase(Locale.ROOT);
        return LOCKED_ALLOWED_COMMANDS.contains(root);
    }

    /** Ricorda al player bloccato (con throttling) che deve effettuare il login o registrarsi. */
    public static void remindLocked(ServerPlayer player) {
        if (player == null) {
            return;
        }
        LoginSession session = SESSIONS.get(player.getUUID());
        if (session == null || session.authenticated) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - session.lastRemindMillis < REMIND_INTERVAL_MS) {
            return;
        }
        session.lastRemindMillis = now;
        send(player, "login.reminder", ChatFormatting.YELLOW);
    }

    // ------------------------------------------------------------------
    // Handshake premium (chiamato dai mixin sul login vanilla)
    // ------------------------------------------------------------------

    /**
     * Condizione per l'handshake online-mode per-player: server offline-mode, modulo
     * Login attivo e username marcato premium. Chiamato dal mixin su
     * {@code ServerLoginPacketListenerImpl.handleHello}.
     */
    public static boolean usesPremiumHandshake(String username, MinecraftServer server) {
        if (username == null || username.isBlank() || server == null || server.usesAuthentication()) {
            return false;
        }
        if (!ModuleManager.isActive(ModuleId.LOGIN)) {
            return false;
        }
        return isPremiumMarked(username);
    }

    /** {@code true} se l'account (case-insensitive) e' marcato premium. */
    public static boolean isPremiumMarked(String username) {
        return accounts.find(username).map(LoginAccounts.Account::premium).orElse(false);
    }

    /**
     * Dopo la verifica Mojang (hasJoinedServer) il profilo ha l'UUID online: per un
     * account premium su server offline-mode viene convertito nell'UUID offline dello
     * stesso nome (mantenendo le proprieta' skin) e viene registrata la verifica in
     * attesa del join, cosi' il player entra senza password e conserva i suoi dati.
     */
    public static GameProfile prepareLoginProfile(GameProfile profile, MinecraftServer server) {
        if (profile == null || server == null || profile.name() == null) {
            return profile;
        }
        if (server.usesAuthentication() || !ModuleManager.isActive(ModuleId.LOGIN)) {
            return profile;
        }
        String name = profile.name();
        if (!isPremiumMarked(name)) {
            return profile;
        }
        GameProfile offline = UUIDUtil.createOfflineProfile(name);
        if (profile.id() != null && profile.id().equals(offline.id())) {
            // Chiamata offline (non verificata da Mojang): lascia il profilo invariato.
            return profile;
        }
        GameProfile converted = new GameProfile(offline.id(), name, profile.properties());
        PREMIUM_PENDING.put(LoginAccounts.key(name), System.currentTimeMillis());
        ServerWelcomeMod.LOGGER.info(
                "Login: verifica premium riuscita per {} (UUID Mojang {} convertito in UUID offline {} per mantenere i dati)",
                name, profile.id(), offline.id());
        return converted;
    }

    private static boolean consumePendingPremium(String name) {
        Long verifiedAt = PREMIUM_PENDING.remove(LoginAccounts.key(name));
        return verifiedAt != null && System.currentTimeMillis() - verifiedAt <= PENDING_PREMIUM_TTL_MS;
    }

    // ------------------------------------------------------------------
    // Comandi player (/register, /login, /changepassword, /premium)
    // ------------------------------------------------------------------

    public static int handleRegister(ServerPlayer player, String password, String confirm) {
        if (player == null || !ModuleManager.isActive(ModuleId.LOGIN)) {
            return 0;
        }
        LoginSession session = ensureSession(player);
        if (session.authenticated) {
            send(player, "login.alreadyAuthenticated", ChatFormatting.GRAY);
            SoundService.click(player);
            return 0;
        }
        String name = player.getGameProfile().name();
        Optional<LoginAccounts.Account> existing = accounts.find(name);
        if (existing.isPresent() && existing.get().hasPassword()) {
            send(player, "login.err.exists", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        String error = validateNewPassword(name, password, confirm);
        if (error != null) {
            send(player, error, ChatFormatting.RED,
                    String.valueOf(config.minPasswordLength()), String.valueOf(config.maxPasswordLength()));
            SoundService.error(player);
            return 0;
        }
        byte[] salt = Passwords.randomSalt();
        int iterations = Passwords.DEFAULT_ITERATIONS;
        String hash = Passwords.hashBase64(password, salt, iterations);
        String saltB64 = Passwords.encodeBase64(salt);
        long now = System.currentTimeMillis();
        boolean premium = existing.map(LoginAccounts.Account::premium).orElse(false);
        LoginAccounts.Account account = new LoginAccounts.Account(name, premium, saltB64, hash, iterations, now);
        if (!saveAccount(account)) {
            send(player, "login.err.save", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        finishAuthentication(player, session);
        send(player, "login.registered", ChatFormatting.GREEN);
        SoundService.success(player);
        ServerWelcomeMod.LOGGER.info("Login: {} ha registrato la password (account creato)", name);
        return 1;
    }

    public static int handleLogin(ServerPlayer player, String password) {
        if (player == null || !ModuleManager.isActive(ModuleId.LOGIN)) {
            return 0;
        }
        LoginSession session = ensureSession(player);
        if (session.authenticated) {
            send(player, "login.alreadyAuthenticated", ChatFormatting.GRAY);
            SoundService.click(player);
            return 0;
        }
        long now = System.currentTimeMillis();
        String key = lockoutKey(player);
        Long until = LOCKOUTS.get(key);
        if (until != null) {
            if (until > now) {
                send(player, "login.err.lockout", ChatFormatting.RED, String.valueOf(remainingSeconds(until, now)));
                SoundService.error(player);
                return 0;
            }
            LOCKOUTS.remove(key);
        }
        String name = player.getGameProfile().name();
        Optional<LoginAccounts.Account> existing = accounts.find(name);
        if (existing.isEmpty() || !existing.get().hasPassword()) {
            send(player, "login.err.notRegistered", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        LoginAccounts.Account account = existing.get();
        boolean valid = Passwords.verify(password, account.salt(), account.hash(), account.iterations());
        if (!valid) {
            session.failedAttempts++;
            int max = config.maxLoginAttempts();
            int remaining = max - session.failedAttempts;
            ServerWelcomeMod.LOGGER.info("Login: {} password errata (tentativo {}/{})", name, session.failedAttempts, max);
            if (remaining <= 0) {
                long lockUntil = now + config.lockoutSeconds() * 1000L;
                LOCKOUTS.put(key, lockUntil);
                session.failedAttempts = 0;
                SESSIONS.remove(player.getUUID());
                int seconds = config.lockoutSeconds();
                disconnect(player, "login.lockout.kick", seconds);
                ServerWelcomeMod.LOGGER.info("Login: {} bloccato per {}s dopo troppi tentativi falliti", name, seconds);
            } else {
                send(player, "login.err.wrongPassword", ChatFormatting.RED, String.valueOf(remaining));
            }
            SoundService.error(player);
            return 0;
        }
        LOCKOUTS.remove(key);
        session.failedAttempts = 0;
        updateLastLogin(name);
        finishAuthentication(player, session);
        send(player, "login.loggedIn", ChatFormatting.GREEN);
        SoundService.success(player);
        ServerWelcomeMod.LOGGER.info("Login: {} autenticato con password", name);
        return 1;
    }

    public static int handleChangePassword(ServerPlayer player, String oldPassword, String newPassword) {
        if (player == null || !ModuleManager.isActive(ModuleId.LOGIN)) {
            return 0;
        }
        LoginSession session = SESSIONS.get(player.getUUID());
        if (session == null || !session.authenticated) {
            send(player, "login.err.mustLogin", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        String name = player.getGameProfile().name();
        Optional<LoginAccounts.Account> existing = accounts.find(name);
        if (existing.isEmpty() || !existing.get().hasPassword()) {
            send(player, "login.err.notRegistered", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        LoginAccounts.Account account = existing.get();
        if (!Passwords.verify(oldPassword, account.salt(), account.hash(), account.iterations())) {
            send(player, "login.err.wrongOldPassword", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        String error = validateNewPassword(name, newPassword, newPassword);
        if (error != null) {
            send(player, error, ChatFormatting.RED,
                    String.valueOf(config.minPasswordLength()), String.valueOf(config.maxPasswordLength()));
            SoundService.error(player);
            return 0;
        }
        if (newPassword.equals(oldPassword)) {
            send(player, "login.err.samePassword", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        byte[] salt = Passwords.randomSalt();
        int iterations = Passwords.DEFAULT_ITERATIONS;
        String hash = Passwords.hashBase64(newPassword, salt, iterations);
        LoginAccounts.Account updated = account.withPassword(Passwords.encodeBase64(salt), hash, iterations);
        if (!saveAccount(updated)) {
            send(player, "login.err.save", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        send(player, "login.changed", ChatFormatting.GREEN);
        SoundService.success(player);
        ServerWelcomeMod.LOGGER.info("Login: {} ha cambiato la password", name);
        return 1;
    }

    public static int handlePremiumInfo(ServerPlayer player) {
        if (player == null || !ModuleManager.isActive(ModuleId.LOGIN)) {
            return 0;
        }
        LoginSession session = ensureSession(player);
        if (player.level().getServer() != null && player.level().getServer().usesAuthentication()) {
            send(player, "login.premium.onlineMode", ChatFormatting.GRAY);
            SoundService.click(player);
            return 1;
        }
        if (!session.authenticated) {
            send(player, "login.premium.err.locked", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        String name = player.getGameProfile().name();
        Optional<LoginAccounts.Account> existing = accounts.find(name);
        if (existing.isEmpty() || !existing.get().hasPassword()) {
            send(player, "login.premium.err.noAccount", ChatFormatting.YELLOW);
            SoundService.error(player);
            return 0;
        }
        if (existing.get().premium()) {
            send(player, "login.premium.already", ChatFormatting.GRAY);
            SoundService.click(player);
            return 1;
        }
        send(player, "login.premium.info", ChatFormatting.YELLOW);
        SoundService.click(player);
        return 1;
    }

    public static int handlePremiumConfirm(ServerPlayer player) {
        if (player == null || !ModuleManager.isActive(ModuleId.LOGIN)) {
            return 0;
        }
        LoginSession session = ensureSession(player);
        MinecraftServer server = player.level().getServer();
        if (server != null && server.usesAuthentication()) {
            send(player, "login.premium.onlineMode", ChatFormatting.GRAY);
            SoundService.click(player);
            return 1;
        }
        if (!session.authenticated) {
            send(player, "login.premium.err.locked", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        String name = player.getGameProfile().name();
        Optional<LoginAccounts.Account> existing = accounts.find(name);
        if (existing.isEmpty() || !existing.get().hasPassword()) {
            send(player, "login.premium.err.noAccount", ChatFormatting.YELLOW);
            SoundService.error(player);
            return 0;
        }
        LoginAccounts.Account account = existing.get();
        if (account.premium()) {
            send(player, "login.premium.already", ChatFormatting.GRAY);
            SoundService.click(player);
            return 1;
        }
        if (!saveAccount(account.withPremium(true))) {
            send(player, "login.err.save", ChatFormatting.RED);
            SoundService.error(player);
            return 0;
        }
        SESSIONS.remove(player.getUUID());
        ServerWelcomeMod.LOGGER.info("Login: {} ha attivato la verifica premium (riconosciuto al prossimo accesso)", name);
        disconnect(player, "login.premium.kick");
        return 1;
    }

    // ------------------------------------------------------------------
    // Comandi admin (/utils login settings|timeout|lockout|status|reset|unpremium)
    // ------------------------------------------------------------------

    public static int adminSettings(CommandSourceStack source) {
        LoginConfig.Data cfg = config;
        sendSource(source, "login.admin.settings", ChatFormatting.AQUA,
                String.valueOf(cfg.loginTimeoutSeconds()), String.valueOf(cfg.lockoutSeconds()),
                String.valueOf(cfg.maxLoginAttempts()), String.valueOf(cfg.minPasswordLength()),
                String.valueOf(cfg.maxPasswordLength()));
        sendSpawnStatus(source);
        return 1;
    }

    public static int adminSpawnStatus(CommandSourceStack source) {
        sendSpawnStatus(source);
        return 1;
    }

    private static void sendSpawnStatus(CommandSourceStack source) {
        LoginConfig.Data cfg = config;
        if (!cfg.loginSpawnActive()) {
            sendSource(source, "login.admin.spawn.notSet", ChatFormatting.GRAY);
            return;
        }
        sendSource(source, "login.admin.spawn.status", ChatFormatting.AQUA,
                cfg.loginSpawnWorld().toString(),
                String.valueOf(cfg.loginSpawnX()), String.valueOf(cfg.loginSpawnY()),
                String.valueOf(cfg.loginSpawnZ()),
                formatRotation(cfg.loginSpawnYaw()), formatRotation(cfg.loginSpawnPitch()));
    }

    /** Imposta lo spawn di login sul blocco dove si trova il player indicato. */
    public static int adminSetLoginSpawn(CommandSourceStack source, ServerPlayer target) {
        if (target == null) {
            sendSource(source, "login.admin.spawn.err.playerOnly", ChatFormatting.RED);
            return 0;
        }
        MinecraftServer server = target.level().getServer();
        if (server == null) {
            sendSource(source, "login.err.saveConfig", ChatFormatting.RED);
            return 0;
        }
        BlockPos pos = target.blockPosition();
        Identifier world = target.level().dimension().identifier();
        float yaw = target.getYRot();
        float pitch = target.getXRot();
        LoginConfig.Data next = config.withLoginSpawn(true, world,
                pos.getX(), pos.getY(), pos.getZ(), yaw, pitch);
        if (!saveConfig(next)) {
            sendSource(source, "login.err.saveConfig", ChatFormatting.RED);
            return 0;
        }
        config = next;
        sendSource(source, "login.admin.spawn.ok", ChatFormatting.GREEN,
                world.toString(), String.valueOf(pos.getX()), String.valueOf(pos.getY()),
                String.valueOf(pos.getZ()), formatRotation(yaw), formatRotation(pitch));
        ServerWelcomeMod.LOGGER.info(
                "Comando login spawn di {}: spawn di login impostato in {} ({}, {}, {}) yaw={} pitch={} (posizione di {})",
                source.getTextName(), world, pos.getX(), pos.getY(), pos.getZ(), yaw, pitch,
                target.getGameProfile().name());
        return 1;
    }

    /** Disattiva lo spawn di login (i player non autenticati restano nel punto di join). */
    public static int adminClearLoginSpawn(CommandSourceStack source) {
        LoginConfig.Data old = config;
        if (!old.loginSpawnActive()) {
            sendSource(source, "login.admin.spawn.notSet", ChatFormatting.GRAY);
            return 1;
        }
        LoginConfig.Data next = old.withLoginSpawn(false, old.loginSpawnWorld(),
                old.loginSpawnX(), old.loginSpawnY(), old.loginSpawnZ(),
                old.loginSpawnYaw(), old.loginSpawnPitch());
        if (!saveConfig(next)) {
            sendSource(source, "login.err.saveConfig", ChatFormatting.RED);
            return 0;
        }
        config = next;
        sendSource(source, "login.admin.spawn.cleared", ChatFormatting.GREEN);
        ServerWelcomeMod.LOGGER.info("Comando login spawn di {}: spawn di login disattivato",
                source.getTextName());
        return 1;
    }

    private static String formatRotation(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    public static int adminSetTimeout(CommandSourceStack source, int seconds) {
        if (seconds < LoginConfig.MIN_LOGIN_TIMEOUT_SECONDS || seconds > LoginConfig.MAX_LOGIN_TIMEOUT_SECONDS) {
            sendSource(source, "login.err.timeout", ChatFormatting.RED,
                    String.valueOf(LoginConfig.MIN_LOGIN_TIMEOUT_SECONDS),
                    String.valueOf(LoginConfig.MAX_LOGIN_TIMEOUT_SECONDS));
            return 0;
        }
        LoginConfig.Data old = config;
        LoginConfig.Data next = old.withLoginTimeoutSeconds(seconds);
        if (!saveConfig(next)) {
            sendSource(source, "login.err.saveConfig", ChatFormatting.RED);
            return 0;
        }
        config = next;
        sendSource(source, "login.admin.timeout.ok", ChatFormatting.GREEN, String.valueOf(seconds));
        ServerWelcomeMod.LOGGER.info("Comando login timeout di {}: timer di login impostato a {}s",
                source.getTextName(), seconds);
        return 1;
    }

    public static int adminSetLockout(CommandSourceStack source, int seconds) {
        if (seconds < LoginConfig.MIN_LOCKOUT_SECONDS || seconds > LoginConfig.MAX_LOCKOUT_SECONDS) {
            sendSource(source, "login.err.lockoutSetting", ChatFormatting.RED,
                    String.valueOf(LoginConfig.MIN_LOCKOUT_SECONDS),
                    String.valueOf(LoginConfig.MAX_LOCKOUT_SECONDS));
            return 0;
        }
        LoginConfig.Data old = config;
        LoginConfig.Data next = old.withLockoutSeconds(seconds);
        if (!saveConfig(next)) {
            sendSource(source, "login.err.saveConfig", ChatFormatting.RED);
            return 0;
        }
        config = next;
        sendSource(source, "login.admin.lockoutSetting.ok", ChatFormatting.GREEN, String.valueOf(seconds));
        ServerWelcomeMod.LOGGER.info("Comando login lockout di {}: blocco tentativi impostato a {}s",
                source.getTextName(), seconds);
        return 1;
    }

    private static synchronized boolean saveConfig(LoginConfig.Data data) {
        ensurePaths();
        try {
            LoginConfig.save(configPath, data);
            return true;
        } catch (IOException e) {
            ServerWelcomeMod.LOGGER.error("Salvataggio di {} fallito: {}", configPath, compactMessage(e));
            return false;
        }
    }

    public static List<String> knownNames() {
        Set<String> names = new LinkedHashSet<>();
        for (String name : accounts.names()) {
            names.add(name);
        }
        // I player online vengono aggiunti dal comando con il server corrente.
        return List.copyOf(names);
    }

    public static int adminStatus(CommandSourceStack source, String targetName) {
        Optional<LoginAccounts.Account> account = accounts.find(targetName);
        ServerPlayer online = findOnlinePlayer(source.getServer(), targetName);
        if (account.isEmpty() && online == null) {
            sendSource(source, "login.admin.notFound", ChatFormatting.RED, targetName);
            return 0;
        }
        String name = account.map(LoginAccounts.Account::name)
                .orElseGet(() -> online.getGameProfile().name());
        String yes = Messages.tr(Lang.forSource(source), "common.yes");
        String no = "no";
        boolean registered = account.isPresent() && account.get().hasPassword();
        boolean premium = account.isPresent() && account.get().premium();
        long last = account.map(LoginAccounts.Account::lastLoginMillis).orElse(0L);
        String lastText = last <= 0L ? Messages.tr(Lang.forSource(source), "login.admin.lastNever")
                : LAST_LOGIN_FORMAT.format(Instant.ofEpochMilli(last));
        String lockText = Messages.tr(Lang.forSource(source), "common.none");
        if (online != null) {
            Long until = LOCKOUTS.get(lockoutKey(online));
            if (until != null && until > System.currentTimeMillis()) {
                lockText = Messages.tr(Lang.forSource(source), "login.admin.lockout",
                        String.valueOf(remainingSeconds(until, System.currentTimeMillis())));
            }
        }
        sendSource(source, "login.admin.status", ChatFormatting.AQUA, name,
                registered ? yes : no, premium ? yes : no, lastText, lockText);
        ConfigManager.debug("Comando login status di {}: {} registrato={} premium={}",
                source.getTextName(), name, registered, premium);
        return 1;
    }

    public static int adminReset(CommandSourceStack source, String targetName) {
        Optional<LoginAccounts.Account> existing = accounts.find(targetName);
        if (existing.isEmpty()) {
            sendSource(source, "login.admin.notFound", ChatFormatting.RED, targetName);
            return 0;
        }
        LoginAccounts.Account account = existing.get();
        if (!saveAccount(account.withoutPassword())) {
            sendSource(source, "login.err.save", ChatFormatting.RED);
            return 0;
        }
        ServerPlayer online = findOnlinePlayer(source.getServer(), account.name());
        if (online != null) {
            SESSIONS.remove(online.getUUID());
            disconnect(online, "login.admin.kickedReset");
        }
        sendSource(source, "login.admin.reset.ok", ChatFormatting.GREEN, account.name());
        if (account.premium()) {
            sendSource(source, "login.admin.reset.premiumNote", ChatFormatting.YELLOW, account.name());
        }
        ServerWelcomeMod.LOGGER.info("Comando login reset di {}: password di {} resettata",
                source.getTextName(), account.name());
        return 1;
    }

    public static int adminUnpremium(CommandSourceStack source, String targetName) {
        Optional<LoginAccounts.Account> existing = accounts.find(targetName);
        if (existing.isEmpty()) {
            sendSource(source, "login.admin.notFound", ChatFormatting.RED, targetName);
            return 0;
        }
        LoginAccounts.Account account = existing.get();
        if (!account.premium()) {
            sendSource(source, "login.admin.unpremium.already", ChatFormatting.GRAY, account.name());
            return 1;
        }
        if (!saveAccount(account.withPremium(false))) {
            sendSource(source, "login.err.save", ChatFormatting.RED);
            return 0;
        }
        ServerPlayer online = findOnlinePlayer(source.getServer(), account.name());
        if (online != null) {
            SESSIONS.remove(online.getUUID());
            disconnect(online, "login.admin.kickedUnpremium");
        }
        sendSource(source, "login.admin.unpremium.ok", ChatFormatting.GREEN, account.name());
        ServerWelcomeMod.LOGGER.info("Comando login unpremium di {}: verifica premium rimossa per {}",
                source.getTextName(), account.name());
        return 1;
    }

    private static ServerPlayer findOnlinePlayer(MinecraftServer server, String name) {
        if (server == null || server.getPlayerList() == null || name == null) {
            return null;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.getGameProfile().name().equalsIgnoreCase(name.trim())) {
                return player;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Utility interne
    // ------------------------------------------------------------------

    private static LoginSession ensureSession(ServerPlayer player) {
        LoginSession session = SESSIONS.get(player.getUUID());
        if (session != null) {
            return session;
        }
        MinecraftServer server = player.level().getServer();
        if (server != null && server.usesAuthentication()) {
            session = new LoginSession(player.getGameProfile().name(), System.currentTimeMillis(),
                    player.isInvulnerable());
            session.authenticated = true;
            SESSIONS.put(player.getUUID(), session);
            return session;
        }
        beginSession(player, false, false);
        session = SESSIONS.get(player.getUUID());
        if (session == null) {
            session = new LoginSession(player.getGameProfile().name(), System.currentTimeMillis(),
                    player.isInvulnerable());
            SESSIONS.put(player.getUUID(), session);
        }
        return session;
    }

    private static void finishAuthentication(ServerPlayer player, LoginSession session) {
        session.authenticated = true;
        session.failedAttempts = 0;
        player.setInvulnerable(session.originalInvulnerable);
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        ReturnPoint point = RETURN_POINTS.remove(player.getUUID());
        if (point != null && teleportToReturnPoint(player, point)) {
            clearPersistedReturn(player);
        }
    }

    // ------------------------------------------------------------------
    // Spawn di login: teletrasporto, ritorno e persistenza
    // ------------------------------------------------------------------

    /**
     * Porta il player allo spawn di login configurato (centro del blocco, stessa convenzione
     * dello spawn del server) e restituisce la posizione da cui e' stato prelevato, oppure
     * {@code null} se lo spawn non e' attivo o il teletrasporto non e' riuscito.
     */
    private static ReturnPoint applyLoginSpawn(ServerPlayer player) {
        LoginConfig.Data cfg = config;
        if (!cfg.loginSpawnActive()) {
            return null;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return null;
        }
        ServerLevel target = resolveLevel(server, cfg.loginSpawnWorld());
        if (target == null) {
            ServerWelcomeMod.LOGGER.warn(
                    "Login: spawn di login attivo in {} ma la dimensione non e' caricata: {} resta nel punto di join",
                    cfg.loginSpawnWorld(), player.getGameProfile().name());
            return null;
        }
        ReturnPoint point = new ReturnPoint(player.level(), player.getX(), player.getY(), player.getZ(),
                player.getYRot(), player.getXRot());
        double x = cfg.loginSpawnX() + 0.5;
        double y = cfg.loginSpawnY();
        double z = cfg.loginSpawnZ() + 0.5;
        boolean teleported;
        try {
            teleported = player.teleportTo(target, x, y, z, Set.of(),
                    cfg.loginSpawnYaw(), cfg.loginSpawnPitch(), true);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Login: teletrasporto allo spawn di login fallito per {}",
                    player.getGameProfile().name(), e);
            return null;
        }
        if (!teleported) {
            ServerWelcomeMod.LOGGER.warn(
                    "Login: teletrasporto allo spawn di login rifiutato per {}: resta nel punto di join",
                    player.getGameProfile().name());
            return null;
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        ConfigManager.debug("Login: {} portato allo spawn di login in {} ({}, {}, {})",
                player.getGameProfile().name(), cfg.loginSpawnWorld(), cfg.loginSpawnX(), cfg.loginSpawnY(),
                cfg.loginSpawnZ());
        return point;
    }

    /** Teletrasporto online verso la posizione salvata (usato dopo il login e quando il modulo viene disattivato). */
    private static boolean teleportToReturnPoint(ServerPlayer player, ReturnPoint point) {
        if (player == null || point == null) {
            return false;
        }
        try {
            boolean ok = player.teleportTo(point.level(), point.x(), point.y(), point.z(),
                    Set.of(), point.yaw(), point.pitch(), true);
            if (!ok) {
                ServerWelcomeMod.LOGGER.warn("Login: ritorno alla posizione salvata rifiutato per {}",
                        player.getGameProfile().name());
                return false;
            }
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            return true;
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Login: ritorno alla posizione salvata fallito per {}",
                    player.getGameProfile().name(), e);
            return false;
        }
    }

    /**
     * Ripristina la posizione prima che il player venga salvato e rimosso (logout, stop del
     * server): nello stesso livello basta aggiornare la posizione dell'entita', in un'altra
     * dimensione serve il teletrasporto per aggiornare anche la dimensione salvata.
     */
    private static boolean restoreForRemoval(ServerPlayer player, ReturnPoint point) {
        if (player == null || point == null) {
            return false;
        }
        if (player.level() == point.level()) {
            player.snapTo(point.x(), point.y(), point.z(), point.yaw(), point.pitch());
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            return true;
        }
        return teleportToReturnPoint(player, point);
    }

    private static ServerLevel resolveLevel(MinecraftServer server, Identifier dimension) {
        if (server == null || dimension == null) {
            return null;
        }
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, dimension);
        return server.getLevel(key);
    }

    private static void storePersistedReturn(ServerPlayer player, ReturnPoint point) {
        CompoundTag root = InternalGroups.persistedDataOrCreate(player);
        CompoundTag tag = new CompoundTag();
        tag.putString("world", point.level().dimension().identifier().toString());
        tag.putDouble("x", point.x());
        tag.putDouble("y", point.y());
        tag.putDouble("z", point.z());
        tag.putFloat("yaw", point.yaw());
        tag.putFloat("pitch", point.pitch());
        root.put(PERSIST_RETURN_KEY, tag);
    }

    private static void clearPersistedReturn(ServerPlayer player) {
        if (player == null) {
            return;
        }
        InternalGroups.persistedDataOrCreate(player).remove(PERSIST_RETURN_KEY);
    }

    private static ReturnPoint peekPersistedReturn(ServerPlayer player, MinecraftServer server) {
        CompoundTag root = InternalGroups.persistedData(player).orElse(null);
        if (root == null) {
            return null;
        }
        CompoundTag tag = root.getCompound(PERSIST_RETURN_KEY).orElse(null);
        if (tag == null) {
            return null;
        }
        String worldText = tag.getString("world").orElse("");
        Identifier world = Identifier.tryParse(worldText);
        ServerLevel level = resolveLevel(server, world);
        if (level == null) {
            ServerWelcomeMod.LOGGER.warn(
                    "Login: posizione salvata prima dello spawn di login non valida (dimensione '{}'): ignoro",
                    worldText);
            return null;
        }
        double x = tag.getDoubleOr("x", Double.NaN);
        double y = tag.getDoubleOr("y", Double.NaN);
        double z = tag.getDoubleOr("z", Double.NaN);
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            ServerWelcomeMod.LOGGER.warn(
                    "Login: posizione salvata prima dello spawn di login non valida (coordinate non finite): ignoro");
            return null;
        }
        float yaw = tag.getFloatOr("yaw", 0.0F);
        float pitch = tag.getFloatOr("pitch", 0.0F);
        return new ReturnPoint(level, x, y, z,
                Float.isFinite(yaw) ? yaw : 0.0F, Float.isFinite(pitch) ? pitch : 0.0F);
    }

    private static String validateNewPassword(String username, String password, String confirm) {
        LoginConfig.Data cfg = config;
        if (password == null || password.isEmpty()) {
            return "login.err.passwordLength";
        }
        if (password.length() < cfg.minPasswordLength() || password.length() > cfg.maxPasswordLength()) {
            return "login.err.passwordLength";
        }
        if (confirm != null && !password.equals(confirm)) {
            return "login.err.passwordMismatch";
        }
        if (username != null && password.equalsIgnoreCase(username)) {
            return "login.err.passwordUsername";
        }
        return null;
    }

    private static String lockoutKey(ServerPlayer player) {
        return LoginAccounts.key(player.getGameProfile().name()) + "|" + player.getIpAddress();
    }

    private static int remainingSeconds(long untilMillis, long nowMillis) {
        return (int) Math.max(1L, (untilMillis - nowMillis + 999L) / 1000L);
    }

    private static void updateLastLogin(String name) {
        Optional<LoginAccounts.Account> existing = accounts.find(name);
        if (existing.isEmpty()) {
            return;
        }
        saveAccount(existing.get().withLastLogin(System.currentTimeMillis()));
    }

    private static synchronized boolean saveAccount(LoginAccounts.Account updated) {
        ensurePaths();
        List<LoginAccounts.Account> next = new ArrayList<>(accounts.accounts());
        boolean replaced = false;
        for (int i = 0; i < next.size(); i++) {
            if (LoginAccounts.key(next.get(i).name()).equals(LoginAccounts.key(updated.name()))) {
                next.set(i, updated);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            next.add(updated);
        }
        try {
            LoginAccounts.save(accountsPath, next);
            accounts = LoginAccounts.of(next);
            return true;
        } catch (IOException e) {
            ServerWelcomeMod.LOGGER.error("Salvataggio di {} fallito: {}", accountsPath, compactMessage(e));
            return false;
        }
    }

    private static void send(ServerPlayer player, String key, ChatFormatting color, Object... args) {
        if (player == null) {
            return;
        }
        player.sendSystemMessage(Component.literal(PREFIX).withStyle(ChatFormatting.AQUA)
                .append(Component.literal(Messages.tr(Lang.forPlayer(player), key, args)).withStyle(color)));
    }

    private static void disconnect(ServerPlayer player, String key, Object... args) {
        if (player == null || player.connection == null) {
            return;
        }
        Component message = Component.literal(PREFIX).withStyle(ChatFormatting.AQUA)
                .append(Component.literal(Messages.tr(Lang.forPlayer(player), key, args)).withStyle(ChatFormatting.RED));
        player.connection.disconnect(message);
    }

    private static void sendSource(CommandSourceStack source, String key, ChatFormatting color, Object... args) {
        Component message = Component.literal("[Server Utils] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(Messages.tr(Lang.forSource(source), key, args)).withStyle(color));
        source.sendSuccess(() -> message, false);
    }

    private static String compactMessage(Throwable error) {
        if (error == null) {
            return "errore sconosciuto";
        }
        String message = error.getMessage();
        if (message == null || message.isBlank()) {
            message = error.getClass().getSimpleName();
        }
        return message.replace('\r', ' ').replace('\n', ' ').replaceAll(" {2,}", " ").trim();
    }
}
