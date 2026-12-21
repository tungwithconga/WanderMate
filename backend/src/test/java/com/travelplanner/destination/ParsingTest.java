package com.travelplanner.destination;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.destination.client.GeoapifyPlacesClientAccess;
import com.travelplanner.destination.client.OpenMeteoClientAccess;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.dto.WeatherDay;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParsingTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void geoapifyFeatureBecomesPlace() throws Exception {
        JsonNode props = mapper.readTree("""
                {"name":"Bánh căn Nhà Chung","place_id":"abc","lat":11.9447,"lon":108.4351,
                 "categories":["catering","catering.restaurant"],
                 "address_line2":"Nhà Chung, Phường 3, Đà Lạt",
                 "opening_hours":"Mo-Su 06:00-12:00",
                 "catering":{"cuisine":"vietnamese"},
                 "facilities":{"outdoor_seating":true},
                 "datasource":{"raw":{"wikidata":"Q1"}}}""");
        PlaceDto p = GeoapifyPlacesClientAccess.toPlace(props, PlaceCategory.FOOD, 11.9404, 108.4583);
        assertEquals("abc", p.id());
        assertEquals("catering.restaurant", p.subCategory());
        assertEquals("vietnamese", p.cuisine());
        assertTrue(p.facilities().contains("outdoor_seating"));
        assertEquals("Q1", p.wikidata());
        assertTrue(p.distanceToCenterKm() > 2 && p.distanceToCenterKm() < 3);
    }

    @Test
    void placeWithoutNameIsDropped() throws Exception {
        assertNull(GeoapifyPlacesClientAccess.toPlace(mapper.readTree("{\"place_id\":\"x\",\"lat\":1,\"lon\":1}"),
                PlaceCategory.SPOT, 0, 0));
    }

    @Test
    void openMeteoDailyParsed() throws Exception {
        JsonNode res = mapper.readTree("""
                {"daily":{"time":["2026-12-20","2026-12-21"],"weather_code":[3,61],
                 "temperature_2m_max":[24.1,22.0],"temperature_2m_min":[15.2,16.0],
                 "precipitation_probability_max":[10,80],
                 "sunrise":["2026-12-20T05:59","2026-12-21T06:00"],"sunset":["2026-12-20T17:24","2026-12-21T17:25"]}}""");
        List<WeatherDay> days = OpenMeteoClientAccess.parse(res);
        assertEquals(2, days.size());
        assertEquals(LocalDate.of(2026, 12, 20), days.get(0).date());
        assertEquals("Nhiều mây", days.get(0).description());
        assertTrue(days.get(1).rainy());
        assertEquals(5, days.get(0).sunrise().getHour());
    }
}
