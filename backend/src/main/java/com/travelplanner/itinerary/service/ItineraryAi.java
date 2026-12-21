package com.travelplanner.itinerary.service;

import com.travelplanner.destination.dto.GoldenHour;
import com.travelplanner.destination.dto.PlaceCard;
import com.travelplanner.destination.dto.SuggestRequest;
import com.travelplanner.destination.dto.WeatherDay;
import com.travelplanner.itinerary.dto.FoodNote;
import com.travelplanner.itinerary.dto.Itinerary;

import java.util.List;

/** AI tinh chỉnh bản nháp lịch trình. Bản không có key luôn trả về "không có kết quả". */
public interface ItineraryAi {

    record Input(String destination, SuggestRequest request, List<ItineraryClusterer.DraftDay> draft,
                 List<PlaceCard> extraFoods, List<WeatherDay> weather, List<GoldenHour> golden,
                 Itinerary fallback, String taste) {}

    /** itinerary null = AI không dùng được; warning giải thích lý do cho người dùng. */
    record Outcome(Itinerary itinerary, List<FoodNote> foodNotes, String warning) {
        static Outcome failed(String warning) {
            return new Outcome(null, List.of(), warning);
        }
    }

    Outcome refine(Input input);

    boolean enabled();

    class Disabled implements ItineraryAi {
        @Override
        public Outcome refine(Input input) {
            return Outcome.failed(null);
        }

        @Override
        public boolean enabled() {
            return false;
        }
    }
}
