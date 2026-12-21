package com.travelplanner.ai;

import java.util.Map;

/**
 * Gọi mô hình AI và nhận về một chuỗi JSON theo schema cho trước.
 * Dùng cho các tính năng nhỏ (hỏi gu, đồ cần mang, đọc caption TikTok). Không có key thì dùng {@link Disabled}.
 */
public interface AiJson {

    boolean enabled();

    /**
     * @return chuỗi JSON mô hình trả về
     * @throws AiUnavailableException khi AI lỗi hoặc hết lượt; nơi gọi phải có phương án dự phòng
     */
    String generate(String system, String prompt, Map<String, Object> schema, double temperature);

    /** Lỗi khi gọi AI. {@code quota} = hết lượt miễn phí tạm thời. */
    class AiUnavailableException extends RuntimeException {
        private final boolean quota;

        public AiUnavailableException(String message, boolean quota, Throwable cause) {
            super(message, cause);
            this.quota = quota;
        }

        public boolean isQuota() {
            return quota;
        }
    }

    final class Disabled implements AiJson {
        @Override
        public boolean enabled() {
            return false;
        }

        @Override
        public String generate(String system, String prompt, Map<String, Object> schema, double temperature) {
            throw new AiUnavailableException("Chưa cấu hình AI", false, null);
        }
    }
}
