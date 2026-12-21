package com.travelplanner.destination.service;

import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.PriceRange;
import com.travelplanner.destination.dto.ServiceTip;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bảng giá THAM KHẢO dùng khi không có API giá (source = "rule").
 * Đây là mức phổ biến ở Việt Nam, không phải giá của một cơ sở cụ thể; chỉnh lại theo thực tế nếu cần.
 */
@Component
public class PriceRules {

    /** Giá khách sạn tiêu chuẩn mỗi phòng mỗi đêm theo mức ngân sách. */
    private static final Map<BudgetLevel, long[]> HOTEL_NIGHT = Map.of(
            BudgetLevel.TIET_KIEM, new long[]{250_000, 500_000},
            BudgetLevel.TRUNG_BINH, new long[]{600_000, 1_200_000},
            BudgetLevel.CAO_CAP, new long[]{1_500_000, 3_500_000});

    /** Hệ số theo loại chỗ ở so với khách sạn. */
    private static final Map<String, Double> TYPE_FACTOR = Map.of(
            "accommodation.hostel", 0.4,
            "accommodation.motel", 0.7,
            "accommodation.guest_house", 0.8,
            "accommodation.hotel", 1.0,
            "accommodation.apartment", 1.3);

    /** Chi tiêu ăn uống, đi lại, vé mỗi người mỗi ngày (dùng để ước tính tổng ở Lượt 2). */
    private static final Map<BudgetLevel, long[]> DAILY_PER_PERSON = Map.of(
            // ăn, đi lại, vé/vui chơi
            BudgetLevel.TIET_KIEM, new long[]{200_000, 80_000, 100_000},
            BudgetLevel.TRUNG_BINH, new long[]{400_000, 150_000, 250_000},
            BudgetLevel.CAO_CAP, new long[]{800_000, 300_000, 500_000});

    public PriceRange stayPerNight(BudgetLevel level, String subCategory) {
        long[] base = HOTEL_NIGHT.get(level);
        double f = TYPE_FACTOR.getOrDefault(subCategory, 1.0);
        String unit = "accommodation.hostel".equals(subCategory) ? "giường/đêm" : "phòng/đêm";
        return new PriceRange(round(base[0] * f), round(base[1] * f), unit, "rule");
    }

    public long[] dailyPerPerson(BudgetLevel level) {
        return DAILY_PER_PERSON.get(level).clone();
    }

    public long hotelNightMid(BudgetLevel level) {
        long[] b = HOTEL_NIGHT.get(level);
        return (b[0] + b[1]) / 2;
    }

    /** Dịch vụ thiết yếu gợi ý theo quy tắc; link tìm trên bản đồ thay vì bịa tên cơ sở. */
    public List<ServiceTip> serviceTips(String destination, int people, BookingLinks links) {
        List<ServiceTip> out = new ArrayList<>();
        out.add(new ServiceTip("Thuê xe máy", "Mang theo giấy tờ tùy thân, kiểm tra xe và chụp ảnh trước khi nhận.",
                new PriceRange(120_000, 200_000, "xe/ngày", "rule"), links.mapsSearch("thuê xe máy " + destination)));
        if (people >= 4) {
            out.add(new ServiceTip("Thuê ô tô tự lái", "Cần bằng lái B; nhóm 4–7 người đi chung thường rẻ hơn taxi.",
                    new PriceRange(800_000, 1_500_000, "xe/ngày", "rule"), links.mapsSearch("thuê ô tô tự lái " + destination)));
        }
        out.add(new ServiceTip("Tour trong ngày", "So sánh lịch trình và số người mỗi đoàn trước khi đặt.",
                new PriceRange(300_000, 800_000, "người", "rule"), links.mapsSearch("tour trong ngày " + destination)));
        out.add(new ServiceTip("Vé cáp treo, khu vui chơi", "Giá vé thay đổi theo mùa, xem trang chính thức của từng điểm.",
                null, links.mapsSearch("khu du lịch cáp treo " + destination)));
        out.add(new ServiceTip("Đưa đón sân bay", "Đặt trước 1–2 ngày, hỏi rõ giá trọn gói cho cả nhóm.",
                null, links.mapsSearch("đưa đón sân bay " + destination)));
        return out;
    }

    private static long round(double v) {
        return Math.round(v / 50_000.0) * 50_000;
    }
}
