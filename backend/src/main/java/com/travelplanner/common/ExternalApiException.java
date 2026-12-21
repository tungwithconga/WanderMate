package com.travelplanner.common;

/** Lỗi khi gọi dịch vụ bên ngoài (Google Places, Claude API). */
public class ExternalApiException extends RuntimeException {
    public ExternalApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
