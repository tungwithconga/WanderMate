package com.travelplanner.destination.entity;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Một dòng cache điểm đến. payload để dạng JsonNode (không map thẳng sang record) để bản ghi cũ
 * khác định dạng vẫn đọc được; service tự kiểm tra source_versions trước khi dùng.
 */
@Entity
@Table(name = "destination_cache")
public class DestinationCacheEntity {

    @Id
    private UUID id;

    @Column(name = "cache_key", nullable = false, unique = true)
    private String cacheKey;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    private double lat;
    private double lon;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private JsonNode payload;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "source_versions", nullable = false)
    private JsonNode sourceVersions;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DestinationCacheEntity() {
    }

    public DestinationCacheEntity(String cacheKey, String displayName, double lat, double lon, Instant now) {
        this.id = UUID.randomUUID();
        this.cacheKey = cacheKey;
        this.displayName = displayName;
        this.lat = lat;
        this.lon = lon;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void refresh(String displayName, JsonNode payload, JsonNode sourceVersions, Instant now) {
        this.displayName = displayName;
        this.payload = payload;
        this.sourceVersions = sourceVersions;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getCacheKey() { return cacheKey; }
    public String getDisplayName() { return displayName; }
    public double getLat() { return lat; }
    public double getLon() { return lon; }
    public JsonNode getPayload() { return payload; }
    public JsonNode getSourceVersions() { return sourceVersions; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
