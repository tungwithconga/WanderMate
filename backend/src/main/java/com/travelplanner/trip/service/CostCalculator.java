package com.travelplanner.trip.service;

import com.travelplanner.itinerary.dto.CostBasis;
import com.travelplanner.trip.dto.TripDtos.CostBreakdown;
import com.travelplanner.trip.dto.TripDtos.CostLine;
import com.travelplanner.trip.entity.ItemStatus;
import com.travelplanner.trip.entity.ItemType;
import com.travelplanner.trip.entity.TripItem;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Tổng chi phí ước tính và bình quân đầu người.
 * PER_PERSON × số người; PER_GROUP giữ nguyên; PER_NIGHT × số đêm. Mục chưa có giá không tính.
 */
public final class CostCalculator {

    private static final Map<ItemType, String> LABELS = Map.of(
            ItemType.STAY, "Chỗ ở",
            ItemType.FOOD, "Ăn uống",
            ItemType.SERVICE, "Đi lại, dịch vụ",
            ItemType.SPOT, "Vé tham quan, tour",
            ItemType.CUSTOM, "Khác");

    private CostCalculator() {
    }

    public static Long lineTotal(TripItem i, int people, int nights) {
        List<String> participants = i.getParticipantList();
        int effectivePeople = participants.isEmpty() ? people : participants.size();
        return lineTotal(i.getEstCostVnd(), i.getCostBasis(), i.getQuantity(), effectivePeople, nights);
    }

    public static Long lineTotal(Long unit, CostBasis basis, int quantity, int people, int nights) {
        if (unit == null) return null;
        long q = Math.max(1, quantity);
        return switch (basis == null ? CostBasis.PER_GROUP : basis) {
            case PER_PERSON -> unit * q * people;
            case PER_GROUP -> unit * q;
            case PER_NIGHT -> unit * q * nights;
        };
    }

    public static CostBreakdown compute(List<TripItem> items, int people, int nights) {
        Map<ItemType, long[]> sums = new EnumMap<>(ItemType.class);   // [tổng, số mục]
        int missing = 0;
        int optionCount = 0;
        int skippedCount = 0;
        long total = 0;
        for (TripItem i : items) {
            ItemStatus status = i.getStatus();
            if (status == ItemStatus.OPTION) {
                optionCount++;
                continue;
            }
            if (status == ItemStatus.SKIPPED) {
                skippedCount++;
                continue;
            }
            Long line = lineTotal(i, people, nights);
            if (line == null) {
                missing++;
                continue;
            }
            long[] s = sums.computeIfAbsent(i.getItemType(), k -> new long[2]);
            s[0] += line;
            s[1]++;
            total += line;
        }
        List<CostLine> lines = new ArrayList<>();
        for (ItemType t : ItemType.values()) {
            long[] s = sums.get(t);
            if (s != null) lines.add(new CostLine(t.name(), LABELS.get(t), s[0], (int) s[1]));
        }
        int p = Math.max(1, people);
        long perPerson = Math.round((double) total / p / 1000.0) * 1000;
        return new CostBreakdown(lines, total, perPerson, total - perPerson * p, p, missing, optionCount, skippedCount);
    }
}
