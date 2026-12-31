package com.travelplanner.itinerary.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.dto.FoodGroup;
import com.travelplanner.destination.dto.PlaceCard;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.dto.TravelStyle;
import com.travelplanner.itinerary.dto.CostBasis;
import com.travelplanner.itinerary.dto.FoodNote;
import com.travelplanner.itinerary.dto.Itinerary;
import com.travelplanner.itinerary.dto.ItineraryDay;
import com.travelplanner.itinerary.dto.ItineraryItem;
import com.travelplanner.itinerary.dto.ItinerarySlot;
import com.travelplanner.itinerary.dto.Slot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Gọi Gemini (generateContent, structured output JSON) để sắp xếp lại bản nháp lịch trình theo
 * 4 buổi và viết mô tả ngắn. Backend kiểm tra lại mọi thứ AI trả về: placeId lạ bị loại,
 * ngày thiếu được bù từ bản nháp, lỗi/hết quota thì dùng lịch trình theo quy tắc.
 */
public class GeminiItineraryService implements ItineraryAi {

    private static final Logger log = LoggerFactory.getLogger(GeminiItineraryService.class);

    /** Tăng khi đổi prompt để lịch trình cũ trong cache không còn được dùng. */
    public static final String PROMPT_VERSION = "p2";

    private static final String SYSTEM = """
            Bạn là hướng dẫn viên du lịch người Việt, am hiểu địa phương, cẩn thận về chi phí và an toàn.
            Chỉ dùng địa điểm có trong dữ liệu được cung cấp, ghi đúng placeId. Không bịa tên quán, giá vé hay giờ mở cửa.
            Viết tiếng Việt, ngắn gọn.""";

    private final RestClient client;
    private final AppProperties.Gemini cfg;
    private final ObjectMapper mapper;

    public GeminiItineraryService(RestClient client, AppProperties.Gemini cfg, ObjectMapper mapper) {
        this.client = client;
        this.cfg = cfg;
        this.mapper = mapper;
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public Outcome refine(Input in) {
        Map<String, PlaceDto> allowed = allowedPlaces(in);
        try {
            String text = call(prompt(in));
            AiPlan plan = parse(text);
            Itinerary it = merge(plan, in, allowed);
            return new Outcome(it, foodNotes(plan, allowed), null);
        } catch (HttpClientErrorException.TooManyRequests e) {
            log.warn("Gemini hết quota tạm thời");
            return Outcome.failed("AI đang hết lượt miễn phí, tạm dùng lịch trình tự ghép. Thử lại sau ít phút.");
        } catch (Exception e) {
            log.warn("Gemini lỗi, dùng lịch trình theo quy tắc: {}", e.getMessage());
            return Outcome.failed("AI chưa xếp được lịch trình, đang dùng lịch trình tự ghép.");
        }
    }

    // ---------- Gọi API ----------

    String call(String prompt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", SYSTEM))));
        body.put("contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", prompt)))));
        body.put("generationConfig", Map.of(
                "responseMimeType", "application/json",
                "responseJsonSchema", schema(),
                "temperature", 0.4));
        try {
            JsonNode res = client.post()
                    .uri("/v1beta/models/{model}:generateContent", cfg.model())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            StringBuilder sb = new StringBuilder();
            if (res != null) {
                for (JsonNode part : res.path("candidates").path(0).path("content").path("parts")) {
                    sb.append(part.path("text").asText(""));
                }
            }
            if (sb.isEmpty()) throw new IllegalStateException("Gemini trả về rỗng");
            return sb.toString();
        } catch (HttpClientErrorException.TooManyRequests e) {
            throw e;
        } catch (RestClientException e) {
            throw new IllegalStateException("Gemini lỗi: " + e.getMessage(), e);
        }
    }

    static Map<String, Object> schema() {
        Map<String, Object> str = Map.of("type", "string");
        Map<String, Object> integer = Map.of("type", "integer");
        Map<String, Object> item = Map.of("type", "object",
                "properties", Map.of(
                        "placeId", Map.of("type", "string", "description", "id trong danh sách, hoặc chuỗi rỗng nếu không gắn địa điểm"),
                        "activity", str, "reason", str, "tip", str,
                        "estCostVnd", integer,
                        "costBasis", Map.of("type", "string", "enum", List.of("PER_PERSON", "PER_GROUP"))),
                "required", List.of("placeId", "activity"));
        Map<String, Object> slot = Map.of("type", "object",
                "properties", Map.of(
                        "slot", Map.of("type", "string", "enum", List.of("MORNING", "NOON", "AFTERNOON", "EVENING")),
                        "items", Map.of("type", "array", "items", item)),
                "required", List.of("slot", "items"));
        Map<String, Object> day = Map.of("type", "object",
                "properties", Map.of("dayIndex", integer, "title", str,
                        "slots", Map.of("type", "array", "items", slot)),
                "required", List.of("dayIndex", "title", "slots"));
        Map<String, Object> food = Map.of("type", "object",
                "properties", Map.of("placeId", str, "mustTryDish", str,
                        "pricePerPersonMin", integer, "pricePerPersonMax", integer,
                        "group", Map.of("type", "string", "enum", List.of("DAC_SAN", "DIA_PHUONG", "CAFE_VIEW"))),
                "required", List.of("placeId", "mustTryDish", "group"));
        return Map.of("type", "object",
                "properties", Map.of(
                        "summary", str,
                        "days", Map.of("type", "array", "items", day),
                        "foodNotes", Map.of("type", "array", "items", food),
                        "tips", Map.of("type", "array", "items", str)),
                "required", List.of("summary", "days", "foodNotes", "tips"));
    }

    String prompt(Input in) throws Exception {
        var r = in.request();
        List<Map<String, Object>> days = new ArrayList<>();
        for (ItineraryClusterer.DraftDay d : in.draft()) {
            var date = r.checkIn().plusDays(d.dayIndex() - 1L);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("dayIndex", d.dayIndex());
            m.put("date", date.toString());
            in.weather().stream().filter(w -> w.date().equals(date)).findFirst()
                    .ifPresent(w -> m.put("thoiTiet", RuleBasedItinerary.weatherNote(w)));
            in.golden().stream().filter(g -> g.date().equals(date)).findFirst()
                    .ifPresent(g -> m.put("goldenHour", g.morningStart() + "-" + g.morningEnd() + " và " + g.eveningStart() + "-" + g.eveningEnd()));
            m.put("diemThamQuan", brief(d.spots()));
            List<PlaceCard> meals = Stream.of(d.breakfast(), d.lunch(), d.cafe(), d.dinner()).filter(x -> x != null).toList();
            m.put("quanAnGanCum", brief(meals));
            days.add(m);
        }
        String styles = r.styles().stream().map(TravelStyle::label).collect(Collectors.joining(", "));
        return """
                Điểm đến: %s. Ngày %s đến %s (%d ngày %d đêm). Nhóm %d người. Ngân sách: %s. Phong cách: %s.
                Gu của nhóm (người dùng tự trả lời): %s

                Bản nháp theo ngày (các điểm trong một ngày đã gần nhau), JSON:
                %s

                Quán ăn khác có thể thay thế, JSON:
                %s

                Yêu cầu:
                1. Trả đúng %d ngày, mỗi ngày đủ 4 buổi MORNING, NOON, AFTERNOON, EVENING (buổi không có gì thì items rỗng).
                2. Ngày 1 nhận phòng khoảng 14:00; ngày cuối trả phòng trước 12:00.
                3. Chỉ dùng placeId có trong dữ liệu trên. Hoạt động không gắn địa điểm (di chuyển, nhận phòng) thì placeId = "".
                4. Ngày mưa nhiều: đưa điểm trong nhà vào ngày đó hoặc đổi với ngày khác, ghi lý do.
                5. Điểm ngắm cảnh xếp vào khung golden hour nếu hợp lý; phong cách Săn mây thì xếp trước bình minh.
                6. estCostVnd là chi phí ước tính, costBasis PER_PERSON hoặc PER_GROUP; không chắc thì bỏ trống.
                7. tip: lưu ý di chuyển, trang phục, giờ nên đến (ngắn).
                8. foodNotes: với từng quán đã dùng, gợi ý món nên thử, giá mỗi người ước tính, và nhóm
                   DAC_SAN (món đặc sản địa phương), DIA_PHUONG (quán ăn thường), CAFE_VIEW (quán cafe).
                9. tips: 3-5 lưu ý chung cho chuyến đi.
                10. Ưu tiên sắp xếp hợp gu của nhóm (nhịp đi, điều muốn tránh), nhưng vẫn chỉ dùng địa điểm trong dữ liệu.
                """.formatted(in.destination(), r.checkIn(), r.checkOut(), r.days(), r.nights(), r.people(),
                r.budgetLevel().label(), styles.isEmpty() ? "không chọn" : styles,
                in.taste() == null ? "không có" : in.taste(),
                mapper.writeValueAsString(days), mapper.writeValueAsString(brief(in.extraFoods())), r.days());
    }

    private static List<Map<String, Object>> brief(List<PlaceCard> cards) {
        return cards.stream().map(c -> {
            PlaceDto p = c.place();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("placeId", p.id());
            m.put("ten", p.name());
            m.put("loai", p.subCategory());
            if (p.address() != null) m.put("diaChi", p.address());
            if (p.openingHours() != null) m.put("gioMoCua", p.openingHours());
            if (p.cuisine() != null) m.put("amThuc", p.cuisine());
            m.put("cachTrungTamKm", p.distanceToCenterKm());
            return m;
        }).toList();
    }

    // ---------- Đọc và kiểm tra kết quả ----------

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AiItem(String placeId, String activity, String reason, String tip, Long estCostVnd, String costBasis) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AiSlot(String slot, List<AiItem> items) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AiDay(Integer dayIndex, String title, List<AiSlot> slots) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AiFood(String placeId, String mustTryDish, Long pricePerPersonMin, Long pricePerPersonMax, String group) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AiPlan(String summary, List<AiDay> days, List<AiFood> foodNotes, List<String> tips) {}

    AiPlan parse(String text) throws Exception {
        int a = text.indexOf('{'), b = text.lastIndexOf('}');
        if (a < 0 || b <= a) throw new IllegalStateException("Không có JSON");
        return mapper.readValue(text.substring(a, b + 1), AiPlan.class);
    }

    static Map<String, PlaceDto> allowedPlaces(Input in) {
        Map<String, PlaceDto> m = new HashMap<>();
        for (var d : in.draft()) {
            d.spots().forEach(c -> m.put(c.place().id(), c.place()));
            Stream.of(d.breakfast(), d.lunch(), d.cafe(), d.dinner()).filter(x -> x != null)
                    .forEach(c -> m.put(c.place().id(), c.place()));
        }
        in.extraFoods().forEach(c -> m.put(c.place().id(), c.place()));
        return m;
    }

    static Itinerary merge(AiPlan plan, Input in, Map<String, PlaceDto> allowed) {
        Map<Integer, AiDay> byIndex = new HashMap<>();
        if (plan.days() != null) {
            for (AiDay d : plan.days()) if (d != null && d.dayIndex() != null) byIndex.putIfAbsent(d.dayIndex(), d);
        }
        List<ItineraryDay> days = new ArrayList<>();
        int dropped = 0;
        for (ItineraryDay base : in.fallback().days()) {
            AiDay ai = byIndex.get(base.dayIndex());
            if (ai == null || ai.slots() == null) {
                days.add(base);                              // AI thiếu ngày này: giữ bản theo quy tắc
                continue;
            }
            Map<Slot, List<ItineraryItem>> slots = new EnumMap<>(Slot.class);
            for (Slot s : Slot.values()) slots.put(s, new ArrayList<>());
            int kept = 0;
            for (AiSlot s : ai.slots()) {
                Slot slot = parseSlot(s.slot());
                if (slot == null || s.items() == null) continue;
                for (AiItem it : s.items()) {
                    if (it == null || it.activity() == null || it.activity().isBlank()) continue;
                    String id = it.placeId() == null || it.placeId().isBlank() ? null : it.placeId();
                    PlaceDto p = id == null ? null : allowed.get(id);
                    if (id != null && p == null) {           // địa điểm AI tự nghĩ ra: bỏ
                        dropped++;
                        continue;
                    }
                    Long cost = it.estCostVnd() != null && it.estCostVnd() >= 0 && it.estCostVnd() < 50_000_000 ? it.estCostVnd() : null;
                    CostBasis basis = "PER_GROUP".equals(it.costBasis()) ? CostBasis.PER_GROUP : CostBasis.PER_PERSON;
                    Slot targetSlot = p == null ? slot : OpeningHours.adjustSlot(slot, p.openingHours(), base.date());
                    slots.get(targetSlot).add(new ItineraryItem(
                            p == null ? null : p.id(), p == null ? null : p.name(), p == null ? null : p.category(),
                            p == null ? null : p.lat(), p == null ? null : p.lon(),
                            it.activity(), it.reason(), it.tip(), cost, cost == null ? null : basis, "ai"));
                    kept++;
                }
            }
            if (kept == 0) {
                days.add(base);
                continue;
            }
            List<ItinerarySlot> list = new ArrayList<>();
            slots.forEach((k, v) -> list.add(new ItinerarySlot(k, List.copyOf(v))));
            String title = ai.title() == null || ai.title().isBlank() ? base.title() : ai.title();
            days.add(new ItineraryDay(base.dayIndex(), base.date(), title, base.weatherNote(), base.goldenHour(), list));
        }
        if (dropped > 0) log.info("Đã loại {} mục có placeId không hợp lệ từ Gemini", dropped);
        List<String> tips = plan.tips() == null || plan.tips().isEmpty() ? in.fallback().tips() : plan.tips().stream().limit(6).toList();
        String summary = plan.summary() == null || plan.summary().isBlank() ? in.fallback().summary() : plan.summary();
        return new Itinerary(summary, days, tips, true);
    }

    static List<FoodNote> foodNotes(AiPlan plan, Map<String, PlaceDto> allowed) {
        if (plan.foodNotes() == null) return List.of();
        List<FoodNote> out = new ArrayList<>();
        for (AiFood f : plan.foodNotes()) {
            if (f == null || f.placeId() == null) continue;
            PlaceDto p = allowed.get(f.placeId());
            if (p == null || (p.category() != PlaceCategory.FOOD && p.category() != PlaceCategory.CAFE)) continue;
            Long min = sane(f.pricePerPersonMin()), max = sane(f.pricePerPersonMax());
            if (min != null && max != null && min > max) {
                Long t = min;
                min = max;
                max = t;
            }
            FoodGroup g;
            try {
                g = f.group() == null ? null : FoodGroup.valueOf(f.group());
            } catch (IllegalArgumentException e) {
                g = null;
            }
            out.add(new FoodNote(p.id(), f.mustTryDish(), min, max, g));
        }
        return out;
    }

    private static Long sane(Long v) {
        return v != null && v > 0 && v < 5_000_000 ? v : null;
    }

    private static Slot parseSlot(String s) {
        try {
            return s == null ? null : Slot.valueOf(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
