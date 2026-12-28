package com.travelplanner.destination.client;

import com.travelplanner.destination.dto.CoverImage;

import java.util.List;
import java.util.Optional;

public interface CoverImageClient {
    Optional<CoverImage> find(String query);

    /**
     * Tìm ảnh bìa với truy vấn đã chuẩn hóa (có thể lọc ảnh lệch vùng bằng excludeKeywords).
     * Mặc định gọi lại {@link #find(String)} để tương thích với các stub/mock đơn giản.
     */
    default Optional<CoverImage> find(String query, List<String> excludeKeywords) {
        return find(query);
    }

    /** false khi chạy chế độ không có UNSPLASH_ACCESS_KEY. */
    default boolean isEnabled() {
        return true;
    }
}
