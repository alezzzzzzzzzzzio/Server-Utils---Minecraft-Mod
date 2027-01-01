package com.serverwelcome.login;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;

/**
 * Impostazioni del modulo Login ({@code config/serverwelcome-login.toml}): lunghezza
 * minima/massima della password, tentativi massimi, durata del blocco dopo troppi
 * tentativi falliti, timeout di autenticazione dopo il join e spawn di login/registrazione
 * (dove vengono portati temporaneamente i player non autenticati, riportandoli alla loro
 * posizione al termine). I valori non validi usano il default con un avviso; il file
 * viene riscritto in formato canonico dai comandi.
 */
public final class LoginConfig {
    public static final String FILE_NAME = "serverwelcome-login.toml";
    public static final int DEFAULT_MIN_PASSWORD_LENGTH = 8;
    public static final int MIN_PASSWORD_LENGTH = 4;
    public static final int MAX_PASSWORD_LENGTH_LIMIT = 64;
    public static final int DEFAULT_MAX_PASSWORD_LENGTH = 64;
    public static final int MAX_PASSWORD_LENGTH_UPPER = 128;
    public static final int DEFAULT_MAX_LOGIN_ATTEMPTS = 5;
    public static final int MIN_LOGIN_ATTEMPTS = 1;
    public static final int MAX_LOGIN_ATTEMPTS = 20;
    public static final int DEFAULT_LOCKOUT_SECONDS = 60;
    public static final int MIN_LOCKOUT_SECONDS = 1;
    public static final int MAX_LOCKOUT_SECONDS = 86_400;
    public static final int DEFAULT_LOGIN_TIMEOUT_SECONDS = 120;
    public static final int MIN_LOGIN_TIMEOUT_SECONDS = 10;
    public static final int MAX_LOGIN_TIMEOUT_SECONDS = 3600;
    public static final boolean DEFAULT_LOGIN_SPAWN_ACTIVE = false;
    public static final Identifier DEFAULT_LOGIN_SPAWN_WORLD = Identifier.withDefaultNamespace("overworld");
    public static final int DEFAULT_LOGIN_SPAWN_X = 0;
    public static final int DEFAULT_LOGIN_SPAWN_Y = 64;
    public static final int DEFAULT_LOGIN_SPAWN_Z = 0;
    public static final float DEFAULT_LOGIN_SPAWN_YAW = 0.0F;
    public static final float DEFAULT_LOGIN_SPAWN_PITCH = 0.0F;

    private static final String HEADER = """
            # Login di Server Utils: autenticazione sicura per server offline-mode (cracked)
            # e riconoscimento premium tramite verifica Mojang (/premium).
            #
            # Il modulo si attiva/disattiva con /utils module enable|disable login.
            # Gli account (hash PBKDF2-HMAC-SHA256, flag premium, ultimo accesso) sono in
            # serverwelcome-login-accounts.toml e si gestiscono con /register, /login,
            # /changepassword, /premium e /utils login status|reset|unpremium <player>.
            #
            # minPasswordLength     = lunghezza minima password (4..64; default 8)
            # maxPasswordLength     = lunghezza massima password (8..128; default 64)
            # maxLoginAttempts      = tentativi falliti prima del blocco (1..20; default 5)
            # lockoutSeconds        = durata del blocco dopo troppi tentativi (1..86400; default 60)
            # loginTimeoutSeconds   = tempo massimo per autenticarsi dopo il join (10..3600; default 120)
            # loginSpawnActive      = true per portare i player non autenticati allo spawn di login
            #                         e riportarli alla loro posizione dopo login/registrazione
            # loginSpawnWorld       = dimensione dello spawn di login (es. "minecraft:overworld")
            # loginSpawnX/Y/Z       = blocco dello spawn di login (coordinate intere del blocco)
            # loginSpawnYaw/Pitch   = rotazione dello spawn di login
            #
            # Lo spawn di login si imposta con /utils login spawn set [player] e si toglie con
            # /utils login spawn clear. Modificabile a mano e ricaricabile con /utils reload.
            """;

    public record Data(int minPasswordLength, int maxPasswordLength, int maxLoginAttempts,
            int lockoutSeconds, int loginTimeoutSeconds,
            boolean loginSpawnActive, Identifier loginSpawnWorld,
            int loginSpawnX, int loginSpawnY, int loginSpawnZ,
            float loginSpawnYaw, float loginSpawnPitch) {

        public Data withLoginTimeoutSeconds(int seconds) {
            return new Data(minPasswordLength, maxPasswordLength, maxLoginAttempts,
                    lockoutSeconds, seconds, loginSpawnActive, loginSpawnWorld,
                    loginSpawnX, loginSpawnY, loginSpawnZ, loginSpawnYaw, loginSpawnPitch);
        }

        public Data withLockoutSeconds(int seconds) {
            return new Data(minPasswordLength, maxPasswordLength, maxLoginAttempts,
                    seconds, loginTimeoutSeconds, loginSpawnActive, loginSpawnWorld,
                    loginSpawnX, loginSpawnY, loginSpawnZ, loginSpawnYaw, loginSpawnPitch);
        }

        public Data withLoginSpawn(boolean active, Identifier world, int x, int y, int z,
                float yaw, float pitch) {
            return new Data(minPasswordLength, maxPasswordLength, maxLoginAttempts,
                    lockoutSeconds, loginTimeoutSeconds, active, world,
                    x, y, z, yaw, pitch);
        }
    }

    public record LoadResult(Data data, boolean created, List<String> warnings) {}

    private LoginConfig() {}

    public static Data defaults() {
        return new Data(DEFAULT_MIN_PASSWORD_LENGTH, DEFAULT_MAX_PASSWORD_LENGTH,
                DEFAULT_MAX_LOGIN_ATTEMPTS, DEFAULT_LOCKOUT_SECONDS, DEFAULT_LOGIN_TIMEOUT_SECONDS,
                DEFAULT_LOGIN_SPAWN_ACTIVE, DEFAULT_LOGIN_SPAWN_WORLD,
                DEFAULT_LOGIN_SPAWN_X, DEFAULT_LOGIN_SPAWN_Y, DEFAULT_LOGIN_SPAWN_Z,
                DEFAULT_LOGIN_SPAWN_YAW, DEFAULT_LOGIN_SPAWN_PITCH);
    }

    public static LoadResult loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            Data defaults = defaults();
            save(file, defaults);
            return new LoadResult(defaults, true, List.of());
        }
        CommentedConfig root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = new TomlParser().parse(reader);
        }
        List<String> warnings = new ArrayList<>();
        int min = readInt(root == null ? null : root.get("minPasswordLength"), "minPasswordLength",
                DEFAULT_MIN_PASSWORD_LENGTH, MIN_PASSWORD_LENGTH, MAX_PASSWORD_LENGTH_LIMIT, warnings);
        int max = readInt(root == null ? null : root.get("maxPasswordLength"), "maxPasswordLength",
                DEFAULT_MAX_PASSWORD_LENGTH, 8, MAX_PASSWORD_LENGTH_UPPER, warnings);
        if (max < min) {
            int fixed = Math.max(min, DEFAULT_MAX_PASSWORD_LENGTH);
            warnings.add("maxPasswordLength=" + max + " minore di minPasswordLength=" + min + ": uso " + fixed);
            max = fixed;
        }
        int attempts = readInt(root == null ? null : root.get("maxLoginAttempts"), "maxLoginAttempts",
                DEFAULT_MAX_LOGIN_ATTEMPTS, MIN_LOGIN_ATTEMPTS, MAX_LOGIN_ATTEMPTS, warnings);
        int lockout = readInt(root == null ? null : root.get("lockoutSeconds"), "lockoutSeconds",
                DEFAULT_LOCKOUT_SECONDS, MIN_LOCKOUT_SECONDS, MAX_LOCKOUT_SECONDS, warnings);
        int timeout = readInt(root == null ? null : root.get("loginTimeoutSeconds"), "loginTimeoutSeconds",
                DEFAULT_LOGIN_TIMEOUT_SECONDS, MIN_LOGIN_TIMEOUT_SECONDS, MAX_LOGIN_TIMEOUT_SECONDS, warnings);
        boolean spawnActive = readBoolean(root == null ? null : root.get("loginSpawnActive"),
                "loginSpawnActive", DEFAULT_LOGIN_SPAWN_ACTIVE, warnings);
        Identifier spawnWorld = DEFAULT_LOGIN_SPAWN_WORLD;
        Object rawWorld = root == null ? null : root.get("loginSpawnWorld");
        if (rawWorld instanceof String text) {
            Identifier parsed = Identifier.tryParse(text.trim());
            if (parsed != null) {
                spawnWorld = parsed;
            } else {
                warnings.add("loginSpawnWorld non valido '" + text + "': uso " + spawnWorld);
            }
        } else if (rawWorld != null) {
            warnings.add("loginSpawnWorld: atteso un id di dimensione, uso " + spawnWorld);
        }
        int spawnX = readCoordinate(root == null ? null : root.get("loginSpawnX"), "loginSpawnX",
                DEFAULT_LOGIN_SPAWN_X, warnings);
        int spawnY = readCoordinate(root == null ? null : root.get("loginSpawnY"), "loginSpawnY",
                DEFAULT_LOGIN_SPAWN_Y, warnings);
        int spawnZ = readCoordinate(root == null ? null : root.get("loginSpawnZ"), "loginSpawnZ",
                DEFAULT_LOGIN_SPAWN_Z, warnings);
        float spawnYaw = readFloat(root == null ? null : root.get("loginSpawnYaw"), "loginSpawnYaw",
                DEFAULT_LOGIN_SPAWN_YAW, warnings);
        float spawnPitch = readFloat(root == null ? null : root.get("loginSpawnPitch"), "loginSpawnPitch",
                DEFAULT_LOGIN_SPAWN_PITCH, warnings);
        return new LoadResult(new Data(min, max, attempts, lockout, timeout,
                spawnActive, spawnWorld, spawnX, spawnY, spawnZ, spawnYaw, spawnPitch),
                false, List.copyOf(warnings));
    }

    private static int readInt(Object raw, String label, int fallback, int min, int max, List<String> warnings) {
        if (raw == null) {
            return fallback;
        }
        long value;
        if (raw instanceof Number number) {
            value = number.longValue();
        } else {
            warnings.add(label + " non numerico: uso " + fallback);
            return fallback;
        }
        if (value < min || value > max) {
            warnings.add(label + "=" + value + " fuori intervallo (" + min + ".." + max + "): uso " + fallback);
            return fallback;
        }
        return (int) value;
    }

    private static boolean readBoolean(Object raw, String label, boolean fallback, List<String> warnings) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Boolean value) {
            return value;
        }
        warnings.add(label + ": atteso true/false, uso " + fallback);
        return fallback;
    }

    private static int readCoordinate(Object raw, String label, int fallback, List<String> warnings) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (Double.isFinite(value)) {
                return (int) Math.round(value);
            }
        }
        warnings.add(label + ": atteso un numero intero, uso " + fallback);
        return fallback;
    }

    private static float readFloat(Object raw, String label, float fallback, List<String> warnings) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (Double.isFinite(value)) {
                return (float) value;
            }
        }
        warnings.add(label + ": atteso un numero, uso " + fallback);
        return fallback;
    }

    public static void save(Path file, Data data) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        sb.append("minPasswordLength = ").append(data.minPasswordLength()).append('\n');
        sb.append("maxPasswordLength = ").append(data.maxPasswordLength()).append('\n');
        sb.append("maxLoginAttempts = ").append(data.maxLoginAttempts()).append('\n');
        sb.append("lockoutSeconds = ").append(data.lockoutSeconds()).append('\n');
        sb.append("loginTimeoutSeconds = ").append(data.loginTimeoutSeconds()).append('\n');
        sb.append("loginSpawnActive = ").append(data.loginSpawnActive()).append('\n');
        sb.append("loginSpawnWorld = \"").append(data.loginSpawnWorld()).append("\"\n");
        sb.append("loginSpawnX = ").append(data.loginSpawnX()).append('\n');
        sb.append("loginSpawnY = ").append(data.loginSpawnY()).append('\n');
        sb.append("loginSpawnZ = ").append(data.loginSpawnZ()).append('\n');
        sb.append("loginSpawnYaw = ").append(Float.toString(data.loginSpawnYaw())).append('\n');
        sb.append("loginSpawnPitch = ").append(Float.toString(data.loginSpawnPitch())).append('\n');
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
    }
}
