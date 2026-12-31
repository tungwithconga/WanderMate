package com.travelplanner.destination.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.common.Texts;
import com.travelplanner.destination.dto.CoverImage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Một ảnh bìa ngang cho điểm đến. Ảnh được hiển thị bằng link gốc của Unsplash, kèm tên tác giả. */
public class UnsplashClient implements CoverImageClient {

    private static final Logger log = LoggerFactory.getLogger(UnsplashClient.class);
    private static final String UTM = "?utm_source=wandermate&utm_medium=referral";
    static final int FILTERED_PAGE_SIZE = 10;

    private final RestClient client;

    public UnsplashClient(RestClient client) {
        this.client = client;
    }

    @Override
    public Optional<CoverImage> find(String query) {
        return search(withVietnamSuffix(query), List.of(), 1);
    }

    @Override
    public Optional<CoverImage> find(String query, List<String> excludeKeywords) {
        List<String> excludes = excludeKeywords == null ? List.of() : excludeKeywords;
        int perPage = excludes.isEmpty() ? 1 : FILTERED_PAGE_SIZE;
        return search(withVietnamSuffix(query), excludes, perPage);
    }

    private Optional<CoverImage> search(String effectiveQuery, List<String> excludeKeywords, int perPage) {
        try {
            JsonNode res = client.get()
                    .uri(b -> b.path("/search/photos")
                            .queryParam("query", effectiveQuery)
                            .queryParam("orientation", "landscape")
                            .queryParam("per_page", perPage)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            Optional<CoverImage> chosen = selectPhoto(res, excludeKeywords);
            if (chosen.isEmpty()) {
                int rawCount = res == null ? 0 : res.path("results").size();
                if (rawCount == 0) {
                    log.warn("Unsplash không có kết quả cho query=\"{}\"", effectiveQuery);
                } else {
                    log.warn("Unsplash loại toàn bộ {}/{} ảnh do excludeKeywords cho query=\"{}\"",
                            rawCount, rawCount, effectiveQuery);
                }
            }
            return chosen;
        } catch (RestClientException e) {
            log.warn("Unsplash lỗi, bỏ qua ảnh bìa: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Chọn ảnh phù hợp nhất từ kết quả Unsplash, loại bỏ mọi ảnh có alt_description/description
     * (hoặc slug) chứa từ khóa thuộc vùng miền khác trong excludeKeywords.
     */
    public static Optional<CoverImage> selectPhoto(JsonNode res, List<String> excludeKeywords) {
        if (res == null) return Optional.empty();
        JsonNode results = res.path("results");
        if (!results.isArray() || results.isEmpty()) return Optional.empty();

        List<String> foldedExcludes = excludeKeywords == null ? List.of()
                : excludeKeywords.stream()
                        .filter(k -> k != null && !k.isBlank())
                        .map(k -> Texts.fold(k).trim())
                        .toList();

        for (JsonNode r : results) {
            if (r == null || r.isMissingNode()) continue;
            String url = r.path("urls").path("regular").asText("");
            if (url.isBlank()) continue;
            if (!foldedExcludes.isEmpty() && matchesExcluded(r, foldedExcludes)) continue;
            String author = r.path("user").path("name").asText("");
            String authorLink = r.path("user").path("links").path("html").asText("");
            return Optional.of(new CoverImage(
                    url,
                    author,
                    authorLink.isBlank() ? "" : authorLink + UTM,
                    "unsplash",
                    CoverImage.CURRENT_VERSION));
        }
        return Optional.empty();
    }

    private static boolean matchesExcluded(JsonNode photo, List<String> foldedExcludes) {
        String text = Texts.fold(
                photo.path("alt_description").asText("") + " "
                        + photo.path("description").asText("") + " "
                        + photo.path("slug").asText(""));
        for (String kw : foldedExcludes) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    private static String withVietnamSuffix(String query) {
        if (query == null) return "Vietnam";
        String trimmed = query.trim();
        if (trimmed.toLowerCase(Locale.ROOT).contains("vietnam")) return trimmed;
        return trimmed + " Vietnam";
    }
}
