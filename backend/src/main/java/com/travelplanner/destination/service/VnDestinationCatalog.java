package com.travelplanner.destination.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.common.Texts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Danh mục chuẩn hóa ~28 điểm du lịch Việt Nam phổ biến (đọc từ vn-destinations.json).
 * Dùng để chuẩn hóa tên hiển thị (vd "Đặc khu Phú Quốc" -> "Phú Quốc") và chọn từ khóa / bộ lọc
 * ảnh bìa Unsplash chính xác theo từng địa danh.
 */
@Component
public class VnDestinationCatalog {

    private static final Logger log = LoggerFactory.getLogger(VnDestinationCatalog.class);
    private static final String RESOURCE_PATH = "vn-destinations.json";

    /** Tiền tố hành chính thường thừa khi Geoapify trả về tên tiếng Việt. */
    private static final Pattern ADMIN_PREFIX_RAW = Pattern.compile(
            "^(?iu)(?:đặc\\s+khu|thành\\s+phố|thị\\s+xã|tp\\.?|tx\\.?)\\s+");

    private static final Pattern ADMIN_PREFIX_FOLDED = Pattern.compile(
            "^(?:dac\\s+khu|thanh\\s+pho|thi\\s+xa|thi\\s+tran|huyen|tinh|quan|phuong|xa|dao|quan\\s+dao|vinh|tp\\.?|tx\\.?)\\s+");

    public record VnDestination(
            String key,
            String displayName,
            List<String> aliases,
            String unsplashQuery,
            List<String> excludeKeywords
    ) {
        public VnDestination {
            aliases = aliases == null ? List.of() : List.copyOf(aliases);
            excludeKeywords = excludeKeywords == null ? List.of() : List.copyOf(excludeKeywords);
        }
    }

    private record FoldedAlias(String folded, VnDestination destination) {}

    private final List<VnDestination> destinations;
    private final Map<String, VnDestination> exactIndex;
    private final List<FoldedAlias> foldedAliases;

    @Autowired
    public VnDestinationCatalog(ObjectMapper mapper) {
        this(loadFromClasspath(mapper));
    }

    /** Constructor tiện dùng trong unit test mà không cần Spring context. */
    public static VnDestinationCatalog loadDefault() {
        return new VnDestinationCatalog(new ObjectMapper());
    }

    VnDestinationCatalog(List<VnDestination> destinations) {
        this.destinations = List.copyOf(destinations);
        Map<String, VnDestination> exact = new HashMap<>();
        List<FoldedAlias> foldedList = new java.util.ArrayList<>();
        for (VnDestination d : this.destinations) {
            indexExact(exact, d.key(), d);
            indexExact(exact, d.displayName(), d);
            addFolded(foldedList, d.displayName(), d);
            for (String alias : d.aliases()) {
                indexExact(exact, alias, d);
                addFolded(foldedList, alias, d);
            }
        }
        // Ưu tiên alias dài hơn trước khi dò theo ranh giới từ
        foldedList.sort((a, b) -> Integer.compare(b.folded().length(), a.folded().length()));
        this.exactIndex = Map.copyOf(exact);
        this.foldedAliases = List.copyOf(foldedList);
    }

    public List<VnDestination> all() {
        return destinations;
    }

    /**
     * So khớp điểm đến theo một hoặc nhiều ứng viên (tên người dùng nhập, tên từ geocode...).
     * Ưu tiên khớp chính xác (có/không bỏ tiền tố hành chính), sau đó dò theo ranh giới từ.
     */
    public Optional<VnDestination> match(String... candidates) {
        if (candidates == null) return Optional.empty();
        for (String raw : candidates) {
            if (raw == null || raw.isBlank()) continue;
            Optional<VnDestination> exact = matchExact(raw);
            if (exact.isPresent()) return exact;
        }
        for (String raw : candidates) {
            if (raw == null || raw.isBlank()) continue;
            Optional<VnDestination> partial = matchByBoundary(raw);
            if (partial.isPresent()) return partial;
        }
        return Optional.empty();
    }

    /**
     * Chuẩn hóa tên hiển thị: nếu khớp danh mục VN thì dùng displayName gọn đẹp,
     * nếu không thì vẫn bỏ bớt tiền tố hành chính dài như "Đặc khu...", "Thành phố...", "Thị xã...".
     */
    public String cleanDisplayName(String rawName, Optional<VnDestination> matched) {
        if (matched != null && matched.isPresent()) {
            return matched.get().displayName();
        }
        if (rawName == null || rawName.isBlank()) return rawName;
        String trimmed = rawName.trim();
        String stripped = ADMIN_PREFIX_RAW.matcher(trimmed).replaceFirst("").trim();
        return stripped.isEmpty() ? trimmed : stripped;
    }

    private Optional<VnDestination> matchExact(String raw) {
        String norm = Texts.normalizeQuery(raw);
        if (norm.isEmpty()) return Optional.empty();
        VnDestination direct = exactIndex.get(norm);
        if (direct != null) return Optional.of(direct);

        String folded = normalizeSpaces(Texts.fold(raw));
        String stripped = ADMIN_PREFIX_FOLDED.matcher(folded).replaceFirst("").trim();
        if (!stripped.isEmpty() && !stripped.equals(folded)) {
            VnDestination afterStrip = exactIndex.get(Texts.normalizeQuery(stripped));
            if (afterStrip != null) return Optional.of(afterStrip);
        }
        return Optional.empty();
    }

    private Optional<VnDestination> matchByBoundary(String raw) {
        String folded = normalizeSpaces(Texts.fold(raw));
        if (folded.isEmpty()) return Optional.empty();
        for (FoldedAlias entry : foldedAliases) {
            if (entry.folded().length() < 3) continue;
            if (containsWholePhrase(folded, entry.folded())) {
                return Optional.of(entry.destination());
            }
        }
        return Optional.empty();
    }

    private static boolean containsWholePhrase(String haystack, String needle) {
        int idx = haystack.indexOf(needle);
        while (idx >= 0) {
            boolean leftOk = idx == 0 || !Character.isLetterOrDigit(haystack.charAt(idx - 1));
            int end = idx + needle.length();
            boolean rightOk = end == haystack.length() || !Character.isLetterOrDigit(haystack.charAt(end));
            if (leftOk && rightOk) return true;
            idx = haystack.indexOf(needle, idx + 1);
        }
        return false;
    }

    private static void indexExact(Map<String, VnDestination> map, String text, VnDestination d) {
        String norm = Texts.normalizeQuery(text);
        if (!norm.isEmpty()) map.putIfAbsent(norm, d);
    }

    private static void addFolded(List<FoldedAlias> list, String text, VnDestination d) {
        String folded = normalizeSpaces(Texts.fold(text));
        if (!folded.isEmpty()) list.add(new FoldedAlias(folded, d));
    }

    private static String normalizeSpaces(String s) {
        return s.replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static List<VnDestination> loadFromClasspath(ObjectMapper mapper) {
        ClassPathResource res = new ClassPathResource(RESOURCE_PATH);
        try (InputStream in = res.getInputStream()) {
            List<VnDestination> list = mapper.readValue(in, new TypeReference<>() {});
            log.info("Đã nạp {} điểm đến Việt Nam từ {}", list.size(), RESOURCE_PATH);
            return list;
        } catch (IOException e) {
            log.warn("Không đọc được {}: {}", RESOURCE_PATH, e.getMessage());
            return List.of();
        }
    }
}
