package com.travelplanner.group;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Một lượt "thích" của thành viên cho một mục trong chuyến. */
@Entity
@Table(name = "trip_votes")
public class TripVote {

    @Id
    private UUID id;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Column(nullable = false)
    private String voter;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TripVote() {
    }

    public TripVote(UUID itemId, UUID tripId, String voter, Instant now) {
        this.id = UUID.randomUUID();
        this.itemId = itemId;
        this.tripId = tripId;
        this.voter = voter;
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getItemId() { return itemId; }
    public String getVoter() { return voter; }
    public Instant getCreatedAt() { return createdAt; }
}
