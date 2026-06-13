package com.factory.tick;

import com.factory.api.FactoryMenu;
import com.factory.api.SlotState;
import com.factory.impl.ProductionSlot;
import com.factory.notification.NationNotifier;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Runs every 20 ticks (1 second).
 * - Ticks all production slots
 * - Refreshes open GUIs
 * - Sends action bar to players with active production (even if menu is closed)
 * - Notifies nation members when production completes
 */
public class ProductionTickTask extends BukkitRunnable {

    private static final int BAR_LENGTH = 10;

    // All menus (for ticking slots of offline/closed players too)
    private final Map<String, FactoryMenu> allMenus;
    // Currently open menus per player (for GUI refresh)
    private final Map<UUID, FactoryMenu> openMenus;
    // Tracks which player started which menu's production (menuId → UUID)
    private final Map<String, UUID> menuOwners;
    // Notifier for sending messages to nation members
    private final NationNotifier notifier;

    public ProductionTickTask(Map<String, FactoryMenu> allMenus,
                               Map<UUID, FactoryMenu> openMenus,
                               Map<String, UUID> menuOwners,
                               Logger logger) {
        this.allMenus = allMenus;
        this.openMenus = openMenus;
        this.menuOwners = menuOwners;
        this.notifier = new NationNotifier(logger);
    }

    @Override
    public void run() {
        // Tick ALL menus (not just open ones) so production continues offline
        for (Map.Entry<String, FactoryMenu> entry : allMenus.entrySet()) {
            String menuId = entry.getKey();
            FactoryMenu menu = entry.getValue();

            for (ProductionSlot slot : menu.getSlots()) {
                boolean justFinished = slot.tick();

                // Notify nation members when production finishes
                if (justFinished) {
                    UUID ownerUuid = menuOwners.get(menuId + ":" + slot.getSlotId());
                    if (ownerUuid != null) {
                        // Получаем название города из ID зоны
                        String cityName = NationNotifier.getCityNameFromZone(menuId);
                        
                        // Отправляем уведомление всем членам нации
                        notifier.notifyProductionComplete(ownerUuid, slot.getProduct().getName(), cityName);
                    }
                }
            }

            // Refresh GUI for players who have this menu open
            for (Map.Entry<UUID, FactoryMenu> openEntry : openMenus.entrySet()) {
                if (openEntry.getValue() == menu) {
                    Player player = Bukkit.getPlayer(openEntry.getKey());
                    if (player != null) menu.refresh(player);
                }
            }

            // Send action bar to players with this menu open showing active productions
            sendActionBar(menuId, menu);
        }
    }

    private void sendActionBar(String menuId, FactoryMenu menu) {
        for (Map.Entry<UUID, FactoryMenu> openEntry : openMenus.entrySet()) {
            if (openEntry.getValue() != menu) continue;
            Player player = Bukkit.getPlayer(openEntry.getKey());
            if (player == null) continue;

            // Find first IN_PROGRESS slot to show in action bar
            for (ProductionSlot slot : menu.getSlots()) {
                if (slot.getState() == SlotState.IN_PROGRESS) {
                    long remainingMs = slot.getRemainingMs();
                    long seconds = remainingMs / 1000;
                    String time = String.format("%d:%02d", seconds / 60, seconds % 60);
                    String bar = buildProgressBar(slot.getProgress());
                    player.sendActionBar(Component.text(
                            "§e" + slot.getProduct().getName() + " §7" + bar + " §e" + time));
                    break;
                }
            }
        }
    }

    /**
     * Builds a progress bar like: §a■■■■■§7□□□□□
     * @param progress 0.0 → 1.0
     */
    public static String buildProgressBar(float progress) {
        int filled = Math.round(progress * BAR_LENGTH);
        return "§a" + "■".repeat(filled) + "§7" + "□".repeat(BAR_LENGTH - filled);
    }
}
