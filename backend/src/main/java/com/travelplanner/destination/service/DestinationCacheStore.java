package com.travelplanner.destination.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.destination.dto.CoverImage;
import com.travelplanner.destination.dto.DestinationData;
import com.travelplanner.destination.dto.GeoResult;
import com.travelplanner.destination.entity.DestinationCacheEntity;
import com.travelplanner.destination.entity.GeocodeAlias;
import com.travelplanner.destination.repository.DestinationCacheRepository;
import com.travelplanner.destination.repository.GeocodeAliasRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Đọc/ghi bảng cache trong các transaction ngắn. Tách khỏi DestinationService để không giữ
 * kết nối database trong lúc chờ API ngoài (pool chỉ có 3 kết nối trên gói Free).
 */
@Component
public class DestinationCacheStore {

    static final String GEOAPIFY_VERSION = "v2";
    static final int COVER_VERSION = CoverImage.CURRENT_VERSION;

    private final DestinationCacheRepository cacheRepo;
    private final GeocodeAliasRepository aliasRepo;
    private final ObjectMapper mapper;

    public DestinationCacheStore(DestinationCacheRepository cacheRepo, GeocodeAliasRepository aliasRepo,
                                 ObjectMapper mapper) {
        this.cacheRepo = cacheRepo;
        this.aliasRepo = aliasRepo;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public Optional<GeoResult> findAlias(String normalized) {
        return aliasRepo.findById(normalized).map(DestinationCacheStore::toGeo);
    }

    @Transactional(readOnly = true)
    public Optional<GeoResult> findAliasByKey(String key) {
        return aliasRepo.findFirstByCacheKey(key).map(DestinationCacheStore::toGeo);
    }

    @Transactional
    public void saveAlias(String normalized, GeoResult g, Instant now) {
        if (!aliasRepo.existsById(normalized)) {
            aliasRepo.save(new GeocodeAlias(normalized, g.placeId(), g.displayName(), g.lat(), g.lon(), now));
        }
    }

    @Transactional(readOnly = true)
    public Optional<DestinationCacheEntity> find(String key) {
        return cacheRepo.findByCacheKey(key);
    }

    @Transactional
    public void upsert(DestinationData data, Instant now) {
        DestinationCacheEntity row = cacheRepo.findByCacheKey(data.key())
                .orElseGet(() -> new DestinationCacheEntity(data.key(), data.displayName(), data.lat(), data.lon(), now));
        row.refresh(data.displayName(), mapper.valueToTree(data), sourceVersions(data), now);
        cacheRepo.save(row);
    }

    /** Chỉ đánh dấu phiên bản ảnh bìa hiện hành khi thực sự lưu được ảnh bìa đã chuẩn hóa. */
    JsonNode sourceVersions(DestinationData data) {
        int coverVersion = (data.cover() != null && Integer.valueOf(CoverImage.CURRENT_VERSION).equals(data.cover().version()))
                ? COVER_VERSION
                : 0;
        return mapper.valueToTree(Map.of(
                "geoapify", GEOAPIFY_VERSION,
                "schema", DestinationData.SCHEMA_VERSION,
                "cover", coverVersion));
    }

    /** Kiểm tra bản ghi cache đã được làm mới ảnh bìa theo phiên bản chuẩn hóa hiện tại chưa. */
    public static boolean isCoverCurrent(DestinationCacheEntity row) {
        if (row == null) return false;
        JsonNode v = row.getSourceVersions();
        if (v == null) return true;
        return v.path("cover").asInt(0) >= COVER_VERSION;
    }

    /** Đọc payload; trả empty nếu bản ghi thuộc định dạng cũ hoặc hỏng (coi như chưa có cache). */
    public Optional<DestinationData> read(DestinationCacheEntity row) {
        JsonNode v = row.getSourceVersions();
        if (v == null || v.path("schema").asInt(-1) != DestinationData.SCHEMA_VERSION) return Optional.empty();
        try {
            return Optional.of(mapper.treeToValue(row.getPayload(), DestinationData.class));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static GeoResult toGeo(GeocodeAlias a) {
        return new GeoResult(a.getCacheKey(), a.getDisplayName(), a.getLat(), a.getLon(), null);
    }
}
