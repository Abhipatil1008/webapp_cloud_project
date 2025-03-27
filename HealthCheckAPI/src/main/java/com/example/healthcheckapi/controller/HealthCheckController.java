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
@RequestMapping("/healthz")
public class HealthCheckController {

    private static final Logger logger = LoggerFactory.getLogger(HealthCheckController.class);
    private final HealthCheckRepository healthCheckRepository;
    //@Autowired
    private final MeterRegistry meterRegistry;

    @Autowired
    public HealthCheckController(HealthCheckRepository healthCheckRepository, MeterRegistry meterRegistry) {
        this.healthCheckRepository = healthCheckRepository;
        this.meterRegistry = meterRegistry;
    }
    @Autowired
    private DataSource dataSource;

    @GetMapping
    public ResponseEntity<Void> performHealthCheck(@RequestBody(required = false) String payload,
               @RequestParam Map<String, String> queryParams) {

        // Start the timer for the request
        Timer.Sample sample = Timer.start(meterRegistry);
        // Increment the API call counter
        meterRegistry.counter("api.calls.200", "endpoint", "/healthz").increment();

        if (payload != null && !payload.isEmpty()) {
            logger.info("Payload is not empty. Bad request");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }

        if (!queryParams.isEmpty()){

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        try (Connection connection = dataSource.getConnection()) {
            //Timer.Sample dbSample = Timer.start(meterRegistry);
            if (!connection.isValid(2)) { // 2 seconds timeout
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .header("Cache-Control", "no-cache, no-store, must-revalidate")
                        .header("Pragma", "no-cache")
                        .header("X-Content-Type-Options", "nosniff")
                        .build();
            }
            //dbSample.stop(meterRegistry.timer("db.query.time", "operation", "isValid"));
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .header("X-Content-Type-Options", "nosniff")
                    .build();
        }


        try{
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
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .header("X-Content-Type-Options", "nosniff")
                    .build();
        }finally {
            // Stop the timer and record the duration
            sample.stop(meterRegistry.timer("api.response.time.200", "endpoint", "/healthz"));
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
