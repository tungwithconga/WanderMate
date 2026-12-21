package com.travelplanner.destination.service;

import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.client.WeatherClient;
import com.travelplanner.destination.dto.WeatherDay;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thời tiết đổi theo ngày đi nên KHÔNG lưu vào cache 14 ngày; chỉ giữ trong bộ nhớ vài giờ.
 * Lỗi Open-Meteo thì trả rỗng, trang vẫn hiện bình thường.
 */
@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    private record Entry(List<WeatherDay> days, Instant at) {}

    private final WeatherClient client;
    private final Clock clock;
    private final Duration ttl;
    private final ConcurrentHashMap<String, Entry> cache = new ConcurrentHashMap<>();

    public WeatherService(WeatherClient client, Clock clock, AppProperties props) {
        this.client = client;
        this.clock = clock;
        this.ttl = Duration.ofHours(props.cache().weatherTtlHours());
    }

    /** Empty nếu gọi lỗi (để nơi gọi ghi cảnh báo). */
    public Optional<List<WeatherDay>> forecast(double lat, double lon, LocalDate from, LocalDate to) {
        String key = String.format(Locale.ROOT, "%.2f,%.2f,%s,%s", lat, lon, from, to);
        Entry e = cache.get(key);
        if (e != null && e.at().isAfter(clock.instant().minus(ttl))) return Optional.of(e.days());
        try {
            List<WeatherDay> days = client.forecast(lat, lon, from, to);
            if (cache.size() > 500) cache.clear();
            cache.put(key, new Entry(days, clock.instant()));
            return Optional.of(days);
        } catch (RuntimeException ex) {
            log.warn("Không lấy được thời tiết: {}", ex.getMessage());
            return Optional.empty();
        }
    }
}
