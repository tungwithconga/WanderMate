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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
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

    private final GeocodingClient geocoding;
    private final PlacesClient places;
    private final CoverImageClient covers;
    private final DestinationCacheStore store;
    private final Clock clock;
    private final Duration ttl;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final ConcurrentHashMap<String, CompletableFuture<DestinationLoad>> inFlight = new ConcurrentHashMap<>();

    public DestinationService(GeocodingClient geocoding, PlacesClient places, CoverImageClient covers,
                              DestinationCacheStore store, Clock clock, AppProperties props) {
        this.geocoding = geocoding;
        this.places = places;
        this.covers = covers;
        this.store = store;
        this.clock = clock;
        this.ttl = Duration.ofDays(props.cache().destinationTtlDays());
    }

    /** Tìm theo tên người dùng gõ. */
    public DestinationLoad search(String query) {
        String norm = Texts.normalizeQuery(query);
        if (norm.isEmpty()) throw new IllegalArgumentException("Hãy nhập điểm đến");
        GeoResult geo = places.isDemo() ? null : store.findAlias(norm).orElse(null);
        if (geo == null) {
            geo = geocoding.geocode(query.trim())
                    .orElseThrow(() -> new NotFoundException("Không tìm thấy điểm đến \"" + query.trim() + "\""));
            if (!places.isDemo()) store.saveAlias(norm, geo, clock.instant());
        }
        return load(geo);
    }

    /** Đọc theo khóa (place_id) đã có từ lần tìm trước. */
    public DestinationLoad loadByKey(String key) {
        Optional<DestinationCacheEntity> row = store.find(key);
        GeoResult geo = row.map(r -> new GeoResult(r.getCacheKey(), r.getDisplayName(), r.getLat(), r.getLon(), null))
                .or(() -> store.findAliasByKey(key))
                .or(() -> places.isDemo() ? geocoding.geocode(key) : Optional.empty())
                .orElseThrow(() -> new NotFoundException("Chưa có dữ liệu điểm đến này, hãy tìm lại từ trang chủ"));
        return load(geo);
    }

    DestinationLoad load(GeoResult geo) {
        Optional<DestinationCacheEntity> cached = store.find(geo.placeId());
        Optional<DestinationData> fresh = cached.filter(this::isFresh).flatMap(store::read);
        if (fresh.isPresent()) {
            return new DestinationLoad(fresh.get(), CacheStatus.HIT, cached.get().getUpdatedAt(), List.of());
        }
        return singleFlight(geo.placeId(), () -> fetchAndStore(geo, cached));
    }

    boolean isFresh(DestinationCacheEntity row) {
        return row.getUpdatedAt().isAfter(clock.instant().minus(ttl));
    }

    private DestinationLoad fetchAndStore(GeoResult geo, Optional<DestinationCacheEntity> cached) {
        try {
            List<String> warnings = Collections.synchronizedList(new ArrayList<>());
            DestinationData data = fetch(geo, warnings);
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
    private DestinationData fetch(GeoResult geo, List<String> warnings) {
        Map<PlaceCategory, CompletableFuture<List<PlaceDto>>> jobs = new EnumMap<>(PlaceCategory.class);
        for (PlaceCategory c : PlaceCategory.values()) {
            jobs.put(c, CompletableFuture.supplyAsync(() -> places.search(c, geo.lat(), geo.lon()), executor));
        }
        CompletableFuture<Optional<CoverImage>> cover =
                CompletableFuture.supplyAsync(() -> covers.find(geo.displayName()), executor)
                        .exceptionally(e -> Optional.empty());

        Map<PlaceCategory, List<PlaceDto>> result = new EnumMap<>(PlaceCategory.class);
        ExternalApiException lastError = null;
        for (var e : jobs.entrySet()) {
            try {
                result.put(e.getKey(), e.getValue().join());
            } catch (CompletionException ex) {
                Throwable cause = ex.getCause();
                lastError = cause instanceof ExternalApiException api ? api
                        : new ExternalApiException(String.valueOf(cause.getMessage()), cause);
                warnings.add("Chưa tải được nhóm " + e.getKey());
                result.put(e.getKey(), List.of());
            }
        }
        if (lastError != null && result.values().stream().allMatch(List::isEmpty)) throw lastError;
        return new DestinationData(DestinationData.SCHEMA_VERSION, geo.placeId(), geo.displayName(), geo.lat(), geo.lon(),
                result, cover.join().orElse(null), places.isDemo(), clock.instant());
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
