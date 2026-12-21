package com.travelplanner.config;

import com.travelplanner.destination.dto.PlaceCategory;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Map;

/** Cấu hình riêng của WanderMate (khóa "app" trong application.yml). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        List<String> corsOrigins,
        Geoapify geoapify,
        Gemini gemini,
        Unsplash unsplash,
        Cache cache,
        Trips trips,
        RateLimit rateLimit,
        String frontendUrl
) {
    public record Geoapify(String apiKey, String baseUrl, int radiusMeters, int dailyCreditLimit,
                           int creditSafetyMargin, Map<PlaceCategory, String> categories,
                           Map<PlaceCategory, Integer> limits) {
        public boolean enabled() {
            return apiKey != null && !apiKey.isBlank();
        }
    }

    public record Gemini(String apiKey, String baseUrl, String model, int timeoutSeconds) {
        public boolean enabled() {
            return apiKey != null && !apiKey.isBlank() && model != null && !model.isBlank();
        }
    }

    public record Unsplash(String accessKey) {
        public boolean enabled() {
            return accessKey != null && !accessKey.isBlank();
        }
    }

    public record Cache(int destinationTtlDays, int itineraryTtlDays, int weatherTtlHours) {}

    public record Trips(int inactiveDays) {}

    /** aiCallsPerDay: lượt gọi AI nhỏ (hỏi gu, TikTok, đồ cần mang) mỗi IP mỗi ngày; 0 = mặc định 60. */
    public record RateLimit(int requestsPerMinute, int itinerariesPerDay, int aiCallsPerDay) {}
}
