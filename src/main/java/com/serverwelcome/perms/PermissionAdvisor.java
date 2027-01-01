package com.serverwelcome.perms;

import com.serverwelcome.ServerWelcomeMod;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Suggerimenti dei permessi dei plugin/mod piu' usati, mostrati come completamento
 * (Tab) nell'argomento {@code <permesso>} di {@code /utils group perm add|remove}.
 *
 * <p>Un catalogo interno elenca i plugin/mod piu' diffusi sui server Minecraft con i
 * relativi nodi di permesso principali. Alla richiesta dei suggerimenti il catalogo
 * viene confrontato con cio' che e' realmente presente sul server:</p>
 * <ul>
 *   <li><b>plugin Bukkit/Spigot/Paper</b> (server ibridi tipo ArcLight): presenza e
 *       abilitazione tramite {@code org.bukkit.Bukkit} letto con reflection, senza
 *       dipendenze compile-time (su NeoForge/Fabric puro la classe non esiste e il
 *       controllo restituisce {@code false});</li>
 *   <li><b>mod</b> Fabric/NeoForge: {@code ModList.get().isLoaded(modId)}.</li>
 * </ul>
 *
 * <p>I permessi dei soli plugin/mod rilevati vengono accodati ai nodi interni di Server
 * Utils ({@code serverwelcome.*}, {@code serverutils.*}) e suggeriti in chat mentre si
 * scrive il comando: cliccando un suggerimento viene inserito nel comando. Il
 * rilevamento viene rifatto a ogni richiesta (costa pochi controlli) cosi' funziona
 * anche se i plugin vengono caricati dopo l'avvio della mod.</p>
 */
public final class PermissionAdvisor {
    /** Voce del catalogo: nome mostrato, nomi plugin Bukkit, id mod e permessi consigliati. */
    public record Entry(String name, List<String> pluginNames, List<String> modIds, List<String> permissions) {}

    private static final List<Entry> CATALOG = List.of(
            new Entry("LuckPerms", List.of("LuckPerms"), List.of("luckperms"), List.of(
                    "luckperms.*",
                    "luckperms.editor",
                    "luckperms.verbose",
                    "luckperms.check",
                    "luckperms.reload",
                    "luckperms.export",
                    "luckperms.import",
                    "luckperms.bulkupdate",
                    "luckperms.applyedits",
                    "luckperms.network.sync",
                    "luckperms.trusteditor",
                    "luckperms.user.info",
                    "luckperms.user.permission.set",
                    "luckperms.user.permission.unset",
                    "luckperms.user.parent.add",
                    "luckperms.user.parent.remove",
                    "luckperms.user.parent.set",
                    "luckperms.user.promote",
                    "luckperms.user.demote",
                    "luckperms.group.create",
                    "luckperms.group.delete",
                    "luckperms.group.permission.set",
                    "luckperms.group.parent.add",
                    "luckperms.group.parent.remove",
                    "luckperms.group.setweight")),
            new Entry("EssentialsX", List.of("Essentials", "EssentialsX"), List.of(), List.of(
                    "essentials.*",
                    "essentials.home",
                    "essentials.sethome",
                    "essentials.delhome",
                    "essentials.tpa",
                    "essentials.tpahere",
                    "essentials.tpaccept",
                    "essentials.tpdeny",
                    "essentials.tp",
                    "essentials.tphere",
                    "essentials.tppos",
                    "essentials.tpall",
                    "essentials.back",
                    "essentials.spawn",
                    "essentials.setspawn",
                    "essentials.warp",
                    "essentials.warps",
                    "essentials.setwarp",
                    "essentials.delwarp",
                    "essentials.kit",
                    "essentials.kits",
                    "essentials.give",
                    "essentials.item",
                    "essentials.enderchest",
                    "essentials.workbench",
                    "essentials.heal",
                    "essentials.feed",
                    "essentials.fly",
                    "essentials.god",
                    "essentials.gamemode",
                    "essentials.vanish",
                    "essentials.msg",
                    "essentials.pay",
                    "essentials.balance",
                    "essentials.eco",
                    "essentials.ban",
                    "essentials.unban",
                    "essentials.kick",
                    "essentials.mute",
                    "essentials.afk",
                    "essentials.nick",
                    "essentials.socialspy",
                    "essentials.invsee",
                    "essentials.hat",
                    "essentials.repair",
                    "essentials.time",
                    "essentials.weather")),
            new Entry("WorldEdit", List.of("WorldEdit"), List.of("worldedit"), List.of(
                    "worldedit.*",
                    "worldedit.selection.pos",
                    "worldedit.selection.hpos",
                    "worldedit.selection.expand",
                    "worldedit.selection.contract",
                    "worldedit.selection.shift",
                    "worldedit.selection.size",
                    "worldedit.history.undo",
                    "worldedit.history.redo",
                    "worldedit.clipboard.copy",
                    "worldedit.clipboard.cut",
                    "worldedit.clipboard.paste",
                    "worldedit.clipboard.rotate",
                    "worldedit.clipboard.flip",
                    "worldedit.clipboard.clear",
                    "worldedit.region.set",
                    "worldedit.region.replace",
                    "worldedit.region.walls",
                    "worldedit.region.faces",
                    "worldedit.region.overlay",
                    "worldedit.region.smooth",
                    "worldedit.region.move",
                    "worldedit.region.stack",
                    "worldedit.region.hollow",
                    "worldedit.region.line",
                    "worldedit.region.curve",
                    "worldedit.region.deform",
                    "worldedit.region.naturalize",
                    "worldedit.generation.cylinder",
                    "worldedit.generation.sphere",
                    "worldedit.generation.pyramid",
                    "worldedit.generation.forest",
                    "worldedit.generation.shape",
                    "worldedit.biome.set",
                    "worldedit.biome.info",
                    "worldedit.tool.info",
                    "worldedit.tool.tree",
                    "worldedit.tool.replacer",
                    "worldedit.tool.flood-fill",
                    "worldedit.tool.paint",
                    "worldedit.wand",
                    "worldedit.wand.toggle",
                    "worldedit.navigation.thru",
                    "worldedit.navigation.jumpto",
                    "worldedit.navigation.up",
                    "worldedit.navigation.unstuck",
                    "worldedit.navigation.ascend",
                    "worldedit.navigation.descend",
                    "worldedit.navigation.ceiling",
                    "worldedit.navigation.clear",
                    "worldedit.schematic.save",
                    "worldedit.schematic.load",
                    "worldedit.schematic.list",
                    "worldedit.schematic.delete",
                    "worldedit.schematic.formats",
                    "worldedit.scripting.execute",
                    "worldedit.superpickaxe",
                    "worldedit.superpickaxe.area",
                    "worldedit.superpickaxe.recursive",
                    "worldedit.brush.sphere",
                    "worldedit.brush.cylinder",
                    "worldedit.brush.smooth",
                    "worldedit.brush.ex",
                    "worldedit.limit.unrestricted",
                    "worldedit.timeout.unrestricted",
                    "worldedit.override",
                    "worldedit.perf",
                    "worldedit.watch",
                    "worldedit.gmask",
                    "worldedit.global-mask",
                    "worldedit.reload",
                    "worldedit.help")),
            new Entry("WorldGuard", List.of("WorldGuard"), List.of("worldguard"), List.of(
                    "worldguard.*",
                    "worldguard.region.info",
                    "worldguard.region.list",
                    "worldguard.region.claim",
                    "worldguard.region.addmember",
                    "worldguard.region.removemember",
                    "worldguard.region.addowner",
                    "worldguard.region.removeowner",
                    "worldguard.region.setpriority",
                    "worldguard.region.flag",
                    "worldguard.region.flag.global",
                    "worldguard.region.redefine",
                    "worldguard.region.remove",
                    "worldguard.region.reload",
                    "worldguard.region.info.own",
                    "worldguard.region.list.own",
                    "worldguard.region.claim.own",
                    "worldguard.region.addmember.own",
                    "worldguard.region.removemember.own",
                    "worldguard.region.flag.own",
                    "worldguard.region.setpriority.own",
                    "worldguard.region.bypass.*",
                    "worldguard.report",
                    "worldguard.report.list",
                    "worldguard.report.teleport",
                    "worldguard.report.delete",
                    "worldguard.gamemode",
                    "worldguard.stopfire",
                    "worldguard.reload")),
            // Vault e' un'API per economia/permessi/chat: non espone nodi di permesso propri.
            new Entry("Vault", List.of("Vault"), List.of(), List.of()),
            new Entry("CoreProtect", List.of("CoreProtect"), List.of(), List.of(
                    "coreprotect.*",
                    "coreprotect.inspect",
                    "coreprotect.lookup",
                    "coreprotect.lookup.blocks",
                    "coreprotect.lookup.chat",
                    "coreprotect.lookup.commands",
                    "coreprotect.lookup.containers",
                    "coreprotect.lookup.interactions",
                    "coreprotect.lookup.items",
                    "coreprotect.lookup.messages",
                    "coreprotect.lookup.sessions",
                    "coreprotect.lookup.signs",
                    "coreprotect.lookup.username",
                    "coreprotect.rollback",
                    "coreprotect.restore",
                    "coreprotect.teleport",
                    "coreprotect.purge",
                    "coreprotect.reload",
                    "coreprotect.status",
                    "coreprotect.networking",
                    "coreprotect.help",
                    "coreprotect.convert",
                    "coreprotect.optimize",
                    "coreprotect.exclude")),
            new Entry("GriefPrevention", List.of("GriefPrevention"), List.of(), List.of(
                    "griefprevention.*",
                    "griefprevention.claim",
                    "griefprevention.claim.create",
                    "griefprevention.claim.delete",
                    "griefprevention.claim.visualize",
                    "griefprevention.claim.inspect",
                    "griefprevention.claim.list",
                    "griefprevention.claims",
                    "griefprevention.abandon",
                    "griefprevention.abandonall",
                    "griefprevention.accesstrust",
                    "griefprevention.containertrust",
                    "griefprevention.permissiontrust",
                    "griefprevention.trust",
                    "griefprevention.untrust",
                    "griefprevention.buyclaimblocks",
                    "griefprevention.sellclaimblocks",
                    "griefprevention.giveclaimblocks",
                    "griefprevention.transferclaimblocks",
                    "griefprevention.adjustbonusblocks",
                    "griefprevention.restorenature",
                    "griefprevention.restorenatureaggressive",
                    "griefprevention.deleteclaims",
                    "griefprevention.deleteallclaims",
                    "griefprevention.softmute",
                    "griefprevention.spam",
                    "griefprevention.ignoreclaims",
                    "griefprevention.seeclaimmessages",
                    "griefprevention.manage",
                    "griefprevention.admin",
                    "griefprevention.admin.commands")),
            new Entry("CMI", List.of("CMI"), List.of(), List.of(
                    "cmi.command",
                    "cmi.command.home",
                    "cmi.command.sethome",
                    "cmi.command.delhome",
                    "cmi.command.homes",
                    "cmi.command.tpa",
                    "cmi.command.tpahere",
                    "cmi.command.tpaccept",
                    "cmi.command.tpdeny",
                    "cmi.command.back",
                    "cmi.command.spawn",
                    "cmi.command.setspawn",
                    "cmi.command.warp",
                    "cmi.command.setwarp",
                    "cmi.command.kit",
                    "cmi.command.heal",
                    "cmi.command.feed",
                    "cmi.command.fly",
                    "cmi.command.god",
                    "cmi.command.gamemode",
                    "cmi.command.vanish",
                    "cmi.command.msg",
                    "cmi.command.pay",
                    "cmi.command.balance",
                    "cmi.command.money",
                    "cmi.command.ban",
                    "cmi.command.kick",
                    "cmi.command.mute",
                    "cmi.command.invsee",
                    "cmi.command.enderchest",
                    "cmi.command.workbench",
                    "cmi.command.repair",
                    "cmi.command.hat",
                    "cmi.command.nick",
                    "cmi.command.afk",
                    "cmi.command.tp",
                    "cmi.command.tphere",
                    "cmi.command.tppos",
                    "cmi.command.reload",
                    "cmi.command.info",
                    "cmi.command.save",
                    "cmi.command.home.others",
                    "cmi.command.heal.others",
                    "cmi.command.feed.others",
                    "cmi.command.fly.others",
                    "cmi.command.god.others",
                    "cmi.command.gamemode.others",
                    "cmi.command.tp.others",
                    "cmi.permisiononerror")),
            new Entry("PlaceholderAPI", List.of("PlaceholderAPI"), List.of(), List.of(
                    "placeholderapi.*",
                    "placeholderapi.admin",
                    "placeholderapi.reload",
                    "placeholderapi.list",
                    "placeholderapi.info",
                    "placeholderapi.parse",
                    "placeholderapi.download",
                    "placeholderapi.enable",
                    "placeholderapi.disable",
                    "placeholderapi.help",
                    "placeholderapi.ecloud",
                    "placeholderapi.ecloud.upload",
                    "placeholderapi.ecloud.download",
                    "placeholderapi.ecloud.delete",
                    "placeholderapi.ecloud.list",
                    "placeholderapi.ecloud.info",
                    "placeholderapi.ecloud.version",
                    "placeholderapi.ecloud.refresh",
                    "placeholderapi.ecloud.expansion",
                    "placeholderapi.ecloud.placeholders")),
            new Entry("Dynmap", List.of("dynmap", "Dynmap"), List.of(), List.of(
                    "dynmap.*",
                    "dynmap.admin",
                    "dynmap.render",
                    "dynmap.reload",
                    "dynmap.resetmap",
                    "dynmap.fullrender",
                    "dynmap.purgequeue",
                    "dynmap.purgeworld",
                    "dynmap.stats",
                    "dynmap.listplayers",
                    "dynmap.radiusrender",
                    "dynmap.chunkrender",
                    "dynmap.world",
                    "dynmap.sendtoweb",
                    "dynmap.map",
                    "dynmap.link",
                    "dynmap.ids",
                    "dynmap.cancelrender",
                    "dynmap.setconfig",
                    "dynmap.reloadconfig")),
            new Entry("FTB Chunks", List.of(), List.of("ftbchunks"), List.of(
                    "ftbchunks.max_claimed",
                    "ftbchunks.max_force_loaded",
                    "ftbchunks.chunk_load_offline",
                    "ftbchunks.no_wilderness")),
            new Entry("FTB Ranks", List.of(), List.of("ftbranks"), List.of(
                    "command.ftbranks",
                    "ftbranks.admin")));

    private PermissionAdvisor() {}

    /** Plugin/mod del catalogo attualmente presenti sul server (rilevamento fresco a ogni chiamata). */
    public static List<Entry> detectedEntries() {
        List<Entry> found = new ArrayList<>();
        for (Entry entry : CATALOG) {
            if (isPresent(entry)) {
                found.add(entry);
            }
        }
        return List.copyOf(found);
    }

    /** Permessi di tutti i plugin/mod del catalogo rilevati sul server (senza duplicati, in ordine di catalogo). */
    public static List<String> detectedPermissions() {
        List<String> permissions = new ArrayList<>();
        for (Entry entry : detectedEntries()) {
            for (String permission : entry.permissions()) {
                if (!permissions.contains(permission)) {
                    permissions.add(permission);
                }
            }
        }
        return List.copyOf(permissions);
    }

    /**
     * Elenco completo per i suggerimenti Tab di {@code /utils group perm add|remove}:
     * prima i nodi interni di Server Utils ({@code base}), poi i permessi dei plugin/mod
     * del catalogo rilevati sul server.
     */
    public static List<String> suggestions(List<String> base) {
        List<String> all = new ArrayList<>(base);
        for (String permission : detectedPermissions()) {
            if (!all.contains(permission)) {
                all.add(permission);
            }
        }
        return List.copyOf(all);
    }

    /** Logga in console i plugin/mod del catalogo rilevati e quanti permessi aggiungono ai suggerimenti. */
    public static void logDetected() {
        try {
            List<Entry> entries = detectedEntries();
            if (entries.isEmpty()) {
                ServerWelcomeMod.LOGGER.info(
                        "Suggerimenti permessi: nessun plugin/mod del catalogo rilevato (restano nodi di Server Utils e comandi vanilla)");
                return;
            }
            List<String> names = new ArrayList<>();
            for (Entry entry : entries) {
                names.add(entry.name());
            }
            ServerWelcomeMod.LOGGER.info(
                    "Suggerimenti permessi: rilevati {} plugin/mod del catalogo: {} ({} permessi suggeriti in /utils group perm add|remove)",
                    entries.size(), String.join(", ", names), detectedPermissions().size());
        } catch (RuntimeException e) {
            ServerWelcomeMod.LOGGER.error("Errore nel rilevamento dei plugin/mod per i suggerimenti permessi", e);
        }
    }

    /** Listener NeoForge: logga i plugin/mod rilevati all'avvio del server. */
    public static void onServerStarted(ServerStartedEvent event) {
        logDetected();
    }

    // ------------------------------------------------------------------
    // Rilevamento
    // ------------------------------------------------------------------

    private static boolean isPresent(Entry entry) {
        for (String pluginName : entry.pluginNames()) {
            if (isPluginPresent(pluginName)) {
                return true;
            }
        }
        for (String modId : entry.modIds()) {
            if (isModLoaded(modId)) {
                return true;
            }
        }
        return false;
    }

    /** Mod Fabric/NeoForge caricata con l'id indicato. */
    private static boolean isModLoaded(String modId) {
        try {
            return ModList.get().isLoaded(modId);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /**
     * Plugin Bukkit/Spigot/Paper presente e abilitato (solo su server ibridi tipo ArcLight).
     * La classe {@code org.bukkit.Bukkit} viene letta con reflection: su NeoForge/Fabric puro
     * non esiste e il metodo restituisce {@code false} senza errori.
     */
    private static boolean isPluginPresent(String pluginName) {
        try {
            Class<?> bukkitClass = Class.forName("org.bukkit.Bukkit");
            Object server = bukkitClass.getMethod("getServer").invoke(null);
            if (server == null) {
                return false;
            }
            Object pluginManager = server.getClass().getMethod("getPluginManager").invoke(server);
            if (pluginManager == null) {
                return false;
            }
            Object plugin = pluginManager.getClass().getMethod("getPlugin", String.class)
                    .invoke(pluginManager, pluginName);
            if (plugin == null) {
                return false;
            }
            try {
                Method isEnabled = pluginManager.getClass().getMethod("isPluginEnabled", String.class);
                Object enabled = isEnabled.invoke(pluginManager, pluginName);
                if (enabled instanceof Boolean value) {
                    return value;
                }
            } catch (NoSuchMethodException ignored) {
                // API Bukkit senza isPluginEnabled(String): basta la presenza del plugin.
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
