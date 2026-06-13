package com.factory.zone;

import com.factory.api.FactoryMenu;
import com.factory.FactoryPlugin;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.command.CommandSender;

import java.util.Map;

/**
 * Handles /factory zone subcommands:
 *   /factory zone wand                      — give selection wand
 *   /factory zone create <id> <templateId>  — create zone from selection
 *   /factory zone delete <id>               — delete zone
 *   /factory zone list                      — list all zones
 */
public class ZoneCommandExecutor {

    private final FactoryZoneManager zoneManager;
    private final ZoneWandListener wandListener;
    private final Map<String, FactoryMenu> templates;    private final FactoryPlugin plugin;

    public ZoneCommandExecutor(FactoryZoneManager zoneManager,
                                ZoneWandListener wandListener,
                                Map<String, FactoryMenu> templates,
                                FactoryPlugin plugin) {
        this.zoneManager = zoneManager;
        this.wandListener = wandListener;
        this.templates = templates;
        this.plugin = plugin;
    }

    /** Returns true if the subcommand was handled. */
    public boolean handle(CommandSender sender, String[] args) {
        // args[0] == "zone"
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use zone commands.");
            return true;
        }

        if (!player.hasPermission("factory.admin")) {
            player.sendMessage("§cНет прав.");
            return true;
        }

        if (args.length < 2) {
            sendHelp(player);
            return true;
        }

        return switch (args[1].toLowerCase()) {
            case "wand"   -> handleWand(player);
            case "create" -> handleCreate(player, args);
            case "delete" -> handleDelete(player, args);
            case "list"   -> handleList(player);
            default       -> { sendHelp(player); yield true; }
        };
    }

    private boolean handleWand(Player player) {
        player.getInventory().addItem(ZoneWandListener.createWand());
        player.sendMessage("§aИнструмент выдан. §7ЛКМ = pos1, ПКМ = pos2.");
        return true;
    }

    private boolean handleCreate(Player player, String[] args) {
        if (args.length < 4) {
            player.sendMessage("§cИспользование: /factory zone create <id> <templateId>");
            return true;
        }

        String id         = args[2];
        String templateId = args[3];

        if (!templates.containsKey(templateId)) {
            player.sendMessage("§cШаблон меню §e" + templateId + " §cне найден.");
            return true;
        }

        Location p1 = wandListener.getPos1(player.getUniqueId());
        Location p2 = wandListener.getPos2(player.getUniqueId());

        if (p1 == null || p2 == null) {
            player.sendMessage("§cСначала выделите зону инструментом §e(/factory zone wand)§c.");
            return true;
        }

        if (!p1.getWorld().equals(p2.getWorld())) {
            player.sendMessage("§cОбе точки должны быть в одном мире.");
            return true;
        }

        if (zoneManager.getZone(id).isPresent()) {
            player.sendMessage("§cЗона с ID §e" + id + " §cуже существует.");
            return true;
        }

        int minX = Math.min(p1.getBlockX(), p2.getBlockX());
        int minY = Math.min(p1.getBlockY(), p2.getBlockY());
        int minZ = Math.min(p1.getBlockZ(), p2.getBlockZ());
        int maxX = Math.max(p1.getBlockX(), p2.getBlockX());
        int maxY = Math.max(p1.getBlockY(), p2.getBlockY());
        int maxZ = Math.max(p1.getBlockZ(), p2.getBlockZ());

        FactoryZone zone = new FactoryZone(id, templateId,
                p1.getWorld().getName(),
                minX, minY, minZ, maxX, maxY, maxZ);

        zoneManager.addZone(zone);
        plugin.createZoneInstance(zone);
        wandListener.clearSelection(player.getUniqueId());

        player.sendMessage("§aЗона §e" + id + " §aсоздана! Шаблон: §e" + templateId);
        return true;
    }

    private boolean handleDelete(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage("§cИспользование: /factory zone delete <id>");
            return true;
        }
        String id = args[2];
        if (zoneManager.removeZone(id)) {
            plugin.removeZoneInstance(id);
            player.sendMessage("§aЗона §e" + id + " §aудалена.");
        } else {
            player.sendMessage("§cЗона §e" + id + " §cне найдена.");
        }
        return true;
    }

    private boolean handleList(Player player) {
        var zones = zoneManager.getAllZones();
        if (zones.isEmpty()) {
            player.sendMessage("§7Нет созданных зон.");
            return true;
        }
        player.sendMessage("§6Зоны фабрик:");
        for (var zone : zones) {
            player.sendMessage("§e" + zone.getId()
                    + " §7→ §f" + zone.getTemplateId()
                    + " §7[" + zone.getWorldName() + "]"
                    + " §8(" + zone.getMinX() + "," + zone.getMinY() + "," + zone.getMinZ()
                    + " → " + zone.getMaxX() + "," + zone.getMaxY() + "," + zone.getMaxZ() + ")");
        }
        return true;
    }

    private void sendHelp(Player player) {
        player.sendMessage("§6/factory zone wand §7— получить инструмент");
        player.sendMessage("§6/factory zone create <id> <templateId> §7— создать зону");
        player.sendMessage("§6/factory zone delete <id> §7— удалить зону");
        player.sendMessage("§6/factory zone list §7— список зон");
    }
}
