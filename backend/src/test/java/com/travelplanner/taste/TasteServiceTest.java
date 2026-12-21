package com.travelplanner.taste;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.ai.AiJson;
import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.TravelStyle;
import com.travelplanner.taste.TasteDtos.Turn;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TasteServiceTest {

    private final TasteService noAi = new TasteService(new AiJson.Disabled(), new ObjectMapper());

    @Test
    void cauDauLuonCoDinh() {
        var r = noAi.chat(List.of());
        assertFalse(r.done());
        assertEquals(TasteService.FIXED.get(0).text(), r.next().text());
    }

    @Test
    void khongCoAiThiHoiLanLuotRoiTomTat() {
        List<Turn> turns = new ArrayList<>();
        String[] answers = {"Hội bạn thân", "Thong thả, nghỉ nhiều", "Ăn ngon, đặc sản, Săn mây, ngắm bình minh", "Dưới 2 triệu", "Đồ ăn cay"};
        for (String a : answers) {
            var r = noAi.chat(turns);
            assertFalse(r.done());
            turns.add(new Turn(r.next().text(), a));
        }
        var end = noAi.chat(turns);
        assertTrue(end.done());
        assertNotNull(end.profile());
        assertTrue(end.profile().styles().contains(TravelStyle.AM_THUC));
        assertTrue(end.profile().styles().contains(TravelStyle.SAN_MAY));
        assertTrue(end.profile().styles().contains(TravelStyle.NGHI_DUONG));
        assertEquals(BudgetLevel.TIET_KIEM, end.profile().budgetHint());
        assertTrue(end.profile().avoid().contains("Đồ ăn cay"));
        assertTrue(end.profile().summary().startsWith("Nhóm"));
    }

    @Test
    void aiLoiThiDungCauHoiCoSanKemCanhBao() {
        AiJson broken = new AiJson() {
            public boolean enabled() { return true; }
            public String generate(String s, String p, Map<String, Object> sc, double t) {
                throw new AiUnavailableException("429", true, null);
            }
        };
        var r = new TasteService(broken, new ObjectMapper()).chat(List.of(new Turn(TasteService.FIXED.get(0).text(), "Gia đình có trẻ nhỏ")));
        assertFalse(r.done());
        assertEquals(TasteService.FIXED.get(1).text(), r.next().text());
        assertNotNull(r.warning());
    }

    @Test
    void aiTraLoiDungSchemaThiDungCauHoiCuaAi() {
        AiJson ok = new AiJson() {
            public boolean enabled() { return true; }
            public String generate(String s, String p, Map<String, Object> sc, double t) {
                return "{\"done\":false,\"question\":{\"text\":\"Bé nhà bạn mấy tuổi?\",\"options\":[\"Dưới 3 tuổi\",\"3–6 tuổi\",\" \"],\"multi\":false}}";
            }
        };
        var r = new TasteService(ok, new ObjectMapper()).chat(List.of(new Turn(TasteService.FIXED.get(0).text(), "Gia đình có trẻ nhỏ")));
        assertTrue(r.aiUsed());
        assertEquals("Bé nhà bạn mấy tuổi?", r.next().text());
        assertEquals(2, r.next().options().size());   // lựa chọn rỗng bị loại
    }

    @Test
    void hoSoAiBoPhongCachLa() {
        var p = TasteService.toProfile(new TasteService.AiProfile("Nhóm thích ăn uống.", List.of("AM_THUC", "BAY_DU"), "XA_XI", null, null, null));
        assertEquals(1, p.styles().size());
        assertNull(p.budgetHint());
    }
}
