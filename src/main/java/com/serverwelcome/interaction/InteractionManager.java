package com.serverwelcome.interaction;

import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.PermissionManager;
import com.serverwelcome.prefix.TextParser;
import com.serverwelcome.text.Lang;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Restrizioni di interazione in survival: barili, letti, item frame e in generale
 * blocchi/entità configurati in {@code interaction.blockedBlocks} e
 * {@code interaction.blockedEntities}.
 *
 * <p>Versione Fabric (callback Fabric API, stessi punti di aggancio della versione
 * NeoForge): {@link UseBlockCallback} (equivale a {@code PlayerInteractEvent.RightClickBlock},
 * in testa a {@code ServerPlayerGameMode.useItemOn}), {@link UseEntityCallback} (equivale a
 * {@code EntityInteract}/{@code EntityInteractSpecific}, in testa a {@code handleInteract}
 * del server), {@link PlayerBlockBreakEvents#BEFORE} (opzionale,
 * {@code preventBreakingBlockedBlocks}) e {@link AttackEntityCallback} (opzionale,
 * {@code preventAttackingBlockedEntities}).</p>
 *
 * <p>Quando l'interazione è bloccata: {@link InteractionResult#FAIL} (ferma la pipeline e
 * la predizione del client; per la rottura il callback restituisce {@code false}),
 * messaggio configurato solo con la mano principale (evita doppioni; versione inglese se
 * il client del player è in inglese), senza toccare creative/spectator (salvo
 * configurazione), con bypass per chi ha {@code serverwelcome.bypass.interaction}
 * (gruppo interno → OP level 2 → LuckPerms/fabric-permissions-api).</p>
 *
 * <p>Ogni callback è protetto da {@code try/catch RuntimeException}: un errore in una
 * restrizione viene loggato e non rompe l'evento vanilla.</p>
 */
public final class InteractionManager {
    private InteractionManager() {}

    /** Registra i callback Fabric (chiamato una volta all'avvio da {@code ServerWelcomeMod}). */
    public static void register() {
        UseBlockCallback.EVENT.register(InteractionManager::onUseBlock);
        UseEntityCallback.EVENT.register(InteractionManager::onUseEntity);
        PlayerBlockBreakEvents.BEFORE.register(InteractionManager::onBlockBreak);
        AttackEntityCallback.EVENT.register(InteractionManager::onAttackEntity);
    }

    // ------------------------------------------------------------------
    // Right-click su blocco
    // ------------------------------------------------------------------

    private static InteractionResult onUseBlock(net.minecraft.world.entity.player.Player actor, Level level,
            InteractionHand hand, BlockHitResult hitResult) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded() || level.isClientSide()) {
                return InteractionResult.PASS;
            }
            if (!(actor instanceof ServerPlayer player)) {
                return InteractionResult.PASS;
            }
            if (!ModuleManager.isActive(ModuleId.INTERACTION) || !InteractionRules.isAffectedGameMode(player)) {
                return InteractionResult.PASS;
            }
            BlockState state = level.getBlockState(hitResult.getBlockPos());
            if (!InteractionRules.matchesBlock(state, ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.get())) {
                return InteractionResult.PASS;
            }
            String blockId = idString(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            if (bypassed(player, "blocco", blockId, hand)) {
                return InteractionResult.PASS;
            }
            ConfigManager.debug("Interazione bloccata: {} -> blocco {} (hand={}, FAIL)",
                    player.getGameProfile().name(), blockId, hand);
            if (hand == InteractionHand.MAIN_HAND) {
                notifyBlocked(player);
            }
            return InteractionResult.FAIL;
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella restrizione RightClickBlock", e);
            return InteractionResult.PASS;
        }
    }

    // ------------------------------------------------------------------
    // Right-click su entità (item frame, glow item frame, ...)
    // ------------------------------------------------------------------

    private static InteractionResult onUseEntity(net.minecraft.world.entity.player.Player actor, Level level,
            InteractionHand hand, Entity target, @Nullable EntityHitResult hitResult) {
        try {
            if (shouldBlockEntity(actor, hand, target)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella restrizione EntityInteract", e);
            return InteractionResult.PASS;
        }
    }

    private static boolean shouldBlockEntity(net.minecraft.world.entity.player.Player actor, InteractionHand hand, Entity target) {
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

    private static boolean onBlockBreak(Level level, net.minecraft.world.entity.player.Player actor, BlockPos pos,
            BlockState state, @Nullable BlockEntity blockEntity) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded() || !ModuleManager.isActive(ModuleId.INTERACTION)
                    || !ServerWelcomeConfig.INTERACTION_PREVENT_BREAKING_BLOCKED_BLOCKS.get()) {
                return true;
            }
            if (!(actor instanceof ServerPlayer player) || !InteractionRules.isAffectedGameMode(player)) {
                return true;
            }
            if (!InteractionRules.matchesBlock(state, ServerWelcomeConfig.INTERACTION_BLOCKED_BLOCKS.get())) {
                return true;
            }
            String blockId = idString(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            if (bypassed(player, "blocco", blockId, null)) {
                return true;
            }
            ConfigManager.debug("Rottura bloccata: {} -> blocco {} (preventBreakingBlockedBlocks=true)",
                    player.getGameProfile().name(), blockId);
            notifyBlocked(player);
            return false;
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella restrizione BreakEvent", e);
            return true;
        }
    }

    private static InteractionResult onAttackEntity(net.minecraft.world.entity.player.Player actor, Level level,
            InteractionHand hand, Entity target, @Nullable EntityHitResult hitResult) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded() || !ModuleManager.isActive(ModuleId.INTERACTION)
                    || !ServerWelcomeConfig.INTERACTION_PREVENT_ATTACKING_BLOCKED_ENTITIES.get()) {
                return InteractionResult.PASS;
            }
            if (!(actor instanceof ServerPlayer player) || player.level().isClientSide()
                    || !InteractionRules.isAffectedGameMode(player)) {
                return InteractionResult.PASS;
            }
            EntityType<?> type = target.getType();
            if (!InteractionRules.matchesEntity(type, ServerWelcomeConfig.INTERACTION_BLOCKED_ENTITIES.get())) {
                return InteractionResult.PASS;
            }
            String entityId = idString(BuiltInRegistries.ENTITY_TYPE.getKey(type));
            if (bypassed(player, "entità", entityId, null)) {
                return InteractionResult.PASS;
            }
            ConfigManager.debug("Attacco bloccato: {} -> entità {} (preventAttackingBlockedEntities=true)",
                    player.getGameProfile().name(), entityId);
            notifyBlocked(player);
            return InteractionResult.FAIL;
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella restrizione AttackEntityEvent", e);
            return InteractionResult.PASS;
        }
    }

    // ------------------------------------------------------------------
    // Bypass e messaggio
    // ------------------------------------------------------------------

    /** {@code true} se il player ha {@code serverwelcome.bypass.interaction} (gruppo → OP → LuckPerms). */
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
