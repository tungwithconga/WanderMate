package com.travelplanner.destination.dto;

public enum FoodGroup {
    DAC_SAN("Đặc sản phải thử"),
    DIA_PHUONG("Quán ăn địa phương"),
    CAFE_VIEW("Quán cafe");

    private final String label;

    FoodGroup(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
