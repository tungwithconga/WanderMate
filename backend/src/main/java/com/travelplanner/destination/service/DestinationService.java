package com.travelplanner.destination.service;

import com.travelplanner.common.ExternalApiException;
import com.travelplanner.common.NotFoundException;
import com.travelplanner.common.Texts;
import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.client.CoverImageClient;
import com.travelplanner.destination.client.GeocodingClient;
import com.travelplanner.destination.client.PlacesClient;
import com.travelplanner.destination.dto.CacheStatus;
import com.travelplanner.destination.dto.CoverImage;
import com.travelplanner.destination.dto.DestinationData;
import com.travelplanner.destination.dto.DestinationLoad;
import com.travelplanner.destination.dto.GeoResult;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.entity.DestinationCacheEntity;
import com.travelplanner.destination.service.VnDestinationCatalog.VnDestination;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * Cache-Aside cho dữ liệu điểm đến:
 * 1) tên -> geocode_alias (hoặc geocode một lần), 2) đọc destination_cache, còn hạn thì trả luôn (HIT),
 * 3) hết hạn/chưa có thì gọi Geoapify song song, lưu đè, trả về (MISS),
 * 4) API lỗi mà còn cache cũ thì trả cache cũ kèm cảnh báo (STALE).
 * Hai request cùng điểm đến cùng lúc chỉ gọi API ngoài một lần.
 */
@Service
public class DestinationService implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(DestinationService.class);
    private static final Duration COVER_RETRY_COOLDOWN = Duration.ofMinutes(10);
    private static final int MAX_COVER_RETRY_ENTRIES = 200;

    private final GeocodingClient geocoding;
    private final PlacesClient places;
    private final CoverImageClient covers;
    private final DestinationCacheStore store;
    private final VnDestinationCatalog catalog;
    private final Clock clock;
    private final Duration ttl;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final ConcurrentHashMap<String, CompletableFuture<DestinationLoad>> inFlight = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> coverRetryAfter = new ConcurrentHashMap<>();

    @Autowired
    public DestinationService(GeocodingClient geocoding, PlacesClient places, CoverImageClient covers,
                              DestinationCacheStore store, VnDestinationCatalog catalog, Clock clock, AppProperties props) {
        this.geocoding = geocoding;
        this.places = places;
        this.covers = covers;
        this.store = store;
        this.catalog = catalog;
        this.clock = clock;
        this.ttl = Duration.ofDays(props.cache().destinationTtlDays());
    }

    public DestinationService(GeocodingClient geocoding, PlacesClient places, CoverImageClient covers,
                              DestinationCacheStore store, Clock clock, AppProperties props) {
        this(geocoding, places, covers, store, VnDestinationCatalog.loadDefault(), clock, props);
    }

    /** Tìm theo tên người dùng gõ. */
    public DestinationLoad search(String query) {
        String norm = Texts.normalizeQuery(query);
        if (norm.isEmpty()) throw new IllegalArgumentException("Hãy nhập điểm đến");
        GeoResult geo = places.isDemo() ? null : store.findAlias(norm).orElse(null);
        boolean newlyGeocoded = false;
        if (geo == null) {
            geo = geocoding.geocode(query.trim())
                    .orElseThrow(() -> new NotFoundException("Không tìm thấy điểm đến \"" + query.trim() + "\""));
            newlyGeocoded = true;
        }
        Optional<VnDestination> vn = catalog.match(query, geo.displayName());
        String cleanName = catalog.cleanDisplayName(geo.displayName(), vn);
        GeoResult normalizedGeo = new GeoResult(geo.placeId(), cleanName, geo.lat(), geo.lon(), geo.countryCode());
        if (newlyGeocoded && !places.isDemo()) {
            store.saveAlias(norm, normalizedGeo, clock.instant());
        }
        return load(normalizedGeo, vn);
    }

    /** Đọc theo khóa (place_id) đã có từ lần tìm trước. */
    public DestinationLoad loadByKey(String key) {
        Optional<DestinationCacheEntity> row = store.find(key);
        GeoResult geo = row.map(r -> new GeoResult(r.getCacheKey(), r.getDisplayName(), r.getLat(), r.getLon(), null))
                .or(() -> store.findAliasByKey(key))
                .or(() -> places.isDemo() ? geocoding.geocode(key) : Optional.empty())
                .orElseThrow(() -> new NotFoundException("Chưa có dữ liệu điểm đến này, hãy tìm lại từ trang chủ"));
        Optional<VnDestination> vn = catalog.match(geo.displayName(), key);
        String cleanName = catalog.cleanDisplayName(geo.displayName(), vn);
        return load(new GeoResult(geo.placeId(), cleanName, geo.lat(), geo.lon(), geo.countryCode()), vn);
    }

    DestinationLoad load(GeoResult geo) {
        Optional<VnDestination> vn = catalog.match(geo.displayName(), geo.placeId());
        String cleanName = catalog.cleanDisplayName(geo.displayName(), vn);
        return load(new GeoResult(geo.placeId(), cleanName, geo.lat(), geo.lon(), geo.countryCode()), vn);
    }

    private DestinationLoad load(GeoResult geo, Optional<VnDestination> vn) {
        Optional<DestinationCacheEntity> cached = store.find(geo.placeId());
        Optional<DestinationData> fresh = cached.filter(this::isFresh).flatMap(store::read);
        if (fresh.isPresent()) {
            DestinationData data = refreshCoverIfNeeded(cached.get(), fresh.get(), geo, vn);
            return new DestinationLoad(data, CacheStatus.HIT, cached.get().getUpdatedAt(), List.of());
        }
        return singleFlight(geo.placeId(), () -> fetchAndStore(geo, vn, cached));
    }

    /**
     * Nếu bản ghi cache còn hạn nhưng thiếu ảnh bìa, lưu ảnh bìa cũ (thiếu cờ phiên bản chuẩn hóa)
     * hoặc tên hành chính dài, chỉ làm mới ảnh bìa + displayName (không gọi lại Geoapify, 0 credit).
     * Khi Unsplash trả rỗng, giữ nguyên ảnh cũ (không xóa về null) và tạm hoãn thử lại theo cooldown.
     */
    private DestinationData refreshCoverIfNeeded(DestinationCacheEntity row, DestinationData data,
                                                 GeoResult geo, Optional<VnDestination> vn) {
        if (data.demo()) return data;
        String targetName = geo.displayName() != null && !geo.displayName().isBlank() ? geo.displayName() : data.displayName();
        boolean nameChanged = !Objects.equals(data.displayName(), targetName);
        boolean coverMissing = data.cover() == null;
        boolean coverOutdated = coverMissing
                || !DestinationCacheStore.isCoverCurrent(row)
                || !Integer.valueOf(CoverImage.CURRENT_VERSION).equals(data.cover().version());
        if (!nameChanged && !coverOutdated) return data;

        CoverImage nextCover = data.cover();
        boolean shouldPersist = nameChanged;
        if (coverOutdated && covers.isEnabled()) {
            Instant now = clock.instant();
            Instant retryAt = coverRetryAfter.get(data.key());
            if (retryAt == null || !now.isBefore(retryAt)) {
                Optional<CoverImage> fetched = fetchCover(targetName, vn);
                if (fetched.isPresent()) {
                    nextCover = fetched.get();
                    coverRetryAfter.remove(data.key());
                    shouldPersist = true;
                } else {
                    if (coverRetryAfter.size() >= MAX_COVER_RETRY_ENTRIES) coverRetryAfter.clear();
                    coverRetryAfter.put(data.key(), now.plus(COVER_RETRY_COOLDOWN));
                    log.warn("Chưa lấy được ảnh bìa chuẩn hóa cho {} ({}), giữ ảnh cũ và thử lại sau {} phút",
                            data.key(), targetName, COVER_RETRY_COOLDOWN.toMinutes());
                }
            }
        }
        DestinationData updated = new DestinationData(data.schema(), data.key(), targetName, data.lat(), data.lon(),
                data.places(), nextCover, data.demo(), data.fetchedAt());
        if (shouldPersist) {
            try {
                store.upsert(updated, row.getUpdatedAt());
            } catch (RuntimeException e) {
                log.warn("Không cập nhật được ảnh bìa chuẩn hóa cho {}: {}", data.key(), e.getMessage());
            }
        }
        return updated;
    }

    boolean isFresh(DestinationCacheEntity row) {
        return row.getUpdatedAt().isAfter(clock.instant().minus(ttl));
    }

    private DestinationLoad fetchAndStore(GeoResult geo, Optional<VnDestination> vn, Optional<DestinationCacheEntity> cached) {
        try {
            List<String> warnings = Collections.synchronizedList(new ArrayList<>());
            DestinationData data = fetch(geo, vn, warnings);
            Instant now = clock.instant();
            if (warnings.isEmpty() && !data.demo()) {
                store.upsert(data, now);
            } else if (!warnings.isEmpty()) {
                warnings.add("Một phần dữ liệu chưa tải được, lần tìm sau sẽ thử lại.");
            }
            return new DestinationLoad(data, CacheStatus.MISS, now, List.copyOf(warnings));
        } catch (ExternalApiException e) {
            Optional<DestinationData> stale = cached.flatMap(store::read);
            if (stale.isPresent()) {
                log.warn("Dùng cache cũ cho {}: {}", geo.placeId(), e.getMessage());
                return new DestinationLoad(stale.get(), CacheStatus.STALE, cached.get().getUpdatedAt(),
                        List.of("Không cập nhật được dữ liệu mới, đang hiện dữ liệu lưu từ trước."));
            }
            throw e;
        }
    }

    /** Gọi song song mọi nhóm địa điểm + ảnh bìa. Nhóm nào lỗi thì ghi cảnh báo; lỗi hết thì ném lỗi. */
    private DestinationData fetch(GeoResult geo, Optional<VnDestination> vn, List<String> warnings) {
        Map<PlaceCategory, CompletableFuture<List<PlaceDto>>> jobs = new EnumMap<>(PlaceCategory.class);
        for (PlaceCategory c : PlaceCategory.values()) {
            jobs.put(c, CompletableFuture.supplyAsync(() -> places.search(c, geo.lat(), geo.lon()), executor));
        }
        CompletableFuture<Optional<CoverImage>> cover =
                CompletableFuture.supplyAsync(() -> fetchCover(geo.displayName(), vn), executor)
                        .exceptionally(e -> Optional.empty());

        Map<PlaceCategory, List<PlaceDto>> result = new EnumMap<>(PlaceCategory.class);
        ExternalApiException lastError = null;
        int failed = 0;
        for (var e : jobs.entrySet()) {
            try {
                result.put(e.getKey(), e.getValue().join());
            } catch (CompletionException ex) {
                Throwable cause = ex.getCause();
                lastError = cause instanceof ExternalApiException api ? api
                        : new ExternalApiException(String.valueOf(cause.getMessage()), cause);
                failed++;
                warnings.add("Chưa tải được nhóm " + e.getKey());
                result.put(e.getKey(), List.of());
            }
        }
        if (lastError != null && failed == jobs.size()) throw lastError;
        return new DestinationData(DestinationData.SCHEMA_VERSION, geo.placeId(), geo.displayName(), geo.lat(), geo.lon(),
                result, cover.join().orElse(null), places.isDemo(), clock.instant());
    }

    private Optional<CoverImage> fetchCover(String displayName, Optional<VnDestination> vn) {
        if (vn.isPresent()) {
            VnDestination dest = vn.get();
            Optional<CoverImage> primary = covers.find(dest.unsplashQuery(), dest.excludeKeywords());
            if (primary.isPresent()) return primary;
            String fallbackQuery = Texts.fold(dest.displayName()).trim();
            if (!fallbackQuery.isEmpty() && !fallbackQuery.equalsIgnoreCase(dest.unsplashQuery().trim())) {
                log.info("Ảnh bìa truy vấn chi tiết rỗng cho {}, thử lại với \"{}\"", dest.key(), fallbackQuery);
                return covers.find(fallbackQuery, dest.excludeKeywords());
            }
            return Optional.empty();
        }
        return covers.find(displayName);
    }

    private DestinationLoad singleFlight(String key, Supplier<DestinationLoad> work) {
        CompletableFuture<DestinationLoad> mine = new CompletableFuture<>();
        CompletableFuture<DestinationLoad> running = inFlight.putIfAbsent(key, mine);
        if (running != null) {
            try {
                return running.join();
            } catch (CompletionException e) {
                throw e.getCause() instanceof RuntimeException r ? r : e;
            }
        }
        try {
            DestinationLoad r = work.get();
            mine.complete(r);
            return r;
        } catch (RuntimeException e) {
            mine.completeExceptionally(e);
            throw e;
        } finally {
            inFlight.remove(key, mine);
        }
    }

    @Override
    public void destroy() {
        executor.close();
    }
}
