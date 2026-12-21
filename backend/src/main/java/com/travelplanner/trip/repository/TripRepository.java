package com.travelplanner.trip.repository;

import com.travelplanner.trip.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripRepository extends JpaRepository<Trip, UUID> {

    Optional<Trip> findByShareToken(String shareToken);

    /** Cập nhật giờ mở gần nhất mà KHÔNG tăng version (không làm người đang sửa bị báo xung đột). */
    @Modifying
    @Query("update Trip t set t.lastOpenedAt = :now where t.id = :id and t.lastOpenedAt < :threshold")
    int markOpened(UUID id, Instant now, Instant threshold);

    /** Cập nhật updated_at khi thêm/sửa/xóa mục mà KHÔNG tăng version toàn chuyến (giảm 409 Conflict). */
    @Modifying
    @Query("update Trip t set t.updatedAt = :now where t.id = :id")
    int markUpdated(UUID id, Instant now);

    @Query("select t.id from Trip t where t.lastOpenedAt < :before")
    List<UUID> findInactive(Instant before);
}
