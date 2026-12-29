package com.serverwelcome.teleport.warps;

import com.serverwelcome.teleport.TeleportDestination;
import net.minecraft.resources.Identifier;

/**
 * Un warp globale: nome (univoco), dimensione, coordinate/rotazione e prezzo di utilizzo
 * (0 = gratuito). Salvato in {@code config/serverwelcome-warps.toml}.
 */
public record Warp(String name, Identifier dimension, double x, double y, double z, float yaw, float pitch,
        double price) {
    public TeleportDestination toDestination() {
        return new TeleportDestination(dimension, x, y, z, yaw, pitch);
    }

    public boolean isFree() {
        return price <= 0.0;
    }
}
