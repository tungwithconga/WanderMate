package com.travelplanner.destination.client;

import com.travelplanner.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Đếm credits Geoapify đã dùng trong ngày (theo giờ UTC, giống cách Geoapify reset quota).
 * Đếm trong bộ nhớ là đủ cho một máy chủ; khởi động lại thì đếm lại từ 0, nên vẫn chừa biên an toàn.
 */
@Component
public class CreditMeter {

    private static final Logger log = LoggerFactory.getLogger(CreditMeter.class);

    private final Clock clock;
    private final int limit;
    private LocalDate day;
    private int used;

    public CreditMeter(AppProperties props, Clock clock) {
        this.clock = clock;
        this.limit = props.geoapify().dailyCreditLimit() - props.geoapify().creditSafetyMargin();
    }

    /** Giữ chỗ trước khi gọi API. Trả false nếu vượt giới hạn trong ngày. */
    public synchronized boolean tryConsume(int credits, String what) {
        rollover();
        if (used + credits > limit) {
            log.warn("Geoapify: bỏ qua \"{}\", đã dùng {}/{} credits hôm nay", what, used, limit);
            return false;
        }
        used += credits;
        log.info("Geoapify: {} (+{} credits, hôm nay {}/{})", what, credits, used, limit);
        return true;
    }

    public synchronized int usedToday() {
        rollover();
        return used;
    }

    public synchronized boolean nearlyExhausted() {
        rollover();
        return used >= limit;
    }

    private void rollover() {
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        if (!today.equals(day)) {
            day = today;
            used = 0;
        }
    }
}
