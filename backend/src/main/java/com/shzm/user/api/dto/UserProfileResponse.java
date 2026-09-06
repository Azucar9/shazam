package com.shzm.user.api.dto;

import com.shzm.auth.domain.Role;

import java.time.Instant;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String email,
        Role role,
        Instant createdAt,
        long totalRecognitions,
        long successfulMatches,
        double matchRate,
        String topArtist
) {}
