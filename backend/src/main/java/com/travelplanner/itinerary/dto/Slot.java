package com.travelplanner.itinerary.dto;

public enum Slot {
    MORNING("Sáng"),
    NOON("Trưa"),
    AFTERNOON("Chiều"),
    EVENING("Tối");

    private final String label;

    Slot(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
