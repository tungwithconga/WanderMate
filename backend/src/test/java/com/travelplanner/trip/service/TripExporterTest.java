package com.travelplanner.trip.service;

import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.group.ExpenseType;
import com.travelplanner.group.GroupDtos.ExpenseView;
import com.travelplanner.itinerary.dto.CostBasis;
import com.travelplanner.itinerary.dto.Slot;
import com.travelplanner.trip.dto.TripDtos;
import com.travelplanner.trip.entity.ItemStatus;
import com.travelplanner.trip.entity.ItemType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TripExporterTest {

    static TripDtos.TripView trip() {
        var item = new TripDtos.TripItemView(UUID.randomUUID(), ItemType.FOOD, "p", "=HYPERLINK(\"x\")", 11.9, 108.4,
                2, Slot.NOON, 50_000L, CostBasis.PER_PERSON, 1, 150_000L, "Ghi chú, có dấu phẩy", null, "An",
                ItemStatus.CONFIRMED, null, null, null, null, List.of(), Instant.now());
        var unscheduled = new TripDtos.TripItemView(UUID.randomUUID(), ItemType.CUSTOM, null, "Quà", null, null,
                null, null, null, CostBasis.PER_GROUP, 1, null, null, null, null,
                ItemStatus.CONFIRMED, null, null, null, null, List.of(), Instant.now());
        return new TripDtos.TripView("t".repeat(32), "Chuyến Đà Lạt với một cái tên rất dài để thử việc gấp dòng trong file lịch ics",
                "k", "Đà Lạt", LocalDate.of(2027, 1, 10), 2, 3, BudgetLevel.TRUNG_BINH, Set.of(), 1, false,
                List.of(item, unscheduled), new TripDtos.CostBreakdown(List.of(), 150_000, 50_000, 0, 3, 1, 0, 0), null, Instant.now());
    }

    @Test
    void icsHasOneEventPerScheduledItemAndFoldsLongLines() {
        String ics = TripExporter.ics(trip(), "20270101T000000Z");
        assertTrue(ics.contains("DTSTART:20270111T113000"), "ngày 2, buổi trưa");
        assertTrue(ics.split("BEGIN:VEVENT").length == 2, "chỉ mục đã xếp lịch mới thành sự kiện");
        for (String line : ics.split("\r\n")) {
            assertTrue(line.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 75, "dòng quá dài: " + line);
        }
    }

    @Test
    void csvHasBomAndBlocksFormulas() {
        String csv = TripExporter.csv(trip());
        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains(",CONFIRMED,"));
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"x\"\")\""));
        assertFalse(csv.contains(",=HYPERLINK"));
        assertTrue(csv.contains("\"Ghi chú, có dấu phẩy\""));
    }

    @Test
    void csvIncludesActualExpensesAndPreventsFormulaInjection() {
        var expenses = List.of(
                new ExpenseView(UUID.randomUUID(), "+SUM(A1:A2)", 200_000L, "An", List.of("An", "Bình"),
                        ExpenseType.EXPENSE, null, Instant.now()),
                new ExpenseView(UUID.randomUUID(), "Đóng quỹ đợt 1", 500_000L, "Bình", List.of("An"),
                        ExpenseType.FUND_CONTRIBUTION, null, Instant.now()));
        String csv = TripExporter.csv(trip(), expenses);
        assertTrue(csv.contains("Dự toán,"));
        assertTrue(csv.contains("Thực chi,,,"));
        assertTrue(csv.contains("\"'+" + "SUM(A1:A2)\""));
        assertTrue(csv.contains("Tổng thực chi (không tính đóng quỹ),,,,200000"));
        assertTrue(csv.contains("Chênh lệch (Thực chi - Dự toán),,,,50000"));
    }

    @Test
    void settlementNotCountedInActualSpentInCsv() {
        var expenses = List.of(
                new ExpenseView(UUID.randomUUID(), "Ăn tối", 200_000L, "An", List.of("An", "Bình"),
                        ExpenseType.EXPENSE, null, Instant.now()),
                new ExpenseView(UUID.randomUUID(), "Đóng quỹ đợt 1", 500_000L, "Bình", List.of("An"),
                        ExpenseType.FUND_CONTRIBUTION, null, Instant.now()),
                new ExpenseView(UUID.randomUUID(), "Bình chuyển trả An", 100_000L, "Bình", List.of("An"),
                        ExpenseType.SETTLEMENT, null, Instant.now()));
        String csv = TripExporter.csv(trip(), expenses);
        assertTrue(csv.contains("Chuyển tiền thanh toán"));
        assertTrue(csv.contains("Người nhận: An"));
        assertTrue(csv.contains("Tổng thực chi (không tính đóng quỹ),,,,200000"));
        assertTrue(csv.contains("Chênh lệch (Thực chi - Dự toán),,,,50000"));
    }
}
