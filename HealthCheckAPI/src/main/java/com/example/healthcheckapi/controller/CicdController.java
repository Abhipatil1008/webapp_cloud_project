package com.example.healthcheckapi.controller;


import com.example.healthcheckapi.model.HealthCheck;
import com.example.healthcheckapi.repository.HealthCheckRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;

@RestController
@RequestMapping("/cicd")
public class CicdController {


    private static final Logger logger = LoggerFactory.getLogger(CicdController.class);
    private final HealthCheckRepository healthCheckRepository;
    //@Autowired
    private final MeterRegistry meterRegistry;

    @Autowired
    public CicdController(HealthCheckRepository healthCheckRepository, MeterRegistry meterRegistry) {
        this.healthCheckRepository = healthCheckRepository;
        this.meterRegistry = meterRegistry;
    }
    @Autowired
    private DataSource dataSource;

    @GetMapping
    public ResponseEntity<Void> performHealthCheck(@RequestBody(required = false) String payload,
                                                   @RequestParam Map<String, String> queryParams) {
        logger.trace("Entered performHealthCheck method");

        logger.debug("Received payload: {}", payload);
        logger.debug("Query params received: {}", queryParams);
        // Start the timer for the request
        Timer.Sample sample = Timer.start(meterRegistry);
        // Increment the API call counter
        meterRegistry.counter("api.calls.200", "endpoint", "/healthz").increment();

        if (payload != null && !payload.isEmpty()) {
            logger.warn("Payload is not empty for healthz endpoint. Returning 400.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }

        if (!queryParams.isEmpty()){
            logger.warn("Query params should not be provided. Returning 400.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        try (Connection connection = dataSource.getConnection()) {
            logger.debug("Checking DB connection validity...");
            //Timer.Sample dbSample = Timer.start(meterRegistry);
            if (!connection.isValid(2)) { // 2 seconds timeout
                logger.error("Database connection is invalid. Returning 503.");
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .header("Cache-Control", "no-cache, no-store, must-revalidate")
                        .header("Pragma", "no-cache")
                        .header("X-Content-Type-Options", "nosniff")
                        .build();
            }
            logger.debug("Database connection is valid.");
            //dbSample.stop(meterRegistry.timer("db.query.time", "operation", "isValid"));
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .header("X-Content-Type-Options", "nosniff")
                    .build();
        }


        try{
            logger.debug("Creating new health check entity...");
            Timer.Sample dbInsertSample = Timer.start(meterRegistry);
            HealthCheck healthCheck = new HealthCheck();
            healthCheckRepository.save(healthCheck);
            dbInsertSample.stop(meterRegistry.timer("db.query.time", "operation", "insert"));
            logger.info("Health check endpoint accessed");
            return ResponseEntity.status(HttpStatus.OK)
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .header("X-Content-Type-Options", "nosniff")
                    .build();

        }catch (Exception e){
            logger.error("Error saving health check record:{}", e.getMessage());
            logger.error("FATAL: Health check save failed, this may impact monitoring!");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .header("X-Content-Type-Options", "nosniff")
                    .build();
        }finally {
            // Stop the timer and record the duration
            sample.stop(meterRegistry.timer("api.response.time.200", "endpoint", "/healthz"));
            logger.trace("Exiting performHealthCheck method");
        }

    }

    @RequestMapping(method={RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH, RequestMethod.HEAD, RequestMethod.OPTIONS})
    public ResponseEntity<Void> methodNotAllowed() {
        meterRegistry.counter("api.calls.405", "endpoint", "/healthz").increment();
        Timer.Sample sample = Timer.start(meterRegistry);
        try{
            return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .header("X-Content-Type-Options", "nosniff")
                    .build();
        }finally {
            sample.stop(meterRegistry.timer("api.response.time.405", "endpoint", "/healthz"));
        }

    }

}
