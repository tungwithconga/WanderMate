package com.travelplanner.destination.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.client.CoverImageClient;
import com.travelplanner.destination.client.GeocodingClient;
import com.travelplanner.destination.client.PlacesClient;
import com.travelplanner.destination.client.UnsplashClient;
import com.travelplanner.destination.dto.CacheStatus;
import com.travelplanner.destination.dto.CoverImage;
import com.travelplanner.destination.dto.DestinationData;
import com.travelplanner.destination.dto.DestinationLoad;
import com.travelplanner.destination.dto.GeoResult;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.entity.DestinationCacheEntity;
import com.travelplanner.destination.service.VnDestinationCatalog.VnDestination;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VnDestinationCatalogTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final VnDestinationCatalog catalog = new VnDestinationCatalog(mapper);

    @Test
    void loadsAtLeast25VietnameseDestinationsWithRequiredFields() {
        List<VnDestination> all = catalog.all();
        assertTrue(all.size() >= 25 && all.size() <= 35, "Expected 25-35 entries, got " + all.size());
        for (VnDestination d : all) {
            assertFalse(d.key().isBlank());
            assertFalse(d.displayName().isBlank());
            assertFalse(d.aliases().isEmpty());
            assertFalse(d.unsplashQuery().isBlank());
            assertFalse(d.excludeKeywords().isEmpty());
        }
    }

    @Test
    void matchesPhuQuocFromAdministrativeNameAndAliases() {
        VnDestination pq = catalog.match("Đặc khu Phú Quốc").orElseThrow();
        assertEquals("phu-quoc", pq.key());
        assertEquals("Phú Quốc", pq.displayName());
        assertTrue(pq.excludeKeywords().contains("ha long"));
        assertTrue(pq.excludeKeywords().contains("ninh binh"));

        assertEquals("Phú Quốc", catalog.cleanDisplayName("Đặc khu Phú Quốc", Optional.of(pq)));
        assertEquals("phu-quoc", catalog.match("đảo ngọc").orElseThrow().key());
        assertEquals("phu-quoc", catalog.match("phu quoc").orElseThrow().key());
        assertEquals("da-lat", catalog.match("Thành phố Đà Lạt, Lâm Đồng").orElseThrow().key());
        assertEquals("sa-pa", catalog.match("Thị xã Sa Pa").orElseThrow().key());
        assertEquals("ho-chi-minh", catalog.match("Sài Gòn").orElseThrow().key());
    }

    @Test
    void stripsAdministrativePrefixForUnlistedDestinations() {
        assertTrue(catalog.match("Thành phố Cao Bằng").isEmpty());
        assertEquals("Cao Bằng", catalog.cleanDisplayName("Thành phố Cao Bằng", Optional.empty()));
        assertEquals("Thị xã Sơn Tây".replace("Thị xã ", ""),
                catalog.cleanDisplayName("Thị xã Sơn Tây", Optional.empty()));
    }

    @Test
    void unsplashSelectPhotoFiltersOutExcludedRegionKeywords() throws Exception {
        VnDestination pq = catalog.match("Đặc khu Phú Quốc").orElseThrow();
        JsonNode response = mapper.readTree("""
                {
                  "results": [
                    {
                      "slug": "ha-long-bay-limestone-boats-123",
                      "alt_description": "Boats cruising through Ha Long Bay karst islands",
                      "description": "Morning mist in Halong Bay",
                      "urls": { "regular": "https://images.unsplash.com/photo-wrong-halong" },
                      "user": { "name": "Wrong Author", "links": { "html": "https://unsplash.com/@wrong" } }
                    },
                    {
                      "slug": "ninh-binh-river-456",
                      "alt_description": "Boat on river in Ninh Binh",
                      "description": null,
                      "urls": { "regular": "https://images.unsplash.com/photo-wrong-ninhbinh" },
                      "user": { "name": "Wrong Author 2", "links": { "html": "https://unsplash.com/@wrong2" } }
                    },
                    {
                      "slug": "phu-quoc-sunset-beach-789",
                      "alt_description": "Golden sunset over tropical beach in Phu Quoc island",
                      "description": "Palm trees and calm sea",
                      "urls": { "regular": "https://images.unsplash.com/photo-right-phuquoc" },
                      "user": { "name": "Right Author", "links": { "html": "https://unsplash.com/@right" } }
                    }
                  ]
                }
                """);

        CoverImage chosen = UnsplashClient.selectPhoto(response, pq.excludeKeywords()).orElseThrow();
        assertEquals("https://images.unsplash.com/photo-right-phuquoc", chosen.url());
        assertEquals("Right Author", chosen.author());
        assertEquals(CoverImage.CURRENT_VERSION, chosen.version());
    }

    @Test
    void unsplashSelectPhotoReturnsEmptyWhenAllPhotosAreExcluded() throws Exception {
        JsonNode response = mapper.readTree("""
                {
                  "results": [
                    {
                      "alt_description": "Ha Long Bay boats",
                      "description": "",
                      "urls": { "regular": "https://images.unsplash.com/photo-1" },
                      "user": { "name": "A", "links": { "html": "https://unsplash.com/@a" } }
                    }
                  ]
                }
                """);
        assertTrue(UnsplashClient.selectPhoto(response, List.of("ha long", "halong")).isEmpty());
    }

    @Test
    void staleCoverVersionInCacheAutoRefreshesWithoutCallingGeoapify() {
        Instant now = Instant.parse("2026-12-28T05:00:00Z");
        GeocodingClient geocoding = mock(GeocodingClient.class);
        PlacesClient places = mock(PlacesClient.class);
        CoverImageClient covers = mock(CoverImageClient.class);
        DestinationCacheStore store = mock(DestinationCacheStore.class);
        AppProperties props = new AppProperties(List.of(), null, null, null,
                new AppProperties.Cache(14, 14, 3), null, null, null);
        DestinationService service = new DestinationService(
                geocoding, places, covers, store, catalog, Clock.fixed(now, ZoneOffset.UTC), props);

        try {
            GeoResult cachedGeo = new GeoResult("place-pq", "Đặc khu Phú Quốc", 10.22, 103.95, "vn");
            when(store.findAlias("dackhuphuquoc")).thenReturn(Optional.of(cachedGeo));

            DestinationCacheEntity entity = new DestinationCacheEntity(
                    "place-pq", "Đặc khu Phú Quốc", 10.22, 103.95, now.minus(Duration.ofDays(2)));
            JsonNode oldVersions = mapper.valueToTree(Map.of("geoapify", "v2", "schema", 1));
            entity.refresh("Đặc khu Phú Quốc", null, oldVersions, now.minus(Duration.ofDays(2)));

            CoverImage oldWrongCover = new CoverImage("https://images.unsplash.com/old-halong", "Old", "https://unsplash.com/@old", "unsplash");
            DestinationData oldData = new DestinationData(DestinationData.SCHEMA_VERSION, "place-pq",
                    "Đặc khu Phú Quốc", 10.22, 103.95, Map.of(PlaceCategory.SPOT, List.of()), oldWrongCover, false, now.minus(Duration.ofDays(2)));

            when(store.find("place-pq")).thenReturn(Optional.of(entity));
            when(store.read(entity)).thenReturn(Optional.of(oldData));
            when(covers.isEnabled()).thenReturn(true);

            VnDestination pq = catalog.match("Đặc khu Phú Quốc").orElseThrow();
            CoverImage fixedCover = new CoverImage("https://images.unsplash.com/fixed-pq", "New", "https://unsplash.com/@new", "unsplash", CoverImage.CURRENT_VERSION);
            when(covers.find(eq(pq.unsplashQuery()), eq(pq.excludeKeywords()))).thenReturn(Optional.of(fixedCover));

            DestinationLoad load = service.search("Đặc khu Phú Quốc");

            assertEquals(CacheStatus.HIT, load.status());
            assertEquals("Phú Quốc", load.data().displayName());
            assertNotNull(load.data().cover());
            assertEquals("https://images.unsplash.com/fixed-pq", load.data().cover().url());
            assertEquals(CoverImage.CURRENT_VERSION, load.data().cover().version());
            verify(places, never()).search(any(), anyDouble(), anyDouble());
            verify(covers).find(eq(pq.unsplashQuery()), eq(pq.excludeKeywords()));
            verify(store).upsert(any(), eq(entity.getUpdatedAt()));
        } finally {
            service.destroy();
        }
    }

    @Test
    void daLatFallsBackToSimplerQueryWhenNarrowQueryReturnsEmpty() {
        Instant now = Instant.parse("2026-12-31T05:00:00Z");
        GeocodingClient geocoding = mock(GeocodingClient.class);
        PlacesClient places = mock(PlacesClient.class);
        CoverImageClient covers = mock(CoverImageClient.class);
        DestinationCacheStore store = mock(DestinationCacheStore.class);
        AppProperties props = new AppProperties(List.of(), null, null, null,
                new AppProperties.Cache(14, 14, 3), null, null, null);
        DestinationService service = new DestinationService(
                geocoding, places, covers, store, catalog, Clock.fixed(now, ZoneOffset.UTC), props);

        try {
            GeoResult geo = new GeoResult("place-dl", "Đà Lạt", 11.94, 108.45, "vn");
            when(store.findAlias("dalat")).thenReturn(Optional.of(geo));
            when(store.find("place-dl")).thenReturn(Optional.empty());
            when(places.search(any(), anyDouble(), anyDouble())).thenReturn(List.of());

            VnDestination dl = catalog.match("Đà Lạt").orElseThrow();
            CoverImage fallbackCover = new CoverImage(
                    "https://images.unsplash.com/dalat-fallback", "Author", "https://unsplash.com/@a",
                    "unsplash", CoverImage.CURRENT_VERSION);
            when(covers.find(eq(dl.unsplashQuery()), eq(dl.excludeKeywords()))).thenReturn(Optional.empty());
            when(covers.find(eq("da lat"), eq(dl.excludeKeywords()))).thenReturn(Optional.of(fallbackCover));

            DestinationLoad load = service.search("Đà Lạt");

            assertNotNull(load.data().cover());
            assertEquals("https://images.unsplash.com/dalat-fallback", load.data().cover().url());
            verify(covers).find(eq(dl.unsplashQuery()), eq(dl.excludeKeywords()));
            verify(covers).find(eq("da lat"), eq(dl.excludeKeywords()));
        } finally {
            service.destroy();
        }
    }

    @Test
    void cachedDaLatWithNullCoverRetriesEvenWhenCoverVersionIsCurrent() {
        Instant now = Instant.parse("2026-12-31T05:00:00Z");
        GeocodingClient geocoding = mock(GeocodingClient.class);
        PlacesClient places = mock(PlacesClient.class);
        CoverImageClient covers = mock(CoverImageClient.class);
        DestinationCacheStore store = mock(DestinationCacheStore.class);
        AppProperties props = new AppProperties(List.of(), null, null, null,
                new AppProperties.Cache(14, 14, 3), null, null, null);
        DestinationService service = new DestinationService(
                geocoding, places, covers, store, catalog, Clock.fixed(now, ZoneOffset.UTC), props);

        try {
            GeoResult geo = new GeoResult("place-dl", "Đà Lạt", 11.94, 108.45, "vn");
            when(store.findAlias("dalat")).thenReturn(Optional.of(geo));

            DestinationCacheEntity entity = new DestinationCacheEntity(
                    "place-dl", "Đà Lạt", 11.94, 108.45, now.minus(Duration.ofDays(1)));
            JsonNode currentVersions = mapper.valueToTree(Map.of("geoapify", "v2", "schema", 1, "cover", CoverImage.CURRENT_VERSION));
            entity.refresh("Đà Lạt", null, currentVersions, now.minus(Duration.ofDays(1)));

            DestinationData cachedNoCover = new DestinationData(DestinationData.SCHEMA_VERSION, "place-dl",
                    "Đà Lạt", 11.94, 108.45, Map.of(PlaceCategory.SPOT, List.of()), null, false, now.minus(Duration.ofDays(1)));

            when(store.find("place-dl")).thenReturn(Optional.of(entity));
            when(store.read(entity)).thenReturn(Optional.of(cachedNoCover));
            when(covers.isEnabled()).thenReturn(true);

            VnDestination dl = catalog.match("Đà Lạt").orElseThrow();
            CoverImage fixed = new CoverImage(
                    "https://images.unsplash.com/dalat-new", "Author", "https://unsplash.com/@a",
                    "unsplash", CoverImage.CURRENT_VERSION);
            when(covers.find(eq(dl.unsplashQuery()), eq(dl.excludeKeywords()))).thenReturn(Optional.of(fixed));

            DestinationLoad load = service.search("Đà Lạt");

            assertEquals(CacheStatus.HIT, load.status());
            assertNotNull(load.data().cover());
            assertEquals("https://images.unsplash.com/dalat-new", load.data().cover().url());
            verify(places, never()).search(any(), anyDouble(), anyDouble());
            verify(store).upsert(any(), eq(entity.getUpdatedAt()));
        } finally {
            service.destroy();
        }
    }

    @Test
    void refreshCoverKeepsOldCoverWhenUnsplashEmptyAndObeysRetryCooldown() {
        Instant[] nowRef = {Instant.parse("2026-12-31T05:00:00Z")};
        Clock mutableClock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return nowRef[0]; }
        };
        GeocodingClient geocoding = mock(GeocodingClient.class);
        PlacesClient places = mock(PlacesClient.class);
        CoverImageClient covers = mock(CoverImageClient.class);
        DestinationCacheStore store = mock(DestinationCacheStore.class);
        AppProperties props = new AppProperties(List.of(), null, null, null,
                new AppProperties.Cache(14, 14, 3), null, null, null);
        DestinationService service = new DestinationService(
                geocoding, places, covers, store, catalog, mutableClock, props);

        try {
            GeoResult geo = new GeoResult("place-dl", "Thành phố Đà Lạt", 11.94, 108.45, "vn");
            when(store.findAlias("dalat")).thenReturn(Optional.of(geo));

            DestinationCacheEntity entity = new DestinationCacheEntity(
                    "place-dl", "Thành phố Đà Lạt", 11.94, 108.45, nowRef[0].minus(Duration.ofDays(1)));
            JsonNode oldVersions = mapper.valueToTree(Map.of("geoapify", "v2", "schema", 1));
            entity.refresh("Thành phố Đà Lạt", null, oldVersions, nowRef[0].minus(Duration.ofDays(1)));

            CoverImage oldCover = new CoverImage(
                    "https://images.unsplash.com/old-dalat", "Old", "https://unsplash.com/@old", "unsplash", null);
            DestinationData oldData = new DestinationData(DestinationData.SCHEMA_VERSION, "place-dl",
                    "Thành phố Đà Lạt", 11.94, 108.45, Map.of(PlaceCategory.SPOT, List.of()), oldCover, false, nowRef[0].minus(Duration.ofDays(1)));

            when(store.find("place-dl")).thenReturn(Optional.of(entity));
            when(store.read(entity)).thenReturn(Optional.of(oldData));
            when(covers.isEnabled()).thenReturn(true);

            VnDestination dl = catalog.match("Đà Lạt").orElseThrow();
            when(covers.find(eq(dl.unsplashQuery()), eq(dl.excludeKeywords()))).thenReturn(Optional.empty());
            when(covers.find(eq("da lat"), eq(dl.excludeKeywords()))).thenReturn(Optional.empty());

            DestinationLoad first = service.search("Đà Lạt");
            assertEquals("Đà Lạt", first.data().displayName());
            assertNotNull(first.data().cover(), "Must not wipe existing cover to null when Unsplash returns empty");
            assertEquals("https://images.unsplash.com/old-dalat", first.data().cover().url());
            verify(covers, times(1)).find(eq(dl.unsplashQuery()), eq(dl.excludeKeywords()));

            // Immediate retry within cooldown should NOT call Unsplash again
            nowRef[0] = nowRef[0].plus(Duration.ofMinutes(2));
            service.search("Đà Lạt");
            verify(covers, times(1)).find(eq(dl.unsplashQuery()), eq(dl.excludeKeywords()));

            // After cooldown (10 min), retry calls Unsplash again
            nowRef[0] = nowRef[0].plus(Duration.ofMinutes(10));
            service.search("Đà Lạt");
            verify(covers, times(2)).find(eq(dl.unsplashQuery()), eq(dl.excludeKeywords()));
        } finally {
            service.destroy();
        }
    }

    @Test
    void destinationCacheStoreSetsCoverVersionZeroWhenCoverIsNull() {
        DestinationCacheStore store = new DestinationCacheStore(null, null, mapper);
        Instant now = Instant.parse("2026-12-31T05:00:00Z");

        DestinationData noCover = new DestinationData(DestinationData.SCHEMA_VERSION, "k1", "Đà Lạt",
                11.94, 108.45, Map.of(), null, false, now);
        assertEquals(0, store.sourceVersions(noCover).path("cover").asInt(-1));

        CoverImage oldCover = new CoverImage("https://images.unsplash.com/a", "A", "https://u", "unsplash", null);
        DestinationData unversioned = new DestinationData(DestinationData.SCHEMA_VERSION, "k1", "Đà Lạt",
                11.94, 108.45, Map.of(), oldCover, false, now);
        assertEquals(0, store.sourceVersions(unversioned).path("cover").asInt(-1));

        CoverImage currentCover = new CoverImage("https://images.unsplash.com/a", "A", "https://u", "unsplash", CoverImage.CURRENT_VERSION);
        DestinationData versioned = new DestinationData(DestinationData.SCHEMA_VERSION, "k1", "Đà Lạt",
                11.94, 108.45, Map.of(), currentCover, false, now);
        assertEquals(CoverImage.CURRENT_VERSION, store.sourceVersions(versioned).path("cover").asInt(-1));
    }
}
