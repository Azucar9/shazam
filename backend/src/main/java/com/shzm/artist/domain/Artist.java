package com.shzm.artist.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("artists")
public record Artist(
        @Id Long id,
        UUID publicId,
        String name,
        Instant createdAt,
        Instant updatedAt
) {
    public static Artist create(String name) {
        Instant now = Instant.now();
        return new Artist(null, UUID.randomUUID(), name, now, now);
    }
}
