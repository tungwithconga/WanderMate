package com.travelplanner.destination.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Tên điểm đến đã chuẩn hóa -> cache_key, để cùng một nơi chỉ geocode một lần. */
@Entity
@Table(name = "geocode_alias")
public class GeocodeAlias {

    @Id
    @Column(name = "query_normalized")
    private String queryNormalized;

    @Column(name = "cache_key", nullable = false)
    private String cacheKey;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    private double lat;
    private double lon;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected GeocodeAlias() {
    }

    public GeocodeAlias(String queryNormalized, String cacheKey, String displayName, double lat, double lon, Instant now) {
        this.queryNormalized = queryNormalized;
        this.cacheKey = cacheKey;
        this.displayName = displayName;
        this.lat = lat;
        this.lon = lon;
        this.createdAt = now;
    }

    public String getQueryNormalized() { return queryNormalized; }
    public String getCacheKey() { return cacheKey; }
    public String getDisplayName() { return displayName; }
    public double getLat() { return lat; }
    public double getLon() { return lon; }
}
