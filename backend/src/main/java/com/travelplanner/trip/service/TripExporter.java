package com.travelplanner.trip.service;

import com.travelplanner.group.ExpenseType;
import com.travelplanner.group.GroupDtos.ExpenseView;
import com.travelplanner.itinerary.dto.Slot;
import com.travelplanner.trip.dto.TripDtos.TripItemView;
import com.travelplanner.trip.dto.TripDtos.TripView;
import com.travelplanner.trip.entity.ItemStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Xuất chuyến đi ra file lịch (.ics) và bảng chi phí (.csv). */
public final class TripExporter {

    private static final DateTimeFormatter ICS = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final Map<Slot, LocalTime[]> SLOT_TIME = Map.of(
            Slot.MORNING, new LocalTime[]{LocalTime.of(8, 0), LocalTime.of(11, 0)},
            Slot.NOON, new LocalTime[]{LocalTime.of(11, 30), LocalTime.of(13, 0)},
            Slot.AFTERNOON, new LocalTime[]{LocalTime.of(14, 0), LocalTime.of(17, 30)},
            Slot.EVENING, new LocalTime[]{LocalTime.of(18, 30), LocalTime.of(21, 0)});

    private TripExporter() {
    }

    /** Mỗi mục đã xếp ngày + buổi thành một sự kiện (giờ địa phương, không gắn múi giờ). */
    public static String ics(TripView t, String stampUtc) {
        StringBuilder sb = new StringBuilder();
        line(sb, "BEGIN:VCALENDAR");
        line(sb, "VERSION:2.0");
        line(sb, "PRODID:-//WanderMate//Trip//VI");
        line(sb, "CALSCALE:GREGORIAN");
        line(sb, "X-WR-CALNAME:" + esc(t.name()));
        for (TripItemView i : t.items()) {
            if (i.dayIndex() == null || i.slot() == null) continue;
            LocalDate day = t.startDate().plusDays(i.dayIndex() - 1L);
            LocalTime[] hours = SLOT_TIME.get(i.slot());
            line(sb, "BEGIN:VEVENT");
            line(sb, "UID:" + i.id() + "@wandermate");
            line(sb, "DTSTAMP:" + stampUtc);
            line(sb, "DTSTART:" + day.atTime(hours[0]).format(ICS));
            line(sb, "DTEND:" + day.atTime(hours[1]).format(ICS));
            line(sb, "SUMMARY:" + esc(i.name()));
            if (i.note() != null) line(sb, "DESCRIPTION:" + esc(i.note()));
            if (i.lat() != null && i.lon() != null) line(sb, "GEO:" + i.lat() + ";" + i.lon());
            line(sb, "END:VEVENT");
        }
        line(sb, "END:VCALENDAR");
        return sb.toString();
    }

    /** CSV có BOM UTF-8 để Excel hiện đúng tiếng Việt. */
    public static String csv(TripView t) {
        return csv(t, List.of());
    }

    /** CSV phân biệt Dự toán (kèm cột Trạng thái) và Thực chi (kèm giao dịch quỹ chung). */
    public static String csv(TripView t, List<ExpenseView> expenses) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("Phân loại,Ngày,Buổi,Loại,Trạng thái,Tên,Đơn giá (VND),Cách tính,Số lượng,Thành tiền (VND),Ghi chú,Người thêm / Người trả\r\n");
        for (TripItemView i : t.items()) {
            ItemStatus st = i.status() == null ? ItemStatus.CONFIRMED : i.status();
            sb.append("Dự toán,")
                    .append(i.dayIndex() == null ? "" : "Ngày " + i.dayIndex()).append(',')
                    .append(i.slot() == null ? "" : i.slot().label()).append(',')
                    .append(i.itemType()).append(',')
                    .append(st.name()).append(',')
                    .append(cell(i.name())).append(',')
                    .append(i.estCostVnd() == null ? "" : i.estCostVnd()).append(',')
                    .append(i.costBasis() == null ? "" : basisLabel(i.costBasis().name())).append(',')
                    .append(i.quantity()).append(',')
                    .append(i.lineTotal() == null ? "" : i.lineTotal()).append(',')
                    .append(cell(i.note())).append(',')
                    .append(cell(i.addedBy())).append("\r\n");
        }
        sb.append(",,,,,Tổng dự toán (CONFIRMED/DONE),,,,").append(t.cost().total()).append(",,\r\n");
        sb.append(",,,,,Bình quân dự toán mỗi người (").append(t.cost().people()).append(" người),,,,")
                .append(t.cost().perPerson()).append(",,\r\n");

        if (expenses != null && !expenses.isEmpty()) {
            long actualSpent = 0;
            for (ExpenseView e : expenses) {
                ExpenseType et = e.expenseType() == null ? ExpenseType.EXPENSE : e.expenseType();
                if (et == ExpenseType.EXPENSE || et == ExpenseType.FUND_EXPENSE) actualSpent += e.amountVnd();
                String splitText = e.splitAmong() == null ? "" : String.join("; ", e.splitAmong());
                String note = switch (et) {
                    case FUND_CONTRIBUTION -> "Thủ quỹ: " + splitText;
                    case SETTLEMENT -> "Người nhận: " + splitText;
                    default -> "Chia: " + splitText;
                };
                sb.append("Thực chi,,,")
                        .append(expenseTypeLabel(et)).append(',')
                        .append(et.name()).append(',')
                        .append(cell(e.title())).append(",,,,")
                        .append(e.amountVnd()).append(',')
                        .append(cell(note)).append(',')
                        .append(cell(e.paidBy())).append("\r\n");
            }
            sb.append(",,,,,Tổng thực chi (không tính đóng quỹ),,,,").append(actualSpent).append(",,\r\n");
            sb.append(",,,,,Chênh lệch (Thực chi - Dự toán),,,,").append(actualSpent - t.cost().total()).append(",,\r\n");
        }
        return sb.toString();
    }

    private static String expenseTypeLabel(ExpenseType t) {
        return switch (t) {
            case FUND_CONTRIBUTION -> "Đóng quỹ chung";
            case FUND_EXPENSE -> "Chi từ quỹ chung";
            case SETTLEMENT -> "Chuyển tiền thanh toán";
            default -> "Chi cá nhân ứng";
        };
    }

    private static String basisLabel(String b) {
        return switch (b) {
            case "PER_PERSON" -> "Theo người";
            case "PER_NIGHT" -> "Theo đêm";
            default -> "Cả nhóm";
        };
    }

    /** Chặn công thức Excel (CSV injection) và bọc dấu nháy. */
    static String cell(String v) {
        if (v == null) return "";
        String s = v;
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static String esc(String v) {
        return v.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n");
    }

    private static void line(StringBuilder sb, String s) {
        // RFC 5545: dòng dài hơn 75 byte được gấp bằng CRLF + khoảng trắng
        byte[] bytes = s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (bytes.length <= 75) {
            sb.append(s).append("\r\n");
            return;
        }
        StringBuilder cur = new StringBuilder();
        int len = 0;
        boolean first = true;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            String ch = new String(Character.toChars(cp));
            int b = ch.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            int max = first ? 75 : 74;
            if (len + b > max) {
                sb.append(cur).append("\r\n ");
                cur.setLength(0);
                len = 0;
                first = false;
            }
            cur.append(ch);
            len += b;
            i += Character.charCount(cp);
        }
        sb.append(cur).append("\r\n");
    }
}
