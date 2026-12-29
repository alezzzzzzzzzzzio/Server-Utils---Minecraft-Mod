package com.serverwelcome.sound;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Suoni di feedback (solo suoni vanilla di Minecraft) per teletrasporti, negozio,
 * case, warp, TPA ed errori.
 *
 * <p>Tutti i suoni sono inviati dal server con {@code Level.playSound} alla posizione
 * del player (nessun asset o registrazione lato client). Si disattivano o si regolano
 * con {@code [sounds]} in {@code serverwelcome-common.toml}: {@code enabled} e
 * {@code volume} (moltiplicatore 0..2). In 1.21.11 alcuni campi di {@code SoundEvents}
 * sono {@code Holder.Reference<SoundEvent>} (es. {@code UI_BUTTON_CLICK},
 * {@code NOTE_BLOCK_BASS}, {@code NOTE_BLOCK_PLING}) e altri {@code SoundEvent}: la
 * classe gestisce entrambi con gli overload di {@code Level.playSound}.</p>
 */
public final class SoundService {
    private SoundService() {}

    // ------------------------------------------------------------------
    // Negozio e comandi
    // ------------------------------------------------------------------

    /** Click su scheda/bottone del negozio. */
    public static void click(ServerPlayer player) {
        play(player, SoundEvents.UI_BUTTON_CLICK, SoundSource.MASTER, 0.35f, 1.1f);
    }

    /** Acquisto o operazione importante riuscita. */
    public static void success(ServerPlayer player) {
        play(player, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.4f);
    }

    /** Riscatto/consegna di un kit. */
    public static void claim(ServerPlayer player) {
        play(player, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.55f, 1.2f);
    }

    /** Casa o warp impostato/aggiornato, configurazione salvata. */
    public static void set(ServerPlayer player) {
        play(player, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.55f, 1.25f);
    }

    /** Casa o warp eliminato, scheda chiusa. */
    public static void delete(ServerPlayer player) {
        play(player, SoundEvents.NOTE_BLOCK_BASS, SoundSource.MASTER, 0.6f, 0.8f);
    }

    /** Operazione rifiutata (permesso, saldo, limite, nome non valido, ecc.). */
    public static void error(ServerPlayer player) {
        play(player, SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.5f, 1.05f);
    }

    // ------------------------------------------------------------------
    // Teletrasporti
    // ------------------------------------------------------------------

    /** Teletrasporto in attesa (delay avviato). */
    public static void teleportStart(ServerPlayer player) {
        play(player, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.55f, 1.35f);
    }

    /** Teletrasporto completato. */
    public static void teleportSuccess(ServerPlayer player) {
        play(player, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.0f);
    }

    /** Teletrasporto annullato. */
    public static void teleportCancel(ServerPlayer player) {
        play(player, SoundEvents.NOTE_BLOCK_BASS, SoundSource.MASTER, 0.7f, 0.7f);
    }

    // ------------------------------------------------------------------
    // TPA
    // ------------------------------------------------------------------

    /** Richiesta TPA inviata. */
    public static void requestSent(ServerPlayer player) {
        play(player, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, 1.5f);
    }

    /** Nuova richiesta TPA ricevuta (notifica al destinatario). */
    public static void requestReceived(ServerPlayer player) {
        play(player, SoundEvents.NOTE_BLOCK_PLING, SoundSource.MASTER, 0.9f, 1.4f);
    }

    /** Richiesta TPA accettata (conferma al destinatario). */
    public static void accepted(ServerPlayer player) {
        play(player, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.5f, 1.15f);
    }

    /** Richiesta TPA rifiutata. */
    public static void denied(ServerPlayer player) {
        play(player, SoundEvents.NOTE_BLOCK_BASS, SoundSource.MASTER, 0.6f, 0.9f);
    }

    /** Richiesta/teletrasporto TPA annullato o scaduto. */
    public static void cancel(ServerPlayer player) {
        play(player, SoundEvents.NOTE_BLOCK_BASS, SoundSource.MASTER, 0.6f, 0.85f);
    }

    // ------------------------------------------------------------------
    // Notifiche (messaggi automatici)
    // ------------------------------------------------------------------

    /**
     * Suono di notifica dei messaggi automatici inviato con {@link ClientboundSoundPacket}
     * al solo {@code player}: ogni destinatario lo sente una volta sola, alla propria
     * posizione e indipendentemente dalla distanza dagli altri giocatori. Rispetta
     * {@code [sounds] enabled/volume} (moltiplicatore globale) e i parametri del modulo
     * broadcast (id registro vanilla, volume, pitch).
     *
     * @return {@code true} se il pacchetto sonoro e' stato inviato
     */
    public static boolean notification(ServerPlayer player, Identifier soundId, float volume, float pitch) {
        if (player == null || soundId == null || player.connection == null || !enabled()) {
            return false;
        }
        Holder<SoundEvent> sound = BuiltInRegistries.SOUND_EVENT.get(soundId).orElse(null);
        if (sound == null) {
            return false;
        }
        float scaledVolume = scaled(volume);
        if (scaledVolume <= 0.0f) {
            return false;
        }
        try {
            player.connection.send(new ClientboundSoundPacket(sound, SoundSource.MASTER,
                    player.getX(), player.getY(), player.getZ(), scaledVolume, pitch, player.getRandom().nextLong()));
            ConfigManager.debug("Suono: {} -> {} (vol={}, pitch={})", player.getGameProfile().name(), soundId,
                    String.format(Locale.ROOT, "%.2f", scaledVolume), pitch);
            return true;
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella riproduzione del suono di notifica {}", soundId, e);
            return false;
        }
    }

    // ------------------------------------------------------------------
    // Interni
    // ------------------------------------------------------------------

    private static boolean enabled() {
        if (!ServerWelcomeConfig.SPEC.isLoaded() || !ServerWelcomeConfig.SOUNDS_ENABLED.get()) {
            return false;
        }
        return ServerWelcomeConfig.SOUNDS_VOLUME.get() > 0.0;
    }

    private static float scaled(float baseVolume) {
        double multiplier = ServerWelcomeConfig.SOUNDS_VOLUME.get();
        return (float) Math.max(0.0, Math.min(2.0, baseVolume * multiplier));
    }

    private static void play(ServerPlayer player, SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (player == null || sound == null || !enabled()) {
            return;
        }
        float scaledVolume = scaled(volume);
        if (scaledVolume <= 0.0f) {
            return;
        }
        try {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, source,
                    scaledVolume, pitch);
            ConfigManager.debug("Suono: {} -> {} (vol={}, pitch={})", player.getGameProfile().name(),
                    sound.location(), String.format(Locale.ROOT, "%.2f", scaledVolume), pitch);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella riproduzione del suono {}", sound.location(), e);
        }
    }

    private static void play(ServerPlayer player, Holder<SoundEvent> sound, SoundSource source, float volume,
            float pitch) {
        if (player == null || sound == null || !enabled()) {
            return;
        }
        float scaledVolume = scaled(volume);
        if (scaledVolume <= 0.0f) {
            return;
        }
        try {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, source,
                    scaledVolume, pitch);
            ConfigManager.debug("Suono: {} -> {} (vol={}, pitch={})", player.getGameProfile().name(),
                    sound.value().location(), String.format(Locale.ROOT, "%.2f", scaledVolume), pitch);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella riproduzione del suono", e);
        }
    }
}
