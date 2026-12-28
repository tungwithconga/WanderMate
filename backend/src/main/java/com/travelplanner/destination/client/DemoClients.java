package com.travelplanner.destination.client;

import com.travelplanner.destination.dto.CoverImage;
import com.travelplanner.destination.dto.GeoResult;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;

import java.util.List;
import java.util.Optional;

/** Các client thay thế khi thiếu key: ứng dụng vẫn chạy được, dữ liệu là mẫu Đà Lạt. */
public final class DemoClients {

    private DemoClients() {
    }

    public static class Geocoding implements GeocodingClient {
        @Override
        public Optional<GeoResult> geocode(String text) {
            return Optional.of(DemoData.DA_LAT);
        }

        @Override
        public boolean isDemo() {
            return true;
        }
    }

    public static class Places implements PlacesClient {
        @Override
        public List<PlaceDto> search(PlaceCategory category, double lat, double lon) {
            return DemoData.of(category);
        }

        @Override
        public boolean isDemo() {
            return true;
        }
    }

    /** Không có UNSPLASH_ACCESS_KEY: không có ảnh bìa, frontend dùng nền màu. */
    public static class NoCover implements CoverImageClient {
        @Override
        public Optional<CoverImage> find(String query) {
            return Optional.empty();
        }

        @Override
        public boolean isEnabled() {
            return false;
        }
    }
}
