package com.factory.event;

import com.factory.impl.ProductionSlot;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Fired when a player starts production in a factory slot. */
public class ProductionStartEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final ProductionSlot slot;
    private final String zoneId;
    private final double cost;

    public ProductionStartEvent(Player player, ProductionSlot slot, String zoneId, double cost) {
        this.player = player;
        this.slot = slot;
        this.zoneId = zoneId;
        this.cost = cost;
    }

    public Player getPlayer()       { return player; }
    public ProductionSlot getSlot() { return slot; }
    public String getZoneId()       { return zoneId; }
    public double getCost()         { return cost; }

    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
