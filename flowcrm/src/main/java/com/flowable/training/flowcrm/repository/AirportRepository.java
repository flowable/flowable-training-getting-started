package com.flowable.training.flowcrm.repository;

import com.flowable.training.flowcrm.entity.Airport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AirportRepository extends JpaRepository<Airport, UUID> {

    Optional<Airport> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);
}
