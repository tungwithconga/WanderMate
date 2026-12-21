package com.travelplanner.trip.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.common.ApiExceptions;
import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.DestinationData;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.entity.DestinationCacheEntity;
import com.travelplanner.destination.service.DestinationCacheStore;
import com.travelplanner.destination.service.WeatherService;
import com.travelplanner.itinerary.dto.CostBasis;
import com.travelplanner.itinerary.dto.Slot;
import com.travelplanner.trip.dto.TripDtos;
import com.travelplanner.trip.entity.BookingStatus;
import com.travelplanner.trip.entity.ItemStatus;
import com.travelplanner.trip.entity.ItemType;
import com.travelplanner.trip.entity.Trip;
import com.travelplanner.trip.entity.TripItem;
import com.travelplanner.trip.repository.TripItemRepository;
import com.travelplanner.trip.repository.TripRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TripServiceTest {

    TripRepository trips = mock(TripRepository.class);
    TripItemRepository items = mock(TripItemRepository.class);
    DestinationCacheStore cacheStore = mock(DestinationCacheStore.class);
    WeatherService weatherService = mock(WeatherService.class);
    ObjectMapper mapper = new ObjectMapper();
    Clock clock = Clock.fixed(Instant.parse("2026-12-09T05:00:00Z"), ZoneOffset.UTC);
    TripService service;
    Trip saved;
    String code;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(List.of(), null, null, null, null, new AppProperties.Trips(180), null, "http://localhost:5173");
        service = new TripService(trips, items, new EditCodeGuard(clock), cacheStore, weatherService, mapper, clock, props);
        when(trips.save(any(Trip.class))).thenAnswer(inv -> inv.getArgument(0));
        when(trips.saveAndFlush(any(Trip.class))).thenAnswer(inv -> inv.getArgument(0));
        when(items.findByTripIdOrderByDayIndexAscCreatedAtAsc(any())).thenReturn(List.of());

        var res = service.create(new TripDtos.CreateTripRequest(null, "k", "Đà Lạt", LocalDate.of(2027, 1, 10),
                3, 4, BudgetLevel.TRUNG_BINH, Set.of()));
        ArgumentCaptor<Trip> cap = ArgumentCaptor.forClass(Trip.class);
        verify(trips).save(cap.capture());
        saved = cap.getValue();
        code = res.editCode();
        when(trips.findByShareToken(saved.getShareToken())).thenReturn(Optional.of(saved));
        assertEquals(32, res.shareToken().length());
        assertTrue(code.matches("\\d{6}"));
        assertNotEquals(code, saved.getEditCodeHash(), "chỉ lưu hash");
        assertEquals("Chuyến Đà Lạt 10/1", saved.getName());
    }

    @Test
    void editingNeedsTheRightCode() {
        String token = saved.getShareToken();
        assertThrows(ApiExceptions.Forbidden.class, () -> service.verify(token, null));
        assertThrows(ApiExceptions.Forbidden.class, () -> service.verify(token, "000000".equals(code) ? "111111" : "000000"));
        assertDoesNotThrow(() -> service.verify(token, code));
    }

    @Test
    void tooManyWrongCodesAreBlocked() {
        String token = saved.getShareToken();
        String wrong = "000000".equals(code) ? "111111" : "000000";
        for (int i = 0; i < EditCodeGuard.MAX_FAILURES; i++) {
            assertThrows(ApiExceptions.Forbidden.class, () -> service.verify(token, wrong));
        }
        assertThrows(ApiExceptions.TooManyRequests.class, () -> service.verify(token, code));
    }

    @Test
    void staleVersionIsRejected() {
        assertThrows(ApiExceptions.Conflict.class, () -> service.update(saved.getShareToken(), code,
                new TripDtos.UpdateTripRequest("Tên mới", null, null, null, null, saved.getVersion() + 5)));
    }

    @Test
    void viewWithoutCodeIsReadOnly() {
        assertFalse(service.view(saved.getShareToken(), null).canEdit());
        assertTrue(service.view(saved.getShareToken(), code).canEdit());
    }

    @Test
    void updateItemDoesNotConflictOnStaleTripVersionAndUpdatesPracticalInfo() {
        TripItem item = new TripItem(saved.getId(), ItemType.STAY, null, "Homestay Đồi Thông", 11.94, 108.44,
                1, null, 800_000L, CostBasis.PER_NIGHT, 1, null, null, "An", clock.instant());
        when(items.findByIdAndTripId(item.getId(), saved.getId())).thenReturn(Optional.of(item));
        when(items.saveAndFlush(any(TripItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(items.findByTripIdOrderByDayIndexAscCreatedAtAsc(saved.getId())).thenReturn(List.of(item));

        var view = service.updateItem(saved.getShareToken(), code, item.getId(), new TripDtos.UpdateItemRequest(
                null, null, null, null, null, null, null, "Check-in sau 14h",
                ItemStatus.DONE, "0901 234 567", BookingStatus.BOOKED, null, "BK-2026",
                "https://booking.com/res/123", List.of("An", "Bình", "an"), saved.getVersion() + 99));

        assertEquals(ItemStatus.DONE, item.getStatus());
        assertEquals("0901 234 567", item.getPhone());
        assertEquals(BookingStatus.BOOKED, item.getBookingStatus());
        assertEquals("BK-2026", item.getBookingCode());
        assertEquals("https://booking.com/res/123", item.getTicketUrl());
        assertEquals(List.of("An", "Bình"), item.getParticipantList());
        assertEquals(1, view.items().size());
        verify(trips, never()).saveAndFlush(saved);
        verify(trips).markUpdated(saved.getId(), clock.instant());
    }

    @Test
    void invalidTicketUrlIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> TripService.cleanUrl("javascript:alert(1)"));
        assertThrows(IllegalArgumentException.class, () -> TripService.cleanUrl("ftp://example.com/a"));
        assertThrows(IllegalArgumentException.class, () -> TripService.cleanUrl("https://"));
        assertEquals("https://example.com/ve?id=1", TripService.cleanUrl("  https://example.com/ve?id=1  "));
        assertEquals("http://example.com/ve", TripService.cleanUrl("http://example.com/ve"));
        assertNull(TripService.cleanUrl("   "));
    }

    @Test
    void applyItineraryStillRejectsStaleVersion() {
        assertThrows(ApiExceptions.Conflict.class, () -> service.applyItinerary(saved.getShareToken(), code,
                new TripDtos.ApplyItineraryRequest(List.of(), false, null, saved.getVersion() + 3)));
    }

    @Test
    void updateLogisticsStoresTransitAndAlbumInPlanJsonb() {
        var transit = new TripDtos.TransitInfo("Xe limousine", "Thành Bưởi 22h", "21:30", "Bến xe Miền Đông", "Gửi hành lý trước");
        var view = service.update(saved.getShareToken(), code, new TripDtos.UpdateTripRequest(
                null, null, transit, null, "https://photos.app.goo.gl/abc123", saved.getVersion()));
        assertNotNull(view.plan());
        assertEquals("Xe limousine", view.plan().path("transit").path("mode").asText());
        assertEquals("https://photos.app.goo.gl/abc123", view.plan().path("albumUrl").asText());

        assertThrows(IllegalArgumentException.class, () -> service.update(saved.getShareToken(), code,
                new TripDtos.UpdateTripRequest(null, null, null, null, "javascript:alert(1)", saved.getVersion())));
    }

    @Test
    void indoorAlternativesFilterFromCacheWithin2KmZeroGeoapify() {
        PlaceDto cafeNear = new PlaceDto("c1", "Cafe Mưa", PlaceCategory.CAFE, "catering.cafe", 11.941, 108.441, "12 Trần Phú", 0.5, null, null, null, null, List.of(), null, "geoapify");
        PlaceDto cafeFar = new PlaceDto("c2", "Cafe Xa", PlaceCategory.CAFE, "catering.cafe", 12.100, 108.600, "Xa lắm", 20.0, null, null, null, null, List.of(), null, "geoapify");
        PlaceDto museumNear = new PlaceDto("m1", "Bảo tàng Lâm Đồng", PlaceCategory.SPOT, "tourism.museum", 11.945, 108.445, "4 Hùng Vương", 1.0, null, null, null, null, List.of(), null, "geoapify");
        PlaceDto outdoorNear = new PlaceDto("o1", "Đồi Cỏ Hồng", PlaceCategory.SPOT, "tourism.sights", 11.942, 108.442, "Đồi", 0.6, null, null, null, null, List.of(), null, "geoapify");
        DestinationCacheEntity entity = new DestinationCacheEntity("k", "Đà Lạt", 11.94, 108.44, clock.instant());
        DestinationData data = new DestinationData(DestinationData.SCHEMA_VERSION, "k", "Đà Lạt", 11.94, 108.44,
                Map.of(PlaceCategory.CAFE, List.of(cafeNear, cafeFar), PlaceCategory.SPOT, List.of(museumNear, outdoorNear)),
                null, false, clock.instant());
        when(cacheStore.find("k")).thenReturn(Optional.of(entity));
        when(cacheStore.read(entity)).thenReturn(Optional.of(data));

        var alts = service.indoorAlternatives(saved.getShareToken(), 11.94, 108.44, null, 2.0);
        assertEquals(2, alts.size());
        assertEquals("c1", alts.get(0).place().id());
        assertEquals("m1", alts.get(1).place().id());
    }

    @Test
    void cloneTripResetsDoneSkippedAndClearsSensitiveFields() {
        TripItem doneItem = new TripItem(saved.getId(), ItemType.STAY, "p1", "Khách sạn A", 11.94, 108.44,
                1, Slot.EVENING, 900_000L, CostBasis.PER_NIGHT, 1, "Ghi chú", null, "Minh",
                ItemStatus.DONE, "0901234567", BookingStatus.BOOKED, "SECRET-999",
                "https://booking.com/private/999", List.of("Minh", "Lan"), clock.instant());
        TripItem optionItem = new TripItem(saved.getId(), ItemType.SPOT, "p2", "Thác Datanla", 11.90, 108.45,
                2, Slot.MORNING, 100_000L, CostBasis.PER_PERSON, 1, null, null, "Lan",
                ItemStatus.OPTION, null, null, null, null, List.of(), clock.instant());
        TripItem skippedItem = new TripItem(saved.getId(), ItemType.FOOD, "p3", "Bánh căn", 11.93, 108.43,
                2, Slot.NOON, 50_000L, CostBasis.PER_PERSON, 1, null, null, "An",
                ItemStatus.SKIPPED, null, BookingStatus.DEPOSITED, "DEP-1", null, List.of(), clock.instant());
        when(items.findByTripIdOrderByDayIndexAscCreatedAtAsc(saved.getId())).thenReturn(List.of(doneItem, optionItem, skippedItem));

        var cloned = service.cloneTrip(saved.getShareToken(), null);
        assertNotEquals(saved.getShareToken(), cloned.shareToken());
        assertNotEquals(code, cloned.editCode());
        assertEquals(3, cloned.trip().items().size());

        var c1 = cloned.trip().items().get(0);
        assertEquals(ItemStatus.CONFIRMED, c1.status());
        assertNull(c1.addedBy());
        assertNull(c1.bookingStatus());
        assertNull(c1.bookingCode());
        assertNull(c1.ticketUrl());
        assertTrue(c1.participantNames().isEmpty());

        assertEquals(ItemStatus.OPTION, cloned.trip().items().get(1).status());
        assertEquals(ItemStatus.CONFIRMED, cloned.trip().items().get(2).status());
    }
}
