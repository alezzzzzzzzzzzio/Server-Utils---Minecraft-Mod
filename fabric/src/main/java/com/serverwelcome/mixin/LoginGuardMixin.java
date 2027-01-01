package com.serverwelcome.mixin;

import com.serverwelcome.login.LoginManager;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ServerboundPickItemFromBlockPacket;
import net.minecraft.network.protocol.game.ServerboundPickItemFromEntityPacket;
import net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocca movimento, interazioni, inventario, chat e comandi dei player non ancora
 * autenticati al modulo Login (server offline-mode). Sono consentiti solo i comandi
 * {@code /login}, {@code /register} e {@code /premium} (con alias); il messaggio di
 * promemoria viene inviato con throttling. Il controllo e' lato server: anche un client
 * modificato non puo' aggirare il blocco.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class LoginGuardMixin {
    @Shadow
    public ServerPlayer player;

    private boolean serverwelcome$locked() {
        return LoginManager.isLocked(this.player);
    }

    @Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockMove(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            // I pacchetti con una posizione non vengono applicati, ma se il client si e'
            // spostato rispetto alla posizione bloccata il tick gli invia una correzione
            // (niente movimento visibile). I pacchetti di sola rotazione passano: il player
            // puo' guardarsi intorno restando fermo.
            LoginManager.onBlockedMove(this.player, packet);
            if (packet.hasPosition() || !packet.hasRotation()) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "handleMoveVehicle", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockMoveVehicle(ServerboundMoveVehiclePacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handlePlayerInput", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockInput(ServerboundPlayerInputPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockAction(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleUseItemOn", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockUseItemOn(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleUseItem", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockUseItem(ServerboundUseItemPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleInteract", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockInteract(ServerboundInteractPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handlePickItemFromBlock", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockPickBlock(ServerboundPickItemFromBlockPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handlePickItemFromEntity", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockPickEntity(ServerboundPickItemFromEntityPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleTeleportToEntityPacket", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockTeleportToEntity(ServerboundTeleportToEntityPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleChat", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockChat(ServerboundChatPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            LoginManager.remindLocked(this.player);
            ci.cancel();
        }
    }

    @Inject(method = "handleChatCommand", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockCommand(ServerboundChatCommandPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked() && !LoginManager.isAllowedLockedCommand(packet.command())) {
            LoginManager.remindLocked(this.player);
            ci.cancel();
        }
    }

    @Inject(method = "handleSignedChatCommand", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockSignedCommand(ServerboundChatCommandSignedPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked() && !LoginManager.isAllowedLockedCommand(packet.command())) {
            LoginManager.remindLocked(this.player);
            ci.cancel();
        }
    }

    @Inject(method = "handleAnimate", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockAnimate(ServerboundSwingPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handlePlayerCommand", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockPlayerCommand(ServerboundPlayerCommandPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handlePlayerAbilities", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockAbilities(ServerboundPlayerAbilitiesPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleSetCarriedItem", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockCarriedItem(ServerboundSetCarriedItemPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleContainerClick", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockContainerClick(ServerboundContainerClickPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleContainerButtonClick", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockContainerButton(ServerboundContainerButtonClickPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleSetCreativeModeSlot", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockCreativeSlot(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handlePlaceRecipe", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockRecipe(ServerboundPlaceRecipePacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleEditBook", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockBook(ServerboundEditBookPacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleSignUpdate", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockSign(ServerboundSignUpdatePacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "handleSelectTrade", at = @At("HEAD"), cancellable = true)
    private void serverwelcome$blockTrade(ServerboundSelectTradePacket packet, CallbackInfo ci) {
        if (serverwelcome$locked()) {
            ci.cancel();
        }
    }
}
