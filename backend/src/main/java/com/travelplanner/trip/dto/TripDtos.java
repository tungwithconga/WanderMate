package com.travelplanner.trip.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.dto.TravelStyle;
import com.travelplanner.itinerary.dto.CostBasis;
import com.travelplanner.itinerary.dto.Slot;
import com.travelplanner.trip.entity.BookingStatus;
import com.travelplanner.trip.entity.ItemStatus;
import com.travelplanner.trip.entity.ItemType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Các DTO của tính năng chuyến đi nhóm. */
public final class TripDtos {

    private TripDtos() {
    }

    public record CreateTripRequest(
            @Size(max = 120, message = "Tên chuyến tối đa 120 ký tự") String name,
            @NotBlank(message = "Thiếu điểm đến") @Size(max = 300) String destinationKey,
            @NotBlank(message = "Thiếu tên điểm đến") @Size(max = 150) String destinationName,
            @NotNull(message = "Hãy chọn ngày đi") @FutureOrPresent(message = "Ngày đi không được ở quá khứ") LocalDate startDate,
            @Min(value = 1, message = "Tối thiểu 1 đêm") @Max(value = 14, message = "Tối đa 14 đêm") int nights,
            @Min(value = 1, message = "Cần ít nhất 1 người") @Max(value = 30, message = "Tối đa 30 người") int people,
            @NotNull(message = "Hãy chọn mức ngân sách") BudgetLevel budgetLevel,
            Set<TravelStyle> styles
    ) {}

    /** editCode chỉ trả về MỘT lần lúc tạo; server chỉ giữ bản hash. */
    public record CreateTripResponse(String shareToken, String editCode, TripView trip) {}

    /** Thông tin di chuyển liên tỉnh (lưu gọn trong trips.plan JSONB). */
    public record TransitInfo(
            @Size(max = 60) String mode,
            @Size(max = 80) String carrierOrCode,
            @Size(max = 60) String meetTime,
            @Size(max = 160) String pickupPoint,
            @Size(max = 300) String note
    ) {}

    public record UpdateTripRequest(
            @Size(max = 120) String name,
            @Min(1) @Max(30) Integer people,
            @Valid TransitInfo transit,
            Boolean clearTransit,
            @Size(max = 500, message = "Liên kết album tối đa 500 ký tự") String albumUrl,
            Long expectedVersion
    ) {}

    public record CloneTripRequest(
            @Size(max = 120) String name,
            LocalDate startDate
    ) {}

    public record IndoorAlternative(PlaceDto place, double distanceKm) {}

    public record AddItemRequest(
            @NotNull(message = "Thiếu loại mục") ItemType itemType,
            @Size(max = 300) String placeId,
            @NotBlank(message = "Thiếu tên") @Size(max = 200) String name,
            Double lat,
            Double lon,
            @Min(1) @Max(15) Integer dayIndex,
            Slot slot,
            @Min(value = 0, message = "Giá không hợp lệ") @Max(value = 2_000_000_000L) Long estCostVnd,
            CostBasis costBasis,
            @Min(1) @Max(1000) Integer quantity,
            @Size(max = 500) String note,
            JsonNode snapshot,
            @Size(max = 60) String addedBy,
            ItemStatus status,
            @Size(max = 30, message = "Số điện thoại tối đa 30 ký tự") String phone,
            BookingStatus bookingStatus,
            @Size(max = 80, message = "Mã đặt chỗ tối đa 80 ký tự") String bookingCode,
            @Size(max = 500, message = "Liên kết tối đa 500 ký tự") String ticketUrl,
            @Size(max = 30) List<@NotBlank @Size(max = 40) String> participantNames
    ) {}

    public record UpdateItemRequest(
            @Min(1) @Max(15) Integer dayIndex,
            Slot slot,
            Boolean unschedule,
            @Min(0) @Max(2_000_000_000L) Long estCostVnd,
            Boolean clearCost,
            CostBasis costBasis,
            @Min(1) @Max(1000) Integer quantity,
            @Size(max = 500) String note,
            ItemStatus status,
            @Size(max = 30, message = "Số điện thoại tối đa 30 ký tự") String phone,
            BookingStatus bookingStatus,
            Boolean clearBookingStatus,
            @Size(max = 80, message = "Mã đặt chỗ tối đa 80 ký tự") String bookingCode,
            @Size(max = 500, message = "Liên kết tối đa 500 ký tự") String ticketUrl,
            @Size(max = 30) List<@NotBlank @Size(max = 40) String> participantNames,
            Long expectedVersion
    ) {}

    public record ApplyItineraryRequest(
            @NotNull @Size(max = 200) List<@Valid AddItemRequest> items,
            boolean replaceScheduled,
            JsonNode plan,
            Long expectedVersion
    ) {}

    public record TripItemView(UUID id, ItemType itemType, String placeId, String name, Double lat, Double lon,
                               Integer dayIndex, Slot slot, Long estCostVnd, CostBasis costBasis, int quantity,
                               Long lineTotal, String note, JsonNode snapshot, String addedBy,
                               ItemStatus status, String phone, BookingStatus bookingStatus, String bookingCode,
                               String ticketUrl, List<String> participantNames, Instant createdAt) {}

    public record CostLine(String key, String label, long amount, int itemCount) {}

    /**
     * @param remainder phần chênh do làm tròn: total - perPerson × people (có thể âm)
     * @param missingPrice số mục đã chốt/đã đi nhưng chưa có giá, không tính vào tổng
     * @param optionCount số mục đang cân nhắc (chưa tính vào tổng)
     * @param skippedCount số mục đã bỏ qua (không tính vào tổng)
     */
    public record CostBreakdown(List<CostLine> lines, long total, long perPerson, long remainder,
                                int people, int missingPrice, int optionCount, int skippedCount) {}

    public record TripView(String shareToken, String name, String destinationKey, String destinationName,
                           LocalDate startDate, int nights, int people, BudgetLevel budgetLevel, Set<TravelStyle> styles,
                           long version, boolean canEdit, List<TripItemView> items, CostBreakdown cost,
                           JsonNode plan, Instant updatedAt) {}
}
