package com.travelplanner.tiktok;

import com.travelplanner.tiktok.TikTokDtos.ResolveRequest;
import com.travelplanner.tiktok.TikTokDtos.ResolveResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tiktok")
public class TikTokController {

    private final TikTokService service;

    public TikTokController(TikTokService service) {
        this.service = service;
    }

    /** Đọc link video TikTok, trả về các địa điểm nhắc tới (khớp với dữ liệu điểm đến nếu được). */
    @PostMapping("/resolve")
    public ResolveResponse resolve(@Valid @RequestBody ResolveRequest r) {
        return service.resolve(r);
    }
}
