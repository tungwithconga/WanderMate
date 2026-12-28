package com.travelplanner.destination.client;

import com.travelplanner.destination.dto.WeatherDay;

import java.time.LocalDate;
import java.util.List;

public interface WeatherClient {
    /** Dự báo theo ngày trong [from, to]; ngày ngoài phạm vi dự báo không có trong kết quả. */
    List<WeatherDay> forecast(double lat, double lon, LocalDate from, LocalDate to);

    /**
     * Dữ liệu thời tiết lịch sử theo ngày trong [from, to] (quá khứ) từ Open-Meteo Archive API.
     * Mặc định trả rỗng để tương thích với các stub/mock chỉ implement forecast.
     */
    default List<HistoricalSample> archive(double lat, double lon, LocalDate from, LocalDate to) {
        return List.of();
    }

    record HistoricalSample(
            LocalDate date,
            Integer weatherCode,
            Double tempMin,
            Double tempMax,
            Double precipitationMm
    ) {}
}
