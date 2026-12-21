package com.travelplanner.group;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Thành viên của chuyến đi, chỉ có tên (không cần tài khoản). */
@Entity
@Table(name = "trip_members")
public class TripMember {

    @Id
    private UUID id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Column(nullable = false)
    private String name;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TripMember() {
    }

    public TripMember(UUID tripId, String name, Instant now) {
        this.id = UUID.randomUUID();
        this.tripId = tripId;
        this.name = name;
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTripId() { return tripId; }
    public String getName() { return name; }
    public Instant getCreatedAt() { return createdAt; }
}
