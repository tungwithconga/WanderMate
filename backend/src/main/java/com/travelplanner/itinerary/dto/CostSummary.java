package com.travelplanner.itinerary.dto;

import java.util.List;

/** Ước tính chi phí theo bảng giá tham khảo (source = "rule"). */
public record CostSummary(List<Line> lines, long total, long perPerson, int people, int nights, String source) {
    public record Line(String key, String label, long amount, String note) {}
}
