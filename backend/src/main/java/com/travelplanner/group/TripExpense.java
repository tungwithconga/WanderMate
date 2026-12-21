package com.travelplanner.group;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Một khoản đã chi: ai trả, bao nhiêu, chia cho những ai. */
@Entity
@Table(name = "trip_expenses")
public class TripExpense {

    @Id
    private UUID id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Column(nullable = false)
    private String title;

    @Column(name = "amount_vnd", nullable = false)
    private long amountVnd;

    @Column(name = "paid_by", nullable = false)
    private String paidBy;

    /** Tên người cùng chia (hoặc tên thủ quỹ nếu là FUND_CONTRIBUTION), mỗi tên một dòng. */
    @Column(name = "split_among", nullable = false)
    private String splitAmong;

    @Enumerated(EnumType.STRING)
    @Column(name = "expense_type", nullable = false)
    private ExpenseType expenseType = ExpenseType.EXPENSE;

    @Column(name = "trip_item_id")
    private UUID tripItemId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TripExpense() {
    }

    public TripExpense(UUID tripId, String title, long amountVnd, String paidBy, List<String> split, Instant now) {
        this(tripId, title, amountVnd, paidBy, split, ExpenseType.EXPENSE, null, now);
    }

    public TripExpense(UUID tripId, String title, long amountVnd, String paidBy, List<String> split,
                       ExpenseType expenseType, UUID tripItemId, Instant now) {
        this.id = UUID.randomUUID();
        this.tripId = tripId;
        this.title = title;
        this.amountVnd = amountVnd;
        this.paidBy = paidBy;
        this.splitAmong = String.join("\n", split);
        this.expenseType = expenseType == null ? ExpenseType.EXPENSE : expenseType;
        this.tripItemId = tripItemId;
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTripId() { return tripId; }
    public String getTitle() { return title; }
    public long getAmountVnd() { return amountVnd; }
    public String getPaidBy() { return paidBy; }
    public ExpenseType getExpenseType() { return expenseType == null ? ExpenseType.EXPENSE : expenseType; }
    public UUID getTripItemId() { return tripItemId; }
    public Instant getCreatedAt() { return createdAt; }

    public List<String> getSplit() {
        return splitAmong == null || splitAmong.isBlank() ? List.of() : Arrays.stream(splitAmong.split("\n")).filter(s -> !s.isBlank()).toList();
    }
}
