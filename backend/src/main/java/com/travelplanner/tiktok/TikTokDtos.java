package com.travelplanner.tiktok;

import com.travelplanner.destination.dto.PlaceDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class TikTokDtos {

    private TikTokDtos() {
    }

    /** names: tên địa điểm người dùng tự gõ (bỏ qua bước AI đọc caption). */
    public record ResolveRequest(
            @NotBlank(message = "Dán link video TikTok") @Size(max = 500) String url,
            @NotBlank(message = "Thiếu điểm đến") @Size(max = 300) String destinationKey,
            @Size(max = 5) List<@NotBlank @Size(max = 120) String> names
    ) {}

    /** match: địa điểm khớp trong dữ liệu điểm đến (null nếu không khớp, khi đó chỉ có link tìm trên bản đồ). */
    public record Candidate(String name, PlaceDto match, String mapsUrl) {}

    public record ResolveResponse(String caption, String author, String thumbnailUrl, List<Candidate> candidates,
                                  boolean aiUsed, String warning) {}
}
