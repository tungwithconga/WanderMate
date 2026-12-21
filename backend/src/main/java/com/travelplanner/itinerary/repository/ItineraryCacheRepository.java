package com.travelplanner.itinerary.repository;

import com.travelplanner.itinerary.entity.ItineraryCacheEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;

public interface ItineraryCacheRepository extends JpaRepository<ItineraryCacheEntity, String> {

    @Modifying
    @Query("delete from ItineraryCacheEntity e where e.createdAt < :before")
    int deleteOlderThan(Instant before);
}
