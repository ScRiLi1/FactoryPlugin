package com.factory.stats;

public record ZoneStats(
        String zoneId,
        String productId,
        int started,
        int collected,
        int cancelled
) {}
