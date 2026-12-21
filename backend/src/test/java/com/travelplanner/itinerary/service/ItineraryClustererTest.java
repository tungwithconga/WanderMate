package com.travelplanner.itinerary.service;

import com.travelplanner.common.Geo;
import com.travelplanner.destination.dto.PlaceCard;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.travelplanner.itinerary.service.ItineraryTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class ItineraryClustererTest {

    @Test
    void oneDraftDayPerTripDayWithMeals() {
        var draft = ItineraryClusterer.draft(4, spots(), foods(), List.of(), C_LAT, C_LON);
        assertEquals(4, draft.size());
        assertNull(draft.get(0).breakfast(), "ngày đầu đến nơi buổi chiều, không có bữa sáng");
        draft.forEach(d -> assertNotNull(d.lunch(), "ngày " + d.dayIndex() + " phải có bữa trưa"));
        assertNull(draft.get(3).dinner(), "ngày cuối về, không có bữa tối");
    }

    @Test
    void nearbySpotsLandOnTheSameDay() {
        var draft = ItineraryClusterer.draft(3, spots(), foods(), List.of(), C_LAT, C_LON);
        for (var d : draft) {
            List<PlaceCard> s = d.spots();
            for (int i = 1; i < s.size(); i++) {
                double km = Geo.distanceKm(s.get(0).place().lat(), s.get(0).place().lon(), s.get(i).place().lat(), s.get(i).place().lon());
                assertTrue(km < 3, "ngày " + d.dayIndex() + " có 2 điểm cách nhau " + km + " km");
            }
        }
    }

    @Test
    void respectsDailyCapacityAndNoDuplicates() {
        var manyFoods = new java.util.ArrayList<>(foods());
        manyFoods.add(card("fx1", com.travelplanner.destination.dto.PlaceCategory.FOOD, 11.95, 108.46));
        manyFoods.add(card("fx2", com.travelplanner.destination.dto.PlaceCategory.FOOD, 11.93, 108.44));
        var draft = ItineraryClusterer.draft(3, spots(), manyFoods, List.of(), C_LAT, C_LON);
        assertTrue(draft.get(0).spots().size() <= ItineraryClusterer.FIRST_DAY);
        assertTrue(draft.get(2).spots().size() <= ItineraryClusterer.LAST_DAY);
        Set<String> seen = new HashSet<>();
        draft.forEach(d -> d.spots().forEach(p -> assertTrue(seen.add(p.place().id()), "trùng " + p.place().id())));
        Set<String> meals = new HashSet<>();
        draft.forEach(d -> java.util.stream.Stream.of(d.breakfast(), d.lunch(), d.dinner())
                .filter(x -> x != null).forEach(p -> assertTrue(meals.add(p.place().id()), "quán lặp lại " + p.place().id())));
        // 3 ngày cần 2 + 3 + 2 = 7 bữa, có 8 quán: không quán nào lặp lại
    }

    @Test
    void reusesRestaurantsWhenThereAreTooFew() {
        var draft = ItineraryClusterer.draft(5, spots(), foods().subList(0, 2), List.of(), C_LAT, C_LON);
        draft.forEach(d -> assertNotNull(d.lunch(), "ngày " + d.dayIndex() + " vẫn có bữa trưa"));
    }

    @Test
    void worksWithNoSpots() {
        var draft = ItineraryClusterer.draft(2, List.of(), foods(), List.of(), C_LAT, C_LON);
        assertEquals(2, draft.size());
        assertTrue(draft.get(0).spots().isEmpty());
    }
}
