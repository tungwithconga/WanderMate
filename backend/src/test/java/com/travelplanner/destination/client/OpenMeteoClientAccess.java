package com.travelplanner.destination.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.destination.dto.WeatherDay;

import java.util.List;

public final class OpenMeteoClientAccess {
    private OpenMeteoClientAccess() {
    }

    public static List<WeatherDay> parse(JsonNode res) {
        return OpenMeteoClient.parse(res);
    }
}
