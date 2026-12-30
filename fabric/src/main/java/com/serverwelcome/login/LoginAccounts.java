package com.serverwelcome.login;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Account del modulo Login ({@code config/serverwelcome-login-accounts.toml}).
 *
 * <p>Ogni {@code [[accounts]]} contiene {@code name}, {@code premium}, {@code salt} e
 * {@code hash} (PBKDF2-HMAC-SHA256 in Base64), {@code iterations} e {@code lastLogin}
 * (epoch millis, 0 = mai). La chiave logica e' il nome in minuscolo; le password non
 * sono mai salvate in chiaro. Un account senza {@code salt}/{@code hash} e' "non
 * registrato" (dovra' usare /register al prossimo accesso).</p>
 */
public final class LoginAccounts {
    public static final String FILE_NAME = "serverwelcome-login-accounts.toml";

    private static final String HEADER = """
            # Account del modulo Login di Server Utils.
            #
            # Gestito dalla mod (/register, /login, /changepassword, /premium,
            # /utils login status|reset|unpremium <player>). Le password sono salvate solo
            # come hash PBKDF2-HMAC-SHA256 con salt casuale per account: non condividere
            # questo file e non modificarlo a mano se non necessario.
            #
            # name       = nome del player (chiave case-insensitive)
            # premium    = true se l'account e' stato attivato come premium (/premium confirm)
            # salt       = salt casuale Base64 (16 byte)
            # hash       = hash PBKDF2-HMAC-SHA256 Base64 (256 bit)
            # iterations = iterazioni PBKDF2
            # lastLogin  = ultimo accesso riuscito in epoch millis (0 = mai)
            """;

    public record Account(String name, boolean premium, String salt, String hash, int iterations,
            long lastLoginMillis) {
        public boolean hasPassword() {
            return salt != null && !salt.isBlank() && hash != null && !hash.isBlank();
        }

        public Account withPremium(boolean value) {
            return new Account(name, value, salt, hash, iterations, lastLoginMillis);
        }

        public Account withPassword(String newSalt, String newHash, int newIterations) {
            return new Account(name, premium, newSalt, newHash, newIterations, lastLoginMillis);
        }

        public Account withoutPassword() {
            return new Account(name, premium, "", "", iterations, lastLoginMillis);
        }

        public Account withLastLogin(long millis) {
            return new Account(name, premium, salt, hash, iterations, millis);
        }
    }

    public record LoadResult(LoginAccounts accounts, boolean created, List<String> warnings) {}

    private final List<Account> accounts;
    private final Map<String, Account> byKey;

    private LoginAccounts(List<Account> accounts) {
        this.accounts = List.copyOf(accounts);
        Map<String, Account> map = new LinkedHashMap<>();
        for (Account account : accounts) {
            map.put(key(account.name()), account);
        }
        this.byKey = Collections.unmodifiableMap(map);
    }

    public static LoginAccounts empty() {
        return new LoginAccounts(List.of());
    }

    public static LoginAccounts of(List<Account> accounts) {
        return new LoginAccounts(accounts);
    }

    public static String key(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    public List<Account> accounts() {
        return accounts;
    }

    public int size() {
        return accounts.size();
    }

    public int premiumCount() {
        int count = 0;
        for (Account account : accounts) {
            if (account.premium()) {
                count++;
            }
        }
        return count;
    }

    public Optional<Account> find(String name) {
        String k = key(name);
        return k.isEmpty() ? Optional.empty() : Optional.ofNullable(byKey.get(k));
    }

    public List<String> names() {
        return accounts.stream().map(Account::name).toList();
    }

    public static LoadResult loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            save(file, List.of());
            return new LoadResult(empty(), true, List.of());
        }
        CommentedConfig root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = new TomlParser().parse(reader);
        }
        List<String> warnings = new ArrayList<>();
        Object rawAccounts = root == null ? null : root.get("accounts");
        if (rawAccounts == null) {
            return new LoadResult(empty(), false, List.of());
        }
        if (!(rawAccounts instanceof List<?> entries)) {
            warnings.add("accounts deve essere una lista di tabelle [[accounts]]: nessun account caricato");
            return new LoadResult(empty(), false, List.copyOf(warnings));
        }
        List<Account> parsed = new ArrayList<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        int index = 0;
        for (Object entry : entries) {
            if (!(entry instanceof UnmodifiableConfig table)) {
                warnings.add("accounts[" + index + "]: attesa una tabella, voce ignorata");
                index++;
                continue;
            }
            Object rawName = table.get("name");
            if (!(rawName instanceof String nameValue) || nameValue.isBlank()) {
                warnings.add("accounts[" + index + "]: 'name' mancante o vuoto, account ignorato");
                index++;
                continue;
            }
            String name = nameValue.trim();
            if (name.length() > 32) {
                warnings.add("accounts[" + index + "]: name troppo lungo, account ignorato");
                index++;
                continue;
            }
            String k = key(name);
            if (seen.putIfAbsent(k, Boolean.TRUE) != null) {
                warnings.add("accounts[" + index + "]: account duplicato '" + name + "', ignorato");
                index++;
                continue;
            }
            boolean premium = false;
            Object rawPremium = table.get("premium");
            if (rawPremium != null) {
                if (rawPremium instanceof Boolean b) {
                    premium = b;
                } else {
                    warnings.add("accounts['" + name + "'].premium non booleano: uso false");
                }
            }
            int iterations = Passwords.DEFAULT_ITERATIONS;
            Object rawIterations = table.get("iterations");
            if (rawIterations instanceof Number number) {
                long value = number.longValue();
                if (value >= Passwords.MIN_ITERATIONS && value <= Passwords.MAX_ITERATIONS) {
                    iterations = (int) value;
                } else {
                    warnings.add("accounts['" + name + "'].iterations fuori intervallo: uso "
                            + Passwords.DEFAULT_ITERATIONS);
                }
            } else if (rawIterations != null) {
                warnings.add("accounts['" + name + "'].iterations non numerico: uso "
                        + Passwords.DEFAULT_ITERATIONS);
            }
            long lastLogin = 0L;
            Object rawLastLogin = table.get("lastLogin");
            if (rawLastLogin instanceof Number number) {
                lastLogin = Math.max(0L, number.longValue());
            } else if (rawLastLogin != null) {
                warnings.add("accounts['" + name + "'].lastLogin non numerico: uso 0");
            }
            String salt = "";
            String hash = "";
            Object rawSalt = table.get("salt");
            Object rawHash = table.get("hash");
            String saltText = rawSalt instanceof String s ? s.trim() : "";
            String hashText = rawHash instanceof String s ? s.trim() : "";
            if ((rawSalt != null && !(rawSalt instanceof String)) || (rawHash != null && !(rawHash instanceof String))) {
                warnings.add("accounts['" + name + "']: salt/hash non testuali, password ignorata");
            } else if (!saltText.isEmpty() || !hashText.isEmpty()) {
                if (saltText.isEmpty() || hashText.isEmpty()) {
                    warnings.add("accounts['" + name + "']: salt/hash incompleti, password ignorata");
                } else if (Passwords.decodeBase64(saltText) == null || Passwords.decodeBase64(hashText) == null) {
                    warnings.add("accounts['" + name + "']: salt/hash Base64 non validi, password ignorata");
                } else {
                    salt = saltText;
                    hash = hashText;
                }
            }
            parsed.add(new Account(name, premium, salt, hash, iterations, lastLogin));
            index++;
        }
        return new LoadResult(new LoginAccounts(parsed), false, List.copyOf(warnings));
    }

    public static void save(Path file, List<Account> accounts) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        StringBuilder sb = new StringBuilder(HEADER);
        for (Account account : accounts) {
            sb.append('\n');
            sb.append("[[accounts]]\n");
            sb.append("name = \"").append(escapeBasic(account.name())).append("\"\n");
            sb.append("premium = ").append(account.premium()).append('\n');
            sb.append("salt = \"").append(escapeBasic(account.salt() == null ? "" : account.salt())).append("\"\n");
            sb.append("hash = \"").append(escapeBasic(account.hash() == null ? "" : account.hash())).append("\"\n");
            sb.append("iterations = ").append(account.iterations()).append('\n');
            sb.append("lastLogin = ").append(Math.max(0L, account.lastLoginMillis())).append('\n');
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
    }

    private static String escapeBasic(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20 || c == 0x7F) {
                        sb.append(String.format("\\u%04X", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
