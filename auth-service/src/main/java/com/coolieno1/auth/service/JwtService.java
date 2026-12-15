
package com.coolieno1.auth.service;

import com.coolieno1.auth.config.JwtConfig;
import com.coolieno1.auth.document.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;

import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final JwtConfig jwtConfig;

    public JwtService(
            SecretKey signingKey,
            JwtConfig jwtConfig
    ) {
        this.signingKey = signingKey;
        this.jwtConfig = jwtConfig;
    }

    // Generate an access token for an authenticated user.
    public String generateAccessToken(User user) {

        Date now = new Date();

        Date expiration = new Date(
                now.getTime() + jwtConfig.getAccessTokenExpirationMs()
        );

        return Jwts.builder()
                .subject(user.getId())
                .claim("role", user.getRole().name())
                .claim("tokenType", "ACCESS")
                .issuedAt(now)
                .expiration(expiration)
                .signWith(signingKey)
                .compact();
    }

    // Extract the user ID from a JWT.
    public String extractUserId(String token) {

        return extractAllClaims(token).getSubject();
    }

    // Extract the user's role from a JWT.
    public String extractRole(String token) {

        return extractAllClaims(token).get("role", String.class);
    }

    // Validate JWT signature, expiry and token type.
    public boolean isTokenValid(String token) {

        try {
            Claims claims = extractAllClaims(token);

            return "ACCESS".equals(
                    claims.get("tokenType", String.class)
            );

        } catch (JwtException | IllegalArgumentException exception) {
            return false;
        }
    }

    // Parse and verify the JWT using our signing key.
    private Claims extractAllClaims(String token) {

        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
