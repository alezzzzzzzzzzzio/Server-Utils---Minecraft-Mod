package com.serverwelcome.clearlag;

import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Regole pure del modulo ClearLag: normalizzazione e validazione dei pattern di
 * esclusione degli oggetti e match sugli {@link ItemStack}.
 *
 * <p>Un pattern di esclusione può essere:</p>
 * <ul>
 *   <li>ID esatto: {@code minecraft:diamond} (senza namespace vale {@code minecraft:});</li>
 *   <li>tag: {@code #minecraft:swords} (tutti gli oggetti del tag);</li>
 *   <li>wildcard {@code *}: es. {@code *_sword} (match sul path) oppure
 *       {@code minecraft:*_ore} (match sull'ID completo).</li>
 * </ul>
 */
public final class ClearLagRules {
    private static final Pattern WILDCARD_SYNTAX = Pattern.compile("^[a-z0-9/._*:-]+$");

    private ClearLagRules() {}

    /** Normalizza un pattern di esclusione in minuscolo; vuoto se la sintassi non è valida. */
    public static Optional<String> normalizePattern(@Nullable String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            return Optional.empty();
        }
        if (value.startsWith("#")) {
            Identifier id = Identifier.tryParse(value.substring(1));
            return id == null ? Optional.empty() : Optional.of("#" + id);
        }
        if (value.indexOf('*') >= 0) {
            return WILDCARD_SYNTAX.matcher(value).matches() ? Optional.of(value) : Optional.empty();
        }
        Identifier id = Identifier.tryParse(value);
        return id == null ? Optional.empty() : Optional.of(id.toString());
    }

    /**
     * {@code true} se il pattern normalizzato (non wildcard) esiste nei registri:
     * ID oggetto presente oppure tag oggetto caricato.
     */
    public static boolean patternExists(String normalizedPattern) {
        if (normalizedPattern == null || normalizedPattern.isEmpty()) {
            return false;
        }
        if (normalizedPattern.startsWith("#")) {
            Identifier tagId = Identifier.tryParse(normalizedPattern.substring(1));
            if (tagId == null) {
                return false;
            }
            return BuiltInRegistries.ITEM.getTags().anyMatch(tag -> tag.key().location().equals(tagId));
        }
        if (normalizedPattern.indexOf('*') >= 0) {
            return true;
        }
        Identifier id = Identifier.tryParse(normalizedPattern);
        return id != null && BuiltInRegistries.ITEM.containsKey(id);
    }

    /** {@code true} se l'oggetto dello stack corrisponde a uno dei pattern di esclusione. */
    public static boolean matchesItem(@Nullable ItemStack stack, @Nullable Collection<? extends String> rawPatterns) {
        if (stack == null || stack.isEmpty() || rawPatterns == null || rawPatterns.isEmpty()) {
            return false;
        }
        Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (itemId == null) {
            return false;
        }
        for (String raw : rawPatterns) {
            Optional<String> normalized = normalizePattern(raw);
            if (normalized.isEmpty()) {
                continue;
            }
            String pattern = normalized.get();
            if (pattern.startsWith("#")) {
                Identifier tagId = Identifier.tryParse(pattern.substring(1));
                if (tagId != null && stack.is(TagKey.create(Registries.ITEM, tagId))) {
                    return true;
                }
            } else if (pattern.indexOf('*') >= 0) {
                String candidate = pattern.indexOf(':') >= 0 ? itemId.toString() : itemId.getPath();
                if (wildcardMatches(pattern, candidate)) {
                    return true;
                }
            } else if (itemId.toString().equals(pattern)) {
                return true;
            }
        }
        return false;
    }

    /** Match glob semplice con {@code *} = qualsiasi sequenza di caratteri. */
    static boolean wildcardMatches(String pattern, String candidate) {
        StringBuilder regex = new StringBuilder(pattern.length() * 2 + 2);
        regex.append('^');
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '*') {
                regex.append(".*");
            } else {
                regex.append(Pattern.quote(String.valueOf(c)));
            }
        }
        regex.append('$');
        return Pattern.matches(regex.toString(), candidate);
    }
}
