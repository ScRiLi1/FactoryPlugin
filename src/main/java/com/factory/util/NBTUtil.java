package com.factory.util;

import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.logging.Logger;

/**
 * Utility class for working with NBT tags on items.
 * Uses Bukkit's PersistentDataContainer API for cross-version compatibility.
 */
public class NBTUtil {

    private final Plugin plugin;
    private final Logger logger;

    public NBTUtil(Plugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }

    /**
     * Applies NBT tags from a map to an ItemStack.
     * Supports types: STRING, INTEGER, DOUBLE, BOOLEAN, LONG, FLOAT, BYTE
     * 
     * @param item The item to apply tags to
     * @param nbtTags Map of tag names to values
     * @return The modified ItemStack
     */
    public ItemStack applyNBT(ItemStack item, Map<String, Object> nbtTags) {
        if (item == null || nbtTags == null || nbtTags.isEmpty()) {
            return item;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            logger.warning("Cannot apply NBT: item has no meta");
            return item;
        }

        PersistentDataContainer container = meta.getPersistentDataContainer();

        for (Map.Entry<String, Object> entry : nbtTags.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            try {
                NamespacedKey namespacedKey = new NamespacedKey(plugin, key);
                applyValue(container, namespacedKey, value);
            } catch (Exception e) {
                logger.warning("Failed to apply NBT tag '" + key + "': " + e.getMessage());
            }
        }

        item.setItemMeta(meta);
        return item;
    }

    /**
     * Checks if an item has specific NBT tags with matching values.
     * 
     * @param item The item to check
     * @param requiredTags Map of required tag names to values
     * @return true if all tags match, false otherwise
     */
    public boolean hasNBT(ItemStack item, Map<String, Object> requiredTags) {
        if (item == null || requiredTags == null || requiredTags.isEmpty()) {
            return true; // No requirements = always matches
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }

        PersistentDataContainer container = meta.getPersistentDataContainer();

        for (Map.Entry<String, Object> entry : requiredTags.entrySet()) {
            String key = entry.getKey();
            Object expectedValue = entry.getValue();

            try {
                NamespacedKey namespacedKey = new NamespacedKey(plugin, key);
                if (!checkValue(container, namespacedKey, expectedValue)) {
                    return false;
                }
            } catch (Exception e) {
                logger.warning("Failed to check NBT tag '" + key + "': " + e.getMessage());
                return false;
            }
        }

        return true;
    }

    /**
     * Retrieves an NBT tag value from an item.
     * 
     * @param item The item to read from
     * @param key The tag key
     * @return The value, or null if not found
     */
    public Object getNBT(ItemStack item, String key) {
        if (item == null || key == null) {
            return null;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }

        PersistentDataContainer container = meta.getPersistentDataContainer();
        NamespacedKey namespacedKey = new NamespacedKey(plugin, key);

        // Try different types
        if (container.has(namespacedKey, PersistentDataType.STRING)) {
            return container.get(namespacedKey, PersistentDataType.STRING);
        } else if (container.has(namespacedKey, PersistentDataType.INTEGER)) {
            return container.get(namespacedKey, PersistentDataType.INTEGER);
        } else if (container.has(namespacedKey, PersistentDataType.DOUBLE)) {
            return container.get(namespacedKey, PersistentDataType.DOUBLE);
        } else if (container.has(namespacedKey, PersistentDataType.LONG)) {
            return container.get(namespacedKey, PersistentDataType.LONG);
        } else if (container.has(namespacedKey, PersistentDataType.FLOAT)) {
            return container.get(namespacedKey, PersistentDataType.FLOAT);
        } else if (container.has(namespacedKey, PersistentDataType.BYTE)) {
            return container.get(namespacedKey, PersistentDataType.BYTE);
        }

        return null;
    }

    /**
     * Applies enchantments to an ItemStack.
     * 
     * @param item The item to enchant
     * @param enchantments Map of enchantments to levels
     * @return The modified ItemStack
     */
    public ItemStack applyEnchantments(ItemStack item, Map<Enchantment, Integer> enchantments) {
        if (item == null || enchantments == null || enchantments.isEmpty()) {
            return item;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            logger.warning("Cannot apply enchantments: item has no meta");
            return item;
        }

        for (Map.Entry<Enchantment, Integer> entry : enchantments.entrySet()) {
            try {
                meta.addEnchant(entry.getKey(), entry.getValue(), true); // true = ignore level restrictions
            } catch (Exception e) {
                logger.warning("Failed to apply enchantment " + entry.getKey().getKey() + ": " + e.getMessage());
            }
        }

        item.setItemMeta(meta);
        return item;
    }

    // -------------------------------------------------------------------------
    // Private helper methods
    // -------------------------------------------------------------------------

    private void applyValue(PersistentDataContainer container, NamespacedKey key, Object value) {
        if (value instanceof String) {
            container.set(key, PersistentDataType.STRING, (String) value);
        } else if (value instanceof Integer) {
            container.set(key, PersistentDataType.INTEGER, (Integer) value);
        } else if (value instanceof Double) {
            container.set(key, PersistentDataType.DOUBLE, (Double) value);
        } else if (value instanceof Boolean) {
            container.set(key, PersistentDataType.BYTE, (byte) ((Boolean) value ? 1 : 0));
        } else if (value instanceof Long) {
            container.set(key, PersistentDataType.LONG, (Long) value);
        } else if (value instanceof Float) {
            container.set(key, PersistentDataType.FLOAT, (Float) value);
        } else if (value instanceof Byte) {
            container.set(key, PersistentDataType.BYTE, (Byte) value);
        } else {
            // Try to convert to string as fallback
            container.set(key, PersistentDataType.STRING, String.valueOf(value));
        }
    }

    private boolean checkValue(PersistentDataContainer container, NamespacedKey key, Object expectedValue) {
        if (expectedValue instanceof String) {
            if (!container.has(key, PersistentDataType.STRING)) return false;
            String actual = container.get(key, PersistentDataType.STRING);
            return expectedValue.equals(actual);
        } else if (expectedValue instanceof Integer) {
            if (!container.has(key, PersistentDataType.INTEGER)) return false;
            Integer actual = container.get(key, PersistentDataType.INTEGER);
            return expectedValue.equals(actual);
        } else if (expectedValue instanceof Double) {
            if (!container.has(key, PersistentDataType.DOUBLE)) return false;
            Double actual = container.get(key, PersistentDataType.DOUBLE);
            return expectedValue.equals(actual);
        } else if (expectedValue instanceof Boolean) {
            if (!container.has(key, PersistentDataType.BYTE)) return false;
            Byte actual = container.get(key, PersistentDataType.BYTE);
            return (byte) ((Boolean) expectedValue ? 1 : 0) == actual;
        } else if (expectedValue instanceof Long) {
            if (!container.has(key, PersistentDataType.LONG)) return false;
            Long actual = container.get(key, PersistentDataType.LONG);
            return expectedValue.equals(actual);
        } else if (expectedValue instanceof Float) {
            if (!container.has(key, PersistentDataType.FLOAT)) return false;
            Float actual = container.get(key, PersistentDataType.FLOAT);
            return expectedValue.equals(actual);
        } else if (expectedValue instanceof Byte) {
            if (!container.has(key, PersistentDataType.BYTE)) return false;
            Byte actual = container.get(key, PersistentDataType.BYTE);
            return expectedValue.equals(actual);
        } else {
            // Try string comparison as fallback
            if (!container.has(key, PersistentDataType.STRING)) return false;
            String actual = container.get(key, PersistentDataType.STRING);
            return String.valueOf(expectedValue).equals(actual);
        }
    }
}
