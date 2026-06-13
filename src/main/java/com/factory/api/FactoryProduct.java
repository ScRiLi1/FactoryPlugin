package com.factory.api;

import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import java.util.List;
import java.util.Map;
import java.util.Collections;

/**
 * Describes a single factory product.
 *
 * internalId — used internally for keys, logs, state saving (e.g. "iron_sword")
 * name       — display name shown in messages and placeholders (e.g. "Железный меч")
 */
public class FactoryProduct {

    private final String internalId;
    private final String name;
    private final String timerName; // display name for the clock icon (IN_PROGRESS state)
    private final String timerLore; // lore line for the clock icon (supports %time%, %progress%, %percent%)
    private final ItemStack result;
    private final long productionTicks;
    private final List<ItemStack> ingredients;
    private final List<String> description;
    private final double price;
    private final Map<String, Object> resultNBT; // NBT tags for result item
    private final List<Map<String, Object>> ingredientsNBT; // NBT tags for each ingredient
    private final String entityPreset; // dscombat vehicle preset id, null if not a vehicle
    private final String resultCommand; // command to execute instead of giving item (supports %player% placeholder)
    private final Map<Enchantment, Integer> enchantments; // enchantments for result item

    public FactoryProduct(String internalId,
                          String name,
                          String timerName,
                          String timerLore,
                          ItemStack result,
                          long productionTicks,
                          List<ItemStack> ingredients,
                          List<String> description,
                          double price,
                          Map<String, Object> resultNBT,
                          List<Map<String, Object>> ingredientsNBT,
                          String entityPreset,
                          String resultCommand,
                          Map<Enchantment, Integer> enchantments) {
        this.internalId = internalId;
        this.name = name;
        this.timerName = timerName;
        this.timerLore = timerLore;
        this.result = result;
        this.productionTicks = productionTicks;
        this.ingredients = ingredients;
        this.description = description;
        this.price = price;
        this.resultNBT = resultNBT != null ? resultNBT : Collections.emptyMap();
        this.ingredientsNBT = ingredientsNBT != null ? ingredientsNBT : Collections.emptyList();
        this.entityPreset = entityPreset;
        this.resultCommand = resultCommand;
        this.enchantments = enchantments != null ? enchantments : Collections.emptyMap();
    }

    // Backward compatibility constructor without enchantments
    public FactoryProduct(String internalId,
                          String name,
                          String timerName,
                          String timerLore,
                          ItemStack result,
                          long productionTicks,
                          List<ItemStack> ingredients,
                          List<String> description,
                          double price,
                          Map<String, Object> resultNBT,
                          List<Map<String, Object>> ingredientsNBT,
                          String entityPreset,
                          String resultCommand) {
        this(internalId, name, timerName, timerLore, result, productionTicks, 
             ingredients, description, price, resultNBT, ingredientsNBT, entityPreset, resultCommand, null);
    }

    // Backward compatibility constructor without NBT
    public FactoryProduct(String internalId,
                          String name,
                          String timerName,
                          String timerLore,
                          ItemStack result,
                          long productionTicks,
                          List<ItemStack> ingredients,
                          List<String> description,
                          double price) {
        this(internalId, name, timerName, timerLore, result, productionTicks, 
             ingredients, description, price, null, null, null, null, null);
    }

    // Backward compatibility constructor with NBT but without entityPreset
    public FactoryProduct(String internalId,
                          String name,
                          String timerName,
                          String timerLore,
                          ItemStack result,
                          long productionTicks,
                          List<ItemStack> ingredients,
                          List<String> description,
                          double price,
                          Map<String, Object> resultNBT,
                          List<Map<String, Object>> ingredientsNBT) {
        this(internalId, name, timerName, timerLore, result, productionTicks,
             ingredients, description, price, resultNBT, ingredientsNBT, null, null, null);
    }

    // Backward compatibility constructor with entityPreset but without resultCommand
    public FactoryProduct(String internalId,
                          String name,
                          String timerName,
                          String timerLore,
                          ItemStack result,
                          long productionTicks,
                          List<ItemStack> ingredients,
                          List<String> description,
                          double price,
                          Map<String, Object> resultNBT,
                          List<Map<String, Object>> ingredientsNBT,
                          String entityPreset) {
        this(internalId, name, timerName, timerLore, result, productionTicks,
             ingredients, description, price, resultNBT, ingredientsNBT, entityPreset, null, null);
    }

    /** Internal identifier — used for keys, logs, state. */
    public String getId() { return internalId; }

    /** Display name — shown in messages and %product% placeholder. */
    public String getName() { return name; }

    /** Display name for the clock (timer) icon. May contain %percent%, %time%, %product%, %player%. */
    public String getTimerName() { return timerName; }

    /** Lore line for the clock (timer) icon. May contain %progress%, %time%, %percent%. */
    public String getTimerLore() { return timerLore; }

    public ItemStack getResult() { return result.clone(); }
    public long getProductionTicks() { return productionTicks; }
    public List<ItemStack> getIngredients() { return ingredients; }
    public List<String> getDescription() { return description; }
    public double getPrice() { return price; }
    
    /** Returns NBT tags for the result item. Empty map if none. */
    public Map<String, Object> getResultNBT() { return resultNBT; }
    
    /** Returns NBT tags for ingredients. Empty list if none. */
    public List<Map<String, Object>> getIngredientsNBT() { return ingredientsNBT; }

    /** Returns dscombat vehicle preset id, or null if this product is not a vehicle. */
    public String getEntityPreset() { return entityPreset; }

    /** Returns true if this product spawns a dscombat vehicle instead of giving an item. */
    public boolean isVehicle() { return entityPreset != null && !entityPreset.isBlank(); }

    /** Returns command to execute instead of giving item, or null if item should be given normally. */
    public String getResultCommand() { return resultCommand; }

    /** Returns true if this product executes a command instead of giving an item. */
    public boolean hasResultCommand() { return resultCommand != null && !resultCommand.isBlank(); }

    /** Returns enchantments for the result item. Empty map if none. */
    public Map<Enchantment, Integer> getEnchantments() { return enchantments; }

    /** Returns true if this product has enchantments. */
    public boolean hasEnchantments() { return enchantments != null && !enchantments.isEmpty(); }
}
