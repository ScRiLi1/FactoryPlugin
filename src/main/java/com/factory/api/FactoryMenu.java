package com.factory.api;

import com.factory.impl.ProductionSlot;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.List;

/**
 * Abstract base for all factory menus.
 * Extend this class to create custom factory GUIs.
 *
 * Subclasses must provide:
 *  - a title
 *  - the list of production slots (with their products and inventory positions)
 *  - the inventory size
 *
 * The base class handles:
 *  - rendering icons based on slot state
 *  - click handling (start, collect, lock/unlock)
 *  - lock-all / unlock-all logic
 */
public abstract class FactoryMenu {

    /**
     * @return the title shown in the inventory GUI
     */
    public abstract String getTitle();

    /**
     * @return inventory size (must be a multiple of 9)
     */
    public abstract int getSize();

    /**
     * @return the list of production slots for this menu
     */
    public abstract List<ProductionSlot> getSlots();

    /**
     * Called when a player opens this menu.
     * Build and return the Bukkit Inventory to show.
     */
    public abstract Inventory buildInventory(Player player);

    /**
     * Called when a player clicks a slot in this menu.
     * Return true if the event should be cancelled (almost always yes).
     */
    public abstract boolean handleClick(Player player, int rawSlot, boolean isRightClick);

    /**
     * Lock or unlock all slots at once.
     */
    public void setAllLocked(boolean locked) {
        for (ProductionSlot slot : getSlots()) {
            slot.setLocked(locked);
        }
    }

    /**
     * Refresh the inventory view for a player (re-render icons).
     */
    public abstract void refresh(Player player);
}
