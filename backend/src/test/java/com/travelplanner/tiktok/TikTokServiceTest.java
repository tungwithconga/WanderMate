package com.travelplanner.tiktok;

import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TikTokServiceTest {

    private static PlaceDto place(String id, String name) {
        return new PlaceDto(id, name, PlaceCategory.FOOD, "catering.restaurant", 11.94, 108.44, null, 1.0,
                null, null, null, null, List.of(), null, "demo");
    }

    @Test
    void chiNhanLinkTikTokHttps() {
        assertEquals("https://www.tiktok.com/@a/video/1", TikTokService.checkUrl(" https://www.tiktok.com/@a/video/1 "));
        TikTokService.checkUrl("https://vt.tiktok.com/ZS123/");
        assertThrows(IllegalArgumentException.class, () -> TikTokService.checkUrl("http://www.tiktok.com/@a/video/1"));
        assertThrows(IllegalArgumentException.class, () -> TikTokService.checkUrl("https://evil.com/tiktok.com"));
        assertThrows(IllegalArgumentException.class, () -> TikTokService.checkUrl("https://tiktok.com.evil.com/x"));
        assertThrows(IllegalArgumentException.class, () -> TikTokService.checkUrl("không phải link"));
    }

    @Test
    void khopTenKhongDauVaTenNgan() {
        var list = List.of(place("1", "Bánh căn Nhà Chung"), place("2", "Lẩu gà lá é Tao Ngộ"));
        assertEquals("1", TikTokService.match("banh can nha chung", list).id());
        assertEquals("2", TikTokService.match("Lẩu gà lá é", list).id());
        assertNull(TikTokService.match("Cafe Túi Mơ To", list));
        assertNull(TikTokService.match("ăn", list));
    }
}
