package com.serverwelcome.mixin;

import com.serverwelcome.prefix.PrefixManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prefisso in modalità {@code events}: nome nella tab list.
 * Equivale a {@code PlayerEvent.TabListNameFormat} di NeoForge: vanilla
 * {@code ServerPlayer#getTabListDisplayName()} restituisce {@code null} (il client usa il
 * nome del profilo), qui viene valorizzato con prefisso + nome quando
 * {@code prefix.mode = "events"} e {@code prefix.applyToTabList = true}. Il refresh dopo
 * un cambio di prefisso invia {@code ClientboundPlayerInfoUpdatePacket(UPDATE_DISPLAY_NAME)}.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTabListMixin {
    @Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true)
    private void serverwelcome$applyTabListName(CallbackInfoReturnable<Component> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        Component original = cir.getReturnValue();
        Component modified = PrefixManager.applyTabListFormat(self, original);
        if (modified != original) {
            cir.setReturnValue(modified);
        }
    }
}
