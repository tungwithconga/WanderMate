package com.travelplanner.itinerary.service;

import com.travelplanner.common.Geo;
import com.travelplanner.destination.dto.PlaceCard;
import com.travelplanner.destination.dto.PlaceDto;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Gom điểm check-in gần nhau vào cùng một ngày (k-means đơn giản trên tọa độ, k = số ngày),
 * sắp thứ tự trong ngày theo láng giềng gần nhất, rồi gán quán ăn gần cụm nhất.
 * Kết quả là bản nháp dùng được ngay; AI chỉ tinh chỉnh trên bản nháp này.
 */
public final class ItineraryClusterer {

    /** Số điểm tham quan tối đa mỗi ngày: ngày đầu (đến nơi buổi chiều), ngày giữa, ngày cuối (trả phòng). */
    static final int FIRST_DAY = 2, MIDDLE_DAY = 3, LAST_DAY = 1;

    private ItineraryClusterer() {
    }

    public record DraftDay(int dayIndex, double centerLat, double centerLon, List<PlaceCard> spots,
                           PlaceCard breakfast, PlaceCard lunch, PlaceCard cafe, PlaceCard dinner) {}

    public static List<DraftDay> draft(int days, List<PlaceCard> spots, List<PlaceCard> foods, List<PlaceCard> cafes,
                                       double centerLat, double centerLon) {
        int capacity = capacity(days);
        List<PlaceCard> chosen = spots.stream().limit(capacity).toList();
        List<List<PlaceCard>> clusters = kMeans(chosen, days, centerLat, centerLon);

        // Cụm đông nhất cho ngày giữa, cụm ít nhất cho ngày cuối; ngày đầu lấy cụm gần trung tâm.
        clusters.sort(Comparator.comparingInt((List<PlaceCard> c) -> -c.size()));
        List<List<PlaceCard>> ordered = new ArrayList<>();
        for (int d = 0; d < days; d++) ordered.add(new ArrayList<>());
        assignByCapacity(clusters, ordered, days);

        Set<String> usedFood = new HashSet<>();
        List<DraftDay> out = new ArrayList<>();
        for (int d = 0; d < days; d++) {
            List<PlaceCard> daySpots = nearestNeighbourOrder(ordered.get(d), centerLat, centerLon);
            double[] c = centroid(daySpots, centerLat, centerLon);
            boolean first = d == 0, last = d == days - 1 && days > 1;
            // Ưu tiên bữa trưa, bữa tối rồi mới tới bữa sáng và cafe, phòng khi ít quán
            PlaceCard lunch = nearest(foods, c, usedFood);
            PlaceCard dinner = last ? null : nearest(foods, c, usedFood);
            PlaceCard breakfast = first ? null : nearest(foods, c, usedFood);
            PlaceCard cafe = last ? null : nearest(cafes, c, usedFood);
            out.add(new DraftDay(d + 1, c[0], c[1], daySpots, breakfast, lunch, cafe, dinner));
        }
        return out;
    }

    static int capacity(int days) {
        if (days == 1) return MIDDLE_DAY;
        return FIRST_DAY + LAST_DAY + Math.max(0, days - 2) * MIDDLE_DAY;
    }

    static int capacityOfDay(int d, int days) {
        if (days == 1) return MIDDLE_DAY;
        if (d == 0) return FIRST_DAY;
        if (d == days - 1) return LAST_DAY;
        return MIDDLE_DAY;
    }

    /** Đổ từng cụm vào ngày còn chỗ; cụm lớn hơn sức chứa thì phần dư sang ngày gần nhất còn chỗ. */
    private static void assignByCapacity(List<List<PlaceCard>> clusters, List<List<PlaceCard>> days, int n) {
        int[] order = middleFirst(n);
        int slot = 0;
        for (List<PlaceCard> cluster : clusters) {
            for (PlaceCard p : cluster) {
                int tries = 0;
                while (tries < n && days.get(order[slot % n]).size() >= capacityOfDay(order[slot % n], n)) {
                    slot++;
                    tries++;
                }
                if (tries == n) return;
                days.get(order[slot % n]).add(p);
            }
            slot++;
        }
    }

    /** Thứ tự ưu tiên ngày: các ngày giữa trước, rồi ngày đầu, ngày cuối. */
    private static int[] middleFirst(int n) {
        int[] o = new int[n];
        int i = 0;
        for (int d = 1; d < n - 1; d++) o[i++] = d;
        o[i++] = 0;
        if (n > 1) o[i] = n - 1;
        return o;
    }

    static List<List<PlaceCard>> kMeans(List<PlaceCard> pts, int k, double cLat, double cLon) {
        List<List<PlaceCard>> groups = new ArrayList<>();
        if (pts.isEmpty()) return groups;
        k = Math.min(k, pts.size());
        // Khởi tạo xa nhất (farthest-point) để kết quả ổn định, không ngẫu nhiên
        List<double[]> centers = new ArrayList<>();
        centers.add(new double[]{pts.get(0).place().lat(), pts.get(0).place().lon()});
        while (centers.size() < k) {
            PlaceCard far = pts.stream().max(Comparator.comparingDouble(p -> minDist(p.place(), centers))).orElseThrow();
            centers.add(new double[]{far.place().lat(), far.place().lon()});
        }
        int[] assign = new int[pts.size()];
        for (int iter = 0; iter < 15; iter++) {
            for (int i = 0; i < pts.size(); i++) assign[i] = closest(pts.get(i).place(), centers);
            for (int c = 0; c < k; c++) {
                double sLat = 0, sLon = 0;
                int n = 0;
                for (int i = 0; i < pts.size(); i++) {
                    if (assign[i] == c) {
                        sLat += pts.get(i).place().lat();
                        sLon += pts.get(i).place().lon();
                        n++;
                    }
                }
                if (n > 0) centers.set(c, new double[]{sLat / n, sLon / n});
            }
        }
        for (int c = 0; c < k; c++) groups.add(new ArrayList<>());
        for (int i = 0; i < pts.size(); i++) groups.get(assign[i]).add(pts.get(i));
        groups.removeIf(List::isEmpty);
        return groups;
    }

    static List<PlaceCard> nearestNeighbourOrder(List<PlaceCard> pts, double startLat, double startLon) {
        List<PlaceCard> left = new ArrayList<>(pts);
        List<PlaceCard> out = new ArrayList<>();
        double lat = startLat, lon = startLon;
        while (!left.isEmpty()) {
            final double fLat = lat, fLon = lon;
            PlaceCard next = left.stream()
                    .min(Comparator.comparingDouble(p -> Geo.distanceKm(fLat, fLon, p.place().lat(), p.place().lon())))
                    .orElseThrow();
            out.add(next);
            left.remove(next);
            lat = next.place().lat();
            lon = next.place().lon();
        }
        return out;
    }

    /** Quán gần cụm nhất chưa dùng; hết quán mới thì cho lặp lại quán gần nhất (nơi ít dữ liệu). */
    private static PlaceCard nearest(List<PlaceCard> list, double[] c, Set<String> used) {
        Comparator<PlaceCard> byDistance = Comparator.comparingDouble(p -> Geo.distanceKm(c[0], c[1], p.place().lat(), p.place().lon()));
        PlaceCard best = list.stream().filter(p -> !used.contains(p.place().id())).min(byDistance)
                .orElseGet(() -> list.stream().min(byDistance).orElse(null));
        if (best != null) used.add(best.place().id());
        return best;
    }

    private static double[] centroid(List<PlaceCard> pts, double dLat, double dLon) {
        if (pts.isEmpty()) return new double[]{dLat, dLon};
        return new double[]{
                pts.stream().mapToDouble(p -> p.place().lat()).average().orElse(dLat),
                pts.stream().mapToDouble(p -> p.place().lon()).average().orElse(dLon)};
    }

    private static int closest(PlaceDto p, List<double[]> centers) {
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int c = 0; c < centers.size(); c++) {
            double d = Geo.distanceKm(p.lat(), p.lon(), centers.get(c)[0], centers.get(c)[1]);
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        return best;
    }

    private static double minDist(PlaceDto p, List<double[]> centers) {
        return centers.stream().mapToDouble(c -> Geo.distanceKm(p.lat(), p.lon(), c[0], c[1])).min().orElse(0);
    }
}
