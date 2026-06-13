package com.factory.stats;

import com.factory.zone.FactoryZone;
import com.factory.zone.FactoryZoneManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Optional;

public class StatsCommand {

    private final StatsDatabase db;
    private final FactoryZoneManager zoneManager;
    private final JavaPlugin plugin;

    public StatsCommand(StatsDatabase db, FactoryZoneManager zoneManager, JavaPlugin plugin) {
        this.db = db;
        this.zoneManager = zoneManager;
        this.plugin = plugin;
    }

    public boolean handle(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        Optional<FactoryZone> zone = zoneManager.findZoneAt(player.getLocation());
        if (zone.isEmpty()) {
            player.sendMessage("§cВы не находитесь в зоне фабрики.");
            return true;
        }

        String zoneId = zone.get().getId();

        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            List<ZoneStats> stats = db.getZoneStats(zoneId);

            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (stats.isEmpty()) {
                    player.sendMessage("§7Зона §e" + zoneId + " §7ещё ничего не произвела.");
                    return;
                }

                int totalCollected = stats.stream().mapToInt(ZoneStats::collected).sum();
                int totalStarted   = stats.stream().mapToInt(ZoneStats::started).sum();

                player.sendMessage("§6§l=== Статистика зоны: " + zoneId + " ===");
                player.sendMessage("§7Всего запущено: §f" + totalStarted
                        + " §7| Собрано: §a" + totalCollected);
                player.sendMessage("§8─────────────────────────");

                for (ZoneStats s : stats) {
                    player.sendMessage(
                            "§e" + s.productId()
                            + " §7→ собрано: §a" + s.collected()
                            + " §7| запущено: §f" + s.started()
                            + " §7| отменено: §c" + s.cancelled()
                    );
                }
            });
        });

        return true;
    }
}
