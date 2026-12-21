package com.travelplanner.destination.service;

import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.GoldenHour;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.dto.PriceRange;
import com.travelplanner.destination.dto.SuggestRequest;
import com.travelplanner.destination.dto.WeatherDay;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuggestRulesTest {

    static PlaceDto stay(String id, String sub, double km) {
        return new PlaceDto(id, id, PlaceCategory.STAY, sub, 0, 0, null, km, null, null, null, null, List.of(), null, "test");
    }

    static SuggestRequest req(BudgetLevel level) {
        LocalDate d = LocalDate.of(2027, 1, 10);
        return new SuggestRequest(d, d.plusDays(3), 4, level, Set.of());
    }

    @Test
    void budgetLevelDecidesStayTypeOrder() {
        List<PlaceDto> all = List.of(stay("hotel", "accommodation.hotel", 0.5),
                stay("hostel", "accommodation.hostel", 2.0), stay("guest", "accommodation.guest_house", 1.0));
        assertEquals("hostel", SuggestService.stays(all, req(BudgetLevel.TIET_KIEM)).get(0).id());
        assertEquals("hotel", SuggestService.stays(all, req(BudgetLevel.CAO_CAP)).get(0).id());
    }

    @Test
    void sameTypeSortedByDistance() {
        List<PlaceDto> all = List.of(stay("far", "accommodation.hotel", 5), stay("near", "accommodation.hotel", 1));
        assertEquals("near", SuggestService.stays(all, req(BudgetLevel.TRUNG_BINH)).get(0).id());
    }

    @Test
    void specialtyDetectedFromDishNames() {
        PlaceDto banh = new PlaceDto("1", "Bánh căn Nhà Chung", PlaceCategory.FOOD, null, 0, 0, null, 1, null, null, null, null, List.of(), null, "t");
        PlaceDto other = new PlaceDto("2", "Nhà hàng Hoa Mai", PlaceCategory.FOOD, null, 0, 0, null, 1, null, null, null, null, List.of(), null, "t");
        assertTrue(SuggestService.isSpecialty(banh));
        assertFalse(SuggestService.isSpecialty(other));
    }

    @Test
    void stayPriceDependsOnLevelAndType() {
        PriceRules rules = new PriceRules();
        PriceRange hotel = rules.stayPerNight(BudgetLevel.TRUNG_BINH, "accommodation.hotel");
        PriceRange hostel = rules.stayPerNight(BudgetLevel.TRUNG_BINH, "accommodation.hostel");
        assertEquals(600_000, hotel.min());
        assertTrue(hostel.max() < hotel.max());
        assertEquals("rule", hotel.source());
    }

    @Test
    void goldenHourUsesForecastWhenAvailableElseEstimates() {
        LocalDate d1 = LocalDate.of(2027, 1, 10);
        WeatherDay w = new WeatherDay(d1, 0, "Trời quang", 15.0, 24.0, 0,
                LocalDateTime.of(d1, LocalTime.of(6, 0)), LocalDateTime.of(d1, LocalTime.of(17, 30)));
        List<GoldenHour> g = GoldenHourCalculator.forTrip(d1, d1.plusDays(1), 11.94, 108.45, List.of(w));
        assertEquals(2, g.size());
        assertEquals(LocalTime.of(7, 0), g.get(0).morningEnd());
        assertEquals(LocalTime.of(16, 30), g.get(0).eveningStart());
        assertFalse(g.get(0).estimated());
        assertTrue(g.get(1).estimated());
    }

    @Test
    void sunCalculatorMatchesHanoiSolstice() {
        var t = SunCalculator.compute(LocalDate.of(2026, 6, 21), 21.0285, 105.8542, 420).orElseThrow();
        assertTrue(Math.abs(t.sunrise().toSecondOfDay() - LocalTime.of(5, 13).toSecondOfDay()) < 10 * 60, "mọc " + t.sunrise());
        assertTrue(Math.abs(t.sunset().toSecondOfDay() - LocalTime.of(18, 42).toSecondOfDay()) < 10 * 60, "lặn " + t.sunset());
    }
}
