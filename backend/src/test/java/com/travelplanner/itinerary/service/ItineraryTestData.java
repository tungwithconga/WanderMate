package com.travelplanner.itinerary.service;

import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.PlaceCard;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.dto.SuggestRequest;
import com.travelplanner.destination.dto.TravelStyle;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

final class ItineraryTestData {

    static final double C_LAT = 11.94, C_LON = 108.45;

    private ItineraryTestData() {
    }

    static PlaceCard card(String id, PlaceCategory cat, double lat, double lon) {
        return PlaceCard.of(new PlaceDto(id, "Nơi " + id, cat, null, lat, lon, null, 1, null, null, null, null,
                List.of(), null, "test"));
    }

    /** Hai cụm điểm cách nhau ~10 km: phía bắc (n*) và phía nam (s*). */
    static List<PlaceCard> spots() {
        return List.of(
                card("n1", PlaceCategory.SPOT, 12.00, 108.45), card("s1", PlaceCategory.SPOT, 11.90, 108.45),
                card("n2", PlaceCategory.SPOT, 12.001, 108.451), card("s2", PlaceCategory.SPOT, 11.901, 108.451),
                card("n3", PlaceCategory.SPOT, 12.002, 108.449), card("s3", PlaceCategory.SPOT, 11.899, 108.449));
    }

    static List<PlaceCard> foods() {
        return List.of(card("fn1", PlaceCategory.FOOD, 12.0, 108.46), card("fn2", PlaceCategory.FOOD, 12.0, 108.44),
                card("fs1", PlaceCategory.FOOD, 11.9, 108.46), card("fs2", PlaceCategory.FOOD, 11.9, 108.44),
                card("fc", PlaceCategory.FOOD, 11.94, 108.45), card("fc2", PlaceCategory.FOOD, 11.95, 108.45));
    }

    static SuggestRequest req(int nights) {
        LocalDate d = LocalDate.of(2027, 3, 1);
        return new SuggestRequest(d, d.plusDays(nights), 4, BudgetLevel.TRUNG_BINH, Set.of(TravelStyle.KHAM_PHA));
    }
}
