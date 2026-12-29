package com.serverwelcome.kit;

import java.util.List;
import java.util.Objects;
import net.minecraft.world.item.ItemStack;

/**
 * Definizione di un kit: id, nome visualizzato, tipo, prezzo, cooldown e oggetti (copie).
 *
 * @param id              identificativo (minuscolo, {@code [a-z0-9_-]{1,32}})
 * @param displayName     nome mostrato nel negozio e nei messaggi
 * @param type            {@link KitType}
 * @param price           prezzo (0 per i kit gratuiti, &gt; 0 per permanent/single)
 * @param cooldownSeconds secondi di attesa tra un riscatto/acquisto e il successivo (0 = nessun cooldown)
 * @param items           oggetti del kit (copie non modificabili)
 */
public record Kit(String id, String displayName, KitType type, double price, int cooldownSeconds,
        List<ItemStack> items) {
    public Kit {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(items, "items");
        if (cooldownSeconds < 0) {
            cooldownSeconds = 0;
        }
        items = items.stream()
                .filter(stack -> stack != null && !stack.isEmpty())
                .map(ItemStack::copy)
                .toList();
    }

    public boolean isFree() {
        return type == KitType.FREE;
    }

    /** {@code true} se il kit ha un cooldown configurato (&gt; 0 secondi). */
    public boolean hasCooldown() {
        return cooldownSeconds > 0;
    }

    /** Primo oggetto del kit (copia con quantità 1) usato come icona nel negozio. */
    public ItemStack iconStack() {
        return items.isEmpty() ? ItemStack.EMPTY : items.get(0).copyWithCount(1);
    }
}
