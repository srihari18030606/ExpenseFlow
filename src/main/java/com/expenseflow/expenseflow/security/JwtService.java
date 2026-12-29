
package com.expenseflow.expenseflow.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs) {

        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException(
                    "JWT secret must not be empty."
            );
        }

        if (expirationMs <= 0) {
            throw new IllegalArgumentException(
                    "JWT expiration must be greater than zero."
            );
        }

        try {
            byte[] keyBytes = Decoders.BASE64.decode(secret);

            // HS256 requires a key of at least 256 bits.
            if (keyBytes.length < 32) {
                throw new IllegalArgumentException(
                        "JWT secret must contain at least 32 decoded bytes."
                );
            }

            this.signingKey = Keys.hmacShaKeyFor(keyBytes);

        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "Invalid JWT secret configuration. Use a valid Base64-encoded secret.",
                    ex
            );
        }

        this.expirationMs = expirationMs;
    }

    // Generate JWT token.
    public String generateToken(String email, String role) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Email cannot be empty."
            );
        }

        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException(
                    "Role cannot be empty."
            );
        }

        Date issuedAt = new Date();

        Date expiration = new Date(
                issuedAt.getTime() + expirationMs
        );

        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(issuedAt)
                .expiration(expiration)
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    // Extract claims after verifying the JWT signature.
    private Claims extractAllClaims(String token) {

        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    // Extract email from JWT.
    public String extractUsername(String token) {

        return extractAllClaims(token).getSubject();
    }

    // Extract role from JWT.
    public String extractRole(String token) {

        return extractAllClaims(token)
                .get("role", String.class);
    }

    // Validate JWT signature and expiration.
    public boolean isTokenValid(String token) {

        try {
            Claims claims = extractAllClaims(token);

            return claims.getSubject() != null
                    && !claims.getSubject().isBlank()
                    && claims.getExpiration() != null
                    && claims.getExpiration().after(new Date());

        } catch (io.jsonwebtoken.JwtException |
                 IllegalArgumentException ex) {

            return false;
        }
    }

    // Return configured token expiration.
    public long getExpirationMs() {
        return expirationMs;
    }
}
