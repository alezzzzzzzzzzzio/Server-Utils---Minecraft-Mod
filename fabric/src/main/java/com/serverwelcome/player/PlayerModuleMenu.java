package com.serverwelcome.player;

/**
 * Marker per i menu aperti dai comandi del modulo Player Management (cestino, invsee,
 * ender chest di un altro giocatore, ender chest proprio, crafting table virtuale):
 * permette di chiuderli in sicurezza quando il modulo o il singolo comando vengono
 * disattivati.
 */
public interface PlayerModuleMenu {
    /** Id del {@link PlayerCommand} che ha aperto il menu (es. {@code trash}). */
    String commandId();
}
