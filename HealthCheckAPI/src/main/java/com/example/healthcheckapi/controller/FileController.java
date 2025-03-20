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

@RestController
@RequestMapping("/v1/file")
public class FileController {
    private final S3Service s3Service;
    private final FileMetadataRepository fileRepository;

    public FileController(S3Service s3Service, FileMetadataRepository fileRepository) {
        this.s3Service = s3Service;
        this.fileRepository = fileRepository;
    }

    /**
     * Upload File (Only POST allowed)
     */
    @PostMapping
    public ResponseEntity<Object> uploadFile(@RequestParam("profilePic") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Bad Request: No file uploaded.");
        }

        try {
            // Generate a UUID for the file ID
            String fileId = UUID.randomUUID().toString();
            String s3Key = fileId + "_" + file.getOriginalFilename(); // Unique S3 key

            // Upload file to S3
            String fileUrl = s3Service.uploadFileToS3(file, s3Key);

            // Save metadata in RDS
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

            // Return JSON response
            return ResponseEntity.status(HttpStatus.CREATED).body(metadata);
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error uploading file.");
        }
    }

    /**
     * Get File Metadata by ID (Only GET allowed)
     */
    @GetMapping("/{id}")
    public ResponseEntity<FileMetadata> getFileMetadata(@PathVariable String id) {
        Optional<FileMetadata> file = fileRepository.findById(id);
        return file
                .map(f -> ResponseEntity.ok(f)) // 'f' is of type FileMetadata
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND).body(new FileMetadata())); // Assuming FileMetadata has a constructor to handle error messages

    }

    /**
     * Delete File by ID (Only DELETE allowed)
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Object> deleteFile(@PathVariable String id) {
        return fileRepository.findById(id).map(file -> {
            // Delete file from S3
            s3Service.deleteFileFromS3(file.getS3Key());

            // Remove metadata from database
            fileRepository.delete(file);

            return ResponseEntity.status(HttpStatus.NO_CONTENT).build(); // 204 No Content
        }).orElse(ResponseEntity.status(HttpStatus.NOT_FOUND).body("File not found."));
    }

    /**
     * GET /v1/file (without ID) → Return 400 Bad Request
     */
    @GetMapping
    public ResponseEntity<Void> handleMissingFileIdGet() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }
    /**
     * DELETE /v1/file (without ID) → Return 400 Bad Request
     */
    @DeleteMapping
    public ResponseEntity<Void> handleMissingFileIdDelete() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }

    /**
     * Block Unsupported Methods (PUT, HEAD, OPTIONS, PATCH) on /v1/file
     */
    @RequestMapping(method = {RequestMethod.HEAD, RequestMethod.OPTIONS, RequestMethod.PATCH, RequestMethod.PUT})
    public ResponseEntity<Object> methodNotAllowed() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body("405 Method Not Allowed");
    }

    /**
     * Block Unsupported Methods (HEAD, OPTIONS, PATCH, PUT, POST) on /v1/file/{id}
     */
    @RequestMapping(value = "/{id}", method = {RequestMethod.HEAD, RequestMethod.OPTIONS, RequestMethod.PATCH, RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<Object> methodNotAllowedForFileId() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body("405 Method Not Allowed");
    }

}
