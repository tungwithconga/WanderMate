package com.travelplanner.itinerary.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.dto.FoodGroup;
import com.travelplanner.destination.dto.PlaceCard;
import com.travelplanner.destination.dto.SuggestRequest;
import com.travelplanner.destination.dto.SuggestResponse;
import com.travelplanner.destination.dto.TravelStyle;
import com.travelplanner.destination.service.PriceRules;
import com.travelplanner.destination.service.SuggestService;
import com.travelplanner.itinerary.dto.CostSummary;
import com.travelplanner.itinerary.dto.Itinerary;
import com.travelplanner.itinerary.dto.ItineraryRequest;
import com.travelplanner.itinerary.dto.ItineraryResponse;
import com.travelplanner.itinerary.entity.ItineraryCacheEntity;
import com.travelplanner.itinerary.repository.ItineraryCacheRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Tạo lịch trình: lấy gợi ý đã lọc -> gom cụm theo ngày -> (Gemini tinh chỉnh) -> ước tính chi phí.
 * Lịch trình AI được lưu đệm 14 ngày theo tiêu chí; tiêu chí trùng thì không gọi Gemini lần hai.
 */
@Service
public class ItineraryService {

    private static final Logger log = LoggerFactory.getLogger(ItineraryService.class);

    private final SuggestService suggestService;
    private final ItineraryAi ai;
    private final CostEstimator costs;
    private final PriceRules prices;
    private final ItineraryCacheRepository cacheRepo;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final Duration ttl;

    public ItineraryService(SuggestService suggestService, ItineraryAi ai, CostEstimator costs, PriceRules prices,
                            ItineraryCacheRepository cacheRepo, ObjectMapper mapper, Clock clock, AppProperties props) {
        this.suggestService = suggestService;
        this.ai = ai;
        this.costs = costs;
        this.prices = prices;
        this.cacheRepo = cacheRepo;
        this.mapper = mapper;
        this.clock = clock;
        this.ttl = Duration.ofDays(props.cache().itineraryTtlDays());
    }

    public ItineraryResponse create(String key, ItineraryRequest req) {
        SuggestRequest criteria = req.toSuggest();
        String hash = hash(key, criteria, req.tasteOrNull());
        if (!req.regenerate()) {
            Optional<ItineraryResponse> hit = cached(hash);
            if (hit.isPresent()) return hit.get();
        }

        SuggestResponse s = suggestService.suggest(key, criteria).body();
        List<String> warnings = new ArrayList<>(s.warnings());
        List<PlaceCard> foods = new ArrayList<>();
        foods.addAll(s.foods().getOrDefault(FoodGroup.DAC_SAN, List.of()));
        foods.addAll(s.foods().getOrDefault(FoodGroup.DIA_PHUONG, List.of()));
        List<PlaceCard> cafes = s.foods().getOrDefault(FoodGroup.CAFE_VIEW, List.of());

        String dest = s.destination().displayName();
        var draft = ItineraryClusterer.draft(criteria.days(), s.spots(), foods, cafes,
                s.destination().lat(), s.destination().lon());
        Itinerary rule = RuleBasedItinerary.build(dest, criteria, draft, s.weather(), s.goldenHours(), prices);
        if (s.spots().isEmpty()) warnings.add("Chưa có dữ liệu điểm tham quan cho nơi này, lịch trình chủ yếu là ăn uống.");

        CostSummary cost = costs.estimate(criteria);
        ItineraryResponse result;
        if (ai.enabled()) {
            List<PlaceCard> extra = foods.stream().limit(20).toList();
            ItineraryAi.Outcome out = ai.refine(new ItineraryAi.Input(dest, criteria, draft, extra, s.weather(),
                    s.goldenHours(), rule, req.tasteOrNull()));
            if (out.itinerary() != null) {
                result = new ItineraryResponse(out.itinerary(), cost, out.foodNotes(), true, false, List.copyOf(warnings));
                save(hash, key, result);
                return result;
            }
            if (out.warning() != null) warnings.add(out.warning());
        }
        return new ItineraryResponse(rule, cost, List.of(), false, false, List.copyOf(warnings));
    }

    private Optional<ItineraryResponse> cached(String hash) {
        return cacheRepo.findById(hash)
                .filter(e -> e.getCreatedAt().isAfter(clock.instant().minus(ttl)))
                .flatMap(e -> {
                    try {
                        return Optional.of(mapper.treeToValue(e.getPayload(), ItineraryResponse.class)
                                .withCached(true, List.of()));
                    } catch (Exception ex) {
                        return Optional.empty();
                    }
                });
    }

    void save(String hash, String key, ItineraryResponse r) {
        try {
            JsonNode payload = mapper.valueToTree(r.withCached(false, List.of()));
            ItineraryCacheEntity e = cacheRepo.findById(hash).orElse(null);
            if (e == null) cacheRepo.save(new ItineraryCacheEntity(hash, key, payload, clock.instant()));
            else {
                e.replace(payload, clock.instant());
                cacheRepo.save(e);
            }
        } catch (RuntimeException ex) {
            log.warn("Không lưu được lịch trình vào cache: {}", ex.getMessage());
        }
    }

    /** Khóa cache: điểm đến + ngày + số người + ngân sách + phong cách + gu (nếu có) + phiên bản prompt. */
    static String hash(String key, SuggestRequest r) {
        return hash(key, r, null);
    }

    static String hash(String key, SuggestRequest r, String taste) {
        TreeSet<String> styles = new TreeSet<>();
        for (TravelStyle s : r.styles()) styles.add(s.name());
        String raw = String.join("|", key, r.checkIn().toString(), r.checkOut().toString(),
                String.valueOf(r.people()), r.budgetLevel().name(), String.join(",", styles),
                GeminiItineraryService.PROMPT_VERSION) + (taste == null ? "" : "|" + taste);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Dọn lịch trình hết hạn mỗi đêm để database Free không phình. */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purgeExpired() {
        int n = cacheRepo.deleteOlderThan(clock.instant().minus(ttl));
        if (n > 0) log.info("Đã xóa {} lịch trình hết hạn", n);
    }
}
