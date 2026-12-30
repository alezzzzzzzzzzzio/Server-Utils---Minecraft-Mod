package com.serverwelcome.mixin;

import com.serverwelcome.login.LoginManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Impedisce ai player non autenticati al modulo Login di raccogliere i drop a terra
 * (anche se il movimento e i pacchetti di interazione sono gia' bloccati da
 * {@link LoginGuardMixin}).
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityPickupMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockPickup(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer && LoginManager.isLocked(serverPlayer)) {
            ci.cancel();
        }
    }
}
