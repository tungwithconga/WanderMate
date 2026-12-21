package com.travelplanner.destination.repository;

import com.travelplanner.destination.entity.GeocodeAlias;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GeocodeAliasRepository extends JpaRepository<GeocodeAlias, String> {
    Optional<GeocodeAlias> findFirstByCacheKey(String cacheKey);
}
