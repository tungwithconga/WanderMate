package com.travelplanner.destination.dto;

import java.util.List;
import java.util.Map;

/** Trả về cho POST /api/destinations/{key}/suggest. */
public record SuggestResponse(
        DestinationSummary destination,
        SuggestRequest request,
        List<WeatherDay> weather,
        List<GoldenHour> goldenHours,
        List<PlaceCard> stays,
        List<PlaceCard> services,
        List<ServiceTip> serviceTips,
        Map<FoodGroup, List<PlaceCard>> foods,
        List<PlaceCard> spots,
        Links links,
        List<String> warnings
) {
    public record Links(String booking, String agoda, String googleHotels) {}
}
