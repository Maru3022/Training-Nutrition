package com.example.trainingnutrition.outbox;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "outbox", indexes = {
        @Index(name = "idx_nutrition_outbox_claim", columnList = "status, next_retry_at, locked_until, created_at")
})
@Getter
@Setter
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String topic;

    @Column(name = "event_key")
    private String key;

    @Column(columnDefinition = "TEXT")
    private String payload;

    @Enumerated(EnumType.STRING)
    private Status status;

    @Column(nullable = false)
    private Integer retryCount = 0;

    @Column(nullable = false)
    private Integer maxRetries = 5;

    private LocalDateTime nextRetryAt;

    @Column(columnDefinition = "TEXT")
    private String lastError;

    private LocalDateTime lockedUntil;

    @Column(length = 36)
    private String claimToken;

    private LocalDateTime createdAt;
    private LocalDateTime processedAt;

    public enum Status {
        PENDING, PROCESSING, RETRY_WAIT, SENT, DEAD
    }

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (status == null) status = Status.PENDING;
        if (retryCount == null) retryCount = 0;
        if (maxRetries == null || maxRetries < 1) maxRetries = 5;
    }
}