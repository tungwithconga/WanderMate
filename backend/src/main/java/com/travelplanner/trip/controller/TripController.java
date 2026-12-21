package com.travelplanner.trip.controller;

import com.travelplanner.destination.dto.WeatherDay;
import com.travelplanner.group.GroupService;
import com.travelplanner.trip.dto.TripDtos.AddItemRequest;
import com.travelplanner.trip.dto.TripDtos.ApplyItineraryRequest;
import com.travelplanner.trip.dto.TripDtos.CloneTripRequest;
import com.travelplanner.trip.dto.TripDtos.CreateTripRequest;
import com.travelplanner.trip.dto.TripDtos.CreateTripResponse;
import com.travelplanner.trip.dto.TripDtos.IndoorAlternative;
import com.travelplanner.trip.dto.TripDtos.TripView;
import com.travelplanner.trip.dto.TripDtos.UpdateItemRequest;
import com.travelplanner.trip.dto.TripDtos.UpdateTripRequest;
import com.travelplanner.trip.service.TripExporter;
import com.travelplanner.trip.service.TripService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/** API chuyến đi nhóm. Các thao tác sửa cần header X-Edit-Code. */
@RestController
@RequestMapping("/api/trips")
public class TripController {

    static final String CODE = "X-Edit-Code";
    private final TripService trips;
    private final GroupService group;

    public TripController(TripService trips, GroupService group) {
        this.trips = trips;
        this.group = group;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateTripResponse create(@Valid @RequestBody CreateTripRequest r) {
        return trips.create(r);
    }

    @GetMapping("/{token}")
    public TripView view(@PathVariable String token, @RequestHeader(value = CODE, required = false) String code) {
        return trips.view(token, code);
    }

    /** Kiểm tra mã sửa: 204 nếu đúng, 403 nếu sai. */
    @PostMapping("/{token}/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@PathVariable String token, @RequestHeader(value = CODE, required = false) String code) {
        trips.verify(token, code);
    }

    @PatchMapping("/{token}")
    public TripView update(@PathVariable String token, @RequestHeader(value = CODE, required = false) String code,
                           @Valid @RequestBody UpdateTripRequest r) {
        return trips.update(token, code, r);
    }

    @DeleteMapping("/{token}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String token, @RequestHeader(value = CODE, required = false) String code) {
        trips.delete(token, code);
    }

    @PostMapping("/{token}/items")
    public TripView addItem(@PathVariable String token, @RequestHeader(value = CODE, required = false) String code,
                            @Valid @RequestBody AddItemRequest r) {
        return trips.addItem(token, code, r);
    }

    @PatchMapping("/{token}/items/{itemId}")
    public TripView updateItem(@PathVariable String token, @PathVariable UUID itemId,
                               @RequestHeader(value = CODE, required = false) String code,
                               @Valid @RequestBody UpdateItemRequest r) {
        return trips.updateItem(token, code, itemId, r);
    }

    @DeleteMapping("/{token}/items/{itemId}")
    public TripView deleteItem(@PathVariable String token, @PathVariable UUID itemId,
                               @RequestHeader(value = CODE, required = false) String code) {
        return trips.deleteItem(token, code, itemId);
    }

    @PostMapping("/{token}/apply-itinerary")
    public TripView apply(@PathVariable String token, @RequestHeader(value = CODE, required = false) String code,
                          @Valid @RequestBody ApplyItineraryRequest r) {
        return trips.applyItinerary(token, code, r);
    }

    /** Nhân bản chuyến đi (chỉ đọc chuyến gốc nên không cần mã sửa; áp dụng rate limit theo IP). */
    @PostMapping("/{token}/clone")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateTripResponse cloneTrip(@PathVariable String token,
                                        @Valid @RequestBody(required = false) CloneTripRequest r) {
        return trips.cloneTrip(token, r);
    }

    /** Dự báo thời tiết cho khung ngày của chuyến (Open-Meteo miễn phí). */
    @GetMapping("/{token}/weather")
    public List<WeatherDay> weather(@PathVariable String token) {
        return trips.weather(token);
    }

    /** Gợi ý 3–5 điểm trong nhà / quán cafe gần nhất (~2 km) từ cache (0 credit Geoapify). */
    @GetMapping("/{token}/indoor-alternatives")
    public List<IndoorAlternative> indoorAlternatives(
            @PathVariable String token,
            @RequestParam double lat,
            @RequestParam double lon,
            @RequestParam(required = false) String excludePlaceId,
            @RequestParam(defaultValue = "2.0") double radiusKm) {
        return trips.indoorAlternatives(token, lat, lon, excludePlaceId, radiusKm);
    }

    @GetMapping("/{token}/export.ics")
    public ResponseEntity<byte[]> ics(@PathVariable String token) {
        TripView t = trips.exportView(token);
        String stamp = ZonedDateTime.now(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"));
        return file(TripExporter.ics(t, stamp), "lich-trinh.ics", "text/calendar");
    }

    @GetMapping("/{token}/export.csv")
    public ResponseEntity<byte[]> csv(@PathVariable String token) {
        TripView view = trips.exportView(token);
        return file(TripExporter.csv(view, group.view(token).expenses()), "chi-phi.csv", "text/csv");
    }

    private static ResponseEntity<byte[]> file(String body, String name, String type) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type + ";charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(body.getBytes(StandardCharsets.UTF_8));
    }
}
