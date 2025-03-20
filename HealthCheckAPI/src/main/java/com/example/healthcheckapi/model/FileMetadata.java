package com.example.healthcheckapi.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "file_metadata")
public class FileMetadata {

    @Id
    private String id; // UUID instead of auto-increment

    @Column(nullable = false)
    private String fileName;

    @Column(unique = true, nullable = false)
    private String s3Key;

    @Column(nullable = false)
    private String url; // S3 URL

    @Column(nullable = false)
    private Long size;

    @Column(nullable = false)
    private String contentType;

    @Column(nullable = false)
    private LocalDate uploadDate;

    // Default Constructor
    public FileMetadata() {}

    // Parameterized Constructor
    public FileMetadata(String id, String fileName, String s3Key, String url, Long size, String contentType, LocalDate uploadDate) {
        this.id = id;
        this.fileName = fileName;
        this.s3Key = s3Key;
        this.url = url;
        this.size = size;
        this.contentType = contentType;
        this.uploadDate = uploadDate;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getS3Key() {
        return s3Key;
    }

    public void setS3Key(String s3Key) {
        this.s3Key = s3Key;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public Long getSize() {
        return size;
    }

    public void setSize(Long size) {
        this.size = size;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public LocalDate getUploadDate() {
        return uploadDate;
    }

    public void setUploadDate(LocalDate uploadDate) {
        this.uploadDate = uploadDate;
    }
}
