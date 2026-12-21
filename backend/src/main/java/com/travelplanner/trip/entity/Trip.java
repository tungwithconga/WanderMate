package com.travelplanner.trip.entity;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.destination.dto.BudgetLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Chuyến đi của nhóm. Ai có shareToken thì xem được; sửa cần mã sửa (lưu dạng hash BCrypt). */
@Entity
@Table(name = "trips")
public class Trip {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(name = "destination_key", nullable = false)
    private String destinationKey;

    @Column(name = "destination_name", nullable = false)
    private String destinationName;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    private int nights;

    @Column(name = "people_count")
    private int peopleCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "budget_level", nullable = false)
    private BudgetLevel budgetLevel;

    /** Các phong cách, ngăn cách bởi dấu phẩy. */
    @Column(nullable = false)
    private String styles;

    @Column(name = "share_token", nullable = false, unique = true)
    private String shareToken;

    @Column(name = "edit_code_hash", nullable = false)
    private String editCodeHash;

    @JdbcTypeCode(SqlTypes.JSON)
    private JsonNode plan;

    /** Khóa lạc quan: hai người sửa cùng lúc thì người sau nhận 409 và tải lại. */
    @Version
    private long version;

    @Column(name = "last_opened_at", nullable = false)
    private Instant lastOpenedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Trip() {
    }

    public Trip(String name, String destinationKey, String destinationName, LocalDate startDate, int nights,
                int peopleCount, BudgetLevel budgetLevel, String styles, String shareToken, String editCodeHash,
                Instant now) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.destinationKey = destinationKey;
        this.destinationName = destinationName;
        this.startDate = startDate;
        this.nights = nights;
        this.peopleCount = peopleCount;
        this.budgetLevel = budgetLevel;
        this.styles = styles;
        this.shareToken = shareToken;
        this.editCodeHash = editCodeHash;
        this.lastOpenedAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Đánh dấu chuyến đi vừa thay đổi (tăng version). */
    public void touch(Instant now) {
        this.updatedAt = now;
    }

    public void update(String name, Integer peopleCount, Instant now) {
        if (name != null && !name.isBlank()) this.name = name.strip();
        if (peopleCount != null) this.peopleCount = peopleCount;
        touch(now);
    }

    public void setPlan(JsonNode plan, Instant now) {
        this.plan = plan;
        touch(now);
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getDestinationKey() { return destinationKey; }
    public String getDestinationName() { return destinationName; }
    public LocalDate getStartDate() { return startDate; }
    public int getNights() { return nights; }
    public int getPeopleCount() { return peopleCount; }
    public BudgetLevel getBudgetLevel() { return budgetLevel; }
    public String getStyles() { return styles; }
    public String getShareToken() { return shareToken; }
    public String getEditCodeHash() { return editCodeHash; }
    public JsonNode getPlan() { return plan; }
    public long getVersion() { return version; }
    public Instant getLastOpenedAt() { return lastOpenedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
