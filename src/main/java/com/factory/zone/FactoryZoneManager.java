package com.factory.zone;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Logger;

/**
 * Manages all factory zones: creation, deletion, lookup, persistence.
 * Zones are saved to data/zones.yml.
 */
public class FactoryZoneManager {

    private final Map<String, FactoryZone> zones = new LinkedHashMap<>();
    private final File zonesFile;
    private final Logger logger;

    public FactoryZoneManager(File pluginDataFolder, Logger logger) {
        this.zonesFile = new File(pluginDataFolder, "data/zones.yml");
        this.logger = logger;
    }

    // -------------------------------------------------------------------------
    // CRUD
    // -------------------------------------------------------------------------

    public void addZone(FactoryZone zone) {
        zones.put(zone.getId(), zone);
        save();
    }

    public boolean removeZone(String id) {
        if (zones.remove(id) != null) { save(); return true; }
        return false;
    }

    public Collection<FactoryZone> getAllZones() { return zones.values(); }

    public Optional<FactoryZone> getZone(String id) { return Optional.ofNullable(zones.get(id)); }

    /**
     * Finds the first zone that contains the given location.
     * If multiple zones overlap, returns the smallest by volume.
     */
    public Optional<FactoryZone> findZoneAt(Location loc) {
        return zones.values().stream()
                .filter(z -> z.contains(loc))
                .min(Comparator.comparingLong(z ->
                        (long)(z.getMaxX()-z.getMinX()+1)
                             *(z.getMaxY()-z.getMinY()+1)
                             *(z.getMaxZ()-z.getMinZ()+1)));
    }

    // -------------------------------------------------------------------------
    // Persistence
    // -------------------------------------------------------------------------

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (FactoryZone z : zones.values()) {
            String p = "zones." + z.getId();
            cfg.set(p + ".templateId", z.getTemplateId());
            cfg.set(p + ".world",      z.getWorldName());
            cfg.set(p + ".minX", z.getMinX()); cfg.set(p + ".minY", z.getMinY()); cfg.set(p + ".minZ", z.getMinZ());
            cfg.set(p + ".maxX", z.getMaxX()); cfg.set(p + ".maxY", z.getMaxY()); cfg.set(p + ".maxZ", z.getMaxZ());
        }
        try {
            zonesFile.getParentFile().mkdirs();
            cfg.save(zonesFile);
        } catch (IOException e) {
            logger.severe("Failed to save zones: " + e.getMessage());
        }
    }

    public void load() {
        zones.clear();
        if (!zonesFile.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(zonesFile);
        ConfigurationSection section = cfg.getConfigurationSection("zones");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            String p = "zones." + id;
            String templateId = cfg.getString(p + ".templateId", "");
            String world      = cfg.getString(p + ".world", "world");
            int minX = cfg.getInt(p + ".minX"), minY = cfg.getInt(p + ".minY"), minZ = cfg.getInt(p + ".minZ");
            int maxX = cfg.getInt(p + ".maxX"), maxY = cfg.getInt(p + ".maxY"), maxZ = cfg.getInt(p + ".maxZ");
            zones.put(id, new FactoryZone(id, templateId, world, minX, minY, minZ, maxX, maxY, maxZ));
        }
        logger.info("Loaded " + zones.size() + " factory zone(s).");
    }
}
