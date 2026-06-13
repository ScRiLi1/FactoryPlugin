package com.factory;

import com.factory.api.FactoryMenu;
import com.factory.economy.EconomyManager;
import com.factory.config.FactoryMenuLoader;
import com.factory.data.FactoryStateManager;
import com.factory.gui.FactoryGuiListener;
import com.factory.impl.SimpleFactoryMenu;
import com.factory.tick.ProductionTickTask;
import com.factory.stats.StatsCommand;
import com.factory.stats.StatsDatabase;
import com.factory.stats.StatsListener;
import com.factory.util.NBTUtil;
import com.factory.zone.FactoryZone;
import com.factory.zone.FactoryZoneManager;
import com.factory.zone.ZoneCommandExecutor;
import com.factory.zone.ZoneWandListener;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.*;

public class FactoryPlugin extends JavaPlugin implements TabCompleter {

    // Menu templates loaded from menus/*.yml — never modified at runtime
    private final Map<String, FactoryMenu> templates = new HashMap<>();

    // One live menu instance per zone (zoneId → menu instance with its own slots)
    private final Map<String, FactoryMenu> zoneInstances = new HashMap<>();

    // Players currently viewing a menu (UUID → menu instance)
    private final Map<UUID, FactoryMenu> openMenus = new HashMap<>();

    // zoneId:slotIndex → UUID of player who started production
    private final Map<String, UUID> menuOwners = new HashMap<>();

    // zoneId → UUID of player currently viewing this zone's menu
    private final Map<String, UUID> zoneViewers = new HashMap<>();

    private FactoryStateManager stateManager;
    private FactoryZoneManager zoneManager;
    private ZoneWandListener wandListener;
    private ZoneCommandExecutor zoneCommandExecutor;
    private com.factory.unlock.UnlockCommandExecutor unlockCommandExecutor;
    private BukkitTask tickTask;
    private EconomyManager economyManager;
    private StatsDatabase statsDatabase;
    private StatsCommand statsCommand;
    private com.factory.unlock.UnlockManager unlockManager;
    private NBTUtil nbtUtil;

    @Override
    public void onEnable() {
        saveResourceIfAbsent("menus/example.yml");
        nbtUtil = new NBTUtil(this);
        statsDatabase = new StatsDatabase(this);
        statsDatabase.init();
        getServer().getPluginManager().registerEvents(new StatsListener(statsDatabase), this);
        // Delay economy init by 1 tick so Vault's provider is registered
        getServer().getScheduler().runTask(this, () -> {
            economyManager = new EconomyManager(this);
            unlockManager = new com.factory.unlock.UnlockManager(getDataFolder(), getLogger());
            loadAll();
            statsCommand = new StatsCommand(statsDatabase, zoneManager, this);
            Objects.requireNonNull(getCommand("factory")).setTabCompleter(this);
            getLogger().info("FactoryPlugin enabled. Templates: " + templates.keySet()
                    + " | Zones: " + zoneInstances.keySet());
        });
    }

    @Override
    public void onDisable() {
        if (stateManager != null) {
            stateManager.saveAll(zoneInstances);
        }
        if (statsDatabase != null) statsDatabase.close();
        getLogger().info("FactoryPlugin disabled. State saved.");
    }

    // -------------------------------------------------------------------------
    // Load / Reload
    // -------------------------------------------------------------------------

    private void loadAll() {
        // Stop existing tick task if reloading
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }

        templates.clear();
        zoneInstances.clear();
        // Don't clear openMenus/zoneViewers — handled by GUI listener on close

        // 1. Load templates
        FactoryMenuLoader loader = new FactoryMenuLoader(getDataFolder(), getLogger());
        templates.putAll(loader.loadAll());

        // 2. Load zones
        if (zoneManager == null) {
            zoneManager = new FactoryZoneManager(getDataFolder(), getLogger());
        }
        zoneManager.load();

        // 3. Create one menu instance per zone
        for (FactoryZone zone : zoneManager.getAllZones()) {
            createZoneInstance(zone);
        }

        // 4. Restore saved production state
        stateManager = new FactoryStateManager(getDataFolder(), getLogger());
        stateManager.loadAll(zoneInstances);

        // 5. Register listeners & tasks (only on first load)
        if (wandListener == null) {
            wandListener = new ZoneWandListener();
            getServer().getPluginManager().registerEvents(
                    new FactoryGuiListener(zoneInstances, openMenus, zoneViewers), this);
            getServer().getPluginManager().registerEvents(wandListener, this);
        }

        zoneCommandExecutor = new ZoneCommandExecutor(zoneManager, wandListener, templates, this);
        unlockCommandExecutor = new com.factory.unlock.UnlockCommandExecutor(unlockManager, templates);

        tickTask = new ProductionTickTask(zoneInstances, openMenus, menuOwners, getLogger())
                .runTaskTimer(this, 20L, 20L);
    }

    public void reload(CommandSender sender) {
        stateManager.saveAll(zoneInstances);
        
        // Очистить кэш тестового режима
        com.factory.impl.ProductionSlot.refreshTestMode();
        
        loadAll();
        sender.sendMessage("§aFactoryPlugin перезагружен. Шаблоны: §e" + templates.keySet());
    }

    // -------------------------------------------------------------------------
    // Zone instances
    // -------------------------------------------------------------------------

    /** Creates and registers a live menu instance for a zone. */
    public void createZoneInstance(FactoryZone zone) {
        FactoryMenu template = templates.get(zone.getTemplateId());
        if (template == null) {
            getLogger().warning("Template '" + zone.getTemplateId() + "' not found for zone '" + zone.getId() + "'");
            return;
        }
        getLogger().info("[FactoryPlugin] Creating zone instance: zoneId=" + zone.getId() + ", templateId=" + zone.getTemplateId());
        if (template instanceof SimpleFactoryMenu simple) {
            zoneInstances.put(zone.getId(), simple.newInstance(zone.getId(), menuOwners, economyManager, unlockManager, nbtUtil));
            getLogger().info("[FactoryPlugin] Zone instance created: " + zone.getId() + " -> " + zoneInstances.get(zone.getId()).getClass().getSimpleName());
        }
    }

    /** Removes a zone instance. Called on zone delete. */
    public void removeZoneInstance(String zoneId) {
        zoneInstances.remove(zoneId);
    }

    // -------------------------------------------------------------------------
    // Zone viewer lock
    // -------------------------------------------------------------------------

    public boolean tryLockZone(String zoneId, UUID playerUuid) {
        UUID current = zoneViewers.get(zoneId);
        if (current != null && !current.equals(playerUuid)) return false;
        zoneViewers.put(zoneId, playerUuid);
        return true;
    }

    public void unlockZone(String zoneId, UUID playerUuid) {
        zoneViewers.remove(zoneId, playerUuid);
    }

    public Map<String, UUID> getZoneViewers() { return zoneViewers; }

    public com.factory.unlock.UnlockManager getUnlockManager() { return unlockManager; }

    // -------------------------------------------------------------------------
    // Commands
    // -------------------------------------------------------------------------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            // Allow reload from console
            if (args.length > 0 && args[0].equalsIgnoreCase("reload")
                    && sender.hasPermission("factory.admin")) {
                reload(sender);
                return true;
            }
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        // /factory stats
        if (args.length > 0 && args[0].equalsIgnoreCase("stats")) {
            return statsCommand.handle(sender, args);
        }

        // /factory reload
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {            
            if (!player.hasPermission("factory.admin")) {
                player.sendMessage("§cНет прав.");
                return true;
            }
            reload(player);
            return true;
        }

        // /factory testmode - переключение тестового режима
        if (args.length > 0 && args[0].equalsIgnoreCase("testmode")) {            
            if (!player.hasPermission("factory.admin")) {
                player.sendMessage("§cНет прав.");
                return true;
            }
            boolean current = getConfig().getBoolean("test-mode.enabled", false);
            boolean newValue = !current;
            getConfig().set("test-mode.enabled", newValue);
            saveConfig();
            // Очистить кэш
            com.factory.impl.ProductionSlot.refreshTestMode();
            player.sendMessage("§a[Factory] Тестовый режим: " + (newValue ? "§aВКЛЮЧЕН" : "§cВЫКЛЮЧЕН"));
            return true;
        }

        // /factory zone ...
        if (args.length > 0 && args[0].equalsIgnoreCase("zone")) {
            return zoneCommandExecutor.handle(sender, args);
        }

        // /factory unlock ...
        if (args.length > 0 && args[0].equalsIgnoreCase("unlock")) {
            return unlockCommandExecutor.handle(sender, args);
        }

        // /factory — find zone player is standing in
        Optional<FactoryZone> zone = zoneManager.findZoneAt(player.getLocation());
        if (zone.isEmpty()) {
            player.sendMessage("§cВы не находитесь в зоне фабрики.");
            return true;
        }

        String zoneId = zone.get().getId();
        FactoryMenu instance = zoneInstances.get(zoneId);
        if (instance == null) {
            player.sendMessage("§cЭта зона не инициализирована.");
            return true;
        }

        // Check if another player is already viewing this zone
        if (!tryLockZone(zoneId, player.getUniqueId())) {
            UUID viewerUuid = zoneViewers.get(zoneId);
            Player viewer = getServer().getPlayer(viewerUuid);
            String name = viewer != null ? viewer.getName() : "другой игрок";
            player.sendMessage("§cФабрика занята — §e" + name + " §cсейчас использует её.");
            return true;
        }

        openMenus.put(player.getUniqueId(), instance);
        player.openInventory(instance.buildInventory(player));
        return true;
    }

    // -------------------------------------------------------------------------
    // Tab completion
    // -------------------------------------------------------------------------

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command,
                                      String alias, String[] args) {
        if (args.length == 1) {
            List<String> base = new ArrayList<>(List.of("zone", "reload", "stats", "testmode", "unlock"));
            return filter(base, args[0]);
        }

        if (args.length >= 2 && args[0].equalsIgnoreCase("zone")) {
            return getZoneTabCompletions(args);
        }

        if (args.length >= 2 && args[0].equalsIgnoreCase("unlock")) {
            return unlockCommandExecutor.getTabCompletions(args);
        }

        return List.of();
    }

    private List<String> getZoneTabCompletions(String[] args) {
        if (args.length == 2) {
            return filter(List.of("wand", "create", "delete", "list"), args[1]);
        }

        if (args.length == 3) {
            if (args[1].equalsIgnoreCase("delete")) {
                return filter(new ArrayList<>(zoneManager.getAllZones().stream()
                        .map(z -> z.getId()).toList()), args[2]);
            }
            if (args[1].equalsIgnoreCase("create")) {
                return List.of("<id>");
            }
        }

        if (args.length == 4 && args[1].equalsIgnoreCase("create")) {
            return filter(new ArrayList<>(templates.keySet()), args[3]);
        }

        return List.of();
    }

    private List<String> filter(List<String> options, String input) {
        String lower = input.toLowerCase();
        return options.stream()
                .filter(s -> s.toLowerCase().startsWith(lower))
                .toList();
    }

    // -------------------------------------------------------------------------

    private void saveResourceIfAbsent(String resourcePath) {
        File target = new File(getDataFolder(), resourcePath);
        if (!target.exists()) saveResource(resourcePath, false);
    }
}
