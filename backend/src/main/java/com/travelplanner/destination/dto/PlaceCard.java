package com.travelplanner.destination.dto;

/**
 * Một thẻ hiển thị: địa điểm gốc + phần làm giàu thêm.
 * Mỗi phần làm giàu ghi rõ nguồn; trường do AI viết đi kèm aiGenerated=true.
 *
 * @param priceRange     chỗ ở: giá/đêm theo quy tắc; quán ăn: giá/người do AI ước tính
 * @param mustTryDish    món nên thử (AI gợi ý)
 * @param tip            lưu ý di chuyển, trang phục (AI gợi ý)
 */
public record PlaceCard(
        PlaceDto place,
        PriceRange priceRange,
        String bookingUrl,
        FoodGroup foodGroup,
        String mustTryDish,
        String tip,
        boolean aiGenerated
) {
    public static PlaceCard of(PlaceDto p) {
        return new PlaceCard(p, null, null, null, null, null, false);
    }

    public PlaceCard withPrice(PriceRange r) {
        return new PlaceCard(place, r, bookingUrl, foodGroup, mustTryDish, tip, aiGenerated);
    }

    public PlaceCard withBookingUrl(String url) {
        return new PlaceCard(place, priceRange, url, foodGroup, mustTryDish, tip, aiGenerated);
    }

    public PlaceCard withFoodGroup(FoodGroup g) {
        return new PlaceCard(place, priceRange, bookingUrl, g, mustTryDish, tip, aiGenerated);
    }

    public PlaceCard withAi(String dish, PriceRange perPerson, FoodGroup group, String newTip) {
        return new PlaceCard(place, perPerson != null ? perPerson : priceRange, bookingUrl,
                group != null ? group : foodGroup, dish, newTip, true);
    }
}
