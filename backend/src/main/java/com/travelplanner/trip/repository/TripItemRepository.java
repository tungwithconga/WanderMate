package com.travelplanner.trip.repository;

import com.travelplanner.trip.entity.TripItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripItemRepository extends JpaRepository<TripItem, UUID> {

    List<TripItem> findByTripIdOrderByDayIndexAscCreatedAtAsc(UUID tripId);

    Optional<TripItem> findByIdAndTripId(UUID id, UUID tripId);

    long countByTripId(UUID tripId);

    void deleteByTripId(UUID tripId);
}
