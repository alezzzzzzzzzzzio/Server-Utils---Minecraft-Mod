package com.serverwelcome.mixin;

import com.serverwelcome.prefix.PrefixManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prefisso in modalità {@code events}: nome visualizzato lato server (chat, join, morti).
 * Equivale a {@code PlayerEvent.NameFormat} di NeoForge: su Fabric non esiste l'evento,
 * quindi si interviene sul risultato di {@code Player#getDisplayName()} (solo per
 * {@link ServerPlayer}, solo con {@code prefix.mode = "events"} e
 * {@code prefix.applyToDisplayName = true}). In modalità {@code scoreboard} non fa nulla:
 * il prefisso arriva dal team vanilla.
 */
@Mixin(Player.class)
public abstract class PlayerDisplayNameMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void serverwelcome$applyDisplayName(CallbackInfoReturnable<Component> cir) {
        if ((Object) this instanceof ServerPlayer player) {
            Component original = cir.getReturnValue();
            Component modified = PrefixManager.applyNameFormat(player, original);
            if (modified != original) {
                cir.setReturnValue(modified);
            }
        }
    }
}
