package com.serverwelcome.player;

import java.util.Optional;

/**
 * Comandi del modulo <b>Player Management</b> ({@link com.serverwelcome.module.ModuleId#PLAYER}).
 *
 * <p>Ogni comando ha un flag di abilitazione indipendente in {@code [player]} di
 * {@code serverwelcome-common.toml} (vedi {@link PlayerConfig}) e permessi indipendenti
 * ({@link PlayerPermissions}). I comandi con {@link #hasOthers()} supportano
 * {@code /<comando> <player>} con un nodo {@code .others} separato.</p>
 */
public enum PlayerCommand {
    FEED("feed", true),
    HEAL("heal", true),
    FLY("fly", true),
    GOD("god", true),
    ENDERCHEST("enderchest", true),
    WORKBENCH("workbench", false),
    HAT("hat", false),
    PING("ping", true),
    PLAYTIME("playtime", true),
    INVSEE("invsee", false),
    TRASH("trash", false),
    REPAIR("repair", false);

    private final String id;
    private final boolean hasOthers;

    PlayerCommand(String id, boolean hasOthers) {
        this.id = id;
        this.hasOthers = hasOthers;
    }

    /** Identificativo del comando (es. {@code feed}) e chiave del flag in {@code [player]}. */
    public String id() {
        return id;
    }

    /** {@code true} se il comando supporta un giocatore come argomento (permesso {@code .others}). */
    public boolean hasOthers() {
        return hasOthers;
    }

    public static Optional<PlayerCommand> byId(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String normalized = raw.trim().toLowerCase(java.util.Locale.ROOT);
        for (PlayerCommand command : values()) {
            if (command.id.equals(normalized)) {
                return Optional.of(command);
            }
        }
        return Optional.empty();
    }
}
