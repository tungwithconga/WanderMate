package com.travelplanner.itinerary.service;

import com.travelplanner.itinerary.dto.Slot;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Kiểm tra giờ mở cửa định dạng OpenStreetMap (vd: {@code Mo-Su 06:00-12:00},
 * {@code Mo-Fr 08:00-12:00; Sa-Su 14:00-21:00}, {@code 18:00-02:00}, {@code 24/7})
 * để điều chỉnh buổi nếu địa điểm đóng cửa quá nửa buổi AI xếp.
 * Không đọc được định dạng thì giữ nguyên buổi ban đầu.
 */
public final class OpeningHours {

    private record Window(int start, int end) {
        int overlap(Window other) {
            return Math.max(0, Math.min(end, other.end) - Math.max(start, other.start));
        }
    }

    private static final Map<Slot, Window> SLOT_WINDOWS = new EnumMap<>(Slot.class);
    static {
        SLOT_WINDOWS.put(Slot.MORNING, new Window(6 * 60, 11 * 60 + 30));      // 06:00-11:30
        SLOT_WINDOWS.put(Slot.NOON, new Window(11 * 60 + 30, 14 * 60));        // 11:30-14:00
        SLOT_WINDOWS.put(Slot.AFTERNOON, new Window(14 * 60, 18 * 60));        // 14:00-18:00
        SLOT_WINDOWS.put(Slot.EVENING, new Window(18 * 60, 22 * 60 + 30));     // 18:00-22:30
    }

    private static final Map<String, Integer> DAY_MAP = Map.ofEntries(
            Map.entry("mo", 1), Map.entry("mon", 1),
            Map.entry("tu", 2), Map.entry("tue", 2),
            Map.entry("we", 3), Map.entry("wed", 3),
            Map.entry("th", 4), Map.entry("thu", 4),
            Map.entry("fr", 5), Map.entry("fri", 5),
            Map.entry("sa", 6), Map.entry("sat", 6),
            Map.entry("su", 7), Map.entry("sun", 7)
    );

    private static final String DAY_TOKEN = "(?:mon?|tue?|wed?|thu?|fri?|sat?|sun?)";
    private static final Pattern DAY_PREFIX = Pattern.compile(
            "^(daily|" + DAY_TOKEN + "(?:\\s*-\\s*" + DAY_TOKEN + ")?(?:\\s*,\\s*" + DAY_TOKEN + "(?:\\s*-\\s*" + DAY_TOKEN + ")?)*)(?:\\s+|:|$)");
    private static final Pattern TIME_RANGE = Pattern.compile(
            "^(\\d{1,2}):(\\d{2})\\s*-\\s*(\\d{1,2}):(\\d{2})$");

    private OpeningHours() {
    }

    /**
     * Nếu {@code openingHours} đọc được và địa điểm đóng cửa quá nửa buổi {@code current} vào ngày {@code date},
     * chuyển sang buổi gần nhất trong ngày mà địa điểm mở ít nhất nửa buổi. Không đọc được hoặc đóng cả ngày thì giữ nguyên.
     */
    public static Slot adjustSlot(Slot current, String openingHours, LocalDate date) {
        if (current == null || openingHours == null || openingHours.isBlank() || date == null) {
            return current;
        }
        List<Window> open = parseForDay(openingHours, date.getDayOfWeek());
        if (open == null || open.isEmpty()) {
            return current;
        }
        if (mostlyOpen(current, open)) {
            return current;
        }
        List<Slot> pool = Arrays.stream(Slot.values()).filter(c -> mostlyOpen(c, open)).toList();
        if (pool.isEmpty() && totalOverlap(SLOT_WINDOWS.get(current), open) == 0) {
            pool = Arrays.stream(Slot.values()).filter(c -> totalOverlap(SLOT_WINDOWS.get(c), open) > 0).toList();
        }
        if (pool.isEmpty()) return current;

        return pool.stream()
                .min(Comparator.comparingInt((Slot c) -> Math.abs(c.ordinal() - current.ordinal()))
                        .thenComparing(Comparator.comparingInt((Slot c) -> totalOverlap(SLOT_WINDOWS.get(c), open)).reversed())
                        .thenComparingInt(Enum::ordinal))
                .orElse(current);
    }

    /**
     * Trả danh sách khoảng giờ mở cửa cho thứ trong tuần; trả {@code null} nếu không đọc được
     * hoặc không có quy tắc nào khớp; trả danh sách rỗng nếu đóng cửa cả ngày.
     */
    static List<Window> parseForDay(String raw, DayOfWeek day) {
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.equals("24/7")) return List.of(new Window(0, 1440));

        int targetDay = day.getValue(); // 1=Mon .. 7=Sun
        String[] rules = s.split(";");
        boolean matchedAny = false;
        List<Window> active = List.of();

        for (String rawRule : rules) {
            String rule = rawRule.trim();
            if (rule.isEmpty()) continue;

            String timePart = rule;
            boolean applies = true;

            Matcher dm = DAY_PREFIX.matcher(rule);
            if (dm.find()) {
                String daySpec = dm.group(1);
                applies = matchesDaySpec(daySpec, targetDay);
                timePart = rule.substring(dm.end()).trim();
            }

            if (!applies) continue;

            if (timePart.equals("off") || timePart.equals("closed")) {
                matchedAny = true;
                active = List.of();
                continue;
            }
            if (timePart.equals("24/7")) {
                matchedAny = true;
                active = List.of(new Window(0, 1440));
                continue;
            }
            List<Window> parsed = parseTimeRanges(timePart);
            if (parsed == null) {
                // Nếu quy tắc khớp ngày mà không đọc được giờ, trả null để giữ nguyên buổi
                return null;
            }
            matchedAny = true;
            active = parsed;
        }
        return matchedAny ? active : null;
    }

    private static boolean matchesDaySpec(String spec, int targetDay) {
        if (spec.equals("daily")) return true;
        for (String part : spec.split(",")) {
            String p = part.trim();
            if (p.contains("-")) {
                String[] bounds = p.split("-", 2);
                Integer from = DAY_MAP.get(bounds[0].trim());
                Integer to = DAY_MAP.get(bounds[1].trim());
                if (from == null || to == null) return false;
                if (from <= to) {
                    if (targetDay >= from && targetDay <= to) return true;
                } else {
                    if (targetDay >= from || targetDay <= to) return true;
                }
            } else {
                Integer single = DAY_MAP.get(p);
                if (single != null && single == targetDay) return true;
            }
        }
        return false;
    }

    private static List<Window> parseTimeRanges(String timePart) {
        if (timePart.isEmpty()) return null;
        List<Window> out = new ArrayList<>();
        for (String part : timePart.split(",")) {
            String p = part.trim();
            Matcher m = TIME_RANGE.matcher(p);
            if (!m.matches()) return null;
            int sh = Integer.parseInt(m.group(1));
            int sm = Integer.parseInt(m.group(2));
            int eh = Integer.parseInt(m.group(3));
            int em = Integer.parseInt(m.group(4));
            if (sh > 24 || sm > 59 || eh > 24 || em > 59) return null;
            if (sh == 24 && sm > 0 || eh == 24 && em > 0) return null;
            int start = sh * 60 + sm;
            int end = eh * 60 + em;
            if (start == 0 && end == 0) {
                out.add(new Window(0, 1440));
            } else if (end > start) {
                out.add(new Window(start, end));
            } else if (end < start) {
                // Mở qua nửa đêm: vd 18:00-02:00
                out.add(new Window(start, 1440));
                if (end > 0) out.add(new Window(0, end));
            } else {
                return null;
            }
        }
        return out.isEmpty() ? null : out;
    }

    /** Mở ít nhất nửa buổi; ví dụ mở lại lúc 13:00 thì chưa hợp để xếp vào buổi trưa. */
    private static boolean mostlyOpen(Slot slot, List<Window> open) {
        Window w = SLOT_WINDOWS.get(slot);
        return totalOverlap(w, open) * 2 >= w.end() - w.start();
    }

    private static int totalOverlap(Window slot, List<Window> open) {
        int sum = 0;
        for (Window w : open) sum += slot.overlap(w);
        return sum;
    }
}
