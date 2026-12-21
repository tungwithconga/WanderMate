package com.travelplanner.itinerary.service;

import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.SuggestRequest;
import com.travelplanner.destination.dto.TravelStyle;
import com.travelplanner.destination.service.PriceRules;
import com.travelplanner.itinerary.dto.CostSummary;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CostAndHashTest {

    @Test
    void costLinesAddUpAndSplitPerPerson() {
        LocalDate d = LocalDate.of(2027, 1, 1);
        CostSummary c = new CostEstimator(new PriceRules())
                .estimate(new SuggestRequest(d, d.plusDays(2), 3, BudgetLevel.TIET_KIEM, Set.of()));
        long sum = c.lines().stream().mapToLong(CostSummary.Line::amount).sum();
        assertEquals(sum, c.total());
        // 2 phòng × 2 đêm × 375.000 + (200k+80k+100k) × 3 người × 3 ngày
        assertEquals(2 * 2 * 375_000 + 380_000L * 3 * 3, c.total());
        assertEquals(Math.round(c.total() / 3.0 / 1000) * 1000, c.perPerson());
    }

    @Test
    void hashIgnoresStyleOrderButNotCriteria() {
        LocalDate d = LocalDate.of(2027, 1, 1);
        var a = new SuggestRequest(d, d.plusDays(2), 3, BudgetLevel.TIET_KIEM, Set.of(TravelStyle.AM_THUC, TravelStyle.SAN_MAY));
        var b = new SuggestRequest(d, d.plusDays(2), 3, BudgetLevel.TIET_KIEM, Set.of(TravelStyle.SAN_MAY, TravelStyle.AM_THUC));
        var c = new SuggestRequest(d, d.plusDays(2), 4, BudgetLevel.TIET_KIEM, Set.of(TravelStyle.SAN_MAY, TravelStyle.AM_THUC));
        assertEquals(ItineraryService.hash("k", a), ItineraryService.hash("k", b));
        assertNotEquals(ItineraryService.hash("k", a), ItineraryService.hash("k", c));
    }

    @Test
    void hashChangesWithTasteButStaysSameWithout() {
        var a = new SuggestRequest(LocalDate.of(2027, 1, 14), LocalDate.of(2027, 1, 17), 10, BudgetLevel.TRUNG_BINH, Set.of());
        assertEquals(ItineraryService.hash("k", a), ItineraryService.hash("k", a, null));
        assertNotEquals(ItineraryService.hash("k", a), ItineraryService.hash("k", a, "Nhóm thích ăn cay"));
    }
}
