package com.travelplanner.trip.service;

import com.travelplanner.itinerary.dto.CostBasis;
import com.travelplanner.trip.dto.TripDtos.CostBreakdown;
import com.travelplanner.trip.entity.ItemStatus;
import com.travelplanner.trip.entity.ItemType;
import com.travelplanner.trip.entity.TripItem;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CostCalculatorTest {

    static TripItem item(ItemType t, Long cost, CostBasis basis, int qty) {
        return item(t, cost, basis, qty, ItemStatus.CONFIRMED);
    }

    static TripItem item(ItemType t, Long cost, CostBasis basis, int qty, ItemStatus status) {
        return new TripItem(UUID.randomUUID(), t, null, "x", null, null, null, null, cost, basis, qty, null, null, null,
                status, null, null, null, null, null, Instant.now());
    }

    @Test
    void basisMultipliesCorrectly() {
        assertEquals(3 * 100_000L, CostCalculator.lineTotal(100_000L, CostBasis.PER_PERSON, 1, 3, 2));
        assertEquals(2 * 500_000L, CostCalculator.lineTotal(500_000L, CostBasis.PER_GROUP, 2, 3, 2));
        assertEquals(2 * 2 * 700_000L, CostCalculator.lineTotal(700_000L, CostBasis.PER_NIGHT, 2, 3, 2));
        assertNull(CostCalculator.lineTotal(null, CostBasis.PER_GROUP, 1, 3, 2));
    }

    @Test
    void totalsPerTypeAndPerPersonWithRounding() {
        List<TripItem> items = List.of(
                item(ItemType.STAY, 700_000L, CostBasis.PER_NIGHT, 2),   // 2 phòng × 2 đêm = 2.800.000
                item(ItemType.FOOD, 50_000L, CostBasis.PER_PERSON, 1),   // × 3 người = 150.000
                item(ItemType.SPOT, null, CostBasis.PER_PERSON, 1),      // chưa có giá
                item(ItemType.CUSTOM, 100_001L, CostBasis.PER_GROUP, 1));
        CostBreakdown c = CostCalculator.compute(items, 3, 2);
        assertEquals(2_800_000 + 150_000 + 100_001, c.total());
        assertEquals(1, c.missingPrice());
        assertEquals(3, c.lines().size());
        assertEquals(1_017_000, c.perPerson());                  // 3.050.001 / 3 ≈ 1.016.667 -> 1.017.000
        assertEquals(c.total() - c.perPerson() * 3, c.remainder());
        assertEquals(0, c.optionCount());
        assertEquals(0, c.skippedCount());
    }

    @Test
    void onlyConfirmedAndDoneCountTowardsTotal() {
        List<TripItem> items = List.of(
                item(ItemType.STAY, 1_000_000L, CostBasis.PER_NIGHT, 1, ItemStatus.CONFIRMED), // 2.000.000
                item(ItemType.FOOD, 100_000L, CostBasis.PER_PERSON, 1, ItemStatus.DONE),       // 400.000
                item(ItemType.SPOT, 500_000L, CostBasis.PER_GROUP, 1, ItemStatus.OPTION),      // không tính
                item(ItemType.SPOT, null, CostBasis.PER_GROUP, 1, ItemStatus.OPTION),          // không đếm missingPrice
                item(ItemType.FOOD, 200_000L, CostBasis.PER_GROUP, 1, ItemStatus.SKIPPED));    // không tính
        CostBreakdown c = CostCalculator.compute(items, 4, 2);
        assertEquals(2_400_000, c.total());
        assertEquals(600_000, c.perPerson());
        assertEquals(0, c.missingPrice());
        assertEquals(2, c.optionCount());
        assertEquals(1, c.skippedCount());
    }

    @Test
    void splitGroupParticipantsOverridePeopleCountForPerPersonItems() {
        TripItem sanMay = new TripItem(UUID.randomUUID(), ItemType.SPOT, null, "Săn mây", null, null, null, null,
                150_000L, CostBasis.PER_PERSON, 1, null, null, null, ItemStatus.CONFIRMED, null, null, null, null,
                List.of("An", "Bình", "Chi", "Dũng", "Em", "Phương"), Instant.now());
        TripItem anToi = item(ItemType.FOOD, 100_000L, CostBasis.PER_PERSON, 1, ItemStatus.CONFIRMED); // cả đoàn 10 người

        assertEquals(6 * 150_000L, CostCalculator.lineTotal(sanMay, 10, 2));
        assertEquals(10 * 100_000L, CostCalculator.lineTotal(anToi, 10, 2));

        CostBreakdown c = CostCalculator.compute(List.of(sanMay, anToi), 10, 2);
        assertEquals(1_900_000L, c.total());
        assertEquals(190_000L, c.perPerson());
    }
}
