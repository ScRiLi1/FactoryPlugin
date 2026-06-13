package com.factory.stats;

import com.factory.event.ProductionCancelEvent;
import com.factory.event.ProductionCollectEvent;
import com.factory.event.ProductionStartEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public class StatsListener implements Listener {

    private final StatsDatabase db;

    public StatsListener(StatsDatabase db) {
        this.db = db;
    }

    @EventHandler
    public void onStart(ProductionStartEvent e) {
        db.recordStart(e.getZoneId(), e.getSlot().getProduct().getId());
        if (e.getCost() > 0) {
            db.recordRevenue(e.getZoneId(), e.getSlot().getProduct().getId(), e.getCost());
            String nation = getNationName(e.getPlayer());
            if (nation != null) db.recordNationRevenue(nation, e.getCost());
        }
    }

    /** Получает нацию игрока через Towny рефлексией. */
    private String getNationName(org.bukkit.entity.Player player) {
        try {
            Class<?> apiClass = Class.forName("com.palmergames.bukkit.towny.TownyAPI");
            Object api = apiClass.getMethod("getInstance").invoke(null);
            Object resident = apiClass.getMethod("getResident", java.util.UUID.class)
                    .invoke(api, player.getUniqueId());
            if (resident == null) return null;
            boolean hasNation = (boolean) resident.getClass().getMethod("hasNation").invoke(resident);
            if (!hasNation) return null;
            Object nation = resident.getClass().getMethod("getNation").invoke(resident);
            return (String) nation.getClass().getMethod("getName").invoke(nation);
        } catch (Exception ex) {
            return null;
        }
    }

    @EventHandler
    public void onCollect(ProductionCollectEvent e) {
        db.recordCollect(e.getZoneId(), e.getSlot().getProduct().getId());
    }

    @EventHandler
    public void onCancel(ProductionCancelEvent e) {
        db.recordCancel(e.getZoneId(), e.getSlot().getProduct().getId());
    }
}
