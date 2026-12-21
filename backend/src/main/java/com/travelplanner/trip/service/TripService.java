package com.travelplanner.trip.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.travelplanner.common.ApiExceptions;
import com.travelplanner.common.Geo;
import com.travelplanner.common.NotFoundException;
import com.travelplanner.config.AppProperties;
import com.travelplanner.destination.dto.DestinationData;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.dto.TravelStyle;
import com.travelplanner.destination.dto.WeatherDay;
import com.travelplanner.destination.service.DestinationCacheStore;
import com.travelplanner.destination.service.WeatherService;
import com.travelplanner.itinerary.dto.CostBasis;
import com.travelplanner.trip.dto.TripDtos.AddItemRequest;
import com.travelplanner.trip.dto.TripDtos.ApplyItineraryRequest;
import com.travelplanner.trip.dto.TripDtos.CloneTripRequest;
import com.travelplanner.trip.dto.TripDtos.CreateTripRequest;
import com.travelplanner.trip.dto.TripDtos.CreateTripResponse;
import com.travelplanner.trip.dto.TripDtos.IndoorAlternative;
import com.travelplanner.trip.dto.TripDtos.TransitInfo;
import com.travelplanner.trip.dto.TripDtos.TripItemView;
import com.travelplanner.trip.dto.TripDtos.TripView;
import com.travelplanner.trip.dto.TripDtos.UpdateItemRequest;
import com.travelplanner.trip.dto.TripDtos.UpdateTripRequest;
import com.travelplanner.trip.entity.ItemStatus;
import com.travelplanner.trip.entity.ItemType;
import com.travelplanner.trip.entity.Trip;
import com.travelplanner.trip.entity.TripItem;
import com.travelplanner.trip.repository.TripItemRepository;
import com.travelplanner.trip.repository.TripRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Chuyến đi nhóm không cần tài khoản: ai có link (shareToken) thì xem, ai có mã sửa thì sửa.
 * Mã sửa 6 chữ số chỉ hiện một lần lúc tạo; server lưu hash BCrypt.
 */
@Service
public class TripService {

    private static final Logger log = LoggerFactory.getLogger(TripService.class);
    static final int MAX_ITEMS = 300;
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";

    private final TripRepository trips;
    private final TripItemRepository items;
    private final EditCodeGuard guard;
    private final DestinationCacheStore cacheStore;
    private final WeatherService weatherService;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();
    /** Độ khó 8: đủ an toàn khi đã giới hạn số lần thử, mà nhanh trên máy 0,1 CPU. */
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(8);

    public TripService(TripRepository trips, TripItemRepository items, EditCodeGuard guard,
                       DestinationCacheStore cacheStore, WeatherService weatherService, ObjectMapper mapper,
                       Clock clock, AppProperties props) {
        this.trips = trips;
        this.items = items;
        this.guard = guard;
        this.cacheStore = cacheStore;
        this.weatherService = weatherService;
        this.mapper = mapper;
        this.clock = clock;
        this.props = props;
    }

    @Transactional
    public CreateTripResponse create(CreateTripRequest r) {
        String token = randomToken(32);
        String code = String.format("%06d", random.nextInt(1_000_000));
        String name = r.name() == null || r.name().isBlank()
                ? "Chuyến " + r.destinationName() + " " + r.startDate().format(DateTimeFormatter.ofPattern("d/M"))
                : r.name().strip();
        String styles = r.styles() == null ? "" : r.styles().stream().map(Enum::name).sorted().collect(Collectors.joining(","));
        Trip t = trips.save(new Trip(name, r.destinationKey(), r.destinationName(), r.startDate(), r.nights(),
                r.people(), r.budgetLevel(), styles, token, encoder.encode(code), clock.instant()));
        return new CreateTripResponse(token, code, toView(t, List.of(), true));
    }

    /** Xem chuyến đi. Có gửi mã sửa thì kiểm tra để báo canEdit (mã sai vẫn tính vào số lần thử). */
    @Transactional
    public TripView view(String token, String editCode) {
        Trip t = find(token);
        boolean canEdit = false;
        if (editCode != null && !editCode.isBlank()) {
            guard.checkNotBlocked(token);
            canEdit = encoder.matches(editCode.trim(), t.getEditCodeHash());
            if (canEdit) guard.recordSuccess(token);
            else guard.recordFailure(token);
        }
        Instant now = clock.instant();
        trips.markOpened(t.getId(), now, now.minus(Duration.ofHours(1)));
        return toView(t, items.findByTripIdOrderByDayIndexAscCreatedAtAsc(t.getId()), canEdit);
    }

    @Transactional(readOnly = true)
    public void verify(String token, String editCode) {
        requireEdit(token, editCode);
    }

    @Transactional
    public TripView update(String token, String code, UpdateTripRequest r) {
        Trip t = requireEdit(token, code);
        checkVersion(t, r.expectedVersion());
        Instant now = clock.instant();
        t.update(r.name(), r.people(), now);
        if (r.transit() != null || Boolean.TRUE.equals(r.clearTransit()) || r.albumUrl() != null) {
            ObjectNode planObj = t.getPlan() != null && t.getPlan().isObject()
                    ? ((ObjectNode) t.getPlan()).deepCopy()
                    : mapper.createObjectNode();
            if (Boolean.TRUE.equals(r.clearTransit())) {
                planObj.remove("transit");
            } else if (r.transit() != null) {
                TransitInfo cleaned = cleanTransit(r.transit());
                if (cleaned == null) planObj.remove("transit");
                else planObj.set("transit", mapper.valueToTree(cleaned));
            }
            if (r.albumUrl() != null) {
                String url = cleanUrl(r.albumUrl());
                if (url == null) planObj.remove("albumUrl");
                else planObj.put("albumUrl", url);
            }
            t.setPlan(planObj.isEmpty() ? null : planObj, now);
        }
        return save(t);
    }

    @Transactional
    public void delete(String token, String code) {
        Trip t = requireEdit(token, code);
        trips.delete(t);    // trip_items xóa theo ON DELETE CASCADE
    }

    @Transactional
    public TripView addItem(String token, String code, AddItemRequest r) {
        Trip t = requireEdit(token, code);
        if (items.countByTripId(t.getId()) >= MAX_ITEMS) {
            throw new IllegalArgumentException("Chuyến đi đã có tối đa " + MAX_ITEMS + " mục");
        }
        items.saveAndFlush(toItem(t, r));
        trips.markUpdated(t.getId(), clock.instant());
        return toView(t, items.findByTripIdOrderByDayIndexAscCreatedAtAsc(t.getId()), true);
    }

    @Transactional
    public TripView updateItem(String token, String code, UUID itemId, UpdateItemRequest r) {
        Trip t = requireEdit(token, code);
        TripItem i = items.findByIdAndTripId(itemId, t.getId())
                .orElseThrow(() -> new NotFoundException("Mục này không còn trong chuyến đi"));
        if (Boolean.TRUE.equals(r.unschedule())) i.schedule(null, null);
        else if (r.dayIndex() != null || r.slot() != null) {
            checkDay(t, r.dayIndex());
            i.schedule(r.dayIndex() != null ? r.dayIndex() : i.getDayIndex(), r.slot() != null ? r.slot() : i.getSlot());
        }
        if (Boolean.TRUE.equals(r.clearCost())) i.setCost(null, r.costBasis(), r.quantity());
        else if (r.estCostVnd() != null || r.costBasis() != null || r.quantity() != null) {
            i.setCost(r.estCostVnd() != null ? r.estCostVnd() : i.getEstCostVnd(), r.costBasis(), r.quantity());
        }
        if (r.note() != null) i.setNote(cleanText(r.note()));
        if (r.status() != null) i.setStatus(r.status());
        if (r.phone() != null) i.setPhone(cleanText(r.phone()));
        if (Boolean.TRUE.equals(r.clearBookingStatus())) i.setBookingStatus(null);
        else if (r.bookingStatus() != null) i.setBookingStatus(r.bookingStatus());
        if (r.bookingCode() != null) i.setBookingCode(cleanText(r.bookingCode()));
        if (r.ticketUrl() != null) i.setTicketUrl(cleanUrl(r.ticketUrl()));
        if (r.participantNames() != null) i.setParticipantNames(cleanParticipants(r.participantNames()));
        items.saveAndFlush(i);
        trips.markUpdated(t.getId(), clock.instant());
        return toView(t, items.findByTripIdOrderByDayIndexAscCreatedAtAsc(t.getId()), true);
    }

    @Transactional
    public TripView deleteItem(String token, String code, UUID itemId) {
        Trip t = requireEdit(token, code);
        TripItem i = items.findByIdAndTripId(itemId, t.getId())
                .orElseThrow(() -> new NotFoundException("Mục này không còn trong chuyến đi"));
        items.delete(i);
        items.flush();
        trips.markUpdated(t.getId(), clock.instant());
        return toView(t, items.findByTripIdOrderByDayIndexAscCreatedAtAsc(t.getId()), true);
    }

    /** Đưa cả lịch trình AI vào chuyến. replaceScheduled = xóa các mục đã xếp ngày trước đó. */
    @Transactional
    public TripView applyItinerary(String token, String code, ApplyItineraryRequest r) {
        Trip t = requireEdit(token, code);
        checkVersion(t, r.expectedVersion());
        List<TripItem> existing = items.findByTripIdOrderByDayIndexAscCreatedAtAsc(t.getId());
        if (r.replaceScheduled()) {
            items.deleteAll(existing.stream().filter(i -> i.getDayIndex() != null).toList());
        }
        long remaining = MAX_ITEMS - (r.replaceScheduled() ? existing.stream().filter(i -> i.getDayIndex() == null).count() : existing.size());
        if (r.items().size() > remaining) throw new IllegalArgumentException("Vượt quá " + MAX_ITEMS + " mục trong một chuyến");
        items.saveAll(r.items().stream().map(x -> toItem(t, x)).toList());
        if (r.plan() != null) {
            JsonNode merged = mergeLogisticsIntoPlan(t.getPlan(), r.plan());
            t.setPlan(merged, clock.instant());
        } else t.touch(clock.instant());
        return save(t);
    }

    /**
     * Nhân bản chuyến đi (không cần mã sửa): giữ điểm đến, khung ngày/buổi và danh sách TripItem
     * (đặt lại DONE/SKIPPED -> CONFIRMED, xóa added_by, bookingCode, ticketUrl, bookingStatus, participantNames).
     * Không copy thành viên, chi tiêu, bình chọn, đồ cần mang hay thông tin di chuyển/album riêng tư.
     */
    @Transactional
    public CreateTripResponse cloneTrip(String sourceToken, CloneTripRequest r) {
        Trip src = find(sourceToken);
        String newToken = randomToken(32);
        String newCode = String.format("%06d", random.nextInt(1_000_000));
        Instant now = clock.instant();
        String baseName = r != null && r.name() != null && !r.name().isBlank()
                ? r.name().strip()
                : "Bản sao · " + src.getName();
        if (baseName.length() > 120) baseName = baseName.substring(0, 120);
        LocalDate start = (r != null && r.startDate() != null) ? r.startDate() : src.getStartDate();

        Trip copy = trips.save(new Trip(baseName, src.getDestinationKey(), src.getDestinationName(), start,
                src.getNights(), src.getPeopleCount(), src.getBudgetLevel(), src.getStyles(),
                newToken, encoder.encode(newCode), now));

        List<TripItem> srcItems = items.findByTripIdOrderByDayIndexAscCreatedAtAsc(src.getId());
        List<TripItem> clonedItems = srcItems.stream().map(i -> {
            ItemStatus status = i.getStatus() == ItemStatus.OPTION ? ItemStatus.OPTION : ItemStatus.CONFIRMED;
            return new TripItem(copy.getId(), i.getItemType(), i.getPlaceId(), i.getName(), i.getLat(), i.getLon(),
                    i.getDayIndex(), i.getSlot(), i.getEstCostVnd(), i.getCostBasis(), i.getQuantity(), i.getNote(),
                    i.getSnapshot(), null, status, i.getPhone(), null, null, null, List.of(), now);
        }).toList();
        if (!clonedItems.isEmpty()) items.saveAll(clonedItems);

        return new CreateTripResponse(newToken, newCode, toView(copy, clonedItems, true));
    }

    /**
     * Gợi ý 3–5 điểm trong nhà / quán cafe gần nhất (~2 km) từ destination_cache.
     * Tuyệt đối 0 credit Geoapify (không gọi API ngoài).
     */
    @Transactional(readOnly = true)
    public List<IndoorAlternative> indoorAlternatives(String token, double lat, double lon, String excludePlaceId, double radiusKm) {
        Trip t = find(token);
        double maxKm = Math.max(0.5, Math.min(5.0, radiusKm));
        DestinationData data = cacheStore.find(t.getDestinationKey()).flatMap(cacheStore::read).orElse(null);
        if (data == null) return List.of();

        List<PlaceDto> pool = new ArrayList<>();
        pool.addAll(data.of(PlaceCategory.CAFE));
        pool.addAll(data.of(PlaceCategory.FOOD));
        for (PlaceDto p : data.of(PlaceCategory.SPOT)) {
            if (isIndoorSpot(p)) pool.add(p);
        }

        return pool.stream()
                .filter(p -> excludePlaceId == null || !excludePlaceId.equals(p.id()))
                .map(p -> new IndoorAlternative(p, Geo.round1(Geo.distanceKm(lat, lon, p.lat(), p.lon()))))
                .filter(a -> a.distanceKm() <= maxKm)
                .sorted(Comparator.comparingDouble(IndoorAlternative::distanceKm))
                .limit(5)
                .toList();
    }

    /** Lấy dự báo thời tiết cho các ngày của chuyến (Open-Meteo miễn phí, không gọi Geoapify). */
    @Transactional(readOnly = true)
    public List<WeatherDay> weather(String token) {
        Trip t = find(token);
        var cached = cacheStore.find(t.getDestinationKey());
        Double lat = cached.map(c -> c.getLat()).orElse(null);
        Double lon = cached.map(c -> c.getLon()).orElse(null);
        if (lat == null || lon == null) {
            var withCoords = items.findByTripIdOrderByDayIndexAscCreatedAtAsc(t.getId()).stream()
                    .filter(i -> i.getLat() != null && i.getLon() != null).findFirst();
            if (withCoords.isEmpty()) return List.of();
            lat = withCoords.get().getLat();
            lon = withCoords.get().getLon();
        }
        return weatherService.forecast(lat, lon, t.getStartDate(), t.getStartDate().plusDays(t.getNights()))
                .orElse(List.of());
    }

    @Transactional(readOnly = true)
    public TripView exportView(String token) {
        Trip t = find(token);
        return toView(t, items.findByTripIdOrderByDayIndexAscCreatedAtAsc(t.getId()), false);
    }

    /** Xóa chuyến không ai mở trong N ngày (mặc định 180) để database Free không đầy. */
    @Scheduled(cron = "0 0 4 * * *")
    @Transactional
    public void purgeInactive() {
        List<UUID> ids = trips.findInactive(clock.instant().minus(Duration.ofDays(props.trips().inactiveDays())));
        if (!ids.isEmpty()) {
            trips.deleteAllById(ids);
            log.info("Đã xóa {} chuyến đi không ai mở trong {} ngày", ids.size(), props.trips().inactiveDays());
        }
    }

    /** Cho các tính năng nhóm: tìm chuyến theo link (không cần mã). */
    @Transactional(readOnly = true)
    public Trip findTrip(String token) {
        return find(token);
    }

    /** Cho các tính năng nhóm: tìm chuyến và kiểm tra mã sửa (tính cả giới hạn số lần thử sai). */
    public Trip requireEditor(String token, String code) {
        return requireEdit(token, code);
    }

    // ---------- nội bộ ----------

    private Trip find(String token) {
        if (token == null || token.length() != 32) throw new NotFoundException("Không tìm thấy chuyến đi");
        return trips.findByShareToken(token).orElseThrow(() -> new NotFoundException("Không tìm thấy chuyến đi"));
    }

    Trip requireEdit(String token, String code) {
        Trip t = find(token);
        guard.checkNotBlocked(token);
        if (code == null || code.isBlank()) throw new ApiExceptions.Forbidden("Cần mã sửa để thay đổi chuyến đi này");
        if (!encoder.matches(code.trim(), t.getEditCodeHash())) {
            guard.recordFailure(token);
            throw new ApiExceptions.Forbidden("Mã sửa không đúng");
        }
        guard.recordSuccess(token);
        return t;
    }

    private static void checkVersion(Trip t, Long expected) {
        if (expected != null && expected != t.getVersion()) {
            throw new ApiExceptions.Conflict("Chuyến đi đã thay đổi");
        }
    }

    private static void checkDay(Trip t, Integer day) {
        if (day != null && day > t.getNights() + 1) {
            throw new IllegalArgumentException("Chuyến đi chỉ có " + (t.getNights() + 1) + " ngày");
        }
    }

    private TripItem toItem(Trip t, AddItemRequest r) {
        checkDay(t, r.dayIndex());
        CostBasis basis = r.costBasis() != null ? r.costBasis()
                : r.itemType() == ItemType.STAY ? CostBasis.PER_NIGHT
                : r.itemType() == ItemType.FOOD ? CostBasis.PER_PERSON : CostBasis.PER_GROUP;
        JsonNode snap = r.snapshot() != null && r.snapshot().toString().length() <= 20_000 ? r.snapshot() : null;
        return new TripItem(t.getId(), r.itemType(), r.placeId(), r.name().strip(), r.lat(), r.lon(), r.dayIndex(),
                r.slot(), r.estCostVnd(), basis, r.quantity() == null ? 1 : r.quantity(),
                cleanText(r.note()), snap, cleanText(r.addedBy()),
                r.status(), cleanText(r.phone()), r.bookingStatus(), cleanText(r.bookingCode()),
                cleanUrl(r.ticketUrl()), cleanParticipants(r.participantNames()), clock.instant());
    }

    private static String cleanText(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    /** Chỉ cho phép link ngoài http:// hoặc https:// có host hợp lệ. */
    static String cleanUrl(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.strip();
        try {
            URI uri = URI.create(s);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new IllegalArgumentException("Liên kết vé/đặt chỗ phải bắt đầu bằng http:// hoặc https://");
            }
            return s;
        } catch (IllegalArgumentException e) {
            if (e.getMessage() != null && e.getMessage().startsWith("Liên kết")) throw e;
            throw new IllegalArgumentException("Liên kết vé/đặt chỗ không hợp lệ");
        }
    }

    static List<String> cleanParticipants(List<String> raw) {
        if (raw == null || raw.isEmpty()) return List.of();
        Map<String, String> unique = new LinkedHashMap<>();
        for (String item : raw) {
            if (item == null || item.isBlank()) continue;
            String n = item.strip().replaceAll("\\s+", " ");
            if (n.length() > 40) n = n.substring(0, 40);
            unique.putIfAbsent(n.toLowerCase(Locale.ROOT), n);
            if (unique.size() >= 30) break;
        }
        return List.copyOf(unique.values());
    }

    private JsonNode mergeLogisticsIntoPlan(JsonNode existingPlan, JsonNode newPlan) {
        if (existingPlan == null || !existingPlan.isObject() || newPlan == null || !newPlan.isObject()) return newPlan;
        ObjectNode merged = ((ObjectNode) newPlan).deepCopy();
        if (existingPlan.has("transit") && !merged.has("transit")) merged.set("transit", existingPlan.get("transit"));
        if (existingPlan.has("albumUrl") && !merged.has("albumUrl")) merged.set("albumUrl", existingPlan.get("albumUrl"));
        return merged;
    }

    private static TransitInfo cleanTransit(TransitInfo t) {
        String mode = cleanText(t.mode());
        String carrier = cleanText(t.carrierOrCode());
        String meet = cleanText(t.meetTime());
        String pickup = cleanText(t.pickupPoint());
        String note = cleanText(t.note());
        if (mode == null && carrier == null && meet == null && pickup == null && note == null) return null;
        return new TransitInfo(mode, carrier, meet, pickup, note);
    }

    private static boolean isIndoorSpot(PlaceDto p) {
        if (p.subCategory() == null) return false;
        String s = p.subCategory().toLowerCase(Locale.ROOT);
        return s.contains("museum") || s.contains("gallery") || s.contains("mall") || s.contains("cinema")
                || s.contains("theatre") || s.contains("theater") || s.contains("indoor") || s.contains("pagoda")
                || s.contains("temple") || s.contains("church") || s.contains("market") || s.contains("aquarium")
                || s.contains("library");
    }

    private TripView save(Trip t) {
        Trip saved = trips.saveAndFlush(t);     // flush để version mới có ngay trong phản hồi
        return toView(saved, items.findByTripIdOrderByDayIndexAscCreatedAtAsc(saved.getId()), true);
    }

    static TripView toView(Trip t, List<TripItem> list, boolean canEdit) {
        int people = t.getPeopleCount(), nights = t.getNights();
        List<TripItemView> views = list.stream().map(i -> new TripItemView(i.getId(), i.getItemType(), i.getPlaceId(),
                i.getName(), i.getLat(), i.getLon(), i.getDayIndex(), i.getSlot(), i.getEstCostVnd(), i.getCostBasis(),
                i.getQuantity(), CostCalculator.lineTotal(i, people, nights), i.getNote(), i.getSnapshot(),
                i.getAddedBy(), i.getStatus(), i.getPhone(), i.getBookingStatus(), i.getBookingCode(),
                i.getTicketUrl(), i.getParticipantList(), i.getCreatedAt())).toList();
        return new TripView(t.getShareToken(), t.getName(), t.getDestinationKey(), t.getDestinationName(),
                t.getStartDate(), nights, people, t.getBudgetLevel(), parseStyles(t.getStyles()), t.getVersion(),
                canEdit, views, CostCalculator.compute(list, people, nights), t.getPlan(), t.getUpdatedAt());
    }

    public static Set<TravelStyle> parseStyles(String csv) {
        if (csv == null || csv.isBlank()) return Set.of();
        EnumSet<TravelStyle> set = EnumSet.noneOf(TravelStyle.class);
        Arrays.stream(csv.split(",")).forEach(s -> {
            try {
                set.add(TravelStyle.valueOf(s.trim()));
            } catch (IllegalArgumentException ignored) {
                // phong cách đã bỏ: bỏ qua
            }
        });
        return set;
    }

    private String randomToken(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return sb.toString();
    }
}
