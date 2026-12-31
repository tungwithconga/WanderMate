package com.travelplanner.itinerary.service;

import com.travelplanner.itinerary.dto.Slot;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpeningHoursTest {

    // 2027-03-01 là Thứ Hai, 2027-03-06 là Thứ Bảy
    private static final LocalDate MONDAY = LocalDate.of(2027, 3, 1);
    private static final LocalDate SATURDAY = LocalDate.of(2027, 3, 6);

    @Test
    void movesMorningOnlyPlaceOutOfEveningToMorning() {
        assertEquals(Slot.MORNING, OpeningHours.adjustSlot(Slot.EVENING, "Mo-Su 06:00-12:00", MONDAY));
        assertEquals(Slot.MORNING, OpeningHours.adjustSlot(Slot.NOON, "Mo-Su 06:00-10:00", MONDAY));
    }

    @Test
    void movesDaytimePlaceOutOfEveningToClosestSlotWithSubstantialOverlap() {
        assertEquals(Slot.AFTERNOON, OpeningHours.adjustSlot(Slot.EVENING, "Mo-Su 06:00-17:00", MONDAY));
    }

    @Test
    void movesEveningOnlyPlaceOutOfMorningToEvening() {
        assertEquals(Slot.EVENING, OpeningHours.adjustSlot(Slot.MORNING, "18:00-23:00", MONDAY));
    }

    @Test
    void movesPlaceClosedForMostOfSlot() {
        // Dinh III Bảo Đại nghỉ 11:00-13:00: buổi trưa chỉ mở 1 tiếng cuối
        assertEquals(Slot.MORNING, OpeningHours.adjustSlot(Slot.NOON, "Mo-Su 07:00-11:00, 13:00-17:00", MONDAY));
        assertEquals(Slot.EVENING, OpeningHours.adjustSlot(Slot.AFTERNOON, "17:00-23:00", MONDAY));
    }

    @Test
    void keepsSlotWhenNoSlotIsMostlyOpen() {
        assertEquals(Slot.NOON, OpeningHours.adjustSlot(Slot.NOON, "12:00-13:00", MONDAY));
        assertEquals(Slot.NOON, OpeningHours.adjustSlot(Slot.MORNING, "12:00-13:00", MONDAY));
    }

    @Test
    void handlesOvernightHours() {
        assertEquals(Slot.EVENING, OpeningHours.adjustSlot(Slot.MORNING, "18:00-02:00", MONDAY));
        assertEquals(Slot.EVENING, OpeningHours.adjustSlot(Slot.EVENING, "18:00-02:00", MONDAY));
    }

    @Test
    void handlesSplitHours() {
        String split = "Mo-Su 07:00-11:00, 17:30-22:00";
        Slot moved = OpeningHours.adjustSlot(Slot.NOON, split, MONDAY);
        assertTrue(moved == Slot.MORNING || moved == Slot.EVENING, "Expected MORNING or EVENING, got " + moved);
        assertEquals(Slot.MORNING, OpeningHours.adjustSlot(Slot.MORNING, split, MONDAY));
        assertEquals(Slot.EVENING, OpeningHours.adjustSlot(Slot.EVENING, split, MONDAY));
    }

    @Test
    void handlesWeekdaySpecificRules() {
        String rules = "Mo-Fr 08:00-12:00; Sa-Su 14:00-21:00";
        assertEquals(Slot.MORNING, OpeningHours.adjustSlot(Slot.EVENING, rules, MONDAY));
        Slot sat = OpeningHours.adjustSlot(Slot.MORNING, rules, SATURDAY);
        assertTrue(sat == Slot.AFTERNOON || sat == Slot.EVENING, "Expected AFTERNOON or EVENING on Saturday, got " + sat);
    }

    @Test
    void keepsOriginalSlotFor24x7() {
        for (Slot s : Slot.values()) {
            assertEquals(s, OpeningHours.adjustSlot(s, "24/7", MONDAY));
        }
    }

    @Test
    void keepsOriginalSlotWhenUnparseable() {
        assertEquals(Slot.EVENING, OpeningHours.adjustSlot(Slot.EVENING, null, MONDAY));
        assertEquals(Slot.EVENING, OpeningHours.adjustSlot(Slot.EVENING, "", MONDAY));
        assertEquals(Slot.EVENING, OpeningHours.adjustSlot(Slot.EVENING, "by appointment", MONDAY));
        assertEquals(Slot.EVENING, OpeningHours.adjustSlot(Slot.EVENING, "sunrise-sunset", MONDAY));
        assertEquals(Slot.EVENING, OpeningHours.adjustSlot(Slot.EVENING, "không rõ", MONDAY));
    }

    @Test
    void keepsOriginalSlotWhenClosedAllDay() {
        assertEquals(Slot.AFTERNOON, OpeningHours.adjustSlot(Slot.AFTERNOON, "Tu-Su 08:00-17:00; Mo off", MONDAY));
    }
}
