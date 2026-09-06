package com.shzm.album.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Table("albums")
public record Album(
        @Id Long id,
        UUID publicId,
        String title,
        String artworkUrl,
        LocalDate releaseDate,
        Instant createdAt,
        Instant updatedAt
) {
    public static Album create(String title, String artworkUrl, LocalDate releaseDate) {
        Instant now = Instant.now();
        return new Album(null, UUID.randomUUID(), title, artworkUrl, releaseDate, now, now);
    }
}
