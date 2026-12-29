package com.serverwelcome.shop;

import com.serverwelcome.text.Lang;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Una voce acquistabile o azionabile nel negozio (kit, sblocco, potenziamento, ...).
 * Le offerte vengono costruite da {@link ShopCatalog} in base allo stato corrente del
 * player e il click viene rivalidato lato server dal gestore del modulo.
 */
public interface ShopOffer {
    /** Identificativo univoco nel negozio (es. {@code kit:starter}, {@code homes_slot}). */
    String id();

    /** Icona con nome, lore e stato calcolati per il player e la lingua indicati. */
    ItemStack icon(ServerPlayer viewer, Lang lang);

    /** Esegue l'azione (acquisto/riscatto); restituisce {@code true} se completata. */
    boolean click(ServerPlayer viewer);
}
