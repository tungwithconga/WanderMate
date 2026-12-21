package com.travelplanner.destination.client;

import com.travelplanner.destination.dto.GeoResult;

import java.util.Optional;

public interface GeocodingClient {
    Optional<GeoResult> geocode(String text);

    boolean isDemo();
}
