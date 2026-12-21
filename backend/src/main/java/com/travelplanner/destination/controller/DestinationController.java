package com.travelplanner.destination.controller;

import com.travelplanner.destination.dto.DestinationLoad;
import com.travelplanner.destination.dto.DestinationSummary;
import com.travelplanner.destination.dto.SuggestRequest;
import com.travelplanner.destination.dto.SuggestResponse;
import com.travelplanner.destination.service.DestinationService;
import com.travelplanner.destination.service.SuggestService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/destinations")
public class DestinationController {

    static final String CACHE_HEADER = "X-Cache";

    private final DestinationService destinations;
    private final SuggestService suggest;

    public DestinationController(DestinationService destinations, SuggestService suggest) {
        this.destinations = destinations;
        this.suggest = suggest;
    }

    /** Tìm điểm đến theo tên. Header X-Cache: HIT | MISS | STALE. */
    @GetMapping("/search")
    public ResponseEntity<DestinationSummary> search(@RequestParam @NotBlank @Size(max = 100) String q) {
        DestinationLoad load = destinations.search(q);
        return ResponseEntity.ok()
                .header(CACHE_HEADER, load.status().name())
                .body(SuggestService.summary(load));
    }

    /** Gợi ý chỗ ở, dịch vụ, ăn uống, check-in theo tiêu chí. Không tốn thêm lượt gọi Geoapify. */
    @PostMapping("/{key}/suggest")
    public ResponseEntity<SuggestResponse> suggest(@PathVariable @Size(max = 300) String key,
                                                   @Valid @RequestBody SuggestRequest request) {
        SuggestService.Result r = suggest.suggest(key, request);
        return ResponseEntity.ok().header(CACHE_HEADER, r.status().name()).body(r.body());
    }
}
