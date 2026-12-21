package com.travelplanner.destination.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Dữ liệu THÔ của một điểm đến, lưu nguyên vào cột jsonb destination_cache.payload.
 * Không phụ thuộc ngày đi, số người hay ngân sách: việc lọc làm sau khi đọc cache.
 */
public record DestinationData(
        int schema,
        String key,
        String displayName,
        double lat,
        double lon,
        Map<PlaceCategory, List<PlaceDto>> places,
        CoverImage cover,
        boolean demo,
        Instant fetchedAt
) {
    public static final int SCHEMA_VERSION = 1;

    public List<PlaceDto> of(PlaceCategory c) {
        return places == null ? List.of() : places.getOrDefault(c, List.of());
    }
}
