package com.example.healthcheckapi.repository;

import com.example.healthcheckapi.model.HealthCheck;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HealthCheckRepository extends JpaRepository <HealthCheck, Long> {

}
