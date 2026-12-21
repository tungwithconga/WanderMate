package com.travelplanner.trip.controller;

import com.travelplanner.config.AppProperties;
import com.travelplanner.trip.dto.TripDtos.TripView;
import com.travelplanner.trip.service.TripService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

import java.time.format.DateTimeFormatter;

/**
 * Trang chia sẻ có thẻ Open Graph để gửi Zalo/Messenger hiện đẹp. Frontend tĩnh (Vercel) không tự tạo được
 * thẻ này cho từng chuyến, nên link chia sẻ trỏ về backend /s/{token}, trang này chuyển tiếp sang frontend.
 * Không bao giờ chứa mã sửa.
 */
@RestController
public class SharePageController {

    private final TripService trips;
    private final AppProperties props;

    public SharePageController(TripService trips, AppProperties props) {
        this.trips = trips;
        this.props = props;
    }

    @GetMapping(value = "/s/{token}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> share(@PathVariable String token) {
        TripView t = trips.exportView(token);
        String target = props.frontendUrl().replaceAll("/+$", "") + "/t/" + HtmlUtils.htmlEscape(t.shareToken());
        String title = HtmlUtils.htmlEscape(t.name());
        String desc = HtmlUtils.htmlEscape(String.format("%s · từ %s · %d đêm · %d người",
                t.destinationName(), t.startDate().format(DateTimeFormatter.ofPattern("d/M/yyyy")), t.nights(), t.people()));
        String html = """
                <!DOCTYPE html><html lang="vi"><head><meta charset="utf-8">
                <title>%s</title>
                <meta property="og:type" content="website">
                <meta property="og:title" content="%s">
                <meta property="og:description" content="%s">
                <meta property="og:url" content="%s">
                <meta name="robots" content="noindex">
                <meta http-equiv="refresh" content="0;url=%s">
                </head><body><p><a href="%s">Mở chuyến đi %s</a></p>
                <script>location.replace(%s)</script></body></html>
                """.formatted(title, title, desc, target, target, target, title, "\"" + target.replace("\"", "") + "\"");
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(html);
    }
}
