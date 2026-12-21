package com.travelplanner.destination.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.common.ExternalApiException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import com.travelplanner.destination.dto.WeatherDay;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Open-Meteo Forecast API: miễn phí, không cần key, dự báo tối đa 16 ngày tới. */
public class OpenMeteoClient implements WeatherClient {

    static final int MAX_FORECAST_DAYS = 16;

    private final RestClient client;
    private final Clock clock;

    public OpenMeteoClient(RestClient client, Clock clock) {
        this.client = client;
        this.clock = clock;
    }

    @Override
    public List<WeatherDay> forecast(double lat, double lon, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock);
        LocalDate last = today.plusDays(MAX_FORECAST_DAYS - 1);
        LocalDate start = from.isBefore(today) ? today : from;
        LocalDate end = to.isAfter(last) ? last : to;
        if (start.isAfter(end)) return List.of();          // chuyến đi quá xa, chưa có dự báo
        try {
            JsonNode res = client.get()
                    .uri(b -> b.path("/v1/forecast")
                            .queryParam("latitude", lat)
                            .queryParam("longitude", lon)
                            .queryParam("daily", "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset")
                            .queryParam("timezone", "auto")
                            .queryParam("start_date", start)
                            .queryParam("end_date", end)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            return parse(res);
        } catch (RestClientException e) {
            throw new ExternalApiException("Open-Meteo lỗi: " + e.getMessage(), e);
        }
    }

    static List<WeatherDay> parse(JsonNode res) {
        List<WeatherDay> out = new ArrayList<>();
        if (res == null) return out;
        JsonNode d = res.path("daily");
        JsonNode time = d.path("time");
        for (int i = 0; i < time.size(); i++) {
            int code = d.path("weather_code").path(i).asInt(0);
            out.add(new WeatherDay(
                    LocalDate.parse(time.get(i).asText()), code, WeatherCodes.describe(code),
                    num(d.path("temperature_2m_min").path(i)), num(d.path("temperature_2m_max").path(i)),
                    d.path("precipitation_probability_max").path(i).isNumber() ? d.path("precipitation_probability_max").path(i).asInt() : null,
                    dt(d.path("sunrise").path(i)), dt(d.path("sunset").path(i))));
        }
        return out;
    }

    private static Double num(JsonNode n) {
        return n.isNumber() ? n.asDouble() : null;
    }

    private static LocalDateTime dt(JsonNode n) {
        return n.isTextual() ? LocalDateTime.parse(n.asText()) : null;
    }
}
