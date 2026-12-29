package com.serverwelcome.config;

import com.serverwelcome.interaction.InteractionRules;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.resources.Identifier;

/**
 * Configurazione principale ({@code config/serverwelcome-common.toml}).
 *
 * <p>I gruppi interni (permessi) sono in {@code config/serverwelcome-groups.toml}
 * (vedi {@link GroupsConfig}): {@link TomlConfigSpec} non supporta gli array di
 * tabelle {@code [[perms.groups]]}. Gli stati on/off dei moduli sono in
 * {@code config/serverwelcome-modules.toml} (vedi {@link ModulesConfig} e
 * {@link com.serverwelcome.module.ModuleManager}).</p>
 */
public final class ServerWelcomeConfig {
    public static final String FILE_NAME = "serverwelcome-common.toml";
    /** Limite massimo (secondi) dell'intervallo playtime: 7 giorni. */
    public static final int ECONOMY_PLAYTIME_INTERVAL_MAX_SECONDS = 604800;

    // Nota: NON usare List.of con defineInList. In NeoForge 21.11.42 defineInList
    // valida con acceptableValues::contains e, quando la chiave manca nel file,
    // il valore è null: List.of(...).contains(null) lancia NullPointerException.
    public static final List<String> PREFIX_MODES =
            Collections.unmodifiableList(Arrays.asList("scoreboard", "events"));

    private static final String DEFAULT_PREFIX_FORMAT = "\u00A76[{rank}] \u00A7f";

    public static final TomlConfigSpec SPEC;

    // [welcome]
    public static final TomlConfigSpec.BooleanValue WELCOME_ENABLED;
    public static final TomlConfigSpec.ConfigValue<String> WELCOME_SERVER_NAME;
    public static final TomlConfigSpec.ConfigValue<String> WELCOME_TITLE;
    public static final TomlConfigSpec.ConfigValue<String> WELCOME_BODY;
    public static final TomlConfigSpec.ConfigValue<String> WELCOME_BUTTON;
    public static final TomlConfigSpec.ConfigValue<String> WELCOME_TITLE_ENGLISH;
    public static final TomlConfigSpec.ConfigValue<String> WELCOME_BODY_ENGLISH;
    public static final TomlConfigSpec.ConfigValue<String> WELCOME_BUTTON_ENGLISH;
    public static final TomlConfigSpec.IntValue WELCOME_DELAY_TICKS;
    public static final TomlConfigSpec.BooleanValue WELCOME_FIRST_JOIN_ONLY;
    public static final TomlConfigSpec.BooleanValue WELCOME_FALLBACK_TO_CHAT;

    // [prefix]
    public static final TomlConfigSpec.BooleanValue PREFIX_ENABLED;
    public static final TomlConfigSpec.ConfigValue<String> PREFIX_MODE;
    public static final TomlConfigSpec.ConfigValue<String> PREFIX_FORMAT;
    public static final TomlConfigSpec.BooleanValue PREFIX_APPLY_TO_TAB_LIST;
    public static final TomlConfigSpec.BooleanValue PREFIX_APPLY_TO_DISPLAY_NAME;
    public static final TomlConfigSpec.BooleanValue PREFIX_APPLY_TO_CHAT;
    public static final TomlConfigSpec.BooleanValue PREFIX_CUSTOM_OVERRIDES_ENABLED;
    public static final TomlConfigSpec.ConfigValue<String> PREFIX_ADDON_FORMAT;

    // [perms]
    public static final TomlConfigSpec.BooleanValue PERMS_ENABLED;
    public static final TomlConfigSpec.ConfigValue<String> PERMS_DEFAULT_GROUP;
    public static final TomlConfigSpec.BooleanValue PERMS_FIRST_JOIN_ONLY;

    // [interaction]
    public static final TomlConfigSpec.BooleanValue INTERACTION_ENABLED;
    public static final TomlConfigSpec.BooleanValue INTERACTION_SURVIVAL_ONLY;
    public static final TomlConfigSpec.BooleanValue INTERACTION_BLOCK_ADVENTURE;
    public static final TomlConfigSpec.ConfigValue<List<? extends String>> INTERACTION_BLOCKED_BLOCKS;
    public static final TomlConfigSpec.ConfigValue<List<? extends String>> INTERACTION_BLOCKED_ENTITIES;
    public static final TomlConfigSpec.BooleanValue INTERACTION_PREVENT_BREAKING_BLOCKED_BLOCKS;
    public static final TomlConfigSpec.BooleanValue INTERACTION_PREVENT_ATTACKING_BLOCKED_ENTITIES;
    public static final TomlConfigSpec.ConfigValue<String> INTERACTION_MESSAGE;
    public static final TomlConfigSpec.ConfigValue<String> INTERACTION_MESSAGE_ENGLISH;
    public static final TomlConfigSpec.BooleanValue INTERACTION_ACTION_BAR;

    // [economy]
    public static final TomlConfigSpec.BooleanValue ECONOMY_ENABLED;
    public static final TomlConfigSpec.ConfigValue<String> ECONOMY_CURRENCY_SYMBOL;
    public static final TomlConfigSpec.DoubleValue ECONOMY_STARTING_BALANCE;
    public static final TomlConfigSpec.IntValue ECONOMY_PLAYTIME_INTERVAL_SECONDS;
    public static final TomlConfigSpec.DoubleValue ECONOMY_PLAYTIME_REWARD;
    public static final TomlConfigSpec.DoubleValue ECONOMY_MOB_KILL_REWARD;
    public static final TomlConfigSpec.DoubleValue ECONOMY_PLAYER_KILL_REWARD;
    public static final TomlConfigSpec.BooleanValue ECONOMY_NOTIFY_EARNINGS;

    // [teleportation]
    public static final TomlConfigSpec.BooleanValue TELEPORTATION_ENABLED;

    // [teleportation.homes]
    public static final TomlConfigSpec.BooleanValue HOMES_ENABLED;
    public static final TomlConfigSpec.BooleanValue HOMES_DEFAULT_AVAILABLE;
    public static final TomlConfigSpec.IntValue HOMES_INITIAL_HOMES;
    public static final TomlConfigSpec.IntValue HOMES_MAX_HOMES;
    public static final TomlConfigSpec.DoubleValue HOMES_UNLOCK_COST;
    public static final TomlConfigSpec.DoubleValue HOMES_SLOT_UPGRADE_COST;
    public static final TomlConfigSpec.DoubleValue HOMES_SLOT_UPGRADE_COST_STEP;
    public static final TomlConfigSpec.IntValue HOMES_TELEPORT_DELAY_SECONDS;
    public static final TomlConfigSpec.IntValue HOMES_TELEPORT_COOLDOWN_SECONDS;
    public static final TomlConfigSpec.BooleanValue HOMES_CANCEL_ON_MOVE;
    public static final TomlConfigSpec.BooleanValue HOMES_CANCEL_ON_DAMAGE;
    public static final TomlConfigSpec.BooleanValue HOMES_CANCEL_ON_LOGOUT;
    public static final TomlConfigSpec.BooleanValue HOMES_CROSS_DIMENSION;

    // [teleportation.warps]
    public static final TomlConfigSpec.BooleanValue WARPS_ENABLED;
    public static final TomlConfigSpec.BooleanValue WARPS_DEFAULT_AVAILABLE;
    public static final TomlConfigSpec.IntValue WARPS_TELEPORT_DELAY_SECONDS;
    public static final TomlConfigSpec.IntValue WARPS_TELEPORT_COOLDOWN_SECONDS;
    public static final TomlConfigSpec.BooleanValue WARPS_CANCEL_ON_MOVE;
    public static final TomlConfigSpec.BooleanValue WARPS_CANCEL_ON_DAMAGE;
    public static final TomlConfigSpec.BooleanValue WARPS_CANCEL_ON_LOGOUT;

    // [teleportation.tpa]
    public static final TomlConfigSpec.BooleanValue TPA_ENABLED;
    public static final TomlConfigSpec.BooleanValue TPA_DEFAULT_AVAILABLE;
    public static final TomlConfigSpec.DoubleValue TPA_UNLOCK_COST;
    public static final TomlConfigSpec.IntValue TPA_BASE_COOLDOWN_SECONDS;
    public static final TomlConfigSpec.DoubleValue TPA_COOLDOWN_UPGRADE_COST;
    public static final TomlConfigSpec.DoubleValue TPA_COOLDOWN_UPGRADE_COST_STEP;
    public static final TomlConfigSpec.IntValue TPA_COOLDOWN_UPGRADE_STEP_SECONDS;
    public static final TomlConfigSpec.IntValue TPA_MAX_COOLDOWN_UPGRADES;
    public static final TomlConfigSpec.IntValue TPA_MIN_COOLDOWN_SECONDS;
    public static final TomlConfigSpec.IntValue TPA_TELEPORT_DELAY_SECONDS;
    public static final TomlConfigSpec.IntValue TPA_REQUEST_EXPIRE_SECONDS;
    public static final TomlConfigSpec.BooleanValue TPA_CANCEL_ON_MOVE;
    public static final TomlConfigSpec.BooleanValue TPA_CANCEL_ON_DAMAGE;
    public static final TomlConfigSpec.BooleanValue TPA_CANCEL_ON_LOGOUT;

    // [player] (modulo Player Management)
    public static final TomlConfigSpec.BooleanValue PLAYER_ENABLED;
    public static final TomlConfigSpec.BooleanValue PLAYER_FEED;
    public static final TomlConfigSpec.BooleanValue PLAYER_HEAL;
    public static final TomlConfigSpec.BooleanValue PLAYER_FLY;
    public static final TomlConfigSpec.BooleanValue PLAYER_GOD;
    public static final TomlConfigSpec.BooleanValue PLAYER_ENDERCHEST;
    public static final TomlConfigSpec.BooleanValue PLAYER_WORKBENCH;
    public static final TomlConfigSpec.BooleanValue PLAYER_HAT;
    public static final TomlConfigSpec.BooleanValue PLAYER_PING;
    public static final TomlConfigSpec.BooleanValue PLAYER_PLAYTIME;
    public static final TomlConfigSpec.BooleanValue PLAYER_INVSEE;
    public static final TomlConfigSpec.BooleanValue PLAYER_TRASH;
    public static final TomlConfigSpec.BooleanValue PLAYER_REPAIR;
    public static final TomlConfigSpec.BooleanValue PLAYER_INVSEE_EDITABLE;
    public static final TomlConfigSpec.BooleanValue PLAYER_REPAIR_ALL_ENABLED;
    public static final TomlConfigSpec.BooleanValue PLAYER_FLY_PERSIST_ON_RECONNECT;
    public static final TomlConfigSpec.BooleanValue PLAYER_GOD_PERSIST_ON_RECONNECT;
    public static final TomlConfigSpec.BooleanValue PLAYER_HEAL_EXTINGUISH_FIRE;
    public static final TomlConfigSpec.ConfigValue<List<? extends String>> PLAYER_HEAL_EFFECTS;

    // [broadcast] (modulo Messaggi automatici)
    public static final TomlConfigSpec.BooleanValue BROADCAST_ENABLED;

    // [sounds]
    public static final TomlConfigSpec.BooleanValue SOUNDS_ENABLED;
    public static final TomlConfigSpec.DoubleValue SOUNDS_VOLUME;

    // [integration]
    public static final TomlConfigSpec.BooleanValue INTEGRATION_DEBUG;

    static {
        TomlConfigSpec.Builder builder = new TomlConfigSpec.Builder();

        builder.comment(
                "Configurazione principale di ServerWelcome (mod server-side per ArcLight 1.21.11).",
                "I gruppi interni (permessi) sono in serverwelcome-groups.toml.");

        // ------------------------------------------------------------------
        // [welcome]
        // ------------------------------------------------------------------
        builder.comment("Messaggio di benvenuto mostrato con il dialog vanilla di Minecraft 1.21.11.").push("welcome");
        WELCOME_ENABLED = builder
                .comment("Attiva il dialog di benvenuto al join.")
                .define("enabled", true);
        WELCOME_SERVER_NAME = builder
                .comment("Valore del placeholder {server} nei testi del dialog.")
                .define("serverName", "Server ArcLight");
        WELCOME_TITLE = builder
                .comment("Titolo del dialog. Placeholder: {player}, {server}.")
                .define("title", "Benvenuto su {server}!");
        WELCOME_BODY = builder
                .comment("Corpo del dialog. Placeholder: {player}, {server}.")
                .define("body", "Ciao {player}, buona avventura!");
        WELCOME_BUTTON = builder
                .comment("Testo del pulsante di chiusura del dialog.")
                .define("button", "Continua");
        WELCOME_TITLE_ENGLISH = builder
                .comment("Titolo in inglese: usato se la lingua del client del player è inglese (en, en_us, ...).",
                        "Vuoto = usa 'title'. Placeholder: {player}, {server}.")
                .define("titleEnglish", "Welcome to {server}!");
        WELCOME_BODY_ENGLISH = builder
                .comment("Corpo in inglese (vuoto = usa 'body'). Placeholder: {player}, {server}.")
                .define("bodyEnglish", "Hi {player}, have a great adventure!");
        WELCOME_BUTTON_ENGLISH = builder
                .comment("Pulsante in inglese (vuoto = usa 'button').")
                .define("buttonEnglish", "Continue");
        WELCOME_DELAY_TICKS = builder
                .comment("Tick di attesa dopo il join prima della sequenza gruppo -> prefisso -> dialog.",
                        "0 = prossimo tick utile; 20 = 1 secondo.")
                .defineInRange("delayTicks", 20, 0, 72000);
        WELCOME_FIRST_JOIN_ONLY = builder
                .comment("true = dialog solo al primo ingresso (flag serverwelcome:welcomed assente).",
                        "false = dialog a ogni join.")
                .define("firstJoinOnly", true);
        WELCOME_FALLBACK_TO_CHAT = builder
                .comment("Se l'apertura del dialog fallisce, invia gli stessi testi in chat.")
                .define("fallbackToChat", true);
        builder.pop();

        // ------------------------------------------------------------------
        // [prefix]
        // ------------------------------------------------------------------
        builder.comment("Prefisso davanti al nome del player.").push("prefix");
        PREFIX_ENABLED = builder
                .comment("Attiva il prefisso.")
                .define("enabled", true);
        PREFIX_MODE = builder
                .comment("scoreboard = team prefix vanilla (tab list + nametag + chat vanilla).",
                        "events = eventi NeoForge granulari (tab list e nome in chat/messaggi; il nametag resta scoperto).")
                .defineInList("mode", "scoreboard", PREFIX_MODES);
        PREFIX_FORMAT = builder
                .comment("Formato con {rank} (displayName del gruppo) e {player}. Colori con il codice legacy sezione (§).")
                .define("format", DEFAULT_PREFIX_FORMAT);
        PREFIX_APPLY_TO_TAB_LIST = builder
                .comment("Solo mode = \"events\": prefisso in tab list (PlayerEvent.TabListNameFormat).")
                .define("applyToTabList", true);
        PREFIX_APPLY_TO_DISPLAY_NAME = builder
                .comment("Solo mode = \"events\": prefisso nel display name lato server (PlayerEvent.NameFormat):",
                        "nome mittente in chat, join, morti, comandi. NON copre il nametag sopra la testa.")
                .define("applyToDisplayName", true);
        PREFIX_APPLY_TO_CHAT = builder
                .comment("Solo mode = \"events\": ServerChatEvent decora il corpo del messaggio, non il nome.",
                        "Non attivare insieme a applyToDisplayName: il prefisso comparirebbe due volte in chat.")
                .define("applyToChat", false);
        PREFIX_CUSTOM_OVERRIDES_ENABLED = builder
                .comment("Abilita gli override per player tramite /utils prefix set|clear.")
                .define("customOverridesEnabled", true);
        PREFIX_ADDON_FORMAT = builder
                .comment("Formato delle etichette dei gruppi aggiuntivi (secondari) del player, accodate dopo il prefisso principale.",
                        "Placeholder: {addon} = displayName del gruppo secondario, {player}. Vuoto = nessuna etichetta aggiuntiva.",
                        "Colori legacy con codice sezione o &. Esempio: \"§b[{addon}] §f\".")
                .define("addonFormat", "\u00A7b[{addon}] \u00A7f");
        builder.pop();

        // ------------------------------------------------------------------
        // [perms]
        // ------------------------------------------------------------------
        builder.comment("Gruppo interno assegnato ai nuovi player (nessuna dipendenza da LuckPerms).",
                "I gruppi sono definiti in serverwelcome-groups.toml ([[perms.groups]]).").push("perms");
        PERMS_ENABLED = builder
                .comment("Attiva l'assegnazione del gruppo interno al join.")
                .define("enabled", true);
        PERMS_DEFAULT_GROUP = builder
                .comment("Gruppo assegnato ai nuovi player; deve esistere in serverwelcome-groups.toml.")
                .define("defaultGroup", "member");
        PERMS_FIRST_JOIN_ONLY = builder
                .comment("true = assegna il default solo se serverwelcome:initialized non è true (vero primo ingresso).",
                        "false = assegna il default a ogni join in cui manca serverwelcome:group.")
                .define("firstJoinOnly", true);
        builder.pop();

        // ------------------------------------------------------------------
        // [interaction]
        // ------------------------------------------------------------------
        builder.comment("Restrizioni di interazione in survival (blocchi ed entità).").push("interaction");
        INTERACTION_ENABLED = builder
                .comment("Attiva il blocco delle interazioni.")
                .define("enabled", true);
        INTERACTION_SURVIVAL_ONLY = builder
                .comment("true = blocca solo i player in survival (creative/spectator esclusi).")
                .define("survivalOnly", true);
        INTERACTION_BLOCK_ADVENTURE = builder
                .comment("Se true, include anche la modalità adventure tra quelle bloccate.")
                .define("blockAdventure", false);
        INTERACTION_BLOCKED_BLOCKS = builder
                .comment("Blocchi bloccati: ID (minecraft:barrel), tag (#minecraft:beds) o wildcard (*_bed).",
                        "In 1.21.11 non esiste minecraft:bed: i letti sono 16 ID distinti coperti da #minecraft:beds.")
                .defineListAllowEmpty("blockedBlocks",
                        List.of("minecraft:barrel", "#minecraft:beds"),
                        () -> "minecraft:barrel",
                        ServerWelcomeConfig::isNonBlankString);
        INTERACTION_BLOCKED_ENTITIES = builder
                .comment("Entità bloccate (es. item frame e glow item frame).")
                .defineListAllowEmpty("blockedEntities",
                        List.of("minecraft:item_frame", "minecraft:glow_item_frame"),
                        () -> "minecraft:item_frame",
                        ServerWelcomeConfig::isNonBlankString);
        INTERACTION_PREVENT_BREAKING_BLOCKED_BLOCKS = builder
                .comment("Opzionale: impedisce anche di rompere i blocchi bloccati (BlockEvent.BreakEvent).")
                .define("preventBreakingBlockedBlocks", false);
        INTERACTION_PREVENT_ATTACKING_BLOCKED_ENTITIES = builder
                .comment("Opzionale: impedisce anche di colpire/rompere le entità bloccate (AttackEntityEvent).")
                .define("preventAttackingBlockedEntities", false);
        INTERACTION_MESSAGE = builder
                .comment("Messaggio mostrato quando l'interazione viene negata (colori § o &).")
                .define("message", "Non puoi interagire con questo.");
        INTERACTION_MESSAGE_ENGLISH = builder
                .comment("Messaggio in inglese: usato se la lingua del client del player è inglese (en, en_us, ...).",
                        "Vuoto = usa 'message'.")
                .define("messageEnglish", "You can't interact with this.");
        INTERACTION_ACTION_BAR = builder
                .comment("true = messaggio in action bar; false = in chat.")
                .define("actionBar", true);
        builder.pop();

        // ------------------------------------------------------------------
        // [economy]
        // ------------------------------------------------------------------
        builder.comment("Economia: saldo per player, guadagni giocando e con le kill (simile a EssentialsX).",
                "Il saldo e' salvato nel playerdata (PlayerPersisted); /balance mostra il proprio saldo.").push("economy");
        ECONOMY_ENABLED = builder
                .comment("Attiva il sistema di soldi (guadagni automatici e saldo iniziale).",
                        "Con false non si guadagna nulla; il saldo salvato resta visibile con /balance.")
                .define("enabled", true);
        ECONOMY_CURRENCY_SYMBOL = builder
                .comment("Simbolo mostrato prima degli importi (es. \"$\").")
                .define("currencySymbol", "$");
        ECONOMY_STARTING_BALANCE = builder
                .comment("Saldo iniziale assegnato al primo join (0 = nessun saldo iniziale).")
                .defineInRange("startingBalance", 0.0, 0.0, 1000000000.0);
        ECONOMY_PLAYTIME_INTERVAL_SECONDS = builder
                .comment("Ogni quanti secondi accreditare la ricompensa per il tempo giocato (0 = disattivata; max 604800 = 7 giorni).")
                .defineInRange("playtimeRewardIntervalSeconds", 300, 0, ECONOMY_PLAYTIME_INTERVAL_MAX_SECONDS);
        ECONOMY_PLAYTIME_REWARD = builder
                .comment("Quanto accreditare a ogni player online per ogni intervallo di gioco.")
                .defineInRange("playtimeRewardAmount", 10.0, 0.0, 1000000000.0);
        ECONOMY_MOB_KILL_REWARD = builder
                .comment("Ricompensa per ogni mob ucciso da un player (qualsiasi mob: vanilla e moddati).")
                .defineInRange("mobKillReward", 2.0, 0.0, 1000000000.0);
        ECONOMY_PLAYER_KILL_REWARD = builder
                .comment("Ricompensa per ogni player ucciso da un altro player.")
                .defineInRange("playerKillReward", 25.0, 0.0, 1000000000.0);
        ECONOMY_NOTIFY_EARNINGS = builder
                .comment("Invia al player un messaggio privato (solo a lui, nella sua lingua) quando guadagna:",
                        "tempo giocato, kill di mob/player e accrediti degli admin (economy give).")
                .define("notifyEarnings", true);
        builder.pop();

        // ------------------------------------------------------------------
        // [teleportation] (modulo Teleportazione: Homes, Warps, TPA)
        // ------------------------------------------------------------------
        builder.comment("Teleportazione: modulo principale con i sottomoduli homes, warps e tpa.",
                "Gli stati on/off dei moduli sono in serverwelcome-modules.toml; questi flag sono l'interruttore di config.",
                "I costi usano l'economia esistente (/balance): se il modulo economy e' disattivato, gli acquisti a pagamento sono bloccati.").push("teleportation");
        TELEPORTATION_ENABLED = builder
                .comment("Attiva il modulo Teleportazione (interruttore principale; i sottomoduli hanno il proprio enabled).")
                .define("enabled", true);

        builder.comment("Case del player: /sethome, /home, /delhome, /homes.").push("homes");
        HOMES_ENABLED = builder
                .comment("Attiva il sottomodulo Homes.")
                .define("enabled", true);
        HOMES_DEFAULT_AVAILABLE = builder
                .comment("true = tutti i player hanno accesso alle case; false = serve l'acquisto dello sblocco nel negozio (/shop).")
                .define("defaultAvailable", true);
        HOMES_INITIAL_HOMES = builder
                .comment("Numero di case disponibili all'inizio per i player con accesso (0 = nessuna).")
                .defineInRange("initialHomes", 1, 0, 100);
        HOMES_MAX_HOMES = builder
                .comment("Numero massimo di case ottenibili (iniziali + slot acquistati nel negozio).")
                .defineInRange("maxHomes", 5, 0, 100);
        HOMES_UNLOCK_COST = builder
                .comment("Costo per sbloccare il sistema Case (usato se defaultAvailable=false).")
                .defineInRange("unlockCost", 100.0, 0.0, 1000000000.0);
        HOMES_SLOT_UPGRADE_COST = builder
                .comment("Costo del primo slot casa aggiuntivo acquistabile nel negozio.")
                .defineInRange("slotUpgradeCost", 50.0, 0.0, 1000000000.0);
        HOMES_SLOT_UPGRADE_COST_STEP = builder
                .comment("Incremento del costo per ogni slot casa gia' acquistato (0 = costo fisso).")
                .defineInRange("slotUpgradeCostStep", 25.0, 0.0, 1000000000.0);
        HOMES_TELEPORT_DELAY_SECONDS = builder
                .comment("Attesa in secondi prima del teletrasporto a una casa (0 = immediato).")
                .defineInRange("teleportDelaySeconds", 3, 0, 300);
        HOMES_TELEPORT_COOLDOWN_SECONDS = builder
                .comment("Cooldown in secondi dopo un teletrasporto a una casa (0 = nessuno).")
                .defineInRange("teleportCooldownSeconds", 5, 0, 86400);
        HOMES_CANCEL_ON_MOVE = builder
                .comment("true = annulla il teletrasporto se il player si muove durante l'attesa.")
                .define("cancelOnMove", true);
        HOMES_CANCEL_ON_DAMAGE = builder
                .comment("true = annulla il teletrasporto se il player subisce danno durante l'attesa.")
                .define("cancelOnDamage", true);
        HOMES_CANCEL_ON_LOGOUT = builder
                .comment("true = annulla il teletrasporto se il player si disconnette durante l'attesa.")
                .define("cancelOnLogout", true);
        HOMES_CROSS_DIMENSION = builder
                .comment("true = /home funziona anche verso case in altre dimensioni; false = solo stessa dimensione.")
                .define("crossDimension", true);
        builder.pop();

        builder.comment("Warp globali: /warp, /warps, /setwarp, /delwarp.").push("warps");
        WARPS_ENABLED = builder
                .comment("Attiva il sottomodulo Warps.")
                .define("enabled", true);
        WARPS_DEFAULT_AVAILABLE = builder
                .comment("true = tutti i player possono usare i warp; false = serve il permesso serverwelcome.warps.use (o admin).")
                .define("defaultAvailable", true);
        WARPS_TELEPORT_DELAY_SECONDS = builder
                .comment("Attesa in secondi prima del teletrasporto a un warp (0 = immediato).")
                .defineInRange("teleportDelaySeconds", 3, 0, 300);
        WARPS_TELEPORT_COOLDOWN_SECONDS = builder
                .comment("Cooldown in secondi dopo un teletrasporto a un warp (0 = nessuno).")
                .defineInRange("teleportCooldownSeconds", 5, 0, 86400);
        WARPS_CANCEL_ON_MOVE = builder
                .comment("true = annulla il teletrasporto se il player si muove durante l'attesa.")
                .define("cancelOnMove", true);
        WARPS_CANCEL_ON_DAMAGE = builder
                .comment("true = annulla il teletrasporto se il player subisce danno durante l'attesa.")
                .define("cancelOnDamage", true);
        WARPS_CANCEL_ON_LOGOUT = builder
                .comment("true = annulla il teletrasporto se il player si disconnette durante l'attesa.")
                .define("cancelOnLogout", true);
        builder.pop();

        builder.comment("Richieste di teletrasporto tra player: /tpa, /tpaccept, /tpdeny, /tpcancel.").push("tpa");
        TPA_ENABLED = builder
                .comment("Attiva il sottomodulo TPA.")
                .define("enabled", true);
        TPA_DEFAULT_AVAILABLE = builder
                .comment("true = tutti hanno accesso al TPA; false = serve l'acquisto dello sblocco nel negozio (/shop).")
                .define("defaultAvailable", true);
        TPA_UNLOCK_COST = builder
                .comment("Costo per sbloccare il TPA (usato se defaultAvailable=false).")
                .defineInRange("unlockCost", 100.0, 0.0, 1000000000.0);
        TPA_BASE_COOLDOWN_SECONDS = builder
                .comment("Cooldown base in secondi dopo un teletrasporto TPA riuscito.")
                .defineInRange("baseCooldownSeconds", 30, 0, 86400);
        TPA_COOLDOWN_UPGRADE_COST = builder
                .comment("Costo del primo potenziamento del cooldown TPA nel negozio.")
                .defineInRange("cooldownUpgradeCost", 75.0, 0.0, 1000000000.0);
        TPA_COOLDOWN_UPGRADE_COST_STEP = builder
                .comment("Incremento del costo per ogni potenziamento gia' acquistato (0 = costo fisso).")
                .defineInRange("cooldownUpgradeCostStep", 50.0, 0.0, 1000000000.0);
        TPA_COOLDOWN_UPGRADE_STEP_SECONDS = builder
                .comment("Quanti secondi di cooldown toglie ogni potenziamento (0 = potenziamenti disattivati).")
                .defineInRange("cooldownUpgradeStepSeconds", 10, 0, 3600);
        TPA_MAX_COOLDOWN_UPGRADES = builder
                .comment("Numero massimo di potenziamenti del cooldown acquistabili.")
                .defineInRange("maxCooldownUpgrades", 3, 0, 100);
        TPA_MIN_COOLDOWN_SECONDS = builder
                .comment("Cooldown minimo raggiungibile con i potenziamenti.")
                .defineInRange("minCooldownSeconds", 5, 0, 86400);
        TPA_TELEPORT_DELAY_SECONDS = builder
                .comment("Attesa in secondi, dopo l'accettazione, prima del teletrasporto del richiedente.")
                .defineInRange("teleportDelaySeconds", 3, 0, 300);
        TPA_REQUEST_EXPIRE_SECONDS = builder
                .comment("Dopo quanti secondi scade una richiesta TPA non accettata.")
                .defineInRange("requestExpireSeconds", 60, 5, 3600);
        TPA_CANCEL_ON_MOVE = builder
                .comment("true = annulla il teletrasporto se il richiedente si muove durante l'attesa.")
                .define("cancelOnMove", true);
        TPA_CANCEL_ON_DAMAGE = builder
                .comment("true = annulla il teletrasporto se il richiedente subisce danno durante l'attesa.")
                .define("cancelOnDamage", true);
        TPA_CANCEL_ON_LOGOUT = builder
                .comment("true = annulla il teletrasporto se il richiedente si disconnette durante l'attesa.")
                .define("cancelOnLogout", true);
        builder.pop();

        builder.pop();

        // ------------------------------------------------------------------
        // [player] (modulo Player Management)
        // ------------------------------------------------------------------
        builder.comment("Player Management: comandi giocatore e amministrativi",
                "(/feed, /heal, /fly, /god, /enderchest, /workbench, /hat, /ping, /playtime, /invsee, /trash, /repair).",
                "Gli stati on/off del modulo sono in serverwelcome-modules.toml (/utils player enable|disable).",
                "Ogni comando ha il proprio flag: false lo disattiva (sparisce anche dai suggerimenti) senza toccare gli altri.",
                "I file vengono ricaricati a caldo; /utils reload riapplica anche l'albero comandi.").push("player");
        PLAYER_ENABLED = builder
                .comment("Attiva il modulo Player Management (interruttore di config; lo stato del modulo e' in serverwelcome-modules.toml).")
                .define("enabled", true);
        PLAYER_FEED = builder
                .comment("Abilita /feed [player] (fame al massimo e saturazione piena).")
                .define("feed", true);
        PLAYER_HEAL = builder
                .comment("Abilita /heal [player] (salute al massimo, effetti negativi configurati, spegne il fuoco; non tocca fame/saturazione).")
                .define("heal", true);
        PLAYER_FLY = builder
                .comment("Abilita /fly [player] (volo in Sopravvivenza/Avventura; non cambia la modalita' di gioco).")
                .define("fly", true);
        PLAYER_GOD = builder
                .comment("Abilita /god [player] (invulnerabilita' ai danni).")
                .define("god", true);
        PLAYER_ENDERCHEST = builder
                .comment("Abilita /enderchest [player] (il proprio ender chest; quello di un altro giocatore in sola lettura).")
                .define("enderchest", true);
        PLAYER_WORKBENCH = builder
                .comment("Abilita /workbench (crafting table virtuale).")
                .define("workbench", true);
        PLAYER_HAT = builder
                .comment("Abilita /hat (scambia l'oggetto in mano principale con lo slot testa).")
                .define("hat", true);
        PLAYER_PING = builder
                .comment("Abilita /ping [player] (latenza in millisecondi; solo giocatori online).")
                .define("ping", true);
        PLAYER_PLAYTIME = builder
                .comment("Abilita /playtime [player] (tempo di gioco totale persistente, giorni/ore/minuti).")
                .define("playtime", true);
        PLAYER_INVSEE = builder
                .comment("Abilita /invsee <player> (inventario di un giocatore, armatura e offhand inclusi).")
                .define("invsee", true);
        PLAYER_TRASH = builder
                .comment("Abilita /trash (contenitore temporaneo: gli oggetti vengono eliminati alla chiusura).")
                .define("trash", true);
        PLAYER_REPAIR = builder
                .comment("Abilita /repair [all] (ripara l'oggetto in mano o, con repair.all, tutto l'inventario).")
                .define("repair", true);
        PLAYER_INVSEE_EDITABLE = builder
                .comment("false = /invsee apre una copia in sola lettura; true = inventario live modificabile (solo per giocatori diversi da se stessi).")
                .define("invseeEditable", false);
        PLAYER_REPAIR_ALL_ENABLED = builder
                .comment("Abilita /repair all (oltre al permesso serverutils.repair.all).")
                .define("repairAllEnabled", true);
        PLAYER_FLY_PERSIST_ON_RECONNECT = builder
                .comment("true = lo stato di /fly viene salvato e ripristinato alla riconnessione; false = si azzera al logout.")
                .define("flyPersistOnReconnect", true);
        PLAYER_GOD_PERSIST_ON_RECONNECT = builder
                .comment("true = lo stato di /god viene salvato e ripristinato alla riconnessione; false = si azzera al logout.")
                .define("godPersistOnReconnect", true);
        PLAYER_HEAL_EXTINGUISH_FIRE = builder
                .comment("true = /heal spegne anche il fuoco addosso al giocatore.")
                .define("healExtinguishFire", true);
        PLAYER_HEAL_EFFECTS = builder
                .comment("Effetti negativi rimossi da /heal (ID registro, es. minecraft:poison). Lista vuota = nessun effetto rimosso.")
                .defineListAllowEmpty("healEffects",
                        List.of("minecraft:slowness", "minecraft:mining_fatigue", "minecraft:nausea",
                                "minecraft:blindness", "minecraft:hunger", "minecraft:weakness", "minecraft:poison",
                                "minecraft:wither", "minecraft:unluck", "minecraft:levitation", "minecraft:bad_omen",
                                "minecraft:trial_omen", "minecraft:darkness", "minecraft:wind_charged",
                                "minecraft:weaving", "minecraft:oozing", "minecraft:infested"),
                        () -> "minecraft:poison",
                        ServerWelcomeConfig::isNonBlankString);
        builder.pop();

        // ------------------------------------------------------------------
        // [broadcast] (modulo Messaggi automatici)
        // ------------------------------------------------------------------
        builder.comment("Messaggi automatici (broadcast periodici)",
                "I messaggi, l'intervallo e i mondi sono in serverwelcome-broadcasts.toml (/utils broadcast ...).",
                "Interruttore di config del modulo; lo stato del modulo e' in serverwelcome-modules.toml (/utils module enable|disable broadcast).").push("broadcast");
        BROADCAST_ENABLED = builder
                .comment("Attiva il modulo Messaggi automatici (invia i messaggi di serverwelcome-broadcasts.toml ogni intervallo).")
                .define("enabled", true);
        builder.pop();

        // ------------------------------------------------------------------
        // [sounds]
        // ------------------------------------------------------------------
        builder.comment("Suoni vanilla di Minecraft per feedback (teletrasporti, negozio, case, warp, TPA, errori).").push("sounds");
        SOUNDS_ENABLED = builder
                .comment("Attiva i suoni della mod (solo suoni vanilla, nessun asset lato client).")
                .define("enabled", true);
        SOUNDS_VOLUME = builder
                .comment("Moltiplicatore del volume dei suoni (0 = muto, 1 = default, max 2).")
                .defineInRange("volume", 1.0, 0.0, 2.0);
        builder.pop();

        // ------------------------------------------------------------------
        // [integration]
        // ------------------------------------------------------------------
        builder.comment("Opzioni diagnostiche.").push("integration");
        INTEGRATION_DEBUG = builder
                .comment("Log dettagliato delle decisioni (join, prefisso, interazioni, reload).")
                .define("debug", false);
        builder.pop();

        SPEC = builder.build(FILE_NAME);
    }

    private ServerWelcomeConfig() {}

    private static boolean isNonBlankString(Object value) {
        return value instanceof String s && !s.isBlank();
    }

    /**
     * Controlli di coerenza tra config principale e gruppi.
     *
     * <p>Da chiamare solo quando {@link #SPEC} è caricata ({@code SPEC.isLoaded()}).</p>
     *
     * @return elenco di avvisi da loggare (vuoto se tutto coerente)
     */
    public static List<String> validate(GroupsConfig groups) {
        List<String> warnings = new ArrayList<>();

        String defaultGroup = PERMS_DEFAULT_GROUP.get();
        if (PERMS_ENABLED.get()) {
            var defaultEntry = groups.find(defaultGroup);
            if (defaultEntry.isEmpty()) {
                warnings.add("perms.defaultGroup='" + defaultGroup + "' non esiste in " + GroupsConfig.FILE_NAME
                        + " (gruppi definiti: " + (groups.ids().isEmpty() ? "nessuno" : String.join(", ", groups.ids())) + ")");
            } else if (!defaultEntry.get().isPrimary()) {
                warnings.add("perms.defaultGroup='" + defaultGroup + "' è un gruppo secondario (type=secondary) in "
                        + GroupsConfig.FILE_NAME + ": deve essere un gruppo principale (type=primary)");
            }
        }

        if (PREFIX_ENABLED.get()) {
            if (PREFIX_FORMAT.get().isBlank()) {
                warnings.add("prefix.format è vuoto: nessun prefisso verrà mostrato");
            }
            if ("events".equals(PREFIX_MODE.get()) && PREFIX_APPLY_TO_DISPLAY_NAME.get() && PREFIX_APPLY_TO_CHAT.get()) {
                warnings.add("prefix.applyToDisplayName e prefix.applyToChat sono entrambi true con mode='events':"
                        + " il prefisso comparirà due volte nella chat");
            }
        }

        if (INTERACTION_ENABLED.get()) {
            for (String raw : INTERACTION_BLOCKED_BLOCKS.get()) {
                if (InteractionRules.normalizeBlockPattern(raw).isEmpty()) {
                    warnings.add("interaction.blockedBlocks: voce non valida ignorata: '" + raw + "'");
                }
            }
            for (String raw : INTERACTION_BLOCKED_ENTITIES.get()) {
                if (InteractionRules.normalizeEntityPattern(raw).isEmpty()) {
                    warnings.add("interaction.blockedEntities: voce non valida ignorata: '" + raw + "'");
                }
            }
        }

        if (ECONOMY_ENABLED.get()) {
            if (ECONOMY_PLAYTIME_INTERVAL_SECONDS.get() > 0 && ECONOMY_PLAYTIME_REWARD.get() <= 0.0) {
                warnings.add("economy.playtimeRewardAmount è 0 con intervallo "
                        + ECONOMY_PLAYTIME_INTERVAL_SECONDS.get() + "s: la ricompensa per il tempo giocato non accredita nulla");
            }
        }

        if (TELEPORTATION_ENABLED.get() && HOMES_ENABLED.get()
                && HOMES_INITIAL_HOMES.get() > HOMES_MAX_HOMES.get()) {
            warnings.add("teleportation.homes.initialHomes (" + HOMES_INITIAL_HOMES.get()
                    + ") > maxHomes (" + HOMES_MAX_HOMES.get() + "): le case iniziali verranno limitate a maxHomes");
        }
        if (TELEPORTATION_ENABLED.get() && TPA_ENABLED.get()) {
            if (TPA_MIN_COOLDOWN_SECONDS.get() > TPA_BASE_COOLDOWN_SECONDS.get()) {
                warnings.add("teleportation.tpa.minCooldownSeconds (" + TPA_MIN_COOLDOWN_SECONDS.get()
                        + ") > baseCooldownSeconds (" + TPA_BASE_COOLDOWN_SECONDS.get()
                        + "): il cooldown minimo effettivo sarà baseCooldownSeconds");
            }
            if (TPA_MAX_COOLDOWN_UPGRADES.get() > 0 && TPA_COOLDOWN_UPGRADE_STEP_SECONDS.get() <= 0) {
                warnings.add("teleportation.tpa.cooldownUpgradeStepSeconds è 0 con maxCooldownUpgrades="
                        + TPA_MAX_COOLDOWN_UPGRADES.get() + ": i potenziamenti del cooldown non riducono il cooldown");
            }
        }

        if (PLAYER_ENABLED.get()) {
            for (String raw : PLAYER_HEAL_EFFECTS.get()) {
                if (raw == null || raw.isBlank() || Identifier.tryParse(raw.trim()) == null) {
                    warnings.add("player.healEffects: voce non valida ignorata: '" + raw + "'");
                }
            }
        }

        return warnings;
    }
}
