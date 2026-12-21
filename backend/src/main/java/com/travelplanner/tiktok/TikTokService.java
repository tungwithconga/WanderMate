package com.travelplanner.tiktok;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.ai.AiJson;
import com.travelplanner.ai.GeminiJsonClient;
import com.travelplanner.common.ExternalApiException;
import com.travelplanner.common.Texts;
import com.travelplanner.destination.dto.DestinationData;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.service.DestinationService;
import com.travelplanner.tiktok.TikTokDtos.Candidate;
import com.travelplanner.tiktok.TikTokDtos.ResolveRequest;
import com.travelplanner.tiktok.TikTokDtos.ResolveResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Lưu địa điểm từ video TikTok: đọc caption qua oEmbed công khai của TikTok (không cần key),
 * AI trích tên địa điểm trong caption, rồi so với dữ liệu điểm đến đã có. Không tải video.
 */
public class TikTokService {

    private static final Logger log = LoggerFactory.getLogger(TikTokService.class);

    private final RestClient oembed;
    private final DestinationService destinations;
    private final AiJson ai;
    private final ObjectMapper mapper;

    public TikTokService(RestClient oembed, DestinationService destinations, AiJson ai, ObjectMapper mapper) {
        this.oembed = oembed;
        this.destinations = destinations;
        this.ai = ai;
        this.mapper = mapper;
    }

    public ResolveResponse resolve(ResolveRequest r) {
        String url = checkUrl(r.url());
        JsonNode info = fetch(url);
        String caption = info.path("title").asText("");
        String author = info.path("author_name").asText(null);
        String thumb = info.path("thumbnail_url").asText(null);
        DestinationData data = destinations.loadByKey(r.destinationKey()).data();

        boolean aiUsed = false;
        String warning = null;
        List<String> names;
        if (r.names() != null && !r.names().isEmpty()) names = r.names();
        else if (caption.isBlank()) {
            names = List.of();
            warning = "Video không có mô tả. Hãy gõ tên địa điểm bạn thấy trong video.";
        } else if (!ai.enabled()) {
            names = List.of();
            warning = "Chưa bật AI nên chưa tự đọc được tên địa điểm. Hãy gõ tên địa điểm trong video.";
        } else {
            try {
                names = extract(caption, data.displayName());
                aiUsed = true;
                if (names.isEmpty()) warning = "Không thấy tên địa điểm nào trong mô tả video. Hãy gõ tên bạn thấy trong video.";
            } catch (AiJson.AiUnavailableException e) {
                names = List.of();
                warning = e.isQuota() ? "AI đang hết lượt. Hãy gõ tên địa điểm trong video." : "AI chưa đọc được mô tả. Hãy gõ tên địa điểm trong video.";
            } catch (Exception e) {
                log.warn("TikTok: AI trả dữ liệu lạ: {}", e.getMessage());
                names = List.of();
                warning = "AI chưa đọc được mô tả. Hãy gõ tên địa điểm trong video.";
            }
        }
        List<PlaceDto> all = data.places() == null ? List.of()
                : data.places().values().stream().filter(Objects::nonNull).flatMap(List::stream).toList();
        List<Candidate> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String n : names) {
            if (n == null || n.isBlank() || !seen.add(Texts.normalizeQuery(n))) continue;
            String name = n.strip();
            out.add(new Candidate(name, match(name, all), mapsSearch(name + " " + data.displayName())));
            if (out.size() >= 5) break;
        }
        return new ResolveResponse(caption.length() > 500 ? caption.substring(0, 500) + "…" : caption, author, thumb, out, aiUsed, warning);
    }

    /** Chỉ nhận link https của tiktok.com để server không bị dùng gọi địa chỉ khác. */
    static String checkUrl(String raw) {
        try {
            URI u = URI.create(raw.trim());
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            if (!"https".equalsIgnoreCase(u.getScheme()) || !(host.equals("tiktok.com") || host.endsWith(".tiktok.com"))) {
                throw new IllegalArgumentException("Chỉ nhận link video TikTok (https://www.tiktok.com/...)");
            }
            return u.toString();
        } catch (IllegalArgumentException e) {
            if (e.getMessage() != null && e.getMessage().startsWith("Chỉ nhận")) throw e;
            throw new IllegalArgumentException("Link không hợp lệ");
        }
    }

    private JsonNode fetch(String url) {
        try {
            JsonNode n = oembed.get()
                    .uri("/oembed?url=" + URLEncoder.encode(url, StandardCharsets.UTF_8))
                    .retrieve()
                    .body(JsonNode.class);
            if (n == null) throw new IllegalArgumentException("Không đọc được video này");
            return n;
        } catch (HttpClientErrorException e) {
            // 4xx: link sai, video riêng tư hoặc đã xóa
            throw new IllegalArgumentException("Không đọc được video này. Hãy dùng link video công khai dạng https://www.tiktok.com/@ten/video/...");
        } catch (RestClientException e) {
            log.info("TikTok oEmbed lỗi: {}", e.getMessage());
            throw new ExternalApiException("TikTok oEmbed lỗi: " + e.getMessage(), e);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AiNames(List<String> places) {}

    private List<String> extract(String caption, String destination) throws Exception {
        String prompt = """
                Mô tả của một video TikTok về du lịch %s:
                \"\"\"%s\"\"\"
                Liệt kê tên các địa điểm cụ thể (quán ăn, quán cafe, khách sạn, homestay, điểm tham quan) được nhắc đến.
                Chỉ lấy tên có trong mô tả, giữ nguyên cách viết, không thêm địa điểm khác. Tối đa 5. Không có thì trả mảng rỗng.
                Bỏ hashtag chung chung như #dalat, #travel.""".formatted(destination, caption.replace("\"\"\"", "\""));
        Map<String, Object> schema = Map.of("type", "object",
                "properties", Map.of("places", Map.of("type", "array", "items", Map.of("type", "string"))),
                "required", List.of("places"));
        AiNames r = mapper.readValue(GeminiJsonClient.jsonObject(
                ai.generate("Bạn trích xuất thông tin chính xác, không bịa.", prompt, schema, 0.1)), AiNames.class);
        if (r.places() == null) return List.of();
        String captionKey = Texts.normalizeQuery(caption);
        // chỉ giữ tên thật sự xuất hiện trong caption (chặn AI tự thêm)
        return r.places().stream().filter(p -> p != null && p.strip().length() >= 2)
                .filter(p -> captionKey.contains(Texts.normalizeQuery(p))).limit(5).toList();
    }

    /** Khớp tên với địa điểm trong dữ liệu điểm đến: trùng sau khi bỏ dấu, hoặc tên này chứa tên kia (từ 5 ký tự). */
    static PlaceDto match(String name, List<PlaceDto> places) {
        String key = Texts.normalizeQuery(name);
        if (key.length() < 3) return null;
        return places.stream()
                .filter(p -> {
                    String k = Texts.normalizeQuery(p.name());
                    return k.equals(key) || (key.length() >= 5 && k.length() >= 5 && (k.contains(key) || key.contains(k)));
                })
                .min(Comparator.comparingInt(p -> Math.abs(Texts.normalizeQuery(p.name()).length() - key.length())))
                .orElse(null);
    }

    static String mapsSearch(String q) {
        return "https://www.google.com/maps/search/?api=1&query=" + URLEncoder.encode(q, StandardCharsets.UTF_8);
    }
}
