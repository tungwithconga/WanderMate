package com.travelplanner.destination.repository;

import com.travelplanner.destination.entity.DestinationCacheEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DestinationCacheRepository extends JpaRepository<DestinationCacheEntity, UUID> {
    Optional<DestinationCacheEntity> findByCacheKey(String cacheKey);
}
