package com.serverwelcome.mixin;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Accessor Mixin sul campo privato {@code source} di {@link CommandSourceStack}.
 *
 * <p>Serve a recuperare il <b>vero chiamante</b> di un comando: {@code /execute as <player>}
 * cambia {@code entity}/{@code getPlayer()} (e quindi {@code getTextName()}), ma lascia
 * intatto il campo {@code source} originale (verificato su 1.21.11: {@code withEntity}
 * copia {@code source} e {@code permissions} dal stack originale). I controlli di permesso
 * devono usare questo valore, mai {@code getPlayer()}, per non farsi ingannare da un
 * entity sostituito. Su Fabric il nome del campo viene rimappato a intermediary in fase
 * di build; su NeoForge il runtime usa i nomi Mojang.</p>
 */
@Mixin(CommandSourceStack.class)
public interface CommandSourceStackAccessor {
    @Accessor("source")
    CommandSource serverwelcome$getOriginalSource();
}
