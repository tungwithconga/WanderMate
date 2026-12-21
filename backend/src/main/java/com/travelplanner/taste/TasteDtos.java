package com.travelplanner.taste;

import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.destination.dto.TravelStyle;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Set;

/** DTO của phần hỏi gu du lịch. */
public final class TasteDtos {

    private TasteDtos() {
    }

    /** Một lượt hỏi – đáp. Câu trả lời có thể là lựa chọn hoặc chữ người dùng tự gõ. */
    public record Turn(
            @NotBlank @Size(max = 200) String question,
            @NotBlank(message = "Hãy trả lời câu hỏi") @Size(max = 300, message = "Câu trả lời tối đa 300 ký tự") String answer
    ) {}

    public record ChatRequest(@NotNull @Size(max = 6) List<@Valid Turn> answers) {}

    /** @param multi cho chọn nhiều đáp án */
    public record Question(String text, List<String> options, boolean multi) {}

    /**
     * Gu du lịch tóm tắt từ câu trả lời của người dùng (không suy diễn thêm).
     *
     * @param summary    1–2 câu mô tả gu, dùng đưa vào prompt lịch trình
     * @param budgetHint mức ngân sách gợi ý, null nếu người dùng không nói
     */
    public record Profile(String summary, Set<TravelStyle> styles, BudgetLevel budgetHint, String pace,
                          List<String> likes, List<String> avoid) {}

    /** done = false: hỏi tiếp {@code next}; done = true: đã có {@code profile}. */
    public record ChatResponse(boolean done, Question next, Profile profile, boolean aiUsed, String warning) {}
}
