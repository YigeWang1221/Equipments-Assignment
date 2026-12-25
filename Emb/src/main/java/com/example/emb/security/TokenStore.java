package com.example.emb.security;

import java.time.Duration;

/**
 * Pluggable token store enabling instant single-token logout and user-wide revocation.
 */
public interface TokenStore {

    void storeToken(String jti, String userId, Role role, Duration ttl);

    boolean isTokenActive(String jti);

    void revokeToken(String jti);

    void revokeAllForUser(String userId);
}
