package com.travelplanner.group;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseRepository extends JpaRepository<TripExpense, UUID> {

    List<TripExpense> findByTripIdOrderByCreatedAtAsc(UUID tripId);

    Optional<TripExpense> findByIdAndTripId(UUID id, UUID tripId);

    long countByTripId(UUID tripId);
}
