package com.travelplanner.group;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Một món đồ hoặc việc cần chuẩn bị, có thể giao cho một thành viên. */
@Entity
@Table(name = "trip_checklist")
public class ChecklistItem {

    @Id
    private UUID id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Column(nullable = false)
    private String text;

    private String assignee;

    @Column(nullable = false)
    private boolean done;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ChecklistItem() {
    }

    public ChecklistItem(UUID tripId, String text, String assignee, Instant now) {
        this.id = UUID.randomUUID();
        this.tripId = tripId;
        this.text = text;
        this.assignee = assignee;
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public String getText() { return text; }
    public String getAssignee() { return assignee; }
    public boolean isDone() { return done; }
    public Instant getCreatedAt() { return createdAt; }

    public void setDone(boolean done) { this.done = done; }
    public void setAssignee(String assignee) { this.assignee = assignee; }
}
