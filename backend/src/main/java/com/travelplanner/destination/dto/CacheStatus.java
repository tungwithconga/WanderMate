package com.travelplanner.destination.dto;

/** HIT: lấy từ cache còn hạn. MISS: vừa gọi API ngoài. STALE: API lỗi, trả cache đã hết hạn. */
public enum CacheStatus {
    HIT,
    MISS,
    STALE
}
