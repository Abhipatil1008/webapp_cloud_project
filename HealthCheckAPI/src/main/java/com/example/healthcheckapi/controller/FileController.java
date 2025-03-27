package com.example.healthcheckapi.controller;

import com.example.healthcheckapi.model.FileMetadata;
import com.example.healthcheckapi.repository.FileMetadataRepository;
import com.example.healthcheckapi.service.S3Service;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;

@RestController
@RequestMapping("/v1/file")
public class FileController {
    private final S3Service s3Service;
    private final FileMetadataRepository fileRepository;
    private static final Logger logger = LoggerFactory.getLogger(FileController.class);

    private final MeterRegistry meterRegistry;

    public FileController(S3Service s3Service, FileMetadataRepository fileRepository, MeterRegistry meterRegistry) {
        this.s3Service = s3Service;
        this.fileRepository = fileRepository;
        this.meterRegistry = meterRegistry;
    }

    /**
     * Upload File (Only POST allowed)
     */
    @PostMapping
    public ResponseEntity<Object> uploadFile(@RequestParam("profilePic") MultipartFile file) {
        logger.trace("Entered uploadFile()");
        Timer.Sample sample = Timer.start(meterRegistry);
        meterRegistry.counter("api.calls", "endpoint", "/v1/file", "method", "POST").increment();
        if (file.isEmpty()) {
            logger.warn("File upload request received with empty file");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Bad Request: No file uploaded.");
        }
        logger.debug("Uploading file: {}", file.getOriginalFilename());
        try {
            // Generate a UUID for the file ID
            String fileId = UUID.randomUUID().toString();
            String s3Key = fileId + "_" + file.getOriginalFilename(); // Unique S3 key
            logger.debug("Generated S3 key: {}", s3Key);
            // Upload file to S3
            Timer.Sample s3UploadSample = Timer.start(meterRegistry);
            String fileUrl = s3Service.uploadFileToS3(file, s3Key);
            logger.info("File uploaded to S3 successfully. URL: {}", fileUrl);
            s3UploadSample.stop(meterRegistry.timer("aws.s3.call.upload", "operation", "upload"));

            // Save metadata in RDS
            Timer.Sample dbSample = Timer.start(meterRegistry);
            FileMetadata metadata = new FileMetadata(
                    fileId,
                    file.getOriginalFilename(),
                    s3Key,
                    fileUrl,
                    file.getSize(),
                    file.getContentType(),
                    LocalDate.now()
            );
            fileRepository.save(metadata);
            dbSample.stop(meterRegistry.timer("db.query.time.201", "operation", "save"));
            logger.info("File metadata saved in DB with ID: {}", fileId);

            // Return JSON response
            return ResponseEntity.status(HttpStatus.CREATED).body(metadata);
        } catch (IOException e) {
            logger.error("IOException during file upload: {}", e.getMessage());
            logger.error("FATAL: Upload failed — file not stored in S3 or DB");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error uploading file.");
        }finally {
            sample.stop(meterRegistry.timer("api.response.time.201", "endpoint", "/v1/file", "method", "POST"));
        }
    }

    /**
     * Get File Metadata by ID (Only GET allowed)
     */
    @GetMapping("/{id}")
    public ResponseEntity<FileMetadata> getFileMetadata(@PathVariable String id) {
        logger.trace("Entered getFileMetadata() with ID: {}", id);
        Timer.Sample sample = Timer.start(meterRegistry);
        meterRegistry.counter("api.calls", "endpoint", "/v1/file/{id}", "method", "GET").increment();
        //starting timer for db operation
        Timer.Sample dbSample = Timer.start(meterRegistry);
        Optional<FileMetadata> file = fileRepository.findById(id);
        dbSample.stop(meterRegistry.timer("db.query.time", "operation", "findById"));
        if (file.isPresent()) {
            logger.debug("File metadata retrieved for ID: {}", id);
            return ResponseEntity.ok(file.get());
        } else {
            logger.warn("File metadata not found for ID: {}", id);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new FileMetadata());
        }
    }

    /**
     * Delete File by ID (Only DELETE allowed)
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Object> deleteFile(@PathVariable String id) {
        logger.trace("Entered deleteFile() with ID: {}", id);
        Timer.Sample sample = Timer.start(meterRegistry);
        meterRegistry.counter("api.calls", "endpoint", "/v1/file/{id}", "method", "DELETE").increment();
        return fileRepository.findById(id).map(file -> {
            logger.debug("Deleting file from S3. Key: {}", file.getS3Key());
            // Delete file from S3
            Timer.Sample s3DeleteSample = Timer.start(meterRegistry);
            s3Service.deleteFileFromS3(file.getS3Key());
            s3DeleteSample.stop(meterRegistry.timer("aws.s3.call.time", "operation", "delete"));
            logger.info("File deleted from S3 successfully");

            // Remove metadata from database
            Timer.Sample dbSample = Timer.start(meterRegistry);
            fileRepository.delete(file);
            dbSample.stop(meterRegistry.timer("db.query.time", "operation", "delete"));
            logger.info("File metadata deleted from DB for ID: {}", id);

            sample.stop(meterRegistry.timer("api.response.time", "endpoint", "/v1/file/{id}", "method", "DELETE"));
            return ResponseEntity.status(HttpStatus.NO_CONTENT).build(); // 204 No Content
        }).orElseGet(() -> {
            logger.warn("Delete request received for non-existing file ID: {}", id);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("File not found.");
        });
    }

    /**
     * GET /v1/file (without ID) → Return 400 Bad Request
     */
    @GetMapping
    public ResponseEntity<Void> handleMissingFileIdGet() {
        Timer.Sample sample = Timer.start(meterRegistry);
        meterRegistry.counter("api.calls", "endpoint", "/v1/file", "method", "GET").increment();
        try {
            logger.warn("GET /v1/file called without ID — returning 400 Bad Request");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }finally {
            sample.stop(meterRegistry.timer("api.response.time", "endpoint", "/v1/file", "method", "GET", "status", "400"));
        }

    }
    /**
     * DELETE /v1/file (without ID) → Return 400 Bad Request
     */
    @DeleteMapping
    public ResponseEntity<Void> handleMissingFileIdDelete() {
        Timer.Sample sample = Timer.start(meterRegistry);
        meterRegistry.counter("api.calls", "endpoint", "/v1/file", "method", "DELETE").increment();
        try {
            logger.warn("DELETE /v1/file called without ID — returning 400 Bad Request");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }finally {
            sample.stop(meterRegistry.timer("api.response.time", "endpoint", "/v1/file", "method", "DELETE", "status", "400"));
        }

    }

    /**
     * Block Unsupported Methods (PUT, HEAD, OPTIONS, PATCH) on /v1/file
     */
    @RequestMapping(method = {RequestMethod.HEAD, RequestMethod.OPTIONS, RequestMethod.PATCH, RequestMethod.PUT})
    public ResponseEntity<Object> methodNotAllowed() {
        Timer.Sample sample = Timer.start(meterRegistry);
        meterRegistry.counter("api.method_not_allowed", "endpoint", "/v1/file").increment();
        try{
            logger.warn("Specified method not allowed on /v1/file");
            return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body("405 Method Not Allowed");
        }finally {
            sample.stop(meterRegistry.timer("api.response.time", "endpoint", "/v1/file", "status", "405"));
        }

    }

    /**
     * Block Unsupported Methods (HEAD, OPTIONS, PATCH, PUT, POST) on /v1/file/{id}
     */
    @RequestMapping(value = "/{id}", method = {RequestMethod.HEAD, RequestMethod.OPTIONS, RequestMethod.PATCH, RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<Object> methodNotAllowedForFileId() {
        Timer.Sample sample = Timer.start(meterRegistry);
        meterRegistry.counter("api.method_not_allowed", "endpoint", "/v1/file/{id}").increment();
        try{
            return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body("405 Method Not Allowed");
        }finally {
            sample.stop(meterRegistry.timer("api.response.time", "endpoint", "/v1/file/{id}", "status", "405"));
        }

    }

}
