package com.factory.unlock;

import com.factory.api.FactoryMenu;
import com.factory.impl.ProductionSlot;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Handles /factory unlock subcommands:
 *   /factory unlock add <nation> <templateId> <slotId>    — unlock a slot for a nation
 *   /factory unlock remove <nation> <templateId> <slotId> — lock (remove unlock) a slot
 *   /factory unlock list [nation] [templateId]            — list unlocks
 */
public class UnlockCommandExecutor {

    private final UnlockManager unlockManager;
    private final Map<String, FactoryMenu> templates;

    public UnlockCommandExecutor(UnlockManager unlockManager, Map<String, FactoryMenu> templates) {
        this.unlockManager = unlockManager;
        this.templates = templates;
    }

    /** Returns true if the subcommand was handled. */
    public boolean handle(CommandSender sender, String[] args) {
        // args[0] == "unlock"
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use unlock commands.");
            return true;
        }

        if (!player.hasPermission("factory.admin")) {
            player.sendMessage("§cНет прав.");
            return true;
        }

        if (args.length < 2) {
            sendHelp(player);
            return true;
        }

        return switch (args[1].toLowerCase()) {
            case "add"    -> handleAdd(player, args);
            case "remove" -> handleRemove(player, args);
            case "list"   -> handleList(player, args);
            default       -> { sendHelp(player); yield true; }
        };
    }

    private boolean handleAdd(Player player, String[] args) {
        if (args.length < 5) {
            player.sendMessage("§cИспользование: /factory unlock add <nation> <templateId> <slotId>");
            return true;
        }

        String nation     = args[2];
        String templateId = args[3];
        String slotId     = args[4];

        // Validate template exists
        if (!templates.containsKey(templateId)) {
            player.sendMessage("§cШаблон §e" + templateId + " §cне найден.");
            player.sendMessage("§7Доступные шаблоны: §e" + String.join(", ", templates.keySet()));
            return true;
        }

        // Validate slot exists in template
        FactoryMenu menu = templates.get(templateId);
        boolean slotExists = menu.getSlots().stream()
                .anyMatch(slot -> slot.getSlotId().equals(slotId));

        if (!slotExists) {
            player.sendMessage("§cСлот §e" + slotId + " §cне найден в шаблоне §e" + templateId + "§c.");
            List<String> availableSlots = menu.getSlots().stream()
                    .map(ProductionSlot::getSlotId)
                    .toList();
            player.sendMessage("§7Доступные слоты: §e" + String.join(", ", availableSlots));
            return true;
        }

        unlockManager.unlock(nation, templateId, slotId);
        player.sendMessage("§a✓ Разблокировано для нации §e" + nation + "§a:");
        player.sendMessage("§7  Шаблон: §f" + templateId);
        player.sendMessage("§7  Слот: §f" + slotId);
        return true;
    }

    private boolean handleRemove(Player player, String[] args) {
        if (args.length < 5) {
            player.sendMessage("§cИспользование: /factory unlock remove <nation> <templateId> <slotId>");
            return true;
        }

        String nation     = args[2];
        String templateId = args[3];
        String slotId     = args[4];

        boolean wasUnlocked = unlockManager.lock(nation, templateId, slotId);

        if (wasUnlocked) {
            player.sendMessage("§a✓ Откат исследования для нации §e" + nation + "§a:");
            player.sendMessage("§7  Шаблон: §f" + templateId);
            player.sendMessage("§7  Слот: §f" + slotId);
            player.sendMessage("§7Технологию нужно исследовать заново.");
        } else {
            player.sendMessage("§cСлот §e" + slotId + " §cне был разблокирован для нации §e" + nation + "§c.");
        }
        return true;
    }

    private boolean handleList(Player player, String[] args) {
        // /factory unlock list [nation] [templateId]
        if (args.length == 2) {
            // List all nations
            Set<String> nations = unlockManager.getAllNations();
            if (nations.isEmpty()) {
                player.sendMessage("§7Нет разблокированных технологий.");
                return true;
            }
            player.sendMessage("§6Нации с разблокированными технологиями:");
            for (String nation : nations) {
                int totalUnlocks = unlockManager.getTemplatesForNation(nation).stream()
                        .mapToInt(t -> unlockManager.getUnlocked(nation, t).size())
                        .sum();
                player.sendMessage("§e" + nation + " §7(" + totalUnlocks + " технологий)");
            }
            player.sendMessage("§7Используйте §e/factory unlock list <nation> §7для деталей.");
            return true;
        }

        if (args.length == 3) {
            // List all templates for a nation
            String nation = args[2];
            Set<String> templates = unlockManager.getTemplatesForNation(nation);
            if (templates.isEmpty()) {
                player.sendMessage("§7Нация §e" + nation + " §7не имеет разблокированных технологий.");
                return true;
            }
            player.sendMessage("§6Разблокированные шаблоны для нации §e" + nation + "§6:");
            for (String templateId : templates) {
                Set<String> slots = unlockManager.getUnlocked(nation, templateId);
                player.sendMessage("§e" + templateId + " §7(" + slots.size() + " слотов)");
            }
            player.sendMessage("§7Используйте §e/factory unlock list " + nation + " <templateId> §7для деталей.");
            return true;
        }

        if (args.length >= 4) {
            // List all slots for a nation+template
            String nation = args[2];
            String templateId = args[3];
            Set<String> slots = unlockManager.getUnlocked(nation, templateId);
            if (slots.isEmpty()) {
                player.sendMessage("§7Нет разблокированных слотов для §e" + nation + " §7/ §e" + templateId + "§7.");
                return true;
            }
            player.sendMessage("§6Разблокированные слоты для §e" + nation + " §7/ §e" + templateId + "§6:");
            for (String slotId : slots) {
                player.sendMessage("§7  - §f" + slotId);
            }
            return true;
        }

        return true;
    }

    private void sendHelp(Player player) {
        player.sendMessage("§6/factory unlock add <nation> <templateId> <slotId> §7— разблокировать");
        player.sendMessage("§6/factory unlock remove <nation> <templateId> <slotId> §7— откатить");
        player.sendMessage("§6/factory unlock list [nation] [templateId] §7— список");
    }

    /**
     * Tab completion for unlock subcommands.
     * Returns suggestions based on current argument position.
     */
    public List<String> getTabCompletions(String[] args) {
        // args[0] == "unlock"
        
        if (args.length == 2) {
            // /factory unlock <tab>
            return filter(List.of("add", "remove", "list"), args[1]);
        }

        if (args.length == 3) {
            // /factory unlock add/remove/list <tab>
            String subCmd = args[1].toLowerCase();
            if (subCmd.equals("add") || subCmd.equals("remove")) {
                // Suggest nation names (we can't know all nations, so suggest existing ones)
                return new ArrayList<>(unlockManager.getAllNations());
            }
            if (subCmd.equals("list")) {
                // Suggest nation names
                List<String> nations = new ArrayList<>(unlockManager.getAllNations());
                nations.add(0, "[nation]");
                return nations;
            }
        }

        if (args.length == 4) {
            // /factory unlock add/remove <nation> <tab>
            // /factory unlock list <nation> <tab>
            String subCmd = args[1].toLowerCase();
            if (subCmd.equals("add") || subCmd.equals("remove")) {
                // Suggest template IDs
                return new ArrayList<>(templates.keySet());
            }
            if (subCmd.equals("list")) {
                // Suggest template IDs for this nation
                String nation = args[2];
                Set<String> nationTemplates = unlockManager.getTemplatesForNation(nation);
                if (!nationTemplates.isEmpty()) {
                    return new ArrayList<>(nationTemplates);
                }
                // Fallback to all templates
                return new ArrayList<>(templates.keySet());
            }
        }

        if (args.length == 5) {
            // /factory unlock add/remove <nation> <templateId> <tab>
            String subCmd = args[1].toLowerCase();
            String templateId = args[3];
            
            if (subCmd.equals("add")) {
                // Suggest all slot IDs from template
                FactoryMenu menu = templates.get(templateId);
                if (menu != null) {
                    return menu.getSlots().stream()
                            .map(ProductionSlot::getSlotId)
                            .toList();
                }
            }
            
            if (subCmd.equals("remove")) {
                // Suggest only unlocked slot IDs
                String nation = args[2];
                Set<String> unlockedSlots = unlockManager.getUnlocked(nation, templateId);
                if (!unlockedSlots.isEmpty()) {
                    return new ArrayList<>(unlockedSlots);
                }
                // Fallback to all slots
                FactoryMenu menu = templates.get(templateId);
                if (menu != null) {
                    return menu.getSlots().stream()
                            .map(ProductionSlot::getSlotId)
                            .toList();
                }
            }
        }

        return List.of();
    }

    private List<String> filter(List<String> options, String input) {
        String lower = input.toLowerCase();
        return options.stream()
                .filter(s -> s.toLowerCase().startsWith(lower))
                .toList();
    }
}
