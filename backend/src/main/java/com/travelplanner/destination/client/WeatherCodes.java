package com.travelplanner.destination.client;

/** Mô tả tiếng Việt cho mã thời tiết WMO mà Open-Meteo trả về. */
public final class WeatherCodes {

    private WeatherCodes() {
    }

    public static String describe(int code) {
        if (code == 0) return "Trời quang";
        if (code <= 2) return "Ít mây";
        if (code == 3) return "Nhiều mây";
        if (code == 45 || code == 48) return "Sương mù";
        if (code >= 51 && code <= 57) return "Mưa phùn";
        if (code >= 61 && code <= 67) return "Mưa";
        if (code >= 71 && code <= 77) return "Tuyết";
        if (code >= 80 && code <= 82) return "Mưa rào";
        if (code >= 85 && code <= 86) return "Mưa tuyết";
        if (code >= 95) return "Dông";
        return "Không rõ";
    }
}
