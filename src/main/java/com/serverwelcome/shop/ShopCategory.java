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
    KITS("kits", ModuleId.KITS, Items.CHEST),
    HOMES("homes", ModuleId.HOMES, Items.RED_BED),
    TPA("tpa", ModuleId.TPA, Items.ENDER_PEARL);

    private final String id;
    private final ModuleId module;
    private final Item icon;

    ShopCategory(String id, ModuleId module, Item icon) {
        this.id = id;
        this.module = module;
        this.icon = icon;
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
