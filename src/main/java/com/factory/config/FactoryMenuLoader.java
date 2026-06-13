package com.factory.config;

import com.factory.api.FactoryProduct;
import com.factory.impl.ProductionSlot;
import com.factory.impl.SimpleFactoryMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Loads all *.yml files from the plugin's menus/ folder
 * and converts them into SimpleFactoryMenu instances.
 */
public class FactoryMenuLoader {

    private final File menusDir;
    private final Logger logger;

    public FactoryMenuLoader(File pluginDataFolder, Logger logger) {
        this.menusDir = new File(pluginDataFolder, "menus");
        this.logger = logger;
    }

    /** Reads every *.yml in menus/ and returns a map of id → menu. */
    public Map<String, SimpleFactoryMenu> loadAll() {
        Map<String, SimpleFactoryMenu> result = new HashMap<>();

        if (!menusDir.exists()) {
            logger.warning("menus/ folder not found, no menus loaded.");
            return result;
        }

        File[] files = menusDir.listFiles((d, name) -> name.endsWith(".yml"));
        if (files == null) return result;

        for (File file : files) {
            try {
                YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
                String id = cfg.getString("id", file.getName().replace(".yml", ""));
                SimpleFactoryMenu menu = fromConfig(id, cfg);
                result.put(id, menu);
                logger.info("Loaded factory menu: " + id);
            } catch (Exception e) {
                logger.severe("Failed to load menu from " + file.getName() + ": " + e.getMessage());
            }
        }

        new MenuConfigValidator(logger).validateAll(result);
        return result;
    }

    // -------------------------------------------------------------------------

    private SimpleFactoryMenu fromConfig(String id, ConfigurationSection cfg) {
        String title = cfg.getString("title", id);
        int size = cfg.getInt("size", 27);
        String type = cfg.getString("type", "generic"); // тип завода

        List<ProductionSlot> slots = new ArrayList<>();
        ConfigurationSection slotsSection = cfg.getConfigurationSection("slots");
        if (slotsSection != null) {
            for (String key : slotsSection.getKeys(false)) {
                ConfigurationSection slotCfg = slotsSection.getConfigurationSection(key);
                if (slotCfg == null) continue;
                slots.add(slotFromConfig(key, slotCfg)); // key = slotId
            }
        }

        return new SimpleFactoryMenu(title, size, slots, id, type);
    }

    private ProductionSlot slotFromConfig(String slotId, ConfigurationSection cfg) {
        int inventorySlot = cfg.getInt("inventorySlot", -1);
        int page = cfg.getInt("page", 0);
        boolean exclusive = cfg.getBoolean("exclusiveProduction", false);
        boolean requiresResearch = cfg.getBoolean("requires-research", false);
        FactoryProduct product = productFromConfig(cfg.getConfigurationSection("product"));
        return new ProductionSlot(product, inventorySlot, page, exclusive, slotId, requiresResearch);
    }

    private FactoryProduct productFromConfig(ConfigurationSection cfg) {
        String id = cfg.getString("internalId", cfg.getString("id", "unknown"));
        String name = cfg.getString("name", id);
        long ticks = parseDuration(cfg.getString("productionTime", "0s"));

        // ingredients: list of maps [{material: X, amount: Y, nbt: {...}}, ...]
        List<ItemStack> ingredients = new ArrayList<>();
        List<Map<String, Object>> ingredientsNBT = new ArrayList<>();
        List<Map<?, ?>> ingList = cfg.getMapList("ingredients");
        for (Map<?, ?> map : ingList) {
            String mat = (String) map.get("material");
            int amount = map.containsKey("amount") ? (int) map.get("amount") : 1;
            Material material = Material.matchMaterial(mat != null ? mat : "");
            if (material == null) {
                logger.warning("Unknown ingredient material: " + mat);
                continue;
            }
            ingredients.add(new ItemStack(material, amount));
            
            // Extract NBT tags for this ingredient
            @SuppressWarnings("unchecked")
            Map<String, Object> nbtMap = map.containsKey("nbt") ? (Map<String, Object>) map.get("nbt") : null;
            ingredientsNBT.add(nbtMap != null ? nbtMap : new HashMap<>());
        }

        List<String> description = cfg.getStringList("description");
        double price = cfg.getDouble("price", 0.0);

        // Parse result - can be either item config section or command string
        ConfigurationSection resultCfg = cfg.getConfigurationSection("result");
        String resultCommand = null;
        ItemStack result = null;
        Map<String, Object> resultNBT = null;
        Map<Enchantment, Integer> enchantments = null;
        
        if (resultCfg != null) {
            // result is a config section (item with properties)
            result = itemFromConfig(resultCfg, null, null);
            if (resultCfg.contains("nbt")) {
                resultNBT = resultCfg.getConfigurationSection("nbt").getValues(false);
            }
            // Parse enchantments
            if (resultCfg.contains("enchantments")) {
                enchantments = parseEnchantments(resultCfg.getConfigurationSection("enchantments"));
            }
            // Check for command in result section
            resultCommand = resultCfg.getString("command", null);
        } else {
            // result might be a simple string (material name or command)
            String resultStr = cfg.getString("result", "STONE");
            if (resultStr.startsWith("/")) {
                // It's a command
                resultCommand = resultStr.substring(1); // remove leading /
                result = new ItemStack(Material.STONE); // placeholder icon
            } else {
                // It's a material name
                Material mat = Material.matchMaterial(resultStr);
                if (mat != null) {
                    result = new ItemStack(mat, 1);
                } else {
                    logger.warning("Unknown result material: " + resultStr + ", falling back to STONE.");
                    result = new ItemStack(Material.STONE);
                }
            }
        }
        
        // Parse dscombat vehicle preset (optional, for backward compatibility)
        String entityPreset = resultCfg != null ? resultCfg.getString("entity_preset", null) : null;
        
        // If entityPreset is set but no command, auto-generate givevehicle command
        if (entityPreset != null && !entityPreset.isBlank() && (resultCommand == null || resultCommand.isBlank())) {
            resultCommand = "givevehicle " + entityPreset + " %player%";
        }

        // Timer icon text (clock material is always used; only name/lore are configurable)
        ConfigurationSection timerCfg = cfg.getConfigurationSection("timerIcon");
        String timerName = timerCfg != null ? timerCfg.getString("name", "§eПроизводство... §7%percent%")
                                            : "§eПроизводство... §7%percent%";
        String timerLore = timerCfg != null ? timerCfg.getString("lore", "§7%progress% §e%time%")
                                            : "§7%progress% §e%time%";

        return new FactoryProduct(id, name, timerName, timerLore, result, ticks, 
                                  ingredients, description, price, resultNBT, ingredientsNBT, entityPreset, resultCommand, enchantments);
    }

    /**
     * Builds an ItemStack from config.
     * name and lore are stored as-is (placeholders resolved at render time).
     */
    private ItemStack itemFromConfig(ConfigurationSection cfg,
                                     List<String> description,
                                     List<ItemStack> ingredients) {
        if (cfg == null) return new ItemStack(Material.STONE);

        Material material = Material.matchMaterial(cfg.getString("material", "STONE"));
        if (material == null) {
            logger.warning("Unknown material: " + cfg.getString("material") + ", falling back to STONE.");
            material = Material.STONE;
        }

        ItemStack item = new ItemStack(material, cfg.getInt("amount", 1));
        String name = cfg.getString("name");

        List<Component> lore = new ArrayList<>();

        String staticLore = cfg.getString("lore");
        if (staticLore != null) lore.add(Component.text(staticLore));

        if (description != null && !description.isEmpty()) {
            if (!lore.isEmpty()) lore.add(Component.empty());
            for (String line : description) lore.add(Component.text(line));
        }

        if (name != null || !lore.isEmpty()) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                if (name != null) meta.displayName(Component.text(name));
                if (!lore.isEmpty()) meta.lore(lore);
                item.setItemMeta(meta);
            }
        }

        return item;
    }

    /**
     * Parses a human-readable duration string into ticks.
     * Supports: "30s", "5m", "2h", "1h30m20s", or plain number (treated as seconds).
     */
    static long parseDuration(String input) {
        if (input == null || input.isBlank() || input.trim().equals("0s") || input.trim().equals("0")) return 0L;
        if (input.matches("\\d+")) return Long.parseLong(input) * 20L;

        long totalSeconds = 0;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(\\d+)([hms])")
                .matcher(input.toLowerCase());

        while (m.find()) {
            long value = Long.parseLong(m.group(1));
            totalSeconds += switch (m.group(2)) {
                case "h" -> value * 3600;
                case "m" -> value * 60;
                default  -> value;
            };
        }

        return totalSeconds * 20L;
    }

    /**
     * Parses enchantments from config section.
     * Supports both formats:
     * 1. List of maps: [{enchantment: "SHARPNESS", level: 5}, ...]
     * 2. Direct section: {SHARPNESS: 5, UNBREAKING: 3}
     */
    private Map<Enchantment, Integer> parseEnchantments(ConfigurationSection section) {
        Map<Enchantment, Integer> result = new HashMap<>();
        if (section == null) return result;

        // Try direct format first (SHARPNESS: 5)
        for (String key : section.getKeys(false)) {
            if (section.isInt(key)) {
                Enchantment ench = getEnchantment(key);
                if (ench != null) {
                    result.put(ench, section.getInt(key));
                } else {
                    logger.warning("Unknown enchantment: " + key);
                }
            }
        }

        return result;
    }

    /**
     * Gets enchantment by name (supports both namespaced and simple names).
     */
    private Enchantment getEnchantment(String name) {
        // Try direct name (e.g., "SHARPNESS")
        try {
            return Enchantment.getByKey(NamespacedKey.minecraft(name.toLowerCase()));
        } catch (Exception e) {
            // Try uppercase
            try {
                return Enchantment.getByName(name.toUpperCase());
            } catch (Exception e2) {
                return null;
            }
        }
    }
}
