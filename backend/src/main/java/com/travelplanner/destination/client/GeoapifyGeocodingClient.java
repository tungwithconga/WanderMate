package com.travelplanner.destination.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.common.ExternalApiException;
import com.travelplanner.common.QuotaExceededException;
import com.travelplanner.destination.dto.GeoResult;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/** Geoapify Geocoding API: tên điểm đến -> place_id + tọa độ. 1 request = 1 credit. */
public class GeoapifyGeocodingClient implements GeocodingClient {

    private final RestClient client;
    private final CreditMeter meter;

    public GeoapifyGeocodingClient(RestClient client, CreditMeter meter) {
        this.client = client;
        this.meter = meter;
    }

    @Override
    public Optional<GeoResult> geocode(String text) {
        if (!meter.tryConsume(1, "geocode " + text)) {
            throw new QuotaExceededException("Đã dùng hết lượt tra cứu địa điểm hôm nay");
        }
        try {
            JsonNode res = client.get()
                    .uri(b -> b.path("/v1/geocode/search")
                            .queryParam("text", text)
                            .queryParam("lang", "vi")
                            .queryParam("limit", 1)
                            .queryParam("format", "json")
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            JsonNode r = res == null ? null : res.path("results").path(0);
            if (r == null || r.isMissingNode() || !r.hasNonNull("place_id")) return Optional.empty();
            String name = firstText(r, "city", "county", "state", "name", "formatted");
            return Optional.of(new GeoResult(r.get("place_id").asText(), name,
                    r.path("lat").asDouble(), r.path("lon").asDouble(), r.path("country_code").asText(null)));
        } catch (RestClientException e) {
            throw new ExternalApiException("Geoapify geocoding lỗi: " + e.getMessage(), e);
        }
    }

    static String firstText(JsonNode n, String... fields) {
        for (String f : fields) {
            if (n.hasNonNull(f) && !n.get(f).asText().isBlank()) return n.get(f).asText();
        }
        return null;
    }

    @Override
    public boolean isDemo() {
        return false;
    }
}
