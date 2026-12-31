package com.serverwelcome.shop;

import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Categorie del negozio di Server Utils. Ogni categoria corrisponde a un modulo (o
 * sottomodulo) e compare nel negozio solo se quel modulo è attivo. Per aggiungere una
 * nuova categoria (es. un futuro modulo giocattolo) basta aggiungere una costante qui,
 * aggiungere le offerte in {@link ShopCatalog} e le chiavi messaggio
 * {@code shop.category.<id>}: schede e layout della GUI si adattano automaticamente.
 */
public enum ShopCategory {
    KITS("kits", ModuleId.KITS, Items.CHEST, Items.LIGHT_BLUE_STAINED_GLASS_PANE, "chest"),
    HOMES("homes", ModuleId.HOMES, Items.RED_BED, Items.LIME_STAINED_GLASS_PANE, "heart"),
    TPA("tpa", ModuleId.TPA, Items.ENDER_PEARL, Items.MAGENTA_STAINED_GLASS_PANE, "star");

    private final String id;
    private final ModuleId module;
    private final Item icon;
    private final Item activePane;
    private final String headId;

    ShopCategory(String id, ModuleId module, Item icon, Item activePane, String headId) {
        this.id = id;
        this.module = module;
        this.icon = icon;
        this.activePane = activePane;
        this.headId = headId;
    }

    /**
     * Id della testa personalizzata usata come icona della scheda nel negozio
     * (catalogo Custom Heads, con fallback alle teste predefinite).
     */
    public String headId() {
        return headId;
    }

    /** Vetro colorato usato come scheda attiva nel negozio (colore distintivo per categoria). */
    public Item activePane() {
        return activePane;
    }

    public String id() {
        return id;
    }

    public ModuleId module() {
        return module;
    }

    public Item icon() {
        return icon;
    }

    /** {@code true} se la categoria è disponibile (modulo/sottomodulo attivo anche in config). */
    public boolean isAvailable() {
        return ModuleManager.isActive(module);
    }

    /** Categorie disponibili nell'ordine di visualizzazione nel negozio. */
    public static List<ShopCategory> available() {
        List<ShopCategory> list = new ArrayList<>();
        for (ShopCategory category : values()) {
            if (category.isAvailable()) {
                list.add(category);
            }
        }
        return list;
    }
}
