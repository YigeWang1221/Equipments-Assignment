package com.example.emb.security;

import java.time.Instant;

/**
 * Parsed claims extracted from a verified JWT access token.
 */
public record JwtClaims(
        String userId,
        Role role,
        String jti,
        Instant issuedAt,
        Instant expiresAt
) {
}
