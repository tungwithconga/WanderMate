package com.travelplanner.itinerary.service;

import com.travelplanner.destination.dto.SuggestRequest;
import com.travelplanner.destination.service.BookingLinks;
import com.travelplanner.destination.service.PriceRules;
import com.travelplanner.itinerary.dto.CostSummary;
import org.springframework.stereotype.Component;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/** Ước tính tổng chi phí chuyến đi theo mức ngân sách (bảng giá tham khảo, không phải báo giá). */
@Component
public class CostEstimator {

    private final PriceRules prices;

    public CostEstimator(PriceRules prices) {
        this.prices = prices;
    }

    public CostSummary estimate(SuggestRequest r) {
        int rooms = BookingLinks.rooms(r.people());
        long[] daily = prices.dailyPerPerson(r.budgetLevel());
        long stay = prices.hotelNightMid(r.budgetLevel()) * rooms * r.nights();
        long food = daily[0] * r.people() * r.days();
        long move = daily[1] * r.people() * r.days();
        long fun = daily[2] * r.people() * r.days();
        long total = stay + food + move + fun;
        return new CostSummary(List.of(
                new CostSummary.Line("stay", "Chỗ ở", stay, rooms + " phòng × " + r.nights() + " đêm"),
                new CostSummary.Line("food", "Ăn uống", food, vnd(daily[0]) + "/người/ngày"),
                new CostSummary.Line("transport", "Đi lại tại chỗ", move, vnd(daily[1]) + "/người/ngày"),
                new CostSummary.Line("activity", "Vé, tour, vui chơi", fun, vnd(daily[2]) + "/người/ngày")),
                total, roundThousand((double) total / r.people()), r.people(), r.nights(), "rule");
    }

    static long roundThousand(double v) {
        return Math.round(v / 1000.0) * 1000;
    }

    static String vnd(long v) {
        return NumberFormat.getInstance(Locale.forLanguageTag("vi-VN")).format(v) + " ₫";
    }
}
