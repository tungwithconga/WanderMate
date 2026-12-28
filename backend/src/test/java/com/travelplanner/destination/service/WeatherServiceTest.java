package com.travelplanner.destination.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.common.ExternalApiException;
import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.client.OpenMeteoClient;
import com.travelplanner.destination.client.WeatherClient;
import com.travelplanner.destination.client.WeatherClient.HistoricalSample;
import com.travelplanner.destination.dto.WeatherDay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WeatherServiceTest {

    // Giả lập hôm nay là 2026-12-28
    static final Instant NOW = Instant.parse("2026-12-28T06:00:00Z");

    WeatherClient client = mock(WeatherClient.class);
    WeatherService service;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(List.of(), null, null, null,
                new AppProperties.Cache(14, 14, 3), null, null, null);
        service = new WeatherService(client, Clock.fixed(NOW, ZoneOffset.UTC), props);
    }

    @AfterEach
    void tearDown() {
        service.destroy();
    }

    @Test
    void beyond16DaysAveragesThreeRecentYearsWithRainProbabilityAndSunTimes() {
        LocalDate from = LocalDate.of(2027, 5, 10);
        LocalDate to = LocalDate.of(2027, 5, 11);

        // Hôm nay 2026-12-28 -> 3 năm gần nhất có dữ liệu tháng 5 là 2026, 2025, 2024
        when(client.archive(anyDouble(), anyDouble(), eq(LocalDate.of(2026, 5, 10)), eq(LocalDate.of(2026, 5, 11))))
                .thenReturn(List.of(
                        new HistoricalSample(LocalDate.of(2026, 5, 10), 61, 24.0, 31.0, 5.0),
                        new HistoricalSample(LocalDate.of(2026, 5, 11), 1, 25.0, 32.0, 0.0)));
        when(client.archive(anyDouble(), anyDouble(), eq(LocalDate.of(2025, 5, 10)), eq(LocalDate.of(2025, 5, 11))))
                .thenReturn(List.of(
                        new HistoricalSample(LocalDate.of(2025, 5, 10), 61, 25.0, 32.0, 3.5),
                        new HistoricalSample(LocalDate.of(2025, 5, 11), 2, 24.0, 33.0, 0.5)));
        when(client.archive(anyDouble(), anyDouble(), eq(LocalDate.of(2024, 5, 10)), eq(LocalDate.of(2024, 5, 11))))
                .thenReturn(List.of(
                        new HistoricalSample(LocalDate.of(2024, 5, 10), 3, 26.0, 33.0, 0.5),
                        new HistoricalSample(LocalDate.of(2024, 5, 11), 0, 26.0, 34.0, 0.1)));

        List<WeatherDay> days = service.forecast(10.22, 103.95, from, to).orElseThrow();
        assertEquals(2, days.size());

        WeatherDay day1 = days.get(0);
        assertEquals(from, day1.date());
        assertEquals(WeatherDay.SOURCE_HISTORICAL_AVG, day1.dataSource());
        assertEquals(3, day1.historicalYears());
        assertEquals(25.0, day1.tempMin());
        assertEquals(32.0, day1.tempMax());
        assertEquals(3.0, day1.precipitationMm());
        assertEquals(67, day1.rainChance()); // 2/3 năm >= 2.0 mm -> 67%
        assertEquals(61, day1.weatherCode()); // mode = 61 (Mưa)
        assertEquals("Mưa", day1.description());
        assertNotNull(day1.sunrise());
        assertNotNull(day1.sunset());

        WeatherDay day2 = days.get(1);
        assertEquals(to, day2.date());
        assertEquals(0, day2.rainChance()); // 0/3 năm >= 2.0 mm
        assertEquals(1, day2.weatherCode()); // median của [0, 1, 2]

        // Gọi lại với tọa độ gần sát (làm tròn 2 chữ số trùng nhau) -> phải hit RAM cache, không gọi Archive lần hai
        List<WeatherDay> cachedDays = service.forecast(10.224, 103.954, from, to).orElseThrow();
        assertEquals(2, cachedDays.size());
        verify(client, times(3)).archive(anyDouble(), anyDouble(), any(), any());
    }

    @Test
    void leapDayFeb29SafelyRollsBackToFeb28InNonLeapYears() {
        assertEquals(LocalDate.of(2027, 2, 28), WeatherService.shiftDateBackYears(LocalDate.of(2028, 2, 29), 1));
        assertEquals(LocalDate.of(2026, 2, 28), WeatherService.shiftDateBackYears(LocalDate.of(2028, 2, 29), 2));
        assertEquals(LocalDate.of(2024, 2, 29), WeatherService.shiftDateBackYears(LocalDate.of(2028, 2, 29), 4));

        // Chuyến đi đúng ngày nhuận 29/02/2028 (hôm nay 28/12/2026 -> 3 năm gần nhất là 2026, 2025, 2024)
        LocalDate leapDay = LocalDate.of(2028, 2, 29);
        when(client.archive(anyDouble(), anyDouble(), eq(LocalDate.of(2026, 2, 28)), eq(LocalDate.of(2026, 2, 28))))
                .thenReturn(List.of(new HistoricalSample(LocalDate.of(2026, 2, 28), 1, 14.0, 24.0, 0.0)));
        when(client.archive(anyDouble(), anyDouble(), eq(LocalDate.of(2025, 2, 28)), eq(LocalDate.of(2025, 2, 28))))
                .thenReturn(List.of(new HistoricalSample(LocalDate.of(2025, 2, 28), 2, 15.0, 25.0, 0.2)));
        when(client.archive(anyDouble(), anyDouble(), eq(LocalDate.of(2024, 2, 29)), eq(LocalDate.of(2024, 2, 29))))
                .thenReturn(List.of(new HistoricalSample(LocalDate.of(2024, 2, 29), 0, 16.0, 26.0, 0.0)));

        List<WeatherDay> days = service.forecast(11.94, 108.45, leapDay, leapDay).orElseThrow();
        assertEquals(1, days.size());
        WeatherDay d = days.get(0);
        assertEquals(leapDay, d.date());
        assertEquals(WeatherDay.SOURCE_HISTORICAL_AVG, d.dataSource());
        assertEquals(3, d.historicalYears());
        assertEquals(15.0, d.tempMin());
        assertEquals(25.0, d.tempMax());
        assertEquals(0, d.rainChance());
    }

    @Test
    void archiveApiFailureFallsBackGracefullyToUnavailable() {
        LocalDate from = LocalDate.of(2027, 6, 1);
        LocalDate to = LocalDate.of(2027, 6, 2);
        when(client.archive(anyDouble(), anyDouble(), any(), any()))
                .thenThrow(new ExternalApiException("Archive timeout", null));

        List<WeatherDay> days = service.forecast(16.05, 108.20, from, to).orElseThrow();
        assertEquals(2, days.size());
        for (WeatherDay d : days) {
            assertEquals(WeatherDay.SOURCE_UNAVAILABLE, d.dataSource());
            assertFalse(d.available());
            assertFalse(d.rainy());
        }
    }

    @Test
    void parseArchiveJsonExtractsDailySamples() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JsonNode json = mapper.readTree("""
                {
                  "daily": {
                    "time": ["2025-07-01", "2025-07-02"],
                    "weather_code": [3, 80],
                    "temperature_2m_min": [22.5, 23.1],
                    "temperature_2m_max": [31.2, 29.8],
                    "precipitation_sum": [0.2, 12.6]
                  }
                }
                """);
        List<HistoricalSample> samples = OpenMeteoClient.parseArchive(json);
        assertEquals(2, samples.size());
        assertEquals(LocalDate.of(2025, 7, 2), samples.get(1).date());
        assertEquals(80, samples.get(1).weatherCode());
        assertEquals(12.6, samples.get(1).precipitationMm());
        assertTrue(samples.get(0).precipitationMm() < 2.0);
    }
}
