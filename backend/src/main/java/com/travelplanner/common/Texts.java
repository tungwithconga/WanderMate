package com.travelplanner.common;

import java.text.Normalizer;
import java.util.Locale;

/** Tiện ích chuỗi. */
public final class Texts {

    private Texts() {
    }

    /**
     * Chuẩn hóa tên điểm đến để so khớp: chữ thường, bỏ dấu tiếng Việt, bỏ mọi ký tự không phải chữ/số.
     * "Đà Lạt", "da lat", "DaLat" đều thành "dalat".
     */
    public static String normalizeQuery(String s) {
        if (s == null) return "";
        String lower = s.trim().toLowerCase(Locale.ROOT).replace('đ', 'd');
        String noMarks = Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return noMarks.replaceAll("[^a-z0-9]", "");
    }

    /** Bỏ dấu nhưng giữ khoảng trắng, dùng để dò từ khóa trong tên quán. */
    public static String fold(String s) {
        if (s == null) return "";
        String lower = s.toLowerCase(Locale.ROOT).replace('đ', 'd');
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
    }
}
