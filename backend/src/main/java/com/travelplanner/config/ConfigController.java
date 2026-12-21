package com.travelplanner.config;

import com.travelplanner.destination.client.CreditMeter;
import com.travelplanner.destination.client.PlacesClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Cho frontend biết nguồn nào đang chạy thật, nguồn nào là demo. */
@RestController
@RequestMapping("/api")
public class ConfigController {

    private final AppProperties props;
    private final PlacesClient places;
    private final CreditMeter meter;

    public ConfigController(AppProperties props, PlacesClient places, CreditMeter meter) {
        this.props = props;
        this.places = places;
        this.meter = meter;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        return Map.of(
                "demo", places.isDemo(),
                "ai", props.gemini().enabled(),
                "coverImages", props.unsplash().enabled(),
                "geoapifyCreditsUsedToday", meter.usedToday());
    }
}
