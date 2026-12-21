package com.travelplanner.ops;

import com.travelplanner.config.AppProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Giới hạn số request theo IP để người ngoài không đốt hết quota Geoapify/Gemini miễn phí:
 * - /api/destinations/**: N request mỗi phút
 * - .../itinerary: M lần tạo lịch trình mỗi ngày
 * - /api/taste/**, /api/tiktok/**, gợi ý đồ cần mang: K lượt gọi AI nhỏ mỗi ngày (cùng N request mỗi phút)
 * Đếm trong bộ nhớ (một máy chủ là đủ cho nhóm ~10 người).
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private record Counter(long windowStart, int count) {}

    private final Clock clock;
    private final int perMinute;
    private final int itinerariesPerDay;
    private final int aiCallsPerDay;
    private final ConcurrentHashMap<String, Counter> counters = new ConcurrentHashMap<>();

    public RateLimitFilter(Clock clock, AppProperties props) {
        this.clock = clock;
        this.perMinute = props.rateLimit().requestsPerMinute();
        this.itinerariesPerDay = props.rateLimit().itinerariesPerDay();
        this.aiCallsPerDay = props.rateLimit().aiCallsPerDay() > 0 ? props.rateLimit().aiCallsPerDay() : 60;
    }

    static final int CLONES_PER_DAY = 10;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equals(request.getMethod())) return true;
        String uri = request.getRequestURI();
        return !(uri.startsWith("/api/destinations/") || uri.startsWith("/api/taste/") || uri.startsWith("/api/tiktok/")
                || isAiExtra(request) || isTripClone(request));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String ip = clientIp(req);
        if (!allow("m:" + ip, perMinute, Duration.ofMinutes(1))) {
            reject(res, 60, "Bạn thao tác quá nhanh, thử lại sau 1 phút.");
            return;
        }
        if (isTripClone(req)) {
            if (!allow("c:" + ip, CLONES_PER_DAY, Duration.ofDays(1))) {
                reject(res, 3600, "Bạn đã nhân bản quá nhiều chuyến hôm nay, thử lại vào ngày mai.");
                return;
            }
            chain.doFilter(req, res);
            return;
        }
        if (req.getRequestURI().endsWith("/itinerary") && "POST".equals(req.getMethod())
                && !allow("d:" + ip, itinerariesPerDay, Duration.ofDays(1))) {
            reject(res, 3600, "Đã tạo đủ " + itinerariesPerDay + " lịch trình hôm nay, thử lại vào ngày mai.");
            return;
        }
        if (!req.getRequestURI().startsWith("/api/destinations/") && "POST".equals(req.getMethod())
                && !allow("a:" + ip, aiCallsPerDay, Duration.ofDays(1))) {
            reject(res, 3600, "Đã dùng hết lượt hỏi AI hôm nay, thử lại vào ngày mai.");
            return;
        }
        chain.doFilter(req, res);
    }

    /** Gợi ý đồ cần mang cũng gọi AI. */
    private static boolean isAiExtra(HttpServletRequest req) {
        String uri = req.getRequestURI();
        return uri.startsWith("/api/trips/") && uri.endsWith("/group/checklist/suggest");
    }

    /** Nhân bản chuyến đi (không cần mã sửa nên giới hạn theo IP để chống spam). */
    private static boolean isTripClone(HttpServletRequest req) {
        String uri = req.getRequestURI();
        return "POST".equals(req.getMethod()) && uri.startsWith("/api/trips/") && uri.endsWith("/clone");
    }

    boolean allow(String key, int limit, Duration window) {
        long now = clock.millis();
        Counter c = counters.compute(key, (k, old) -> (old == null || now - old.windowStart() >= window.toMillis())
                ? new Counter(now, 1) : new Counter(old.windowStart(), old.count() + 1));
        if (counters.size() > 20_000) counters.clear();
        return c.count() <= limit;
    }

    /** Render/Vercel đứng trước backend: IP thật nằm ở phần tử đầu của X-Forwarded-For. */
    static String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return req.getRemoteAddr();
    }

    private static void reject(HttpServletResponse res, int retryAfter, String message) throws IOException {
        res.setStatus(429);
        res.setHeader("Retry-After", String.valueOf(retryAfter));
        res.setContentType("application/problem+json");
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"status\":429,\"title\":\"Too Many Requests\",\"detail\":\"" + message.replace("\"", "'") + "\"}");
    }
}
