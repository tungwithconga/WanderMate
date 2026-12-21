package com.travelplanner.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextsAndGeoTest {

    @Test
    void destinationNamesNormalizeToSameKey() {
        assertEquals("dalat", Texts.normalizeQuery("Đà Lạt"));
        assertEquals("dalat", Texts.normalizeQuery("  da lat "));
        assertEquals("dalat", Texts.normalizeQuery("DaLat"));
        assertEquals("phuquoc", Texts.normalizeQuery("Phú Quốc!"));
        assertEquals("", Texts.normalizeQuery("   "));
    }

    @Test
    void foldKeepsSpaces() {
        assertEquals("banh can nha chung", Texts.fold("Bánh căn Nhà Chung"));
    }

    @Test
    void haversineHanoiToHoChiMinhCity() {
        double km = Geo.distanceKm(21.0285, 105.8542, 10.8231, 106.6297);
        assertTrue(Math.abs(km - 1138) < 15, "khoảng cách " + km);
        assertEquals(0.0, Geo.distanceKm(11.94, 108.45, 11.94, 108.45), 1e-9);
    }
}
