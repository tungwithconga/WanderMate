package com.travelplanner.itinerary.dto;

import java.util.List;

/**
 * @param cached true khi lấy lại lịch trình AI đã tạo trước đó với cùng tiêu chí
 */
public record ItineraryResponse(Itinerary itinerary, CostSummary costSummary, List<FoodNote> foodNotes,
                                boolean aiGenerated, boolean cached, List<String> warnings) {
    public ItineraryResponse withCached(boolean c, List<String> w) {
        return new ItineraryResponse(itinerary, costSummary, foodNotes, aiGenerated, c, w);
    }
}
