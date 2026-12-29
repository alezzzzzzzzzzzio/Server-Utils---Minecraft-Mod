package com.serverwelcome.interaction;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.prefix.TextParser;
import com.serverwelcome.text.Lang;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jspecify.annotations.Nullable;

/**
 * Restrizioni di interazione in survival: barili, letti, item frame e in generale
 * blocchi/entità configurati in {@code interaction.blockedBlocks} e
 * {@code interaction.blockedEntities}.
 *
 * <p>Eventi (game bus): {@link PlayerInteractEvent.RightClickBlock},
 * {@link PlayerInteractEvent.EntityInteract}, {@link PlayerInteractEvent.EntityInteractSpecific};
 * opzionali {@link BlockEvent.BreakEvent} ({@code preventBreakingBlockedBlocks}) e
 * {@link AttackEntityEvent} ({@code preventAttackingBlockedEntities}).</p>
 *
 * <p>Quando l'interazione è bloccata: evento cancellato + {@link InteractionResult#FAIL}
 * (ferma la pipeline e la predizione del client), messaggio configurato solo con la mano
 * principale (evita doppioni; versione inglese se il client del player è in inglese),
 * senza toccare creative/spectator (salvo configurazione), con bypass per chi ha
 * {@code serverwelcome.bypass.interaction} (gruppo interno → OP level 2 → {@code PermissionAPI}).</p>
 *
 * <p>Ogni listener è protetto da {@code try/catch RuntimeException}: un errore in una
 * restrizione viene loggato e non rompe l'evento vanilla.</p>
 */
public final class InteractionManager {
    private InteractionManager() {}

    // ------------------------------------------------------------------
    // Right-click su blocco
    // ------------------------------------------------------------------

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded()) {
                return;
            }
            if (event.getLevel().isClientSide()) {
                return;
            }
            if (!(event.getEntity() instanceof ServerPlayer player)) {
                return;
            }
            if (!ModuleManager.isActive(ModuleId.INTERACTION) || !InteractionRules.isAffectedGameMode(player)) {
                return;
            }
            BlockState state = event.getLevel().getBlockState(event.getPos());
            if (!InteractionRules.matchesBlock(state, ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.get())) {
                return;
            }
            String blockId = idString(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            if (bypassed(player, "blocco", blockId, event.getHand())) {
                return;
            }
            ConfigManager.debug("Interazione bloccata: {} -> blocco {} (hand={}, FAIL)",
                    player.getGameProfile().name(), blockId, event.getHand());
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            if (event.getHand() == InteractionHand.MAIN_HAND) {
                notifyBlocked(player);
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella restrizione RightClickBlock", e);
        }
    }

    // ------------------------------------------------------------------
    // Right-click su entità (item frame, glow item frame, ...)
    // ------------------------------------------------------------------

    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        try {
            if (shouldBlockEntity(event.getEntity(), event.getHand(), event.getTarget())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella restrizione EntityInteract", e);
        }
    }

    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        try {
            if (shouldBlockEntity(event.getEntity(), event.getHand(), event.getTarget())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella restrizione EntityInteractSpecific", e);
        }
    }

    private static boolean shouldBlockEntity(Entity actor, InteractionHand hand, Entity target) {
        if (!ServerWelcomeConfig.SPEC.isLoaded()) {
            return false;
        }
        if (!(actor instanceof ServerPlayer player) || player.level().isClientSide()) {
            return false;
        }
        if (!ModuleManager.isActive(ModuleId.INTERACTION) || !InteractionRules.isAffectedGameMode(player)) {
            return false;
        }
        EntityType<?> type = target.getType();
        if (!InteractionRules.matchesEntity(type, ServerWelcomeConfig.INTERACTION_BLOCKED_ENTITIES.get())) {
            return false;
        }
        String entityId = idString(BuiltInRegistries.ENTITY_TYPE.getKey(type));
        if (bypassed(player, "entità", entityId, hand)) {
            return false;
        }
        ConfigManager.debug("Interazione bloccata: {} -> entità {} (hand={}, FAIL)",
                player.getGameProfile().name(), entityId, hand);
        if (hand == InteractionHand.MAIN_HAND) {
            notifyBlocked(player);
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Opzioni: rottura blocchi / attacco entità
    // ------------------------------------------------------------------

    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded() || !ModuleManager.isActive(ModuleId.INTERACTION)
                    || !ServerWelcomeConfig.INTERACTION_PREVENT_BREAKING_BLOCKED_BLOCKS.get()) {
                return;
            }
            if (!(event.getPlayer() instanceof ServerPlayer player) || !InteractionRules.isAffectedGameMode(player)) {
                return;
            }
            BlockState state = event.getState();
            if (!InteractionRules.matchesBlock(state, ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.get())) {
                return;
            }
            String blockId = idString(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            if (bypassed(player, "blocco", blockId, null)) {
                return;
            }
            ConfigManager.debug("Rottura bloccata: {} -> blocco {} (preventBreakingBlockedBlocks=true)",
                    player.getGameProfile().name(), blockId);
            event.setCanceled(true);
            notifyBlocked(player);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella restrizione BreakEvent", e);
        }
    }

    public static void onAttackEntity(AttackEntityEvent event) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded() || !ModuleManager.isActive(ModuleId.INTERACTION)
                    || !ServerWelcomeConfig.INTERACTION_PREVENT_ATTACKING_BLOCKED_ENTITIES.get()) {
                return;
            }
            if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()
                    || !InteractionRules.isAffectedGameMode(player)) {
                return;
            }
            Entity target = event.getTarget();
            EntityType<?> type = target.getType();
            if (!InteractionRules.matchesEntity(type, ServerWelcomeConfig.INTERACTION_BLOCKED_ENTITIES.get())) {
                return;
            }
            String entityId = idString(BuiltInRegistries.ENTITY_TYPE.getKey(type));
            if (bypassed(player, "entità", entityId, null)) {
                return;
            }
            ConfigManager.debug("Attacco bloccato: {} -> entità {} (preventAttackingBlockedEntities=true)",
                    player.getGameProfile().name(), entityId);
            event.setCanceled(true);
            notifyBlocked(player);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella restrizione AttackEntityEvent", e);
        }
    }

    // ------------------------------------------------------------------
    // Bypass e messaggio
    // ------------------------------------------------------------------

    /** {@code true} se il player ha {@code serverwelcome.bypass.interaction} (gruppo → OP → PermissionAPI). */
    private static boolean bypassed(ServerPlayer player, String kind, String targetId, @Nullable InteractionHand hand) {
        if (!PermissionManager.canBypassInteraction(player)) {
            return false;
        }
        ConfigManager.debug("Interazione consentita (bypass serverwelcome.bypass.interaction): {} -> {} {} (hand={})",
                player.getGameProfile().name(), kind, targetId, hand == null ? "-" : hand.name());
        return true;
    }

    /**
     * Invia il messaggio configurato al player: con client in inglese usa
     * {@code interaction.messageEnglish} se non vuoto, altrimenti {@code interaction.message}.
     */
    private static void notifyBlocked(ServerPlayer player) {
        String rawMessage = messageFor(player);
        ConfigManager.debug("Notifica blocco a {}: lang={}, actionBar={}, messaggio='{}'",
                player.getGameProfile().name(), Lang.forPlayer(player),
                ServerWelcomeConfig.INTERACTION_ACTION_BAR.get(), TextParser.toLogText(rawMessage));
        if (rawMessage != null && !rawMessage.isBlank()) {
            Component message = TextParser.parseLegacy(rawMessage);
            if (ServerWelcomeConfig.INTERACTION_ACTION_BAR.get()) {
                player.displayClientMessage(message, true);
            } else {
                player.sendSystemMessage(message);
            }
        }
    }

    static String messageFor(ServerPlayer player) {
        String base = ServerWelcomeConfig.INTERACTION_MESSAGE.get();
        if (Lang.forPlayer(player) == Lang.EN) {
            String english = ServerWelcomeConfig.INTERACTION_MESSAGE_ENGLISH.get();
            if (english != null && !english.isBlank()) {
                return english;
            }
        }
        return base == null ? "" : base;
    }

    private static String idString(@Nullable Identifier id) {
        return id == null ? "?" : id.toString();
    }
}
