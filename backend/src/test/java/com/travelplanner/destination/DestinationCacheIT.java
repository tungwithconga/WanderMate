package com.travelplanner.destination;

import com.travelplanner.destination.dto.DestinationData;
import com.travelplanner.destination.dto.PlaceCategory;
import com.travelplanner.destination.dto.PlaceDto;
import com.travelplanner.destination.service.DestinationCacheStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Chạy Flyway trên PostgreSQL thật và kiểm tra cột jsonb đọc/ghi được. Cần Docker; không có Docker thì bỏ qua. */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class DestinationCacheIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    DestinationCacheStore store;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void payloadRoundTripsThroughJsonb() {
        PlaceDto p = new PlaceDto("p1", "Hồ Xuân Hương", PlaceCategory.SPOT, "tourism.sights", 11.94, 108.44,
                "Đà Lạt", 0.5, null, null, null, null, List.of(), "Q1", "geoapify");
        DestinationData data = new DestinationData(DestinationData.SCHEMA_VERSION, "k1", "Đà Lạt", 11.94, 108.45,
                Map.of(PlaceCategory.SPOT, List.of(p)), null, false, Instant.now());

        store.upsert(data, Instant.now());
        store.upsert(data, Instant.now());   // lần hai là cập nhật, không tạo dòng mới

        var row = store.find("k1").orElseThrow();
        DestinationData back = store.read(row).orElseThrow();
        assertEquals("Hồ Xuân Hương", back.of(PlaceCategory.SPOT).get(0).name());
    }

    @Test
    void v6MigrationAllowsSettlementExpenseType() {
        UUID tripId = UUID.randomUUID();
        UUID expenseId = UUID.randomUUID();
        String token = "s" + UUID.randomUUID().toString().replace("-", "").substring(0, 31);
        try {
            jdbc.update("""
                    INSERT INTO trips (id, name, destination_key, destination_name, start_date, nights, people_count,
                                       budget_level, styles, share_token, edit_code_hash)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, tripId, "Test Settlement", "k-test", "Đà Lạt",
                    LocalDate.of(2027, 1, 10), 2, 2, "TRUNG_BINH", "", token, "hash");

            jdbc.update("""
                    INSERT INTO trip_expenses (id, trip_id, title, amount_vnd, paid_by, split_among, expense_type, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, 'SETTLEMENT', now())
                    """, expenseId, tripId, "A trả B", 300_000L, "A", "B");

            String type = jdbc.queryForObject(
                    "SELECT expense_type FROM trip_expenses WHERE id = ?", String.class, expenseId);
            assertEquals("SETTLEMENT", type);
        } finally {
            jdbc.update("DELETE FROM trips WHERE id = ?", tripId);
        }
    }
}
