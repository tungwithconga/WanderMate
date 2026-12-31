package com.travelplanner.group;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.ai.AiJson;
import com.travelplanner.ai.GeminiJsonClient;
import com.travelplanner.common.NotFoundException;
import com.travelplanner.destination.dto.TravelStyle;
import com.travelplanner.group.GroupDtos.AddChecklistRequest;
import com.travelplanner.group.GroupDtos.AddExpenseRequest;
import com.travelplanner.group.GroupDtos.ChecklistSuggestion;
import com.travelplanner.group.GroupDtos.ChecklistView;
import com.travelplanner.group.GroupDtos.ExpenseView;
import com.travelplanner.group.GroupDtos.GroupView;
import com.travelplanner.group.GroupDtos.MemberView;
import com.travelplanner.group.GroupDtos.UpdateChecklistRequest;
import com.travelplanner.trip.entity.Trip;
import com.travelplanner.trip.repository.TripItemRepository;
import com.travelplanner.trip.service.TripService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tính năng nhóm của một chuyến đi: thành viên, ai trả – ai nợ, bình chọn, đồ cần mang.
 * Ai có link thì xem; thêm, sửa, xóa, bình chọn cần mã sửa như các thao tác khác của chuyến đi.
 */
@Service
public class GroupService {

    private static final Logger log = LoggerFactory.getLogger(GroupService.class);
    static final int MAX_MEMBERS = 30, MAX_EXPENSES = 300, MAX_CHECKLIST = 100;

    private final TripService trips;
    private final TripItemRepository items;
    private final MemberRepository members;
    private final ExpenseRepository expenses;
    private final VoteRepository votes;
    private final ChecklistRepository checklist;
    private final AiJson ai;
    private final ObjectMapper mapper;
    private final Clock clock;

    public GroupService(TripService trips, TripItemRepository items, MemberRepository members, ExpenseRepository expenses,
                        VoteRepository votes, ChecklistRepository checklist, AiJson ai, ObjectMapper mapper, Clock clock) {
        this.trips = trips;
        this.items = items;
        this.members = members;
        this.expenses = expenses;
        this.votes = votes;
        this.checklist = checklist;
        this.ai = ai;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public GroupView view(String token) {
        return toView(trips.findTrip(token).getId());
    }

    // ---------- Thành viên ----------

    @Transactional
    public GroupView addMember(String token, String code, String rawName) {
        Trip t = trips.requireEditor(token, code);
        String name = cleanName(rawName);
        List<TripMember> list = members.findByTripIdOrderByCreatedAtAsc(t.getId());
        if (list.size() >= MAX_MEMBERS) throw new IllegalArgumentException("Tối đa " + MAX_MEMBERS + " thành viên");
        if (list.stream().anyMatch(m -> m.getName().equalsIgnoreCase(name))) {
            throw new IllegalArgumentException("Đã có thành viên tên \"" + name + "\"");
        }
        members.save(new TripMember(t.getId(), name, clock.instant()));
        return toView(t.getId());
    }

    @Transactional
    public GroupView removeMember(String token, String code, UUID memberId) {
        Trip t = trips.requireEditor(token, code);
        TripMember m = members.findByIdAndTripId(memberId, t.getId())
                .orElseThrow(() -> new NotFoundException("Không còn thành viên này"));
        boolean used = expenses.findByTripIdOrderByCreatedAtAsc(t.getId()).stream()
                .anyMatch(e -> e.getPaidBy().equalsIgnoreCase(m.getName())
                        || e.getSplit().stream().anyMatch(s -> s.equalsIgnoreCase(m.getName())));
        if (used) throw new IllegalArgumentException(m.getName() + " đang có trong các khoản chi, hãy xóa các khoản đó trước");
        members.delete(m);
        return toView(t.getId());
    }

    // ---------- Ai trả – ai nợ ----------

    @Transactional
    public GroupView addExpense(String token, String code, AddExpenseRequest r) {
        Trip t = trips.requireEditor(token, code);
        if (expenses.countByTripId(t.getId()) >= MAX_EXPENSES) throw new IllegalArgumentException("Tối đa " + MAX_EXPENSES + " khoản chi");
        List<String> names = members.findByTripIdOrderByCreatedAtAsc(t.getId()).stream().map(TripMember::getName).toList();
        if (names.isEmpty()) throw new IllegalArgumentException("Hãy thêm thành viên trước khi ghi khoản chi");
        ExpenseType type = r.expenseType() == null ? ExpenseType.EXPENSE : r.expenseType();
        if (r.tripItemId() != null && items.findByIdAndTripId(r.tripItemId(), t.getId()).isEmpty()) {
            throw new NotFoundException("Mục lịch trình không tồn tại trong chuyến đi");
        }
        String payer = match(names, r.paidBy());
        List<String> split;
        UUID tripItemId = r.tripItemId();
        if (type == ExpenseType.SETTLEMENT) {
            if (r.splitAmong() == null || r.splitAmong().size() != 1) {
                throw new IllegalArgumentException("Khoản chuyển tiền phải chọn đúng một người nhận");
            }
            String receiver = match(names, r.splitAmong().get(0));
            if (payer.equalsIgnoreCase(receiver)) {
                throw new IllegalArgumentException("Người chuyển và người nhận không được trùng nhau");
            }
            split = List.of(receiver);
            tripItemId = null;
        } else if (type == ExpenseType.FUND_CONTRIBUTION) {
            String holder = (r.splitAmong() == null || r.splitAmong().isEmpty())
                    ? names.get(0)
                    : match(names, r.splitAmong().get(0));
            split = List.of(holder);
        } else if (r.splitAmong() == null || r.splitAmong().isEmpty()) {
            split = names;
        } else {
            Set<String> set = new LinkedHashSet<>();
            for (String s : r.splitAmong()) set.add(match(names, s));
            split = List.copyOf(set);
        }
        expenses.save(new TripExpense(t.getId(), r.title().strip(), r.amountVnd(), payer, split, type, tripItemId, clock.instant()));
        return toView(t.getId());
    }

    @Transactional
    public GroupView removeExpense(String token, String code, UUID expenseId) {
        Trip t = trips.requireEditor(token, code);
        expenses.delete(expenses.findByIdAndTripId(expenseId, t.getId())
                .orElseThrow(() -> new NotFoundException("Khoản chi này không còn")));
        return toView(t.getId());
    }

    // ---------- Bình chọn ----------

    /** Bấm lần nữa để bỏ thích. */
    @Transactional
    public GroupView toggleVote(String token, String code, UUID itemId, String voter) {
        Trip t = trips.requireEditor(token, code);
        items.findByIdAndTripId(itemId, t.getId()).orElseThrow(() -> new NotFoundException("Mục này không còn trong chuyến đi"));
        String name = cleanName(voter);
        votes.findByItemIdAndVoterIgnoreCase(itemId, name).ifPresentOrElse(votes::delete,
                () -> votes.save(new TripVote(itemId, t.getId(), name, clock.instant())));
        return toView(t.getId());
    }

    // ---------- Đồ cần mang ----------

    @Transactional
    public GroupView addChecklist(String token, String code, AddChecklistRequest r) {
        Trip t = trips.requireEditor(token, code);
        if (checklist.countByTripId(t.getId()) >= MAX_CHECKLIST) throw new IllegalArgumentException("Tối đa " + MAX_CHECKLIST + " mục cần mang");
        String who = r.assignee() == null || r.assignee().isBlank() ? null : cleanName(r.assignee());
        checklist.save(new ChecklistItem(t.getId(), r.text().strip(), who, clock.instant()));
        return toView(t.getId());
    }

    @Transactional
    public GroupView updateChecklist(String token, String code, UUID id, UpdateChecklistRequest r) {
        Trip t = trips.requireEditor(token, code);
        ChecklistItem c = checklist.findByIdAndTripId(id, t.getId()).orElseThrow(() -> new NotFoundException("Mục này không còn"));
        if (r.done() != null) c.setDone(r.done());
        if (r.assignee() != null) c.setAssignee(r.assignee().isBlank() ? null : cleanName(r.assignee()));
        checklist.save(c);
        return toView(t.getId());
    }

    @Transactional
    public GroupView removeChecklist(String token, String code, UUID id) {
        Trip t = trips.requireEditor(token, code);
        checklist.delete(checklist.findByIdAndTripId(id, t.getId()).orElseThrow(() -> new NotFoundException("Mục này không còn")));
        return toView(t.getId());
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AiList(List<String> items) {}

    /** Gợi ý đồ cần mang (chưa lưu): AI nếu có, không thì theo phong cách và tháng đi. */
    public ChecklistSuggestion suggestChecklist(String token, String code) {
        Trip t = trips.requireEditor(token, code);
        Set<TravelStyle> styles = TripService.parseStyles(t.getStyles());
        Set<String> existing = new LinkedHashSet<>();
        checklist.findByTripIdOrderByCreatedAtAsc(t.getId()).forEach(c -> existing.add(c.getText().toLowerCase(Locale.ROOT)));
        String warning = null;
        if (ai.enabled()) {
            try {
                String prompt = """
                        Chuyến đi %s, bắt đầu %s, %d đêm, nhóm %d người. Phong cách: %s.
                        Liệt kê 10–15 món đồ hoặc việc cần chuẩn bị, ngắn gọn (mỗi mục dưới 8 chữ), hợp thời tiết
                        thường gặp ở nơi đó vào tháng này. Không lặp các mục đã có: %s""".formatted(
                        t.getDestinationName(), t.getStartDate(), t.getNights(), t.getPeopleCount(),
                        styles.isEmpty() ? "không chọn" : String.join(", ", styles.stream().map(TravelStyle::label).toList()),
                        existing.isEmpty() ? "(chưa có)" : String.join("; ", existing));
                Map<String, Object> schema = Map.of("type", "object",
                        "properties", Map.of("items", Map.of("type", "array", "items", Map.of("type", "string"))),
                        "required", List.of("items"));
                AiList r = mapper.readValue(GeminiJsonClient.jsonObject(ai.generate(
                        "Bạn là trợ lý du lịch người Việt, gợi ý thực tế, ngắn gọn.", prompt, schema, 0.4)), AiList.class);
                List<String> out = clean(r.items(), existing);
                if (!out.isEmpty()) return new ChecklistSuggestion(out, true, null);
            } catch (AiJson.AiUnavailableException e) {
                warning = e.isQuota() ? "AI đang hết lượt, dùng danh sách gợi ý có sẵn." : "AI chưa trả lời được, dùng danh sách gợi ý có sẵn.";
            } catch (Exception e) {
                log.warn("Gợi ý đồ cần mang: {}", e.getMessage());
                warning = "AI chưa trả lời được, dùng danh sách gợi ý có sẵn.";
            }
        }
        return new ChecklistSuggestion(clean(ruleChecklist(styles, t.getStartDate().getMonthValue(), t.getNights()), existing), false, warning);
    }

    static List<String> ruleChecklist(Set<TravelStyle> styles, int month, int nights) {
        List<String> l = new ArrayList<>(List.of("CCCD / giấy tờ tùy thân", "Sạc dự phòng và cáp sạc", "Thuốc cá nhân, băng cá nhân",
                "Quần áo cho " + (nights + 1) + " ngày", "Bàn chải, đồ vệ sinh cá nhân", "Tiền mặt lẻ", "Kem chống nắng"));
        if (month >= 5 && month <= 10) l.add("Áo mưa hoặc ô gấp");
        if (month == 12 || month <= 2) l.add("Áo khoác ấm");
        if (styles.contains(TravelStyle.SAN_MAY)) l.addAll(List.of("Áo khoác gió, khăn quàng", "Đèn pin đi sớm", "Giày bám đường"));
        if (styles.contains(TravelStyle.NGHI_DUONG)) l.addAll(List.of("Đồ bơi", "Kính râm, mũ rộng vành"));
        if (styles.contains(TravelStyle.KHAM_PHA)) l.addAll(List.of("Giày thể thao", "Ba lô nhỏ đi trong ngày", "Bình nước cá nhân"));
        if (styles.contains(TravelStyle.AM_THUC)) l.add("Thuốc tiêu hóa");
        return l;
    }

    private static List<String> clean(List<String> in, Set<String> existing) {
        if (in == null) return List.of();
        Set<String> seen = new LinkedHashSet<>(existing);
        List<String> out = new ArrayList<>();
        for (String s : in) {
            if (s == null || s.isBlank()) continue;
            String v = s.strip();
            if (v.length() > 120) v = v.substring(0, 120);
            if (seen.add(v.toLowerCase(Locale.ROOT))) out.add(v);
            if (out.size() >= 20) break;
        }
        return out;
    }

    // ---------- nội bộ ----------

    GroupView toView(UUID tripId) {
        List<TripMember> ms = members.findByTripIdOrderByCreatedAtAsc(tripId);
        List<TripExpense> es = expenses.findByTripIdOrderByCreatedAtAsc(tripId);
        Settlement.Result s = Settlement.compute(ms.stream().map(TripMember::getName).toList(),
                es.stream().map(e -> new Settlement.Expense(e.getAmountVnd(), e.getPaidBy(), e.getSplit(), e.getExpenseType())).toList());
        Map<UUID, List<String>> vs = new LinkedHashMap<>();
        for (TripVote v : votes.findByTripIdOrderByCreatedAtAsc(tripId)) {
            vs.computeIfAbsent(v.getItemId(), k -> new ArrayList<>()).add(v.getVoter());
        }
        return new GroupView(
                ms.stream().map(m -> new MemberView(m.getId(), m.getName())).toList(),
                es.stream().map(e -> new ExpenseView(e.getId(), e.getTitle(), e.getAmountVnd(), e.getPaidBy(), e.getSplit(),
                        e.getExpenseType(), e.getTripItemId(), e.getCreatedAt())).toList(),
                s.total(), s.fund(), s.balances(), s.transfers(), vs,
                checklist.findByTripIdOrderByCreatedAtAsc(tripId).stream()
                        .map(c -> new ChecklistView(c.getId(), c.getText(), c.getAssignee(), c.isDone())).toList());
    }

    static String cleanName(String raw) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException("Thiếu tên");
        String n = raw.strip().replaceAll("\\s+", " ");
        if (n.length() > 40) throw new IllegalArgumentException("Tên tối đa 40 ký tự");
        return n;
    }

    /** Tên phải là thành viên đã có (không phân biệt hoa thường); trả về đúng cách viết đã lưu. */
    static String match(List<String> names, String raw) {
        String n = cleanName(raw);
        return names.stream().filter(x -> x.equalsIgnoreCase(n)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("\"" + n + "\" chưa có trong danh sách thành viên"));
    }
}
