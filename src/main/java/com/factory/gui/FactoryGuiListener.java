package com.factory.gui;

import com.factory.api.FactoryMenu;
import com.factory.impl.SimpleFactoryMenu;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

import java.util.Map;
import java.util.UUID;

public class FactoryGuiListener implements Listener {

    // zoneId → menu instance (used to reverse-lookup zoneId on close)
    private final Map<String, FactoryMenu> zoneInstances;

    // player → currently open menu
    private final Map<UUID, FactoryMenu> openMenus;

    // zoneId → UUID of player currently viewing (for single-viewer lock)
    private final Map<String, UUID> zoneViewers;

    public FactoryGuiListener(Map<String, FactoryMenu> zoneInstances,
                               Map<UUID, FactoryMenu> openMenus,
                               Map<String, UUID> zoneViewers) {
        this.zoneInstances = zoneInstances;
        this.openMenus = openMenus;
        this.zoneViewers = zoneViewers;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        FactoryMenu menu = openMenus.get(player.getUniqueId());
        if (menu == null) return;

        event.setCancelled(true);

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= menu.getSize()) return;

        boolean isRightClick = event.getClick() == ClickType.RIGHT
                || event.getClick() == ClickType.SHIFT_RIGHT;

        menu.handleClick(player, rawSlot, isRightClick);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        FactoryMenu menu = openMenus.remove(player.getUniqueId());
        if (menu == null) return;

        if (menu instanceof SimpleFactoryMenu simple) {
            simple.unregister(player);
        }

        // Release zone lock
        for (Map.Entry<String, FactoryMenu> entry : zoneInstances.entrySet()) {
            if (entry.getValue() == menu) {
                zoneViewers.remove(entry.getKey(), player.getUniqueId());
                break;
            }
        }
    }
}
