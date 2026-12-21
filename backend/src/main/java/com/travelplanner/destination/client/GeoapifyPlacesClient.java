package com.travelplanner.destination.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.common.ExternalApiException;
import com.travelplanner.common.QuotaExceededException;
import com.travelplanner.common.Geo;
import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Geoapify Places API v2. Dữ liệu từ OpenStreetMap: có tên, tọa độ, đôi khi địa chỉ, giờ mở cửa,
 * website; KHÔNG có điểm đánh giá, giá hay ảnh.
 */
public class GeoapifyPlacesClient implements PlacesClient {

    private final RestClient client;
    private final AppProperties.Geoapify cfg;
    private final CreditMeter meter;

    public GeoapifyPlacesClient(RestClient client, AppProperties.Geoapify cfg, CreditMeter meter) {
        this.client = client;
        this.cfg = cfg;
        this.meter = meter;
    }

    /** Ước tính: Places API tính credits theo số kết quả, khoảng 1 credit cho mỗi 20 địa điểm. */
    static int estimateCredits(int limit) {
        return Math.max(1, (int) Math.ceil(limit / 20.0));
    }

    @Override
    public List<PlaceDto> search(PlaceCategory category, double lat, double lon) {
        String categories = cfg.categories().get(category);
        int limit = cfg.limits().getOrDefault(category, 20);
        if (categories == null || categories.isBlank()) return List.of();
        if (!meter.tryConsume(estimateCredits(limit), "places " + category)) {
            throw new QuotaExceededException("Đã dùng hết lượt tra cứu địa điểm hôm nay");
        }
        String circle = String.format(Locale.ROOT, "circle:%.6f,%.6f,%d", lon, lat, cfg.radiusMeters());
        String bias = String.format(Locale.ROOT, "proximity:%.6f,%.6f", lon, lat);
        try {
            JsonNode res = client.get()
                    .uri(b -> b.path("/v2/places")
                            .queryParam("categories", categories)
                            .queryParam("filter", circle)
                            .queryParam("bias", bias)
                            .queryParam("limit", limit)
                            .queryParam("lang", "vi")
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            List<PlaceDto> out = new ArrayList<>();
            if (res == null) return out;
            for (JsonNode f : res.path("features")) {
                PlaceDto p = toPlace(f.path("properties"), category, lat, lon);
                if (p != null) out.add(p);
            }
            return out;
        } catch (RestClientException e) {
            throw new ExternalApiException("Geoapify places " + category + " lỗi: " + e.getMessage(), e);
        }
    }

    static PlaceDto toPlace(JsonNode p, PlaceCategory category, double centerLat, double centerLon) {
        String name = text(p, "name");
        if (name == null || !p.hasNonNull("place_id")) return null;     // bỏ địa điểm không tên
        double lat = p.path("lat").asDouble(), lon = p.path("lon").asDouble();
        JsonNode raw = p.path("datasource").path("raw");

        List<String> facilities = new ArrayList<>();
        JsonNode fac = p.path("facilities");
        if (fac.path("internet_access").asBoolean(false) || "yes".equals(text(raw, "internet_access")) || "wlan".equals(text(raw, "internet_access"))) facilities.add("wifi");
        if (fac.path("wheelchair").asBoolean(false) || "yes".equals(text(raw, "wheelchair"))) facilities.add("wheelchair");
        if (fac.path("air_conditioning").asBoolean(false) || "yes".equals(text(raw, "air_conditioning"))) facilities.add("air_conditioning");
        if (fac.path("outdoor_seating").asBoolean(false) || "yes".equals(text(raw, "outdoor_seating"))) facilities.add("outdoor_seating");
        if (fac.path("parking").asBoolean(false)) facilities.add("parking");

        String sub = null;
        for (JsonNode c : p.path("categories")) {
            String s = c.asText();
            if (sub == null || s.length() > sub.length()) sub = s;   // danh mục chi tiết nhất
        }
        String address = text(p, "address_line2");
        if (address == null) address = text(p, "formatted");
        String cuisine = text(p.path("catering"), "cuisine");
        if (cuisine == null) cuisine = text(raw, "cuisine");

        return new PlaceDto(
                p.get("place_id").asText(), name, category, sub, lat, lon, address,
                Geo.round1(Geo.distanceKm(centerLat, centerLon, lat, lon)),
                firstNonNull(text(p, "opening_hours"), text(raw, "opening_hours")),
                firstNonNull(text(p, "website"), text(raw, "website")),
                firstNonNull(text(p.path("contact"), "phone"), text(raw, "phone")),
                cuisine, List.copyOf(facilities), text(raw, "wikidata"), "geoapify");
    }

    private static String text(JsonNode n, String f) {
        return n != null && n.hasNonNull(f) && !n.get(f).asText().isBlank() ? n.get(f).asText() : null;
    }

    private static String firstNonNull(String a, String b) {
        return a != null ? a : b;
    }

    @Override
    public boolean isDemo() {
        return false;
    }
}
