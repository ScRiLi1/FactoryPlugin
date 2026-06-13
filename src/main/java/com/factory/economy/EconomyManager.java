package com.factory.economy;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Wraps Vault Economy. Soft-depend — if Vault is absent, all operations are no-op.
 */
public class EconomyManager {

    private Economy economy;
    private final boolean enabled;

    public EconomyManager(JavaPlugin plugin) {
        boolean found = false;
        if (plugin.getServer().getPluginManager().getPlugin("Vault") != null) {
            RegisteredServiceProvider<Economy> rsp =
                    plugin.getServer().getServicesManager().getRegistration(Economy.class);
            if (rsp != null) {
                economy = rsp.getProvider();
                found = true;
                plugin.getLogger().info("Vault economy hooked: " + economy.getName());
            } else {
                plugin.getLogger().warning("Vault found but no economy provider registered.");
            }
        } else {
            plugin.getLogger().info("Vault not found — economy features disabled.");
        }
        this.enabled = found;
    }

    public boolean isEnabled() { return enabled; }

    /** Returns true if player has enough money, or if economy is disabled. */
    public boolean has(Player player, double amount) {
        if (!enabled || amount <= 0) return true;
        return economy.has(player, amount);
    }

    /** Withdraws amount from player. Returns true on success. */
    public boolean withdraw(Player player, double amount) {
        if (!enabled || amount <= 0) return true;
        return economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    /** Formats amount using the economy plugin's formatter. */
    public String format(double amount) {
        if (!enabled) return String.valueOf(amount);
        return economy.format(amount);
    }
}
