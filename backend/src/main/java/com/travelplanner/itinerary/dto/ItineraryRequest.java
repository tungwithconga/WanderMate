package com.travelplanner.itinerary.dto;

import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.SuggestRequest;
import com.travelplanner.destination.dto.TravelStyle;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.Set;

/**
 * Như SuggestRequest, thêm regenerate = true để bỏ qua lịch trình đã lưu đệm.
 * taste: tóm tắt gu du lịch người dùng đã trả lời (tùy chọn), đưa vào prompt AI.
 */
public record ItineraryRequest(
        @NotNull(message = "Hãy chọn ngày nhận phòng") LocalDate checkIn,
        @NotNull(message = "Hãy chọn ngày trả phòng") LocalDate checkOut,
        @Min(value = 1, message = "Cần ít nhất 1 người") @Max(value = 30, message = "Tối đa 30 người") int people,
        @NotNull(message = "Hãy chọn mức ngân sách") BudgetLevel budgetLevel,
        Set<TravelStyle> styles,
        boolean regenerate,
        @Size(max = 400, message = "Mô tả gu tối đa 400 ký tự") String taste
) {
    public SuggestRequest toSuggest() {
        return new SuggestRequest(checkIn, checkOut, people, budgetLevel, styles);
    }

    /** Gu đã cắt khoảng trắng, null nếu trống. */
    public String tasteOrNull() {
        return taste == null || taste.isBlank() ? null : taste.strip();
    }

    @AssertTrue(message = "Ngày trả phòng phải sau ngày nhận phòng, tối đa 14 đêm")
    public boolean isRangeValid() {
        return toSuggest().isRangeValid();
    }
}
