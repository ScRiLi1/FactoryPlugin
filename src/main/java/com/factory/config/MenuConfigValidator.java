package com.factory.config;

import com.factory.impl.ProductionSlot;
import com.factory.impl.SimpleFactoryMenu;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Validates loaded menus and logs warnings/errors.
 * Called after FactoryMenuLoader.loadAll().
 */
public class MenuConfigValidator {

    private final Logger logger;

    public MenuConfigValidator(Logger logger) {
        this.logger = logger;
    }

    /** Validates all loaded menus. Returns total number of issues found. */
    public int validateAll(Map<String, SimpleFactoryMenu> menus) {
        int total = 0;
        for (Map.Entry<String, SimpleFactoryMenu> entry : menus.entrySet()) {
            total += validate(entry.getKey(), entry.getValue());
        }
        if (total == 0) {
            logger.info("Menu validation passed — no issues found.");
        } else {
            logger.warning("Menu validation finished with " + total + " issue(s). Check warnings above.");
        }
        return total;
    }

    private int validate(String menuId, SimpleFactoryMenu menu) {
        List<String> issues = new ArrayList<>();

        // 1. No slots defined
        if (menu.getSlots().isEmpty()) {
            issues.add("no slots defined");
        }

        // 2. Slot-level checks
        Set<String> usedIds = new HashSet<>();
        for (ProductionSlot slot : menu.getSlots()) {
            String slotCtx = "slot[" + slot.getSlotId() + "]";

            // Duplicate slotId
            if (!usedIds.add(slot.getSlotId())) {
                issues.add(slotCtx + " duplicate slotId — overlaps with another slot");
            }

            // No ingredients
            if (slot.getProduct().getIngredients().isEmpty()) {
                issues.add(slotCtx + " product '" + slot.getProduct().getId() + "' has no ingredients");
            }

            // Production time zero or negative
            if (slot.getProduct().getProductionTicks() <= 0) {
                issues.add(slotCtx + " product '" + slot.getProduct().getId() + "' has invalid productionTime");
            }

            // Negative price
            if (slot.getProduct().getPrice() < 0) {
                issues.add(slotCtx + " product '" + slot.getProduct().getId() + "' has negative price");
            }
        }

        // Log all issues for this menu
        for (String issue : issues) {
            logger.warning("[Menu: " + menuId + "] " + issue);
        }

        return issues.size();
    }
}
