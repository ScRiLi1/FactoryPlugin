package com.factory.unlock;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Logger;

/**
 * Tracks which factory slots are unlocked per nation.
 * Persisted to data/unlocks.yml.
 *
 * Key format: nation -> templateId -> Set<slotId>
 */
public class UnlockManager {

    // nation -> templateId -> slotIds
    private final Map<String, Map<String, Set<String>>> unlocks = new HashMap<>();
    private final File file;
    private final Logger logger;

    public UnlockManager(File pluginDataFolder, Logger logger) {
        this.file = new File(pluginDataFolder, "data/unlocks.yml");
        this.logger = logger;
        load();
    }

    /** Unlock a slot for a nation. */
    public void unlock(String nation, String templateId, String slotId) {
        logger.info("[FactoryPlugin] Unlocking slot: nation=" + nation + ", template=" + templateId + ", slot=" + slotId);
        unlocks.computeIfAbsent(nation, k -> new HashMap<>())
               .computeIfAbsent(templateId, k -> new HashSet<>())
               .add(slotId);
        save();
        logger.info("[FactoryPlugin] Slot unlocked and saved: " + templateId + ":" + slotId);
    }

    /** Lock (remove unlock) a slot for a nation. Returns true if the slot was unlocked before. */
    public boolean lock(String nation, String templateId, String slotId) {
        logger.info("[FactoryPlugin] Locking slot: nation=" + nation + ", template=" + templateId + ", slot=" + slotId);
        Map<String, Set<String>> byTemplate = unlocks.get(nation);
        if (byTemplate == null) {
            logger.info("[FactoryPlugin] Nation not found, nothing to lock");
            return false;
        }
        Set<String> slots = byTemplate.get(templateId);
        if (slots == null) {
            logger.info("[FactoryPlugin] Template not found, nothing to lock");
            return false;
        }
        boolean removed = slots.remove(slotId);
        if (removed) {
            // Clean up empty collections
            if (slots.isEmpty()) {
                byTemplate.remove(templateId);
            }
            if (byTemplate.isEmpty()) {
                unlocks.remove(nation);
            }
            save();
            logger.info("[FactoryPlugin] Slot locked and saved: " + templateId + ":" + slotId);
        } else {
            logger.info("[FactoryPlugin] Slot was not unlocked, nothing changed");
        }
        return removed;
    }

    /** Returns true if the slot is unlocked for this nation. */
    public boolean isUnlocked(String nation, String templateId, String slotId) {
        Map<String, Set<String>> byTemplate = unlocks.get(nation);
        if (byTemplate == null) {
            logger.fine("[FactoryPlugin] isUnlocked: nation=" + nation + " not found");
            return false;
        }
        Set<String> slots = byTemplate.get(templateId);
        if (slots == null) {
            logger.fine("[FactoryPlugin] isUnlocked: template=" + templateId + " not found for nation=" + nation);
            return false;
        }
        boolean result = slots.contains(slotId);
        logger.fine("[FactoryPlugin] isUnlocked: " + nation + "/" + templateId + "/" + slotId + " = " + result);
        return result;
    }

    /** Returns all unlocked slot IDs for a nation+template. */
    public Set<String> getUnlocked(String nation, String templateId) {
        return unlocks.getOrDefault(nation, Collections.emptyMap())
                      .getOrDefault(templateId, Collections.emptySet());
    }

    /** Returns all nations that have any unlocks. */
    public Set<String> getAllNations() {
        return new HashSet<>(unlocks.keySet());
    }

    /** Returns all template IDs that have unlocks for a given nation. */
    public Set<String> getTemplatesForNation(String nation) {
        Map<String, Set<String>> byTemplate = unlocks.get(nation);
        return byTemplate != null ? new HashSet<>(byTemplate.keySet()) : Collections.emptySet();
    }

    // ── Persistence ───────────────────────────────────────────────────────

    private void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<String, Map<String, Set<String>>> ne : unlocks.entrySet()) {
            for (Map.Entry<String, Set<String>> te : ne.getValue().entrySet()) {
                cfg.set("unlocks." + ne.getKey() + "." + te.getKey(),
                        new ArrayList<>(te.getValue()));
            }
        }
        try {
            file.getParentFile().mkdirs();
            cfg.save(file);
        } catch (IOException e) {
            logger.severe("Failed to save unlocks: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        var section = cfg.getConfigurationSection("unlocks");
        if (section == null) return;
        for (String nation : section.getKeys(false)) {
            var tSection = section.getConfigurationSection(nation);
            if (tSection == null) continue;
            for (String template : tSection.getKeys(false)) {
                List<String> slots = cfg.getStringList("unlocks." + nation + "." + template);
                unlocks.computeIfAbsent(nation, k -> new HashMap<>())
                       .put(template, new HashSet<>(slots));
            }
        }
        logger.info("Loaded factory unlocks.");
    }
}
