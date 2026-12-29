package com.serverwelcome.player;

import com.serverwelcome.config.ServerWelcomeConfig;
import java.util.List;

/**
 * Accesso ai flag del modulo Player Management in {@code [player]} di
 * {@code serverwelcome-common.toml}. Tutti i metodi sono sicuri anche se la config non
 * è ancora caricata (usano i valori predefiniti o {@code false} per i comandi).
 */
public final class PlayerConfig {
    private PlayerConfig() {}

    /** {@code true} se il singolo comando è abilitato in {@code [player]} (senza considerare il modulo). */
    public static boolean isCommandEnabled(PlayerCommand command) {
        if (command == null || !ServerWelcomeConfig.SPEC.isLoaded()) {
            return false;
        }
        return switch (command) {
            case FEED -> ServerWelcomeConfig.PLAYER_FEED.get();
            case HEAL -> ServerWelcomeConfig.PLAYER_HEAL.get();
            case FLY -> ServerWelcomeConfig.PLAYER_FLY.get();
            case GOD -> ServerWelcomeConfig.PLAYER_GOD.get();
            case ENDERCHEST -> ServerWelcomeConfig.PLAYER_ENDERCHEST.get();
            case WORKBENCH -> ServerWelcomeConfig.PLAYER_WORKBENCH.get();
            case HAT -> ServerWelcomeConfig.PLAYER_HAT.get();
            case PING -> ServerWelcomeConfig.PLAYER_PING.get();
            case PLAYTIME -> ServerWelcomeConfig.PLAYER_PLAYTIME.get();
            case INVSEE -> ServerWelcomeConfig.PLAYER_INVSEE.get();
            case TRASH -> ServerWelcomeConfig.PLAYER_TRASH.get();
            case REPAIR -> ServerWelcomeConfig.PLAYER_REPAIR.get();
        };
    }

    /** Numero di comandi abilitati in config (0..12); indipendente dallo stato del modulo. */
    public static int enabledCommandCount() {
        int count = 0;
        for (PlayerCommand command : PlayerCommand.values()) {
            if (isCommandEnabled(command)) {
                count++;
            }
        }
        return count;
    }

    public static boolean invseeEditable() {
        return ServerWelcomeConfig.SPEC.isLoaded() && ServerWelcomeConfig.PLAYER_INVSEE_EDITABLE.get();
    }

    public static boolean repairAllEnabled() {
        return !ServerWelcomeConfig.SPEC.isLoaded() || ServerWelcomeConfig.PLAYER_REPAIR_ALL_ENABLED.get();
    }

    public static boolean flyPersistOnReconnect() {
        return !ServerWelcomeConfig.SPEC.isLoaded() || ServerWelcomeConfig.PLAYER_FLY_PERSIST_ON_RECONNECT.get();
    }

    public static boolean godPersistOnReconnect() {
        return !ServerWelcomeConfig.SPEC.isLoaded() || ServerWelcomeConfig.PLAYER_GOD_PERSIST_ON_RECONNECT.get();
    }

    public static boolean healExtinguishFire() {
        return !ServerWelcomeConfig.SPEC.isLoaded() || ServerWelcomeConfig.PLAYER_HEAL_EXTINGUISH_FIRE.get();
    }

    /** Lista configurata di effetti negativi rimossi da {@code /heal} (id vuoti/null ignorati). */
    public static List<String> healEffectIds() {
        if (!ServerWelcomeConfig.SPEC.isLoaded()) {
            return List.of();
        }
        List<? extends String> raw = ServerWelcomeConfig.PLAYER_HEAL_EFFECTS.get();
        return raw == null ? List.of() : List.copyOf(raw);
    }
}
