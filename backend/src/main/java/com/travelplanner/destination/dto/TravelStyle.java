package com.travelplanner.destination.dto;

public enum TravelStyle {
    NGHI_DUONG("Nghỉ dưỡng"),
    KHAM_PHA("Khám phá"),
    AM_THUC("Ẩm thực"),
    SAN_MAY("Săn mây");

    private final String label;

    TravelStyle(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
