package com.travelplanner.trip.entity;

/** Trạng thái của một mục trong chuyến đi. Chỉ CONFIRMED và DONE được tính vào tổng dự toán. */
public enum ItemStatus {
    OPTION,
    CONFIRMED,
    DONE,
    SKIPPED
}
