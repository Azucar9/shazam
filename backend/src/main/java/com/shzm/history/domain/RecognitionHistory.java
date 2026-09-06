package com.shzm.history.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("recognition_history")
public record RecognitionHistory(
        @Id Long id,
        UUID publicId,
        Long userId,
        Long songId,
        String status,
        Float confidence,
        Instant recognizedAt
) {
    public static RecognitionHistory create(Long userId, Long songId, String status, Float confidence) {
        return new RecognitionHistory(
                null,
                UUID.randomUUID(),
                userId,
                songId,
                status,
                confidence,
                Instant.now()
        );
    }
}
