package com.travelplanner.destination.service;

import com.travelplanner.destination.dto.GoldenHour;
import com.travelplanner.destination.dto.WeatherDay;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Golden hour = 60 phút sau khi mặt trời mọc và 60 phút trước khi lặn.
 * Có dự báo Open-Meteo thì dùng giờ của dự báo, không thì tính theo thiên văn (estimated = true).
 */
public final class GoldenHourCalculator {

    static final int MINUTES = 60;

    private GoldenHourCalculator() {
    }

    public static List<GoldenHour> forTrip(LocalDate from, LocalDate to, double lat, double lon, List<WeatherDay> weather) {
        Map<LocalDate, WeatherDay> byDate = weather.stream()
                .collect(Collectors.toMap(WeatherDay::date, Function.identity(), (a, b) -> a));
        List<GoldenHour> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            WeatherDay w = byDate.get(d);
            if (w != null && w.sunrise() != null && w.sunset() != null) {
                boolean estimated = !WeatherDay.SOURCE_FORECAST.equals(w.dataSource());
                out.add(of(d, w.sunrise().toLocalTime(), w.sunset().toLocalTime(), estimated));
            } else {
                LocalDate day = d;
                SunCalculator.compute(d, lat, lon, SunCalculator.guessOffsetMinutes(lon))
                        .ifPresent(s -> out.add(of(day, s.sunrise(), s.sunset(), true)));
            }
        }
        return out;
    }

    static GoldenHour of(LocalDate d, LocalTime sunrise, LocalTime sunset, boolean estimated) {
        return new GoldenHour(d, sunrise, sunrise.plusMinutes(MINUTES), sunset.minusMinutes(MINUTES), sunset, estimated);
    }
}
