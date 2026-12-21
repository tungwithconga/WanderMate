package com.travelplanner.destination.dto;

/**
 * Khoảng giá tham khảo.
 *
 * @param unit   "đêm/phòng", "người", "ngày"...
 * @param source "rule" (tính theo bảng giá cấu hình) hoặc "ai" (Gemini ước tính)
 */
public record PriceRange(long min, long max, String unit, String source) {
}
