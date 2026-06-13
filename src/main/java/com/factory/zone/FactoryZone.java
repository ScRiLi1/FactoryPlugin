package com.factory.zone;

import org.bukkit.Location;
import org.bukkit.World;

/**
 * Represents a 3D rectangular zone tied to a factory menu template.
 * A zone is defined by two corners (min/max) in a specific world.
 */
public class FactoryZone {

    private final String id;
    private final String templateId; // which menu template this zone uses
    private final String worldName;
    private final int minX, minY, minZ;
    private final int maxX, maxY, maxZ;

    public FactoryZone(String id, String templateId, String worldName,
                       int minX, int minY, int minZ,
                       int maxX, int maxY, int maxZ) {
        this.id = id;
        this.templateId = templateId;
        this.worldName = worldName;
        this.minX = minX; this.minY = minY; this.minZ = minZ;
        this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
    }

    public String getId()         { return id; }
    public String getTemplateId() { return templateId; }
    public String getWorldName()  { return worldName; }

    /** Returns true if the given location is inside this zone. */
    public boolean contains(Location loc) {
        if (loc.getWorld() == null) return false;
        if (!loc.getWorld().getName().equals(worldName)) return false;
        int x = loc.getBlockX(), y = loc.getBlockY(), z = loc.getBlockZ();
        return x >= minX && x <= maxX
            && y >= minY && y <= maxY
            && z >= minZ && z <= maxZ;
    }

    // Getters for serialization
    public int getMinX() { return minX; } public int getMinY() { return minY; } public int getMinZ() { return minZ; }
    public int getMaxX() { return maxX; } public int getMaxY() { return maxY; } public int getMaxZ() { return maxZ; }
}
