package com.travelplanner.destination.dto;

public enum BudgetLevel {
    TIET_KIEM("Tiết kiệm"),
    TRUNG_BINH("Trung bình"),
    CAO_CAP("Cao cấp");

    private final String label;

    BudgetLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
