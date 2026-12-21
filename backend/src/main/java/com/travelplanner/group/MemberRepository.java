package com.travelplanner.group;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MemberRepository extends JpaRepository<TripMember, UUID> {

    List<TripMember> findByTripIdOrderByCreatedAtAsc(UUID tripId);

    Optional<TripMember> findByIdAndTripId(UUID id, UUID tripId);

    long countByTripId(UUID tripId);
}
