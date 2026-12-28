package com.travelplanner.destination.service;

import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.client.OpenMeteoClient;
import com.travelplanner.destination.client.WeatherClient;
import com.travelplanner.destination.client.WeatherClient.HistoricalSample;
import com.travelplanner.destination.client.WeatherCodes;
import com.travelplanner.destination.dto.WeatherDay;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Thời tiết đổi theo ngày đi nên KHÔNG lưu vào cache 14 ngày trong DB; chỉ giữ trong RAM có giới hạn:
 * - Trong 16 ngày tới: gọi Open-Meteo Forecast API (FORECAST).
 * - Xa hơn 16 ngày tới: gọi song song 3 năm gần nhất từ Open-Meteo Archive API (HISTORICAL_AVG),
 *   timeout 4 giây, lỗi/timeout thì fallback êm về UNAVAILABLE (không làm lỗi cả trang).
 */
@Service
public class WeatherService implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    static final int HISTORICAL_YEARS = 3;
    static final long ARCHIVE_TIMEOUT_SECONDS = 4;
    static final double RAIN_THRESHOLD_MM = 2.0;
    private static final int MAX_FORECAST_CACHE = 500;
    private static final int MAX_HISTORICAL_CACHE = 1000;
    private static final Duration HISTORICAL_TTL = Duration.ofHours(24);
    /** ERA5 Archive API có độ trễ cập nhật khoảng 5 ngày. */
    private static final int ARCHIVE_LAG_DAYS = 5;

    private record ForecastEntry(List<WeatherDay> days, Instant at) {}

    private record HistoricalDayEntry(
            int weatherCode,
            String description,
            Double tempMin,
            Double tempMax,
            Integer rainChance,
            Double precipitationMm,
            int historicalYears,
            Instant at
    ) {}

    private final WeatherClient client;
    private final Clock clock;
    private final Duration forecastTtl;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    private final Map<String, ForecastEntry> forecastCache = lruMap(MAX_FORECAST_CACHE);
    private final Map<String, HistoricalDayEntry> historicalCache = lruMap(MAX_HISTORICAL_CACHE);

    public WeatherService(WeatherClient client, Clock clock, AppProperties props) {
        this.client = client;
        this.clock = clock;
        this.forecastTtl = Duration.ofHours(props.cache().weatherTtlHours());
    }

    /** Empty nếu gọi dự báo chính bị lỗi hoàn toàn (để nơi gọi ghi cảnh báo). */
    public Optional<List<WeatherDay>> forecast(double lat, double lon, LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) return Optional.of(List.of());

        LocalDate today = LocalDate.now(clock);
        LocalDate forecastLimit = today.plusDays(OpenMeteoClient.MAX_FORECAST_DAYS - 1L);

        LocalDate fcStart = from.isBefore(today) ? today : from;
        LocalDate fcEnd = to.isAfter(forecastLimit) ? forecastLimit : to;
        boolean hasForecastRange = !fcStart.isAfter(fcEnd);

        LocalDate histStart = from.isAfter(forecastLimit) ? from : forecastLimit.plusDays(1);
        boolean hasHistoricalRange = !histStart.isAfter(to);

        List<WeatherDay> combined = new ArrayList<>();

        if (hasForecastRange) {
            Optional<List<WeatherDay>> fc = loadForecastRange(lat, lon, fcStart, fcEnd);
            if (fc.isEmpty()) {
                if (!hasHistoricalRange) return Optional.empty();
            } else {
                combined.addAll(fc.get());
            }
        }

        if (hasHistoricalRange) {
            combined.addAll(loadHistoricalRange(lat, lon, histStart, to, today));
        }

        combined.sort(Comparator.comparing(WeatherDay::date));
        return Optional.of(List.copyOf(combined));
    }

    private Optional<List<WeatherDay>> loadForecastRange(double lat, double lon, LocalDate from, LocalDate to) {
        String key = String.format(Locale.ROOT, "%.2f,%.2f,%s,%s", lat, lon, from, to);
        ForecastEntry e = forecastCache.get(key);
        if (e != null && e.at().isAfter(clock.instant().minus(forecastTtl))) {
            return Optional.of(e.days());
        }
        try {
            List<WeatherDay> days = client.forecast(lat, lon, from, to);
            forecastCache.put(key, new ForecastEntry(List.copyOf(days), clock.instant()));
            return Optional.of(days);
        } catch (RuntimeException ex) {
            log.warn("Không lấy được dự báo thời tiết: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private List<WeatherDay> loadHistoricalRange(double lat, double lon, LocalDate from, LocalDate to, LocalDate today) {
        Instant now = clock.instant();
        Instant minFresh = now.minus(HISTORICAL_TTL);

        Map<LocalDate, WeatherDay> resolved = new HashMap<>();
        List<LocalDate> missing = new ArrayList<>();

        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            String key = historicalCacheKey(lat, lon, d);
            HistoricalDayEntry cached = historicalCache.get(key);
            if (cached != null && cached.at().isAfter(minFresh)) {
                resolved.put(d, toHistoricalWeatherDay(d, lat, lon, cached));
            } else {
                missing.add(d);
            }
        }

        if (!missing.isEmpty()) {
            LocalDate fetchStart = missing.get(0);
            LocalDate fetchEnd = missing.get(missing.size() - 1);
            List<Integer> offsets = historicalYearOffsets(fetchEnd, today, HISTORICAL_YEARS);
            List<YearResult> yearResults = fetchArchiveYearsParallel(lat, lon, fetchStart, fetchEnd, offsets);

            for (LocalDate d : missing) {
                List<HistoricalSample> samples = new ArrayList<>();
                for (YearResult yr : yearResults) {
                    LocalDate shifted = shiftDateBackYears(d, yr.yearsBack());
                    HistoricalSample s = yr.byDate().get(shifted);
                    if (s != null) samples.add(s);
                }
                if (samples.isEmpty()) {
                    resolved.put(d, WeatherDay.unavailable(d));
                } else {
                    HistoricalDayEntry agg = aggregateSamples(samples, now);
                    historicalCache.put(historicalCacheKey(lat, lon, d), agg);
                    resolved.put(d, toHistoricalWeatherDay(d, lat, lon, agg));
                }
            }
        }

        List<WeatherDay> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            out.add(resolved.getOrDefault(d, WeatherDay.unavailable(d)));
        }
        return out;
    }

    private record YearResult(int yearsBack, Map<LocalDate, HistoricalSample> byDate) {}

    private List<YearResult> fetchArchiveYearsParallel(double lat, double lon, LocalDate start, LocalDate end,
                                                       List<Integer> offsets) {
        List<CompletableFuture<YearResult>> futures = new ArrayList<>();
        for (int offset : offsets) {
            LocalDate qStart = shiftDateBackYears(start, offset);
            LocalDate qEnd = shiftDateBackYears(end, offset);
            if (qStart.isAfter(qEnd)) {
                LocalDate tmp = qStart;
                qStart = qEnd;
                qEnd = tmp;
            }
            final LocalDate fs = qStart;
            final LocalDate fe = qEnd;
            CompletableFuture<YearResult> f = CompletableFuture
                    .supplyAsync(() -> {
                        List<HistoricalSample> list = client.archive(lat, lon, fs, fe);
                        Map<LocalDate, HistoricalSample> byDate = list.stream()
                                .filter(s -> s != null && s.date() != null)
                                .collect(Collectors.toMap(HistoricalSample::date, Function.identity(), (a, b) -> a));
                        return new YearResult(offset, byDate);
                    }, executor)
                    .orTimeout(ARCHIVE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .exceptionally(ex -> {
                        log.warn("Open-Meteo Archive lỗi/timeout ({}..{}): {}", fs, fe, ex.getMessage());
                        return new YearResult(offset, Map.of());
                    });
            futures.add(f);
        }
        List<YearResult> results = new ArrayList<>(futures.size());
        for (CompletableFuture<YearResult> f : futures) {
            results.add(f.join());
        }
        return results;
    }

    private static HistoricalDayEntry aggregateSamples(List<HistoricalSample> samples, Instant now) {
        Double avgMin = average(samples.stream().map(HistoricalSample::tempMin).toList());
        Double avgMax = average(samples.stream().map(HistoricalSample::tempMax).toList());
        List<Double> precips = samples.stream().map(HistoricalSample::precipitationMm).filter(v -> v != null).toList();
        Double avgPrecip = average(precips);
        Integer rainChance = precips.isEmpty() ? null
                : (int) Math.round(precips.stream().filter(p -> p >= RAIN_THRESHOLD_MM).count() * 100.0 / precips.size());
        List<Integer> codes = samples.stream().map(HistoricalSample::weatherCode).filter(c -> c != null).toList();
        int repCode = representativeWeatherCode(codes);
        return new HistoricalDayEntry(
                repCode,
                WeatherCodes.describe(repCode),
                avgMin,
                avgMax,
                rainChance,
                avgPrecip,
                samples.size(),
                now);
    }

    private static WeatherDay toHistoricalWeatherDay(LocalDate targetDate, double lat, double lon, HistoricalDayEntry e) {
        var sun = SunCalculator.compute(targetDate, lat, lon, SunCalculator.guessOffsetMinutes(lon));
        LocalDateTime sunrise = sun.map(s -> LocalDateTime.of(targetDate, s.sunrise())).orElse(null);
        LocalDateTime sunset = sun.map(s -> LocalDateTime.of(targetDate, s.sunset())).orElse(null);
        return new WeatherDay(
                targetDate,
                e.weatherCode(),
                e.description(),
                e.tempMin(),
                e.tempMax(),
                e.rainChance(),
                sunrise,
                sunset,
                e.precipitationMm(),
                WeatherDay.SOURCE_HISTORICAL_AVG,
                e.historicalYears());
    }

    /**
     * Tính danh sách số năm lùi lại cho N năm lịch sử gần nhất đã có dữ liệu Archive (cách hiện tại >= 5 ngày).
     */
    static List<Integer> historicalYearOffsets(LocalDate rangeEnd, LocalDate today, int years) {
        LocalDate cutoff = today.minusDays(ARCHIVE_LAG_DAYS);
        int baseOffset = Math.max(1, rangeEnd.getYear() - today.getYear());
        while (shiftDateBackYears(rangeEnd, baseOffset).isAfter(cutoff)) {
            baseOffset++;
        }
        List<Integer> offsets = new ArrayList<>(years);
        for (int i = 0; i < years; i++) {
            offsets.add(baseOffset + i);
        }
        return offsets;
    }

    /** Lùi ngày đi {@code yearsBack} năm; ngày nhuận 29/02 tự động lùi an toàn về 28/02 ở năm không nhuận. */
    static LocalDate shiftDateBackYears(LocalDate date, int yearsBack) {
        int targetYear = date.getYear() - yearsBack;
        if (date.getMonth() == Month.FEBRUARY && date.getDayOfMonth() == 29 && !Year.isLeap(targetYear)) {
            return LocalDate.of(targetYear, Month.FEBRUARY, 28);
        }
        return LocalDate.of(targetYear, date.getMonth(), date.getDayOfMonth());
    }

    /** Chọn mã thời tiết WMO đại diện: ưu tiên mã xuất hiện nhiều nhất (mode), không thì lấy trung vị (median). */
    static int representativeWeatherCode(List<Integer> codes) {
        if (codes == null || codes.isEmpty()) return 0;
        Map<Integer, Integer> freq = new HashMap<>();
        for (int c : codes) freq.merge(c, 1, Integer::sum);
        int maxCount = freq.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        if (maxCount > 1) {
            return freq.entrySet().stream()
                    .filter(e -> e.getValue() == maxCount)
                    .map(Map.Entry::getKey)
                    .max(Integer::compareTo)
                    .orElse(codes.get(0));
        }
        List<Integer> sorted = new ArrayList<>(codes);
        Collections.sort(sorted);
        return sorted.get(sorted.size() / 2);
    }

    static String historicalCacheKey(double lat, double lon, LocalDate date) {
        return String.format(Locale.ROOT, "%.2f,%.2f,%02d-%02d", lat, lon, date.getMonthValue(), date.getDayOfMonth());
    }

    private static Double average(List<Double> values) {
        double sum = 0;
        int count = 0;
        for (Double v : values) {
            if (v != null && Double.isFinite(v)) {
                sum += v;
                count++;
            }
        }
        if (count == 0) return null;
        return Math.round((sum / count) * 10.0) / 10.0;
    }

    private static <K, V> Map<K, V> lruMap(int maxEntries) {
        return Collections.synchronizedMap(new LinkedHashMap<>(Math.min(maxEntries, 256), 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > maxEntries;
            }
        });
    }

    @Override
    public void destroy() {
        executor.close();
    }
}
