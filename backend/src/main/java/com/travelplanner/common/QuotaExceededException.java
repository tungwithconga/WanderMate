package com.travelplanner.common;


/** Đã chạm giới hạn credits Geoapify trong ngày. */
public class QuotaExceededException extends ExternalApiException {
    public QuotaExceededException(String message) {
        super(message, null);
    }
}
