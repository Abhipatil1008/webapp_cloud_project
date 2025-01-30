package com.example.healthcheckapi.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;


@Entity
@Table (name = "Health_Check")
public class HealthCheck {

    @Id
    @GeneratedValue (strategy = GenerationType.IDENTITY)
    private Long checkId;

    @Column (nullable = false)
    private LocalDateTime dateTime;

    public HealthCheck() {
        this.checkId = checkId;
        this.dateTime = LocalDateTime.now();
    }

    public Long getCheckId() {
        return checkId;
    }

    public void setCheckId(Long checkId) {
        this.checkId = checkId;
    }

    public LocalDateTime getDateTime() {
        return dateTime;
    }

    public void setDateTime(LocalDateTime dateTime) {
        this.dateTime = dateTime;
    }
}
