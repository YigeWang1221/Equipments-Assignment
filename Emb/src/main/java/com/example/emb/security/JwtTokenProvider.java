package com.example.emb.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Creates and parses HS256 JWT tokens carrying {@code sub}, {@code role}, {@code jti},
 * {@code iat}, and {@code exp}.
 */
@Component
public class JwtTokenProvider {

    private static final String CLAIM_ROLE = "role";

    private final SecretKey signingKey;
    private final long expirationSeconds;

    public JwtTokenProvider(
            @Value("${app.auth.jwt.secret:emb-lab-platform-jwt-secret-key-2026-change-in-production-min-256-bits}") String secret,
            @Value("${app.auth.jwt.expiration-seconds:86400}") long expirationSeconds) {
        this.signingKey = deriveKey(secret);
        this.expirationSeconds = expirationSeconds;
    }

    public String createToken(String userId, Role role) {
        return createToken(userId, role, UUID.randomUUID().toString());
    }

    public String createToken(String userId, Role role, String jti) {
        if (userId == null || userId.isBlank() || role == null || jti == null || jti.isBlank()) {
            throw new IllegalArgumentException("userId, role, and jti must not be null or blank");
        }
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(expirationSeconds);
        return Jwts.builder()
                .setSubject(userId)
                .claim(CLAIM_ROLE, role.name())
                .setId(jti)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(expiresAt))
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public JwtClaims parseToken(String token) {
        Claims body = Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token)
                .getBody();

        String userId = body.getSubject();
        String roleName = body.get(CLAIM_ROLE, String.class);
        String jti = body.getId();
        Date iat = body.getIssuedAt();
        Date exp = body.getExpiration();

        if (userId == null || roleName == null || jti == null) {
            throw new JwtException("Missing required JWT claims");
        }

        return new JwtClaims(
                userId,
                Role.fromName(roleName),
                jti,
                iat != null ? iat.toInstant() : null,
                exp != null ? exp.toInstant() : null
        );
    }

    public boolean isValid(String token) {
        try {
            parseToken(token);
            return true;
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }

    private static SecretKey deriveKey(String secret) {
        byte[] raw = secret.getBytes(StandardCharsets.UTF_8);
        if (raw.length >= 32) {
            return Keys.hmacShaKeyFor(raw);
        }
        try {
            byte[] hashed = MessageDigest.getInstance("SHA-256").digest(raw);
            return Keys.hmacShaKeyFor(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
