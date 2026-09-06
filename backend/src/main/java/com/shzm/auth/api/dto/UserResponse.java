package com.shzm.auth.api.dto;

import com.shzm.auth.domain.Role;
import com.shzm.auth.domain.User;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        Role role,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.publicId(),
                user.email(),
                user.role(),
                user.createdAt()
        );
    }
}
