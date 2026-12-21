package com.travelplanner.destination.dto;

/**
 * Dịch vụ thiết yếu gợi ý theo quy tắc (không phải một cơ sở cụ thể), kèm link tìm trên bản đồ.
 *
 * @param kind ví dụ "Thuê xe máy", "Đưa đón sân bay"
 */
public record ServiceTip(String kind, String note, PriceRange priceRange, String searchUrl) {
}
