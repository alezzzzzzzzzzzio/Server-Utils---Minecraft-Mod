package com.serverwelcome.customheads;

import java.util.Objects;

/**
 * Definizione di una testa personalizzata: id, nome visualizzato, categoria e
 * proprietà {@code textures} del profilo Mojang (valore Base64 canonico).
 *
 * <p>La testa viene distribuita come {@code minecraft:player_head} vanilla con il
 * componente profilo ({@code minecraft:profile}): nessun nuovo blocco o oggetto.</p>
 *
 * @param id       identificativo (minuscolo, {@code [a-z0-9_-]{1,32}})
 * @param name     nome mostrato nel menu e sull'oggetto (supporta colori {@code &}/{@code §})
 * @param category id della categoria di appartenenza
 * @param texture  valore Base64 della proprietà {@code textures} (con URL skin)
 */
public record CustomHead(String id, String name, String category, String texture) {
    public CustomHead {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(texture, "texture");
    }
}
