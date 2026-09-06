package com.shzm.auth.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("refresh_tokens")
public record RefreshToken(
        @Id Long id,
        Long userId,
        String tokenHash,
        UUID familyId,
        Instant expiresAt,
        Instant revokedAt,
        Instant createdAt
) {
    public static RefreshToken create(Long userId, String tokenHash, UUID familyId, Instant expiresAt) {
        return new RefreshToken(
                null,
                userId,
                tokenHash,
                familyId,
                expiresAt,
                null,
                Instant.now()
        );
    }

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public RefreshToken withRevokedAt(Instant revokedAt) {
        return new RefreshToken(
                this.id,
                this.userId,
                this.tokenHash,
                this.familyId,
                this.expiresAt,
                revokedAt,
                this.createdAt
        );
    }
}
