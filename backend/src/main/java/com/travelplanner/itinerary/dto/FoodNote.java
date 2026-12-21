package com.travelplanner.itinerary.dto;

import com.travelplanner.destination.dto.FoodGroup;

/** Gợi ý của AI cho một quán: món nên thử, giá/người ước tính. Luôn hiện nhãn "AI gợi ý". */
public record FoodNote(String placeId, String mustTryDish, Long pricePerPersonMin, Long pricePerPersonMax, FoodGroup group) {
}
