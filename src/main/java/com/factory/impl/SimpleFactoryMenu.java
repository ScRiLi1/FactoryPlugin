package com.factory.impl;

import com.factory.api.FactoryMenu;
import com.factory.api.SlotState;
import com.factory.economy.EconomyManager;
import com.factory.event.ProductionCancelEvent;
import com.factory.event.ProductionCollectEvent;
import com.factory.event.ProductionStartEvent;
import com.factory.notification.NationNotifier;
import com.factory.util.PlaceholderResolver;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class SimpleFactoryMenu extends FactoryMenu {

    /** Slots per page (first 5 rows of a 6-row inventory). */
    public static final int PAGE_SIZE = 45;
    /** Physical slot index of the "previous page" button. */
    public static final int SLOT_PREV = 45;
    /** Physical slot index of the "next page" button. */
    public static final int SLOT_NEXT = 53;
    /** Inventory size when pagination is active (6 rows). */
    private static final int PAGED_SIZE = 54;

    private final String title;
    private final List<ProductionSlot> slots;
    private final String templateId; // id шаблона (имя файла без .yml)
    private final String type;       // тип завода (например "tank_factory")

    private Map<UUID, Inventory> openInventories = new HashMap<>();
    /** Current page per player (0-based). */
    private final Map<UUID, Integer> playerPages = new HashMap<>();

    // menuId:slotIndex → player UUID (who started production)
    private Map<String, UUID> menuOwners;
    private String menuId;
    private EconomyManager economy;
    private com.factory.unlock.UnlockManager unlockManager;
    private com.factory.util.NBTUtil nbtUtil;
    private NationNotifier notifier;

    public SimpleFactoryMenu(String title, int size, List<ProductionSlot> slots, String templateId, String type) {
        this.title = title;
        // size from config is ignored — always 54 when paged, kept for API compat
        this.slots = slots;
        this.templateId = templateId;
        this.type = type;
    }

    public void init(String menuId, Map<String, UUID> menuOwners, EconomyManager economy,
                     com.factory.unlock.UnlockManager unlockManager,
                     com.factory.util.NBTUtil nbtUtil) {
        this.menuId = menuId;
        this.menuOwners = menuOwners;
        this.economy = economy;
        this.unlockManager = unlockManager;
        this.nbtUtil = nbtUtil;
        // Инициализируем notifier
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            this.notifier = new NationNotifier(fp.getLogger());
            fp.getLogger().info("[FactoryPlugin] SimpleFactoryMenu.init: menuId=" + menuId + ", templateId=" + templateId + ", slots=" + slots.size() + ", unlockManager=" + (unlockManager != null ? "present" : "null"));
        }
    }

    public SimpleFactoryMenu newInstance(String instanceId, Map<String, UUID> menuOwners,
                                         EconomyManager economy,
                                         com.factory.unlock.UnlockManager unlockManager,
                                         com.factory.util.NBTUtil nbtUtil) {
        List<ProductionSlot> freshSlots = new ArrayList<>();
        for (ProductionSlot s : slots) {
            freshSlots.add(new ProductionSlot(s.getProduct(), s.getInventorySlot(), s.getPage(),
                    s.isExclusiveProduction(), s.getSlotId(), s.isRequiresResearch()));
        }
        SimpleFactoryMenu instance = new SimpleFactoryMenu(title, PAGED_SIZE, freshSlots, templateId, type);
        instance.init(instanceId, menuOwners, economy, unlockManager, nbtUtil);
        return instance;
    }

    public String getTemplateId() { return templateId; }
    public String getType()       { return type; }

    @Override public String getTitle() { return title; }
    @Override public int getSize()     { return PAGED_SIZE; }
    @Override public List<ProductionSlot> getSlots() { return slots; }

    // -------------------------------------------------------------------------
    // Build & open
    // -------------------------------------------------------------------------

    @Override
    public Inventory buildInventory(Player player) {
        playerPages.putIfAbsent(player.getUniqueId(), 0);
        Inventory inv = Bukkit.createInventory(null, PAGED_SIZE, Component.text(title));
        populateSlots(inv, player);
        openInventories.put(player.getUniqueId(), inv);
        // Логирование через FactoryPlugin
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            fp.getLogger().info("[FactoryPlugin] buildInventory: player=" + player.getName() + ", templateId=" + templateId + ", slots=" + slots.size());
        }
        return inv;
    }

    @Override
    public void refresh(Player player) {
        Inventory inv = openInventories.get(player.getUniqueId());
        if (inv == null) return;
        populateSlots(inv, player);
    }

    public void unregister(Player player) {
        openInventories.remove(player.getUniqueId());
        playerPages.remove(player.getUniqueId());
    }

    // -------------------------------------------------------------------------
    // Click handling
    // -------------------------------------------------------------------------

    @Override
    public boolean handleClick(Player player, int rawSlot, boolean isRightClick) {
        // --- Pagination buttons (bottom row) ---
        if (rawSlot == SLOT_PREV) {
            int page = playerPages.getOrDefault(player.getUniqueId(), 0);
            if (page > 0) {
                playerPages.put(player.getUniqueId(), page - 1);
                refresh(player);
            }
            return true;
        }
        if (rawSlot == SLOT_NEXT) {
            int page = playerPages.getOrDefault(player.getUniqueId(), 0);
            
            // Calculate max page (same logic as populateSlots)
            int maxPage = 0;
            for (ProductionSlot slot : slots) {
                if (slot.getInventorySlot() >= 0) {
                    maxPage = Math.max(maxPage, slot.getPage());
                }
            }
            int totalAuto = (int) slots.stream().filter(s -> s.getInventorySlot() < 0).count();
            if (totalAuto > 0) {
                maxPage = Math.max(maxPage, (totalAuto - 1) / PAGE_SIZE);
            }
            
            if (page < maxPage) {
                playerPages.put(player.getUniqueId(), page + 1);
                refresh(player);
            }
            return true;
        }
        // Ignore other bottom-row slots (46–52)
        if (rawSlot >= PAGE_SIZE) return true;

        // Map physical slot → ProductionSlot considering page and fixed/auto positions
        int page = playerPages.getOrDefault(player.getUniqueId(), 0);
        ProductionSlot slot = getSlotAtPhysical(rawSlot, page);
        if (slot == null) return true;

        switch (slot.getState()) {
            case IDLE -> {
                if (slot.isLocked()) return true;

                // Проверяем разблокировку через TechNode
                if (unlockManager != null && slot.isRequiresResearch()) {
                    String nation = getNationOf(player);
                    if (nation != null) {
                        boolean unlocked = unlockManager.isUnlocked(nation, templateId, slot.getSlotId());
                        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
                        if (fp != null) {
                            fp.getLogger().info("[FactoryPlugin] handleClick: slot=" + slot.getSlotId() + ", nation=" + nation + ", unlocked=" + unlocked);
                        }
                        if (!unlocked) {
                            player.sendMessage("§c🔒 Сначала исследуйте эту технологию в TechNode.");
                            return true;
                        }
                    }
                }

                if (!hasIngredients(player, slot.getProduct())) {
                    player.sendMessage("§cНедостаточно ресурсов для производства §e"
                            + slot.getProduct().getName() + "§c!");
                    return true;
                }

                double price = slot.getProduct().getPrice() * getFactoryCostMultiplier(player);
                if (economy != null && economy.isEnabled() && !economy.has(player, price)) {
                    player.sendMessage("§cНедостаточно денег! Нужно §e"
                            + economy.format(price) + "§c.");
                    return true;
                }

                consumeIngredients(player, slot.getProduct());
                if (economy != null && economy.isEnabled()) economy.withdraw(player, price);
                slot.startProduction();

                // Воспроизводим звук начала производства
                if (notifier != null) {
                    notifier.notifyProductionStart(player, slot.getProduct().getName());
                }

                Bukkit.getPluginManager().callEvent(
                        new ProductionStartEvent(player, slot, menuId, price));

                // Track who started this slot
                if (menuOwners != null && menuId != null) {
                    menuOwners.put(menuId + ":" + slot.getSlotId(), player.getUniqueId());
                }

                if (slot.isExclusiveProduction()) lockOthers(slot);
                refresh(player);
            }
            case IN_PROGRESS -> {
                // Right-click on IN_PROGRESS = cancel production, return ingredients
                if (isRightClick) {
                    returnIngredients(player, slot.getProduct());
                    slot.cancelProduction();

                    // Воспроизводим звук отмены производства
                    if (notifier != null) {
                        notifier.notifyProductionCancel(player);
                    }

                    if (menuOwners != null && menuId != null) {
                        menuOwners.remove(menuId + ":" + slot.getSlotId());
                    }

                    if (slot.isExclusiveProduction()) unlockAll();
                    Bukkit.getPluginManager().callEvent(
                            new ProductionCancelEvent(player, slot, menuId));
                    player.sendMessage("§eПроизводство §f" + slot.getProduct().getName()
                            + " §eотменено. Ресурсы возвращены.");
                    refresh(player);
                }
            }
            case READY -> {
                ItemStack result = slot.collect(nbtUtil);

                // Воспроизводим звук сбора товара
                if (notifier != null) {
                    notifier.notifyProductionCollect(player, slot.getProduct().getName());
                }

                // Execute command if present (supports %player% placeholder)
                if (slot.getProduct().hasResultCommand()) {
                    String cmd = slot.getProduct().getResultCommand().replace("%player%", player.getName());
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                    player.sendMessage("§aВыполнена команда для §e" + slot.getProduct().getName());
                }
                
                // Also give the item (unless it's a vehicle with entityPreset - backward compatibility)
                if (!slot.getProduct().isVehicle() || !slot.getProduct().hasResultCommand()) {
                    giveOrDrop(player, result);
                }

                if (menuOwners != null && menuId != null) {
                    menuOwners.remove(menuId + ":" + slot.getSlotId());
                }

                Bukkit.getPluginManager().callEvent(
                        new ProductionCollectEvent(player, slot, menuId));

                if (slot.isExclusiveProduction()) unlockAll();
                refresh(player);
            }
            default -> { /* LOCKED */ }
        }
        return true;
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private void populateSlots(Inventory inv, Player player) {
        // Clear all slots first
        inv.clear();

        int page = playerPages.getOrDefault(player.getUniqueId(), 0);
        String nation = getNationOf(player);
        
        // Логирование через FactoryPlugin
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            fp.getLogger().info("[FactoryPlugin] populateSlots: player=" + player.getName() + ", templateId=" + templateId + ", page=" + page + ", nation=" + nation);
        }

        // Determine which slots belong to this page.
        // Fixed slots (inventorySlot >= 0) are placed on their specified page.
        // Auto slots (inventorySlot < 0) fill sequentially across pages.
        boolean[] occupied = new boolean[PAGE_SIZE];

        // First pass: place fixed-position slots for this page
        for (ProductionSlot slot : slots) {
            int pos = slot.getInventorySlot();
            if (pos < 0) continue; // auto-positioned, handled below
            if (slot.getPage() != page) continue; // different page
            if (pos >= PAGE_SIZE) continue;
            occupied[pos] = true;
            placeSlot(inv, slot, pos, nation, player);
        }

        // Second pass: auto-position slots (inventorySlot < 0) across pages
        int autoIndex = 0; // global counter for auto slots
        for (ProductionSlot slot : slots) {
            if (slot.getInventorySlot() >= 0) continue; // fixed, already placed
            int pageOfSlot = autoIndex / PAGE_SIZE;
            int posInPage  = autoIndex % PAGE_SIZE;
            autoIndex++;
            if (pageOfSlot != page) continue;
            // Skip occupied cells (from fixed slots on this page)
            while (posInPage < PAGE_SIZE && occupied[posInPage]) posInPage++;
            if (posInPage >= PAGE_SIZE) continue;
            placeSlot(inv, slot, posInPage, nation, player);
        }

        // Navigation row (slots 45–53)
        // Check if there are slots on the next page
        boolean hasNextPage = false;
        int nextPage = page + 1;
        for (ProductionSlot slot : slots) {
            if (slot.getInventorySlot() >= 0 && slot.getPage() == nextPage) {
                hasNextPage = true;
                break;
            }
        }
        // Also check auto slots on next page
        if (!hasNextPage) {
            int totalAuto = (int) slots.stream().filter(s -> s.getInventorySlot() < 0).count();
            if (totalAuto > 0) {
                // Count how many auto slots would be on the next page
                int autoOnNextPage = 0;
                int autoIdx = 0;
                for (ProductionSlot slot : slots) {
                    if (slot.getInventorySlot() >= 0) continue;
                    int pageOfSlot = autoIdx / PAGE_SIZE;
                    if (pageOfSlot == nextPage) {
                        autoOnNextPage++;
                    }
                    autoIdx++;
                }
                hasNextPage = autoOnNextPage > 0;
            }
        }
        
        if (page > 0) {
            // Calculate total pages for display
            int maxPage = page;
            for (ProductionSlot slot : slots) {
                if (slot.getInventorySlot() >= 0) {
                    maxPage = Math.max(maxPage, slot.getPage());
                }
            }
            int totalAuto = (int) slots.stream().filter(s -> s.getInventorySlot() < 0).count();
            if (totalAuto > 0) {
                maxPage = Math.max(maxPage, (totalAuto - 1) / PAGE_SIZE);
            }
            inv.setItem(SLOT_PREV, buildNavButton("§e◀ Назад", "§7Страница " + page + " / " + (maxPage + 1)));
        }
        if (hasNextPage) {
            // Calculate total pages for display
            int maxPage = page;
            for (ProductionSlot slot : slots) {
                if (slot.getInventorySlot() >= 0) {
                    maxPage = Math.max(maxPage, slot.getPage());
                }
            }
            int totalAuto = (int) slots.stream().filter(s -> s.getInventorySlot() < 0).count();
            if (totalAuto > 0) {
                maxPage = Math.max(maxPage, (totalAuto - 1) / PAGE_SIZE);
            }
            inv.setItem(SLOT_NEXT, buildNavButton("§eВперёд ▶", "§7Страница " + (page + 2) + " / " + (maxPage + 1)));
        }
    }

    private void placeSlot(Inventory inv, ProductionSlot slot, int physicalPos,
                            String nation, Player player) {
        if (unlockManager != null && nation != null && slot.isRequiresResearch()) {
            boolean unlocked = unlockManager.isUnlocked(nation, templateId, slot.getSlotId());
            org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
            if (fp != null) {
                fp.getLogger().info("[FactoryPlugin] placeSlot: slot=" + slot.getSlotId() + ", nation=" + nation + ", unlocked=" + unlocked);
            }
            if (!unlocked) {
                inv.setItem(physicalPos, buildLockedByTechIcon(slot));
                return;
            }
        }
        inv.setItem(physicalPos, resolveIcon(slot, player));
    }

    private ItemStack buildNavButton(String name, String lore) {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name));
            meta.lore(List.of(Component.text(lore)));
            item.setItemMeta(meta);
        }
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            fp.getLogger().info("[FactoryPlugin] buildNavButton: name=" + name);
        }
        return item;
    }

    private ItemStack buildLockedByTechIcon(ProductionSlot slot) {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("§c🔒 " + slot.getProduct().getName()));
            meta.lore(List.of(Component.text("§7Требует исследования в TechNode")));
            item.setItemMeta(meta);
        }
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            fp.getLogger().info("[FactoryPlugin] buildLockedByTechIcon: slot=" + slot.getSlotId() + ", product=" + slot.getProduct().getName());
        }
        return item;
    }

    private String getNationOf(Player player) {
        try {
            com.palmergames.bukkit.towny.object.Resident res =
                com.palmergames.bukkit.towny.TownyAPI.getInstance().getResident(player);
            if (res != null && res.hasTown() && res.getTown().hasNation()) {
                String nation = res.getTown().getNation().getName();
                org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
                if (fp != null) {
                    fp.getLogger().info("[FactoryPlugin] getNationOf: player=" + player.getName() + ", nation=" + nation);
                }
                return nation;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private ItemStack resolveIcon(ProductionSlot slot, Player player) {
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            fp.getLogger().info("[FactoryPlugin] resolveIcon: slot=" + slot.getSlotId() + ", state=" + slot.getState());
        }
        return switch (slot.getState()) {
            case IDLE        -> buildIdleIcon(slot, player);
            case READY       -> buildReadyIcon(slot, player);
            case LOCKED      -> buildLockedIcon();
            case IN_PROGRESS -> buildTimerIcon(slot, player);
        };
    }

    /**
     * Builds the idle icon from the product's result item.
     * Applies %player%, %product% placeholders to name/lore and appends ingredient availability.
     */
    private ItemStack buildIdleIcon(ProductionSlot slot, Player player) {
        ItemStack icon = slot.getProduct().getResult();
        ItemMeta meta = icon.getItemMeta();
        if (meta == null) return icon;

        // Set display name from product name with placeholders
        String rawName = "§7" + slot.getProduct().getName();
        meta.displayName(Component.text(PlaceholderResolver.resolve(rawName, player, slot)));
        
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            fp.getLogger().info("[FactoryPlugin] buildIdleIcon: slot=" + slot.getSlotId() + ", product=" + slot.getProduct().getName());
        }

        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(PlaceholderResolver.resolve("§8Нажмите чтобы начать, %player%", player, slot)));

        // Description
        List<String> description = slot.getProduct().getDescription();
        if (!description.isEmpty()) {
            lore.add(Component.empty());
            for (String line : description) lore.add(Component.text(line));
        }

        // Ingredients with availability check
        List<org.bukkit.inventory.ItemStack> ingredients = slot.getProduct().getIngredients();
        if (!ingredients.isEmpty()) {
            lore.add(Component.empty());
            lore.add(Component.text("§7Требуется:"));
            for (org.bukkit.inventory.ItemStack ing : ingredients) {
                boolean has = player.getInventory().containsAtLeast(ing, ing.getAmount());
                net.kyori.adventure.text.format.NamedTextColor color = has
                        ? net.kyori.adventure.text.format.NamedTextColor.GREEN
                        : net.kyori.adventure.text.format.NamedTextColor.RED;
                String prefix = has ? "§a✔ " : "§c✘ ";
                lore.add(Component.text(prefix + ing.getAmount() + "x ")
                        .append(Component.translatable(ing.getType().translationKey())
                                .color(color)));
            }
        }

        // Price line
        double basePrice = slot.getProduct().getPrice();
        double costMult  = getFactoryCostMultiplier(player);
        double price     = basePrice * costMult;
        if (economy != null && economy.isEnabled() && basePrice > 0) {
            boolean canAfford = economy.has(player, price);
            String priceColor = canAfford ? "§a" : "§c";
            lore.add(Component.empty());
            lore.add(Component.text("§7Стоимость: " + priceColor + economy.format(price)));
            if (costMult > 1.01) {
                lore.add(Component.text(String.format("§c  ▲ Кризис: ×%.2f от базовой цены", costMult)));
            } else if (costMult < 0.99) {
                lore.add(Component.text(String.format("§a  ▼ Подъём: ×%.2f от базовой цены", costMult)));
            }
        }

        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    /**
     * Builds the timer icon — always CLOCK material.
     * Name and lore come from the product's timerName/timerLore fields (configurable).
     * Supports %time%, %progress%, %percent%, %player%, %product%.
     */
    private ItemStack buildTimerIcon(ProductionSlot slot, Player player) {
        ItemStack icon = new ItemStack(Material.CLOCK);
        ItemMeta meta = icon.getItemMeta();
        if (meta == null) return icon;

        String name = PlaceholderResolver.resolveTimer(slot.getProduct().getTimerName(), player, slot);
        meta.displayName(Component.text(name));
        
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            fp.getLogger().info("[FactoryPlugin] buildTimerIcon: slot=" + slot.getSlotId() + ", product=" + slot.getProduct().getName());
        }

        List<Component> lore = new ArrayList<>();
        String loreLine = slot.getProduct().getTimerLore();
        if (loreLine != null && !loreLine.isBlank()) {
            lore.add(Component.text(PlaceholderResolver.resolveTimer(loreLine, player, slot)));
        } else {
            lore.add(Component.text("§7" + PlaceholderResolver.resolveTimer("%progress% §e%time%", player, slot)));
        }
        lore.add(Component.text("§8ПКМ — отменить и вернуть ресурсы"));

        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    /** Builds the ready icon from the product's result item with %player% and %product% placeholders. */
    private ItemStack buildReadyIcon(ProductionSlot slot, Player player) {
        ItemStack icon = slot.getProduct().getResult();
        ItemMeta meta = icon.getItemMeta();
        if (meta == null) return icon;

        String rawName = "§a" + slot.getProduct().getName() + " §aготово, %player%!";
        meta.displayName(Component.text(PlaceholderResolver.resolve(rawName, player, slot)));
        
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            fp.getLogger().info("[FactoryPlugin] buildReadyIcon: slot=" + slot.getSlotId() + ", product=" + slot.getProduct().getName());
        }

        meta.lore(List.of(Component.text("§8Нажмите чтобы забрать")));
        icon.setItemMeta(meta);
        return icon;
    }

    private ItemStack buildLockedIcon() {
        ItemStack lock = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = lock.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("§cЗаблокировано"));
            lock.setItemMeta(meta);
        }
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            fp.getLogger().info("[FactoryPlugin] buildLockedIcon");
        }
        return lock;
    }

    private void lockOthers(ProductionSlot active) {
        for (ProductionSlot s : slots) {
            if (s != active) s.setLocked(true);
        }
    }

    private void unlockAll() {
        for (ProductionSlot s : slots) {
            if (s.isLocked()) s.setLocked(false);
        }
    }

    private boolean hasActiveExclusiveSlot() {
        return slots.stream().anyMatch(s -> s.isExclusiveProduction() && s.getState() == SlotState.IN_PROGRESS);
    }

    /**
     * Finds the slot rendered at a given physical position on the given page.
     * Mirrors the logic in populateSlots.
     */
    private ProductionSlot getSlotAtPhysical(int physicalPos, int page) {
        // Fixed slots on this page
        for (ProductionSlot slot : slots) {
            if (slot.getInventorySlot() >= 0 && slot.getPage() == page && slot.getInventorySlot() == physicalPos) {
                return slot;
            }
        }

        // Auto-positioned slots
        boolean[] occupied = new boolean[PAGE_SIZE];
        for (ProductionSlot s : slots) {
            int pos = s.getInventorySlot();
            if (pos >= 0 && s.getPage() == page && pos < PAGE_SIZE) {
                occupied[pos] = true;
            }
        }

        int autoIdx = 0;
        for (ProductionSlot slot : slots) {
            if (slot.getInventorySlot() >= 0) continue;
            int pageOfSlot = autoIdx / PAGE_SIZE;
            int posInPage  = autoIdx % PAGE_SIZE;
            autoIdx++;
            if (pageOfSlot != page) continue;
            while (posInPage < PAGE_SIZE && occupied[posInPage]) posInPage++;
            if (posInPage == physicalPos) return slot;
        }
        org.bukkit.plugin.Plugin fp = org.bukkit.Bukkit.getPluginManager().getPlugin("FactoryPlugin");
        if (fp != null) {
            fp.getLogger().info("[FactoryPlugin] getSlotAtPhysical: physicalPos=" + physicalPos + ", page=" + page + ", result=null");
        }
        return null;
    }

    private boolean hasIngredients(Player player, com.factory.api.FactoryProduct product) {
        List<ItemStack> ingredients = product.getIngredients();
        List<Map<String, Object>> ingredientsNBT = product.getIngredientsNBT();
        
        for (int i = 0; i < ingredients.size(); i++) {
            ItemStack ingredient = ingredients.get(i);
            Map<String, Object> requiredNBT = i < ingredientsNBT.size() ? ingredientsNBT.get(i) : null;
            
            if (!hasIngredientWithNBT(player, ingredient, requiredNBT)) {
                return false;
            }
        }
        return true;
    }
    
    private boolean hasIngredientWithNBT(Player player, ItemStack ingredient, Map<String, Object> requiredNBT) {
        if (requiredNBT == null || requiredNBT.isEmpty()) {
            // No NBT requirement, use standard check
            return player.getInventory().containsAtLeast(ingredient, ingredient.getAmount());
        }
        
        // Count items that match both material and NBT
        int needed = ingredient.getAmount();
        int found = 0;
        
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType() != ingredient.getType()) continue;
            if (nbtUtil != null && nbtUtil.hasNBT(item, requiredNBT)) {
                found += item.getAmount();
                if (found >= needed) return true;
            }
        }
        
        return false;
    }

    private void consumeIngredients(Player player, com.factory.api.FactoryProduct product) {
        List<ItemStack> ingredients = product.getIngredients();
        List<Map<String, Object>> ingredientsNBT = product.getIngredientsNBT();
        
        for (int i = 0; i < ingredients.size(); i++) {
            ItemStack ingredient = ingredients.get(i);
            Map<String, Object> requiredNBT = i < ingredientsNBT.size() ? ingredientsNBT.get(i) : null;
            
            consumeIngredientWithNBT(player, ingredient, requiredNBT);
        }
    }
    
    private void consumeIngredientWithNBT(Player player, ItemStack ingredient, Map<String, Object> requiredNBT) {
        if (requiredNBT == null || requiredNBT.isEmpty()) {
            // No NBT requirement, use standard removal
            player.getInventory().removeItem(ingredient);
            return;
        }
        
        // Remove items that match both material and NBT
        int toRemove = ingredient.getAmount();
        
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            if (toRemove <= 0) break;
            
            ItemStack item = player.getInventory().getItem(slot);
            if (item == null || item.getType() != ingredient.getType()) continue;
            if (nbtUtil == null || !nbtUtil.hasNBT(item, requiredNBT)) continue;
            
            int amountInSlot = item.getAmount();
            if (amountInSlot <= toRemove) {
                player.getInventory().setItem(slot, null);
                toRemove -= amountInSlot;
            } else {
                item.setAmount(amountInSlot - toRemove);
                toRemove = 0;
            }
        }
    }

    private void returnIngredients(Player player, com.factory.api.FactoryProduct product) {
        List<ItemStack> ingredients = product.getIngredients();
        List<Map<String, Object>> ingredientsNBT = product.getIngredientsNBT();
        
        for (int i = 0; i < ingredients.size(); i++) {
            ItemStack ingredient = ingredients.get(i).clone();
            Map<String, Object> nbtTags = i < ingredientsNBT.size() ? ingredientsNBT.get(i) : null;
            
            // Apply NBT to returned ingredient
            if (nbtUtil != null && nbtTags != null && !nbtTags.isEmpty()) {
                ingredient = nbtUtil.applyNBT(ingredient, nbtTags);
            }
            
            giveOrDrop(player, ingredient);
        }
    }

    private void giveOrDrop(Player player, ItemStack item) {
        HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item);
        leftover.values().forEach(i -> player.getWorld().dropItemNaturally(player.getLocation(), i));
    }

    /** Получает множитель стоимости производства из EcoMetrics через рефлексию. */
    private double getFactoryCostMultiplier(Player player) {
        try {
            org.bukkit.plugin.Plugin eco = Bukkit.getPluginManager().getPlugin("EcoMetrics");
            if (eco == null) return 1.0;
            Object calc = eco.getClass().getMethod("getCalculator").invoke(eco);
            if (calc == null) return 1.0;
            return (double) calc.getClass()
                    .getMethod("getFactoryCostMultiplier", java.util.UUID.class)
                    .invoke(calc, player.getUniqueId());
        } catch (Exception e) {
            return 1.0;
        }
    }
}
