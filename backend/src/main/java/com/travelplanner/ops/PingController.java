package com.travelplanner.ops;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * GitHub Action gọi vài ngày một lần để Supabase Free không tự tạm dừng vì "ít hoạt động".
 * Chạy một truy vấn thật trên database.
 */
@RestController
@RequestMapping("/api")
public class PingController {

    private final JdbcTemplate jdbc;

    public PingController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Kiểm tra máy chủ đã thức chưa (không đụng database). Frontend gọi khi mở app. */
    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP");
    }

    @GetMapping("/ping")
    public Map<String, Object> ping() {
        Integer one = jdbc.queryForObject("select 1", Integer.class);
        return Map.of("ok", one != null && one == 1);
    }
}
