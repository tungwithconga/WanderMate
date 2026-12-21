package com.travelplanner.itinerary.dto;

import java.util.List;

public record ItinerarySlot(Slot slot, List<ItineraryItem> items) {
}
