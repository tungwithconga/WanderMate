package com.travelplanner.trip.service;

import com.travelplanner.common.ApiExceptions;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/** Chống dò mã sửa: tối đa 10 lần sai trong 15 phút cho mỗi chuyến đi. */
@Component
public class EditCodeGuard {

    static final int MAX_FAILURES = 10;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private record Window(Instant start, int failures) {}

    private final Clock clock;
    private final ConcurrentHashMap<String, Window> failures = new ConcurrentHashMap<>();

    public EditCodeGuard(Clock clock) {
        this.clock = clock;
    }

    public void checkNotBlocked(String shareToken) {
        Window w = current(shareToken);
        if (w != null && w.failures() >= MAX_FAILURES) {
            long wait = Duration.between(clock.instant(), w.start().plus(WINDOW)).toSeconds();
            throw new ApiExceptions.TooManyRequests("Nhập sai mã sửa quá nhiều lần, thử lại sau " + Math.max(1, wait / 60) + " phút", Math.max(1, wait));
        }
    }

    public void recordFailure(String shareToken) {
        Instant now = clock.instant();
        failures.compute(shareToken, (k, w) -> (w == null || w.start().plus(WINDOW).isBefore(now))
                ? new Window(now, 1) : new Window(w.start(), w.failures() + 1));
        if (failures.size() > 10_000) failures.clear();
    }

    public void recordSuccess(String shareToken) {
        failures.remove(shareToken);
    }

    private Window current(String token) {
        Window w = failures.get(token);
        if (w != null && w.start().plus(WINDOW).isBefore(clock.instant())) {
            failures.remove(token, w);
            return null;
        }
        return w;
    }
}
