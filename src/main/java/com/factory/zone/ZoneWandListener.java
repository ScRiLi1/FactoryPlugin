package com.factory.zone;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import net.kyori.adventure.text.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Handles the zone selection wand (STICK).
 * LMB → pos1, RMB → pos2.
 * Only active when the player holds the wand item (identified by display name).
 */
public class ZoneWandListener implements Listener {

    public static final String WAND_NAME = "§6§lЗонный инструмент";

    // player UUID → pos1
    private final Map<UUID, Location> pos1 = new HashMap<>();
    // player UUID → pos2
    private final Map<UUID, Location> pos2 = new HashMap<>();

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!isHoldingWand(player)) return;

        // Only handle block clicks
        if (event.getClickedBlock() == null) return;
        event.setCancelled(true);

        Location loc = event.getClickedBlock().getLocation();

        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            pos1.put(player.getUniqueId(), loc);
            player.sendMessage("§aПозиция 1 установлена: §f" + formatLoc(loc));
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            pos2.put(player.getUniqueId(), loc);
            player.sendMessage("§aПозиция 2 установлена: §f" + formatLoc(loc));
        }
    }

    /** Returns pos1 for the player, or null if not set. */
    public Location getPos1(UUID uuid) { return pos1.get(uuid); }

    /** Returns pos2 for the player, or null if not set. */
    public Location getPos2(UUID uuid) { return pos2.get(uuid); }

    /** Clears selection for a player after zone is created. */
    public void clearSelection(UUID uuid) {
        pos1.remove(uuid);
        pos2.remove(uuid);
    }

    /** Creates and gives the wand item to a player. */
    public static ItemStack createWand() {
        ItemStack wand = new ItemStack(Material.STICK);
        ItemMeta meta = wand.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(WAND_NAME));
            meta.lore(java.util.List.of(
                    Component.text("§7ЛКМ по блоку §f→ §7Позиция 1"),
                    Component.text("§7ПКМ по блоку §f→ §7Позиция 2")
            ));
            wand.setItemMeta(meta);
        }
        return wand;
    }

    private boolean isHoldingWand(Player player) {
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType() != Material.STICK) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) return false;
        // Compare plain text of display name
        return meta.displayName().equals(Component.text(WAND_NAME));
    }

    private String formatLoc(Location loc) {
        return loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ();
    }
}
