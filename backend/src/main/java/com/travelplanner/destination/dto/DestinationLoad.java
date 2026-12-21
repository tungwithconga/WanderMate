package com.travelplanner.destination.dto;

import java.time.Instant;
import java.util.List;

/** Kết quả đọc một điểm đến qua cơ chế cache-aside. */
public record DestinationLoad(DestinationData data, CacheStatus status, Instant cachedAt, List<String> warnings) {
}
