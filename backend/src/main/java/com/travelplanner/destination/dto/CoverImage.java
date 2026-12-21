package com.travelplanner.destination.dto;

/** Ảnh bìa điểm đến, kèm tên tác giả theo quy định của Unsplash. */
public record CoverImage(String url, String author, String authorUrl, String source) {
}
