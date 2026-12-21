package com.travelplanner.destination.dto;

import java.util.List;

/**
 * Một địa điểm đã chuẩn hóa từ Geoapify (hoặc dữ liệu demo).
 * Chỉ chứa dữ liệu có thật từ nguồn; trường nào nguồn không có thì null.
 *
 * @param subCategory        danh mục chi tiết, ví dụ "accommodation.hostel"
 * @param distanceToCenterKm khoảng cách tới tâm điểm đến
 * @param openingHours       chuỗi giờ mở cửa gốc của OpenStreetMap, ví dụ "Mo-Su 06:00-22:00"
 * @param facilities         tiện ích có ghi nhận: "wifi", "wheelchair", "parking"...
 * @param wikidata           có liên kết Wikidata: dấu hiệu địa điểm nổi tiếng
 * @param source             "geoapify" hoặc "demo"
 */
public record PlaceDto(
        String id,
        String name,
        PlaceCategory category,
        String subCategory,
        double lat,
        double lon,
        String address,
        double distanceToCenterKm,
        String openingHours,
        String website,
        String phone,
        String cuisine,
        List<String> facilities,
        String wikidata,
        String source
) {
}
