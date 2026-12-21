package com.travelplanner.itinerary.dto;

import com.travelplanner.destination.dto.GoldenHour;

import java.time.LocalDate;
import java.util.List;

public record ItineraryDay(int dayIndex, LocalDate date, String title, String weatherNote,
                           GoldenHour goldenHour, List<ItinerarySlot> slots) {
}
