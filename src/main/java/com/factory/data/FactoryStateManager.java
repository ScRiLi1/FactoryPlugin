package com.factory.data;

import com.factory.api.FactoryMenu;
import com.factory.impl.ProductionSlot;
import com.factory.api.SlotState;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Saves and loads production slot states to/from data/state.yml.
 *
 * Format:
 * menus:
 *   example:
 *     0:                  # inventorySlot index
 *       state: IN_PROGRESS
 *       startTimeMs: 1712345678000
 *     1:
 *       state: READY
 */
public class FactoryStateManager {

    private final File stateFile;
    private final Logger logger;

    public FactoryStateManager(File pluginDataFolder, Logger logger) {
        this.stateFile = new File(pluginDataFolder, "data/state.yml");
        this.logger = logger;
    }

    /** Persist all menu slot states to disk. Call on plugin disable. */
    public void saveAll(Map<String, FactoryMenu> menus) {
        YamlConfiguration cfg = new YamlConfiguration();

        for (Map.Entry<String, FactoryMenu> entry : menus.entrySet()) {
            String menuId = entry.getKey();
            for (ProductionSlot slot : entry.getValue().getSlots()) {
                String path = "menus." + menuId + "." + slot.getSlotId();
                cfg.set(path + ".state", slot.getState().name());
                cfg.set(path + ".startTimeMs", slot.getStartTimeMs());
            }
        }

        try {
            stateFile.getParentFile().mkdirs();
            cfg.save(stateFile);
        } catch (IOException e) {
            logger.severe("Failed to save factory state: " + e.getMessage());
        }
    }

    /** Restore slot states from disk. Call after menus are loaded on enable. */
    public void loadAll(Map<String, FactoryMenu> menus) {
        if (!stateFile.exists()) return;

        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(stateFile);

        for (Map.Entry<String, FactoryMenu> entry : menus.entrySet()) {
            String menuId = entry.getKey();
            String menuPath = "menus." + menuId;
            if (!cfg.contains(menuPath)) continue;

            for (ProductionSlot slot : entry.getValue().getSlots()) {
                String path = menuPath + "." + slot.getSlotId();
                if (!cfg.contains(path)) continue;

                String stateName = cfg.getString(path + ".state", "IDLE");
                long startTimeMs = cfg.getLong(path + ".startTimeMs", -1);

                try {
                    SlotState state = SlotState.valueOf(stateName);
                    if (state == SlotState.IN_PROGRESS && startTimeMs > 0) {
                        slot.restoreProduction(startTimeMs);
                    } else if (state == SlotState.READY) {
                        slot.restoreProduction(0);
                    } else if (state == SlotState.LOCKED) {
                        slot.setLocked(true);
                    }
                } catch (IllegalArgumentException e) {
                    logger.warning("Unknown slot state '" + stateName + "' for menu " + menuId);
                }
            }
        }

        logger.info("Factory state loaded from disk.");
    }
}
