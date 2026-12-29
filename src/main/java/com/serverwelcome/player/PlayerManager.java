package com.serverwelcome.player;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.serverwelcome.ServerWelcomeMod;
import com.serverwelcome.command.ModuleCommands;
import com.serverwelcome.config.ConfigManager;
import com.serverwelcome.config.ServerWelcomeConfig;
import com.serverwelcome.module.ModuleId;
import com.serverwelcome.module.ModuleManager;
import com.serverwelcome.perms.InternalGroups;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Logica del modulo <b>Player Management</b>: operazioni dei comandi, stato di volo e
 * god mode, tempo di gioco persistente, ripristino alla riconnessione e pulizia degli
 * stati temporanei quando il modulo o un singolo comando vengono disattivati.
 *
 * <p><b>Dati persistenti</b> (dentro {@code PlayerPersisted}, quindi salvati nel
 * playerdata e copiati al respawn): {@code serverwelcome:playtime} (secondi di gioco,
 * long), {@code serverwelcome:fly} e {@code serverwelcome:god} (flag booleani scritti
 * solo se la rispettiva opzione {@code *PersistOnReconnect} è attiva).</p>
 *
 * <p><b>Stati temporanei</b> (solo in memoria, per UUID): {@link #FLYING} (giocatori con
 * volo concesso da /fly) e {@link #GOD} (giocatori invulnerabili). Vengono azzerati al
 * logout, alla disattivazione del modulo o del singolo comando e ripristinati dal dato
 * persistente al login / alla riattivazione, secondo configurazione.</p>
 */
public final class PlayerManager {
    /** Chiave in {@code PlayerPersisted}: secondi totali di gioco. */
    public static final String KEY_PLAYTIME = "serverwelcome:playtime";
    /** Chiave in {@code PlayerPersisted}: stato /fly salvato (se flyPersistOnReconnect). */
    public static final String KEY_FLY = "serverwelcome:fly";
    /** Chiave in {@code PlayerPersisted}: stato /god salvato (se godPersistOnReconnect). */
    public static final String KEY_GOD = "serverwelcome:god";

    private static final String NEOFORGE_DATA_TAG = "NeoForgeData";

    private static final Set<UUID> FLYING = new HashSet<>();
    private static final Set<UUID> GOD = new HashSet<>();
    private static long playtimeTicks = 0L;

    private PlayerManager() {}

    public enum FlyResult {
        ENABLED,
        DISABLED,
        NOT_APPLICABLE
    }

    public enum HatResult {
        /** Mano principale e slot testa vuoti. */
        EMPTY,
        /** Il cappello è stato tolto e restituito alla mano principale. */
        REMOVED,
        /** L'oggetto in mano è stato indossato (il vecchio cappello è tornato in mano). */
        WORN
    }

    public enum RepairResult {
        NO_ITEM,
        NOT_DAMAGEABLE,
        ALREADY_FULL,
        REPAIRED
    }

    // ------------------------------------------------------------------
    // /feed e /heal
    // ------------------------------------------------------------------

    /** Fame al massimo (20) e saturazione piena (20.0): non tocca la salute. */
    public static void feed(ServerPlayer player) {
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(20.0F);
        ConfigManager.debug("Player: fame ripristinata per {} (food=20, saturation=20.0)", name(player));
    }

    /**
     * Salute al massimo, rimozione degli effetti negativi configurati in
     * {@code player.healEffects} e (se {@code player.healExtinguishFire}) spegnimento del
     * fuoco. Non modifica fame né saturazione: restituisce il numero di effetti rimossi.
     */
    public static int heal(ServerPlayer player) {
        float before = player.getHealth();
        player.setHealth(player.getMaxHealth());
        int removedEffects = removeConfiguredEffects(player);
        if (PlayerConfig.healExtinguishFire()) {
            player.clearFire();
        }
        ConfigManager.debug("Player: guarito {} (vita {} -> {}, effetti rimossi: {})",
                name(player), formatFloat(before), formatFloat(player.getHealth()), removedEffects);
        return removedEffects;
    }

    private static int removeConfiguredEffects(ServerPlayer player) {
        List<String> configured = PlayerConfig.healEffectIds();
        if (configured.isEmpty()) {
            return 0;
        }
        Set<Identifier> toRemove = new HashSet<>();
        for (String raw : configured) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            Identifier id = Identifier.tryParse(raw.trim());
            if (id != null) {
                toRemove.add(id);
            }
        }
        if (toRemove.isEmpty()) {
            return 0;
        }
        int removed = 0;
        for (MobEffectInstance instance : List.copyOf(player.getActiveEffects())) {
            Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect().value());
            if (id != null && toRemove.contains(id) && player.removeEffect(instance.getEffect())) {
                removed++;
            }
        }
        return removed;
    }

    // ------------------------------------------------------------------
    // /fly
    // ------------------------------------------------------------------

    public static boolean isFlying(UUID playerId) {
        return FLYING.contains(playerId);
    }

    public static boolean isGod(UUID playerId) {
        return GOD.contains(playerId);
    }

    /**
     * Attiva/disattiva il volo per il target in Sopravvivenza/Avventura. In Creativa e
     * Spettatore il comando non è applicabile (non viene modificata la modalità né lo
     * stato di volo della modalità).
     */
    public static FlyResult toggleFly(ServerPlayer target) {
        if (!isFlyGameMode(target)) {
            return FlyResult.NOT_APPLICABLE;
        }
        UUID id = target.getUUID();
        if (FLYING.contains(id)) {
            FLYING.remove(id);
            disableFlyAbilities(target);
            clearPersistedFlag(target, KEY_FLY);
            ConfigManager.debug("Player: volo disattivato per {}", name(target));
            return FlyResult.DISABLED;
        }
        FLYING.add(id);
        applyFlyAbilities(target, true);
        if (PlayerConfig.flyPersistOnReconnect()) {
            setPersistedFlag(target, KEY_FLY);
        } else {
            clearPersistedFlag(target, KEY_FLY);
        }
        ConfigManager.debug("Player: volo attivato per {} (persistito={})", name(target),
                PlayerConfig.flyPersistOnReconnect());
        return FlyResult.ENABLED;
    }

    private static boolean isFlyGameMode(ServerPlayer player) {
        GameType mode = player.gameMode();
        return mode == GameType.SURVIVAL || mode == GameType.ADVENTURE;
    }

    /**
     * Concede il volo in Sopravvivenza/Avventura usando l'attributo NeoForge
     * {@code neoforge:creative_flight} (in 1.21.11 {@code Abilities.mayfly} è deprecato:
     * {@code Player#mayFly()} e il client leggono anche questo attributo, che sopravvive a
     * respawn e cambi di dimensione) e avvia il volo. In Creativa/Spettatore lascia le
     * abilità vanilla. Il valore base 1.0 viene salvato nel playerdata come gli altri
     * attributi.
     */
    private static void applyFlyAbilities(ServerPlayer player, boolean startFlying) {
        if (!isFlyGameMode(player) || !player.isAlive() || player.isDeadOrDying()) {
            return;
        }
        boolean changed = false;
        AttributeInstance attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (attribute != null && attribute.getBaseValue() < 1.0) {
            attribute.setBaseValue(1.0);
            changed = true;
        }
        Abilities abilities = player.getAbilities();
        if (startFlying && !abilities.flying) {
            abilities.flying = true;
            changed = true;
        }
        if (changed) {
            player.onUpdateAbilities();
        }
    }

    /**
     * Toglie il permesso di volo concesso da /fly azzerando l'attributo
     * {@code neoforge:creative_flight}. In Sopravvivenza/Avventura interrompe anche il
     * volo; in Creativa/Spettatore non tocca {@code abilities.flying} (volo della modalità).
     */
    private static void disableFlyAbilities(ServerPlayer player) {
        boolean changed = false;
        AttributeInstance attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (attribute != null && attribute.getBaseValue() != 0.0) {
            attribute.setBaseValue(0.0);
            changed = true;
        }
        if (isFlyGameMode(player)) {
            Abilities abilities = player.getAbilities();
            if (abilities.flying) {
                abilities.flying = false;
                changed = true;
            }
        }
        if (changed) {
            player.onUpdateAbilities();
        }
    }

    /** Azzera il volo concesso dalla mod se il giocatore è in Sopravvivenza/Avventura (login con modulo spento o stato non valido). */
    private static void suppressModFlight(ServerPlayer player) {
        if (!isFlyGameMode(player)) {
            return;
        }
        disableFlyAbilities(player);
    }

    /**
     * Riapplica il volo se l'attributo è stato perso senza un comando dell'admin (es.
     * azzerato da altri). Non forza {@code flying}: se il permesso è presente il
     * giocatore può atterrare con il doppio salto senza che il tick lo faccia ripartire.
     */
    private static void ensureFlyAbilities(ServerPlayer player) {
        if (!isFlyGameMode(player) || !player.isAlive() || player.isDeadOrDying()) {
            return;
        }
        AttributeInstance attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (attribute != null && attribute.getBaseValue() < 1.0) {
            attribute.setBaseValue(1.0);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            ConfigManager.debug("Player: volo riapplicato per {} (attributo creative_flight ripristinato)", name(player));
        }
    }

    // ------------------------------------------------------------------
    // /god
    // ------------------------------------------------------------------

    /** Attiva/disattiva la modalità god; restituisce il nuovo stato. */
    public static boolean toggleGod(ServerPlayer target) {
        UUID id = target.getUUID();
        if (GOD.contains(id)) {
            GOD.remove(id);
            clearPersistedFlag(target, KEY_GOD);
            ConfigManager.debug("Player: god disattivato per {}", name(target));
            return false;
        }
        GOD.add(id);
        if (PlayerConfig.godPersistOnReconnect()) {
            setPersistedFlag(target, KEY_GOD);
        } else {
            clearPersistedFlag(target, KEY_GOD);
        }
        ConfigManager.debug("Player: god attivato per {} (persistito={})", name(target),
                PlayerConfig.godPersistOnReconnect());
        return true;
    }

    /**
     * Annulla qualsiasi danno in arrivo verso un giocatore in god mode (combattimento,
     * caduta, fuoco, esplosioni, veleno, vuoto, /kill, ecc.). Non tocca movimento,
     * utilizzo di oggetti o altri eventi.
     */
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        try {
            if (!ModuleManager.isActive(ModuleId.PLAYER)) {
                return;
            }
            if (!(event.getEntity() instanceof ServerPlayer player)) {
                return;
            }
            if (!GOD.contains(player.getUUID())) {
                return;
            }
            event.setCanceled(true);
            ConfigManager.debug("Player: god, danno annullato per {} (fonte: {})", name(player),
                    event.getSource().getMsgId());
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella protezione god", e);
        }
    }

    // ------------------------------------------------------------------
    // /hat
    // ------------------------------------------------------------------

    /**
     * Scambia l'oggetto nella mano principale con quello nello slot testa (nessuno
     * spazio extra richiesto: lo scambio è atomico, quindi niente perdite né duplicazioni).
     */
    public static HatResult swapHat(ServerPlayer player) {
        ItemStack mainHand = player.getMainHandItem();
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (mainHand.isEmpty() && head.isEmpty()) {
            return HatResult.EMPTY;
        }
        ItemStack newHat = mainHand.copy();
        ItemStack newMainHand = head.copy();
        player.setItemSlot(EquipmentSlot.HEAD, newHat);
        player.setItemInHand(InteractionHand.MAIN_HAND, newMainHand);
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
        HatResult result = newHat.isEmpty() ? HatResult.REMOVED : HatResult.WORN;
        ConfigManager.debug("Player: /hat per {} -> {} (testa: {}, mano: {})", name(player), result,
                stackName(newHat), stackName(newMainHand));
        return result;
    }

    // ------------------------------------------------------------------
    // /repair
    // ------------------------------------------------------------------

    /** Ripara l'oggetto nella mano principale (solo se ha durabilità ed è danneggiato). */
    public static RepairResult repairMainHand(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            return RepairResult.NO_ITEM;
        }
        if (!stack.isDamageableItem()) {
            return RepairResult.NOT_DAMAGEABLE;
        }
        if (!stack.isDamaged()) {
            return RepairResult.ALREADY_FULL;
        }
        int before = stack.getDamageValue();
        stack.setDamageValue(0);
        broadcastPlayerInventory(player);
        ConfigManager.debug("Player: riparato {} in mano a {} (danno {} -> 0)", stackName(stack), name(player), before);
        return RepairResult.REPAIRED;
    }

    /**
     * Ripara tutti gli oggetti danneggiabili e danneggiati dell'inventario (0..40: hotbar,
     * inventario principale, armatura, offhand). Gli oggetti senza durabilità non vengono
     * toccati. Restituisce il numero di oggetti riparati.
     */
    public static int repairAll(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int repaired = 0;
        // 0..35 oggetti, 36..39 armatura, 40 offhand (41 body armor e 42 sella non sono usati dai player).
        for (int i = 0; i <= Inventory.SLOT_OFFHAND; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || !stack.isDamageableItem() || !stack.isDamaged()) {
                continue;
            }
            stack.setDamageValue(0);
            repaired++;
        }
        if (repaired > 0) {
            broadcastPlayerInventory(player);
        }
        ConfigManager.debug("Player: /repair all per {}: {} oggetti riparati", name(player), repaired);
        return repaired;
    }

    private static void broadcastPlayerInventory(ServerPlayer player) {
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
    }

    // ------------------------------------------------------------------
    // /ping
    // ------------------------------------------------------------------

    /** Latenza del giocatore in millisecondi (0 se la connessione non è disponibile). */
    public static int ping(ServerPlayer player) {
        if (player.connection == null) {
            return 0;
        }
        return Math.max(0, player.connection.latency());
    }

    // ------------------------------------------------------------------
    // /playtime
    // ------------------------------------------------------------------

    /** Secondi di gioco totali salvati sul player. */
    public static long getPlaytimeSeconds(ServerPlayer player) {
        return InternalGroups.persistedData(player)
                .map(tag -> tag.getLongOr(KEY_PLAYTIME, 0L))
                .orElse(0L);
    }

    private static void addPlaytimeSecond(ServerPlayer player) {
        CompoundTag data = InternalGroups.persistedDataOrCreate(player);
        data.putLong(KEY_PLAYTIME, Math.max(0L, data.getLongOr(KEY_PLAYTIME, 0L) + 1L));
    }

    /**
     * Tempo di gioco persistente di un giocatore offline, letto dal suo file playerdata
     * (senza caricarlo nel mondo). Cerca prima il nome in {@code usercache.json}, poi
     * l'UUID offline. Restituisce vuoto se il giocatore non è mai stato visto dal server.
     */
    public static OptionalLong getOfflinePlaytime(MinecraftServer server, String rawName) {
        if (server == null || server.getPlayerList() == null || rawName == null) {
            return OptionalLong.empty();
        }
        String name = rawName.trim();
        if (name.isEmpty()) {
            return OptionalLong.empty();
        }
        try {
            NameAndId id = findOfflineId(server, name);
            if (id == null) {
                return OptionalLong.empty();
            }
            Optional<CompoundTag> root = server.getPlayerList().loadPlayerData(id);
            if (root.isEmpty()) {
                return OptionalLong.empty();
            }
            long seconds = root.get()
                    .getCompound(NEOFORGE_DATA_TAG)
                    .flatMap(tag -> tag.getCompound(Player.PERSISTED_NBT_TAG))
                    .map(tag -> tag.getLongOr(KEY_PLAYTIME, 0L))
                    .orElse(0L);
            return OptionalLong.of(Math.max(0L, seconds));
        } catch (RuntimeException e) {
            ConfigManager.debug("Player: lettura playtime offline di '{}' fallita: {}", name, e.toString());
            return OptionalLong.empty();
        }
    }

    private static NameAndId findOfflineId(MinecraftServer server, String name) {
        // 1) usercache.json (nome -> UUID registrato, es. server online-mode).
        Path cache = server.getServerDirectory().resolve("usercache.json");
        if (Files.isRegularFile(cache)) {
            try (Reader reader = Files.newBufferedReader(cache, StandardCharsets.UTF_8)) {
                JsonElement root = JsonParser.parseReader(reader);
                if (root != null && root.isJsonArray()) {
                    for (JsonElement element : root.getAsJsonArray()) {
                        if (element == null || !element.isJsonObject()) {
                            continue;
                        }
                        NameAndId id = NameAndId.fromJson(element.getAsJsonObject());
                        if (id != null && id.name().equalsIgnoreCase(name)) {
                            return id;
                        }
                    }
                }
            } catch (Exception e) {
                ConfigManager.debug("Player: lettura usercache.json fallita: {}", e.toString());
            }
        }
        // 2) UUID offline (server online-mode=false): valido solo se esiste il playerdata.
        try {
            return NameAndId.createOffline(name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Ciclo di vita: login, logout, tick, moduli e config
    // ------------------------------------------------------------------

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer player)) {
                return;
            }
            if (!ModuleManager.isActive(ModuleId.PLAYER)) {
                // Modulo spento: l'eventuale attributo di volo salvato non deve avere effetto
                // (i dati persistiti serverwelcome:fly restano intatti per la riattivazione).
                suppressModFlight(player);
                return;
            }
            // Con la persistenza spenta gli eventuali flag salvati non valgono più.
            if (!PlayerConfig.flyPersistOnReconnect()) {
                clearPersistedFlag(player, KEY_FLY);
            }
            if (!PlayerConfig.godPersistOnReconnect()) {
                clearPersistedFlag(player, KEY_GOD);
            }
            // Pulizia: il volo resta solo se comando attivo + persistenza attiva + flag salvato.
            boolean flyRestorable = PlayerConfig.isCommandEnabled(PlayerCommand.FLY)
                    && PlayerConfig.flyPersistOnReconnect()
                    && hasPersistedFlag(player, KEY_FLY);
            if (!flyRestorable) {
                suppressModFlight(player);
            }
            restorePersistedStates(player);
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel ripristino degli stati Player Management al login", e);
        }
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer player)) {
                return;
            }
            UUID id = player.getUUID();
            boolean wasFlying = FLYING.remove(id);
            GOD.remove(id);
            // PlayerLoggedOutEvent arriva prima del salvataggio del playerdata: azzero qui
            // l'attributo di volo quando la persistenza è spenta, così non sopravvive al logout.
            if (!PlayerConfig.flyPersistOnReconnect()) {
                if (wasFlying) {
                    disableFlyAbilities(player);
                }
                clearPersistedFlag(player, KEY_FLY);
            }
            if (!PlayerConfig.godPersistOnReconnect()) {
                clearPersistedFlag(player, KEY_GOD);
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nella pulizia degli stati Player Management al logout", e);
        }
    }

    /**
     * Ripristina volo e god persistiti per il player se il modulo e il comando sono
     * attivi, l'opzione {@code *PersistOnReconnect} è true e il flag salvato è presente.
     * Aggiunge lo stato in sessione solo se non era già attivo, così non interferisce con
     * un volo interrotto volontariamente (doppio salto) durante un reload di config.
     */
    private static void restorePersistedStates(ServerPlayer player) {
        if (!ModuleManager.isActive(ModuleId.PLAYER)) {
            return;
        }
        UUID id = player.getUUID();
        if (PlayerConfig.isCommandEnabled(PlayerCommand.FLY)
                && PlayerConfig.flyPersistOnReconnect()
                && hasPersistedFlag(player, KEY_FLY)) {
            if (FLYING.add(id)) {
                applyFlyAbilities(player, true);
                ConfigManager.debug("Player: volo ripristinato per {}", name(player));
            }
        }
        if (PlayerConfig.isCommandEnabled(PlayerCommand.GOD)
                && PlayerConfig.godPersistOnReconnect()
                && hasPersistedFlag(player, KEY_GOD)) {
            if (GOD.add(id)) {
                ConfigManager.debug("Player: god ripristinato per {}", name(player));
            }
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        try {
            if (!ServerWelcomeConfig.SPEC.isLoaded()) {
                return;
            }
            MinecraftServer server = event.getServer();
            if (server == null || server.getPlayerList() == null) {
                return;
            }
            List<ServerPlayer> players = server.getPlayerList().getPlayers();
            boolean moduleActive = ModuleManager.isActive(ModuleId.PLAYER);
            boolean flyActive = moduleActive && PlayerConfig.isCommandEnabled(PlayerCommand.FLY);
            boolean godActive = moduleActive && PlayerConfig.isCommandEnabled(PlayerCommand.GOD);

            // Sicurezza: se il modulo o il comando sono stati spenti (anche solo da file), pulisci gli stati temporanei.
            if (!flyActive && !FLYING.isEmpty()) {
                clearFlying(server);
            }
            if (!godActive && !GOD.isEmpty()) {
                GOD.clear();
            }
            if (!moduleActive) {
                playtimeTicks = 0L;
                if (!players.isEmpty()) {
                    PlayerMenus.closeAll(server);
                }
                return;
            }

            // Tempo di gioco: +1 secondo a ogni player online ogni 20 tick (salvato nel playerdata).
            if (++playtimeTicks >= 20L) {
                playtimeTicks = 0L;
                for (ServerPlayer player : players) {
                    addPlaytimeSecond(player);
                }
            }

            // Volo: riapplica mayfly/flying se perso (respawn, cambio dimensione, cambio gamemode).
            if (flyActive && !FLYING.isEmpty() && server.getTickCount() % 10 == 0) {
                for (ServerPlayer player : players) {
                    if (FLYING.contains(player.getUUID())) {
                        ensureFlyAbilities(player);
                    }
                }
            }
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel tick del modulo Player Management", e);
        }
    }

    /**
     * Effetti immediati di {@code /utils player enable|disable} (e di {@code /utils module
     * enable|disable player}): alla disattivazione toglie volo/god ai giocatori online e
     * chiude i menu del modulo, senza toccare i dati persistenti; alla riattivazione
     * ripristina gli stati persistiti.
     */
    public static void onModuleStateChanged(MinecraftServer server, boolean enabled) {
        if (server == null || server.getPlayerList() == null) {
            return;
        }
        if (!enabled) {
            clearFlying(server);
            GOD.clear();
            PlayerMenus.closeAll(server);
            ConfigManager.debug("Player Management disattivato: stati temporanei puliti, dati persistenti intatti");
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            restorePersistedStates(player);
        }
        ConfigManager.debug("Player Management riattivato: stati persistiti ripristinati");
    }

    /**
     * Da chiamare sul thread server dopo il ricaricamento di {@code serverwelcome-common.toml}
     * (watcher FML o {@code /utils reload}): riallinea gli stati temporanei ai flag
     * {@code [player]}, chiude i menu di comandi disattivati e reinvia l'albero comandi.
     */
    public static void onConfigReloadScheduled() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.isStopped()) {
            return;
        }
        if (server.isSameThread()) {
            onConfigReload(server);
            return;
        }
        try {
            server.execute(() -> onConfigReload(server));
        } catch (RuntimeException e) {
            ConfigManager.debug("Riallineamento Player Management ignorato: {}", e.toString());
        }
    }

    private static void onConfigReload(MinecraftServer server) {
        boolean moduleActive = ModuleManager.isActive(ModuleId.PLAYER);
        boolean flyActive = moduleActive && PlayerConfig.isCommandEnabled(PlayerCommand.FLY);
        boolean godActive = moduleActive && PlayerConfig.isCommandEnabled(PlayerCommand.GOD);
        if (!flyActive) {
            clearFlying(server);
        }
        if (!godActive) {
            GOD.clear();
        }
        if (!moduleActive) {
            PlayerMenus.closeAll(server);
        } else {
            PlayerMenus.closeDisabled(server);
            if (server.getPlayerList() != null) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    restorePersistedStates(player);
                }
            }
        }
        ConfigManager.debug("Player Management: config ricaricata (modulo={}, fly={}, god={})",
                moduleActive, flyActive, godActive);
        ModuleCommands.refreshCommandTrees(server);
    }

    private static void clearFlying(MinecraftServer server) {
        if (FLYING.isEmpty()) {
            return;
        }
        if (server != null && server.getPlayerList() != null) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (FLYING.contains(player.getUUID())) {
                    disableFlyAbilities(player);
                }
            }
        }
        FLYING.clear();
    }

    // ------------------------------------------------------------------
    // Persistenza e helper
    // ------------------------------------------------------------------

    public static boolean hasPersistedFlag(ServerPlayer player, String key) {
        return InternalGroups.persistedData(player)
                .map(tag -> tag.getBooleanOr(key, false))
                .orElse(false);
    }

    private static void setPersistedFlag(ServerPlayer player, String key) {
        InternalGroups.persistedDataOrCreate(player).putBoolean(key, true);
    }

    private static void clearPersistedFlag(ServerPlayer player, String key) {
        InternalGroups.persistedData(player).ifPresent(tag -> tag.remove(key));
    }

    private static String name(ServerPlayer player) {
        return player.getGameProfile().name();
    }

    private static String stackName(ItemStack stack) {
        return stack.isEmpty() ? "vuoto" : stack.getHoverName().getString() + " x" + stack.getCount();
    }

    private static String formatFloat(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
