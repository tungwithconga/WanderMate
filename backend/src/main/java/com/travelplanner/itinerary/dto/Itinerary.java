package com.travelplanner.itinerary.dto;

import java.util.List;

/** Lịch trình cả chuyến. aiGenerated = true khi Gemini đã tinh chỉnh bản nháp. */
public record Itinerary(String summary, List<ItineraryDay> days, List<String> tips, boolean aiGenerated) {
}
