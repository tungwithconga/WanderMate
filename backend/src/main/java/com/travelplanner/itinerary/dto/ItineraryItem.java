package com.travelplanner.itinerary.dto;

import com.travelplanner.destination.dto.PlaceCategory;

/**
 * Một hoạt động trong lịch trình. placeId null = hoạt động không gắn địa điểm (nhận phòng, di chuyển...).
 *
 * @param estCostVnd chi phí ước tính theo costBasis, null nếu chưa biết
 * @param source     "ai" (Gemini viết) hoặc "rule" (ghép theo quy tắc)
 */
public record ItineraryItem(
        String placeId,
        String placeName,
        PlaceCategory category,
        Double lat,
        Double lon,
        String activity,
        String reason,
        String tip,
        Long estCostVnd,
        CostBasis costBasis,
        String source
) {
}
