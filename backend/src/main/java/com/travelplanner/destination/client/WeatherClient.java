package com.travelplanner.destination.client;

import com.travelplanner.destination.dto.WeatherDay;

import java.time.LocalDate;
import java.util.List;

public interface WeatherClient {
    /** Dự báo theo ngày trong [from, to]; ngày ngoài phạm vi dự báo không có trong kết quả. */
    List<WeatherDay> forecast(double lat, double lon, LocalDate from, LocalDate to);
}
