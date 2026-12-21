package com.travelplanner.destination.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Dự báo một ngày từ Open-Meteo. sunrise/sunset là giờ địa phương của điểm đến.
 *
 * @param rainChance xác suất mưa cao nhất trong ngày, %
 */
public record WeatherDay(
        LocalDate date,
        int weatherCode,
        String description,
        Double tempMin,
        Double tempMax,
        Integer rainChance,
        LocalDateTime sunrise,
        LocalDateTime sunset
) {
    public boolean rainy() {
        return (rainChance != null && rainChance >= 60) || (weatherCode >= 61 && weatherCode <= 99);
    }
}
