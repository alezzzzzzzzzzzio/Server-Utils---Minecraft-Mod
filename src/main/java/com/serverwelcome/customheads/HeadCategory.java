package com.serverwelcome.customheads;

import java.util.List;
import java.util.Objects;

/**
 * Categoria del menu Custom Heads: id, nome visualizzato e oggetto icona della scheda.
 *
 * @param id   identificativo (minuscolo, {@code [a-z0-9_-]{1,32}})
 * @param name nome mostrato nel menu e nei messaggi (supporta colori {@code &}/{@code §})
 * @param icon id dell'oggetto Minecraft usato come icona della scheda (es. {@code minecraft:apple})
 */
public record HeadCategory(String id, String name, String icon) {
    public static final String DEFAULT_ICON = "minecraft:chest";

    public HeadCategory {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(icon, "icon");
    }

    /** Categorie create con il file predefinito (nessuna testa inclusa). */
    public static List<HeadCategory> defaults() {
        return List.of(
                new HeadCategory("decorations", "Decorazioni", "minecraft:lantern"),
                new HeadCategory("objects", "Oggetti", "minecraft:chest"),
                new HeadCategory("animals", "Animali", "minecraft:bone"),
                new HeadCategory("food", "Cibo", "minecraft:apple"),
                new HeadCategory("symbols", "Simboli", "minecraft:nether_star"));
    }
}
