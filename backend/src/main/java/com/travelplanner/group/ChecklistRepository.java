package com.travelplanner.group;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChecklistRepository extends JpaRepository<ChecklistItem, UUID> {

    List<ChecklistItem> findByTripIdOrderByCreatedAtAsc(UUID tripId);

    Optional<ChecklistItem> findByIdAndTripId(UUID id, UUID tripId);

    long countByTripId(UUID tripId);
}
