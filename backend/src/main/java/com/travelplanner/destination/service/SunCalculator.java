package com.travelplanner.destination.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

/**
 * Giờ mặt trời mọc/lặn theo công thức xấp xỉ của NOAA (sai số vài phút).
 * Dùng khi ngày đi nằm ngoài 16 ngày dự báo của Open-Meteo.
 */
public final class SunCalculator {

    private SunCalculator() {
    }

    public record SunTimes(LocalTime sunrise, LocalTime sunset) {}

    /**
     * @param utcOffsetMinutes múi giờ của điểm đến; không biết thì dùng {@link #guessOffsetMinutes(double)}
     * @return empty ở vùng cực khi mặt trời không mọc/lặn
     */
    public static Optional<SunTimes> compute(LocalDate date, double lat, double lon, int utcOffsetMinutes) {
        double gamma = 2 * Math.PI / 365 * (date.getDayOfYear() - 1);
        double eqTime = 229.18 * (0.000075 + 0.001868 * Math.cos(gamma) - 0.032077 * Math.sin(gamma)
                - 0.014615 * Math.cos(2 * gamma) - 0.040849 * Math.sin(2 * gamma));
        double decl = 0.006918 - 0.399912 * Math.cos(gamma) + 0.070257 * Math.sin(gamma)
                - 0.006758 * Math.cos(2 * gamma) + 0.000907 * Math.sin(2 * gamma)
                - 0.002697 * Math.cos(3 * gamma) + 0.00148 * Math.sin(3 * gamma);
        double latRad = Math.toRadians(lat);
        double cosHa = Math.cos(Math.toRadians(90.833)) / (Math.cos(latRad) * Math.cos(decl))
                - Math.tan(latRad) * Math.tan(decl);
        if (cosHa < -1 || cosHa > 1) return Optional.empty();
        double ha = Math.toDegrees(Math.acos(cosHa));
        double sunriseUtc = 720 - 4 * (lon + ha) - eqTime;
        double sunsetUtc = 720 - 4 * (lon - ha) - eqTime;
        return Optional.of(new SunTimes(toTime(sunriseUtc + utcOffsetMinutes), toTime(sunsetUtc + utcOffsetMinutes)));
    }

    /** Ước lượng múi giờ theo kinh độ (Việt Nam ra +7). */
    public static int guessOffsetMinutes(double lon) {
        return (int) Math.round(lon / 15.0) * 60;
    }

    private static LocalTime toTime(double minutes) {
        int m = (int) Math.round(((minutes % 1440) + 1440) % 1440);
        return LocalTime.of(m / 60 % 24, m % 60);
    }
}
