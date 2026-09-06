package com.shzm.ingestion.api.dto;

import com.shzm.ingestion.domain.IngestionJob;
import com.shzm.ingestion.domain.JobStatus;

import java.time.Instant;

public record IngestionJobDto(
        Long jobId,
        Long songId,
        JobStatus status,
        int attemptCount,
        int maxAttempts,
        String lastError,
        Instant createdAt,
        Instant updatedAt
) {
    public static IngestionJobDto from(IngestionJob job) {
        return new IngestionJobDto(
                job.id(),
                job.songId(),
                job.status(),
                job.attemptCount(),
                job.maxAttempts(),
                job.lastError(),
                job.createdAt(),
                job.updatedAt()
        );
    }
}
