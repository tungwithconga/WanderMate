package com.travelplanner.destination.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Trả về cho GET /api/destinations/search. */
public record DestinationSummary(
        String key,
        String displayName,
        double lat,
        double lon,
        CoverImage cover,
        Map<PlaceCategory, Integer> counts,
        boolean demo,
        CacheStatus cacheStatus,
        Instant cachedAt,
        List<String> warnings
) {
}
