package com.travelplanner.group;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VoteRepository extends JpaRepository<TripVote, UUID> {

    List<TripVote> findByTripIdOrderByCreatedAtAsc(UUID tripId);

    Optional<TripVote> findByItemIdAndVoterIgnoreCase(UUID itemId, String voter);
}
