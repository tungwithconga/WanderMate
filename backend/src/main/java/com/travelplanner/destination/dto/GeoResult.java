package com.travelplanner.destination.dto;

/** Kết quả geocoding một điểm đến. placeId dùng làm khóa cache. */
public record GeoResult(String placeId, String displayName, double lat, double lon, String countryCode) {
}
