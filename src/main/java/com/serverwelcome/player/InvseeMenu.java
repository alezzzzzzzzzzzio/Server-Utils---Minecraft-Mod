package com.serverwelcome.player;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Menu <b>modificabile</b> di {@code /invsee} (solo con {@code player.invseeEditable=true}).
 *
 * <p>È collegato direttamente all'inventario reale del giocatore osservato
 * ({@code target.getInventory()}): ogni slot legge e scrive il vero inventario, senza
 * copie né ri-sincronizzazioni alla chiusura, quindi non ci sono duplicazioni o perdite
 * di oggetti. Layout (cassa 9x6, 90 slot come il {@code ChestMenu} vanilla):</p>
 * <ul>
 *   <li>riga 0: armatura del target (elmo, petto, gambe, stivali), offhand, 4 segnaposto;</li>
 *   <li>righe 1-3: inventario principale del target (slot 9..35);</li>
 *   <li>riga 4: hotbar del target (slot 0..8);</li>
 *   <li>riga 5: 9 segnaposto;</li>
 *   <li>in basso (slot 54..89, come in una cassa vanilla): inventario completo del viewer
 *       (3 righe + hotbar), per prendere o dare oggetti.</li>
 * </ul>
 *
 * <p>Se il target coincide con il viewer (es. {@code /invsee <se stessi>}), l'area
 * inferiore non ripete l'inventario del viewer (sarebbero slot duplicati sullo stesso
 * contenitore, con rischio di duplicazione): viene riempita con 36 segnaposto e restano
 * utilizzabili i 41 slot del target (riordino, presa, rilascio). Se il target esce o non
 * è più valido, {@link #stillValid(Player)} diventa false e il server chiude il menu al
 * tick successivo; l'eventuale oggetto sul cursore viene restituito al viewer da
 * {@code super.removed}. Lo shift-click è disabilitato per evitare spostamenti
 * automatici indesiderati.</p>
 */
public final class InvseeMenu extends AbstractContainerMenu implements PlayerModuleMenu {
    public static final int ROWS = 6;
    /** Slot superiori (righe 0-5 della cassa): 54 come in {@code ChestMenu} 9x6. */
    public static final int CONTAINER_SLOTS = ROWS * 9;
    /** Slot dell'inventario del viewer (9..35 + hotbar 0..8) sotto la cassa. */
    public static final int VIEWER_INVENTORY_SLOTS = 36;

    // Indici dell'Inventory (1.21.11): 0..8 hotbar, 9..35 inventario, 36 stivali, 37 gambe, 38 petto, 39 elmo, 40 offhand.
    public static final int TARGET_HELMET = 39;
    public static final int TARGET_CHEST = 38;
    public static final int TARGET_LEGS = 37;
    public static final int TARGET_BOOTS = 36;
    public static final int TARGET_OFFHAND = Inventory.SLOT_OFFHAND;

    private static final int VIEWER_START_Y = 139;
    private static final int TOP_FILLER_SLOTS = 13;

    private final ServerPlayer target;

    public InvseeMenu(int containerId, Inventory viewerInventory, ServerPlayer target) {
        super(MenuType.GENERIC_9x6, containerId);
        this.target = target;
        Inventory targetInventory = target.getInventory();
        SimpleContainer fillers = createFillerContainer(TOP_FILLER_SLOTS);

        // Riga 0: armatura (elmo, petto, gambe, stivali), offhand, 4 segnaposto.
        this.addSlot(new TargetArmorSlot(targetInventory, target, EquipmentSlot.HEAD, TARGET_HELMET, 8, 18));
        this.addSlot(new TargetArmorSlot(targetInventory, target, EquipmentSlot.CHEST, TARGET_CHEST, 26, 18));
        this.addSlot(new TargetArmorSlot(targetInventory, target, EquipmentSlot.LEGS, TARGET_LEGS, 44, 18));
        this.addSlot(new TargetArmorSlot(targetInventory, target, EquipmentSlot.FEET, TARGET_BOOTS, 62, 18));
        this.addSlot(new TargetOffhandSlot(targetInventory, target, TARGET_OFFHAND, 80, 18));
        for (int col = 5; col < 9; col++) {
            this.addSlot(new FillerSlot(fillers, col - 5, 8 + col * 18, 18));
        }
        // Righe 1-3: inventario principale del target (slot 9..35).
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int targetSlot = 9 + row * 9 + col;
                this.addSlot(new Slot(targetInventory, targetSlot, 8 + col * 18, 36 + row * 18));
            }
        }
        // Riga 4: hotbar del target (slot 0..8).
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(targetInventory, col, 8 + col * 18, 90));
        }
        // Riga 5: segnaposto (totale 54 slot superiori).
        for (int col = 0; col < 9; col++) {
            this.addSlot(new FillerSlot(fillers, 4 + col, 8 + col * 18, 108));
        }
        // Area inferiore (slot 54..89, come in una cassa vanilla): inventario completo del
        // viewer, oppure segnaposto se il target è il viewer stesso (niente slot duplicati).
        if (target == viewerInventory.player) {
            SimpleContainer viewerFillers = createFillerContainer(VIEWER_INVENTORY_SLOTS);
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 9; col++) {
                    this.addSlot(new FillerSlot(viewerFillers, row * 9 + col, 8 + col * 18, VIEWER_START_Y + row * 18));
                }
            }
            for (int col = 0; col < 9; col++) {
                this.addSlot(new FillerSlot(viewerFillers, 27 + col, 8 + col * 18, VIEWER_START_Y + 58));
            }
        } else {
            this.addStandardInventorySlots(viewerInventory, 8, VIEWER_START_Y);
        }
    }

    public ServerPlayer target() {
        return this.target;
    }

    @Override
    public boolean stillValid(Player player) {
        if (!(player instanceof ServerPlayer viewer)) {
            return false;
        }
        if (this.target.hasDisconnected() || this.target.isRemoved() || !this.target.isAlive()) {
            return false;
        }
        if (viewer.hasDisconnected() || viewer.isRemoved()) {
            return false;
        }
        MinecraftServer server = viewer.level().getServer();
        if (server == null || server.getPlayerList() == null) {
            return false;
        }
        return server.getPlayerList().getPlayer(this.target.getUUID()) == this.target
                && server.getPlayerList().getPlayer(viewer.getUUID()) == viewer;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Shift-click disabilitato: nessun trasferimento automatico tra inventari.
        return ItemStack.EMPTY;
    }

    @Override
    public String commandId() {
        return PlayerCommand.INVSEE.id();
    }

    // ------------------------------------------------------------------
    // Slot speciali
    // ------------------------------------------------------------------

    /** Slot armatura del target: accetta solo pezzi equipaggiabili in quello slot. */
    private static final class TargetArmorSlot extends Slot {
        private final ServerPlayer owner;
        private final EquipmentSlot equipmentSlot;

        TargetArmorSlot(Inventory inventory, ServerPlayer owner, EquipmentSlot equipmentSlot, int slotIndex, int x, int y) {
            super(inventory, slotIndex, x, y);
            this.owner = owner;
            this.equipmentSlot = equipmentSlot;
        }

        @Override
        public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
            this.owner.onEquipItem(this.equipmentSlot, oldStack, newStack);
            super.setByPlayer(newStack, oldStack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            // Vanilla 1.21.11: LivingEntity#isEquippableInSlot verifica componente Equippable,
            // slot, tipo di entita' e canUseSlot (equivale a ItemStack#canEquip di NeoForge).
            return this.owner.isEquippableInSlot(stack, this.equipmentSlot);
        }

        @Override
        public boolean isActive() {
            return this.owner.canUseSlot(this.equipmentSlot);
        }

        @Override
        public boolean mayPickup(Player player) {
            ItemStack stack = this.getItem();
            return !stack.isEmpty() && !player.isCreative()
                    && EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)
                    ? false
                    : super.mayPickup(player);
        }
    }

    /** Slot offhand del target: come in {@code InventoryMenu}, segnala il cambio di equipaggiamento. */
    private static final class TargetOffhandSlot extends Slot {
        private final ServerPlayer owner;

        TargetOffhandSlot(Inventory inventory, ServerPlayer owner, int slotIndex, int x, int y) {
            super(inventory, slotIndex, x, y);
            this.owner = owner;
        }

        @Override
        public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
            this.owner.onEquipItem(EquipmentSlot.OFFHAND, oldStack, newStack);
            super.setByPlayer(newStack, oldStack);
        }
    }

    /** Segnaposto decorativo: non accetta né restituisce oggetti. */
    private static final class FillerSlot extends Slot {
        FillerSlot(SimpleContainer fillers, int index, int x, int y) {
            super(fillers, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    private static SimpleContainer createFillerContainer(int size) {
        SimpleContainer fillers = new SimpleContainer(size);
        ItemStack pane = new ItemStack(Items.BLACK_STAINED_GLASS_PANE);
        pane.set(DataComponents.CUSTOM_NAME, Component.literal(" ").withStyle(style -> style.withItalic(false)));
        for (int i = 0; i < size; i++) {
            fillers.setItem(i, pane.copy());
        }
        return fillers;
    }
}
