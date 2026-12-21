package com.travelplanner.destination.service;

import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Link tìm phòng đã điền sẵn ngày, số người, số phòng (không có API giá phòng miễn phí). */
@Component
public class BookingLinks {

    public String booking(String keyword, LocalDate checkIn, LocalDate checkOut, int adults, int rooms) {
        return UriComponentsBuilder.fromHttpUrl("https://www.booking.com/searchresults.vi.html")
                .queryParam("ss", keyword)
                .queryParam("checkin", checkIn)
                .queryParam("checkout", checkOut)
                .queryParam("group_adults", adults)
                .queryParam("group_children", 0)
                .queryParam("no_rooms", rooms)
                .encode().toUriString();
    }

    public String agoda(String destination, LocalDate checkIn, LocalDate checkOut, int adults, int rooms) {
        return UriComponentsBuilder.fromHttpUrl("https://www.agoda.com/vi-vn/search")
                .queryParam("textToSearch", destination)
                .queryParam("checkIn", checkIn)
                .queryParam("los", ChronoUnit.DAYS.between(checkIn, checkOut))
                .queryParam("adults", adults)
                .queryParam("rooms", rooms)
                .encode().toUriString();
    }

    public String googleHotels(String destination) {
        return UriComponentsBuilder.fromHttpUrl("https://www.google.com/travel/search")
                .queryParam("q", "khách sạn " + destination)
                .queryParam("hl", "vi")
                .encode().toUriString();
    }

    public String mapsSearch(String query) {
        return UriComponentsBuilder.fromHttpUrl("https://www.google.com/maps/search/")
                .queryParam("api", 1)
                .queryParam("query", query)
                .encode().toUriString();
    }

    public static int rooms(int people) {
        return Math.max(1, (int) Math.ceil(people / 2.0));
    }
}
