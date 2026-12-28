package com.travelplanner.itinerary.service;

import com.travelplanner.destination.dto.GoldenHour;
import com.travelplanner.destination.dto.PlaceCard;
import com.travelplanner.destination.dto.SuggestRequest;
import com.travelplanner.destination.dto.TravelStyle;
import com.travelplanner.destination.dto.WeatherDay;
import com.travelplanner.destination.service.PriceRules;
import com.travelplanner.itinerary.dto.CostBasis;
import com.travelplanner.itinerary.dto.Itinerary;
import com.travelplanner.itinerary.dto.ItineraryDay;
import com.travelplanner.itinerary.dto.ItineraryItem;
import com.travelplanner.itinerary.dto.ItinerarySlot;
import com.travelplanner.itinerary.dto.Slot;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Dựng lịch trình đầy đủ từ bản nháp mà không cần AI (dùng khi không có Gemini hoặc Gemini lỗi). */
public final class RuleBasedItinerary {

    static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private RuleBasedItinerary() {
    }

    public static Itinerary build(String destination, SuggestRequest req, List<ItineraryClusterer.DraftDay> draft,
                                  List<WeatherDay> weather, List<GoldenHour> golden, PriceRules prices) {
        long mealPerPerson = prices.dailyPerPerson(req.budgetLevel())[0] / 3;
        List<ItineraryDay> days = new ArrayList<>();
        int n = draft.size();
        for (ItineraryClusterer.DraftDay d : draft) {
            LocalDate date = req.checkIn().plusDays(d.dayIndex() - 1L);
            GoldenHour g = golden.stream().filter(x -> x.date().equals(date)).findFirst().orElse(null);
            WeatherDay w = weather.stream().filter(x -> x.date().equals(date)).findFirst().orElse(null);
            boolean first = d.dayIndex() == 1, last = d.dayIndex() == n && n > 1;

            Map<Slot, List<ItineraryItem>> s = new EnumMap<>(Slot.class);
            for (Slot sl : Slot.values()) s.put(sl, new ArrayList<>());
            List<PlaceCard> spots = new ArrayList<>(d.spots());

            if (first) {
                s.get(Slot.MORNING).add(free("Di chuyển tới " + destination + ", gửi hành lý", "Nhận phòng thường từ 14:00"));
            } else {
                if (d.breakfast() != null) s.get(Slot.MORNING).add(meal(d.breakfast(), "Ăn sáng", mealPerPerson));
                if (!spots.isEmpty()) s.get(Slot.MORNING).add(spot(spots.remove(0), g, true, req));
            }
            if (d.lunch() != null) s.get(Slot.NOON).add(meal(d.lunch(), "Ăn trưa", mealPerPerson));
            if (last) s.get(Slot.NOON).add(free("Trả phòng", "Thường trước 12:00, có thể gửi hành lý ở lễ tân"));
            if (first) s.get(Slot.AFTERNOON).add(free("Nhận phòng, nghỉ ngơi", null));
            for (PlaceCard p : spots) s.get(Slot.AFTERNOON).add(spot(p, g, false, req));
            if (d.cafe() != null) s.get(Slot.AFTERNOON).add(meal(d.cafe(), "Cà phê nghỉ chân", mealPerPerson / 2));
            if (last) s.get(Slot.AFTERNOON).add(free("Mua đặc sản làm quà, lên đường về", null));
            if (d.dinner() != null) s.get(Slot.EVENING).add(meal(d.dinner(), "Ăn tối", mealPerPerson));

            List<ItinerarySlot> slots = new ArrayList<>();
            s.forEach((k, v) -> slots.add(new ItinerarySlot(k, List.copyOf(v))));
            String title = first ? "Đến nơi, làm quen " + destination : last ? "Mua quà và trở về" : "Khám phá ngày " + d.dayIndex();
            days.add(new ItineraryDay(d.dayIndex(), date, title, weatherNote(w), g, slots));
        }
        List<String> tips = new ArrayList<>();
        tips.add("Mở bản đồ của từng địa điểm để xem giờ mở cửa trước khi đi.");
        if (weather.stream().anyMatch(WeatherDay::rainy)) tips.add("Có ngày dự báo mưa: mang áo mưa, ưu tiên điểm trong nhà vào ngày đó.");
        if (req.has(TravelStyle.SAN_MAY)) tips.add("Săn mây cần có mặt trước giờ mặt trời mọc; hỏi chủ nhà nghỉ về điểm ngắm và đường đi.");
        String summary = String.format("Lịch trình %d ngày %d đêm ở %s cho %d người, các điểm gần nhau được xếp chung một ngày.",
                req.days(), req.nights(), destination, req.people());
        return new Itinerary(summary, days, tips, false);
    }

    static String weatherNote(WeatherDay w) {
        if (w == null || !w.available()) return null;
        String t = w.tempMin() != null && w.tempMax() != null
                ? String.format(" %.0f–%.0f°C", w.tempMin(), w.tempMax()) : "";
        String r = w.rainChance() != null ? ", khả năng mưa " + w.rainChance() + "%" : "";
        String ref = WeatherDay.SOURCE_HISTORICAL_AVG.equals(w.dataSource())
                ? " (tham khảo " + (w.historicalYears() != null ? w.historicalYears() : 3) + " năm)" : "";
        return w.description() + t + r + ref;
    }

    private static ItineraryItem free(String activity, String tip) {
        return new ItineraryItem(null, null, null, null, null, activity, null, tip, null, null, "rule");
    }

    private static ItineraryItem meal(PlaceCard c, String what, long perPerson) {
        return new ItineraryItem(c.place().id(), c.place().name(), c.place().category(), c.place().lat(), c.place().lon(),
                what + ": " + c.place().name(), null, c.place().openingHours() != null ? "Giờ mở cửa: " + c.place().openingHours() : null,
                perPerson > 0 ? perPerson : null, CostBasis.PER_PERSON, "rule");
    }

    private static ItineraryItem spot(PlaceCard c, GoldenHour g, boolean morning, SuggestRequest req) {
        String tip = null;
        if (g != null) {
            tip = morning
                    ? "Ánh sáng đẹp " + g.morningStart().format(HM) + "–" + g.morningEnd().format(HM)
                    : "Ánh sáng đẹp " + g.eveningStart().format(HM) + "–" + g.eveningEnd().format(HM);
            if (g.estimated()) tip += " (ước tính)";
        }
        return new ItineraryItem(c.place().id(), c.place().name(), c.place().category(), c.place().lat(), c.place().lon(),
                "Tham quan: " + c.place().name(), null, tip, null, null, "rule");
    }
}
