package com.shzm.auth.service;

import com.shzm.auth.api.dto.AuthResponse;
import com.shzm.auth.api.dto.LoginRequest;
import com.shzm.auth.api.dto.RefreshTokenRequest;
import com.shzm.auth.api.dto.RegisterRequest;
import com.shzm.auth.api.dto.UserResponse;
import com.shzm.auth.domain.RefreshToken;
import com.shzm.auth.domain.Role;
import com.shzm.auth.domain.User;
import com.shzm.auth.repository.RefreshTokenRepository;
import com.shzm.auth.repository.UserRepository;
import com.shzm.common.exception.AuthenticationException;
import com.shzm.common.exception.ShzmException;
import com.shzm.security.JwtTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Value("${shzm.security.jwt.refresh-token-expiration-seconds:2592000}")
    private long refreshTokenExpirationSeconds;

    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ShzmException("Email is already registered.");
        }

        String encodedPassword = passwordEncoder.encode(request.password());
        User user = User.create(request.email(), encodedPassword, Role.USER);
        User savedUser = userRepository.save(user);

        return issueTokens(savedUser, UUID.randomUUID());
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new AuthenticationException("Invalid email or password."));

        if (!passwordEncoder.matches(request.password(), user.passwordHash())) {
            throw new AuthenticationException("Invalid email or password.");
        }

        return issueTokens(user, UUID.randomUUID());
    }

    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        String tokenHash = hashToken(request.refreshToken());

        RefreshToken storedToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new AuthenticationException("Invalid refresh token."));

        // Reuse detection: if token is already revoked, potential theft! Revoke the whole family
        if (storedToken.isRevoked()) {
            log.warn("Detected reuse of revoked refresh token! Revoking entire family: {}", storedToken.familyId());
            refreshTokenRepository.revokeFamily(storedToken.familyId(), Instant.now());
            throw new AuthenticationException("Invalid refresh token. Security compromise detected.");
        }

        if (storedToken.isExpired()) {
            refreshTokenRepository.save(storedToken.withRevokedAt(Instant.now()));
            throw new AuthenticationException("Refresh token has expired. Please log in again.");
        }

        // Revoke the used token as part of rotation
        refreshTokenRepository.save(storedToken.withRevokedAt(Instant.now()));

        User user = userRepository.findById(storedToken.userId())
                .orElseThrow(() -> new AuthenticationException("User associated with token not found."));

        // Issue new token in the same family
        return issueTokens(user, storedToken.familyId());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            String tokenHash = hashToken(rawRefreshToken);
            refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
                refreshTokenRepository.save(token.withRevokedAt(Instant.now()));
            });
        }
    }

    private AuthResponse issueTokens(User user, UUID familyId) {
        String accessToken = jwtTokenProvider.generateAccessToken(user.publicId(), user.email(), user.role());

        String rawRefreshToken = generateSecureRandomToken();
        String tokenHash = hashToken(rawRefreshToken);
        Instant expiresAt = Instant.now().plusSeconds(refreshTokenExpirationSeconds);

        RefreshToken refreshToken = RefreshToken.create(user.id(), tokenHash, familyId, expiresAt);
        refreshTokenRepository.save(refreshToken);

        return AuthResponse.of(
                accessToken,
                rawRefreshToken,
                jwtTokenProvider.getAccessTokenExpirationSeconds(),
                UserResponse.from(user)
        );
    }

    private String generateSecureRandomToken() {
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }
}
