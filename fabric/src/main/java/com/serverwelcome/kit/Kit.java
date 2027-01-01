package com.serverwelcome.kit;

import java.util.List;
import java.util.Objects;
import net.minecraft.world.item.ItemStack;

/**
 * Definizione di un kit: id, nome visualizzato, tipo, prezzo, cooldown, oggetti (copie),
 * descrizione e icona personalizzata opzionali, riscatto automatico al primo join.
 *
 * @param id              identificativo (minuscolo, {@code [a-z0-9_-]{1,32}})
 * @param displayName     nome mostrato nel negozio e nei messaggi
 * @param type            {@link KitType}
 * @param price           prezzo (0 per i kit gratuiti, &gt; 0 per permanent/single)
 * @param cooldownSeconds secondi di attesa tra un riscatto/acquisto e il successivo (0 = nessun cooldown)
 * @param items           oggetti del kit (copie non modificabili)
 * @param description     descrizione mostrata nel negozio (stringa vuota = nessuna descrizione)
 * @param icon            icona personalizzata del negozio (copia con quantità 1; vuota = primo oggetto del kit)
 * @param firstJoin       {@code true} se il kit viene riscattato automaticamente al primo join del player
 */
public record Kit(String id, String displayName, KitType type, double price, int cooldownSeconds,
        List<ItemStack> items, String description, ItemStack icon, boolean firstJoin) {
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
        description = description == null ? "" : description.trim();
        icon = icon == null || icon.isEmpty() ? ItemStack.EMPTY : icon.copyWithCount(1);
    }

    /** Kit senza descrizione, icona personalizzata né riscatto automatico (compatibilità con i chiamanti esistenti). */
    public Kit(String id, String displayName, KitType type, double price, int cooldownSeconds,
            List<ItemStack> items) {
        this(id, displayName, type, price, cooldownSeconds, items, "", ItemStack.EMPTY, false);
    }

    /** Kit senza riscatto automatico al primo join (compatibilità con i chiamanti 0.28.0). */
    public Kit(String id, String displayName, KitType type, double price, int cooldownSeconds,
            List<ItemStack> items, String description, ItemStack icon) {
        this(id, displayName, type, price, cooldownSeconds, items, description, icon, false);
    }

    public boolean isFree() {
        return type == KitType.FREE;
    }

    /** {@code true} se il kit ha un cooldown configurato (&gt; 0 secondi). */
    public boolean hasCooldown() {
        return cooldownSeconds > 0;
    }

    /** {@code true} se il kit ha una descrizione da mostrare nel negozio. */
    public boolean hasDescription() {
        return !description.isEmpty();
    }

    /** {@code true} se il kit ha un'icona personalizzata diversa dal primo oggetto del kit. */
    public boolean hasCustomIcon() {
        return !icon.isEmpty();
    }

    /** {@code true} se il kit viene riscattato automaticamente al primo join del player. */
    public boolean claimsOnFirstJoin() {
        return firstJoin;
    }

    /**
     * Oggetto mostrato come icona nel negozio: l'icona personalizzata se impostata
     * (copia con quantità 1), altrimenti il primo oggetto del kit (copia con quantità 1).
     */
    public ItemStack iconStack() {
        if (!icon.isEmpty()) {
            return icon.copyWithCount(1);
        }
        return items.isEmpty() ? ItemStack.EMPTY : items.get(0).copyWithCount(1);
    }
}
