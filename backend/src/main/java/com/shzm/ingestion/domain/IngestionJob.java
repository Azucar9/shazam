package com.shzm.ingestion.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

@Table("ingestion_jobs")
public record IngestionJob(
        @Id Long id,
        Long songId,
        JobStatus status,
        int attemptCount,
        int maxAttempts,
        String lastError,
        String lockedBy,
        Instant lockedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static IngestionJob create(Long songId) {
        Instant now = Instant.now();
        return new IngestionJob(
                null,
                songId,
                JobStatus.PENDING,
                0,
                5,
                null,
                null,
                null,
                now,
                now
        );
    }

    public IngestionJob withClaim(String workerId) {
        Instant now = Instant.now();
        return new IngestionJob(
                this.id,
                this.songId,
                JobStatus.PROCESSING,
                this.attemptCount + 1,
                this.maxAttempts,
                this.lastError,
                workerId,
                now,
                this.createdAt,
                now
        );
    }

    public IngestionJob withCompleted() {
        Instant now = Instant.now();
        return new IngestionJob(
                this.id,
                this.songId,
                JobStatus.COMPLETED,
                this.attemptCount,
                this.maxAttempts,
                null,
                null,
                null,
                this.createdAt,
                now
        );
    }

    public IngestionJob withFailure(String errorMessage) {
        Instant now = Instant.now();
        JobStatus nextStatus = (this.attemptCount >= this.maxAttempts) ? JobStatus.FAILED : JobStatus.RETRYING;
        return new IngestionJob(
                this.id,
                this.songId,
                nextStatus,
                this.attemptCount,
                this.maxAttempts,
                errorMessage,
                null,
                null,
                this.createdAt,
                now
        );
    }
}
