package com.travelplanner.destination.service;

import com.travelplanner.common.ExternalApiException;
import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.client.CoverImageClient;
import com.travelplanner.destination.client.GeocodingClient;
import com.travelplanner.destination.client.PlacesClient;
import com.travelplanner.destination.dto.CacheStatus;
import com.travelplanner.destination.dto.DestinationData;
import com.travelplanner.destination.dto.DestinationLoad;
import com.travelplanner.destination.dto.GeoResult;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.entity.DestinationCacheEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DestinationServiceTest {

    static final Instant NOW = Instant.parse("2026-12-09T05:00:00Z");
    static final GeoResult DA_LAT = new GeoResult("key-dalat", "Đà Lạt", 11.94, 108.45, "vn");

    GeocodingClient geocoding = mock(GeocodingClient.class);
    PlacesClient places = mock(PlacesClient.class);
    CoverImageClient covers = mock(CoverImageClient.class);
    DestinationCacheStore store = mock(DestinationCacheStore.class);
    DestinationService service;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(List.of(), null, null, null,
                new AppProperties.Cache(14, 14, 3), null, null, null);
        service = new DestinationService(geocoding, places, covers, store, Clock.fixed(NOW, ZoneOffset.UTC), props);
        when(store.findAlias("dalat")).thenReturn(Optional.of(DA_LAT));
        when(covers.find(anyString())).thenReturn(Optional.empty());
        when(places.search(any(), anyDouble(), anyDouble())).thenReturn(List.of());
    }

    @AfterEach
    void tearDown() {
        service.destroy();
    }

    private DestinationCacheEntity row(Duration age) {
        DestinationCacheEntity e = new DestinationCacheEntity(DA_LAT.placeId(), "Đà Lạt", 11.94, 108.45, NOW.minus(age));
        e.refresh("Đà Lạt", null, null, NOW.minus(age));
        return e;
    }

    private static DestinationData data() {
        return new DestinationData(DestinationData.SCHEMA_VERSION, DA_LAT.placeId(), "Đà Lạt", 11.94, 108.45,
                Map.of(PlaceCategory.SPOT, List.of()), null, false, NOW);
    }

    @Test
    void freshCacheIsHitWithoutCallingApis() {
        DestinationCacheEntity cached = row(Duration.ofDays(1));
        when(store.find(DA_LAT.placeId())).thenReturn(Optional.of(cached));
        when(store.read(cached)).thenReturn(Optional.of(data()));

        DestinationLoad load = service.search("Đà Lạt");

        assertEquals(CacheStatus.HIT, load.status());
        verify(places, never()).search(any(), anyDouble(), anyDouble());
        verify(geocoding, never()).geocode(anyString());
    }

    @Test
    void expiredCacheIsRefetchedAndStored() {
        when(store.find(DA_LAT.placeId())).thenReturn(Optional.of(row(Duration.ofDays(15))));

        DestinationLoad load = service.search("da lat");

        assertEquals(CacheStatus.MISS, load.status());
        verify(places, times(PlaceCategory.values().length)).search(any(), anyDouble(), anyDouble());
        verify(store).upsert(any(), any());
    }

    @Test
    void apiFailureFallsBackToStaleCache() {
        DestinationCacheEntity old = row(Duration.ofDays(30));
        when(store.find(DA_LAT.placeId())).thenReturn(Optional.of(old));
        when(store.read(old)).thenReturn(Optional.of(data()));
        when(places.search(any(), anyDouble(), anyDouble())).thenThrow(new ExternalApiException("hỏng", null));

        DestinationLoad load = service.search("Đà Lạt");

        assertEquals(CacheStatus.STALE, load.status());
        assertFalse(load.warnings().isEmpty());
        verify(store, never()).upsert(any(), any());
    }

    @Test
    void partialFailureIsNotCached() {
        when(store.find(DA_LAT.placeId())).thenReturn(Optional.empty());
        when(places.search(any(), anyDouble(), anyDouble())).thenReturn(List.of());
        when(places.search(org.mockito.ArgumentMatchers.eq(PlaceCategory.CAFE), anyDouble(), anyDouble()))
                .thenThrow(new ExternalApiException("hỏng", null));

        DestinationLoad load = service.search("Đà Lạt");

        assertEquals(CacheStatus.MISS, load.status());
        assertFalse(load.warnings().isEmpty());
        verify(store, never()).upsert(any(), any());
    }

    @Test
    void concurrentRequestsCallApisOnlyOnce() throws Exception {
        when(store.find(DA_LAT.placeId())).thenReturn(Optional.empty());
        CountDownLatch release = new CountDownLatch(1);
        when(places.search(any(), anyDouble(), anyDouble())).thenAnswer(inv -> {
            release.await(5, TimeUnit.SECONDS);
            return List.of();
        });

        try (var pool = Executors.newFixedThreadPool(2)) {
            Future<DestinationLoad> a = pool.submit(() -> service.search("Đà Lạt"));
            Future<DestinationLoad> b = pool.submit(() -> service.search("Đà Lạt"));
            Thread.sleep(300);
            release.countDown();
            assertEquals(a.get(5, TimeUnit.SECONDS).data().key(), b.get(5, TimeUnit.SECONDS).data().key());
        }
        verify(places, times(PlaceCategory.values().length)).search(any(), anyDouble(), anyDouble());
        verify(store, times(1)).upsert(any(), any());
    }
}
