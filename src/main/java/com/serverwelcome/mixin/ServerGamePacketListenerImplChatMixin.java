package com.serverwelcome.mixin;

import com.serverwelcome.prefix.PrefixManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Prefisso in modalità {@code events} sul solo corpo del messaggio di chat.
 * Equivale a {@code ServerChatEvent} di NeoForge (che decora il messaggio prima della
 * trasmissione): su Fabric si interviene su {@code broadcastChatMessage(PlayerChatMessage)}
 * sostituendo il contenuto non firmato con prefisso + contenuto originale quando
 * {@code prefix.mode = "events"} e {@code prefix.applyToChat = true}.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplChatMixin {
    @Shadow
    public ServerPlayer player;

    @ModifyVariable(method = "broadcastChatMessage", at = @At("HEAD"), argsOnly = true)
    private PlayerChatMessage serverwelcome$applyChatPrefix(PlayerChatMessage message) {
        if (message == null || this.player == null) {
            return message;
        }
        Component original = message.decoratedContent();
        Component modified = PrefixManager.applyChatFormat(this.player, original);
        if (modified == original) {
            return message;
        }
        return message.withUnsignedContent(modified);
    }
}
