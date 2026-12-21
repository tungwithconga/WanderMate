package com.travelplanner.taste;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.ai.AiJson;
import com.travelplanner.ai.GeminiJsonClient;
import com.travelplanner.common.Texts;
import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.TravelStyle;
import com.travelplanner.taste.TasteDtos.ChatResponse;
import com.travelplanner.taste.TasteDtos.Profile;
import com.travelplanner.taste.TasteDtos.Question;
import com.travelplanner.taste.TasteDtos.Turn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Hỏi người dùng vài câu để tìm ra gu du lịch.
 * Câu đầu cố định; các câu sau do AI chọn dựa trên câu trả lời trước. Không có AI (hoặc AI lỗi)
 * thì dùng bộ câu hỏi cố định và tóm tắt theo quy tắc. Hồ sơ chỉ ghi lại điều người dùng đã nói.
 */
@Service
public class TasteService {

    private static final Logger log = LoggerFactory.getLogger(TasteService.class);

    /** Tối đa số câu hỏi trước khi bắt buộc tóm tắt. */
    static final int MAX_QUESTIONS = 5;

    static final List<Question> FIXED = List.of(
            new Question("Chuyến này bạn đi cùng ai?",
                    List.of("Hội bạn thân", "Gia đình có trẻ nhỏ", "Gia đình có người lớn tuổi", "Người yêu", "Đồng nghiệp"), false),
            new Question("Nhịp chuyến đi bạn thích thế nào?",
                    List.of("Thong thả, nghỉ nhiều", "Vừa phải", "Đi được càng nhiều nơi càng tốt"), false),
            new Question("Điều gì quan trọng nhất với nhóm?",
                    List.of("Ăn ngon, đặc sản", "Cảnh đẹp, chụp ảnh", "Nghỉ ngơi, thư giãn", "Khám phá, trải nghiệm mới", "Săn mây, ngắm bình minh"), true),
            new Question("Ngân sách mỗi người cho cả chuyến (chưa tính vé máy bay, tàu xe)?",
                    List.of("Dưới 2 triệu", "Từ 2 đến 5 triệu", "Trên 5 triệu"), false),
            new Question("Có điều gì nhóm muốn tránh không?",
                    List.of("Leo dốc, đi bộ nhiều", "Chỗ quá đông người", "Đồ ăn cay", "Di chuyển xa trong ngày", "Không có gì"), true));

    private static final String SYSTEM = """
            Bạn là trợ lý du lịch người Việt, hỏi ngắn gọn, thân thiện để hiểu gu du lịch của một nhóm.
            Mỗi lần chỉ hỏi MỘT câu, kèm 2–5 lựa chọn ngắn. Không hỏi lại điều đã biết.
            Không hỏi thông tin cá nhân nhạy cảm (sức khỏe, tôn giáo, thu nhập chính xác, địa chỉ nhà).
            Khi tóm tắt, chỉ ghi điều người dùng đã trả lời, không suy diễn thêm. Viết tiếng Việt.""";

    private final AiJson ai;
    private final ObjectMapper mapper;

    public TasteService(AiJson ai, ObjectMapper mapper) {
        this.ai = ai;
        this.mapper = mapper;
    }

    public ChatResponse chat(List<Turn> answers) {
        List<Turn> turns = answers == null ? List.of() : answers;
        if (turns.isEmpty()) return new ChatResponse(false, FIXED.get(0), null, false, null);
        boolean mustFinish = turns.size() >= MAX_QUESTIONS;
        if (ai.enabled()) {
            try {
                return fromAi(turns, mustFinish);
            } catch (AiJson.AiUnavailableException e) {
                log.warn("Hỏi gu: {}", e.getMessage());
                return fallback(turns, e.isQuota() ? "AI đang hết lượt, chuyển sang bộ câu hỏi có sẵn." : "AI chưa trả lời được, chuyển sang bộ câu hỏi có sẵn.");
            } catch (Exception e) {
                log.warn("Hỏi gu: AI trả dữ liệu lạ: {}", e.getMessage());
                return fallback(turns, "AI chưa trả lời được, chuyển sang bộ câu hỏi có sẵn.");
            }
        }
        return fallback(turns, null);
    }

    // ---------- AI ----------

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AiQuestion(String text, List<String> options, Boolean multi) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AiProfile(String summary, List<String> styles, String budget, String pace, List<String> likes, List<String> avoid) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AiReply(Boolean done, AiQuestion question, AiProfile profile) {}

    private ChatResponse fromAi(List<Turn> turns, boolean mustFinish) throws Exception {
        StringBuilder qa = new StringBuilder();
        for (int i = 0; i < turns.size(); i++) {
            qa.append(i + 1).append(". Hỏi: ").append(turns.get(i).question()).append("\n   Đáp: ").append(turns.get(i).answer()).append('\n');
        }
        String prompt = """
                Các câu đã hỏi và câu trả lời của người dùng:
                %s
                %s
                Nếu hỏi tiếp: done = false và điền question. Nếu đã đủ: done = true và điền profile.
                profile.styles chỉ gồm các giá trị NGHI_DUONG, KHAM_PHA, AM_THUC, SAN_MAY phù hợp với câu trả lời.
                profile.budget là TIET_KIEM, TRUNG_BINH, CAO_CAP hoặc chuỗi rỗng nếu người dùng không nói về tiền.
                profile.summary 1–2 câu, bắt đầu bằng "Nhóm".
                """.formatted(qa, mustFinish
                ? "Đã hỏi đủ. BẮT BUỘC tóm tắt ngay (done = true)."
                : "Bạn có thể hỏi thêm tối đa " + (MAX_QUESTIONS - turns.size()) + " câu về: nhịp đi, sở thích ăn uống, hoạt động, chỗ ở, điều muốn tránh, ngân sách. Đủ thông tin thì tóm tắt luôn.");
        AiReply r = mapper.readValue(GeminiJsonClient.jsonObject(ai.generate(SYSTEM, prompt, schema(), 0.5)), AiReply.class);
        boolean done = mustFinish || Boolean.TRUE.equals(r.done());
        if (!done) {
            Question q = clean(r.question());
            if (q != null) return new ChatResponse(false, q, null, true, null);
            done = true;                     // AI không đưa câu hỏi hợp lệ: tóm tắt luôn
        }
        Profile p = r.profile() == null ? null : toProfile(r.profile());
        if (p == null) return new ChatResponse(true, null, ruleProfile(turns), false, null);
        return new ChatResponse(true, null, p, true, null);
    }

    static Map<String, Object> schema() {
        Map<String, Object> str = Map.of("type", "string");
        Map<String, Object> strList = Map.of("type", "array", "items", str);
        Map<String, Object> question = Map.of("type", "object",
                "properties", Map.of("text", str, "options", strList, "multi", Map.of("type", "boolean")),
                "required", List.of("text", "options", "multi"));
        Map<String, Object> profile = Map.of("type", "object",
                "properties", Map.of(
                        "summary", str,
                        "styles", Map.of("type", "array", "items", Map.of("type", "string", "enum", List.of("NGHI_DUONG", "KHAM_PHA", "AM_THUC", "SAN_MAY"))),
                        "budget", str, "pace", str, "likes", strList, "avoid", strList),
                "required", List.of("summary", "styles"));
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("done", Map.of("type", "boolean"));
        props.put("question", question);
        props.put("profile", profile);
        return Map.of("type", "object", "properties", props, "required", List.of("done"));
    }

    static Question clean(AiQuestion q) {
        if (q == null || q.text() == null || q.text().isBlank() || q.options() == null) return null;
        List<String> opts = q.options().stream().filter(o -> o != null && !o.isBlank())
                .map(o -> cut(o.strip(), 60)).distinct().limit(5).toList();
        if (opts.size() < 2) return null;
        return new Question(cut(q.text().strip(), 160), opts, Boolean.TRUE.equals(q.multi()));
    }

    static Profile toProfile(AiProfile p) {
        if (p.summary() == null || p.summary().isBlank()) return null;
        EnumSet<TravelStyle> styles = EnumSet.noneOf(TravelStyle.class);
        if (p.styles() != null) {
            for (String s : p.styles()) {
                try {
                    styles.add(TravelStyle.valueOf(s));
                } catch (IllegalArgumentException | NullPointerException ignored) {
                    // giá trị lạ: bỏ
                }
            }
        }
        BudgetLevel budget = null;
        try {
            if (p.budget() != null && !p.budget().isBlank()) budget = BudgetLevel.valueOf(p.budget().trim());
        } catch (IllegalArgumentException ignored) {
            // không rõ ngân sách
        }
        return new Profile(cut(p.summary().strip(), 300), Set.copyOf(styles), budget,
                p.pace() == null || p.pace().isBlank() ? null : cut(p.pace().strip(), 60),
                shortList(p.likes()), shortList(p.avoid()));
    }

    // ---------- Dự phòng theo quy tắc ----------

    ChatResponse fallback(List<Turn> turns, String warning) {
        // Hỏi lần lượt các câu cố định chưa hỏi; đủ số câu thì tóm tắt
        if (turns.size() < MAX_QUESTIONS) {
            for (Question q : FIXED) {
                boolean asked = turns.stream().anyMatch(t -> t.question().equals(q.text()));
                if (!asked) return new ChatResponse(false, q, null, false, warning);
            }
        }
        return new ChatResponse(true, null, ruleProfile(turns), false, warning);
    }

    static Profile ruleProfile(List<Turn> turns) {
        EnumSet<TravelStyle> styles = EnumSet.noneOf(TravelStyle.class);
        BudgetLevel budget = null;
        String pace = null, with = null;
        List<String> likes = new ArrayList<>(), avoid = new ArrayList<>();
        for (Turn t : turns) {
            String q = Texts.fold(t.question()), a = Texts.fold(t.answer());
            List<String> parts = Arrays.stream(t.answer().split("[,;]")).map(String::strip).filter(x -> !x.isEmpty()).toList();
            if (a.contains("an ngon") || a.contains("dac san") || a.contains("am thuc")) styles.add(TravelStyle.AM_THUC);
            if (a.contains("nghi ngoi") || a.contains("thu gian") || a.contains("nghi duong") || a.contains("thong tha")) styles.add(TravelStyle.NGHI_DUONG);
            if (a.contains("kham pha") || a.contains("trai nghiem") || a.contains("cang nhieu noi")) styles.add(TravelStyle.KHAM_PHA);
            if (a.contains("san may") || a.contains("binh minh")) styles.add(TravelStyle.SAN_MAY);
            if (q.contains("ngan sach")) {
                if (a.contains("duoi")) budget = BudgetLevel.TIET_KIEM;
                else if (a.contains("tren")) budget = BudgetLevel.CAO_CAP;
                else budget = BudgetLevel.TRUNG_BINH;
            } else if (q.contains("nhip")) pace = cut(t.answer(), 60);
            else if (q.contains("tranh")) {
                if (!a.contains("khong co gi")) avoid.addAll(parts);
            } else if (q.contains("di cung ai")) with = t.answer();
            else likes.addAll(parts);
        }
        StringBuilder sum = new StringBuilder("Nhóm");
        if (with != null) sum.append(" (").append(with.toLowerCase()).append(")");
        sum.append(styles.isEmpty() ? " chưa chọn phong cách cụ thể" : " thích " + String.join(", ",
                styles.stream().map(s -> s.label().toLowerCase()).toList()));
        if (pace != null) sum.append(", nhịp ").append(pace.toLowerCase());
        if (!avoid.isEmpty()) sum.append("; muốn tránh: ").append(String.join(", ", avoid).toLowerCase());
        sum.append('.');
        return new Profile(cut(sum.toString(), 300), Set.copyOf(styles), budget, pace, shortList(likes), shortList(avoid));
    }

    private static List<String> shortList(List<String> in) {
        if (in == null) return List.of();
        return in.stream().filter(s -> s != null && !s.isBlank()).map(s -> cut(s.strip(), 60)).distinct().limit(6).toList();
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
