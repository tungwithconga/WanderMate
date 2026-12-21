package com.travelplanner.destination.client;

import com.travelplanner.destination.dto.CoverImage;

import java.util.Optional;

public interface CoverImageClient {
    Optional<CoverImage> find(String query);
}
