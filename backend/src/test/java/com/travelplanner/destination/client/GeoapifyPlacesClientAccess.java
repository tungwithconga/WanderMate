package com.travelplanner.destination.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;

/** Cho test gọi hàm package-private. */
public final class GeoapifyPlacesClientAccess {
    private GeoapifyPlacesClientAccess() {
    }

    public static PlaceDto toPlace(JsonNode p, PlaceCategory c, double lat, double lon) {
        return GeoapifyPlacesClient.toPlace(p, c, lat, lon);
    }
}
