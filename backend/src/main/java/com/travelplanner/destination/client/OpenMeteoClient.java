package com.travelplanner.destination.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.common.ExternalApiException;
import com.travelplanner.destination.dto.WeatherDay;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Open-Meteo Forecast & Historical Archive API: miễn phí, không cần key.
 * Forecast dự báo tối đa 16 ngày tới; Archive cung cấp dữ liệu quá khứ để tính trung bình nhiều năm.
 */
public class OpenMeteoClient implements WeatherClient {

    public static final int MAX_FORECAST_DAYS = 16;

    private final RestClient forecastClient;
    private final RestClient archiveClient;
    private final Clock clock;

    public OpenMeteoClient(RestClient forecastClient, Clock clock) {
        this(forecastClient, null, clock);
    }

    public OpenMeteoClient(RestClient forecastClient, RestClient archiveClient, Clock clock) {
        this.forecastClient = forecastClient;
        this.archiveClient = archiveClient;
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
            JsonNode res = forecastClient.get()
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

    @Override
    public List<HistoricalSample> archive(double lat, double lon, LocalDate from, LocalDate to) {
        if (archiveClient == null || from.isAfter(to)) return List.of();
        try {
            JsonNode res = archiveClient.get()
                    .uri(b -> b.path("/v1/archive")
                            .queryParam("latitude", lat)
                            .queryParam("longitude", lon)
                            .queryParam("start_date", from)
                            .queryParam("end_date", to)
                            .queryParam("daily", "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum")
                            .queryParam("timezone", "auto")
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            return parseArchive(res);
        } catch (RestClientException e) {
            throw new ExternalApiException("Open-Meteo Archive lỗi: " + e.getMessage(), e);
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
                    dt(d.path("sunrise").path(i)), dt(d.path("sunset").path(i)),
                    null, WeatherDay.SOURCE_FORECAST, null));
        }
        return out;
    }

    public static List<HistoricalSample> parseArchive(JsonNode res) {
        List<HistoricalSample> out = new ArrayList<>();
        if (res == null) return out;
        JsonNode d = res.path("daily");
        JsonNode time = d.path("time");
        for (int i = 0; i < time.size(); i++) {
            JsonNode codeNode = d.path("weather_code").path(i);
            Integer code = codeNode.isNumber() ? codeNode.asInt() : null;
            out.add(new HistoricalSample(
                    LocalDate.parse(time.get(i).asText()),
                    code,
                    num(d.path("temperature_2m_min").path(i)),
                    num(d.path("temperature_2m_max").path(i)),
                    num(d.path("precipitation_sum").path(i))));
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
