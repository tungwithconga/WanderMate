package com.travelplanner.destination.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Thời tiết một ngày từ Open-Meteo (dự báo trực tiếp hoặc trung bình lịch sử 3 năm cùng kỳ).
 * sunrise/sunset là giờ địa phương của điểm đến.
 *
 * @param rainChance      xác suất mưa trong ngày, %
 * @param precipitationMm lượng mưa trung bình (mm), chủ yếu có trên dữ liệu lịch sử
 * @param dataSource      "FORECAST" | "HISTORICAL_AVG" | "UNAVAILABLE"
 * @param historicalYears số năm dùng để tính trung bình khi dataSource = "HISTORICAL_AVG"
 */
public record WeatherDay(
        LocalDate date,
        int weatherCode,
        String description,
        Double tempMin,
        Double tempMax,
        Integer rainChance,
        LocalDateTime sunrise,
        LocalDateTime sunset,
        Double precipitationMm,
        String dataSource,
        Integer historicalYears
) {
    public static final String SOURCE_FORECAST = "FORECAST";
    public static final String SOURCE_HISTORICAL_AVG = "HISTORICAL_AVG";
    public static final String SOURCE_UNAVAILABLE = "UNAVAILABLE";

    /** Constructor tương thích ngược cho dữ liệu dự báo trực tiếp. */
    public WeatherDay(LocalDate date, int weatherCode, String description, Double tempMin, Double tempMax,
                      Integer rainChance, LocalDateTime sunrise, LocalDateTime sunset) {
        this(date, weatherCode, description, tempMin, tempMax, rainChance, sunrise, sunset, null, SOURCE_FORECAST, null);
    }

    public static WeatherDay unavailable(LocalDate date) {
        return new WeatherDay(date, -1, "Chưa có dự báo", null, null, null, null, null, null, SOURCE_UNAVAILABLE, null);
    }

    public boolean available() {
        return !SOURCE_UNAVAILABLE.equals(dataSource);
    }

    public boolean rainy() {
        if (!available()) return false;
        return (rainChance != null && rainChance >= 60) || (weatherCode >= 61 && weatherCode <= 99);
    }
}
