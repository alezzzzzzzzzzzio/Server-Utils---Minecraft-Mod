package com.serverwelcome.interaction;

import com.serverwelcome.config.ServerWelcomeConfig;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Regole pure per le restrizioni di interazione: normalizzazione/validazione dei
 * pattern, match di blocchi ed entità, filtro per modalità di gioco.
 *
 * <p>Pattern dei blocchi:</p>
 * <ul>
 *   <li>ID esatto: {@code minecraft:barrel} (senza namespace vale {@code minecraft:});</li>
 *   <li>tag: {@code #minecraft:beds} (tutti i 16 letti colorati); in 1.21.11 non esiste
 *       {@code minecraft:bed};</li>
 *   <li>wildcard {@code *}: es. {@code *_bed} (match sul path) oppure {@code minecraft:*_bed}
 *       (match sull'ID completo).</li>
 * </ul>
 *
 * <p>Pattern delle entità: ID esatto ({@code minecraft:item_frame}) oppure wildcard
 * ({@code *_frame}).</p>
 */
public final class InteractionRules {
    private static final Pattern WILDCARD_SYNTAX = Pattern.compile("^[a-z0-9/._*:-]+$");

    private InteractionRules() {}

    // ------------------------------------------------------------------
    // Modalità di gioco
    // ------------------------------------------------------------------

    /**
     * {@code true} se il player è soggetto alle restrizioni in base a
     * {@code survivalOnly}/{@code blockAdventure}: con {@code survivalOnly=true}
     * (default) sono bloccati solo survival (e adventure se {@code blockAdventure});
     * creative/spectator sono esclusi. Con {@code survivalOnly=false} tutte le modalità.
     */
    public static boolean isAffectedGameMode(Player player) {
        GameType mode = player.gameMode();
        if (mode == null) {
            return true;
        }
        if (mode == GameType.SURVIVAL) {
            return true;
        }
        boolean survivalOnly = ServerWelcomeConfig.INTERACTION_SURVIVAL_ONLY.get();
        if (mode == GameType.ADVENTURE) {
            return !survivalOnly || ServerWelcomeConfig.INTERACTION_BLOCK_ADVENTURE.get();
        }
        // CREATIVE / SPECTATOR
        return !survivalOnly;
    }

    // ------------------------------------------------------------------
    // Normalizzazione e validazione dei pattern
    // ------------------------------------------------------------------

    /** Normalizza un pattern di blocco (id, #tag o wildcard) in minuscolo; vuoto se non valido. */
    public static Optional<String> normalizeBlockPattern(@Nullable String raw) {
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
        return normalizeIdOrWildcard(value);
    }

    /** Normalizza un pattern di entità (id o wildcard) in minuscolo; vuoto se non valido. */
    public static Optional<String> normalizeEntityPattern(@Nullable String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.startsWith("#")) {
            return Optional.empty();
        }
        return normalizeIdOrWildcard(value);
    }

    private static Optional<String> normalizeIdOrWildcard(String value) {
        if (value.indexOf('*') >= 0) {
            return WILDCARD_SYNTAX.matcher(value).matches() ? Optional.of(value) : Optional.empty();
        }
        Identifier id = Identifier.tryParse(value);
        return id == null ? Optional.empty() : Optional.of(id.toString());
    }

    /**
     * {@code true} se il pattern di blocco normalizzato (non wildcard) esiste nei
     * registri: ID di blocco presente oppure tag di blocco caricato.
     */
    public static boolean blockPatternExists(String normalizedPattern) {
        if (normalizedPattern.startsWith("#")) {
            Identifier tagId = Identifier.tryParse(normalizedPattern.substring(1));
            if (tagId == null) {
                return false;
            }
            return BuiltInRegistries.BLOCK.getTags().anyMatch(tag -> tag.key().location().equals(tagId));
        }
        Identifier id = Identifier.tryParse(normalizedPattern);
        return id != null && BuiltInRegistries.BLOCK.containsKey(id);
    }

    /** {@code true} se il pattern di entità normalizzato (non wildcard) esiste nei registri. */
    public static boolean entityPatternExists(String normalizedPattern) {
        if (normalizedPattern.indexOf('*') >= 0) {
            return true;
        }
        Identifier id = Identifier.tryParse(normalizedPattern);
        return id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id);
    }

    // ------------------------------------------------------------------
    // Match
    // ------------------------------------------------------------------

    /** {@code true} se lo stato del blocco corrisponde a uno dei pattern configurati. */
    public static boolean matchesBlock(@Nullable BlockState state, @Nullable Collection<? extends String> rawPatterns) {
        if (state == null || rawPatterns == null || rawPatterns.isEmpty()) {
            return false;
        }
        Identifier blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (blockId == null) {
            return false;
        }
        for (String raw : rawPatterns) {
            Optional<String> normalized = normalizeBlockPattern(raw);
            if (normalized.isEmpty()) {
                continue;
            }
            String pattern = normalized.get();
            if (pattern.startsWith("#")) {
                Identifier tagId = Identifier.tryParse(pattern.substring(1));
                if (tagId != null && state.is(TagKey.create(Registries.BLOCK, tagId))) {
                    return true;
                }
            } else if (pattern.indexOf('*') >= 0) {
                String candidate = pattern.indexOf(':') >= 0 ? blockId.toString() : blockId.getPath();
                if (wildcardMatches(pattern, candidate)) {
                    return true;
                }
            } else if (blockId.toString().equals(pattern)) {
                return true;
            }
        }
        return false;
    }

    /** {@code true} se il tipo di entità corrisponde a uno dei pattern configurati. */
    public static boolean matchesEntity(@Nullable EntityType<?> type, @Nullable Collection<? extends String> rawPatterns) {
        if (type == null || rawPatterns == null || rawPatterns.isEmpty()) {
            return false;
        }
        Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (entityId == null) {
            return false;
        }
        for (String raw : rawPatterns) {
            Optional<String> normalized = normalizeEntityPattern(raw);
            if (normalized.isEmpty()) {
                continue;
            }
            String pattern = normalized.get();
            if (pattern.indexOf('*') >= 0) {
                String candidate = pattern.indexOf(':') >= 0 ? entityId.toString() : entityId.getPath();
                if (wildcardMatches(pattern, candidate)) {
                    return true;
                }
            } else if (entityId.toString().equals(pattern)) {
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
