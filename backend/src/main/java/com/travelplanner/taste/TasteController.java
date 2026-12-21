package com.travelplanner.taste;

import com.travelplanner.taste.TasteDtos.ChatRequest;
import com.travelplanner.taste.TasteDtos.ChatResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Hỏi gu du lịch: gửi các câu đã trả lời, nhận câu hỏi tiếp theo hoặc hồ sơ gu. */
@RestController
@RequestMapping("/api/taste")
public class TasteController {

    private final TasteService service;

    public TasteController(TasteService service) {
        this.service = service;
    }

    @PostMapping("/chat")
    public ChatResponse chat(@Valid @RequestBody ChatRequest r) {
        return service.chat(r.answers());
    }
}
