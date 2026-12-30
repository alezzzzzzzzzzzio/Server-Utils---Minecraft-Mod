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

/**
 * Impostazioni del modulo Login ({@code config/serverwelcome-login.toml}): lunghezza
 * minima/massima della password, tentativi massimi, durata del blocco dopo troppi
 * tentativi falliti e timeout di autenticazione dopo il join. I valori non validi usano
 * il default con un avviso; il file viene riscritto in formato canonico dai comandi.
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
            #
            # Modificabile a mano e ricaricabile con /utils reload.
            """;

    public record Data(int minPasswordLength, int maxPasswordLength, int maxLoginAttempts,
            int lockoutSeconds, int loginTimeoutSeconds) {}

    public record LoadResult(Data data, boolean created, List<String> warnings) {}

    private LoginConfig() {}

    public static Data defaults() {
        return new Data(DEFAULT_MIN_PASSWORD_LENGTH, DEFAULT_MAX_PASSWORD_LENGTH,
                DEFAULT_MAX_LOGIN_ATTEMPTS, DEFAULT_LOCKOUT_SECONDS, DEFAULT_LOGIN_TIMEOUT_SECONDS);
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
        return new LoadResult(new Data(min, max, attempts, lockout, timeout), false, List.copyOf(warnings));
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
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
    }
}
