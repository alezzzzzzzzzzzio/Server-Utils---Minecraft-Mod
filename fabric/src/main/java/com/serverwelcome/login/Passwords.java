package com.serverwelcome.login;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Hashing sicuro delle password del modulo Login: PBKDF2-HMAC-SHA256 con salt casuale
 * per account (16 byte) e chiave derivata di 256 bit. Le password non vengono mai
 * salvate in chiaro ne' loggate.
 */
public final class Passwords {
    public static final int DEFAULT_ITERATIONS = 210_000;
    public static final int MIN_ITERATIONS = 10_000;
    public static final int MAX_ITERATIONS = 2_000_000;
    public static final int SALT_BYTES = 16;
    public static final int KEY_BITS = 256;
    private static final int KEY_BYTES = KEY_BITS / 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Passwords() {}

    /** Salt casuale crittografico di 16 byte. */
    public static byte[] randomSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return salt;
    }

    /** Deriva PBKDF2-HMAC-SHA256 e restituisce l'hash in Base64 (standard, con padding). */
    public static String hashBase64(String password, byte[] salt, int iterations) {
        byte[] hash = derive(password, salt, iterations);
        return Base64.getEncoder().encodeToString(hash);
    }

    private static byte[] derive(String password, byte[] salt, int iterations) {
        char[] chars = password == null ? new char[0] : password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, iterations, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 non disponibile", e);
        } finally {
            spec.clearPassword();
        }
    }

    /**
     * Verifica la password confrontando l'hash derivato con quello atteso in tempo
     * costante ({@link MessageDigest#isEqual}). Restituisce {@code false} anche se i dati
     * salvati sono corrotti o non decodificabili.
     */
    public static boolean verify(String password, String saltBase64, String hashBase64, int iterations) {
        if (password == null || saltBase64 == null || hashBase64 == null
                || saltBase64.isBlank() || hashBase64.isBlank()
                || iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
            return false;
        }
        byte[] salt;
        byte[] expected;
        try {
            salt = Base64.getDecoder().decode(saltBase64.trim());
            expected = Base64.getDecoder().decode(hashBase64.trim());
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (salt.length < 8 || expected.length != KEY_BYTES) {
            return false;
        }
        byte[] actual = derive(password, salt, iterations);
        return MessageDigest.isEqual(expected, actual);
    }

    /** Decodifica Base64 con padding; {@code null} se non valido. */
    public static byte[] decodeBase64(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Base64.getDecoder().decode(raw.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Codifica in Base64 standard. */
    public static String encodeBase64(byte[] data) {
        return Base64.getEncoder().encodeToString(data);
    }
}
