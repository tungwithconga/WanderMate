package com.travelplanner.destination.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Khung giờ chụp ảnh đẹp của một ngày.
 *
 * @param estimated true khi ngày đó ngoài phạm vi dự báo, giờ mặt trời được tính theo thiên văn
 */
public record GoldenHour(LocalDate date, LocalTime morningStart, LocalTime morningEnd,
                         LocalTime eveningStart, LocalTime eveningEnd, boolean estimated) {
}
