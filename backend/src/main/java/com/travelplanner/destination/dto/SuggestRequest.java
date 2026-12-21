package com.travelplanner.destination.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;

/** Tiêu chí lọc gợi ý cho một điểm đến. */
public record SuggestRequest(
        @NotNull(message = "Hãy chọn ngày nhận phòng") LocalDate checkIn,
        @NotNull(message = "Hãy chọn ngày trả phòng") LocalDate checkOut,
        @Min(value = 1, message = "Cần ít nhất 1 người") @Max(value = 30, message = "Tối đa 30 người") int people,
        @NotNull(message = "Hãy chọn mức ngân sách") BudgetLevel budgetLevel,
        Set<TravelStyle> styles
) {
    public SuggestRequest {
        styles = (styles == null || styles.isEmpty()) ? Set.of() : Set.copyOf(EnumSet.copyOf(styles));
    }

    @JsonIgnore
    public int nights() {
        return (checkIn == null || checkOut == null) ? 0 : (int) ChronoUnit.DAYS.between(checkIn, checkOut);
    }

    @JsonIgnore
    public int days() {
        return nights() + 1;
    }

    @JsonIgnore
    @AssertTrue(message = "Ngày trả phòng phải sau ngày nhận phòng, tối đa 14 đêm")
    public boolean isRangeValid() {
        int n = nights();
        return checkIn == null || checkOut == null || (n >= 1 && n <= 14);
    }

    public boolean has(TravelStyle s) {
        return styles.contains(s);
    }
}
