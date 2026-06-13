package com.factory.util;

import com.factory.impl.ProductionSlot;
import com.factory.tick.ProductionTickTask;
import org.bukkit.entity.Player;

/**
 * Resolves internal placeholders in icon name/lore strings.
 *
 * Supported:
 *   %player%   — player display name
 *   %product%  — product id
 *   %time%     — remaining time (m:ss)
 *   %progress% — progress bar (■■■□□)
 *   %percent%  — progress percent (45%)
 */
public final class PlaceholderResolver {

    private PlaceholderResolver() {}

    /** Resolve all placeholders for an idle/ready slot (no time data). */
    public static String resolve(String text, Player player, ProductionSlot slot) {
        if (text == null) return null;
        text = text.replace("%player%",  player != null ? player.getName() : "");
        text = text.replace("%product%", slot.getProduct().getName());
        text = text.replace("%time%",    "");
        text = text.replace("%progress%","");
        text = text.replace("%percent%", "");
        return text;
    }

    /** Resolve all placeholders including time/progress for IN_PROGRESS slots. */
    public static String resolveTimer(String text, Player player, ProductionSlot slot) {
        if (text == null) return null;
        long ms      = slot.getRemainingMs();
        long seconds = ms / 1000;
        float prog   = slot.getProgress();
        int percent  = Math.round(prog * 100);

        String time     = String.format("%d:%02d", seconds / 60, seconds % 60);
        String bar      = ProductionTickTask.buildProgressBar(prog);
        String pct      = percent + "%";

        text = text.replace("%player%",   player != null ? player.getName() : "");
        text = text.replace("%product%",  slot.getProduct().getName());
        text = text.replace("%time%",     time);
        text = text.replace("%progress%", bar);
        text = text.replace("%percent%",  pct);
        return text;
    }
}
