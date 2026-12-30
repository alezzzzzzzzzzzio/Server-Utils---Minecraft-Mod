package com.serverwelcome.customheads;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Normalizzazione e validazione delle texture delle Custom Heads.
 *
 * <p>La texture di una testa è la proprietà {@code textures} del profilo Mojang: un
 * valore Base64 che decodifica in un JSON del tipo
 * {@code {"textures":{"SKIN":{"url":"http://textures.minecraft.net/texture/<hash>"}}}}.
 * Per comodità gli admin possono fornire anche solo l'URL http(s) dell'immagine o
 * l'hash della texture Mojang: viene convertito nel valore Base64 canonico.</p>
 */
public final class HeadTextures {
    /** Lunghezza massima accettata per il valore Base64 (le texture reali sono ~300-800 caratteri). */
    public static final int MAX_BASE64_LENGTH = 8192;
    /** Lunghezza massima accettata per un URL di skin. */
    public static final int MAX_URL_LENGTH = 512;

    private static final Pattern HASH_PATTERN = Pattern.compile("^[0-9a-fA-F]{32,128}$");
    private static final Pattern URL_PATTERN = Pattern.compile("^https?://[^\\s\"\\\\<>]+$", Pattern.CASE_INSENSITIVE);

    private HeadTextures() {}

    /**
     * Converte l'input in un valore {@code textures} Base64 canonico che contiene un URL
     * skin valido, oppure {@code null} se l'input non è riconoscibile.
     *
     * <p>Formati accettati: valore Base64 della proprietà {@code textures}, URL
     * {@code http(s)://...} dell'immagine, hash esadecimale della texture Mojang
     * ({@code http://textures.minecraft.net/texture/<hash>}).</p>
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String input = raw.trim();
        if (input.length() >= 2 && input.startsWith("\"") && input.endsWith("\"")) {
            input = input.substring(1, input.length() - 1).trim();
        }
        if (input.isEmpty() || input.length() > MAX_BASE64_LENGTH) {
            return null;
        }
        if (input.regionMatches(true, 0, "http://", 0, 7) || input.regionMatches(true, 0, "https://", 0, 8)) {
            return urlToBase64(input);
        }
        if (HASH_PATTERN.matcher(input).matches()) {
            return urlToBase64("http://textures.minecraft.net/texture/" + input.toLowerCase(Locale.ROOT));
        }
        byte[] decoded = decodeBase64(input);
        if (decoded == null) {
            return null;
        }
        String url = extractSkinUrl(decoded);
        if (url == null) {
            return null;
        }
        return Base64.getEncoder().encodeToString(decoded);
    }

    /** URL della skin contenuto nel valore Base64, oppure {@code null} se non valido. */
    public static String skinUrl(String base64) {
        if (base64 == null) {
            return null;
        }
        byte[] decoded = decodeBase64(base64.trim());
        return decoded == null ? null : extractSkinUrl(decoded);
    }

    /** Costruisce il valore Base64 canonico a partire dall'URL della skin. */
    static String urlToBase64(String url) {
        if (url == null) {
            return null;
        }
        String trimmed = url.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_URL_LENGTH || !URL_PATTERN.matcher(trimmed).matches()) {
            return null;
        }
        try {
            URI uri = URI.create(trimmed);
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                return null;
            }
        } catch (IllegalArgumentException e) {
            return null;
        }
        JsonObject skin = new JsonObject();
        skin.addProperty("url", trimmed);
        JsonObject textures = new JsonObject();
        textures.add("SKIN", skin);
        JsonObject root = new JsonObject();
        root.add("textures", textures);
        return Base64.getEncoder().encodeToString(root.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] decodeBase64(String raw) {
        String cleaned = raw.replaceAll("\\s+", "");
        if (cleaned.isEmpty() || cleaned.length() > MAX_BASE64_LENGTH) {
            return null;
        }
        int remainder = cleaned.length() % 4;
        if (remainder == 1) {
            return null;
        }
        if (remainder > 0) {
            cleaned = cleaned + "=".repeat(4 - remainder);
        }
        try {
            return Base64.getDecoder().decode(cleaned);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String extractSkinUrl(byte[] decoded) {
        try {
            String json = new String(decoded, StandardCharsets.UTF_8);
            JsonElement parsed = JsonParser.parseString(json);
            if (!parsed.isJsonObject()) {
                return null;
            }
            JsonElement texturesElement = parsed.getAsJsonObject().get("textures");
            if (texturesElement == null || !texturesElement.isJsonObject()) {
                return null;
            }
            JsonElement skinElement = texturesElement.getAsJsonObject().get("SKIN");
            if (skinElement == null || !skinElement.isJsonObject()) {
                return null;
            }
            JsonElement urlElement = skinElement.getAsJsonObject().get("url");
            if (urlElement == null || !urlElement.isJsonPrimitive() || !urlElement.getAsJsonPrimitive().isString()) {
                return null;
            }
            String url = urlElement.getAsString().trim();
            if (url.isEmpty() || url.length() > MAX_URL_LENGTH || !URL_PATTERN.matcher(url).matches()) {
                return null;
            }
            URI uri = URI.create(url);
            return uri.getHost() == null || uri.getHost().isBlank() ? null : url;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
