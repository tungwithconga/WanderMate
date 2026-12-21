package com.travelplanner.destination.client;

import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;

import java.util.List;

public interface PlacesClient {
    /** Tìm địa điểm một nhóm quanh tâm điểm đến; khoảng cách tính từ (lat, lon). */
    List<PlaceDto> search(PlaceCategory category, double lat, double lon);

    boolean isDemo();
}
