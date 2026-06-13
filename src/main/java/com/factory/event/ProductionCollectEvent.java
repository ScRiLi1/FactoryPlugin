package com.factory.event;

import com.factory.impl.ProductionSlot;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Fired when a player collects a finished product from a factory slot. */
public class ProductionCollectEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final ProductionSlot slot;
    private final String zoneId;

    public ProductionCollectEvent(Player player, ProductionSlot slot, String zoneId) {
        this.player = player;
        this.slot = slot;
        this.zoneId = zoneId;
    }

    public Player getPlayer()       { return player; }
    public ProductionSlot getSlot() { return slot; }
    public String getZoneId()       { return zoneId; }

    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
