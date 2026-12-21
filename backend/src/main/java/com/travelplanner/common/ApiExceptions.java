package com.travelplanner.common;

/** Các lỗi nghiệp vụ, được GlobalExceptionHandler đổi thành mã HTTP tương ứng. */
public final class ApiExceptions {

    private ApiExceptions() {
    }

    /** 403: thiếu hoặc sai mã sửa chuyến đi. */
    public static class Forbidden extends RuntimeException {
        public Forbidden(String message) {
            super(message);
        }
    }

    /** 429: vượt giới hạn số lần thử hoặc số request. */
    public static class TooManyRequests extends RuntimeException {
        private final long retryAfterSeconds;

        public TooManyRequests(String message, long retryAfterSeconds) {
            super(message);
            this.retryAfterSeconds = retryAfterSeconds;
        }

        public long retryAfterSeconds() {
            return retryAfterSeconds;
        }
    }

    /** 409: người khác vừa sửa cùng dữ liệu. */
    public static class Conflict extends RuntimeException {
        public Conflict(String message) {
            super(message);
        }
    }
}
