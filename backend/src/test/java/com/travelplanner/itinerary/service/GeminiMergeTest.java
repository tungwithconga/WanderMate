package com.travelplanner.itinerary.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.destination.dto.FoodGroup;
import com.travelplanner.destination.dto.PlaceCard;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.service.PriceRules;
import com.travelplanner.itinerary.dto.FoodNote;
import com.travelplanner.itinerary.dto.Itinerary;
import com.travelplanner.itinerary.dto.ItineraryItem;
import com.travelplanner.itinerary.dto.Slot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.travelplanner.itinerary.service.ItineraryTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class GeminiMergeTest {

    final GeminiItineraryService gemini = new GeminiItineraryService(null, null, new ObjectMapper());

    ItineraryAi.Input input() {
        var req = req(1);   // 2 ngày
        var draft = ItineraryClusterer.draft(2, spots(), foods(), List.of(), C_LAT, C_LON);
        Itinerary rule = RuleBasedItinerary.build("Đà Lạt", req, draft, List.of(), List.of(), new PriceRules());
        return new ItineraryAi.Input("Đà Lạt", req, draft, foods(), List.of(), List.of(), rule, null);
    }

    @Test
    void inventedPlacesAreDroppedAndMissingDaysFallBack() throws Exception {
        var in = input();
        String realSpot = in.draft().get(0).spots().get(0).place().id();
        var plan = gemini.parse("""
                Đây là kết quả: {"summary":"Chuyến vui","days":[{"dayIndex":1,"title":"Ngày đầu","slots":[
                  {"slot":"MORNING","items":[{"placeId":"","activity":"Di chuyển"}]},
                  {"slot":"AFTERNOON","items":[{"placeId":"%s","activity":"Ngắm hồ","estCostVnd":0,"costBasis":"PER_GROUP"},
                                                {"placeId":"bia-dat","activity":"Quán không có thật"}]},
                  {"slot":"BUOI_LA","items":[{"placeId":"","activity":"x"}]}]}],
                 "foodNotes":[{"placeId":"fn1","mustTryDish":"Bánh căn","pricePerPersonMin":80000,"pricePerPersonMax":40000,"group":"DAC_SAN"},
                              {"placeId":"khong-co","mustTryDish":"x","group":"DAC_SAN"}],
                 "tips":["Mang áo ấm"]}""".formatted(realSpot));

        var allowed = GeminiItineraryService.allowedPlaces(in);
        Itinerary it = GeminiItineraryService.merge(plan, in, allowed);

        assertTrue(it.aiGenerated());
        assertEquals(2, it.days().size(), "ngày 2 AI bỏ sót phải được bù từ bản nháp");
        List<ItineraryItem> afternoon = it.days().get(0).slots().stream()
                .filter(s -> s.slot() == Slot.AFTERNOON).findFirst().orElseThrow().items();
        assertEquals(1, afternoon.size());
        assertEquals(realSpot, afternoon.get(0).placeId());
        assertEquals(4, it.days().get(0).slots().size(), "đủ 4 buổi");
        assertEquals("rule", it.days().get(1).slots().stream().flatMap(s -> s.items().stream()).findFirst().orElseThrow().source());

        List<FoodNote> notes = GeminiItineraryService.foodNotes(plan, allowed);
        assertEquals(1, notes.size());
        assertEquals(40_000L, notes.get(0).pricePerPersonMin(), "min/max bị đảo phải được sửa");
        assertEquals(FoodGroup.DAC_SAN, notes.get(0).group());
    }

    @Test
    void ruleItineraryHasEveryDayAndSlot() {
        Itinerary rule = input().fallback();
        assertFalse(rule.aiGenerated());
        assertEquals(2, rule.days().size());
        rule.days().forEach(d -> assertEquals(4, d.slots().size()));
    }

    @Test
    void aiItemsClosedDuringAssignedSlotMoveToOpenSlotWhileUnparseableStay() throws Exception {
        var req = req(1);
        PlaceCard morningPlace = PlaceCard.of(new PlaceDto(
                "open-morning", "Bánh căn sáng", PlaceCategory.FOOD, "catering.restaurant",
                C_LAT, C_LON, null, 1, "Mo-Su 06:00-12:00", null, null, null, List.of(), null, "test"));
        PlaceCard unknownPlace = PlaceCard.of(new PlaceDto(
                "open-unknown", "Quán hẹn trước", PlaceCategory.FOOD, "catering.restaurant",
                C_LAT, C_LON, null, 1, "by appointment", null, null, null, List.of(), null, "test"));
        var draft = ItineraryClusterer.draft(2, spots(), List.of(morningPlace, unknownPlace), List.of(), C_LAT, C_LON);
        Itinerary rule = RuleBasedItinerary.build("Đà Lạt", req, draft, List.of(), List.of(), new PriceRules());
        var in = new ItineraryAi.Input("Đà Lạt", req, draft, List.of(morningPlace, unknownPlace),
                List.of(), List.of(), rule, null);

        var plan = gemini.parse("""
                {"summary":"Chuyến vui","days":[{"dayIndex":1,"title":"Ngày 1","slots":[
                  {"slot":"EVENING","items":[
                    {"placeId":"open-morning","activity":"Ăn bánh căn"},
                    {"placeId":"open-unknown","activity":"Ghé quán hẹn trước"}
                  ]}
                ]}],"foodNotes":[],"tips":[]}""");

        var allowed = GeminiItineraryService.allowedPlaces(in);
        Itinerary it = GeminiItineraryService.merge(plan, in, allowed);

        List<ItineraryItem> morning = it.days().get(0).slots().stream()
                .filter(s -> s.slot() == Slot.MORNING).findFirst().orElseThrow().items();
        List<ItineraryItem> evening = it.days().get(0).slots().stream()
                .filter(s -> s.slot() == Slot.EVENING).findFirst().orElseThrow().items();

        assertEquals(List.of("open-morning"), morning.stream().map(ItineraryItem::placeId).toList());
        assertEquals(List.of("open-unknown"), evening.stream().map(ItineraryItem::placeId).toList());
    }
}
