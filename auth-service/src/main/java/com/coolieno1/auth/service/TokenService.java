
package com.coolieno1.auth.service;

import com.coolieno1.auth.config.JwtConfig;
import com.coolieno1.auth.document.RefreshToken;
import com.coolieno1.auth.repository.RefreshTokenRepository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

@Service
public class TokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final String ROTATED = "ROTATED";
    private static final String LOGOUT = "LOGOUT";
    private static final String REVOKED = "REVOKED";

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtConfig jwtConfig;
    private final MongoTemplate mongoTemplate;

    public TokenService(
            RefreshTokenRepository refreshTokenRepository,
            JwtConfig jwtConfig,
            MongoTemplate mongoTemplate
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtConfig = jwtConfig;
        this.mongoTemplate = mongoTemplate;
    }

    // Generate and store a new refresh token.
    public String createRefreshToken(String userId) {

        byte[] randomBytes = new byte[64];
        SECURE_RANDOM.nextBytes(randomBytes);

        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        Instant now = Instant.now();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUserId(userId);
        refreshToken.setTokenHash(hashToken(rawToken));
        refreshToken.setCreatedAt(now);
        refreshToken.setExpiresAt(
                now.plusMillis(jwtConfig.getRefreshTokenExpirationMs())
        );

        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    // Validate an active refresh token.
    public RefreshToken validateRefreshToken(String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Invalid refresh token");
        }

        RefreshToken refreshToken = refreshTokenRepository
                .findByTokenHash(hashToken(rawToken))
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid refresh token")
                );

        if (refreshToken.getRevokedAt() != null) {
            throw new IllegalArgumentException("Refresh token has been revoked");
        }

        if (!refreshToken.getExpiresAt().isAfter(Instant.now())) {
            throw new IllegalArgumentException("Refresh token has expired");
        }

        return refreshToken;
    }

    // Atomically rotate a refresh token.
    public String rotateRefreshToken(String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Invalid refresh token");
        }

        String tokenHash = hashToken(rawToken);
        Instant now = Instant.now();

        Query query = new Query(
                Criteria.where("tokenHash").is(tokenHash)
                        .and("revokedAt").is(null)
                        .and("expiresAt").gt(now)
        );

        Update update = new Update()
                .set("revokedAt", now)
                .set("revocationReason", ROTATED);

        RefreshToken rotatedToken = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                RefreshToken.class
        );

        if (rotatedToken == null) {

            RefreshToken existingToken = refreshTokenRepository
                    .findByTokenHash(tokenHash)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Invalid refresh token")
                    );

            // Reuse of a previously rotated token.
            if (ROTATED.equals(existingToken.getRevocationReason())) {
                revokeAllUserTokens(existingToken.getUserId());

                throw new IllegalArgumentException(
                        "Refresh token reuse detected. All sessions have been revoked."
                );
            }

            throw new IllegalArgumentException(
                    "Refresh token is expired or revoked"
            );
        }

        // Old token is consumed. Issue a new one.
        return createRefreshToken(rotatedToken.getUserId());
    }

    // Revoke a token during logout.
    public void revokeRefreshToken(String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Invalid refresh token");
        }

        String tokenHash = hashToken(rawToken);
        Instant now = Instant.now();

        Query query = new Query(
                Criteria.where("tokenHash").is(tokenHash)
                        .and("revokedAt").is(null)
        );

        Update update = new Update()
                .set("revokedAt", now)
                .set("revocationReason", LOGOUT);

        RefreshToken revokedToken = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                RefreshToken.class
        );

        if (revokedToken != null) {
            return;
        }

        RefreshToken existingToken = refreshTokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid refresh token")
                );

        // Repeated logout is harmless.
        if (LOGOUT.equals(existingToken.getRevocationReason())
                || REVOKED.equals(existingToken.getRevocationReason())) {
            return;
        }

        // A rotated token is already invalid.
        if (ROTATED.equals(existingToken.getRevocationReason())) {
            return;
        }

        if (existingToken.getRevokedAt() == null) {
            throw new IllegalArgumentException("Unable to revoke refresh token");
        }
    }

    // Revoke every active session belonging to a user.
    public void revokeAllUserTokens(String userId) {

        Instant now = Instant.now();

        Query query = new Query(
                Criteria.where("userId").is(userId)
                        .and("revokedAt").is(null)
        );

        Update update = new Update()
                .set("revokedAt", now)
                .set("revocationReason", REVOKED);

        mongoTemplate.updateMulti(query, update, RefreshToken.class);
    }

    // Hash a refresh token using SHA-256.
    private String hashToken(String rawToken) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hashedBytes = digest.digest(
                    rawToken.getBytes(StandardCharsets.UTF_8)
            );

            return Base64.getEncoder()
                    .encodeToString(hashedBytes);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable",
                    exception
            );
        }
    }
}
