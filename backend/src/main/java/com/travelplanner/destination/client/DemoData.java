package com.travelplanner.destination.client;

import com.travelplanner.common.Geo;
import com.travelplanner.destination.dto.GeoResult;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;

import java.util.ArrayList;
import java.util.List;

/**
 * Dữ liệu mẫu Đà Lạt cho chế độ demo (chưa có GEOAPIFY_API_KEY).
 * Tọa độ gần đúng; frontend hiện nhãn "dữ liệu demo" để không nhầm với dữ liệu thật.
 */
final class DemoData {

    static final GeoResult DA_LAT = new GeoResult("demo-dalat", "Đà Lạt", 11.9404, 108.4583, "vn");

    private DemoData() {
    }

    private record Row(String id, String name, PlaceCategory cat, String sub, double lat, double lon,
                       String address, String hours, String cuisine, List<String> facilities, String wikidata) {}

    private static final List<Row> ROWS = List.of(
            new Row("d-s1", "Khách sạn gần chợ Đà Lạt", PlaceCategory.STAY, "accommodation.hotel", 11.9436, 108.4371, "Phường 1, Đà Lạt", null, null, List.of("wifi"), null),
            new Row("d-s2", "Homestay đường Phan Đình Phùng", PlaceCategory.STAY, "accommodation.guest_house", 11.9468, 108.4339, "Phan Đình Phùng, Phường 2", null, null, List.of("wifi"), null),
            new Row("d-s3", "Hostel khu Hồ Xuân Hương", PlaceCategory.STAY, "accommodation.hostel", 11.9412, 108.4410, "Phường 1, Đà Lạt", null, null, List.of("wifi"), null),
            new Row("d-s4", "Căn hộ khu Trại Mát", PlaceCategory.STAY, "accommodation.apartment", 11.9430, 108.4950, "Trại Mát, Phường 11", null, null, List.of(), null),
            new Row("d-s5", "Khách sạn ven Hồ Tuyền Lâm", PlaceCategory.STAY, "accommodation.hotel", 11.8990, 108.4290, "Hồ Tuyền Lâm, Phường 3", null, null, List.of("wifi", "parking"), null),
            new Row("d-f1", "Bánh căn Nhà Chung", PlaceCategory.FOOD, "catering.restaurant", 11.9447, 108.4351, "Đường Nhà Chung, Phường 3", "Mo-Su 06:00-12:00", "vietnamese", List.of(), null),
            new Row("d-f2", "Bánh mì xíu mại Hoàng Diệu", PlaceCategory.FOOD, "catering.restaurant", 11.9356, 108.4291, "Đường Hoàng Diệu, Phường 5", "Mo-Su 06:00-10:00", "vietnamese", List.of(), null),
            new Row("d-f3", "Lẩu gà lá é Tao Ngộ", PlaceCategory.FOOD, "catering.restaurant", 11.9295, 108.4422, "Đường 3 Tháng 4, Phường 3", null, "vietnamese", List.of(), null),
            new Row("d-f4", "Nem nướng Bà Hùng", PlaceCategory.FOOD, "catering.restaurant", 11.9453, 108.4362, "Tăng Bạt Hổ, Phường 1", null, "vietnamese", List.of(), null),
            new Row("d-f5", "Quán cơm gia đình khu chợ", PlaceCategory.FOOD, "catering.restaurant", 11.9431, 108.4380, "Phường 1, Đà Lạt", null, null, List.of(), null),
            new Row("d-c1", "Cafe view đồi thông", PlaceCategory.CAFE, "catering.cafe", 11.9520, 108.4520, "Phường 8, Đà Lạt", "Mo-Su 07:00-21:00", null, List.of("wifi", "outdoor_seating"), null),
            new Row("d-c2", "Cafe bên Hồ Xuân Hương", PlaceCategory.CAFE, "catering.cafe", 11.9405, 108.4425, "Phường 1, Đà Lạt", null, null, List.of("wifi"), null),
            new Row("d-p1", "Hồ Xuân Hương", PlaceCategory.SPOT, "tourism.sights", 11.9420, 108.4420, "Trung tâm Đà Lạt", null, null, List.of(), "Q1144035"),
            new Row("d-p2", "Ga Đà Lạt", PlaceCategory.SPOT, "tourism.sights", 11.9418, 108.4554, "Quang Trung, Phường 9", "Mo-Su 06:00-17:00", null, List.of(), "Q1190436"),
            new Row("d-p3", "Thác Datanla", PlaceCategory.SPOT, "tourism.attraction", 11.9010, 108.4490, "Đèo Prenn, Phường 3", "Mo-Su 07:00-17:00", null, List.of(), null),
            new Row("d-p4", "Thiền viện Trúc Lâm", PlaceCategory.SPOT, "tourism.sights", 11.9010, 108.4350, "Hồ Tuyền Lâm, Phường 3", "Mo-Su 05:00-17:00", null, List.of(), null),
            new Row("d-p5", "Đồi chè Cầu Đất", PlaceCategory.SPOT, "tourism.attraction", 11.8460, 108.5560, "Xuân Trường, Đà Lạt", null, null, List.of(), null),
            new Row("d-p6", "Quảng trường Lâm Viên", PlaceCategory.SPOT, "tourism.sights", 11.9389, 108.4440, "Trần Quốc Toản, Phường 1", null, null, List.of(), null),
            new Row("d-v1", "Tiệm cho thuê xe máy", PlaceCategory.SERVICE, "rental.bicycle", 11.9440, 108.4365, "Khu chợ Đà Lạt", null, null, List.of(), null));

    static List<PlaceDto> of(PlaceCategory c) {
        List<PlaceDto> out = new ArrayList<>();
        for (Row r : ROWS) {
            if (r.cat() != c) continue;
            out.add(new PlaceDto(r.id(), r.name(), r.cat(), r.sub(), r.lat(), r.lon(), r.address(),
                    Geo.round1(Geo.distanceKm(DA_LAT.lat(), DA_LAT.lon(), r.lat(), r.lon())),
                    r.hours(), null, null, r.cuisine(), r.facilities(), r.wikidata(), "demo"));
        }
        return out;
    }
}
