package com.travelplanner.itinerary.entity;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "itinerary_cache")
public class ItineraryCacheEntity {

    @Id
    @Column(name = "cache_hash")
    private String cacheHash;

    @Column(name = "cache_key", nullable = false)
    private String cacheKey;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private JsonNode payload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ItineraryCacheEntity() {
    }

    public ItineraryCacheEntity(String cacheHash, String cacheKey, JsonNode payload, Instant now) {
        this.cacheHash = cacheHash;
        this.cacheKey = cacheKey;
        this.payload = payload;
        this.createdAt = now;
    }

    public void replace(JsonNode payload, Instant now) {
        this.payload = payload;
        this.createdAt = now;
    }

    public String getCacheHash() { return cacheHash; }
    public String getCacheKey() { return cacheKey; }
    public JsonNode getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
}
