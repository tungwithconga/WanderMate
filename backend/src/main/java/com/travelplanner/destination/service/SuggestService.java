package com.travelplanner.destination.service;

import com.travelplanner.common.Texts;
import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.CacheStatus;
import com.travelplanner.destination.dto.DestinationData;
import com.travelplanner.destination.dto.DestinationLoad;
import com.travelplanner.destination.dto.DestinationSummary;
import com.travelplanner.destination.dto.FoodGroup;
import com.travelplanner.destination.dto.GoldenHour;
import com.travelplanner.destination.dto.PlaceCard;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.dto.SuggestRequest;
import com.travelplanner.destination.dto.SuggestResponse;
import com.travelplanner.destination.dto.TravelStyle;
import com.travelplanner.destination.dto.WeatherDay;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Lọc và xếp hạng dữ liệu thô đã cache theo tiêu chí người dùng. Không gọi API địa điểm,
 * nên đổi ngày/ngân sách/phong cách không tốn thêm credits Geoapify.
 */
@Service
public class SuggestService {

    /** Thứ tự ưu tiên loại chỗ ở theo mức ngân sách. */
    static final Map<BudgetLevel, List<String>> STAY_PREFERENCE = Map.of(
            BudgetLevel.TIET_KIEM, List.of("accommodation.hostel", "accommodation.guest_house", "accommodation.motel", "accommodation.hotel", "accommodation.apartment"),
            BudgetLevel.TRUNG_BINH, List.of("accommodation.hotel", "accommodation.guest_house", "accommodation.apartment", "accommodation.motel", "accommodation.hostel"),
            BudgetLevel.CAO_CAP, List.of("accommodation.hotel", "accommodation.apartment", "accommodation.guest_house", "accommodation.motel", "accommodation.hostel"));

    /** Từ khóa món đặc trưng (đã bỏ dấu) trong tên quán -> nhóm "Đặc sản phải thử". */
    static final List<String> DISH_WORDS = List.of(
            "banh", "bun", "pho", "lau", "nem", "com ", "com tam", "hai san", "oc ", "mi quang", "cao lau",
            "hu tieu", "chao", "che ", "goi", "nuong", "dac san", "xoi", "ga ", "bo ", "de ", "ca ", "cha ca");

    static final List<String> VIEW_WORDS = List.of("doi", "nui", "deo", "dinh", "hill", "peak", "view", "langbiang", "may");

    private final DestinationService destinations;
    private final WeatherService weatherService;
    private final PriceRules prices;
    private final BookingLinks links;
    private final Clock clock;

    public SuggestService(DestinationService destinations, WeatherService weatherService, PriceRules prices,
                          BookingLinks links, Clock clock) {
        this.destinations = destinations;
        this.weatherService = weatherService;
        this.prices = prices;
        this.links = links;
        this.clock = clock;
    }

    public record Result(SuggestResponse body, CacheStatus status) {}

    public Result suggest(String key, SuggestRequest req) {
        if (req.checkIn().isBefore(LocalDate.now(clock))) {
            throw new IllegalArgumentException("Ngày nhận phòng không được ở quá khứ");
        }
        DestinationLoad load = destinations.loadByKey(key);
        DestinationData d = load.data();
        List<String> warnings = new ArrayList<>(load.warnings());

        List<WeatherDay> weather = weatherService.forecast(d.lat(), d.lon(), req.checkIn(), req.checkOut())
                .orElseGet(() -> {
                    warnings.add("Chưa lấy được dự báo thời tiết.");
                    return List.of();
                });
        boolean beyondForecast = req.checkOut().isAfter(LocalDate.now(clock).plusDays(15));
        boolean hasHistorical = weather.stream().anyMatch(w -> WeatherDay.SOURCE_HISTORICAL_AVG.equals(w.dataSource()));
        if (beyondForecast && !hasHistorical) {
            warnings.add("Thời tiết chỉ dự báo được trong 16 ngày tới; các ngày xa hơn chưa có dự báo.");
        }
        List<GoldenHour> golden = GoldenHourCalculator.forTrip(req.checkIn(), req.checkOut(), d.lat(), d.lon(), weather);

        int rooms = BookingLinks.rooms(req.people());
        String dest = d.displayName();

        List<PlaceCard> stays = stays(d.of(PlaceCategory.STAY), req).stream()
                .map(p -> PlaceCard.of(p)
                        .withPrice(prices.stayPerNight(req.budgetLevel(), p.subCategory()))
                        .withBookingUrl(links.booking(p.name() + ", " + dest, req.checkIn(), req.checkOut(), req.people(), rooms)))
                .toList();

        Map<FoodGroup, List<PlaceCard>> foods = foods(d, req);
        List<PlaceCard> spots = spots(d.of(PlaceCategory.SPOT), req).stream().map(PlaceCard::of).toList();
        List<PlaceCard> services = top(d.of(PlaceCategory.SERVICE), 8, p -> -p.distanceToCenterKm())
                .stream().map(PlaceCard::of).toList();

        if (d.demo()) warnings.add(0, "Đang chạy chế độ demo: mọi điểm đến đều hiện dữ liệu mẫu Đà Lạt.");

        DestinationSummary summary = summary(load);
        SuggestResponse body = new SuggestResponse(summary, req, weather, golden, stays, services,
                prices.serviceTips(dest, req.people(), links), foods, spots,
                new SuggestResponse.Links(
                        links.booking(dest, req.checkIn(), req.checkOut(), req.people(), rooms),
                        links.agoda(dest, req.checkIn(), req.checkOut(), req.people(), rooms),
                        links.googleHotels(dest)),
                List.copyOf(warnings));
        return new Result(body, load.status());
    }

    public static DestinationSummary summary(DestinationLoad load) {
        DestinationData d = load.data();
        Map<PlaceCategory, Integer> counts = new EnumMap<>(PlaceCategory.class);
        for (PlaceCategory c : PlaceCategory.values()) counts.put(c, d.of(c).size());
        return new DestinationSummary(d.key(), d.displayName(), d.lat(), d.lon(), d.cover(), counts, d.demo(),
                load.status(), load.cachedAt(), load.warnings());
    }

    static List<PlaceDto> stays(List<PlaceDto> all, SuggestRequest req) {
        List<String> pref = STAY_PREFERENCE.get(req.budgetLevel());
        Comparator<PlaceDto> order = Comparator
                .comparingInt((PlaceDto p) -> {
                    int i = pref.indexOf(p.subCategory());
                    return i < 0 ? pref.size() : i;
                })
                .thenComparingDouble(p -> req.has(TravelStyle.NGHI_DUONG) ? -richness(p) : p.distanceToCenterKm());
        return all.stream().sorted(order).limit(12).toList();
    }

    static Map<FoodGroup, List<PlaceCard>> foods(DestinationData d, SuggestRequest req) {
        int perGroup = req.has(TravelStyle.AM_THUC) ? 15 : 10;
        List<PlaceDto> dacSan = new ArrayList<>();
        List<PlaceDto> local = new ArrayList<>();
        for (PlaceDto p : d.of(PlaceCategory.FOOD)) {
            (isSpecialty(p) ? dacSan : local).add(p);
        }
        ToDoubleFunction<PlaceDto> score = p -> richness(p) - p.distanceToCenterKm() * 0.3;
        Map<FoodGroup, List<PlaceCard>> out = new EnumMap<>(FoodGroup.class);
        out.put(FoodGroup.DAC_SAN, cards(top(dacSan, perGroup, score), FoodGroup.DAC_SAN));
        out.put(FoodGroup.DIA_PHUONG, cards(top(local, perGroup, score), FoodGroup.DIA_PHUONG));
        out.put(FoodGroup.CAFE_VIEW, cards(top(d.of(PlaceCategory.CAFE), perGroup, p -> score.applyAsDouble(p)
                + (p.facilities().contains("outdoor_seating") ? 1 : 0)), FoodGroup.CAFE_VIEW));
        return out;
    }

    static boolean isSpecialty(PlaceDto p) {
        String n = " " + Texts.fold(p.name()) + " ";
        return DISH_WORDS.stream().anyMatch(n::contains);
    }

    static List<PlaceDto> spots(List<PlaceDto> all, SuggestRequest req) {
        int limit = req.has(TravelStyle.KHAM_PHA) || req.has(TravelStyle.SAN_MAY) ? 15 : 10;
        return top(all, limit, p -> richness(p) + (p.wikidata() != null ? 2 : 0) - p.distanceToCenterKm() * 0.2
                + (req.has(TravelStyle.SAN_MAY) && isViewpoint(p) ? 3 : 0));
    }

    static boolean isViewpoint(PlaceDto p) {
        String n = Texts.fold(p.name());
        return VIEW_WORDS.stream().anyMatch(n::contains);
    }

    /** Địa điểm có nhiều thông tin trên OSM thường là nơi quen thuộc hơn (không có điểm đánh giá để dựa vào). */
    static double richness(PlaceDto p) {
        double s = 0;
        if (p.openingHours() != null) s += 1;
        if (p.website() != null) s += 1;
        if (p.phone() != null) s += 0.5;
        if (p.cuisine() != null) s += 0.5;
        if (p.wikidata() != null) s += 2;
        if (p.address() != null) s += 0.3;
        return s;
    }

    private static List<PlaceDto> top(List<PlaceDto> list, int n, ToDoubleFunction<PlaceDto> score) {
        return list.stream().sorted(Comparator.comparingDouble(score).reversed()).limit(n).toList();
    }

    private static List<PlaceCard> cards(List<PlaceDto> list, FoodGroup g) {
        return list.stream().map(p -> PlaceCard.of(p).withFoodGroup(g)).toList();
    }
}
