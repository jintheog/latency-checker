package com.example.latencychecker.domain.measurement.repository;

import com.example.latencychecker.domain.measurement.entity.MeasurementRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MeasurementRunRepository extends JpaRepository<MeasurementRun, Long> {

    /** SELECT * FROM measurement_runs ORDER BY started_at DESC LIMIT 1 */
    Optional<MeasurementRun> findTopByOrderByStartedAtDesc();
}
