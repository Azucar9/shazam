package com.shzm.auth.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("users")
public record User(
        @Id Long id,
        UUID publicId,
        String email,
        String passwordHash,
        Role role,
        Instant createdAt,
        Instant updatedAt
) {
    public static User create(String email, String passwordHash, Role role) {
        Instant now = Instant.now();
        return new User(
                null,
                UUID.randomUUID(),
                email,
                passwordHash,
                role,
                now,
                now
        );
    }
}
