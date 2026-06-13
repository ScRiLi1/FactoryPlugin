package com.factory.impl;

import com.factory.FactoryPlugin;
import com.factory.api.FactoryProduct;
import com.factory.api.SlotState;
import org.bukkit.inventory.ItemStack;

/**
 * Represents one slot in a factory menu.
 * Uses wall-clock time (ms) instead of server ticks so state survives restarts.
 */
public class ProductionSlot {

    private final FactoryProduct product;
    private final int inventorySlot; // physical position within a page (0–44), -1 = auto
    private final int page;           // which page this fixed slot is on (0+), only used if inventorySlot >= 0
    private final boolean exclusiveProduction;
    private final String slotId;
    private final boolean requiresResearch;

    private SlotState state = SlotState.IDLE;
    private long startTimeMs = -1;
    
    // Кешированный флаг тестового режима
    private static Boolean testModeCache = null;

    public ProductionSlot(FactoryProduct product, int inventorySlot, int page, boolean exclusiveProduction,
                          String slotId, boolean requiresResearch) {
        this.product = product;
        this.inventorySlot = inventorySlot;
        this.page = page;
        this.exclusiveProduction = exclusiveProduction;
        this.slotId = slotId;
        this.requiresResearch = requiresResearch;
    }

    public FactoryProduct getProduct()     { return product; }
    public int getInventorySlot()          { return inventorySlot; }
    public int getPage()                   { return page; }
    public SlotState getState()            { return state; }
    public boolean isExclusiveProduction() { return exclusiveProduction; }
    public boolean isLocked()              { return state == SlotState.LOCKED; }
    public long getStartTimeMs()           { return startTimeMs; }
    public String getSlotId()              { return slotId; }
    public boolean isRequiresResearch()    { return requiresResearch; }

    public void setLocked(boolean locked) {
        if (locked) {
            state = SlotState.LOCKED;
        } else {
            state = SlotState.IDLE;
            startTimeMs = -1;
        }
    }

    /** Start production, recording wall-clock start time. */
    public void startProduction() {
        // Тестовый режим: мгновенное завершение производства
        if (isTestMode()) {
            this.startTimeMs = System.currentTimeMillis();
            this.state = SlotState.READY;
            return;
        }
        
        this.startTimeMs = System.currentTimeMillis();
        long durationMs = product.getProductionTicks() * 50L;
        this.state = durationMs == 0 ? SlotState.READY : SlotState.IN_PROGRESS;
    }
    
    /** Check if test mode is enabled */
    private boolean isTestMode() {
        if (testModeCache == null) {
            var plugin = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
            if (plugin instanceof FactoryPlugin fp) {
                testModeCache = fp.getConfig().getBoolean("test-mode.enabled", false);
            } else {
                testModeCache = false;
            }
        }
        return testModeCache;
    }
    
    /** Refresh test mode cache (called on config reload) */
    public static void refreshTestMode() {
        testModeCache = null;
    }

    /** Cancel production. Resets slot to IDLE without giving result. */
    public void cancelProduction() {
        this.state = SlotState.IDLE;
        this.startTimeMs = -1;
    }

    /** Restore production from a saved start time (used on server reload). */
    public void restoreProduction(long savedStartMs) {
        this.startTimeMs = savedStartMs;
        long durationMs = product.getProductionTicks() * 50L; // ticks → ms
        if (System.currentTimeMillis() - savedStartMs >= durationMs) {
            this.state = SlotState.READY;
        } else {
            this.state = SlotState.IN_PROGRESS;
        }
    }

    /** Called every second by the tick task. Transitions IN_PROGRESS → READY when done. */
    public boolean tick() {
        if (state != SlotState.IN_PROGRESS) return false;
        long durationMs = product.getProductionTicks() * 50L;
        if (System.currentTimeMillis() - startTimeMs >= durationMs) {
            state = SlotState.READY;
            return true; // just became READY
        }
        return false;
    }

    /** Collect the product. Resets slot to IDLE. Applies NBT tags and enchantments if provided. */
    public ItemStack collect(com.factory.util.NBTUtil nbtUtil) {
        state = SlotState.IDLE;
        startTimeMs = -1;
        ItemStack result = product.getResult();
        
        // Apply NBT tags to result if present
        if (nbtUtil != null && product.getResultNBT() != null && !product.getResultNBT().isEmpty()) {
            result = nbtUtil.applyNBT(result, product.getResultNBT());
        }
        
        // Apply enchantments to result if present
        if (nbtUtil != null && product.hasEnchantments()) {
            result = nbtUtil.applyEnchantments(result, product.getEnchantments());
        }
        
        return result;
    }
    
    /** Collect the product without NBT support (backward compatibility). */
    public ItemStack collect() {
        return collect(null);
    }

    /** Remaining milliseconds until production is done. */
    public long getRemainingMs() {
        if (state != SlotState.IN_PROGRESS) return 0;
        long durationMs = product.getProductionTicks() * 50L;
        return Math.max(0, durationMs - (System.currentTimeMillis() - startTimeMs));
    }

    /** Progress 0.0 → 1.0 */
    public float getProgress() {
        if (state != SlotState.IN_PROGRESS) return 0f;
        long durationMs = product.getProductionTicks() * 50L;
        return Math.min(1f, (float)(System.currentTimeMillis() - startTimeMs) / durationMs);
    }
}
