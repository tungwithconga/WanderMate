package com.travelplanner.itinerary.controller;

import com.travelplanner.itinerary.dto.ItineraryRequest;
import com.travelplanner.itinerary.dto.ItineraryResponse;
import com.travelplanner.itinerary.service.ItineraryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/destinations")
public class ItineraryController {

    private final ItineraryService itineraries;

    public ItineraryController(ItineraryService itineraries) {
        this.itineraries = itineraries;
    }

    /** Tạo lịch trình tự động. regenerate=true để bỏ qua lịch trình đã lưu đệm. */
    @PostMapping("/{key}/itinerary")
    public ItineraryResponse create(@PathVariable @Size(max = 300) String key, @Valid @RequestBody ItineraryRequest request) {
        return itineraries.create(key, request);
    }
}
