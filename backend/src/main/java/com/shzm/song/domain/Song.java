package com.shzm.song.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("songs")
public record Song(
        @Id Long id,
        UUID publicId,
        String title,
        Long albumId,
        Integer durationMs,
        String audioStorageKey,
        FingerprintStatus fingerprintStatus,
        Integer fingerprintCount,
        Instant createdAt,
        Instant updatedAt
) {
    public static Song create(String title, Long albumId, Integer durationMs, String audioStorageKey) {
        Instant now = Instant.now();
        return new Song(
                null,
                UUID.randomUUID(),
                title,
                albumId,
                durationMs,
                audioStorageKey,
                FingerprintStatus.PENDING,
                0,
                now,
                now
        );
    }

    public Song withStatusAndCount(FingerprintStatus status, Integer count, Integer durationMs) {
        return new Song(
                this.id,
                this.publicId,
                this.title,
                this.albumId,
                durationMs != null ? durationMs : this.durationMs,
                this.audioStorageKey,
                status,
                count,
                this.createdAt,
                Instant.now()
        );
    }

    public Song withAudioStorageKey(String audioStorageKey) {
        return new Song(
                this.id,
                this.publicId,
                this.title,
                this.albumId,
                this.durationMs,
                audioStorageKey,
                this.fingerprintStatus,
                this.fingerprintCount,
                this.createdAt,
                Instant.now()
        );
    }
}
