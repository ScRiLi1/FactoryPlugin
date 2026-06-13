package com.factory.notification;

import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.object.Nation;
import com.palmergames.bukkit.towny.object.Resident;
import com.palmergames.bukkit.towny.object.Town;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * Отправляет уведомления всем онлайн-членам нации игрока.
 * Используется для оповещения о завершении производства на фабриках.
 */
public class NationNotifier {

    private final Logger logger;
    private final Plugin plugin;

    public NationNotifier(Logger logger) {
        this.logger = logger;
        this.plugin = Bukkit.getPluginManager().getPlugin("FactoryPlugin");
    }

    /**
     * Отправляет уведомление о завершении производства всем онлайн-членам нации.
     * 
     * @param ownerUuid UUID игрока, который запустил производство
     * @param productName Название произведённого товара
     * @param cityName Название города, где находится фабрика
     */
    public void notifyProductionComplete(UUID ownerUuid, String productName, String cityName) {
        try {
            if (!isNotificationsEnabled()) return;

            Player owner = Bukkit.getPlayer(ownerUuid);
            if (owner == null) return;

            Resident ownerResident = TownyAPI.getInstance().getResident(owner);
            if (ownerResident == null || !ownerResident.hasTown()) return;

            Town town = ownerResident.getTown();
            if (!town.hasNation()) return;

            Nation nation = town.getNation();
            String nationName = nation.getName();

            // Формируем сообщение с указанием города
            String message = String.format("§a✔ §e%s §aготово в городе §e%s§a! Откройте фабрику чтобы забрать.", 
                    productName, cityName);

            // Получаем настройки звука из конфигурации
            SoundConfig soundConfig = getSoundConfig("production-complete");

            // Отправляем уведомление всем онлайн-членам нации
            int notified = 0;
            for (Town nationTown : nation.getTowns()) {
                for (Resident resident : nationTown.getResidents()) {
                    if (!resident.isOnline()) continue;
                    
                    Player player = resident.getPlayer();
                    if (player == null) continue;

                    // Отправляем сообщение в чат
                    player.sendMessage(message);
                    
                    // Воспроизводим звук завершения
                    playSound(player, soundConfig);
                    
                    notified++;
                }
            }

            logger.info(String.format("[Factory] Notified %d members of nation '%s' about production completion: %s in %s",
                    notified, nationName, productName, cityName));

        } catch (Exception e) {
            logger.warning("[Factory] Failed to send nation notification: " + e.getMessage());
        }
    }

    /**
     * Воспроизводит звук начала производства для игрока.
     * 
     * @param player Игрок, который запустил производство
     * @param productName Название товара
     */
    public void notifyProductionStart(Player player, String productName) {
        try {
            if (!isNotificationsEnabled()) return;

            // Воспроизводим звук начала производства
            SoundConfig soundConfig = getSoundConfig("production-start");
            playSound(player, soundConfig);
            
            // Отправляем сообщение
            player.sendMessage(String.format("§e⚙ Начато производство: §f%s", productName));
            
            logger.fine(String.format("[Factory] Production started by %s: %s", player.getName(), productName));

        } catch (Exception e) {
            logger.warning("[Factory] Failed to play production start sound: " + e.getMessage());
        }
    }

    /**
     * Воспроизводит звук сбора готового товара.
     * 
     * @param player Игрок, который собирает товар
     * @param productName Название товара
     */
    public void notifyProductionCollect(Player player, String productName) {
        try {
            if (!isNotificationsEnabled()) return;

            // Воспроизводим звук успешного сбора
            SoundConfig soundConfig = getSoundConfig("production-collect");
            playSound(player, soundConfig);
            
            logger.fine(String.format("[Factory] Product collected by %s: %s", player.getName(), productName));

        } catch (Exception e) {
            logger.warning("[Factory] Failed to play collection sound: " + e.getMessage());
        }
    }

    /**
     * Воспроизводит звук отмены производства.
     * 
     * @param player Игрок, который отменил производство
     */
    public void notifyProductionCancel(Player player) {
        try {
            if (!isNotificationsEnabled()) return;

            // Воспроизводим звук отмены
            SoundConfig soundConfig = getSoundConfig("production-cancel");
            playSound(player, soundConfig);

        } catch (Exception e) {
            logger.warning("[Factory] Failed to play cancellation sound: " + e.getMessage());
        }
    }

    /**
     * Получает название города по ID зоны.
     * Предполагается, что ID зоны содержит название города.
     * 
     * @param zoneId ID зоны фабрики
     * @return Название города или ID зоны, если город не определён
     */
    public static String getCityNameFromZone(String zoneId) {
        // Если ID зоны содержит название города (например "moscow_tank_factory"),
        // извлекаем первую часть до подчёркивания
        if (zoneId != null && zoneId.contains("_")) {
            String[] parts = zoneId.split("_", 2);
            return parts[0];
        }
        return zoneId != null ? zoneId : "неизвестный город";
    }

    // -------------------------------------------------------------------------
    // Вспомогательные методы
    // -------------------------------------------------------------------------

    private boolean isNotificationsEnabled() {
        if (plugin == null) return true;
        return plugin.getConfig().getBoolean("notifications.enabled", true);
    }

    private SoundConfig getSoundConfig(String soundType) {
        if (plugin == null) {
            return getDefaultSoundConfig(soundType);
        }

        FileConfiguration config = plugin.getConfig();
        String path = "notifications.sounds." + soundType;

        try {
            String soundName = config.getString(path + ".sound");
            float volume = (float) config.getDouble(path + ".volume", 1.0);
            float pitch = (float) config.getDouble(path + ".pitch", 1.0);

            if (soundName != null) {
                Sound sound = Sound.valueOf(soundName);
                return new SoundConfig(sound, volume, pitch);
            }
        } catch (IllegalArgumentException e) {
            logger.warning("[Factory] Invalid sound name in config for " + soundType + ", using default");
        }

        return getDefaultSoundConfig(soundType);
    }

    private SoundConfig getDefaultSoundConfig(String soundType) {
        return switch (soundType) {
            case "production-start" -> new SoundConfig(Sound.BLOCK_ANVIL_USE, 0.5f, 1.2f);
            case "production-complete" -> new SoundConfig(Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
            case "production-collect" -> new SoundConfig(Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.5f);
            case "production-cancel" -> new SoundConfig(Sound.BLOCK_ANVIL_BREAK, 0.5f, 0.8f);
            default -> new SoundConfig(Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        };
    }

    private void playSound(Player player, SoundConfig config) {
        player.playSound(player.getLocation(), config.sound, config.volume, config.pitch);
    }

    // -------------------------------------------------------------------------
    // Внутренний класс для хранения настроек звука
    // -------------------------------------------------------------------------

    private record SoundConfig(Sound sound, float volume, float pitch) {}
}
