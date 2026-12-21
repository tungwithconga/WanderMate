package com.travelplanner.destination.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.destination.dto.CoverImage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/** Một ảnh bìa ngang cho điểm đến. Ảnh được hiển thị bằng link gốc của Unsplash, kèm tên tác giả. */
public class UnsplashClient implements CoverImageClient {

    private static final Logger log = LoggerFactory.getLogger(UnsplashClient.class);
    private static final String UTM = "?utm_source=wandermate&utm_medium=referral";

    private final RestClient client;

    public UnsplashClient(RestClient client) {
        this.client = client;
    }

    @Override
    public Optional<CoverImage> find(String query) {
        try {
            JsonNode res = client.get()
                    .uri(b -> b.path("/search/photos")
                            .queryParam("query", query + " Vietnam")
                            .queryParam("orientation", "landscape")
                            .queryParam("per_page", 1)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            JsonNode r = res == null ? null : res.path("results").path(0);
            if (r == null || r.isMissingNode()) return Optional.empty();
            return Optional.of(new CoverImage(
                    r.path("urls").path("regular").asText(),
                    r.path("user").path("name").asText(),
                    r.path("user").path("links").path("html").asText() + UTM,
                    "unsplash"));
        } catch (RestClientException e) {
            log.warn("Unsplash lỗi, bỏ qua ảnh bìa: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
