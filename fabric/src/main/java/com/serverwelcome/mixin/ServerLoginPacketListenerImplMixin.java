package com.serverwelcome.mixin;

import com.mojang.authlib.GameProfile;
import com.serverwelcome.login.LoginManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Login premium per-player sul server offline-mode.
 *
 * <p>Nel flusso vanilla {@code handleHello} decide se fare l'handshake online-mode in
 * base a {@code MinecraftServer.usesAuthentication()} (online-mode globale). Per gli
 * username marcati premium nel modulo Login (server offline-mode) la condizione viene
 * forzata a {@code true}: il client esegue l'handshake di crittografia e il server
 * verifica la sessione con Mojang ({@code hasJoinedServer}) come in un server
 * online-mode. Se il client non e' un account premium valido il join viene rifiutato
 * dal flusso vanilla.</p>
 *
 * <p>Dopo la verifica riuscita {@code startClientVerification(GameProfile)} riceve il
 * profilo Mojang (UUID online): {@link LoginManager#prepareLoginProfile(GameProfile,
 * MinecraftServer)} lo converte nell'UUID offline dello stesso nome (mantenendo le
 * proprieta' skin) e registra la verifica in attesa del join, cosi' il player entra
 * senza password e conserva i dati esistenti.</p>
 */
@Mixin(ServerLoginPacketListenerImpl.class)
public abstract class ServerLoginPacketListenerImplMixin {
    @Shadow
    @Final
    private MinecraftServer server;

    @Shadow
    @Nullable
    private String requestedUsername;

    @Redirect(
            method = "handleHello",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;usesAuthentication()Z"))
    private boolean serverwelcome$premiumHandshake(MinecraftServer server) {
        return server.usesAuthentication() || LoginManager.usesPremiumHandshake(this.requestedUsername, server);
    }

    @ModifyVariable(method = "startClientVerification", at = @At("HEAD"), argsOnly = true)
    private GameProfile serverwelcome$prepareLoginProfile(GameProfile profile) {
        return LoginManager.prepareLoginProfile(profile, this.server);
    }
}
