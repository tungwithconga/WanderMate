package com.travelplanner.destination.dto;

/** Ảnh bìa điểm đến, kèm tên tác giả theo quy định của Unsplash và phiên bản chuẩn hóa ảnh. */
public record CoverImage(String url, String author, String authorUrl, String source, Integer version) {

    /** Tăng khi nâng cấp thuật toán tìm/lọc ảnh để bản ghi cũ trong destination_cache tự làm mới ảnh. */
    public static final int CURRENT_VERSION = 2;

    public CoverImage(String url, String author, String authorUrl, String source) {
        this(url, author, authorUrl, source, null);
    }
}
